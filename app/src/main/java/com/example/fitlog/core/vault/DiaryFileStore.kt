package com.example.fitlog.core.vault

import com.example.fitlog.core.markdown.DiaryMarkdownFormatter
import com.example.fitlog.core.model.DiaryDate
import com.example.fitlog.core.model.DiaryDraft
import com.example.fitlog.core.model.DiaryFileEntry
import com.example.fitlog.core.model.Vault
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

data class DiaryChangeEvent(
    val vaultKey: String,
    val date: DiaryDate,
)

class DiaryFileStore {
    private val _changes = MutableSharedFlow<DiaryChangeEvent>(extraBufferCapacity = 64)
    val changes: SharedFlow<DiaryChangeEvent> = _changes.asSharedFlow()

    fun observeChanges(vault: Vault): Flow<DiaryDate> {
        val key = canonicalVaultKey(vault)
        return changes.filter { it.vaultKey == key }.map { it.date }
    }

    suspend fun listDiaries(vault: Vault): List<DiaryFileEntry> = withContext(Dispatchers.IO) {
        val root = File(vault.rootPath)
        if (!root.isDirectory) return@withContext emptyList()
        root.listFiles()
            .orEmpty()
            .asSequence()
            .filter { it.isFile && it.name.endsWith(MARKDOWN_SUFFIX) && it.length() > 0L }
            .mapNotNull { file ->
                val stem = file.name.removeSuffix(MARKDOWN_SUFFIX)
                val date = DiaryDate.parseOrNull(stem) ?: return@mapNotNull null
                val raw = file.readText(Charsets.UTF_8)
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

    suspend fun readRaw(vault: Vault, date: DiaryDate): String? = withContext(Dispatchers.IO) {
        val file = diaryFile(vault, date)
        if (!file.isFile) return@withContext null
        file.readText(Charsets.UTF_8)
    }

    suspend fun writeAtomic(vault: Vault, date: DiaryDate, content: String): File =
        VaultWriteCoordinator.write(vault) {
            writeTextAtomically(diaryFile(vault, date), content)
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
                writeTextAtomically(file, formatted)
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
                    writeTextAtomically(file, content)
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
                if (file.isFile) {
                    file.delete()
                    changed = true
                }
                null
            } else {
                val existing = if (file.isFile) file.readText(Charsets.UTF_8) else null
                if (existing == formatted) {
                    file
                } else {
                    changed = true
                    writeTextAtomically(file, formatted)
                }
            }
        }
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
            if (file.isFile && updated == existing) {
                file
            } else {
                changed = true
                writeTextAtomically(file, updated)
            }
        }
        if (changed) {
            _changes.tryEmit(DiaryChangeEvent(canonicalVaultKey(vault), targetDate))
        }
        return saved
    }

    private fun diaryFile(vault: Vault, date: DiaryDate): File =
        File(vault.rootPath, "${date.iso}$MARKDOWN_SUFFIX")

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
