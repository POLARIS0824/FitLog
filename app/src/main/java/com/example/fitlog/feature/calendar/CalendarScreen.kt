package com.example.fitlog.feature.calendar

import android.content.res.Configuration
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.fitlog.R
import com.example.fitlog.core.model.DiaryDate
import com.example.fitlog.core.model.DiarySummary
import com.example.fitlog.core.model.ExerciseEntry
import com.example.fitlog.core.model.ExerciseId
import com.example.fitlog.core.model.Load
import com.example.fitlog.core.model.RepsSpec
import com.example.fitlog.core.model.SetGroup
import com.example.fitlog.core.model.TrainingFocus
import com.example.fitlog.core.model.WeightBasis
import com.example.fitlog.core.ui.components.FitLogBackButton
import com.example.fitlog.core.ui.components.FitLogCard
import com.example.fitlog.core.ui.components.FitLogConfirmDialog
import com.example.fitlog.core.ui.components.FitLogDialogActionTone
import com.example.fitlog.core.ui.components.FitLogDocumentTitle
import com.example.fitlog.core.ui.components.FitLogErrorBanner
import com.example.fitlog.core.ui.components.FitLogErrorBannerAction
import com.example.fitlog.core.ui.components.FitLogLoadingIndicator
import com.example.fitlog.core.ui.components.FitLogLoadingPage
import com.example.fitlog.core.ui.components.FitLogPageScaffold
import com.example.fitlog.core.ui.components.FitLogPill
import com.example.fitlog.core.ui.components.FitLogPillTone
import com.example.fitlog.core.ui.components.FitLogTopBar
import com.example.fitlog.core.ui.components.pageMargin
import com.example.fitlog.core.ui.components.rememberDelayedVisibility
import com.example.fitlog.core.ui.format.formatDisplayDate
import com.example.fitlog.core.ui.theme.FitLogTheme
import com.example.fitlog.core.ui.theme.FitLogTokens
import com.example.fitlog.feature.calendar.components.CalendarMonthCard
import com.example.fitlog.feature.calendar.components.CalendarMonthSwitcher
import com.example.fitlog.feature.calendar.components.CalendarPreviewDisplay
import com.example.fitlog.feature.calendar.components.CalendarPreviewTransition
import java.time.LocalDate
import java.time.YearMonth

@Composable
fun CalendarRoute(
    viewModel: CalendarViewModel,
    onBack: () -> Unit,
    onOpenRecord: (DiaryDate) -> Unit,
    modifier: Modifier = Modifier,
    onBackfillDate: (DiaryDate) -> Unit = onOpenRecord,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.refreshIfNeeded()
    }

    CalendarScreen(
        state = state,
        onAction = viewModel::onAction,
        onBack = onBack,
        onOpenRecord = onOpenRecord,
        onBackfillDate = onBackfillDate,
        modifier = modifier,
    )
}

@Composable
private fun CalendarScreen(
    state: CalendarUiState,
    onAction: (CalendarAction) -> Unit,
    onBack: () -> Unit,
    onOpenRecord: (DiaryDate) -> Unit,
    modifier: Modifier = Modifier,
    onBackfillDate: (DiaryDate) -> Unit = onOpenRecord,
    initialBackfillDate: DiaryDate? = null,
) {
    val scrollState = rememberScrollState()
    val isScrolled by remember(scrollState) {
        derivedStateOf { scrollState.value > 0 }
    }
    var pendingBackfillDateIso by rememberSaveable { mutableStateOf(initialBackfillDate?.iso) }
    val pendingBackfillDate = pendingBackfillDateIso?.let { DiaryDate.parseOrNull(it) }
    val topBarLoadState = state.loadState as? CalendarLoadState.Ready
    val latestOnAction = rememberUpdatedState(onAction)
    val selectDay = remember {
        { date: DiaryDate -> latestOnAction.value(CalendarAction.SelectDay(date)) }
    }
    val goToMonth = remember {
        { yearMonth: YearMonth -> latestOnAction.value(CalendarAction.GoToMonth(yearMonth)) }
    }
    val tapEmptyDay = remember {
        { date: DiaryDate -> pendingBackfillDateIso = date.iso }
    }

    FitLogPageScaffold(
        modifier = modifier,
        topBar = {
            FitLogTopBar(
                title = "",
                navigationIcon = { FitLogBackButton(onClick = onBack) },
                actions = if (topBarLoadState != null) {
                    {
                        val topBarMonth = topBarLoadState.month
                        val range = topBarLoadState.pages.range
                        CalendarMonthSwitcher(
                            yearMonth = topBarMonth.yearMonth,
                            canGoPrevious = range.contains(topBarMonth.yearMonth.minusMonths(1)),
                            canGoNext = range.contains(topBarMonth.yearMonth.plusMonths(1)),
                            onPreviousMonth = {
                                onAction(CalendarAction.GoToMonth(topBarMonth.yearMonth.minusMonths(1)))
                            },
                            onNextMonth = {
                                onAction(CalendarAction.GoToMonth(topBarMonth.yearMonth.plusMonths(1)))
                            },
                        )
                    }
                } else {
                    null
                },
            )
        },
        isScrolled = isScrolled,
    ) { innerPadding ->
        when (val loadState = state.loadState) {
            CalendarLoadState.Loading -> {
                FitLogLoadingPage(
                    modifier = Modifier.padding(top = innerPadding.calculateTopPadding()),
                )
            }
            is CalendarLoadState.Error -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(top = innerPadding.calculateTopPadding())
                        .padding(horizontal = pageMargin(), vertical = 16.dp)
                        .navigationBarsPadding(),
                ) {
                    FitLogErrorBanner(
                        message = loadState.error.displayMessage(),
                        actions = {
                            FitLogErrorBannerAction(
                                label = stringResource(R.string.common_retry),
                                onClick = { onAction(CalendarAction.RetryLoad) },
                            )
                        },
                    )
                }
            }
            is CalendarLoadState.Ready -> {
                val month = loadState.month
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(scrollState)
                        .padding(top = innerPadding.calculateTopPadding())
                        .navigationBarsPadding()
                        .padding(bottom = 24.dp),
                ) {
                    state.error?.let { error ->
                        FitLogErrorBanner(
                            message = error.displayMessage(),
                            modifier = Modifier.padding(
                                horizontal = pageMargin(),
                                vertical = 4.dp,
                            ),
                            actions = {
                                FitLogErrorBannerAction(
                                    label = stringResource(R.string.common_dismiss),
                                    onClick = { onAction(CalendarAction.ClearError) },
                                )
                            },
                        )
                    }

                    FitLogDocumentTitle(
                        text = stringResource(R.string.calendar_title),
                        endContent = {
                            FitLogPill(
                                text = pluralStringResource(
                                    R.plurals.calendar_month_training_days,
                                    month.trainingCount,
                                    month.trainingCount,
                                ),
                                tone = FitLogPillTone.Accent,
                                animateNumbers = true,
                            )
                        },
                    )

                    CalendarMonthCard(
                        month = month,
                        pages = loadState.pages,
                        onSelectDay = selectDay,
                        onTapEmptyDay = tapEmptyDay,
                        onMonthSettled = goToMonth,
                        modifier = Modifier.padding(horizontal = pageMargin()),
                    )

                    if (month.selectedDay == null) {
                        Text(
                            text = stringResource(R.string.calendar_empty_month),
                            style = MaterialTheme.typography.bodyMedium,
                            color = FitLogTokens.colors.inkSub,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = pageMargin(), vertical = 24.dp),
                        )
                    } else {
                        val previewModifier = Modifier
                            .padding(horizontal = pageMargin())
                            .padding(top = 12.dp)
                        val previewState = state.previewState
                        val previewDisplay = when (previewState) {
                            is CalendarPreviewState.Loading -> previewState.previous?.let { previous ->
                                CalendarPreviewDisplay(
                                    preview = previous,
                                    isLoading = true,
                                )
                            }
                            is CalendarPreviewState.Ready -> CalendarPreviewDisplay(
                                preview = previewState.preview,
                                isLoading = false,
                            )
                            else -> null
                        }
                        if (previewDisplay != null) {
                            CalendarPreviewTransition(
                                display = previewDisplay,
                                onOpenRecord = onOpenRecord,
                                modifier = previewModifier,
                            )
                        } else {
                            when (previewState) {
                                is CalendarPreviewState.Loading -> {
                                    if (rememberDelayedVisibility(true)) {
                                        FitLogCard(modifier = previewModifier) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(vertical = 24.dp),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                FitLogLoadingIndicator(
                                                    loading = true,
                                                    delayMillis = 0L,
                                                )
                                            }
                                        }
                                    }
                                }
                                is CalendarPreviewState.Error -> {
                                    FitLogErrorBanner(
                                        message = previewState.error.displayMessage(),
                                        modifier = previewModifier,
                                        actions = {
                                            FitLogErrorBannerAction(
                                                label = stringResource(R.string.common_retry),
                                                onClick = { onAction(CalendarAction.RetryPreview) },
                                            )
                                        },
                                    )
                                }
                                else -> Unit
                            }
                        }
                    }
                }
            }
        }
    }

    pendingBackfillDate?.let { date ->
        FitLogConfirmDialog(
            title = stringResource(R.string.calendar_backfill_title),
            message = stringResource(R.string.calendar_backfill_message, formatDisplayDate(date)),
            confirmLabel = stringResource(R.string.calendar_backfill_confirm),
            dismissLabel = stringResource(R.string.common_cancel),
            onConfirm = {
                pendingBackfillDateIso = null
                onBackfillDate(date)
            },
            onDismiss = { pendingBackfillDateIso = null },
            dismissTone = FitLogDialogActionTone.MUTED,
        )
    }
}

@Composable
private fun CalendarError.displayMessage(): String = when (this) {
    CalendarError.Generic -> stringResource(R.string.calendar_error_generic)
    is CalendarError.Message -> text
}

private val PreviewCalendarSummaries = listOf(
    DiarySummary(
        date = DiaryDate("2026-12-10"),
        focus = TrainingFocus.CHEST_TRICEPS,
        exerciseCount = 3,
        isRestDay = false,
        hasNote = true,
    ),
    DiarySummary(
        date = DiaryDate("2026-12-08"),
        focus = TrainingFocus.BACK_BICEPS,
        exerciseCount = 4,
        isRestDay = false,
        hasNote = false,
    ),
    DiarySummary(
        date = DiaryDate("2026-12-05"),
        focus = TrainingFocus.LEGS_CORE,
        exerciseCount = 4,
        isRestDay = false,
        hasNote = false,
    ),
    DiarySummary(
        date = DiaryDate("2026-12-03"),
        focus = TrainingFocus.SHOULDERS,
        exerciseCount = 3,
        isRestDay = false,
        hasNote = false,
    ),
    DiarySummary(
        date = DiaryDate("2026-12-01"),
        focus = TrainingFocus.CHEST_TRICEPS,
        exerciseCount = 3,
        isRestDay = false,
        hasNote = false,
    ),
)

private val PreviewCalendarToday = LocalDate.of(2026, 12, 10)

private val PreviewCalendarMonth = buildCalendarMonth(
    summaries = PreviewCalendarSummaries,
    yearMonth = YearMonth.of(2026, 12),
    today = PreviewCalendarToday,
)

private val PreviewCalendarPages = buildCalendarMonthPages(
    summaries = PreviewCalendarSummaries,
    today = PreviewCalendarToday,
)

private val PreviewCalendarState = CalendarUiState(
    loadState = CalendarLoadState.Ready(
        month = PreviewCalendarMonth,
        pages = PreviewCalendarPages,
    ),
    previewState = CalendarPreviewState.Ready(
        CalendarPreview(
            date = DiaryDate("2026-12-10"),
            focus = TrainingFocus.CHEST_TRICEPS,
            templateName = null,
            exercises = listOf(
                ExerciseEntry(
                    localId = "preview_1",
                    exerciseId = ExerciseId("bench_press"),
                    canonicalName = "杠铃卧推",
                    groups = listOf(
                        SetGroup(
                            load = Load.Weighted(amount = 60.0),
                            sets = 4,
                            reps = RepsSpec.Uniform(8),
                        ),
                    ),
                ),
                ExerciseEntry(
                    localId = "preview_2",
                    exerciseId = ExerciseId("incline_dumbbell_press"),
                    canonicalName = "上斜哑铃卧推",
                    groups = listOf(
                        SetGroup(
                            load = Load.Weighted(amount = 22.5, basis = WeightBasis.PER_SIDE),
                            sets = 3,
                            reps = RepsSpec.Uniform(10),
                        ),
                    ),
                ),
                ExerciseEntry(
                    localId = "preview_3",
                    exerciseId = ExerciseId("cable_triceps_pushdown"),
                    canonicalName = "绳索下压",
                    groups = listOf(
                        SetGroup(
                            load = Load.Weighted(amount = 25.0),
                            sets = 3,
                            reps = RepsSpec.Uniform(12),
                        ),
                    ),
                ),
            ),
        ),
    ),
)

@Preview(name = "CalendarScreen - 浅色", showBackground = true, widthDp = 390, heightDp = 844, locale = "zh-rCN")
@Composable
private fun CalendarScreenLightPreview() {
    FitLogTheme {
        CalendarScreen(
            state = PreviewCalendarState,
            onAction = {},
            onBack = {},
            onOpenRecord = {},
        )
    }
}

@Preview(
    name = "CalendarScreen - 深色",
    showBackground = true,
    widthDp = 390,
    heightDp = 844,
    locale = "zh-rCN",
    uiMode = Configuration.UI_MODE_NIGHT_YES,
)
@Composable
private fun CalendarScreenDarkPreview() {
    FitLogTheme(darkTheme = true) {
        CalendarScreen(
            state = PreviewCalendarState,
            onAction = {},
            onBack = {},
            onOpenRecord = {},
        )
    }
}

@Preview(
    name = "CalendarScreen - 补记弹窗",
    showBackground = true,
    widthDp = 390,
    heightDp = 844,
    locale = "zh-rCN",
)
@Composable
private fun CalendarScreenBackfillDialogPreview() {
    FitLogTheme {
        CalendarScreen(
            state = PreviewCalendarState,
            onAction = {},
            onBack = {},
            onOpenRecord = {},
            initialBackfillDate = DiaryDate("2026-12-09"),
        )
    }
}
