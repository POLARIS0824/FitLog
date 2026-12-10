package com.example.fitlog.core.markdown

import com.example.fitlog.core.model.DiaryDate
import com.example.fitlog.core.model.DiaryDraft
import com.example.fitlog.core.model.ExerciseEntry
import com.example.fitlog.core.model.Load
import com.example.fitlog.core.model.RepsSpec
import com.example.fitlog.core.model.SetGroup
import com.example.fitlog.core.model.WeightBasis
import com.example.fitlog.core.model.WeightUnit
import java.math.BigDecimal

object DiaryMarkdownFormatter {

    fun formatNumber(value: Double): String {
        if (!value.isFinite()) return value.toString()
        if (value == 0.0) return "0"
        return BigDecimal.valueOf(value).stripTrailingZeros().toPlainString()
    }

    fun formatSetGroup(group: SetGroup): String {
        val loadPrefix = formatLoadPrefix(group.load)
        val repsPart = formatReps(group.sets, group.reps)
        return when {
            loadPrefix.isEmpty() -> repsPart
            repsPart.isEmpty() -> loadPrefix
            else -> "$loadPrefix $repsPart"
        }
    }

    fun formatSetGroupCapsule(group: SetGroup): String {
        val loadPrefix = formatLoadPrefix(group.load)
        val repsPart = when (val reps = group.reps) {
            is RepsSpec.Uniform -> "${reps.reps}次 ${group.sets}组"
            is RepsSpec.PerSet -> "${reps.counts.joinToString("/")}次 ${group.sets}组"
        }
        return if (loadPrefix.isEmpty()) repsPart else "$loadPrefix / $repsPart"
    }

    fun formatExerciseSummary(entry: ExerciseEntry): String =
        entry.groups.joinToString(" + ") { formatSetGroup(it) }

    fun formatExerciseLine(entry: ExerciseEntry): String =
        "- **${entry.canonicalName}**：${formatExerciseSummary(entry)}"

    fun formatDraft(draft: DiaryDraft): String {
        val frontmatter = buildFrontmatter(draft)
        val bodyLines = buildBodyLines(draft)

        if (frontmatter == null && bodyLines.isEmpty()) {
            return ""
        }

        val sb = StringBuilder()
        if (frontmatter != null) {
            sb.append(frontmatter)
            if (bodyLines.isNotEmpty()) {
                sb.append("\n\n")
            }
        }
        if (bodyLines.isNotEmpty()) {
            sb.append(bodyLines.joinToString("\n"))
        }
        sb.append('\n')
        return sb.toString()
    }

    fun mergeIntoExisting(existingContent: String, draft: DiaryDraft): String {
        val newBodyLines = buildManagedBodyLines(draft)
        if (newBodyLines.isEmpty()) return existingContent

        val existingLineSet = existingContent
            .lineSequence()
            .map { it.trimEnd('\r') }
            .toSet()

        val linesToAppend = newBodyLines.filter { it !in existingLineSet }
        if (linesToAppend.isEmpty()) return existingContent

        val appendedBlock = linesToAppend.joinToString("\n")
        return when {
            existingContent.isEmpty() -> "$appendedBlock\n"
            existingContent.endsWith("\n") -> "$existingContent$appendedBlock\n"
            else -> "$existingContent\n$appendedBlock\n"
        }
    }

    fun appendReview(existingContent: String, reviewDate: DiaryDate, text: String): String {
        val normalized = text.trim()
            .replace("\r\n", "\n")
            .replace("\r", "\n")
            .replace("\n", " ")
        if (normalized.isEmpty()) return existingContent

        val reviewLine = "- 回顾（${reviewDate.iso}）：$normalized"
        return when {
            existingContent.isEmpty() -> "$reviewLine\n"
            existingContent.endsWith("\n") -> "$existingContent$reviewLine\n"
            else -> "$existingContent\n$reviewLine\n"
        }
    }

    private fun buildFrontmatter(draft: DiaryDraft): String? {
        val tag = draft.focus?.tag?.trim().orEmpty()
        val mood = draft.mood?.trim().orEmpty()
        val extras = draft.extraFrontmatterLines.filter { it.isNotBlank() }

        if (tag.isEmpty() && mood.isEmpty() && extras.isEmpty()) return null

        val lines = buildList {
            add("---")
            if (tag.isNotEmpty()) {
                add("tags:")
                add("  - $tag")
            }
            if (mood.isNotEmpty()) {
                add("mood: $mood")
            }
            extras.forEach { add(it) }
            add("---")
        }
        return lines.joinToString("\n")
    }

    private fun buildBodyLines(draft: DiaryDraft): List<String> = buildList {
        addAll(buildManagedBodyLines(draft))
        draft.preservedExternalLines.forEach { line ->
            if (line.isNotBlank()) add(line)
        }
    }

    private fun buildManagedBodyLines(draft: DiaryDraft): List<String> = buildList {
        draft.note
            .replace("\r\n", "\n")
            .replace("\r", "\n")
            .lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .forEach { line ->
                add("- $line")
            }
        draft.exercises.forEach { entry ->
            add(formatExerciseLine(entry))
        }
    }

    fun formatLoadPrefix(load: Load): String = when (load) {
        Load.Bodyweight -> "自重"
        is Load.Weighted -> {
            val unitSuffix = when (load.unit) {
                WeightUnit.KG -> "kg"
                WeightUnit.LB -> "lb"
            }
            val weightText = "${formatNumber(load.amount)}$unitSuffix"
            when (load.basis) {
                WeightBasis.TOTAL -> weightText
                WeightBasis.PER_SIDE -> "单边 $weightText"
                WeightBasis.ADDED, WeightBasis.BODYWEIGHT -> {
                    if (load.amount <= 0.0) "自重" else "自重+$weightText"
                }
                WeightBasis.ASSISTED -> "辅助 $weightText"
            }
        }
    }

    private fun formatReps(sets: Int, reps: RepsSpec): String = when (reps) {
        is RepsSpec.Uniform -> "${sets}×${reps.reps}"
        is RepsSpec.PerSet -> reps.counts.joinToString("/")
    }
}
