package com.example.fitlog.feature.home

import android.content.res.Resources
import com.example.fitlog.R
import com.example.fitlog.core.model.DiaryDate
import com.example.fitlog.core.model.ParsedDiaryRecord
import com.example.fitlog.core.model.TrainingFocus
import com.example.fitlog.core.model.TrainingFocusPreset
import com.example.fitlog.core.model.TrainingTemplate
import com.example.fitlog.core.model.findByTag
import com.example.fitlog.core.ui.model.DiaryRecordBadge
import com.example.fitlog.core.ui.model.DiaryRecordItem
import com.example.fitlog.core.ui.model.DiaryRecordTitle
import java.time.DayOfWeek
import java.time.LocalDate

internal class HomeSearchLocaleFormatter(
    private val resources: Resources,
) {
    fun formatTitle(
        record: ParsedDiaryRecord,
        templates: List<TrainingTemplate>,
    ): Pair<DiaryRecordTitle, String> = when {
        record.isRestDay -> DiaryRecordTitle.RestDay to resources.getString(R.string.today_rest_title)
        record.focus != null -> {
            val matched = templates.findByTag(record.focus.tag)
            if (matched != null) {
                DiaryRecordTitle.Template(matched.name) to matched.name
            } else {
                DiaryRecordTitle.Focus(record.focus) to formatFocus(record.focus)
            }
        }
        else -> DiaryRecordTitle.DailyNote to resources.getString(R.string.home_fallback_daily_note)
    }

    fun formatDisplayDate(date: DiaryDate): String {
        val localDate = runCatching { LocalDate.parse(date.iso) }.getOrNull() ?: return date.iso
        val weekday = resources.getString(
            when (localDate.dayOfWeek) {
                DayOfWeek.MONDAY -> R.string.weekday_mon
                DayOfWeek.TUESDAY -> R.string.weekday_tue
                DayOfWeek.WEDNESDAY -> R.string.weekday_wed
                DayOfWeek.THURSDAY -> R.string.weekday_thu
                DayOfWeek.FRIDAY -> R.string.weekday_fri
                DayOfWeek.SATURDAY -> R.string.weekday_sat
                DayOfWeek.SUNDAY -> R.string.weekday_sun
            },
        )
        val month = formatMonth(localDate.monthValue)
        return resources.getString(R.string.today_date_format, weekday, month, localDate.dayOfMonth)
    }

    fun formatMonthDay(localDate: LocalDate): String {
        val month = formatMonth(localDate.monthValue)
        return resources.getString(R.string.today_month_day_format, month, localDate.dayOfMonth)
    }

    private fun formatFocus(focus: TrainingFocus): String = when (focus) {
        is TrainingFocus.Preset -> resources.getString(
            when (focus.preset) {
                TrainingFocusPreset.CHEST_TRICEPS -> R.string.focus_chest_triceps
                TrainingFocusPreset.BACK_BICEPS -> R.string.focus_back_biceps
                TrainingFocusPreset.LEGS_CORE -> R.string.focus_legs_core
                TrainingFocusPreset.SHOULDERS -> R.string.focus_shoulders
                TrainingFocusPreset.FULL_BODY -> R.string.focus_full_body
                TrainingFocusPreset.REST -> R.string.focus_rest
            },
        )
        is TrainingFocus.Custom -> focus.label
    }

    private fun formatMonth(monthValue: Int): String = resources.getString(
        when (monthValue) {
            1 -> R.string.month_1
            2 -> R.string.month_2
            3 -> R.string.month_3
            4 -> R.string.month_4
            5 -> R.string.month_5
            6 -> R.string.month_6
            7 -> R.string.month_7
            8 -> R.string.month_8
            9 -> R.string.month_9
            10 -> R.string.month_10
            11 -> R.string.month_11
            else -> R.string.month_12
        },
    )
}

internal fun searchHomeDiaries(
    records: List<ParsedDiaryRecord>,
    templates: List<TrainingTemplate>,
    query: String,
    today: LocalDate,
    formatter: HomeSearchLocaleFormatter,
    catalog: List<com.example.fitlog.core.model.ExerciseDefinition> = emptyList(),
): List<HomeSearchResultItem> {
    val trimmed = query.trim()
    if (trimmed.isEmpty() || records.isEmpty()) return emptyList()

    val catalogByKey = HashMap<String, com.example.fitlog.core.model.ExerciseDefinition>(catalog.size * 2)
    for (definition in catalog) {
        catalogByKey[com.example.fitlog.core.model.normalizeLookupKey(definition.canonicalName)] = definition
        for (alias in definition.aliases) {
            catalogByKey.putIfAbsent(com.example.fitlog.core.model.normalizeLookupKey(alias), definition)
        }
    }

    val results = ArrayList<HomeSearchResultItem>()
    for (record in records.asReversed()) {
        val localDate = runCatching { LocalDate.parse(record.date.iso) }.getOrNull()
        val (titleModel, titleText) = formatter.formatTitle(record, templates)
        val dateText = formatter.formatDisplayDate(record.date)

        val titleHighlights = findHighlightRanges(titleText, trimmed)
        val dateMatch = matchDate(
            dateText = dateText,
            dateIso = record.date.iso,
            localDate = localDate,
            query = trimmed,
            formatter = formatter,
        )

        val matchedExercises = record.exercises.mapNotNull { exercise ->
            val directRanges = findHighlightRanges(exercise.rawName, trimmed)
            if (directRanges.isNotEmpty()) {
                HomeSearchExerciseRow(
                    name = exercise.rawName,
                    nameHighlights = directRanges,
                    groups = exercise.groups,
                )
            } else {
                val definition = catalogByKey[com.example.fitlog.core.model.normalizeLookupKey(exercise.rawName)]
                val matchedCanonical = definition != null && (
                    findHighlightRanges(definition.canonicalName, trimmed).isNotEmpty() ||
                        definition.aliases.any { findHighlightRanges(it, trimmed).isNotEmpty() }
                    )
                if (matchedCanonical) {
                    val displayName = definition.canonicalName
                    HomeSearchExerciseRow(
                        name = displayName,
                        nameHighlights = findHighlightRanges(displayName, trimmed),
                        groups = exercise.groups,
                    )
                } else {
                    null
                }
            }
        }

        val noteExcerpt = extractNoteExcerpt(record.note, trimmed)

        val detail: HomeSearchDetail? = when {
            matchedExercises.isNotEmpty() -> HomeSearchDetail.MatchedExercises(matchedExercises)
            noteExcerpt != null -> HomeSearchDetail.NoteExcerpt(
                excerpt = noteExcerpt.first,
                highlights = noteExcerpt.second,
            )
            titleHighlights.isNotEmpty() -> {
                if (record.exercises.isNotEmpty()) {
                    HomeSearchDetail.FocusPreview(
                        exercises = record.exercises.take(FOCUS_PREVIEW_LIMIT).map { exercise ->
                            HomeSearchExerciseRow(
                                name = exercise.rawName,
                                nameHighlights = emptyList(),
                                groups = exercise.groups,
                            )
                        },
                    )
                } else {
                    HomeSearchDetail.DateOnly
                }
            }
            dateMatch.matched -> HomeSearchDetail.DateOnly
            else -> null
        }

        if (detail != null) {
            val badge = when {
                record.isRestDay -> DiaryRecordBadge.RestDay
                record.exercises.isNotEmpty() -> DiaryRecordBadge.ExerciseCount(record.exercises.size)
                else -> DiaryRecordBadge.None
            }
            results.add(
                HomeSearchResultItem(
                    record = DiaryRecordItem(
                        date = record.date,
                        title = titleModel,
                        badge = badge,
                        isToday = localDate == today,
                    ),
                    titleText = titleText,
                    titleHighlights = titleHighlights,
                    dateText = dateText,
                    dateHighlights = dateMatch.highlights,
                    detail = detail,
                ),
            )
        }
    }
    return results
}

private data class DateMatchResult(
    val matched: Boolean,
    val highlights: List<HighlightRange>,
)

private fun matchDate(
    dateText: String,
    dateIso: String,
    localDate: LocalDate?,
    query: String,
    formatter: HomeSearchLocaleFormatter,
): DateMatchResult {
    val direct = findHighlightRanges(dateText, query)
    if (direct.isNotEmpty()) {
        return DateMatchResult(matched = true, highlights = direct)
    }
    if (localDate == null) {
        return DateMatchResult(
            matched = dateIso.contains(query, ignoreCase = true),
            highlights = emptyList(),
        )
    }

    val month = localDate.monthValue
    val day = localDate.dayOfMonth
    val year = localDate.year
    val candidates = listOf(
        dateIso,
        "$year-$month-$day",
        "$year/${"%02d".format(month)}/${"%02d".format(day)}",
        "$year/$month/$day",
        "${"%02d".format(month)}-${"%02d".format(day)}",
        "$month-$day",
        "${"%02d".format(month)}/${"%02d".format(day)}",
        "$month/$day",
        "${"%02d".format(month)}.${"%02d".format(day)}",
        "$month.$day",
        "${month}月${day}日",
        "${month}月${day}号",
    )
    val matched = candidates.any { it.contains(query, ignoreCase = true) }
    if (!matched) {
        return DateMatchResult(matched = false, highlights = emptyList())
    }
    val monthDayText = formatter.formatMonthDay(localDate)
    val monthDayRanges = findHighlightRanges(dateText, monthDayText)
    val fallbackRanges = if (monthDayRanges.isNotEmpty()) {
        monthDayRanges
    } else {
        listOf(HighlightRange(0, dateText.length))
    }
    return DateMatchResult(matched = true, highlights = fallbackRanges)
}

internal fun findHighlightRanges(
    text: String,
    query: String,
): List<HighlightRange> {
    if (text.isEmpty() || query.isEmpty()) return emptyList()
    val ranges = ArrayList<HighlightRange>()
    var index = text.indexOf(query, startIndex = 0, ignoreCase = true)
    while (index >= 0) {
        val end = index + query.length
        ranges.add(HighlightRange(start = index, end = end))
        index = text.indexOf(query, startIndex = end, ignoreCase = true)
    }
    return ranges
}

private fun extractNoteExcerpt(
    note: String,
    query: String,
): Pair<String, List<HighlightRange>>? {
    if (note.isBlank()) return null
    val flattened = note
        .replace('\r', ' ')
        .replace('\n', ' ')
        .replace(Regex("\\s+"), " ")
        .trim()
    val matchIndex = flattened.indexOf(query, ignoreCase = true)
    if (matchIndex < 0) return null

    val windowStart = (matchIndex - EXCERPT_LEADING_CHARS).coerceAtLeast(0)
    val windowEnd = (matchIndex + query.length + EXCERPT_TRAILING_CHARS).coerceAtMost(flattened.length)

    val prefix = if (windowStart > 0) "…" else ""
    val suffix = if (windowEnd < flattened.length) "…" else ""
    val body = flattened.substring(windowStart, windowEnd)
    val excerpt = "$prefix$body$suffix"
    val highlights = findHighlightRanges(excerpt, query)
    return excerpt to highlights
}

private const val FOCUS_PREVIEW_LIMIT = 2
private const val EXCERPT_LEADING_CHARS = 18
private const val EXCERPT_TRAILING_CHARS = 42
