package com.example.fitlog.core.vault

import com.example.fitlog.core.markdown.DiaryMarkdownFormatter
import com.example.fitlog.core.model.DiaryDate
import com.example.fitlog.core.model.DiaryDraft
import com.example.fitlog.core.model.DiaryFileEntry
import com.example.fitlog.core.model.Vault
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class DiaryFileStore {
    suspend fun listDiaries(vault: Vault): List<DiaryFileEntry> = withContext(Dispatchers.IO) {
        val root = File(vault.rootPath)
        if (!root.isDirectory) return@withContext emptyList()
        root.listFiles()
            .orEmpty()
            .asSequence()
            .filter { it.isFile && it.name.endsWith(MARKDOWN_SUFFIX) }
            .mapNotNull { file ->
                val stem = file.name.removeSuffix(MARKDOWN_SUFFIX)
                val date = DiaryDate.parseOrNull(stem) ?: return@mapNotNull null
                DiaryFileEntry(
                    date = date,
                    fileName = file.name,
                    absolutePath = file.absolutePath,
                    lastModifiedMillis = file.lastModified(),
                    sizeBytes = file.length(),
                    preview = extractPreview(file),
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
        }

    suspend fun saveDraft(
        vault: Vault,
        draft: DiaryDraft,
        overwriteIfOwned: Boolean,
    ): File = VaultWriteCoordinator.write(vault) {
        val file = diaryFile(vault, draft.date)
        val content = if (!file.isFile || overwriteIfOwned) {
            DiaryMarkdownFormatter.formatDraft(draft)
        } else {
            val existing = file.readText(Charsets.UTF_8)
            DiaryMarkdownFormatter.mergeIntoExisting(existing, draft)
        }
        writeTextAtomically(file, content)
    }

    suspend fun appendReview(
        vault: Vault,
        targetDate: DiaryDate,
        reviewDate: DiaryDate,
        text: String,
    ): File = VaultWriteCoordinator.write(vault) {
        val file = diaryFile(vault, targetDate)
        val existing = if (file.isFile) file.readText(Charsets.UTF_8) else ""
        val updated = DiaryMarkdownFormatter.appendReview(existing, reviewDate, text)
        if (file.isFile && updated == existing) {
            file
        } else {
            writeTextAtomically(file, updated)
        }
    }

    private fun diaryFile(vault: Vault, date: DiaryDate): File =
        File(vault.rootPath, "${date.iso}$MARKDOWN_SUFFIX")

    private fun extractPreview(file: File): String {
        val collected = mutableListOf<String>()
        file.bufferedReader(Charsets.UTF_8).useLines { lines ->
            val iterator = lines.iterator()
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
