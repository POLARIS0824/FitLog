package com.example.fitlog.feature.calendar

import androidx.compose.runtime.Immutable
import com.example.fitlog.core.model.DiaryDate
import com.example.fitlog.core.model.DiarySummary
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit

enum class CalendarDayStatus {
    None,
    Recorded,
    Trained,
}

@Immutable
data class CalendarDay(
    val date: DiaryDate,
    val dayOfMonth: Int,
    val status: CalendarDayStatus,
    val isFuture: Boolean = false,
) {
    val hasRecord: Boolean
        get() = status != CalendarDayStatus.None

    val isTrainingDay: Boolean
        get() = status == CalendarDayStatus.Trained
}

@Immutable
data class CalendarMonth(
    val yearMonth: YearMonth,
    val weeks: List<List<CalendarDay?>>,
    val selectedDay: CalendarDay?,
    val trainingCount: Int,
)

@Immutable
data class CalendarMonthRange(
    val firstMonth: YearMonth,
    val lastMonth: YearMonth,
) {
    val pageCount: Int
        get() = ChronoUnit.MONTHS.between(firstMonth, lastMonth).toInt() + 1

    fun pageOf(yearMonth: YearMonth): Int =
        ChronoUnit.MONTHS.between(firstMonth, yearMonth).toInt()

    fun monthOf(page: Int): YearMonth = firstMonth.plusMonths(page.toLong())

    fun contains(yearMonth: YearMonth): Boolean =
        !yearMonth.isBefore(firstMonth) && !yearMonth.isAfter(lastMonth)
}

@Immutable
data class CalendarMonthPages(
    val summaries: List<DiarySummary>,
    val today: LocalDate,
    val range: CalendarMonthRange,
)

internal fun buildCalendarMonthPages(
    summaries: List<DiarySummary>,
    today: LocalDate,
): CalendarMonthPages {
    val currentMonth = YearMonth.from(today)
    val earliestMonth = summaries
        .asSequence()
        .mapNotNull { summary ->
            runCatching { LocalDate.parse(summary.date.iso) }.getOrNull()
        }
        .map { YearMonth.from(it) }
        .filter { it.isBefore(currentMonth) }
        .minOrNull()
    return CalendarMonthPages(
        summaries = summaries,
        today = today,
        range = CalendarMonthRange(
            firstMonth = (earliestMonth ?: currentMonth).minusMonths(12),
            lastMonth = currentMonth,
        ),
    )
}

internal fun buildCalendarMonth(
    summaries: List<DiarySummary>,
    yearMonth: YearMonth,
    today: LocalDate,
    preferredDate: DiaryDate? = null,
): CalendarMonth {
    val recordedDates = HashSet<DiaryDate>()
    val trainingDates = HashSet<DiaryDate>()
    for (summary in summaries) {
        val localDate = runCatching { LocalDate.parse(summary.date.iso) }.getOrNull() ?: continue
        if (YearMonth.from(localDate) != yearMonth) continue
        if (localDate.isAfter(today)) continue
        recordedDates.add(summary.date)
        if (!summary.isRestDay && summary.exerciseCount > 0) {
            trainingDates.add(summary.date)
        }
    }

    val firstOfMonth = yearMonth.atDay(1)
    val leadingNulls = firstOfMonth.dayOfWeek.value - DayOfWeek.MONDAY.value
    val cells = ArrayList<CalendarDay?>(CalendarCellCount)
    repeat(leadingNulls) { cells.add(null) }

    val daysByDate = LinkedHashMap<DiaryDate, CalendarDay>()
    for (dayOfMonth in 1..yearMonth.lengthOfMonth()) {
        val localDate = yearMonth.atDay(dayOfMonth)
        val diaryDate = DiaryDate(localDate.toString())
        val status = when {
            diaryDate in trainingDates -> CalendarDayStatus.Trained
            diaryDate in recordedDates -> CalendarDayStatus.Recorded
            else -> CalendarDayStatus.None
        }
        val day = CalendarDay(
            date = diaryDate,
            dayOfMonth = dayOfMonth,
            status = status,
            isFuture = localDate.isAfter(today),
        )
        cells.add(day)
        daysByDate[diaryDate] = day
    }

    while (cells.size < CalendarCellCount) {
        cells.add(null)
    }
    val weeks = cells.chunked(7)

    val isCurrentMonth = yearMonth == YearMonth.from(today)
    val todayDiaryDate = DiaryDate(today.toString())
    val trainingDays = daysByDate.values.filter { it.isTrainingDay }
    val recordedDays = daysByDate.values.filter { it.hasRecord }
    val selectedDay = when {
        preferredDate != null && preferredDate in recordedDates -> daysByDate[preferredDate]
        isCurrentMonth && todayDiaryDate in recordedDates -> daysByDate[todayDiaryDate]
        trainingDays.isNotEmpty() -> trainingDays.maxByOrNull { it.date }
        else -> recordedDays.maxByOrNull { it.date }
    }

    return CalendarMonth(
        yearMonth = yearMonth,
        weeks = weeks,
        selectedDay = selectedDay,
        trainingCount = trainingDays.size,
    )
}

private const val CalendarCellCount = 42
