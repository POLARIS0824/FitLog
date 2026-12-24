package com.example.fitlog.feature.analysis

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.fitlog.R
import com.example.fitlog.core.analysis.BestSetPerformance
import com.example.fitlog.core.analysis.ExerciseHistoryPoint
import com.example.fitlog.core.analysis.ExerciseHistoryRange
import com.example.fitlog.core.analysis.ExerciseHistoryRecord
import com.example.fitlog.core.analysis.ExerciseHistoryStats
import com.example.fitlog.core.analysis.PrAxis
import com.example.fitlog.core.model.DiaryDate
import com.example.fitlog.core.model.Load
import com.example.fitlog.core.model.MuscleGroup
import com.example.fitlog.core.model.RepsSpec
import com.example.fitlog.core.model.SetGroup
import com.example.fitlog.core.model.WeightBasis
import com.example.fitlog.core.model.WeightUnit
import com.example.fitlog.core.ui.components.FitLogBackButton
import com.example.fitlog.core.ui.components.FitLogCard
import com.example.fitlog.core.ui.components.FitLogDivider
import com.example.fitlog.core.ui.components.FitLogDocumentTitle
import com.example.fitlog.core.ui.components.FitLogErrorBanner
import com.example.fitlog.core.ui.components.FitLogErrorBannerAction
import com.example.fitlog.core.ui.components.FitLogFloatingIconButton
import com.example.fitlog.core.ui.components.FitLogLoadingPage
import com.example.fitlog.core.ui.components.FitLogPageScaffold
import com.example.fitlog.core.ui.components.FitLogPill
import com.example.fitlog.core.ui.components.FitLogPillTone
import com.example.fitlog.core.ui.components.FitLogPopoverAnchor
import com.example.fitlog.core.ui.components.FitLogPopoverHost
import com.example.fitlog.core.ui.components.FitLogPopoverMenuItem
import com.example.fitlog.core.ui.components.FitLogPopoverPlacement
import com.example.fitlog.core.ui.components.FitLogSegmentedControl
import com.example.fitlog.core.ui.components.FitLogTopBar
import com.example.fitlog.core.ui.components.pageMargin
import com.example.fitlog.core.ui.format.formatDisplayDate
import com.example.fitlog.core.ui.format.formatMonthDay
import com.example.fitlog.core.ui.theme.FitLogTheme
import com.example.fitlog.core.ui.theme.FitLogTokens
import com.example.fitlog.core.ui.theme.tabular
import com.example.fitlog.feature.analysis.components.ExerciseTrendChart

@Composable
fun ExerciseHistoryRoute(
    viewModel: ExerciseHistoryViewModel,
    onBack: () -> Unit,
    onOpenDiaryDate: (DiaryDate) -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.refreshIfNeeded()
    }

    val onAction: (ExerciseHistoryAction) -> Unit = remember(viewModel, onOpenDiaryDate) {
        { action ->
            when (action) {
                is ExerciseHistoryAction.OpenDiaryDate -> onOpenDiaryDate(action.date)
                else -> viewModel.onAction(action)
            }
        }
    }

    ExerciseHistoryScreen(
        state = state,
        onBack = onBack,
        onAction = onAction,
        modifier = modifier,
    )
}

@Composable
fun ExerciseHistoryScreen(
    state: ExerciseHistoryUiState,
    onBack: () -> Unit,
    onAction: (ExerciseHistoryAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FitLogTokens.colors
    val haptic = LocalHapticFeedback.current
    val listState = rememberLazyListState()
    val isScrolled by remember {
        derivedStateOf {
            listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 0
        }
    }
    var rangeMenuExpanded by remember { mutableStateOf(false) }

    val topBarTitle = when (val loadState = state.loadState) {
        is ExerciseHistoryLoadState.Ready -> {
            val muscleName = formatMuscleDisplayName(loadState.stats.primaryMuscle)
            val basisLabel = stringResource(basisLabelRes(loadState.stats.dominantBasis))
            "$muscleName · $basisLabel"
        }
        else -> ""
    }

    val handleRangeSelect: (ExerciseHistoryRange) -> Unit = { range ->
        rangeMenuExpanded = false
        onAction(ExerciseHistoryAction.SelectRange(range))
    }

    FitLogPopoverHost(modifier = modifier) {
        FitLogPageScaffold(
            isScrolled = isScrolled,
            topBar = {
                FitLogTopBar(
                    title = topBarTitle,
                    navigationIcon = { FitLogBackButton(onClick = onBack) },
                    actions = {
                        FitLogPopoverAnchor(
                            expanded = rangeMenuExpanded,
                            onExpandedChange = { rangeMenuExpanded = it },
                            placement = FitLogPopoverPlacement.BelowEnd,
                            menuWidth = 176.dp,
                            menuGap = 4.dp,
                            onSelectKey = handleRangeSelect,
                            trigger = { anchorModifier ->
                                FitLogFloatingIconButton(
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                                        rangeMenuExpanded = !rangeMenuExpanded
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
                            ExerciseHistoryRange.entries.forEach { range ->
                                FitLogPopoverMenuItem(
                                    key = range,
                                    label = stringResource(rangeLabelRes(range)),
                                    selected = range == state.selectedRange,
                                    onClick = { handleRangeSelect(range) },
                                )
                            }
                        }
                    },
                )
            },
        ) { innerPadding ->
            when (val loadState = state.loadState) {
                ExerciseHistoryLoadState.Loading -> {
                    FitLogLoadingPage(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding),
                    )
                }

                is ExerciseHistoryLoadState.Error -> {
                    val errorText = when (val err = loadState.error) {
                        AnalysisError.Generic -> stringResource(R.string.analysis_error_generic)
                        is AnalysisError.Message -> err.text
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                            .padding(horizontal = pageMargin(), vertical = 16.dp),
                    ) {
                        FitLogErrorBanner(
                            message = errorText,
                            actions = {
                                FitLogErrorBannerAction(
                                    label = stringResource(R.string.common_retry),
                                    onClick = { onAction(ExerciseHistoryAction.RetryLoad) },
                                )
                            },
                        )
                    }
                }

                ExerciseHistoryLoadState.NotFound -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                            .padding(horizontal = pageMargin(), vertical = 16.dp),
                    ) {
                        FitLogCard {
                            Text(
                                text = stringResource(R.string.analysis_history_not_found),
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.inkSub,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 24.dp),
                            )
                        }
                    }
                }

                is ExerciseHistoryLoadState.Ready -> {
                    val stats = loadState.stats
                    val margin = pageMargin()
                    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            top = innerPadding.calculateTopPadding(),
                            bottom = 32.dp + navBarBottom,
                        ),
                    ) {
                        item(key = "header") {
                            FitLogDocumentTitle(
                                text = stats.name,
                                subtitle = stringResource(
                                    R.string.analysis_history_subtitle,
                                    formatMonthDay(stats.lastDate),
                                    stats.totalSessions,
                                ),
                            )
                        }

                        item(key = "summary_and_chart") {
                            ExerciseSummaryAndChartCard(
                                stats = stats,
                                selectedMetric = state.selectedMetric,
                                selectedRange = state.selectedRange,
                                onSelectMetric = { onAction(ExerciseHistoryAction.SelectMetric(it)) },
                                onOpenRangeMenu = { rangeMenuExpanded = true },
                                modifier = Modifier.padding(horizontal = margin),
                            )
                        }

                        item(key = "records_header") {
                            Text(
                                text = stringResource(R.string.analysis_history_records_title),
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontWeight = FontWeight.SemiBold,
                                ),
                                color = colors.ink,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(
                                        start = margin + 4.dp,
                                        end = margin + 4.dp,
                                        top = 20.dp,
                                        bottom = 10.dp,
                                    )
                                    .semantics { heading() },
                            )
                        }

                        item(key = "records_card") {
                            ExerciseHistoryRecordsCard(
                                records = stats.records,
                                onOpenDate = { date ->
                                    onAction(ExerciseHistoryAction.OpenDiaryDate(date))
                                },
                                modifier = Modifier.padding(horizontal = margin),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ExerciseSummaryAndChartCard(
    stats: ExerciseHistoryStats,
    selectedMetric: ExerciseHistoryMetric,
    selectedRange: ExerciseHistoryRange,
    onSelectMetric: (ExerciseHistoryMetric) -> Unit,
    onOpenRangeMenu: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FitLogTokens.colors
    val bestPrParts = formatBestPrParts(stats.bestPr)
    val est1RmValue = stats.estimated1RmKg?.let { formatCompactNumber(it) } ?: "—"
    val est1RmUnit = if (stats.estimated1RmKg != null) stringResource(R.string.exercise_unit_kg) else ""
    val lastVolumeValue = formatSessionVolumeKg(stats.lastSessionVolumeKg)
    val lastVolumeUnit = stringResource(R.string.exercise_unit_kg)

    FitLogCard(modifier = modifier) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                HistoryMetricColumn(
                    label = stringResource(R.string.analysis_history_best_pr),
                    value = bestPrParts.first,
                    suffix = bestPrParts.second,
                    valueColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    suffixColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.weight(1f),
                )
                HistoryMetricColumn(
                    label = stringResource(R.string.analysis_history_est_1rm),
                    value = est1RmValue,
                    suffix = est1RmUnit,
                    valueColor = colors.ink,
                    suffixColor = colors.inkSub,
                    modifier = Modifier.weight(1f),
                )
                HistoryMetricColumn(
                    label = stringResource(R.string.analysis_history_last_volume),
                    value = lastVolumeValue,
                    suffix = lastVolumeUnit,
                    valueColor = colors.ink,
                    suffixColor = colors.inkSub,
                    modifier = Modifier.weight(1f),
                )
            }

            FitLogDivider()

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FitLogSegmentedControl(
                        items = ExerciseHistoryMetric.entries,
                        selectedItem = selectedMetric,
                        onSelectItem = onSelectMetric,
                        label = { metric ->
                            when (metric) {
                                ExerciseHistoryMetric.WEIGHT -> stringResource(R.string.analysis_history_metric_weight)
                                ExerciseHistoryMetric.VOLUME -> stringResource(R.string.analysis_history_metric_volume)
                            }
                        },
                        modifier = Modifier.width(148.dp),
                        height = 34.dp,
                    )

                    Text(
                        text = stringResource(rangeLabelRes(selectedRange)),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.inkSub,
                        maxLines = 1,
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable(role = Role.Button, onClick = onOpenRangeMenu)
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                    )
                }

                ExerciseTrendChart(
                    points = stats.points,
                    metric = selectedMetric,
                    isAssisted = stats.dominantBasis == com.example.fitlog.core.model.WeightBasis.ASSISTED,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(176.dp),
                )
            }
        }
    }
}

@Composable
private fun HistoryMetricColumn(
    label: String,
    value: String,
    suffix: String,
    valueColor: Color,
    suffixColor: Color,
    modifier: Modifier = Modifier,
) {
    val colors = FitLogTokens.colors
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = colors.inkSub,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Row(
            verticalAlignment = Alignment.Bottom,
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge.tabular.copy(
                    fontWeight = FontWeight.Bold,
                ),
                color = valueColor,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f, fill = false)
                    .alignByBaseline(),
            )
            if (suffix.isNotEmpty()) {
                Spacer(modifier = Modifier.width(3.dp))
                Text(
                    text = suffix,
                    style = MaterialTheme.typography.labelSmall.tabular.copy(
                        fontWeight = FontWeight.Medium,
                    ),
                    color = suffixColor,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.alignByBaseline(),
                )
            }
        }
    }
}

@Composable
private fun formatBestPrParts(bestPr: BestSetPerformance?): Pair<String, String> {
    if (bestPr == null) return "—" to ""
    val weightKg = bestPr.displayWeightKg
    val kgUnit = stringResource(R.string.exercise_unit_kg)
    return when (bestPr.originalBasis) {
        WeightBasis.BODYWEIGHT -> "${bestPr.reps}" to stringResource(R.string.analysis_basis_bodyweight)
        WeightBasis.ADDED -> if (weightKg != null && weightKg > 0.0) {
            "+${formatCompactNumber(weightKg)}" to "$kgUnit×${bestPr.reps}"
        } else {
            "${bestPr.reps}" to stringResource(R.string.analysis_basis_bodyweight)
        }
        WeightBasis.ASSISTED -> if (weightKg != null && weightKg > 0.0) {
            "-${formatCompactNumber(weightKg)}" to "$kgUnit×${bestPr.reps}"
        } else {
            "${bestPr.reps}" to stringResource(R.string.analysis_basis_assisted)
        }
        WeightBasis.TOTAL, WeightBasis.PER_SIDE -> if (weightKg != null && weightKg > 0.0) {
            formatCompactNumber(weightKg) to "$kgUnit×${bestPr.reps}"
        } else {
            "×${bestPr.reps}" to ""
        }
    }
}

@Composable
private fun ExerciseHistoryRecordsCard(
    records: List<ExerciseHistoryRecord>,
    onOpenDate: (DiaryDate) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FitLogTokens.colors

    FitLogCard(modifier = modifier) {
        if (records.isEmpty()) {
            Text(
                text = stringResource(R.string.analysis_history_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.inkSub,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 24.dp),
            )
        } else {
            Column(modifier = Modifier.fillMaxWidth()) {
                records.forEachIndexed { index, record ->
                    if (index > 0) {
                        FitLogDivider()
                    }
                    ExerciseHistoryRecordRow(
                        record = record,
                        onClick = { onOpenDate(record.date) },
                    )
                }
            }
        }
    }
}

@Composable
private fun ExerciseHistoryRecordRow(
    record: ExerciseHistoryRecord,
    onClick: () -> Unit,
) {
    val colors = FitLogTokens.colors
    val subtitle = remember(record.focusLabel, record.noteSummary) {
        listOfNotNull(
            record.focusLabel?.takeIf { it.isNotBlank() },
            record.noteSummary?.takeIf { it.isNotBlank() },
        ).joinToString(" · ")
    }
    val pillText = record.bestSet
        ?.takeIf { record.isPr }
        ?.let { formatBestSetPill(it) }
        ?: formatSetGroupsPill(record.groups)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = formatDisplayDate(record.date),
                    style = MaterialTheme.typography.titleSmall.tabular.copy(
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = colors.ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (record.isPr) {
                    FitLogPill(
                        text = stringResource(R.string.analysis_history_pr_badge),
                        tone = FitLogPillTone.Accent,
                    )
                }
            }
            if (subtitle.isNotEmpty()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.inkSub,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        if (pillText.isNotEmpty()) {
            FitLogPill(
                text = pillText,
                tone = if (record.isPr) FitLogPillTone.Accent else FitLogPillTone.Neutral,
            )
        }
    }
}

@Preview(name = "ExerciseHistoryScreen - 详情页", showBackground = true, widthDp = 390, heightDp = 844, locale = "zh-rCN")
@Composable
private fun ExerciseHistoryScreenPreview() {
    val prSet = BestSetPerformance(
        date = DiaryDate("2026-12-08"),
        axis = PrAxis.TOTAL,
        originalBasis = WeightBasis.TOTAL,
        displayWeightKg = 75.0,
        reps = 5,
        estimated1RmKg = 84.0,
    )
    FitLogTheme {
        ExerciseHistoryScreen(
            state = ExerciseHistoryUiState(
                exerciseKey = "bench_press",
                selectedMetric = ExerciseHistoryMetric.WEIGHT,
                selectedRange = ExerciseHistoryRange.WEEK,
                loadState = ExerciseHistoryLoadState.Ready(
                    stats = ExerciseHistoryStats(
                        exerciseKey = "bench_press",
                        exerciseId = null,
                        name = "平板杠铃卧推",
                        primaryMuscle = MuscleGroup.CHEST,
                        dominantBasis = WeightBasis.TOTAL,
                        lastDate = DiaryDate("2026-12-10"),
                        totalSessions = 16,
                        bestPr = prSet,
                        estimated1RmKg = 84.0,
                        lastSessionVolumeKg = 1920.0,
                        points = listOf(
                            ExerciseHistoryPoint(DiaryDate("2026-12-04"), 60.0, 1920.0, false),
                            ExerciseHistoryPoint(DiaryDate("2026-12-06"), 65.0, 1170.0, false),
                            ExerciseHistoryPoint(DiaryDate("2026-12-08"), 75.0, 375.0, true),
                            ExerciseHistoryPoint(DiaryDate("2026-12-10"), 60.0, 1920.0, false),
                        ),
                        records = listOf(
                            ExerciseHistoryRecord(
                                date = DiaryDate("2026-12-10"),
                                focusLabel = "胸肌与三头",
                                noteSummary = "控制离心，稳住节奏",
                                groups = listOf(
                                    SetGroup(
                                        load = Load.Weighted(60.0, WeightUnit.KG, WeightBasis.TOTAL),
                                        reps = RepsSpec.Uniform(8),
                                        sets = 4,
                                    ),
                                ),
                                sessionVolumeKg = 1920.0,
                                isPr = false,
                                bestSet = null,
                            ),
                            ExerciseHistoryRecord(
                                date = DiaryDate("2026-12-08"),
                                focusLabel = "胸肌力量测试",
                                noteSummary = "冲击大重量",
                                groups = listOf(
                                    SetGroup(
                                        load = Load.Weighted(75.0, WeightUnit.KG, WeightBasis.TOTAL),
                                        reps = RepsSpec.Uniform(5),
                                        sets = 1,
                                    ),
                                ),
                                sessionVolumeKg = 375.0,
                                isPr = true,
                                bestSet = prSet,
                            ),
                        ),
                    ),
                ),
            ),
            onBack = {},
            onAction = {},
        )
    }
}
