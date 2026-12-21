package com.example.fitlog.feature.analysis

import android.content.res.Configuration
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.fitlog.R
import com.example.fitlog.core.analysis.AnalysisMuscleCategory
import com.example.fitlog.core.analysis.BestSetPerformance
import com.example.fitlog.core.analysis.CoachActionAdvice
import com.example.fitlog.core.analysis.CoachDiagnosis
import com.example.fitlog.core.analysis.CoachHeadline
import com.example.fitlog.core.analysis.CoreLiftPoint
import com.example.fitlog.core.analysis.CoreLiftTrendCard
import com.example.fitlog.core.analysis.DiagnosisTabStats
import com.example.fitlog.core.analysis.LiftTrendDirection
import com.example.fitlog.core.analysis.MonthlyTonnageItem
import com.example.fitlog.core.analysis.MuscleStimulusItem
import com.example.fitlog.core.analysis.MuscleVolumeZone
import com.example.fitlog.core.analysis.PrAxis
import com.example.fitlog.core.analysis.PrBreakthroughItem
import com.example.fitlog.core.analysis.ProfileArchiveTabStats
import com.example.fitlog.core.analysis.PushPullBalance
import com.example.fitlog.core.analysis.RepRangeFocus
import com.example.fitlog.core.analysis.RepRangeProfileStats
import com.example.fitlog.core.analysis.TrainingRhythmStats
import com.example.fitlog.core.analysis.TrainingRhythmStatus
import com.example.fitlog.core.analysis.WeeklyLoadBar
import com.example.fitlog.core.analysis.WeeklyLoadWaveStats
import com.example.fitlog.core.model.DiaryDate
import com.example.fitlog.core.model.ExerciseId
import com.example.fitlog.core.model.WeightBasis
import com.example.fitlog.core.ui.components.FitLogDocumentTitle
import com.example.fitlog.core.ui.components.FitLogErrorBanner
import com.example.fitlog.core.ui.components.FitLogErrorBannerAction
import com.example.fitlog.core.ui.components.FitLogLoadingPage
import com.example.fitlog.core.ui.components.FitLogPageScaffold
import com.example.fitlog.core.ui.components.FitLogSegmentedControl
import com.example.fitlog.core.ui.components.FitLogTopBar
import com.example.fitlog.core.ui.components.pageMargin
import com.example.fitlog.core.ui.theme.FitLogMotion
import com.example.fitlog.core.ui.theme.FitLogTheme
import com.example.fitlog.feature.analysis.components.AnalysisMetricInfoDialog
import com.example.fitlog.feature.analysis.components.WeeklyTargetSetsBottomSheet
import com.example.fitlog.feature.analysis.components.diagnosisSectionItems
import com.example.fitlog.feature.analysis.components.profileArchiveSectionItems
import java.time.LocalDate
import java.time.YearMonth

@Composable
fun AnalysisRoute(
    viewModel: AnalysisViewModel,
    onOpenExerciseHistory: (String) -> Unit,
    onOpenExerciseLibrary: () -> Unit,
    onOpenMonthlyTonnageArchive: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.refreshIfNeeded()
    }

    val onAction: (AnalysisAction) -> Unit = remember(
        viewModel,
        onOpenExerciseHistory,
        onOpenExerciseLibrary,
        onOpenMonthlyTonnageArchive,
    ) {
        { action ->
            when (action) {
                is AnalysisAction.OpenExerciseHistory -> onOpenExerciseHistory(action.exerciseKey)
                AnalysisAction.OpenExerciseLibrary -> onOpenExerciseLibrary()
                AnalysisAction.OpenMonthlyTonnageArchive -> onOpenMonthlyTonnageArchive()
                else -> viewModel.onAction(action)
            }
        }
    }

    AnalysisScreen(
        state = state,
        onAction = onAction,
        modifier = modifier,
    )
}

@Composable
fun AnalysisScreen(
    state: AnalysisUiState,
    onAction: (AnalysisAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val diagnosisListState = rememberLazyListState()
    val profileListState = rememberLazyListState()
    val activeListState = when (state.selectedTab) {
        AnalysisTab.DIAGNOSIS -> diagnosisListState
        AnalysisTab.PROFILE_ARCHIVE -> profileListState
    }
    val isScrolled by remember(activeListState) {
        derivedStateOf {
            activeListState.firstVisibleItemIndex > 0 || activeListState.firstVisibleItemScrollOffset > 0
        }
    }
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    FitLogPageScaffold(
        modifier = modifier,
        topBar = {
            FitLogTopBar(title = "")
        },
        isScrolled = isScrolled,
    ) { innerPadding ->
        val enterSpec = FitLogMotion.t3EnterSpec<Float>()
        val exitSpec = FitLogMotion.t3ExitSpec<Float>()
        AnimatedContent(
            targetState = state.loadState,
            contentKey = { it::class },
            transitionSpec = { fadeIn(enterSpec) togetherWith fadeOut(exitSpec) },
            label = "analysis_load_state",
        ) { loadState ->
            when (loadState) {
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
                        state = activeListState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            top = innerPadding.calculateTopPadding(),
                            bottom = navBarBottom + 96.dp,
                        ),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        item(key = "analysis_header", contentType = "analysis_header") {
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
                                                AnalysisTab.DIAGNOSIS -> R.string.analysis_tab_diagnosis
                                                AnalysisTab.PROFILE_ARCHIVE -> R.string.analysis_tab_profile_archive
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
                            AnalysisTab.DIAGNOSIS -> {
                                diagnosisSectionItems(
                                    diagnosis = loadState.diagnosis,
                                    onOpenExerciseHistory = { key ->
                                        onAction(AnalysisAction.OpenExerciseHistory(key))
                                    },
                                    onOpenWeeklyTargetSetsSheet = {
                                        onAction(AnalysisAction.OpenWeeklyTargetSetsSheet)
                                    },
                                    onOpenMetricInfo = { topic ->
                                        onAction(AnalysisAction.OpenMetricInfo(topic))
                                    },
                                    onClickPushPullBalance = {
                                        onAction(AnalysisAction.ClickPushPullBalance)
                                    },
                                )
                            }
                            AnalysisTab.PROFILE_ARCHIVE -> {
                                profileArchiveSectionItems(
                                    profileArchive = loadState.profileArchive,
                                    onOpenExerciseHistory = { key ->
                                        onAction(AnalysisAction.OpenExerciseHistory(key))
                                    },
                                    onOpenExerciseLibrary = {
                                        onAction(AnalysisAction.OpenExerciseLibrary)
                                    },
                                    onOpenMonthlyTonnageArchive = {
                                        onAction(AnalysisAction.OpenMonthlyTonnageArchive)
                                    },
                                    onOpenMetricInfo = { topic ->
                                        onAction(AnalysisAction.OpenMetricInfo(topic))
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    when (val overlay = state.overlay) {
        AnalysisOverlay.None -> Unit
        AnalysisOverlay.WeeklyTargetSetsSheet -> {
            val recentFourWeekAvg = (state.loadState as? AnalysisLoadState.Ready)
                ?.diagnosis
                ?.weeklyLoadWave
                ?.weeks
                ?.takeLast(4)
                ?.takeIf { it.isNotEmpty() }
                ?.map { it.effectiveSets }
                ?.average()
                ?.let { kotlin.math.round(it).toInt() }
            WeeklyTargetSetsBottomSheet(
                selectedSets = state.weeklyTargetSets,
                recentFourWeekAverageSets = recentFourWeekAvg,
                onSaveSets = { onAction(AnalysisAction.SaveWeeklyTargetSets(it)) },
                onDismiss = { onAction(AnalysisAction.DismissOverlay) },
            )
        }
        is AnalysisOverlay.MetricInfoDialog -> {
            AnalysisMetricInfoDialog(
                topic = overlay.topic,
                onDismiss = { onAction(AnalysisAction.DismissOverlay) },
            )
        }
    }
}

@Preview(
    name = "AnalysisScreen - 状态诊断",
    showBackground = true,
    widthDp = 390,
    heightDp = 1280,
    locale = "zh-rCN",
)
@Composable
private fun AnalysisScreenDiagnosisPreview() {
    FitLogTheme {
        AnalysisScreen(
            state = PreviewDiagnosisState,
            onAction = {},
        )
    }
}

@Preview(
    name = "AnalysisScreen - Diagnosis (EN)",
    showBackground = true,
    widthDp = 360,
    heightDp = 1440,
    locale = "en",
)
@Composable
private fun AnalysisScreenDiagnosisEnPreview() {
    FitLogTheme {
        AnalysisScreen(
            state = PreviewDiagnosisStateEn,
            onAction = {},
        )
    }
}

@Preview(
    name = "AnalysisScreen - 状态诊断深色",
    showBackground = true,
    widthDp = 390,
    heightDp = 1280,
    locale = "zh-rCN",
    uiMode = Configuration.UI_MODE_NIGHT_YES,
)
@Composable
private fun AnalysisScreenDiagnosisDarkPreview() {
    FitLogTheme(darkTheme = true) {
        AnalysisScreen(
            state = PreviewDiagnosisState,
            onAction = {},
        )
    }
}

@Preview(
    name = "AnalysisScreen - 画像与档案",
    showBackground = true,
    widthDp = 390,
    heightDp = 1380,
    locale = "zh-rCN",
)
@Composable
private fun AnalysisScreenProfileArchivePreview() {
    FitLogTheme {
        AnalysisScreen(
            state = PreviewDiagnosisState.copy(selectedTab = AnalysisTab.PROFILE_ARCHIVE),
            onAction = {},
        )
    }
}

@Preview(
    name = "AnalysisScreen - Profile & Archive (EN)",
    showBackground = true,
    widthDp = 390,
    heightDp = 1380,
    locale = "en",
)
@Composable
private fun AnalysisScreenProfileArchiveEnPreview() {
    FitLogTheme {
        AnalysisScreen(
            state = PreviewDiagnosisStateEn.copy(selectedTab = AnalysisTab.PROFILE_ARCHIVE),
            onAction = {},
        )
    }
}

@Preview(
    name = "AnalysisScreen - 画像与档案深色",
    showBackground = true,
    widthDp = 390,
    heightDp = 1380,
    locale = "zh-rCN",
    uiMode = Configuration.UI_MODE_NIGHT_YES,
)
@Composable
private fun AnalysisScreenProfileArchiveDarkPreview() {
    FitLogTheme(darkTheme = true) {
        AnalysisScreen(
            state = PreviewDiagnosisState.copy(selectedTab = AnalysisTab.PROFILE_ARCHIVE),
            onAction = {},
        )
    }
}

private val PreviewMonth = YearMonth.of(2026, 12)

private val PreviewDiagnosisStats = DiagnosisTabStats(
    coachDiagnosis = CoachDiagnosis(
        headline = CoachHeadline.PROGRESSION_STRONG,
        advice = CoachActionAdvice.NeglectedMuscle(
            category = AnalysisMuscleCategory.LEGS,
            daysSinceLastTrained = 6,
        ),
    ),
    coreLifts = listOf(
        CoreLiftTrendCard(
            exerciseKey = "barbell_bench_press",
            exerciseId = ExerciseId("barbell_bench_press"),
            name = "平板杠铃卧推",
            latestEstimated1RmKg = 84.0,
            deltaPercent = 4.2,
            trendDirection = LiftTrendDirection.UP,
            points = listOf(
                CoreLiftPoint(DiaryDate("2026-10-20"), 80.5),
                CoreLiftPoint(DiaryDate("2026-11-05"), 81.5),
                CoreLiftPoint(DiaryDate("2026-11-22"), 83.0),
                CoreLiftPoint(DiaryDate("2026-12-08"), 84.0),
            ),
        ),
        CoreLiftTrendCard(
            exerciseKey = "barbell_squat",
            exerciseId = ExerciseId("barbell_squat"),
            name = "颈后深蹲",
            latestEstimated1RmKg = 118.0,
            deltaPercent = 5.4,
            trendDirection = LiftTrendDirection.UP,
            points = listOf(
                CoreLiftPoint(DiaryDate("2026-10-22"), 112.0),
                CoreLiftPoint(DiaryDate("2026-11-10"), 115.0),
                CoreLiftPoint(DiaryDate("2026-12-06"), 118.0),
            ),
        ),
        CoreLiftTrendCard(
            exerciseKey = "barbell_deadlift",
            exerciseId = ExerciseId("barbell_deadlift"),
            name = "传统硬拉",
            latestEstimated1RmKg = 145.0,
            deltaPercent = 0.0,
            trendDirection = LiftTrendDirection.FLAT,
            points = listOf(
                CoreLiftPoint(DiaryDate("2026-10-25"), 145.0),
                CoreLiftPoint(DiaryDate("2026-11-18"), 145.5),
                CoreLiftPoint(DiaryDate("2026-12-05"), 145.0),
            ),
        ),
        CoreLiftTrendCard(
            exerciseKey = "weighted_pull_up",
            exerciseId = ExerciseId("weighted_pull_up"),
            name = "负重引体向上",
            latestEstimated1RmKg = 92.0,
            deltaPercent = -2.1,
            trendDirection = LiftTrendDirection.DOWN,
            points = listOf(
                CoreLiftPoint(DiaryDate("2026-10-21"), 94.0),
                CoreLiftPoint(DiaryDate("2026-11-15"), 93.2),
                CoreLiftPoint(DiaryDate("2026-12-09"), 92.0),
            ),
        ),
    ),
    muscleStimulus = listOf(
        MuscleStimulusItem(AnalysisMuscleCategory.BACK, 16, 2, MuscleVolumeZone.SWEET_SPOT, false),
        MuscleStimulusItem(AnalysisMuscleCategory.CHEST, 14, 1, MuscleVolumeZone.SWEET_SPOT, false),
        MuscleStimulusItem(AnalysisMuscleCategory.SHOULDERS, 11, 1, MuscleVolumeZone.SWEET_SPOT, false),
        MuscleStimulusItem(AnalysisMuscleCategory.ARMS, 9, 2, MuscleVolumeZone.LOW, false),
        MuscleStimulusItem(AnalysisMuscleCategory.LEGS, 4, 6, MuscleVolumeZone.LOW, true),
    ),
    pushPullBalance = PushPullBalance.BALANCED,
    weeklyLoadWave = WeeklyLoadWaveStats(
        targetSets = 50,
        consecutiveTargetWeeks = 5,
        weeks = listOf(
            WeeklyLoadBar(LocalDate.of(2026, 10, 26), 46, false, false),
            WeeklyLoadBar(LocalDate.of(2026, 11, 2), 52, false, true),
            WeeklyLoadBar(LocalDate.of(2026, 11, 9), 58, false, true),
            WeeklyLoadBar(LocalDate.of(2026, 11, 16), 54, false, true),
            WeeklyLoadBar(LocalDate.of(2026, 11, 23), 62, false, true),
            WeeklyLoadBar(LocalDate.of(2026, 11, 30), 66, false, true),
            WeeklyLoadBar(LocalDate.of(2026, 12, 7), 64, false, true),
            WeeklyLoadBar(LocalDate.of(2026, 12, 14), 54, true, true),
        ),
    ),
)

private val PreviewProfileArchiveStats = ProfileArchiveTabStats(
    trainingRhythm = TrainingRhythmStats(
        status = TrainingRhythmStatus.CONSISTENT,
        weeklyAverage90d = 3.8,
        bestTargetStreakWeeks = 5,
        totalTrainingDays = 68,
        heatmapLevels = listOf(
            2, 0, 3, 1, 4, 2, 0,
            0, 3, 0, 1, 3, 0, 1,
            3, 0, 4, 2, 0, 3, 0,
            2, 2, 0, 4, 2, 0, 2,
            0, 4, 2, 0, 3, 2, 0,
            4, 0, 2, 0, 1, 4, 0,
            2, 3, 0, 4, 2, 1, 2,
            3, 0, 4, 0, 3, 2, 0,
            0, 3, 2, 3, 0, 4, 1,
            4, 1, 0, 4, 2, 2, 2,
            3, 0, 4, 2, 4, 2, 0,
            4, 3, 0, 3, 4, 0, 0,
        ),
    ),
    repRangeProfile = RepRangeProfileStats(
        totalSets = 264,
        strengthSets = 63,
        hypertrophySets = 153,
        enduranceSets = 48,
        strengthPercent = 24,
        hypertrophyPercent = 58,
        endurancePercent = 18,
        focus = RepRangeFocus.HYPERTROPHY,
    ),
    currentMonth = PreviewMonth,
    recentPrs = listOf(
        PrBreakthroughItem(
            exerciseKey = "barbell_bench_press",
            exerciseId = ExerciseId("barbell_bench_press"),
            exerciseName = "平板杠铃卧推",
            date = DiaryDate("2026-12-05"),
            bestSet = BestSetPerformance(
                date = DiaryDate("2026-12-05"),
                axis = PrAxis.TOTAL,
                originalBasis = WeightBasis.TOTAL,
                displayWeightKg = 75.0,
                reps = 5,
                estimated1RmKg = 84.0,
            ),
        ),
        PrBreakthroughItem(
            exerciseKey = "barbell_squat",
            exerciseId = ExerciseId("barbell_squat"),
            exerciseName = "高杠颈后深蹲",
            date = DiaryDate("2026-12-06"),
            bestSet = BestSetPerformance(
                date = DiaryDate("2026-12-06"),
                axis = PrAxis.TOTAL,
                originalBasis = WeightBasis.TOTAL,
                displayWeightKg = 105.0,
                reps = 5,
                estimated1RmKg = 118.0,
            ),
        ),
        PrBreakthroughItem(
            exerciseKey = "weighted_pull_up",
            exerciseId = ExerciseId("weighted_pull_up"),
            exerciseName = "负重引体向上",
            date = DiaryDate("2026-12-08"),
            bestSet = BestSetPerformance(
                date = DiaryDate("2026-12-08"),
                axis = PrAxis.BODYWEIGHT_PROGRESSION,
                originalBasis = WeightBasis.ADDED,
                displayWeightKg = 15.0,
                reps = 6,
                estimated1RmKg = null,
            ),
        ),
    ),
    totalExerciseCount = 42,
    currentMonthTonnage = MonthlyTonnageItem(
        yearMonth = PreviewMonth,
        totalVolumeKg = 38_400.0,
        trainingDays = 14,
        totalEffectiveSets = 212,
        prBreakthroughCount = 4,
    ),
    currentMonthTonnageDeltaPercent = 12.4,
    monthlyArchive = listOf(
        MonthlyTonnageItem(
            yearMonth = PreviewMonth,
            totalVolumeKg = 38_400.0,
            trainingDays = 14,
            totalEffectiveSets = 212,
            prBreakthroughCount = 4,
        ),
    ),
)

private val PreviewDiagnosisState = AnalysisUiState(
    selectedTab = AnalysisTab.DIAGNOSIS,
    weeklyTargetSets = 50,
    loadState = AnalysisLoadState.Ready(
        diagnosis = PreviewDiagnosisStats,
        profileArchive = PreviewProfileArchiveStats,
    ),
)

private val PreviewDiagnosisStateEn = AnalysisUiState(
    selectedTab = AnalysisTab.DIAGNOSIS,
    weeklyTargetSets = 50,
    loadState = AnalysisLoadState.Ready(
        diagnosis = PreviewDiagnosisStats.copy(
            coreLifts = listOf(
                PreviewDiagnosisStats.coreLifts[0].copy(
                    name = "Flat Barbell Bench Press",
                    latestEstimated1RmKg = 25.2,
                ),
                PreviewDiagnosisStats.coreLifts[1].copy(
                    name = "High-Bar Back Squat",
                    latestEstimated1RmKg = 118.5,
                ),
                PreviewDiagnosisStats.coreLifts[2].copy(
                    name = "Conventional Deadlift",
                    latestEstimated1RmKg = 145.5,
                ),
                PreviewDiagnosisStats.coreLifts[3].copy(
                    name = "Weighted Pull-Up",
                    latestEstimated1RmKg = 92.0,
                ),
            ),
        ),
        profileArchive = PreviewProfileArchiveStats.copy(
            recentPrs = listOf(
                PreviewProfileArchiveStats.recentPrs[0].copy(exerciseName = "Flat Barbell Bench Press"),
                PreviewProfileArchiveStats.recentPrs[1].copy(exerciseName = "High-Bar Back Squat"),
                PreviewProfileArchiveStats.recentPrs[2].copy(exerciseName = "Weighted Pull-Up"),
            ),
        ),
    ),
)
