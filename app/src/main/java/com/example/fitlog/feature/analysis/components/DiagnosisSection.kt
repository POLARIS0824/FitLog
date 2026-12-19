package com.example.fitlog.feature.analysis.components

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.fitlog.R
import com.example.fitlog.core.analysis.CoachDiagnosis
import com.example.fitlog.core.analysis.CoreLiftPoint
import com.example.fitlog.core.analysis.CoreLiftTrendCard
import com.example.fitlog.core.analysis.DiagnosisTabStats
import com.example.fitlog.core.analysis.LiftTrendDirection
import com.example.fitlog.core.analysis.MuscleStimulusItem
import com.example.fitlog.core.analysis.MuscleVolumeZone
import com.example.fitlog.core.analysis.PushPullBalance
import com.example.fitlog.core.analysis.WeeklyLoadWaveStats
import com.example.fitlog.core.ui.components.FitLogCard
import com.example.fitlog.core.ui.components.FitLogPill
import com.example.fitlog.core.ui.components.FitLogPillTone
import com.example.fitlog.core.ui.components.pageMargin
import com.example.fitlog.core.ui.theme.FitLogTokens
import com.example.fitlog.core.ui.theme.tabular
import com.example.fitlog.feature.analysis.balanceLabelRes
import com.example.fitlog.feature.analysis.categoryLabelRes
import com.example.fitlog.feature.analysis.formatCoachDiagnosis
import com.example.fitlog.feature.analysis.formatCompactNumber
import com.example.fitlog.feature.analysis.formatDaysSinceTrained
import com.example.fitlog.feature.analysis.formatLiftTrendPill
import kotlin.math.max

fun LazyListScope.diagnosisSectionItems(
    diagnosis: DiagnosisTabStats,
    onOpenExerciseHistory: (String) -> Unit,
    onOpenWeeklyTargetSetsSheet: () -> Unit,
) {
    item(key = "diagnosis_coach_card") {
        CoachDiagnosisCard(
            diagnosis = diagnosis.coachDiagnosis,
            modifier = Modifier.padding(horizontal = pageMargin()),
        )
    }

    item(key = "diagnosis_core_lifts") {
        CoreLiftsSection(
            lifts = diagnosis.coreLifts,
            onOpenExerciseHistory = onOpenExerciseHistory,
            modifier = Modifier.padding(horizontal = pageMargin()),
        )
    }

    item(key = "diagnosis_muscle_stimulus") {
        MuscleStimulusCard(
            items = diagnosis.muscleStimulus,
            pushPullBalance = diagnosis.pushPullBalance,
            modifier = Modifier.padding(horizontal = pageMargin()),
        )
    }

    item(key = "diagnosis_weekly_wave") {
        WeeklyLoadWaveCard(
            stats = diagnosis.weeklyLoadWave,
            onClickTarget = onOpenWeeklyTargetSetsSheet,
            modifier = Modifier.padding(horizontal = pageMargin()),
        )
    }
}

@Composable
private fun CoachDiagnosisCard(
    diagnosis: CoachDiagnosis,
    modifier: Modifier = Modifier,
) {
    val colors = FitLogTokens.colors
    val onPrimaryContainer = MaterialTheme.colorScheme.onPrimaryContainer

    FitLogCard(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            colors.primarySoft.copy(alpha = 0.45f),
                            colors.surface,
                        ),
                    ),
                )
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    painter = painterResource(R.drawable.auto_awesome_filled_24px),
                    contentDescription = null,
                    tint = onPrimaryContainer,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = stringResource(R.string.analysis_coach_label),
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = onPrimaryContainer,
                )
            }
            Text(
                text = formatCoachDiagnosis(diagnosis),
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                color = colors.ink,
            )
        }
    }
}

@Composable
private fun CoreLiftsSection(
    lifts: List<CoreLiftTrendCard>,
    onOpenExerciseHistory: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FitLogTokens.colors

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.analysis_core_lifts_title),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = colors.ink,
            )
            Text(
                text = stringResource(R.string.analysis_core_lifts_subtitle),
                style = MaterialTheme.typography.labelMedium,
                color = colors.inkSub,
            )
        }

        if (lifts.isEmpty()) {
            FitLogCard {
                Text(
                    text = stringResource(R.string.analysis_core_lifts_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.inkMuted,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                )
            }
        } else {
            val rows = lifts.chunked(2)
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                rows.forEach { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        rowItems.forEach { card ->
                            CoreLiftMiniCard(
                                card = card,
                                onClick = { onOpenExerciseHistory(card.exerciseKey) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        if (rowItems.size == 1) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CoreLiftMiniCard(
    card: CoreLiftTrendCard,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FitLogTokens.colors
    val trendTone = when (card.trendDirection) {
        LiftTrendDirection.UP -> FitLogPillTone.Accent
        LiftTrendDirection.DOWN, LiftTrendDirection.FLAT -> FitLogPillTone.Neutral
    }
    val lineColor = when (card.trendDirection) {
        LiftTrendDirection.UP -> colors.primary
        LiftTrendDirection.DOWN -> MaterialTheme.colorScheme.error
        LiftTrendDirection.FLAT -> colors.inkMuted
    }

    FitLogCard(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(role = Role.Button, onClick = onClick)
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = card.name,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                    color = colors.inkSub,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(modifier = Modifier.width(6.dp))
                FitLogPill(
                    text = formatLiftTrendPill(card.trendDirection, card.deltaPercent),
                    tone = trendTone,
                )
            }

            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = formatCompactNumber(card.latestEstimated1RmKg),
                    style = MaterialTheme.typography.headlineMedium.tabular.copy(fontWeight = FontWeight.Bold),
                    color = colors.ink,
                    maxLines = 1,
                )
                Text(
                    text = stringResource(R.string.analysis_metric_volume_unit_kg),
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.inkSub,
                    modifier = Modifier.padding(bottom = 4.dp),
                )
            }

            CoreLiftSparkline(
                points = card.points,
                lineColor = lineColor,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(26.dp),
            )
        }
    }
}

@Composable
private fun CoreLiftSparkline(
    points: List<CoreLiftPoint>,
    lineColor: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        if (points.isEmpty()) return@Canvas
        val padH = 4.dp.toPx()
        val padV = 4.dp.toPx()
        val usableWidth = (size.width - padH * 2f).coerceAtLeast(1f)
        val usableHeight = (size.height - padV * 2f).coerceAtLeast(1f)
        val strokeWidth = 2.dp.toPx()
        val dotRadius = 3.dp.toPx()

        if (points.size == 1) {
            val y = size.height / 2f
            drawLine(
                color = lineColor,
                start = Offset(padH, y),
                end = Offset(size.width - padH, y),
                strokeWidth = strokeWidth,
                cap = StrokeCap.Round,
            )
            drawCircle(
                color = lineColor,
                radius = dotRadius,
                center = Offset(size.width - padH, y),
            )
            return@Canvas
        }

        val minVal = points.minOf { it.estimated1RmKg }
        val maxVal = points.maxOf { it.estimated1RmKg }
        val span = maxVal - minVal

        val coords = points.mapIndexed { index, point ->
            val x = padH + usableWidth * index.toFloat() / (points.size - 1).toFloat()
            val normalizedY = if (span <= 1e-6) {
                0.5f
            } else {
                ((point.estimated1RmKg - minVal) / span).toFloat()
            }
            val y = size.height - padV - normalizedY * usableHeight
            Offset(x, y)
        }

        val path = Path().apply {
            moveTo(coords.first().x, coords.first().y)
            for (i in 1 until coords.size) {
                lineTo(coords[i].x, coords[i].y)
            }
        }
        drawPath(
            path = path,
            color = lineColor,
            style = Stroke(
                width = strokeWidth,
                cap = StrokeCap.Round,
                join = StrokeJoin.Round,
            ),
        )
        drawCircle(
            color = lineColor,
            radius = dotRadius,
            center = coords.last(),
        )
    }
}

@Composable
private fun MuscleStimulusCard(
    items: List<MuscleStimulusItem>,
    pushPullBalance: PushPullBalance,
    modifier: Modifier = Modifier,
) {
    val colors = FitLogTokens.colors
    val maxScaleSets = max(20, items.maxOfOrNull { it.effectiveSets } ?: 0)
    val balanceRes = balanceLabelRes(pushPullBalance)

    FitLogCard(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = stringResource(R.string.analysis_muscle_stimulus_title),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.ink,
                    )
                    Text(
                        text = stringResource(R.string.analysis_muscle_stimulus_subtitle),
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.inkSub,
                    )
                }
                if (balanceRes != null) {
                    Spacer(modifier = Modifier.width(8.dp))
                    FitLogPill(
                        text = stringResource(balanceRes),
                        tone = if (pushPullBalance == PushPullBalance.BALANCED) {
                            FitLogPillTone.Accent
                        } else {
                            FitLogPillTone.Neutral
                        },
                    )
                }
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items.forEach { item ->
                    MuscleStimulusRow(
                        item = item,
                        maxScaleSets = maxScaleSets,
                    )
                }
            }
        }
    }
}

@Composable
private fun MuscleStimulusRow(
    item: MuscleStimulusItem,
    maxScaleSets: Int,
) {
    val colors = FitLogTokens.colors
    val errorColor = MaterialTheme.colorScheme.error
    val barColor = when {
        item.isOverdue -> errorColor
        item.zone == MuscleVolumeZone.SWEET_SPOT -> colors.primary
        item.zone == MuscleVolumeZone.HIGH -> MaterialTheme.colorScheme.onPrimaryContainer
        else -> colors.inkSub
    }
    val trackColor = colors.stone
    val sweetSpotColor = colors.primarySoft

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text = stringResource(categoryLabelRes(item.category)),
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
            color = colors.ink,
            maxLines = 1,
            modifier = Modifier.width(36.dp),
        )

        Canvas(
            modifier = Modifier
                .weight(1f)
                .height(8.dp)
                .clip(CircleShape),
        ) {
            val radius = CornerRadius(size.height / 2f, size.height / 2f)
            drawRoundRect(
                color = trackColor,
                size = size,
                cornerRadius = radius,
            )

            val sweetStartFraction = (10f / maxScaleSets.toFloat()).coerceIn(0f, 1f)
            val sweetEndFraction = (18f / maxScaleSets.toFloat()).coerceIn(sweetStartFraction, 1f)
            if (sweetEndFraction > sweetStartFraction) {
                drawRect(
                    color = sweetSpotColor,
                    topLeft = Offset(size.width * sweetStartFraction, 0f),
                    size = Size(size.width * (sweetEndFraction - sweetStartFraction), size.height),
                )
            }

            val fillFraction = (item.effectiveSets.toFloat() / maxScaleSets.toFloat()).coerceIn(0f, 1f)
            if (fillFraction > 0f) {
                drawRoundRect(
                    color = barColor,
                    size = Size(size.width * fillFraction, size.height),
                    cornerRadius = radius,
                )
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.width(92.dp),
        ) {
            Text(
                text = stringResource(R.string.analysis_muscle_sets_count, item.effectiveSets),
                style = MaterialTheme.typography.labelMedium.tabular.copy(fontWeight = FontWeight.SemiBold),
                color = colors.ink,
                maxLines = 1,
            )
            Text(
                text = "·",
                style = MaterialTheme.typography.labelMedium,
                color = colors.inkMuted,
            )
            Text(
                text = formatDaysSinceTrained(item.daysSinceLastTrained),
                style = MaterialTheme.typography.labelMedium.tabular,
                color = if (item.isOverdue) errorColor else colors.inkSub,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun WeeklyLoadWaveCard(
    stats: WeeklyLoadWaveStats,
    onClickTarget: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FitLogTokens.colors
    val maxBarSets = max(
        stats.targetSets,
        stats.weeks.maxOfOrNull { it.effectiveSets } ?: 0,
    ).coerceAtLeast(10)
    val chartMax = (maxBarSets * 1.15f).coerceAtLeast(stats.targetSets.toFloat())
    val targetFraction = (stats.targetSets.toFloat() / chartMax).coerceIn(0.05f, 0.95f)
    val pillText = if (stats.consecutiveTargetWeeks > 0) {
        stringResource(R.string.analysis_weekly_wave_streak, stats.consecutiveTargetWeeks)
    } else {
        stringResource(R.string.analysis_weekly_wave_target_pill, stats.targetSets)
    }

    FitLogCard(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = stringResource(R.string.analysis_weekly_wave_title),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.ink,
                    )
                    Text(
                        text = stringResource(R.string.analysis_weekly_wave_subtitle, stats.targetSets),
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.inkSub,
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                FitLogPill(
                    text = pillText,
                    tone = if (stats.consecutiveTargetWeeks > 0) FitLogPillTone.Accent else FitLogPillTone.Neutral,
                    modifier = Modifier.clickable(role = Role.Button, onClick = onClickTarget),
                )
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    stats.weeks.forEach { week ->
                        Box(
                            modifier = Modifier.weight(1f),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = week.effectiveSets.toString(),
                                style = MaterialTheme.typography.labelSmall.tabular.copy(
                                    fontWeight = if (week.isCurrentWeek) FontWeight.SemiBold else FontWeight.Medium,
                                ),
                                color = if (week.isCurrentWeek) colors.primary else colors.inkSub,
                                maxLines = 1,
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(78.dp),
                ) {
                    val dashColor = colors.inkMuted.copy(alpha = 0.45f)
                    Canvas(modifier = Modifier.matchParentSize()) {
                        val y = size.height * (1f - targetFraction)
                        drawLine(
                            color = dashColor,
                            start = Offset(0f, y),
                            end = Offset(size.width, y),
                            strokeWidth = 1.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f),
                        )
                    }

                    Row(
                        modifier = Modifier.matchParentSize(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Bottom,
                    ) {
                        stats.weeks.forEach { week ->
                            val heightFraction = (week.effectiveSets.toFloat() / chartMax).coerceIn(0f, 1f)
                            val barColor = when {
                                week.isCurrentWeek -> colors.primary
                                week.meetsTarget -> colors.primary.copy(alpha = 0.6f)
                                else -> colors.keyMuted
                            }
                            val barHeight = if (week.effectiveSets > 0) {
                                (78f * heightFraction).coerceAtLeast(8f).dp
                            } else {
                                4.dp
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(barHeight)
                                    .clip(MaterialTheme.shapes.small)
                                    .background(barColor),
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    stats.weeks.forEachIndexed { index, week ->
                        val label = if (week.isCurrentWeek) {
                            stringResource(R.string.analysis_weekly_wave_current_week)
                        } else {
                            "W${index + 1}"
                        }
                        Box(
                            modifier = Modifier.weight(1f),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall.tabular.copy(
                                    fontWeight = if (week.isCurrentWeek) FontWeight.SemiBold else FontWeight.Normal,
                                ),
                                color = if (week.isCurrentWeek) colors.ink else colors.inkSub,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
    }
}
