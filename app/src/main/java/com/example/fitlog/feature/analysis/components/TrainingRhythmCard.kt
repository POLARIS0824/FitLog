package com.example.fitlog.feature.analysis.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.example.fitlog.R
import com.example.fitlog.core.analysis.TrainingRhythmStats
import com.example.fitlog.core.analysis.TrainingRhythmStatus
import com.example.fitlog.core.ui.components.FitLogCard
import com.example.fitlog.core.ui.components.FitLogDivider
import com.example.fitlog.core.ui.components.FitLogPill
import com.example.fitlog.core.ui.components.FitLogPillTone
import com.example.fitlog.core.ui.theme.FitLogTokens
import com.example.fitlog.core.ui.theme.tabular
import com.example.fitlog.feature.analysis.trainingRhythmStatusLabelRes
import java.util.Locale
import kotlin.math.roundToInt

private const val HEATMAP_COLUMNS = 12
private const val HEATMAP_ROWS = 7
private val HeatmapGap = 4.dp
private val HeatmapCornerRadius = 4.dp

@Composable
fun TrainingRhythmCard(
    stats: TrainingRhythmStats,
    onInfoClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val statusLabelRes = trainingRhythmStatusLabelRes(stats.status)
    val statusTone = when (stats.status) {
        TrainingRhythmStatus.CONSISTENT -> FitLogPillTone.Accent
        TrainingRhythmStatus.BUILDING -> FitLogPillTone.Neutral
        TrainingRhythmStatus.IRREGULAR -> FitLogPillTone.Caution
        TrainingRhythmStatus.NO_DATA -> FitLogPillTone.Neutral
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        AnalysisSectionHeader(
            title = stringResource(R.string.analysis_training_rhythm_title),
            onInfoClick = onInfoClick,
            trailing = statusLabelRes?.let { resId ->
                {
                    FitLogPill(
                        text = stringResource(resId),
                        tone = statusTone,
                    )
                }
            },
        )

        FitLogCard {
            Column(modifier = Modifier.fillMaxWidth()) {
                TrainingRhythmMetricsRow(stats = stats)
                FitLogDivider()
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    TrainingRhythmHeatmap(levels = stats.heatmapLevels)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        val colors = FitLogTokens.colors
                        Text(
                            text = stringResource(R.string.analysis_training_rhythm_heatmap_start),
                            style = MaterialTheme.typography.labelSmall.tabular,
                            color = colors.inkSub,
                        )
                        Text(
                            text = stringResource(R.string.analysis_training_rhythm_heatmap_end),
                            style = MaterialTheme.typography.labelSmall.tabular,
                            color = colors.inkSub,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TrainingRhythmMetricsRow(
    stats: TrainingRhythmStats,
) {
    val colors = FitLogTokens.colors
    val dividerColor = colors.border
    val avgText = String.format(Locale.US, "%.1f", stats.weeklyAverage90d)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 16.dp)
            .drawWithCache {
                val strokePx = 1.dp.toPx()
                val verticalInsetPx = 4.dp.toPx()
                val firstX = size.width / 3f
                val secondX = size.width * 2f / 3f
                onDrawBehind {
                    val topY = verticalInsetPx
                    val bottomY = (size.height - verticalInsetPx).coerceAtLeast(topY)
                    drawLine(
                        color = dividerColor,
                        start = Offset(firstX, topY),
                        end = Offset(firstX, bottomY),
                        strokeWidth = strokePx,
                    )
                    drawLine(
                        color = dividerColor,
                        start = Offset(secondX, topY),
                        end = Offset(secondX, bottomY),
                        strokeWidth = strokePx,
                    )
                }
            },
        verticalAlignment = Alignment.Top,
    ) {
        TrainingRhythmMetricItem(
            value = avgText,
            unit = stringResource(R.string.analysis_training_rhythm_unit_per_wk),
            label = stringResource(R.string.analysis_training_rhythm_label_avg),
            modifier = Modifier.weight(1f),
        )
        TrainingRhythmMetricItem(
            value = stats.bestTargetStreakWeeks.toString(),
            unit = stringResource(R.string.analysis_training_rhythm_unit_wks),
            label = stringResource(R.string.analysis_training_rhythm_label_streak),
            modifier = Modifier.weight(1f),
        )
        TrainingRhythmMetricItem(
            value = stats.totalTrainingDays.toString(),
            unit = stringResource(R.string.analysis_training_rhythm_unit_days),
            label = stringResource(R.string.analysis_training_rhythm_label_total_days),
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun TrainingRhythmMetricItem(
    value: String,
    unit: String,
    label: String,
    modifier: Modifier = Modifier,
) {
    val colors = FitLogTokens.colors
    val valueStyle = MaterialTheme.typography.titleLarge.tabular
    val unitStyle = MaterialTheme.typography.labelMedium

    val combined = buildAnnotatedString {
        withStyle(
            SpanStyle(
                fontSize = valueStyle.fontSize,
                fontWeight = FontWeight.Bold,
                color = colors.ink,
            ),
        ) {
            append(value)
        }
        append(" ")
        withStyle(
            SpanStyle(
                fontSize = unitStyle.fontSize,
                fontWeight = FontWeight.Medium,
                color = colors.inkSub,
            ),
        ) {
            append(unit)
        }
    }

    Column(
        modifier = modifier.padding(horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = combined,
            style = valueStyle,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = colors.inkSub,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun TrainingRhythmHeatmap(
    levels: List<Int>,
) {
    val colors = FitLogTokens.colors
    val levelColors = trainingRhythmLevelColors(colors)

    Spacer(
        modifier = Modifier
            .fillMaxWidth()
            .layout { measurable, constraints ->
                val width = constraints.maxWidth
                val gapPx = HeatmapGap.toPx()
                val cellPx = ((width - gapPx * (HEATMAP_COLUMNS - 1)) / HEATMAP_COLUMNS).coerceAtLeast(0f)
                val height = (cellPx * HEATMAP_ROWS + gapPx * (HEATMAP_ROWS - 1)).roundToInt()
                    .coerceIn(constraints.minHeight, constraints.maxHeight)
                val placeable = measurable.measure(Constraints.fixed(width, height))
                layout(width, height) {
                    placeable.placeRelative(0, 0)
                }
            }
            .drawWithCache {
                val gapPx = HeatmapGap.toPx()
                val cellPx = ((size.width - gapPx * (HEATMAP_COLUMNS - 1)) / HEATMAP_COLUMNS).coerceAtLeast(0f)
                val step = cellPx + gapPx
                val cellSize = Size(cellPx, cellPx)
                val radius = CornerRadius(HeatmapCornerRadius.toPx(), HeatmapCornerRadius.toPx())
                val maxLevel = levelColors.lastIndex

                onDrawBehind {
                    for (col in 0 until HEATMAP_COLUMNS) {
                        val x = col * step
                        val colOffset = col * HEATMAP_ROWS
                        for (row in 0 until HEATMAP_ROWS) {
                            val idx = colOffset + row
                            val level = if (idx < levels.size) levels[idx].coerceIn(0, maxLevel) else 0
                            drawRoundRect(
                                color = levelColors[level],
                                topLeft = Offset(x, row * step),
                                size = cellSize,
                                cornerRadius = radius,
                            )
                        }
                    }
                }
            },
    )
}
