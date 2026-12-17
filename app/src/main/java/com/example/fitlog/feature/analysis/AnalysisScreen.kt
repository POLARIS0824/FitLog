package com.example.fitlog.feature.analysis

import android.content.res.Configuration
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.fitlog.R
import com.example.fitlog.core.analysis.AnalysisMuscleCategory
import com.example.fitlog.core.analysis.BestSetPerformance
import com.example.fitlog.core.analysis.ExerciseLibraryItem
import com.example.fitlog.core.analysis.MonthlyOverviewStats
import com.example.fitlog.core.analysis.MuscleGroupSetStat
import com.example.fitlog.core.analysis.PrAxis
import com.example.fitlog.core.analysis.PrBreakthroughItem
import com.example.fitlog.core.analysis.PushPullBalance
import com.example.fitlog.core.analysis.WeeklyRhythmStats
import com.example.fitlog.core.model.DiaryDate
import com.example.fitlog.core.model.ExerciseId
import com.example.fitlog.core.model.MuscleGroup
import com.example.fitlog.core.model.WeightBasis
import com.example.fitlog.core.ui.components.FitLogBackButton
import com.example.fitlog.core.ui.components.FitLogBottomDock
import com.example.fitlog.core.ui.components.FitLogCard
import com.example.fitlog.core.ui.components.FitLogDivider
import com.example.fitlog.core.ui.components.FitLogDockTab
import com.example.fitlog.core.ui.components.FitLogDocumentTitle
import com.example.fitlog.core.ui.components.FitLogErrorBanner
import com.example.fitlog.core.ui.components.FitLogErrorBannerAction
import com.example.fitlog.core.ui.components.FitLogFloatingIconButton
import com.example.fitlog.core.ui.components.FitLogLoadingPage
import com.example.fitlog.core.ui.components.FitLogModalBottomSheet
import com.example.fitlog.core.ui.components.FitLogPageScaffold
import com.example.fitlog.core.ui.components.FitLogPopoverAnchor
import com.example.fitlog.core.ui.components.FitLogPopoverHost
import com.example.fitlog.core.ui.components.FitLogPopoverMenuItem
import com.example.fitlog.core.ui.components.FitLogPopoverPlacement
import com.example.fitlog.core.ui.components.FitLogSegmentedControl
import com.example.fitlog.core.ui.components.FitLogTopBar
import com.example.fitlog.core.ui.components.pageMargin
import com.example.fitlog.core.ui.components.rememberFitLogPopoverHostState
import com.example.fitlog.core.ui.format.formatMonthLabel
import com.example.fitlog.core.ui.theme.FitLogTheme
import com.example.fitlog.core.ui.theme.FitLogTokens
import com.example.fitlog.feature.analysis.components.exerciseLibraryItems
import com.example.fitlog.feature.analysis.components.overviewSectionItems
import java.time.LocalDate
import java.time.YearMonth

private enum class AnalysisMoreAction {
    PreviousMonth,
    NextMonth,
    ResetToCurrentMonth,
    WeeklyGoal,
}

@Composable
fun AnalysisRoute(
    viewModel: AnalysisViewModel,
    onBack: () -> Unit,
    onSelectDockTab: (FitLogDockTab) -> Unit,
    onNewLog: () -> Unit,
    onOpenExerciseHistory: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.refreshIfNeeded()
    }

    val onAction: (AnalysisAction) -> Unit = remember(viewModel, onOpenExerciseHistory) {
        { action ->
            when (action) {
                is AnalysisAction.OpenExerciseHistory -> onOpenExerciseHistory(action.exerciseKey)
                else -> viewModel.onAction(action)
            }
        }
    }

    AnalysisScreen(
        state = state,
        onBack = onBack,
        onSelectDockTab = onSelectDockTab,
        onNewLog = onNewLog,
        onAction = onAction,
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AnalysisScreen(
    state: AnalysisUiState,
    onBack: () -> Unit,
    onSelectDockTab: (FitLogDockTab) -> Unit,
    onNewLog: () -> Unit,
    onAction: (AnalysisAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
    val popoverHostState = rememberFitLogPopoverHostState()
    val isScrolled by remember(listState) {
        derivedStateOf {
            listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 0
        }
    }
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val readyState = state.loadState as? AnalysisLoadState.Ready
    val isCurrentMonth = state.selectedYearMonth == YearMonth.now()

    BackHandler(enabled = popoverHostState.isOpen) {
        popoverHostState.dismiss()
    }

    FitLogPopoverHost(
        hostState = popoverHostState,
        modifier = modifier,
    ) {
        FitLogPageScaffold(
            topBar = {
                AnalysisTopBar(
                    selectedYearMonth = state.selectedYearMonth,
                    canGoPreviousMonth = readyState?.canGoPreviousMonth == true,
                    canGoNextMonth = readyState?.canGoNextMonth == true,
                    isCurrentMonth = isCurrentMonth,
                    onBack = onBack,
                    onAction = onAction,
                )
            },
            isScrolled = isScrolled,
            bottomOverlay = {
                FitLogBottomDock(
                    selectedTab = FitLogDockTab.ANALYSIS,
                    onSelectTab = onSelectDockTab,
                    onNewLog = onNewLog,
                )
            },
        ) { innerPadding ->
            when (val loadState = state.loadState) {
                AnalysisLoadState.Loading -> {
                    FitLogLoadingPage(
                        modifier = Modifier.padding(top = innerPadding.calculateTopPadding()),
                    )
                }
                is AnalysisLoadState.Error -> {
                    val errorMessage = when (val error = loadState.error) {
                        AnalysisError.Generic -> stringResource(R.string.analysis_error_generic)
                        is AnalysisError.Message -> error.text
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(top = innerPadding.calculateTopPadding())
                            .padding(horizontal = pageMargin(), vertical = 16.dp)
                            .navigationBarsPadding(),
                    ) {
                        FitLogErrorBanner(
                            message = errorMessage,
                            actions = {
                                FitLogErrorBannerAction(
                                    label = stringResource(R.string.common_retry),
                                    onClick = { onAction(AnalysisAction.RetryLoad) },
                                )
                            },
                        )
                    }
                }
                is AnalysisLoadState.Ready -> {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            top = innerPadding.calculateTopPadding(),
                            bottom = navBarBottom + 96.dp,
                        ),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        item(key = "analysis_header") {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                FitLogDocumentTitle(
                                    text = stringResource(R.string.analysis_title),
                                )
                                FitLogSegmentedControl(
                                    items = AnalysisTab.entries,
                                    selectedItem = state.selectedTab,
                                    onSelectItem = { onAction(AnalysisAction.SelectTab(it)) },
                                    label = { tab ->
                                        stringResource(
                                            when (tab) {
                                                AnalysisTab.OVERVIEW -> R.string.analysis_tab_overview
                                                AnalysisTab.LIBRARY -> R.string.analysis_tab_library
                                            },
                                        )
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = pageMargin()),
                                )
                            }
                        }

                        when (state.selectedTab) {
                            AnalysisTab.OVERVIEW -> {
                                overviewSectionItems(
                                    overview = loadState.overview,
                                    onOpenExerciseHistory = { key ->
                                        onAction(AnalysisAction.OpenExerciseHistory(key))
                                    },
                                )
                            }
                            AnalysisTab.LIBRARY -> {
                                exerciseLibraryItems(
                                    searchQuery = state.searchQuery,
                                    availableFilters = loadState.availableFilters,
                                    selectedFilter = state.selectedFilter,
                                    exercises = loadState.filteredExercises,
                                    totalExerciseCount = loadState.totalExerciseCount,
                                    onSearchQueryChange = { query ->
                                        onAction(AnalysisAction.UpdateSearchQuery(query))
                                    },
                                    onSelectFilter = { filter ->
                                        onAction(AnalysisAction.SelectMuscleFilter(filter))
                                    },
                                    onOpenExerciseHistory = { key ->
                                        onAction(AnalysisAction.OpenExerciseHistory(key))
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (state.overlay is AnalysisOverlay.WeeklyGoalSheet) {
        WeeklyGoalBottomSheet(
            selectedDays = state.weeklyGoalDays,
            onSelectDays = { onAction(AnalysisAction.SaveWeeklyGoalDays(it)) },
            onDismiss = { onAction(AnalysisAction.DismissOverlay) },
        )
    }
}

@Composable
private fun AnalysisTopBar(
    selectedYearMonth: YearMonth,
    canGoPreviousMonth: Boolean,
    canGoNextMonth: Boolean,
    isCurrentMonth: Boolean,
    onBack: () -> Unit,
    onAction: (AnalysisAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    var menuExpanded by remember { mutableStateOf(false) }

    val handleMenuAction: (AnalysisMoreAction) -> Unit = { action ->
        menuExpanded = false
        when (action) {
            AnalysisMoreAction.PreviousMonth -> onAction(AnalysisAction.PreviousMonth)
            AnalysisMoreAction.NextMonth -> onAction(AnalysisAction.NextMonth)
            AnalysisMoreAction.ResetToCurrentMonth -> onAction(AnalysisAction.ResetToCurrentMonth)
            AnalysisMoreAction.WeeklyGoal -> onAction(AnalysisAction.OpenWeeklyGoalSheet)
        }
    }

    val title = stringResource(
        R.string.calendar_month_title,
        selectedYearMonth.year,
        formatMonthLabel(selectedYearMonth.monthValue),
    )

    FitLogTopBar(
        title = title,
        modifier = modifier,
        navigationIcon = { FitLogBackButton(onClick = onBack) },
        actions = {
            FitLogPopoverAnchor(
                expanded = menuExpanded,
                onExpandedChange = { menuExpanded = it },
                placement = FitLogPopoverPlacement.BelowEnd,
                menuWidth = 188.dp,
                menuGap = 4.dp,
                onSelectKey = handleMenuAction,
                trigger = { anchorModifier ->
                    FitLogFloatingIconButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                            menuExpanded = !menuExpanded
                        },
                        modifier = anchorModifier,
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.more_horiz_24px),
                            contentDescription = stringResource(R.string.analysis_cd_more),
                            modifier = Modifier.size(20.dp),
                        )
                    }
                },
                elevatedTrigger = { onDismiss ->
                    FitLogFloatingIconButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                            onDismiss()
                        },
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.more_horiz_24px),
                            contentDescription = stringResource(R.string.analysis_cd_more),
                            modifier = Modifier.size(20.dp),
                        )
                    }
                },
            ) {
                val hasMonthActions = canGoPreviousMonth || canGoNextMonth || !isCurrentMonth
                if (canGoPreviousMonth) {
                    FitLogPopoverMenuItem(
                        key = AnalysisMoreAction.PreviousMonth,
                        label = stringResource(R.string.analysis_menu_previous_month),
                        onClick = { handleMenuAction(AnalysisMoreAction.PreviousMonth) },
                    )
                }
                if (canGoNextMonth) {
                    FitLogPopoverMenuItem(
                        key = AnalysisMoreAction.NextMonth,
                        label = stringResource(R.string.analysis_menu_next_month),
                        onClick = { handleMenuAction(AnalysisMoreAction.NextMonth) },
                    )
                }
                if (!isCurrentMonth) {
                    FitLogPopoverMenuItem(
                        key = AnalysisMoreAction.ResetToCurrentMonth,
                        label = stringResource(R.string.analysis_menu_current_month),
                        onClick = { handleMenuAction(AnalysisMoreAction.ResetToCurrentMonth) },
                    )
                }
                if (hasMonthActions) {
                    FitLogDivider(modifier = Modifier.padding(vertical = 4.dp))
                }
                FitLogPopoverMenuItem(
                    key = AnalysisMoreAction.WeeklyGoal,
                    label = stringResource(R.string.analysis_menu_weekly_goal),
                    onClick = { handleMenuAction(AnalysisMoreAction.WeeklyGoal) },
                )
            }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WeeklyGoalBottomSheet(
    selectedDays: Int,
    onSelectDays: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    FitLogModalBottomSheet(
        title = stringResource(R.string.analysis_weekly_goal_sheet_title),
        onDismissRequest = onDismiss,
    ) {
        FitLogCard {
            Column(modifier = Modifier.selectableGroup()) {
                (1..7).forEachIndexed { index, days ->
                    if (index > 0) {
                        FitLogDivider()
                    }
                    WeeklyGoalOptionRow(
                        days = days,
                        selected = days == selectedDays,
                        onClick = { onSelectDays(days) },
                    )
                }
            }
        }
    }
}

@Composable
private fun WeeklyGoalOptionRow(
    days: Int,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FitLogTokens.colors

    Row(
        modifier = modifier
            .fillMaxWidth()
            .selectable(
                selected = selected,
                role = Role.RadioButton,
                onClick = onClick,
            )
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.analysis_weekly_goal_option, days),
            style = MaterialTheme.typography.bodyLarge.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            ),
            color = colors.ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (selected) {
            Spacer(modifier = Modifier.width(12.dp))
            Icon(
                painter = painterResource(R.drawable.check_24px),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Preview(
    name = "AnalysisScreen - 训练概览",
    showBackground = true,
    widthDp = 390,
    heightDp = 844,
    locale = "zh-rCN",
)
@Composable
private fun AnalysisScreenOverviewPreview() {
    FitLogTheme {
        AnalysisScreen(
            state = PreviewAnalysisState,
            onBack = {},
            onSelectDockTab = {},
            onNewLog = {},
            onAction = {},
        )
    }
}

@Preview(
    name = "AnalysisScreen - 训练概览深色",
    showBackground = true,
    widthDp = 390,
    heightDp = 844,
    locale = "zh-rCN",
    uiMode = Configuration.UI_MODE_NIGHT_YES,
)
@Composable
private fun AnalysisScreenOverviewDarkPreview() {
    FitLogTheme(darkTheme = true) {
        AnalysisScreen(
            state = PreviewAnalysisState,
            onBack = {},
            onSelectDockTab = {},
            onNewLog = {},
            onAction = {},
        )
    }
}

@Preview(
    name = "AnalysisScreen - 动作库",
    showBackground = true,
    widthDp = 390,
    heightDp = 844,
    locale = "zh-rCN",
)
@Composable
private fun AnalysisScreenLibraryPreview() {
    FitLogTheme {
        AnalysisScreen(
            state = PreviewAnalysisLibraryState,
            onBack = {},
            onSelectDockTab = {},
            onNewLog = {},
            onAction = {},
        )
    }
}

@Preview(
    name = "AnalysisScreen - 每周目标",
    showBackground = true,
    widthDp = 390,
    heightDp = 844,
    locale = "zh-rCN",
)
@Composable
private fun AnalysisScreenWeeklyGoalPreview() {
    FitLogTheme {
        AnalysisScreen(
            state = PreviewAnalysisState.copy(overlay = AnalysisOverlay.WeeklyGoalSheet),
            onBack = {},
            onSelectDockTab = {},
            onNewLog = {},
            onAction = {},
        )
    }
}

private val PreviewAnalysisMonth = YearMonth.of(2026, 12)

private val PreviewBenchPr = BestSetPerformance(
    date = DiaryDate("2026-12-08"),
    axis = PrAxis.TOTAL,
    originalBasis = WeightBasis.TOTAL,
    displayWeightKg = 75.0,
    reps = 5,
    estimated1RmKg = 84.0,
)

private val PreviewInclinePr = BestSetPerformance(
    date = DiaryDate("2026-12-06"),
    axis = PrAxis.PER_SIDE,
    originalBasis = WeightBasis.PER_SIDE,
    displayWeightKg = 22.5,
    reps = 10,
    estimated1RmKg = null,
)

private val PreviewDipsPr = BestSetPerformance(
    date = DiaryDate("2026-12-01"),
    axis = PrAxis.BODYWEIGHT_PROGRESSION,
    originalBasis = WeightBasis.BODYWEIGHT,
    displayWeightKg = null,
    reps = 12,
    estimated1RmKg = null,
)

private val PreviewAnalysisOverview = MonthlyOverviewStats(
    yearMonth = PreviewAnalysisMonth,
    totalVolumeKg = 148_500.0,
    trainingDays = 16,
    prBreakthroughCount = 4,
    weeklyRhythm = WeeklyRhythmStats(
        weekStart = LocalDate.of(2026, 12, 7),
        completedDays = 4,
        targetDays = 5,
        dayTrained = listOf(true, true, true, true, false, false, false),
        todayIndex = 3,
    ),
    weeklyMuscleSets = listOf(
        MuscleGroupSetStat(AnalysisMuscleCategory.CHEST, 16, 1f),
        MuscleGroupSetStat(AnalysisMuscleCategory.BACK, 14, 0.875f),
        MuscleGroupSetStat(AnalysisMuscleCategory.LEGS, 11, 0.6875f),
    ),
    pushPullBalance = PushPullBalance.BALANCED,
    recentPrs = listOf(
        PrBreakthroughItem(
            exerciseKey = "bench_press",
            exerciseId = ExerciseId("barbell_bench_press"),
            exerciseName = "平板杠铃卧推",
            date = DiaryDate("2026-12-08"),
            bestSet = PreviewBenchPr,
        ),
        PrBreakthroughItem(
            exerciseKey = "lat_pulldown",
            exerciseId = ExerciseId("lat_pulldown"),
            exerciseName = "高位下拉",
            date = DiaryDate("2026-12-04"),
            bestSet = BestSetPerformance(
                date = DiaryDate("2026-12-04"),
                axis = PrAxis.TOTAL,
                originalBasis = WeightBasis.TOTAL,
                displayWeightKg = 50.0,
                reps = 10,
                estimated1RmKg = 66.7,
            ),
        ),
    ),
)

private val PreviewAnalysisFilters = listOf(
    MuscleFilter.All,
    MuscleFilter.Specific(MuscleGroup.CHEST),
    MuscleFilter.Specific(MuscleGroup.BACK),
    MuscleFilter.Specific(MuscleGroup.LEGS),
    MuscleFilter.Specific(MuscleGroup.SHOULDERS),
    MuscleFilter.Other,
)

private val PreviewChestExercises = listOf(
    ExerciseLibraryItem(
        exerciseKey = "bench_press",
        exerciseId = ExerciseId("barbell_bench_press"),
        name = "平板杠铃卧推",
        aliases = listOf("卧推", "bench press"),
        primaryMuscle = MuscleGroup.CHEST,
        category = AnalysisMuscleCategory.CHEST,
        lastDate = DiaryDate("2026-12-10"),
        lastBasis = WeightBasis.TOTAL,
        lastDisplayWeightKg = 60.0,
        lastSetsSummary = "4×8",
        bestPr = PreviewBenchPr,
        isRecentPr = true,
    ),
    ExerciseLibraryItem(
        exerciseKey = "incline_dumbbell_press",
        exerciseId = ExerciseId("incline_dumbbell_press"),
        name = "上斜哑铃卧推",
        aliases = listOf("上斜卧推"),
        primaryMuscle = MuscleGroup.CHEST,
        category = AnalysisMuscleCategory.CHEST,
        lastDate = DiaryDate("2026-12-06"),
        lastBasis = WeightBasis.PER_SIDE,
        lastDisplayWeightKg = 22.5,
        lastSetsSummary = "3×10",
        bestPr = PreviewInclinePr,
        isRecentPr = false,
    ),
    ExerciseLibraryItem(
        exerciseKey = "dumbbell_fly",
        exerciseId = ExerciseId("dumbbell_fly"),
        name = "哑铃飞鸟",
        aliases = listOf("飞鸟"),
        primaryMuscle = MuscleGroup.CHEST,
        category = AnalysisMuscleCategory.CHEST,
        lastDate = DiaryDate("2026-12-03"),
        lastBasis = WeightBasis.TOTAL,
        lastDisplayWeightKg = 12.0,
        lastSetsSummary = "3×12",
        bestPr = null,
        isRecentPr = false,
    ),
    ExerciseLibraryItem(
        exerciseKey = "parallel_bar_dips",
        exerciseId = ExerciseId("parallel_bar_dips"),
        name = "双杠臂屈伸",
        aliases = listOf("双杠"),
        primaryMuscle = MuscleGroup.CHEST,
        category = AnalysisMuscleCategory.CHEST,
        lastDate = DiaryDate("2026-12-01"),
        lastBasis = WeightBasis.BODYWEIGHT,
        lastDisplayWeightKg = null,
        lastSetsSummary = "3×12",
        bestPr = PreviewDipsPr,
        isRecentPr = false,
    ),
)

private val PreviewAnalysisState = AnalysisUiState(
    selectedYearMonth = PreviewAnalysisMonth,
    selectedTab = AnalysisTab.OVERVIEW,
    weeklyGoalDays = 5,
    loadState = AnalysisLoadState.Ready(
        overview = PreviewAnalysisOverview,
        availableFilters = PreviewAnalysisFilters,
        filteredExercises = PreviewChestExercises,
        totalExerciseCount = 9,
        canGoPreviousMonth = true,
        canGoNextMonth = false,
    ),
)

private val PreviewAnalysisLibraryState = PreviewAnalysisState.copy(
    selectedTab = AnalysisTab.LIBRARY,
    selectedFilter = MuscleFilter.Specific(MuscleGroup.CHEST),
)
