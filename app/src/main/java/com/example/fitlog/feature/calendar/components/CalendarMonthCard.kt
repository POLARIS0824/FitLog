package com.example.fitlog.feature.calendar.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.fitlog.R
import com.example.fitlog.core.model.DiaryDate
import com.example.fitlog.core.ui.components.FitLogCard
import com.example.fitlog.core.ui.format.formatDisplayDate
import com.example.fitlog.core.ui.theme.FitLogMotion
import com.example.fitlog.core.ui.theme.FitLogTokens
import com.example.fitlog.core.ui.theme.tabular
import com.example.fitlog.feature.calendar.CalendarDay
import com.example.fitlog.feature.calendar.CalendarMonth
import com.example.fitlog.feature.calendar.CalendarMonthPages
import com.example.fitlog.feature.calendar.buildCalendarMonth
import java.time.YearMonth
import kotlinx.coroutines.launch

@Composable
fun CalendarMonthCard(
    month: CalendarMonth,
    pages: CalendarMonthPages,
    onSelectDay: (DiaryDate) -> Unit,
    onMonthSettled: (YearMonth) -> Unit,
    modifier: Modifier = Modifier,
    onTapEmptyDay: (DiaryDate) -> Unit = {},
) {
    val pagesRange = pages.range
    val pagerState = key(pagesRange) {
        rememberPagerState(
            initialPage = pagesRange.pageOf(month.yearMonth),
            pageCount = { pagesRange.pageCount },
        )
    }
    val latestMonth = rememberUpdatedState(month.yearMonth)
    val latestOnMonthSettled = rememberUpdatedState(onMonthSettled)
    val onSelectDayState = rememberUpdatedState(onSelectDay)
    val onTapEmptyDayState = rememberUpdatedState(onTapEmptyDay)
    val selectDay = remember { { date: DiaryDate -> onSelectDayState.value(date) } }
    val tapEmptyDay = remember { { date: DiaryDate -> onTapEmptyDayState.value(date) } }

    val pagerScrollSpec = FitLogMotion.t2FloatSpec()

    LaunchedEffect(month.yearMonth, pagesRange) {
        val targetPage = pagesRange.pageOf(month.yearMonth)
        if (pagerState.currentPage != targetPage) {
            pagerState.animateScrollToPage(
                page = targetPage,
                animationSpec = pagerScrollSpec,
            )
        }
    }

    LaunchedEffect(pagerState, pagesRange) {
        snapshotFlow { pagerState.isScrollInProgress to pagerState.currentPage }
            .collect { (isScrolling, page) ->
                if (!isScrolling) {
                    val settledMonth = pagesRange.monthOf(page)
                    if (settledMonth != latestMonth.value) {
                        latestOnMonthSettled.value(settledMonth)
                    }
                }
            }
    }

    FitLogCard(
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .animateContentSize(
                    animationSpec = FitLogMotion.t2SizeSpec(),
                )
                .padding(vertical = 12.dp),
        ) {
            CalendarWeekdayHeader()

            Spacer(modifier = Modifier.height(4.dp))

            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                beyondViewportPageCount = 1,
                key = { page -> pagesRange.monthOf(page) },
            ) { page ->
                val pageMonth = pagesRange.monthOf(page)
                val pageData = if (pageMonth == month.yearMonth) {
                    month
                } else {
                    remember(pages.summaries, pages.today, pageMonth) {
                        buildCalendarMonth(
                            summaries = pages.summaries,
                            yearMonth = pageMonth,
                            today = pages.today,
                        )
                    }
                }
                CalendarMonthPage(
                    month = pageData,
                    onSelectDay = selectDay,
                    onTapEmptyDay = tapEmptyDay,
                )
            }
        }
    }
}

@Composable
private fun CalendarWeekdayHeader() {
    val colors = FitLogTokens.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp),
    ) {
        WeekdayLabels.forEach { labelRes ->
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(24.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(labelRes),
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.inkSub,
                    maxLines = 1,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun CalendarMonthPage(
    month: CalendarMonth,
    onSelectDay: (DiaryDate) -> Unit,
    onTapEmptyDay: (DiaryDate) -> Unit,
) {
    val colors = FitLogTokens.colors
    val primaryColor = colors.primary
    val primarySoftColor = colors.primarySoft
    val recordedSoftColor = colors.stone
    val glideSpec = FitLogMotion.t2FloatSpec()
    val selectedPosition = remember(month.weeks, month.selectedDay) {
        val selectedDate = month.selectedDay?.date ?: return@remember null
        month.weeks.forEachIndexed { rowIndex, week ->
            week.forEachIndexed { colIndex, day ->
                if (day != null && day.hasRecord && day.date == selectedDate) {
                    return@remember rowIndex to colIndex
                }
            }
        }
        null
    }
    val animatedCol = remember { Animatable(selectedPosition?.second?.toFloat() ?: 0f) }
    val animatedRow = remember { Animatable(selectedPosition?.first?.toFloat() ?: 0f) }
    var hasPositioned by remember { mutableStateOf(selectedPosition != null) }
    val indicatorAlpha by animateFloatAsState(
        targetValue = if (selectedPosition != null) 1f else 0f,
        animationSpec = if (selectedPosition != null) {
            FitLogMotion.t3EnterSpec()
        } else {
            FitLogMotion.t3ExitSpec()
        },
        label = "calendar_selected_day_alpha",
    )

    LaunchedEffect(selectedPosition, glideSpec) {
        if (selectedPosition == null) {
            hasPositioned = false
            return@LaunchedEffect
        }
        val targetRow = selectedPosition.first.toFloat()
        val targetCol = selectedPosition.second.toFloat()
        if (!hasPositioned) {
            animatedCol.snapTo(targetCol)
            animatedRow.snapTo(targetRow)
            hasPositioned = true
        } else {
            launch { animatedCol.animateTo(targetCol, glideSpec) }
            launch { animatedRow.animateTo(targetRow, glideSpec) }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp)
            .drawBehind {
                val colWidth = size.width / CalendarColumns
                val rowHeight = CalendarDayCellHeight.toPx()
                val circleRadius = CalendarDayIndicatorSize.toPx() / 2f
                val isRtl = layoutDirection == LayoutDirection.Rtl

                month.weeks.forEachIndexed { rowIndex, week ->
                    week.forEachIndexed { colIndex, day ->
                        val bgColor = when {
                            day?.isTrainingDay == true -> primarySoftColor
                            day?.hasRecord == true -> recordedSoftColor
                            else -> null
                        }
                        if (bgColor != null) {
                            val visualCol = if (isRtl) CalendarColumns - 1 - colIndex else colIndex
                            drawCircle(
                                color = bgColor,
                                radius = circleRadius,
                                center = Offset(
                                    x = (visualCol + 0.5f) * colWidth,
                                    y = (rowIndex + 0.5f) * rowHeight,
                                ),
                            )
                        }
                    }
                }

                if (indicatorAlpha > 0f) {
                    val colValue = animatedCol.value
                    val visualCol = if (isRtl) CalendarColumns - 1f - colValue else colValue
                    drawCircle(
                        color = primaryColor.copy(alpha = indicatorAlpha),
                        radius = circleRadius,
                        center = Offset(
                            x = (visualCol + 0.5f) * colWidth,
                            y = (animatedRow.value + 0.5f) * rowHeight,
                        ),
                    )
                }
            },
    ) {
        month.weeks.forEach { week ->
            Row(modifier = Modifier.fillMaxWidth()) {
                week.forEach { day ->
                    CalendarDayCell(
                        day = day,
                        isSelected = day != null && day.hasRecord &&
                            day.date == month.selectedDay?.date,
                        onSelectDay = onSelectDay,
                        onTapEmptyDay = onTapEmptyDay,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun CalendarDayCell(
    day: CalendarDay?,
    isSelected: Boolean,
    onSelectDay: (DiaryDate) -> Unit,
    onTapEmptyDay: (DiaryDate) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FitLogTokens.colors
    val isTrainingDay = day?.isTrainingDay == true
    val hasRecord = day?.hasRecord == true
    val canBackfill = day != null && !day.hasRecord && !day.isFuture
    val selected = hasRecord && isSelected
    val description = when {
        day == null -> null
        day.isTrainingDay -> stringResource(
            R.string.calendar_day_training_cd,
            formatDisplayDate(day.date),
        )
        day.hasRecord -> stringResource(
            R.string.calendar_day_record_cd,
            formatDisplayDate(day.date),
        )
        canBackfill -> stringResource(
            R.string.calendar_day_backfill_cd,
            formatDisplayDate(day.date),
        )
        else -> formatDisplayDate(day.date)
    }

    val interactionSource = if (hasRecord || canBackfill) {
        remember { MutableInteractionSource() }
    } else {
        null
    }
    val interactionModifier = when {
        day != null && hasRecord && interactionSource != null -> Modifier.selectable(
            selected = selected,
            interactionSource = interactionSource,
            indication = null,
            role = Role.Button,
            onClick = { onSelectDay(day.date) },
        )
        day != null && canBackfill && interactionSource != null -> Modifier.clickable(
            interactionSource = interactionSource,
            indication = null,
            role = Role.Button,
            onClick = { onTapEmptyDay(day.date) },
        )
        else -> Modifier
    }
    val semanticsModifier = if (description != null) {
        Modifier.semantics(mergeDescendants = true) {
            contentDescription = description
        }
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .height(CalendarDayCellHeight)
            .then(interactionModifier)
            .then(semanticsModifier),
        contentAlignment = Alignment.Center,
    ) {
        if (day != null) {
            val targetDayColor = when {
                selected -> MaterialTheme.colorScheme.onPrimary
                isTrainingDay -> MaterialTheme.colorScheme.onPrimaryContainer
                day.hasRecord -> colors.ink
                day.isFuture -> colors.inkMuted
                else -> colors.inkSub
            }
            val dayColor by animateColorAsState(
                targetValue = targetDayColor,
                animationSpec = FitLogMotion.t3EnterSpec(),
                label = "calendar_day_text_color",
            )
            val fontWeight = when {
                selected -> FontWeight.SemiBold
                isTrainingDay || day.hasRecord -> FontWeight.Medium
                else -> FontWeight.Normal
            }
            val rippleModifier = if ((isTrainingDay || canBackfill) && interactionSource != null) {
                Modifier.indication(
                    interactionSource = interactionSource,
                    indication = ripple(bounded = true),
                )
            } else {
                Modifier
            }
            Box(
                modifier = Modifier
                    .size(CalendarDayIndicatorSize)
                    .clip(CircleShape)
                    .then(rippleModifier),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = day.dayOfMonth.toString(),
                    style = MaterialTheme.typography.bodyMedium.tabular,
                    fontWeight = fontWeight,
                    color = dayColor,
                    modifier = Modifier.clearAndSetSemantics {},
                )
            }
        }
    }
}

private const val CalendarColumns = 7
private val CalendarDayCellHeight = 48.dp
private val CalendarDayIndicatorSize = 36.dp

private val WeekdayLabels = listOf(
    R.string.calendar_weekday_mon,
    R.string.calendar_weekday_tue,
    R.string.calendar_weekday_wed,
    R.string.calendar_weekday_thu,
    R.string.calendar_weekday_fri,
    R.string.calendar_weekday_sat,
    R.string.calendar_weekday_sun,
)
