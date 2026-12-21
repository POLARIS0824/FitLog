package com.example.fitlog.core.vault

import com.example.fitlog.core.markdown.DiaryMarkdownFormatter
import com.example.fitlog.core.markdown.DiaryMarkdownParser
import com.example.fitlog.core.model.DiaryDate
import com.example.fitlog.core.model.DiaryDraft
import com.example.fitlog.core.model.DiaryFileEntry
import com.example.fitlog.core.model.DiarySummary
import com.example.fitlog.core.model.ExerciseDefinition
import com.example.fitlog.core.model.ExerciseEntry
import com.example.fitlog.core.model.Vault
import com.example.fitlog.core.model.normalizeLookupKey
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException
import java.nio.file.NoSuchFileException
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.withContext

data class DiaryChangeEvent(
    val vaultKey: String,
    val date: DiaryDate,
)

data class DiarySaveResult(
    val file: File?,
    val content: String?,
    val mergedExternalChange: Boolean,
    val conflictExternalContent: String? = null,
)

class DiaryFileStore {
    private data class CachedSummary(
        val lastModified: Long,
        val sizeBytes: Long,
        val summary: DiarySummary,
    )

    private val summaryCache = ConcurrentHashMap<String, CachedSummary>()
    private val _changes = MutableSharedFlow<DiaryChangeEvent>(extraBufferCapacity = 64)
    val changes: SharedFlow<DiaryChangeEvent> = _changes.asSharedFlow()

    fun observeChanges(vault: Vault): Flow<DiaryDate> {
        val key = canonicalVaultKey(vault)
        return changes.filter { it.vaultKey == key }.map { it.date }
    }

    fun observeSummaries(
        vault: Vault,
        refreshTrigger: Flow<Unit> = emptyFlow(),
    ): Flow<List<DiarySummary>> = flow {
        emit(listDiarySummaries(vault))
        merge(
            observeChanges(vault).map { Unit },
            refreshTrigger,
        ).conflate().collect {
            emit(listDiarySummaries(vault))
        }
    }

    suspend fun listDiaries(vault: Vault): List<DiaryFileEntry> = withContext(Dispatchers.IO) {
        val root = File(vault.rootPath)
        if (!root.isDirectory) return@withContext emptyList()
        root.listFiles()
            .orEmpty()
            .asSequence()
            .filter { it.isFile && it.length() > 0L }
            .mapNotNull { file ->
                val date = DiaryDate.fromFileName(file.name) ?: return@mapNotNull null
                val raw = try {
                    file.readText(Charsets.UTF_8)
                } catch (_: IOException) {
                    return@mapNotNull null
                }
                if (raw.isBlank()) return@mapNotNull null
                DiaryFileEntry(
                    date = date,
                    fileName = file.name,
                    absolutePath = file.absolutePath,
                    lastModifiedMillis = file.lastModified(),
                    sizeBytes = file.length(),
                    preview = extractPreview(raw),
                )
            }
            .sortedByDescending { it.date.iso }
            .toList()
    }

    suspend fun listDiarySummaries(vault: Vault): List<DiarySummary> = withContext(Dispatchers.IO) {
        val vaultPrefix = canonicalVaultKey(vault) + File.separator
        val root = File(vault.rootPath)
        if (!root.isDirectory) {
            summaryCache.keys.removeIf { it.startsWith(vaultPrefix) }
            return@withContext emptyList()
        }
        val activeKeys = HashSet<String>()
        val summaries = ArrayList<DiarySummary>()
        for (file in root.listFiles().orEmpty()) {
            if (!file.isFile || file.length() <= 0L) continue
            val date = DiaryDate.fromFileName(file.name) ?: continue
            val cacheKey = runCatching { file.canonicalPath }.getOrElse { file.absolutePath }
            val lastModified = file.lastModified()
            val sizeBytes = file.length()
            val cached = summaryCache[cacheKey]
            if (cached != null && cached.lastModified == lastModified && cached.sizeBytes == sizeBytes) {
                activeKeys.add(cacheKey)
                summaries.add(cached.summary)
                continue
            }
            val raw = try {
                file.readText(Charsets.UTF_8)
            } catch (_: FileNotFoundException) {
                continue
            } catch (_: NoSuchFileException) {
                continue
            }
            if (raw.isBlank()) {
                summaryCache.remove(cacheKey)
                continue
            }
            val draft = DiaryMarkdownParser.parse(date = date, raw = raw)
            val summary = DiarySummary(
                date = date,
                focus = draft.focus,
                exerciseCount = draft.exercises.size,
                isRestDay = draft.isRestDay,
                hasNote = draft.note.isNotBlank(),
            )
            summaryCache[cacheKey] = CachedSummary(
                lastModified = lastModified,
                sizeBytes = sizeBytes,
                summary = summary,
            )
            activeKeys.add(cacheKey)
            summaries.add(summary)
        }
        summaryCache.keys.removeIf { it.startsWith(vaultPrefix) && it !in activeKeys }
        summaries.sortByDescending { it.date.iso }
        summaries
    }

    suspend fun deleteDiary(vault: Vault, date: DiaryDate): Boolean {
        val deleted = VaultWriteCoordinator.write(vault) {
            val file = diaryFile(vault, date)
            val removed = if (file.isFile) file.delete() else false
            if (removed) {
                invalidateSummaryCache(file)
            }
            removed
        }
        if (deleted) {
            _changes.tryEmit(DiaryChangeEvent(canonicalVaultKey(vault), date))
        }
        return deleted
    }

    suspend fun readRaw(vault: Vault, date: DiaryDate): String? = withContext(Dispatchers.IO) {
        val file = diaryFile(vault, date)
        if (!file.isFile) return@withContext null
        try {
            file.readText(Charsets.UTF_8)
        } catch (_: FileNotFoundException) {
            null
        } catch (_: NoSuchFileException) {
            null
        }
    }

    suspend fun readDraft(
        vault: Vault,
        date: DiaryDate,
        catalog: List<ExerciseDefinition> = emptyList(),
    ): DiaryDraft? {
        val raw = readRaw(vault, date)
        if (raw.isNullOrBlank()) return null
        return withContext(Dispatchers.Default) {
            DiaryMarkdownParser.parse(date, raw, catalog)
        }
    }

    suspend fun writeAtomic(vault: Vault, date: DiaryDate, content: String): File =
        VaultWriteCoordinator.write(vault) {
            val file = diaryFile(vault, date)
            writeTextAtomically(file, content).also {
                invalidateSummaryCache(file)
            }
        }.also {
            _changes.tryEmit(DiaryChangeEvent(canonicalVaultKey(vault), date))
        }

    suspend fun saveDraft(
        vault: Vault,
        draft: DiaryDraft,
        overwriteIfOwned: Boolean,
        expectedOwnedContent: String? = null,
    ): File {
        var changed = false
        val saved = VaultWriteCoordinator.write(vault) {
            val file = diaryFile(vault, draft.date)
            if (!file.isFile) {
                val formatted = DiaryMarkdownFormatter.formatDraft(draft)
                require(formatted.isNotBlank()) { "Cannot save an empty diary draft" }
                changed = true
                writeTextAtomically(file, formatted).also { invalidateSummaryCache(file) }
            } else {
                val existing = file.readText(Charsets.UTF_8)
                val canOverwrite = overwriteIfOwned &&
                    (expectedOwnedContent == null || existing == expectedOwnedContent)
                val content = if (canOverwrite) {
                    val formatted = DiaryMarkdownFormatter.formatDraft(draft)
                    require(formatted.isNotBlank()) { "Cannot overwrite diary with an empty draft" }
                    formatted
                } else {
                    DiaryMarkdownFormatter.mergeIntoExisting(existing, draft)
                }
                if (content == existing) {
                    file
                } else {
                    changed = true
                    writeTextAtomically(file, content).also { invalidateSummaryCache(file) }
                }
            }
        }
        if (changed) {
            _changes.tryEmit(DiaryChangeEvent(canonicalVaultKey(vault), draft.date))
        }
        return saved
    }

    suspend fun saveOrClearDraft(
        vault: Vault,
        draft: DiaryDraft,
    ): File? {
        var changed = false
        val result: File? = VaultWriteCoordinator.write(vault) {
            val file = diaryFile(vault, draft.date)
            val formatted = DiaryMarkdownFormatter.formatDraft(draft)
            if (formatted.isBlank()) {
                if (file.isFile && file.delete()) {
                    invalidateSummaryCache(file)
                    changed = true
                }
                null
            } else {
                val existing = if (file.isFile) file.readText(Charsets.UTF_8) else null
                if (existing == formatted) {
                    file
                } else {
                    changed = true
                    writeTextAtomically(file, formatted).also { invalidateSummaryCache(file) }
                }
            }
        }
        if (changed) {
            _changes.tryEmit(DiaryChangeEvent(canonicalVaultKey(vault), draft.date))
        }
        return result
    }

    suspend fun saveOrClearDraftChecked(
        vault: Vault,
        draft: DiaryDraft,
        expectedExistingContent: String?,
        forceOverwrite: Boolean = false,
        onBeforeEmit: ((DiarySaveResult) -> Unit)? = null,
    ): DiarySaveResult {
        var changed = false
        val result = VaultWriteCoordinator.write(vault) {
            val file = diaryFile(vault, draft.date)
            val existing = if (file.isFile) file.readText(Charsets.UTF_8) else null
            val externalDeleted = existing == null && expectedExistingContent != null
            val hasExternalChange = (existing != null && existing != expectedExistingContent) || externalDeleted
            if (externalDeleted && !forceOverwrite) {
                DiarySaveResult(
                    file = file,
                    content = expectedExistingContent,
                    mergedExternalChange = false,
                    conflictExternalContent = "",
                )
            } else if (hasExternalChange && existing != null) {
                val diskDraft = DiaryMarkdownParser.parse(draft.date, existing)
                val hasManagedConflict = if (forceOverwrite) {
                    false
                } else {
                    val baseDraft = expectedExistingContent?.let {
                        DiaryMarkdownParser.parse(draft.date, it)
                    }
                    hasManagedSectionChanged(baseDraft, diskDraft)
                }
                if (hasManagedConflict) {
                    DiarySaveResult(
                        file = file,
                        content = expectedExistingContent,
                        mergedExternalChange = false,
                        conflictExternalContent = existing,
                    )
                } else {
                    val rebasedDraft = draft.copy(
                        exercises = rebaseExerciseSourceLines(draft.exercises, diskDraft.exercises),
                        extraTags = diskDraft.extraTags,
                        extraFrontmatterLines = diskDraft.extraFrontmatterLines,
                        preservedExternalLines = if (forceOverwrite && draft.isEffectivelyEmpty) {
                            emptyList()
                        } else {
                            diskDraft.preservedExternalLines
                        },
                        sourceMarkdown = if (forceOverwrite && draft.isEffectivelyEmpty) {
                            null
                        } else {
                            existing
                        },
                    )
                    val patched = if (forceOverwrite && draft.isEffectivelyEmpty) {
                        ""
                    } else {
                        DiaryMarkdownFormatter.patchIntoExisting(existing, rebasedDraft)
                    }
                    if (patched.isBlank()) {
                        if (file.isFile && file.delete()) {
                            invalidateSummaryCache(file)
                            changed = true
                        }
                        DiarySaveResult(
                            file = null,
                            content = null,
                            mergedExternalChange = true,
                            conflictExternalContent = null,
                        )
                    } else {
                        val finalContent = if (patched != existing) {
                            changed = true
                            writeTextAtomically(file, patched)
                            invalidateSummaryCache(file)
                            patched
                        } else {
                            existing
                        }
                        DiarySaveResult(
                            file = file,
                            content = finalContent,
                            mergedExternalChange = true,
                            conflictExternalContent = null,
                        )
                    }
                }
            } else {
                val formatted = DiaryMarkdownFormatter.formatDraft(draft)
                if (formatted.isBlank()) {
                    if (file.isFile && file.delete()) {
                        invalidateSummaryCache(file)
                        changed = true
                    }
                    DiarySaveResult(
                        file = null,
                        content = null,
                        mergedExternalChange = false,
                    )
                } else {
                    if (existing != formatted) {
                        changed = true
                        writeTextAtomically(file, formatted)
                        invalidateSummaryCache(file)
                    }
                    DiarySaveResult(
                        file = file,
                        content = formatted,
                        mergedExternalChange = false,
                    )
                }
            }
        }
        onBeforeEmit?.invoke(result)
        if (changed) {
            _changes.tryEmit(DiaryChangeEvent(canonicalVaultKey(vault), draft.date))
        }
        return result
    }

    suspend fun appendReview(
        vault: Vault,
        targetDate: DiaryDate,
        reviewDate: DiaryDate,
        text: String,
    ): File {
        var changed = false
        val saved = VaultWriteCoordinator.write(vault) {
            val file = diaryFile(vault, targetDate)
            val existing = if (file.isFile) file.readText(Charsets.UTF_8) else ""
            val updated = DiaryMarkdownFormatter.appendReview(existing, reviewDate, text)
            if (updated == existing) {
                file
            } else {
                changed = true
                writeTextAtomically(file, updated).also { invalidateSummaryCache(file) }
            }
        }
        if (changed) {
            _changes.tryEmit(DiaryChangeEvent(canonicalVaultKey(vault), targetDate))
        }
        return saved
    }

    private fun hasManagedSectionChanged(
        baseDraft: DiaryDraft?,
        diskDraft: DiaryDraft,
    ): Boolean {
        if (baseDraft == null) {
            return diskDraft.focus != null ||
                diskDraft.note.isNotBlank() ||
                diskDraft.exercises.isNotEmpty()
        }
        if (baseDraft.focus != diskDraft.focus ||
            baseDraft.note != diskDraft.note ||
            baseDraft.exercises.size != diskDraft.exercises.size
        ) {
            return true
        }
        for (i in baseDraft.exercises.indices) {
            val baseEntry = baseDraft.exercises[i]
            val diskEntry = diskDraft.exercises[i]
            if (baseEntry.canonicalName != diskEntry.canonicalName ||
                baseEntry.groups != diskEntry.groups
            ) {
                return true
            }
        }
        return false
    }

    private fun diaryFile(vault: Vault, date: DiaryDate): File =
        File(vault.rootPath, "${date.iso}$MARKDOWN_SUFFIX")

    private fun rebaseExerciseSourceLines(
        draftExercises: List<ExerciseEntry>,
        diskExercises: List<ExerciseEntry>,
    ): List<ExerciseEntry> {
        val usedDiskIndices = HashSet<Int>()
        val alignedLineIndices = arrayOfNulls<Int>(draftExercises.size)

        for (i in draftExercises.indices) {
            val entry = draftExercises[i]
            val entryKey = normalizeLookupKey(entry.displayName)
            val matchIdx = diskExercises.indices.firstOrNull { diskIdx ->
                diskIdx !in usedDiskIndices &&
                    diskExercises[diskIdx].sourceLineIndex != null &&
                    normalizeLookupKey(diskExercises[diskIdx].displayName) == entryKey &&
                    diskExercises[diskIdx].groups == entry.groups
            }
            if (matchIdx != null) {
                usedDiskIndices += matchIdx
                alignedLineIndices[i] = diskExercises[matchIdx].sourceLineIndex
            }
        }

        for (i in draftExercises.indices) {
            if (alignedLineIndices[i] != null) continue
            val entry = draftExercises[i]
            val displayKey = normalizeLookupKey(entry.displayName)
            val canonicalKey = normalizeLookupKey(entry.canonicalName)
            val matchIdx = diskExercises.indices.firstOrNull { diskIdx ->
                if (diskIdx in usedDiskIndices || diskExercises[diskIdx].sourceLineIndex == null) {
                    false
                } else {
                    val diskKey = normalizeLookupKey(diskExercises[diskIdx].displayName)
                    diskKey == displayKey || diskKey == canonicalKey
                }
            }
            if (matchIdx != null) {
                usedDiskIndices += matchIdx
                alignedLineIndices[i] = diskExercises[matchIdx].sourceLineIndex
            }
        }

        return draftExercises.mapIndexed { index, entry ->
            entry.copy(sourceLineIndex = alignedLineIndices[index])
        }
    }

    private fun invalidateSummaryCache(file: File) {
        val cacheKey = runCatching { file.canonicalPath }.getOrElse { file.absolutePath }
        summaryCache.remove(cacheKey)
    }

    private fun extractPreview(raw: String): String {
        val collected = mutableListOf<String>()
        val iterator = raw.lineSequence().iterator()
        var isFirstLine = true
        var inFrontmatter = false

        while (iterator.hasNext() && collected.size < MAX_PREVIEW_LINES) {
            val rawLine = iterator.next()
            val normalized = if (isFirstLine) rawLine.removePrefix("\uFEFF") else rawLine
            val trimmed = normalized.trim()

            if (isFirstLine) {
                isFirstLine = false
                if (trimmed == FRONTMATTER_DELIMITER) {
                    inFrontmatter = true
                    continue
                }
            }

            if (inFrontmatter) {
                if (trimmed == FRONTMATTER_DELIMITER || trimmed == FRONTMATTER_ALT_END) {
                    inFrontmatter = false
                }
                continue
            }

            if (trimmed.isEmpty()) continue
            val cleaned = trimmed.replace(LEADING_MARKDOWN_PREFIX, "").trim()
            if (cleaned.isNotEmpty()) {
                collected += cleaned
            }
        }

        val joined = collected.joinToString(" ")
        return if (joined.length <= MAX_PREVIEW_CHARS) {
            joined
        } else {
            joined.take(MAX_PREVIEW_CHARS - 1).trimEnd() + "…"
        }
    }

    private companion object {
        const val MARKDOWN_SUFFIX = ".md"
        const val FRONTMATTER_DELIMITER = "---"
        const val FRONTMATTER_ALT_END = "..."
        const val MAX_PREVIEW_LINES = 2
        const val MAX_PREVIEW_CHARS = 120
        val LEADING_MARKDOWN_PREFIX = Regex("""^(?:#+\s+|[-*]\s+)""")
    }
}
