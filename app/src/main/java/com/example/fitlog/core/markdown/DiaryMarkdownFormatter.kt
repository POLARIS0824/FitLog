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

    const val WORKOUT_START_MARKER = "<!-- fitlog:workout:start -->"
    const val WORKOUT_END_MARKER = "<!-- fitlog:workout:end -->"

    private val YAML_SPECIAL_CHARS = setOf(':', '#', '"', '\'', '[', ']', '{', '}', ',', '\n', '\r', '\t')
    private val YAML_LEADING_INDICATOR_CHARS = setOf('-', '*', '&', '!', '?', '|', '>', '%', '@', '`', ',')
    private val YAML_LITERAL_KEYWORDS = setOf("true", "false", "null", "~")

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
        "- **${entry.displayName}**：${formatExerciseSummary(entry)}"

    fun formatDraft(draft: DiaryDraft): String {
        val source = draft.sourceMarkdown
        if (source != null) {
            return patchSourceMarkdown(draft, source)
        }

        val frontmatter = buildFrontmatter(draft)
        val bodyLines = buildFreshBodyLines(draft)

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

    fun patchIntoExisting(existingContent: String, draft: DiaryDraft): String =
        patchSourceMarkdown(draft, existingContent)

    fun mergeIntoExisting(existingContent: String, draft: DiaryDraft): String {
        val existingLineSet = existingContent
            .lineSequence()
            .map { it.trimEnd('\r') }
            .toSet()

        val normalizedExisting = existingContent.replace("\r\n", "\n").replace("\r", "\n")
        val existingLines = normalizedExisting.split('\n').let { list ->
            if (list.isNotEmpty() && list.last().isEmpty()) list.dropLast(1) else list
        }
        val sentinelStart = existingLines.indexOfFirst { it.trim() == WORKOUT_START_MARKER }
        val sentinelEnd = if (sentinelStart >= 0) {
            existingLines.indexOfFirst { it.trim() == WORKOUT_END_MARKER }.takeIf { it > sentinelStart }
        } else {
            null
        }

        if (sentinelEnd != null) {
            val newExerciseLines = draft.exercises
                .map { formatExerciseLine(it) }
                .filter { it !in existingLineSet }
            val newNoteLines = formatNoteLines(draft.note).filter { it !in existingLineSet }
            if (newExerciseLines.isEmpty() && newNoteLines.isEmpty()) return existingContent

            val merged = buildList {
                addAll(existingLines.subList(0, sentinelEnd))
                addAll(newExerciseLines)
                addAll(existingLines.subList(sentinelEnd, existingLines.size))
                addAll(newNoteLines)
            }
            return merged.joinToString("\n") + "\n"
        }

        val newBodyLines = buildManagedBodyLines(draft)
        if (newBodyLines.isEmpty()) return existingContent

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

    internal fun formatYamlScalar(value: String): String {
        val needsQuoting = value.isEmpty() ||
            value.first().isWhitespace() ||
            value.last().isWhitespace() ||
            value.first() in YAML_LEADING_INDICATOR_CHARS ||
            value.lowercase() in YAML_LITERAL_KEYWORDS ||
            value.any { it in YAML_SPECIAL_CHARS }
        if (!needsQuoting) return value
        val escaped = value
            .replace("\\", "\\\\")
            .replace("\"", "\\\"")
            .replace("\n", "\\n")
            .replace("\r", "\\r")
            .replace("\t", "\\t")
        return "\"$escaped\""
    }

    private fun patchSourceMarkdown(draft: DiaryDraft, source: String): String {
        val normalized = source
            .removePrefix("\uFEFF")
            .replace("\r\n", "\n")
            .replace("\r", "\n")
        val rawLines = normalized.split('\n')
        val lines = if (normalized.endsWith("\n") && rawLines.lastOrNull() == "") {
            rawLines.dropLast(1)
        } else {
            rawLines
        }

        val fmEndIndex = if (lines.firstOrNull()?.trim() == "---") {
            (1 until lines.size).firstOrNull { idx ->
                val t = lines[idx].trim()
                t == "---" || t == "..."
            }
        } else {
            null
        }
        val bodyStartIndex = if (fmEndIndex != null) fmEndIndex + 1 else 0
        val bodyLines = lines.subList(bodyStartIndex, lines.size)

        val sentinelStart = bodyLines.indexOfFirst { it.trim() == WORKOUT_START_MARKER }.takeIf { it >= 0 }
        val sentinelEnd = if (sentinelStart != null) {
            ((sentinelStart + 1) until bodyLines.size)
                .firstOrNull { bodyLines[it].trim() == WORKOUT_END_MARKER }
        } else {
            null
        }

        val exercisePatchedBodyLines = if (sentinelStart != null && sentinelEnd != null) {
            patchSentinelBody(bodyLines, bodyStartIndex, sentinelStart, sentinelEnd, draft.exercises)
        } else {
            patchLegacyBody(bodyLines, bodyStartIndex, draft.exercises)
        }
        val patchedBodyLines = patchNoteLinesIfChanged(exercisePatchedBodyLines, draft.note)

        val newFrontmatter = buildFrontmatter(draft)
        return assembleDocument(
            frontmatter = newFrontmatter,
            hadFrontmatter = fmEndIndex != null,
            bodyLines = patchedBodyLines,
        )
    }

    private fun patchNoteLinesIfChanged(bodyLines: List<String>, note: String): List<String> {
        val sentinelStart = bodyLines.indexOfFirst { it.trim() == WORKOUT_START_MARKER }.takeIf { it >= 0 }
        val sentinelEnd = if (sentinelStart != null) {
            ((sentinelStart + 1) until bodyLines.size)
                .firstOrNull { bodyLines[it].trim() == WORKOUT_END_MARKER }
        } else {
            null
        }
        val sentinelRange = if (sentinelStart != null && sentinelEnd != null) {
            sentinelStart..sentinelEnd
        } else {
            null
        }

        val firstHeadingIdx = bodyLines.indices.firstOrNull { idx ->
            (sentinelRange == null || idx !in sentinelRange) &&
                DiaryMarkdownParser.isMarkdownHeading(bodyLines[idx].trim())
        } ?: bodyLines.size

        val existingNoteIndices = (0 until firstHeadingIdx).filter { idx ->
            (sentinelRange == null || idx !in sentinelRange) &&
                DiaryMarkdownParser.isManagedNoteLine(bodyLines[idx])
        }
        val existingNoteTexts = existingNoteIndices.map { idx ->
            DiaryMarkdownParser.extractNoteText(bodyLines[idx].trim())
        }
        val desiredNoteTexts = note
            .replace("\r\n", "\n")
            .replace("\r", "\n")
            .lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .map {
                when {
                    it.startsWith("- ") -> it.removePrefix("- ").trim()
                    it.startsWith("* ") -> it.removePrefix("* ").trim()
                    else -> it
                }
            }
            .filter { it.isNotEmpty() }
            .toList()

        if (existingNoteTexts == desiredNoteTexts) {
            return bodyLines
        }

        val formattedNotes = formatNoteLines(note)
        if (existingNoteIndices.isNotEmpty()) {
            val hasInterleavedIndented = existingNoteIndices.zipWithNext().any { (a, b) ->
                ((a + 1) until b).any { mid ->
                    bodyLines[mid].firstOrNull()?.isWhitespace() == true && bodyLines[mid].isNotBlank()
                }
            }
            if (hasInterleavedIndented) {
                val replacements = mutableMapOf<Int, String>()
                val extraNotes = mutableListOf<String>()
                formattedNotes.forEachIndexed { slotIdx, line ->
                    if (slotIdx < existingNoteIndices.size) {
                        replacements[existingNoteIndices[slotIdx]] = line
                    } else {
                        extraNotes += line
                    }
                }
                val lastNoteIdx = existingNoteIndices.last()
                val noteIndexSet = existingNoteIndices.toSet()
                return buildList {
                    for (idx in bodyLines.indices) {
                        if (idx in noteIndexSet) {
                            replacements[idx]?.let { add(it) }
                            if (idx == lastNoteIdx && extraNotes.isNotEmpty()) {
                                addAll(extraNotes)
                            }
                        } else {
                            add(bodyLines[idx])
                        }
                    }
                }
            }
            val firstNoteIdx = existingNoteIndices.first()
            val noteIndexSet = existingNoteIndices.toSet()
            return buildList {
                for (idx in bodyLines.indices) {
                    if (idx == firstNoteIdx) {
                        addAll(formattedNotes)
                    } else if (idx !in noteIndexSet) {
                        add(bodyLines[idx])
                    }
                }
            }
        }

        val firstExerciseIdx = bodyLines.indexOfFirst { DiaryMarkdownParser.isValidExerciseLine(it.trim()) }
            .takeIf { it >= 0 }
        val insertIdx = listOfNotNull(sentinelStart, firstExerciseIdx, firstHeadingIdx).minOrNull()
            ?: bodyLines.size
        return buildList {
            addAll(bodyLines.subList(0, insertIdx))
            addAll(formattedNotes)
            addAll(bodyLines.subList(insertIdx, bodyLines.size))
        }
    }

    private fun patchSentinelBody(
        bodyLines: List<String>,
        bodyStartIndex: Int,
        sentinelStart: Int,
        sentinelEnd: Int,
        exercises: List<ExerciseEntry>,
    ): List<String> {
        val before = bodyLines.subList(0, sentinelStart)
        val after = bodyLines.subList(sentinelEnd + 1, bodyLines.size)
        val innerIndices = (sentinelStart + 1) until sentinelEnd

        val originalExerciseIndices = innerIndices
            .filter { idx -> DiaryMarkdownParser.isValidExerciseLine(bodyLines[idx].trim()) }
        val originalExerciseIndexSet = originalExerciseIndices.toSet()
        val matchedSourceIndices = exercises.mapNotNull { entry ->
            entry.sourceLineIndex?.minus(bodyStartIndex)?.takeIf { it in originalExerciseIndexSet }
        }
        val isReordered = matchedSourceIndices.zipWithNext().any { (a, b) -> a > b }
        val replacements = mutableMapOf<Int, String>()
        val extraLines = mutableListOf<String>()

        if (isReordered) {
            val desiredLines = exercises.map { formatExerciseLine(it) }
            for ((slotIdx, line) in desiredLines.withIndex()) {
                if (slotIdx < originalExerciseIndices.size) {
                    replacements[originalExerciseIndices[slotIdx]] = line
                } else {
                    extraLines += line
                }
            }
        } else {
            for (entry in exercises) {
                val bodyIdx = entry.sourceLineIndex?.minus(bodyStartIndex)
                if (bodyIdx != null && bodyIdx in originalExerciseIndexSet && bodyIdx !in replacements) {
                    replacements[bodyIdx] = formatExerciseLine(entry)
                } else {
                    extraLines += formatExerciseLine(entry)
                }
            }
        }

        val lastOriginalExerciseIdx = originalExerciseIndices.lastOrNull()
        val patchedInner = mutableListOf<String>()

        for (idx in innerIndices) {
            if (idx in originalExerciseIndexSet) {
                val replacement = replacements[idx]
                if (replacement != null) {
                    patchedInner += replacement
                }
                if (idx == lastOriginalExerciseIdx && extraLines.isNotEmpty()) {
                    patchedInner += extraLines
                }
            } else {
                val line = bodyLines[idx]
                if (line.isBlank() && patchedInner.lastOrNull()?.isBlank() == true && idx > sentinelStart + 1 && (idx - 1) in originalExerciseIndexSet && (idx - 1) !in replacements) {
                    continue
                }
                patchedInner += line
            }
        }

        if (lastOriginalExerciseIdx == null && extraLines.isNotEmpty()) {
            patchedInner += extraLines
        }

        if (exercises.isEmpty() && patchedInner.none { it.isNotBlank() }) {
            val trimmedAfter = if (before.lastOrNull()?.isBlank() == true && after.firstOrNull()?.isBlank() == true) {
                after.drop(1)
            } else {
                after
            }
            return before + trimmedAfter
        }

        return buildList {
            addAll(before)
            add(WORKOUT_START_MARKER)
            addAll(patchedInner)
            add(WORKOUT_END_MARKER)
            addAll(after)
        }
    }

    private fun patchLegacyBody(
        bodyLines: List<String>,
        bodyStartIndex: Int,
        exercises: List<ExerciseEntry>,
    ): List<String> {
        val originalExerciseIndices = bodyLines.indices
            .filter { idx -> DiaryMarkdownParser.isValidExerciseLine(bodyLines[idx].trim()) }
        val originalExerciseIndexSet = originalExerciseIndices.toSet()
        val matchedSourceIndices = exercises.mapNotNull { entry ->
            entry.sourceLineIndex?.minus(bodyStartIndex)?.takeIf { it in originalExerciseIndexSet }
        }
        val isReordered = matchedSourceIndices.zipWithNext().any { (a, b) -> a > b }
        val replacements = mutableMapOf<Int, String>()
        val extraLines = mutableListOf<String>()

        if (isReordered) {
            val desiredLines = exercises.map { formatExerciseLine(it) }
            for ((slotIdx, line) in desiredLines.withIndex()) {
                if (slotIdx < originalExerciseIndices.size) {
                    replacements[originalExerciseIndices[slotIdx]] = line
                } else {
                    extraLines += line
                }
            }
        } else {
            for (entry in exercises) {
                val bodyIdx = entry.sourceLineIndex?.minus(bodyStartIndex)
                if (bodyIdx != null && bodyIdx in originalExerciseIndexSet && bodyIdx !in replacements) {
                    replacements[bodyIdx] = formatExerciseLine(entry)
                } else {
                    extraLines += formatExerciseLine(entry)
                }
            }
        }

        val lastOriginalExerciseIdx = originalExerciseIndices.lastOrNull()
        val result = mutableListOf<String>()

        for (idx in bodyLines.indices) {
            if (idx in originalExerciseIndexSet) {
                val replacement = replacements[idx]
                if (replacement != null) {
                    result += replacement
                }
                if (idx == lastOriginalExerciseIdx && extraLines.isNotEmpty()) {
                    result += extraLines
                }
            } else {
                val line = bodyLines[idx]
                if (line.isBlank() && result.lastOrNull()?.isBlank() == true && idx > 0 && (idx - 1) in originalExerciseIndexSet && (idx - 1) !in replacements) {
                    continue
                }
                result += line
            }
        }

        if (lastOriginalExerciseIdx == null && extraLines.isNotEmpty()) {
            if (result.isNotEmpty() && result.last().isNotBlank()) {
                result += ""
            }
            result += WORKOUT_START_MARKER
            result += extraLines
            result += WORKOUT_END_MARKER
        }

        return result
    }

    private fun assembleDocument(
        frontmatter: String?,
        hadFrontmatter: Boolean,
        bodyLines: List<String>,
    ): String {
        val hasBodyContent = bodyLines.any { it.isNotBlank() }

        if (frontmatter == null && !hasBodyContent) {
            return ""
        }

        if (frontmatter != null) {
            if (!hasBodyContent) {
                return "$frontmatter\n"
            }
            val bodyText = bodyLines.joinToString("\n")
            return if (bodyLines.first().isBlank()) {
                "$frontmatter\n$bodyText\n"
            } else {
                "$frontmatter\n\n$bodyText\n"
            }
        }

        val cleanedBody = if (hadFrontmatter) {
            bodyLines.dropWhile { it.isBlank() }
        } else {
            bodyLines
        }
        return if (cleanedBody.isEmpty()) "" else "${cleanedBody.joinToString("\n")}\n"
    }

    private fun buildFrontmatter(draft: DiaryDraft): String? {
        val focusTag = draft.focus?.tag?.trim()?.takeIf { it.isNotEmpty() }
        val allTags = buildList {
            if (focusTag != null) add(focusTag)
            draft.extraTags.filter { it.isNotBlank() }.forEach { add(it) }
        }
        val extras = draft.extraFrontmatterLines.filter { it.isNotBlank() }

        if (allTags.isEmpty() && extras.isEmpty()) return null

        val lines = buildList {
            add("---")
            if (allTags.isNotEmpty()) {
                add("tags:")
                allTags.forEach { tag ->
                    add("  - ${formatYamlScalar(tag)}")
                }
            }
            extras.forEach { add(it) }
            add("---")
        }
        return lines.joinToString("\n")
    }

    private fun buildFreshBodyLines(draft: DiaryDraft): List<String> = buildList {
        appendNoteLines(draft.note)
        if (draft.exercises.isNotEmpty()) {
            add(WORKOUT_START_MARKER)
            draft.exercises.forEach { entry ->
                add(formatExerciseLine(entry))
            }
            add(WORKOUT_END_MARKER)
        }
        draft.preservedExternalLines.forEach { line ->
            if (line.isNotBlank()) add(line)
        }
    }

    private fun buildManagedBodyLines(draft: DiaryDraft): List<String> = buildList {
        appendNoteLines(draft.note)
        draft.exercises.forEach { entry ->
            add(formatExerciseLine(entry))
        }
    }

    private fun MutableList<String>.appendNoteLines(note: String) {
        addAll(formatNoteLines(note))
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
                WeightBasis.TOTAL -> if (load.explicitTotal) "总重 $weightText" else weightText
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
        is RepsSpec.PerSet -> if (reps.counts.size == 1) {
            "1×${reps.counts[0]}"
        } else {
            reps.counts.joinToString("/")
        }
    }

    private fun formatNoteLines(note: String): List<String> = note
        .replace("\r\n", "\n")
        .replace("\r", "\n")
        .lineSequence()
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .map { if (it.startsWith("- ")) it.removePrefix("- ").trim() else it }
        .filter { it.isNotEmpty() }
        .map { line ->
            val candidate = "- $line"
            if (DiaryMarkdownParser.isManagedNoteLine(candidate)) {
                candidate
            } else {
                "- \u200B$line"
            }
        }
        .toList()
}
