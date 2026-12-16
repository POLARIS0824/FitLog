package com.example.fitlog.feature.home

import com.example.fitlog.core.model.DiarySummary
import com.example.fitlog.core.model.TrainingTemplate
import com.example.fitlog.core.model.findByTag
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

internal fun buildHomeSections(
    summaries: List<DiarySummary>,
    templates: List<TrainingTemplate>,
    today: LocalDate,
): List<HomeDiarySection> {
    if (summaries.isEmpty()) return emptyList()

    val thisWeekStart = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    val lastWeekStart = thisWeekStart.minusWeeks(1)

    val grouped = LinkedHashMap<HomeGroupKey, MutableList<HomeDiaryItem>>()
    for (summary in summaries) {
        val localDate = runCatching { LocalDate.parse(summary.date.iso) }.getOrNull() ?: continue
        val groupKey = resolveGroupKey(
            date = localDate,
            today = today,
            thisWeekStart = thisWeekStart,
            lastWeekStart = lastWeekStart,
        )
        val item = summary.toHomeDiaryItem(
            templates = templates,
            isToday = localDate == today,
        )
        grouped.getOrPut(groupKey) { mutableListOf() }.add(item)
    }

    return grouped.map { (key, items) ->
        HomeDiarySection(
            key = key,
            items = items,
        )
    }
}

private fun resolveGroupKey(
    date: LocalDate,
    today: LocalDate,
    thisWeekStart: LocalDate,
    lastWeekStart: LocalDate,
): HomeGroupKey = when {
    !date.isBefore(thisWeekStart) -> HomeGroupKey.ThisWeek
    !date.isBefore(lastWeekStart) -> HomeGroupKey.LastWeek
    else -> HomeGroupKey.Month(
        year = date.year,
        month = date.monthValue,
        showYear = date.year != today.year,
    )
}

private fun DiarySummary.toHomeDiaryItem(
    templates: List<TrainingTemplate>,
    isToday: Boolean,
): HomeDiaryItem {
    val resolvedTitle = when {
        isRestDay -> HomeDiaryTitle.RestDay
        focus != null -> {
            val matched = templates.findByTag(focus.tag)
            if (matched != null) {
                HomeDiaryTitle.Template(matched.name)
            } else {
                HomeDiaryTitle.Focus(focus)
            }
        }
        else -> HomeDiaryTitle.DailyNote
    }

    val resolvedBadge = when {
        isRestDay -> HomeDiaryBadge.RestDay
        exerciseCount > 0 -> HomeDiaryBadge.ExerciseCount(exerciseCount)
        else -> HomeDiaryBadge.None
    }

    return HomeDiaryItem(
        date = date,
        title = resolvedTitle,
        badge = resolvedBadge,
        isToday = isToday,
    )
}
