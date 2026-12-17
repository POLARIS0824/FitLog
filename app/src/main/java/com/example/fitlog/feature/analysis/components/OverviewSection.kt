package com.example.fitlog.feature.analysis.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.fitlog.R
import com.example.fitlog.core.analysis.MonthlyOverviewStats
import com.example.fitlog.core.analysis.MuscleGroupSetStat
import com.example.fitlog.core.analysis.PrBreakthroughItem
import com.example.fitlog.core.analysis.PushPullBalance
import com.example.fitlog.core.analysis.WeeklyRhythmStats
import com.example.fitlog.core.ui.components.FitLogCard
import com.example.fitlog.core.ui.components.FitLogDivider
import com.example.fitlog.core.ui.components.FitLogPill
import com.example.fitlog.core.ui.components.FitLogPillTone
import com.example.fitlog.core.ui.components.pageMargin
import com.example.fitlog.core.ui.format.formatMonthDay
import com.example.fitlog.core.ui.theme.FitLogTokens
import com.example.fitlog.core.ui.theme.tabular
import com.example.fitlog.feature.analysis.balanceLabelRes
import com.example.fitlog.feature.analysis.basisLabelRes
import com.example.fitlog.feature.analysis.categoryLabelRes
import com.example.fitlog.feature.analysis.formatBestSetPill
import com.example.fitlog.feature.analysis.formatKgValue
import com.example.fitlog.feature.analysis.formatVolumeTonsOrKg

private val WeekdayShortLabelRes = listOf(
    R.string.analysis_weekday_short_mon,
    R.string.analysis_weekday_short_tue,
    R.string.analysis_weekday_short_wed,
    R.string.analysis_weekday_short_thu,
    R.string.analysis_weekday_short_fri,
    R.string.analysis_weekday_short_sat,
    R.string.analysis_weekday_short_sun,
)

fun LazyListScope.overviewSectionItems(
    overview: MonthlyOverviewStats,
    onOpenExerciseHistory: (String) -> Unit,
) {
    item(key = "overview_summary_card") {
        MonthlySummaryAndRhythmCard(
            overview = overview,
            modifier = Modifier.padding(horizontal = pageMargin()),
        )
    }

    item(key = "overview_muscle_sets_card") {
        WeeklyMuscleSetsCard(
            stats = overview.weeklyMuscleSets,
            balance = overview.pushPullBalance,
            modifier = Modifier.padding(horizontal = pageMargin()),
        )
    }

    item(key = "overview_recent_prs_card") {
        RecentPrBreakthroughsCard(
            items = overview.recentPrs,
            onOpenExerciseHistory = onOpenExerciseHistory,
            modifier = Modifier.padding(horizontal = pageMargin()),
        )
    }
}

@Composable
private fun MonthlySummaryAndRhythmCard(
    overview: MonthlyOverviewStats,
    modifier: Modifier = Modifier,
) {
    val colors = FitLogTokens.colors
    val (volumeValue, isTons) = formatVolumeTonsOrKg(overview.totalVolumeKg)
    val volumeUnit = stringResource(
        if (isTons) {
            R.string.analysis_metric_volume_unit_ton
        } else {
            R.string.analysis_metric_volume_unit_kg
        },
    )

    FitLogCard(modifier = modifier) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 18.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OverviewMetricColumn(
                    label = stringResource(R.string.analysis_metric_volume_label),
                    value = volumeValue,
                    unit = volumeUnit,
                    valueColor = colors.ink,
                    modifier = Modifier.weight(1f),
                )
                OverviewMetricColumn(
                    label = stringResource(R.string.analysis_metric_days_label),
                    value = overview.trainingDays.toString(),
                    unit = stringResource(R.string.analysis_metric_days_unit),
                    valueColor = colors.ink,
                    modifier = Modifier.weight(1f),
                )
                OverviewMetricColumn(
                    label = stringResource(R.string.analysis_metric_pr_label),
                    value = overview.prBreakthroughCount.toString(),
                    unit = stringResource(R.string.analysis_metric_pr_unit),
                    valueColor = colors.primary,
                    modifier = Modifier.weight(1f),
                )
            }
            FitLogDivider()
            WeeklyRhythmSection(
                rhythm = overview.weeklyRhythm,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp),
            )
        }
    }
}

@Composable
private fun OverviewMetricColumn(
    label: String,
    value: String,
    unit: String,
    valueColor: Color,
    modifier: Modifier = Modifier,
) {
    val colors = FitLogTokens.colors
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = colors.inkSub,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium.tabular.copy(
                    fontWeight = FontWeight.Bold,
                ),
                color = valueColor,
                maxLines = 1,
                modifier = Modifier.alignByBaseline(),
            )
            Text(
                text = unit,
                style = MaterialTheme.typography.bodySmall,
                color = colors.inkSub,
                maxLines = 1,
                modifier = Modifier.alignByBaseline(),
            )
        }
    }
}

@Composable
private fun WeeklyRhythmSection(
    rhythm: WeeklyRhythmStats,
    modifier: Modifier = Modifier,
) {
    val colors = FitLogTokens.colors
    val accentTextColor = MaterialTheme.colorScheme.onPrimaryContainer

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.analysis_weekly_rhythm_title),
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = colors.ink,
                maxLines = 1,
            )
            Text(
                text = stringResource(
                    R.string.analysis_weekly_rhythm_progress,
                    rhythm.completedDays,
                    rhythm.targetDays,
                ),
                style = MaterialTheme.typography.labelLarge.tabular.copy(
                    fontWeight = FontWeight.Medium,
                ),
                color = accentTextColor,
                maxLines = 1,
            )
        }
        Spacer(modifier = Modifier.height(14.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            WeekdayShortLabelRes.forEachIndexed { index, labelRes ->
                val trained = rhythm.dayTrained.getOrElse(index) { false }
                val isToday = rhythm.todayIndex == index
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(CircleShape)
                            .background(if (trained) colors.primary else colors.stone),
                    )
                    Text(
                        text = stringResource(labelRes),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = if (isToday) FontWeight.Bold else FontWeight.Medium,
                        ),
                        color = if (isToday) accentTextColor else colors.inkSub,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun WeeklyMuscleSetsCard(
    stats: List<MuscleGroupSetStat>,
    balance: PushPullBalance,
    modifier: Modifier = Modifier,
) {
    val colors = FitLogTokens.colors
    val balanceRes = balanceLabelRes(balance)

    FitLogCard(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.analysis_muscle_sets_title),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.ink,
                    maxLines = 1,
                )
                if (balanceRes != null) {
                    Text(
                        text = stringResource(balanceRes),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.inkSub,
                        maxLines = 1,
                    )
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
            if (stats.isEmpty()) {
                Text(
                    text = stringResource(R.string.analysis_muscle_sets_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.inkMuted,
                    modifier = Modifier.padding(vertical = 8.dp),
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    stats.forEach { stat ->
                        MuscleGroupSetRow(stat = stat)
                    }
                }
            }
        }
    }
}

@Composable
private fun MuscleGroupSetRow(
    stat: MuscleGroupSetStat,
    modifier: Modifier = Modifier,
) {
    val colors = FitLogTokens.colors
    val trackColor = colors.stone
    val fillColor = colors.primary
    val clampedRatio = stat.ratio.coerceIn(0f, 1f)

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(categoryLabelRes(stat.category)),
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
            color = colors.ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.width(44.dp),
        )
        Spacer(
            modifier = Modifier
                .weight(1f)
                .height(10.dp)
                .drawBehind {
                    val radius = CornerRadius(size.height / 2f, size.height / 2f)
                    drawRoundRect(
                        color = trackColor,
                        cornerRadius = radius,
                    )
                    if (clampedRatio > 0f) {
                        val fillWidth = (size.width * clampedRatio)
                            .coerceAtLeast(size.height)
                            .coerceAtMost(size.width)
                        drawRoundRect(
                            color = fillColor,
                            size = Size(fillWidth, size.height),
                            cornerRadius = radius,
                        )
                    }
                },
        )
        Text(
            text = stringResource(R.string.analysis_muscle_sets_count, stat.effectiveSets),
            style = MaterialTheme.typography.bodySmall.tabular,
            color = colors.inkSub,
            textAlign = TextAlign.End,
            maxLines = 1,
            modifier = Modifier.width(44.dp),
        )
    }
}

@Composable
private fun RecentPrBreakthroughsCard(
    items: List<PrBreakthroughItem>,
    onOpenExerciseHistory: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FitLogTokens.colors

    FitLogCard(modifier = modifier) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.analysis_recent_pr_title),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.ink,
                    maxLines = 1,
                )
                Text(
                    text = stringResource(R.string.analysis_recent_pr_month_tag),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.inkSub,
                    maxLines = 1,
                )
            }
            FitLogDivider()
            if (items.isEmpty()) {
                Text(
                    text = stringResource(R.string.analysis_recent_pr_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.inkMuted,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 18.dp),
                )
            } else {
                items.forEachIndexed { index, item ->
                    if (index > 0) {
                        FitLogDivider()
                    }
                    RecentPrRow(
                        item = item,
                        onClick = { onOpenExerciseHistory(item.exerciseKey) },
                    )
                }
            }
        }
    }
}

@Composable
private fun RecentPrRow(
    item: PrBreakthroughItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FitLogTokens.colors
    val dateLabel = formatMonthDay(item.date)
    val estimated1Rm = item.bestSet.estimated1RmKg
    val subtitlePrefix = if (estimated1Rm != null) {
        stringResource(R.string.analysis_est_1rm_prefix, formatKgValue(estimated1Rm))
    } else {
        stringResource(basisLabelRes(item.bestSet.originalBasis))
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = item.exerciseName,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                color = colors.ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "$subtitlePrefix · $dateLabel",
                style = MaterialTheme.typography.bodySmall,
                color = colors.inkSub,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        FitLogPill(
            text = formatBestSetPill(item.bestSet),
            tone = FitLogPillTone.Accent,
        )
    }
}
