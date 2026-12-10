package com.example.fitlog.core.markdown

import com.example.fitlog.core.model.DiaryDate
import com.example.fitlog.core.model.DiaryDraft
import com.example.fitlog.core.model.ExerciseDefinition
import com.example.fitlog.core.model.ExerciseEntry
import com.example.fitlog.core.model.ExerciseId
import com.example.fitlog.core.model.Load
import com.example.fitlog.core.model.RepsSpec
import com.example.fitlog.core.model.SetGroup
import com.example.fitlog.core.model.TrainingFocus
import com.example.fitlog.core.model.WeightBasis
import com.example.fitlog.core.model.WeightUnit
import java.util.UUID

object DiaryMarkdownParser {

    private val EXERCISE_LINE = Regex("""^-\s+\*\*(.+?)\*\*[：:]\s*(.+)$""")
    private val REVIEW_LINE = Regex("""^-\s+回顾（\d{4}-\d{2}-\d{2}）[：:].*$""")
    private val UNIFORM_REPS = Regex("""^(\d+)\s*[×xX*]\s*(\d+)$""")
    private val PER_SET_REPS = Regex("""^\d+(?:/\d+)+$""")
    private val WEIGHT_TOKEN = Regex("""^(\d+(?:\.\d+)?)\s*(kg|lb)$""", RegexOption.IGNORE_CASE)
    private val BODYWEIGHT_ADDED_TOKEN = Regex("""^自重\s*\+\s*(\d+(?:\.\d+)?)\s*(kg|lb)$""", RegexOption.IGNORE_CASE)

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
        var mood: String? = null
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
                mood = parsedFm.mood
                extraFrontmatter += parsedFm.extras
                bodyStartIndex = endIndex + 1
            }
        }

        val exercises = mutableListOf<ExerciseEntry>()
        val noteLines = mutableListOf<String>()
        val preserved = mutableListOf<String>()

        for (idx in bodyStartIndex until lines.size) {
            val line = lines[idx]
            val trimmed = line.trim()
            if (trimmed.isEmpty()) continue

            val exerciseMatch = EXERCISE_LINE.matchEntire(trimmed)
            if (exerciseMatch != null) {
                val name = exerciseMatch.groupValues[1].trim()
                val summary = exerciseMatch.groupValues[2].trim()
                val groups = parseGroups(summary)
                if (groups.isNotEmpty()) {
                    val matched = catalog.firstOrNull { def ->
                        def.canonicalName.equals(name, ignoreCase = true) ||
                            def.aliases.any { it.equals(name, ignoreCase = true) }
                    }
                    exercises += ExerciseEntry(
                        localId = UUID.randomUUID().toString(),
                        exerciseId = matched?.id ?: ExerciseId("parsed_${name.hashCode()}"),
                        canonicalName = matched?.canonicalName ?: name,
                        groups = groups,
                    )
                    continue
                }
            }

            if (REVIEW_LINE.matches(trimmed)) {
                preserved += trimmed
                continue
            }

            if (trimmed.startsWith("- ")) {
                val text = trimmed.removePrefix("- ").trim()
                if (text.isNotEmpty()) {
                    noteLines += text
                }
                continue
            }

            preserved += line.trimEnd()
        }

        return DiaryDraft(
            date = date,
            focus = focus,
            mood = mood,
            exercises = exercises,
            note = noteLines.joinToString("\n"),
            extraFrontmatterLines = extraFrontmatter,
            preservedExternalLines = preserved,
        )
    }

    private data class ParsedFrontmatter(
        val focus: TrainingFocus?,
        val mood: String?,
        val extras: List<String>,
    )

    private fun parseFrontmatter(lines: List<String>): ParsedFrontmatter {
        var focus: TrainingFocus? = null
        var mood: String? = null
        val extras = mutableListOf<String>()
        var inTagsList = false

        for (rawLine in lines) {
            val trimmed = rawLine.trim()
            if (trimmed.isEmpty()) continue

            if (inTagsList) {
                if (trimmed.startsWith("- ")) {
                    val value = trimmed.removePrefix("- ").trim().trim('"', '\'')
                    if (focus == null && value.isNotEmpty()) {
                        focus = TrainingFocus.fromTag(value)
                    } else if (value.isNotEmpty()) {
                        extras += rawLine
                    }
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
                    val parsed = value
                        .removePrefix("[")
                        .removeSuffix("]")
                        .split(',')
                        .map { it.trim().trim('"', '\'') }
                        .filter { it.isNotEmpty() }
                    if (parsed.isNotEmpty() && focus == null) {
                        focus = TrainingFocus.fromTag(parsed.first())
                    }
                }
                trimmed.startsWith("mood:") -> {
                    val value = trimmed.removePrefix("mood:").trim().trim('"', '\'')
                    if (value.isNotEmpty()) {
                        mood = value
                    }
                }
                else -> extras += rawLine
            }
        }

        return ParsedFrontmatter(focus = focus, mood = mood, extras = extras)
    }

    private fun parseGroups(summary: String): List<SetGroup> =
        summary.split(" + ")
            .mapNotNull { parseSingleGroup(it.trim()) }

    private fun parseSingleGroup(raw: String): SetGroup? {
        if (raw.isEmpty()) return null
        val tokens = raw.split(Regex("""\s+""")).filter { it.isNotEmpty() }
        if (tokens.isEmpty()) return null

        val lastToken = tokens.last()
        val (sets, repsSpec) = parseRepsToken(lastToken) ?: return null
        val loadTokens = tokens.dropLast(1)
        val load = parseLoadTokens(loadTokens) ?: return null
        return SetGroup(load = load, sets = sets, reps = repsSpec)
    }

    private fun parseRepsToken(token: String): Pair<Int, RepsSpec>? {
        UNIFORM_REPS.matchEntire(token)?.let { match ->
            val sets = match.groupValues[1].toIntOrNull() ?: return null
            val reps = match.groupValues[2].toIntOrNull() ?: return null
            if (sets > 0 && reps > 0) return sets to RepsSpec.Uniform(reps)
        }
        if (PER_SET_REPS.matches(token)) {
            val counts = token.split('/').mapNotNull { it.toIntOrNull() }.filter { it > 0 }
            if (counts.isNotEmpty()) return counts.size to RepsSpec.PerSet(counts)
        }
        return null
    }

    private fun parseLoadTokens(tokens: List<String>): Load? {
        if (tokens.isEmpty()) return Load.Bodyweight
        val joined = tokens.joinToString(" ").trim()
        if (joined == "自重") return Load.Bodyweight

        BODYWEIGHT_ADDED_TOKEN.matchEntire(joined)?.let { match ->
            val amount = match.groupValues[1].toDoubleOrNull() ?: return null
            val unit = parseUnit(match.groupValues[2])
            return if (amount <= 0.0) {
                Load.Bodyweight
            } else {
                Load.Weighted(amount = amount, unit = unit, basis = WeightBasis.ADDED)
            }
        }

        if (tokens.size == 1) {
            val match = WEIGHT_TOKEN.matchEntire(tokens[0]) ?: return null
            val amount = match.groupValues[1].toDoubleOrNull() ?: return null
            val unit = parseUnit(match.groupValues[2])
            return Load.Weighted(amount = amount, unit = unit, basis = WeightBasis.TOTAL)
        }

        if (tokens.size == 2) {
            val prefix = tokens[0]
            val match = WEIGHT_TOKEN.matchEntire(tokens[1]) ?: return null
            val amount = match.groupValues[1].toDoubleOrNull() ?: return null
            val unit = parseUnit(match.groupValues[2])
            val basis = when (prefix) {
                "单边" -> WeightBasis.PER_SIDE
                "负重" -> WeightBasis.ADDED
                "辅助" -> WeightBasis.ASSISTED
                else -> return null
            }
            return Load.Weighted(amount = amount, unit = unit, basis = basis)
        }

        return null
    }

    private fun parseUnit(raw: String): WeightUnit =
        if (raw.equals("lb", ignoreCase = true)) WeightUnit.LB else WeightUnit.KG
}
