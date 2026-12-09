package com.example.fitlog.feature.home

import com.example.fitlog.core.model.DiaryFileEntry
import java.time.LocalDate
import java.time.YearMonth

enum class CalendarTileTone {
    PRIMARY,
    SECONDARY,
    TERTIARY,
}

data class CalendarDayCell(
    val dateIso: String,
    val dayOfMonth: Int,
    val hasEntry: Boolean,
    val isToday: Boolean,
    val isFuture: Boolean,
    val tone: CalendarTileTone,
    val preview: String = "",
)

data class CalendarMonthSection(
    val yearMonth: YearMonth,
    val recordedCount: Int,
    val leadingEmptySlots: Int,
    val days: List<CalendarDayCell>,
) {
    val key: String = yearMonth.toString()
}

data class CalendarUiState(
    val vaultName: String = "",
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val months: List<CalendarMonthSection> = emptyList(),
    val totalRecordedDays: Int = 0,
    val errorMessage: String? = null,
)

internal fun buildCalendarMonths(
    entries: List<DiaryFileEntry>,
    today: LocalDate = LocalDate.now(),
): List<CalendarMonthSection> {
    val entryByIso = entries.associateBy { it.date.iso }
    val yearMonths = buildSet {
        add(YearMonth.from(today))
        entries.forEach { entry ->
            runCatching { YearMonth.from(LocalDate.parse(entry.date.iso)) }
                .getOrNull()
                ?.let(::add)
        }
    }.sortedDescending()

    return yearMonths.map { yearMonth ->
        val firstDay = yearMonth.atDay(1)
        val leadingEmptySlots = firstDay.dayOfWeek.value % 7
        var recorded = 0
        val days = (1..yearMonth.lengthOfMonth()).map { day ->
            val date = yearMonth.atDay(day)
            val iso = date.toString()
            val entry = entryByIso[iso]
            val hasEntry = entry != null
            if (hasEntry) recorded++
            val toneIndex = (yearMonth.year * 13 + yearMonth.monthValue * 5 + day) % CalendarTileTone.entries.size
            CalendarDayCell(
                dateIso = iso,
                dayOfMonth = day,
                hasEntry = hasEntry,
                isToday = date == today,
                isFuture = date.isAfter(today),
                tone = CalendarTileTone.entries[toneIndex],
                preview = entry?.preview.orEmpty(),
            )
        }
        CalendarMonthSection(
            yearMonth = yearMonth,
            recordedCount = recorded,
            leadingEmptySlots = leadingEmptySlots,
            days = days,
        )
    }
}
