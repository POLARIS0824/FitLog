package com.example.fitlog.feature.home

import com.example.fitlog.core.model.DiarySummary
import com.example.fitlog.core.model.TrainingTemplate
import com.example.fitlog.core.ui.model.DiaryRecordItem
import com.example.fitlog.core.ui.model.toDiaryRecordItem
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
    val thisWeekEnd = thisWeekStart.plusDays(6)
    val lastWeekStart = thisWeekStart.minusWeeks(1)

    val grouped = LinkedHashMap<HomeGroupKey, MutableList<DiaryRecordItem>>()
    for (summary in summaries) {
        val localDate = runCatching { LocalDate.parse(summary.date.iso) }.getOrNull() ?: continue
        val groupKey = resolveGroupKey(
            date = localDate,
            today = today,
            thisWeekStart = thisWeekStart,
            thisWeekEnd = thisWeekEnd,
            lastWeekStart = lastWeekStart,
        )
        val item = summary.toDiaryRecordItem(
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
    thisWeekEnd: LocalDate,
    lastWeekStart: LocalDate,
): HomeGroupKey = when {
    !date.isBefore(thisWeekStart) && !date.isAfter(thisWeekEnd) -> HomeGroupKey.ThisWeek
    !date.isBefore(lastWeekStart) && date.isBefore(thisWeekStart) -> HomeGroupKey.LastWeek
    else -> HomeGroupKey.Month(
        year = date.year,
        month = date.monthValue,
        showYear = date.year != today.year,
    )
}
