package com.example.fitlog.core.ui.format

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.example.fitlog.R
import com.example.fitlog.core.model.DiaryDate
import java.time.DayOfWeek
import java.time.LocalDate

@Composable
fun formatDisplayDate(date: DiaryDate): String {
    val localDate = runCatching { LocalDate.parse(date.iso) }.getOrNull() ?: return date.iso
    val weekday = stringResource(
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
    val month = formatMonthLabel(localDate.monthValue)
    return stringResource(R.string.today_date_format, weekday, month, localDate.dayOfMonth)
}

@Composable
fun formatMonthDay(date: DiaryDate): String {
    val localDate = runCatching { LocalDate.parse(date.iso) }.getOrNull() ?: return date.iso
    val month = formatMonthLabel(localDate.monthValue)
    return stringResource(R.string.today_month_day_format, month, localDate.dayOfMonth)
}

@Composable
fun formatMonthLabel(monthValue: Int): String = stringResource(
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
