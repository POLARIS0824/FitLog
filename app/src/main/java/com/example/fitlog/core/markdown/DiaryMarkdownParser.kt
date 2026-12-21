package com.example.fitlog.core.markdown

import com.example.fitlog.core.model.DiaryDate
import com.example.fitlog.core.model.DiaryDraft
import com.example.fitlog.core.model.ExerciseDefinition
import com.example.fitlog.core.model.ExerciseEntry
import com.example.fitlog.core.model.ExerciseId
import com.example.fitlog.core.model.Load
import com.example.fitlog.core.model.MarkdownParseWarning
import com.example.fitlog.core.model.RepsSpec
import com.example.fitlog.core.model.SetGroup
import com.example.fitlog.core.model.TrainingFocus
import com.example.fitlog.core.model.WeightBasis
import com.example.fitlog.core.model.WeightUnit
import com.example.fitlog.core.model.normalizeLookupKey
import java.util.UUID

object DiaryMarkdownParser {

    private val EXERCISE_LINE = Regex("""^[-*+]\s+\*\*(.+?)\*\*[：:]\s*(.+)$""")
    private val REVIEW_LINE = Regex("""^[-*]\s+回顾（\d{4}-\d{2}-\d{2}）[：:].*$""")
    private val TASK_LIST_LINE = Regex("""^[-*]\s+\[[ xX]\](?:\s+.*)?$""")
    private val MARKDOWN_HEADING = Regex("""^#{1,6}(?:\s.*|$)""")
    private val GROUP_SETS_PER_SET_REPS = Regex("""^(.*?)(?<!\d)(\d+)\s*(?:×|x|X|\*|✖️|✖|✕)\s*(\d+(?:/\d+)+)$""")
    private val GROUP_UNIFORM_REPS = Regex("""^(.*?)(?<!\d)(\d+)\s*(?:×|x|X|\*|✖️|✖|✕)\s*(\d+)$""")
    private val GROUP_PER_SET_REPS = Regex("""^(.*?)(?<!\d)(\d+(?:/\d+)+)$""")
    private val GROUP_SINGLE_REP = Regex("""^(.*?)(?<!\d)(\d+)$""")
    private val WEIGHT_ONLY = Regex("""^(\d+(?:\.\d+)?)\s*(kg|lb)$""", RegexOption.IGNORE_CASE)
    private val BODYWEIGHT_ADDED = Regex("""^(?:自重|徒手)\s*(?:\+|➕|＋)\s*(\d+(?:\.\d+)?)\s*(kg|lb)$""", RegexOption.IGNORE_CASE)
    private val BAR_ADDED_WEIGHT = Regex("""^(?:弯杆|直杆|曲杆|ez杆|杠铃杆|空杆)\s*(?:\+|➕|＋)\s*(\d+(?:\.\d+)?)\s*(kg|lb)$""", RegexOption.IGNORE_CASE)
    private val PREFIXED_WEIGHT = Regex("""^(单边|每边|单手|负重|辅助|减重|总重|双边)\s*(\d+(?:\.\d+)?)\s*(kg|lb)$""", RegexOption.IGNORE_CASE)
    private val TRAILING_ANNOTATION = Regex("""\s*[（(][^）()]{1,16}[）)]\s*$""")
    private val INLINE_WEIGHT_UNCERTAINTY = Regex("""(?<=(?:kg|lb))\s*[（(]\s*[?？]\s*[）)]""", RegexOption.IGNORE_CASE)
    private val WORKOUT_SUMMARY_HINT = Regex("""(?:kg|lb|×|✖|✕|➕|组|次|自重|徒手|单边|每边|单手|负重|辅助|减重|总重|双边|力竭|弯杆|直杆|ez杆|计数)""", RegexOption.IGNORE_CASE)
    private val PLUS_KEEP_PREFIXES = listOf("自重", "徒手", "弯杆", "直杆", "曲杆", "ez杆", "EZ杆", "杠铃杆", "空杆")

    private sealed interface ParsedSegment {
        val load: Load

        data class FullGroup(val group: SetGroup) : ParsedSegment {
            override val load: Load get() = group.load
        }

        data class SingleRep(override val load: Load, val reps: Int) : ParsedSegment
    }

    fun parse(
        date: DiaryDate,
        raw: String,
        catalog: List<ExerciseDefinition> = emptyList(),
    ): DiaryDraft {
        val normalized = raw
            .removePrefix("\uFEFF")
            .replace("\r\n", "\n")
            .replace("\r", "\n")
        if (normalized.isBlank()) {
            return DiaryDraft(date = date)
        }

        val lines = normalized.split('\n')
        var bodyStartIndex = 0
        var focus: TrainingFocus? = null
        val extraTags = mutableListOf<String>()
        val extraFrontmatter = mutableListOf<String>()

        if (lines.firstOrNull()?.trim() == "---") {
            val endIndex = (1 until lines.size).firstOrNull { idx ->
                val trimmed = lines[idx].trim()
                trimmed == "---" || trimmed == "..."
            }
            if (endIndex != null) {
                val fmLines = lines.subList(1, endIndex)
                val parsedFm = parseFrontmatter(fmLines)
                focus = parsedFm.focus
                extraTags += parsedFm.extraTags
                extraFrontmatter += parsedFm.extras
                bodyStartIndex = endIndex + 1
            }
        }

        val sentinelStartIdx = (bodyStartIndex until lines.size)
            .firstOrNull { lines[it].trim() == DiaryMarkdownFormatter.WORKOUT_START_MARKER }
        val sentinelEndIdx = if (sentinelStartIdx != null) {
            ((sentinelStartIdx + 1) until lines.size)
                .firstOrNull { lines[it].trim() == DiaryMarkdownFormatter.WORKOUT_END_MARKER }
        } else {
            null
        }
        val hasValidSentinel = sentinelStartIdx != null && sentinelEndIdx != null

        val exercises = mutableListOf<ExerciseEntry>()
        val noteLines = mutableListOf<String>()
        val preserved = mutableListOf<String>()
        val warnings = mutableListOf<MarkdownParseWarning>()

        var seenHeading = false

        for (idx in bodyStartIndex until lines.size) {
            val line = lines[idx]
            val trimmed = line.trim()
            if (trimmed.isEmpty()) continue

            if (hasValidSentinel) {
                if (idx == sentinelStartIdx || idx == sentinelEndIdx) continue
                if (idx in (sentinelStartIdx + 1) until sentinelEndIdx) {
                    parseExerciseLine(
                        trimmed = trimmed,
                        lineIndex = idx,
                        catalog = catalog,
                        exercises = exercises,
                        warnings = warnings,
                    )
                    continue
                }

                if (isMarkdownHeading(trimmed)) {
                    seenHeading = true
                    preserved += line.trimEnd()
                    continue
                }

                if (REVIEW_LINE.matches(trimmed) || EXERCISE_LINE.matches(trimmed)) {
                    preserved += line.trimEnd()
                    continue
                }

                if (!seenHeading && isManagedNoteLine(line)) {
                    noteLines += extractNoteText(trimmed)
                    continue
                }

                preserved += line.trimEnd()
            } else {
                if (isMarkdownHeading(trimmed)) {
                    seenHeading = true
                    preserved += line.trimEnd()
                    continue
                }

                val exerciseMatch = EXERCISE_LINE.matchEntire(trimmed)
                if (exerciseMatch != null) {
                    val parsedEntry = parseExerciseMatch(exerciseMatch, idx, catalog)
                    if (parsedEntry != null) {
                        exercises += parsedEntry
                    } else {
                        val candidateName = exerciseMatch.groupValues[1].trim()
                        val candidateSummary = exerciseMatch.groupValues[2].trim()
                        val looksLikeWorkout = seenHeading ||
                            matchesCatalog(candidateName, catalog) != null ||
                            WORKOUT_SUMMARY_HINT.containsMatchIn(candidateSummary)
                        if (looksLikeWorkout) {
                            warnings += MarkdownParseWarning(
                                lineNumber = idx + 1,
                                rawLine = trimmed,
                                reason = "无法解析动作组次格式",
                            )
                        }
                        preserved += line.trimEnd()
                    }
                    continue
                }

                if (REVIEW_LINE.matches(trimmed)) {
                    preserved += trimmed
                    continue
                }

                if (!seenHeading && isManagedNoteLine(line)) {
                    noteLines += extractNoteText(trimmed)
                    continue
                }

                preserved += line.trimEnd()
            }
        }

        return DiaryDraft(
            date = date,
            focus = focus,
            exercises = exercises,
            note = noteLines.joinToString("\n"),
            extraTags = extraTags,
            extraFrontmatterLines = extraFrontmatter,
            preservedExternalLines = preserved,
            sourceMarkdown = normalized,
            parseWarnings = warnings,
        )
    }

    internal fun isValidExerciseLine(trimmedLine: String): Boolean {
        val match = EXERCISE_LINE.matchEntire(trimmedLine) ?: return false
        return parseGroups(match.groupValues[2].trim()).isNotEmpty()
    }

    internal fun isMarkdownHeading(trimmedLine: String): Boolean =
        MARKDOWN_HEADING.matches(trimmedLine)

    internal fun isManagedNoteLine(rawLine: String): Boolean {
        if (rawLine.firstOrNull()?.isWhitespace() == true) return false
        val trimmedLine = rawLine.trim()
        val hasBulletPrefix = trimmedLine.startsWith("- ") || trimmedLine.startsWith("* ")
        return hasBulletPrefix &&
            !TASK_LIST_LINE.matches(trimmedLine) &&
            !REVIEW_LINE.matches(trimmedLine) &&
            !EXERCISE_LINE.matches(trimmedLine) &&
            extractNoteText(trimmedLine).isNotEmpty()
    }

    internal fun extractNoteText(trimmedLine: String): String {
        val stripped = when {
            trimmedLine.startsWith("- ") -> trimmedLine.removePrefix("- ")
            trimmedLine.startsWith("* ") -> trimmedLine.removePrefix("* ")
            else -> trimmedLine
        }
        return stripped.trim().removePrefix("\u200B")
    }

    private fun matchesCatalog(
        name: String,
        catalog: List<ExerciseDefinition>,
    ): ExerciseDefinition? {
        if (catalog.isEmpty()) return null
        val lookupKey = normalizeLookupKey(name)
        return catalog.firstOrNull { def ->
            normalizeLookupKey(def.canonicalName) == lookupKey ||
                def.aliases.any { normalizeLookupKey(it) == lookupKey }
        }
    }

    private fun parseExerciseLine(
        trimmed: String,
        lineIndex: Int,
        catalog: List<ExerciseDefinition>,
        exercises: MutableList<ExerciseEntry>,
        warnings: MutableList<MarkdownParseWarning>,
    ) {
        val match = EXERCISE_LINE.matchEntire(trimmed)
        if (match == null) {
            warnings += MarkdownParseWarning(
                lineNumber = lineIndex + 1,
                rawLine = trimmed,
                reason = "训练区块内存在无法识别的行格式",
            )
            return
        }
        val entry = parseExerciseMatch(match, lineIndex, catalog)
        if (entry != null) {
            exercises += entry
        } else {
            warnings += MarkdownParseWarning(
                lineNumber = lineIndex + 1,
                rawLine = trimmed,
                reason = "无法解析动作组次格式",
            )
        }
    }

    private fun parseExerciseMatch(
        match: MatchResult,
        lineIndex: Int,
        catalog: List<ExerciseDefinition>,
    ): ExerciseEntry? {
        val name = match.groupValues[1].trim()
        val summary = match.groupValues[2].trim()
        val matched = matchesCatalog(name, catalog)
        val rawGroups = parseGroups(summary)
        if (rawGroups.isEmpty()) return null

        val groups = if (matched?.defaultBasis == WeightBasis.PER_SIDE) {
            rawGroups.map { group ->
                val load = group.load
                if (load is Load.Weighted && !load.explicitTotal && load.basis == WeightBasis.TOTAL) {
                    group.copy(load = load.copy(basis = WeightBasis.PER_SIDE))
                } else {
                    group
                }
            }
        } else {
            rawGroups
        }

        val canonicalName = matched?.canonicalName ?: name
        return ExerciseEntry(
            localId = UUID.randomUUID().toString(),
            exerciseId = matched?.id ?: ExerciseId("parsed_${name.hashCode()}"),
            canonicalName = canonicalName,
            groups = groups,
            sourceName = name.takeIf { it != canonicalName },
            sourceLineIndex = lineIndex,
        )
    }

    private data class ParsedFrontmatter(
        val focus: TrainingFocus?,
        val extraTags: List<String>,
        val extras: List<String>,
    )

    private fun parseFrontmatter(lines: List<String>): ParsedFrontmatter {
        var focus: TrainingFocus? = null
        val extraTags = mutableListOf<String>()
        val extras = mutableListOf<String>()
        var inTagsList = false

        fun recordTag(rawTag: String) {
            val value = unescapeYamlScalar(rawTag)
            if (value.isEmpty()) return
            if (focus == null) {
                focus = TrainingFocus.fromTag(value)
            } else {
                extraTags += value
            }
        }

        for (rawLine in lines) {
            val trimmed = rawLine.trim()
            if (trimmed.isEmpty()) continue

            if (inTagsList) {
                if (trimmed.startsWith("- ")) {
                    recordTag(trimmed.removePrefix("- ").trim())
                    continue
                } else if (trimmed.startsWith("#")) {
                    extras += rawLine
                    continue
                } else {
                    inTagsList = false
                }
            }

            when {
                trimmed == "tags:" -> {
                    inTagsList = true
                }
                trimmed.startsWith("tags:") -> {
                    val value = trimmed.removePrefix("tags:").trim()
                    if (value.startsWith("[") && value.endsWith("]")) {
                        val inner = value.substring(1, value.length - 1)
                        splitYamlInlineList(inner).forEach { recordTag(it) }
                    } else if (value.isNotEmpty()) {
                        recordTag(value)
                    }
                }
                else -> extras += rawLine
            }
        }

        return ParsedFrontmatter(
            focus = focus,
            extraTags = extraTags,
            extras = extras,
        )
    }

    private fun splitYamlInlineList(inner: String): List<String> {
        val items = mutableListOf<String>()
        val current = StringBuilder()
        var inDouble = false
        var inSingle = false
        var escaped = false

        for (ch in inner) {
            when {
                escaped -> {
                    current.append(ch)
                    escaped = false
                }
                inDouble -> {
                    if (ch == '\\') {
                        current.append(ch)
                        escaped = true
                    } else {
                        if (ch == '"') inDouble = false
                        current.append(ch)
                    }
                }
                inSingle -> {
                    if (ch == '\'') inSingle = false
                    current.append(ch)
                }
                ch == '"' -> {
                    inDouble = true
                    current.append(ch)
                }
                ch == '\'' -> {
                    inSingle = true
                    current.append(ch)
                }
                ch == ',' -> {
                    items += current.toString().trim()
                    current.clear()
                }
                else -> current.append(ch)
            }
        }
        val tail = current.toString().trim()
        if (tail.isNotEmpty()) {
            items += tail
        }
        return items
    }

    internal fun unescapeYamlScalar(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.length >= 2 && trimmed.startsWith('"') && trimmed.endsWith('"')) {
            val inner = trimmed.substring(1, trimmed.length - 1)
            val sb = StringBuilder(inner.length)
            var i = 0
            while (i < inner.length) {
                val ch = inner[i]
                if (ch == '\\' && i + 1 < inner.length) {
                    when (val next = inner[i + 1]) {
                        '\\' -> sb.append('\\')
                        '"' -> sb.append('"')
                        'n' -> sb.append('\n')
                        'r' -> sb.append('\r')
                        't' -> sb.append('\t')
                        else -> sb.append(next)
                    }
                    i += 2
                } else {
                    sb.append(ch)
                    i += 1
                }
            }
            return sb.toString()
        }
        if (trimmed.length >= 2 && trimmed.startsWith('\'') && trimmed.endsWith('\'')) {
            return trimmed.substring(1, trimmed.length - 1).replace("''", "'")
        }
        return trimmed
    }

    private fun parseGroups(summary: String): List<SetGroup> {
        val cleaned = sanitizeSummary(summary)
        if (cleaned.isEmpty()) return emptyList()
        val rawSegments = splitGroupSegments(cleaned)
        val segments = if (rawSegments.size > 1 && rawSegments.last().isEmpty()) {
            rawSegments.dropLast(1)
        } else {
            rawSegments
        }
        if (segments.isEmpty()) return emptyList()

        val allowBareSingleRep = segments.size >= 2
        val parsedSegments = ArrayList<ParsedSegment>(segments.size)
        var lastLoad: Load? = null

        for (segment in segments) {
            val parsed = parseSegment(
                raw = segment,
                inheritedLoad = lastLoad,
                allowBareSingleRep = allowBareSingleRep,
            ) ?: return emptyList()
            lastLoad = parsed.load
            parsedSegments += parsed
        }

        return coalesceParsedSegments(parsedSegments)
    }

    private fun sanitizeSummary(summary: String): String {
        var cleaned = summary.trim()
        cleaned = INLINE_WEIGHT_UNCERTAINTY.replace(cleaned, "")
        cleaned = TRAILING_ANNOTATION.replace(cleaned, "").trim()
        return cleaned
    }

    private fun splitGroupSegments(summary: String): List<String> {
        val segments = mutableListOf<String>()
        val current = StringBuilder()
        var idx = 0
        while (idx < summary.length) {
            val ch = summary[idx]
            val isPlusSeparator = ch == '+' || ch == '\u2795' || ch == '\uFF0B'
            if (isPlusSeparator) {
                val before = current.toString().trimEnd()
                val keepPlus = PLUS_KEEP_PREFIXES.any { prefix ->
                    before.endsWith(prefix, ignoreCase = true)
                }
                if (keepPlus) {
                    current.append(ch)
                } else {
                    segments += current.toString().trim()
                    current.clear()
                }
                idx += 1
                if (idx < summary.length && summary[idx] == '\uFE0F') {
                    idx += 1
                }
            } else {
                current.append(ch)
                idx += 1
            }
        }
        segments += current.toString().trim()
        return segments
    }

    private fun parseSegment(
        raw: String,
        inheritedLoad: Load?,
        allowBareSingleRep: Boolean,
    ): ParsedSegment? {
        if (raw.isEmpty()) return null

        GROUP_SETS_PER_SET_REPS.matchEntire(raw)?.let { match ->
            val loadPart = match.groupValues[1].trim()
            val sets = match.groupValues[2].toIntOrNull() ?: return null
            val parts = match.groupValues[3].split('/')
            val counts = parts.mapNotNull { it.toIntOrNull() }.filter { it > 0 }
            if (sets <= 0 || counts.size != parts.size || counts.size < 2) return null
            val load = parseLoad(loadPart, inheritedLoad) ?: return null
            return ParsedSegment.FullGroup(
                SetGroup(load = load, sets = counts.size, reps = RepsSpec.PerSet(counts)),
            )
        }

        GROUP_UNIFORM_REPS.matchEntire(raw)?.let { match ->
            val loadPart = match.groupValues[1].trim()
            val sets = match.groupValues[2].toIntOrNull() ?: return null
            val reps = match.groupValues[3].toIntOrNull() ?: return null
            if (sets <= 0 || reps <= 0) return null
            val load = parseLoad(loadPart, inheritedLoad) ?: return null
            return ParsedSegment.FullGroup(
                SetGroup(load = load, sets = sets, reps = RepsSpec.Uniform(reps)),
            )
        }

        GROUP_PER_SET_REPS.matchEntire(raw)?.let { match ->
            val loadPart = match.groupValues[1].trim()
            val parts = match.groupValues[2].split('/')
            val counts = parts.mapNotNull { it.toIntOrNull() }.filter { it > 0 }
            if (counts.size != parts.size || counts.isEmpty()) return null
            val load = parseLoad(loadPart, inheritedLoad) ?: return null
            return ParsedSegment.FullGroup(
                SetGroup(load = load, sets = counts.size, reps = RepsSpec.PerSet(counts)),
            )
        }

        if (allowBareSingleRep) {
            GROUP_SINGLE_REP.matchEntire(raw)?.let { match ->
                val loadPart = match.groupValues[1].trim()
                val reps = match.groupValues[2].toIntOrNull() ?: return null
                if (reps <= 0) return null
                val load = parseLoad(loadPart, inheritedLoad) ?: return null
                return ParsedSegment.SingleRep(load = load, reps = reps)
            }
        }

        return null
    }

    private fun coalesceParsedSegments(segments: List<ParsedSegment>): List<SetGroup> {
        val result = ArrayList<SetGroup>(segments.size)
        var i = 0
        while (i < segments.size) {
            when (val current = segments[i]) {
                is ParsedSegment.FullGroup -> {
                    result += current.group
                    i += 1
                }
                is ParsedSegment.SingleRep -> {
                    val runLoad = current.load
                    val counts = mutableListOf(current.reps)
                    var j = i + 1
                    while (j < segments.size) {
                        val next = segments[j]
                        if (next is ParsedSegment.SingleRep && next.load == runLoad) {
                            counts += next.reps
                            j += 1
                        } else {
                            break
                        }
                    }
                    result += if (counts.size == 1) {
                        SetGroup(load = runLoad, sets = 1, reps = RepsSpec.Uniform(counts[0]))
                    } else if (counts.distinct().size == 1) {
                        SetGroup(load = runLoad, sets = counts.size, reps = RepsSpec.Uniform(counts[0]))
                    } else {
                        SetGroup(load = runLoad, sets = counts.size, reps = RepsSpec.PerSet(counts))
                    }
                    i = j
                }
            }
        }
        return result
    }

    private fun parseLoad(rawLoad: String, inheritedLoad: Load?): Load? {
        val trimmed = rawLoad.trim()
        if (trimmed.isEmpty()) {
            return inheritedLoad ?: Load.Bodyweight
        }
        if (trimmed == "自重" || trimmed == "徒手") {
            return Load.Bodyweight
        }

        BODYWEIGHT_ADDED.matchEntire(trimmed)?.let { match ->
            val amount = match.groupValues[1].toDoubleOrNull() ?: return null
            val unit = parseUnit(match.groupValues[2])
            return if (amount <= 0.0) {
                Load.Bodyweight
            } else {
                Load.Weighted(amount = amount, unit = unit, basis = WeightBasis.ADDED)
            }
        }

        BAR_ADDED_WEIGHT.matchEntire(trimmed)?.let { match ->
            val amount = match.groupValues[1].toDoubleOrNull() ?: return null
            val unit = parseUnit(match.groupValues[2])
            return Load.Weighted(amount = amount, unit = unit, basis = WeightBasis.ADDED)
        }

        WEIGHT_ONLY.matchEntire(trimmed)?.let { match ->
            val amount = match.groupValues[1].toDoubleOrNull() ?: return null
            val unit = parseUnit(match.groupValues[2])
            return Load.Weighted(amount = amount, unit = unit, basis = WeightBasis.TOTAL)
        }

        PREFIXED_WEIGHT.matchEntire(trimmed)?.let { match ->
            val prefix = match.groupValues[1]
            val amount = match.groupValues[2].toDoubleOrNull() ?: return null
            val unit = parseUnit(match.groupValues[3])
            return when (prefix) {
                "单边", "每边", "单手" -> Load.Weighted(amount = amount, unit = unit, basis = WeightBasis.PER_SIDE)
                "负重" -> Load.Weighted(amount = amount, unit = unit, basis = WeightBasis.ADDED)
                "辅助", "减重" -> Load.Weighted(amount = amount, unit = unit, basis = WeightBasis.ASSISTED)
                "总重", "双边" -> Load.Weighted(
                    amount = amount,
                    unit = unit,
                    basis = WeightBasis.TOTAL,
                    explicitTotal = true,
                )
                else -> null
            }
        }

        return null
    }

    private fun parseUnit(raw: String): WeightUnit =
        if (raw.equals("lb", ignoreCase = true)) WeightUnit.LB else WeightUnit.KG
}
