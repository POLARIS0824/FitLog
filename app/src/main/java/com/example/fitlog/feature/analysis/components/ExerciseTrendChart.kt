package com.example.fitlog.feature.analysis.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.fitlog.R
import com.example.fitlog.core.analysis.ExerciseHistoryPoint
import com.example.fitlog.core.model.DiaryDate
import com.example.fitlog.core.ui.theme.FitLogTheme
import com.example.fitlog.core.ui.theme.FitLogTokens
import com.example.fitlog.core.ui.theme.tabular
import com.example.fitlog.feature.analysis.ExerciseHistoryMetric
import com.example.fitlog.feature.analysis.formatKgValue
import com.example.fitlog.feature.analysis.formatVolumeTonsOrKg
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.roundToInt

private val ShortDateFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("MM/dd")

@Composable
fun ExerciseTrendChart(
    points: List<ExerciseHistoryPoint>,
    metric: ExerciseHistoryMetric,
    modifier: Modifier = Modifier,
    isAssisted: Boolean = false,
) {
    val colors = FitLogTokens.colors
    val scheme = MaterialTheme.colorScheme

    if (points.isEmpty()) {
        Box(
            modifier = modifier,
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = stringResource(R.string.analysis_history_empty),
                style = MaterialTheme.typography.bodySmall,
                color = colors.inkSub,
            )
        }
        return
    }

    val textMeasurer = rememberTextMeasurer()
    val axisLabelStyle = MaterialTheme.typography.labelSmall.tabular
    val peakDateStyle = MaterialTheme.typography.labelSmall.tabular.copy(
        fontWeight = FontWeight.SemiBold,
    )
    val peakValueStyle = MaterialTheme.typography.labelSmall.tabular.copy(
        fontWeight = FontWeight.Bold,
    )

    val values = remember(points, metric) {
        points.map { point ->
            when (metric) {
                ExerciseHistoryMetric.WEIGHT -> point.maxWeightKg ?: 0.0
                ExerciseHistoryMetric.VOLUME -> point.sessionVolumeKg
            }
        }
    }

    val peakIndex = remember(points, values, metric, isAssisted) {
        if (metric == ExerciseHistoryMetric.WEIGHT && isAssisted) {
            points.indices.maxWithOrNull(
                compareByDescending<Int> { values[it] }
                    .thenBy { if (points[it].isPr) 1 else 0 }
                    .thenBy { it },
            ) ?: 0
        } else {
            points.indices.maxWithOrNull(
                compareBy<Int> { values[it] }
                    .thenBy { if (points[it].isPr) 1 else 0 }
                    .thenBy { it },
            ) ?: 0
        }
    }

    val yAxisTicks = remember(values, metric) {
        computeYAxisTicks(values, metric)
    }

    val yTickLabels = remember(yAxisTicks, metric) {
        listOf(
            formatChartValue(yAxisTicks.third, metric),
            formatChartValue(yAxisTicks.second, metric),
            formatChartValue(yAxisTicks.first, metric),
        )
    }

    val xDateLabels = remember(points) {
        points.map { formatChartDate(it.date) }
    }

    val visibleXIndices = remember(points.size, peakIndex) {
        selectVisibleXIndices(points.size, peakIndex)
    }

    val peakValueLabel = remember(values, peakIndex, metric) {
        formatChartValue(values[peakIndex], metric)
    }

    Canvas(modifier = modifier) {
        val yTickLayouts = yTickLabels.map { label ->
            textMeasurer.measure(
                text = label,
                style = axisLabelStyle.copy(color = colors.inkSub),
            )
        }
        val peakValueLayout = textMeasurer.measure(
            text = peakValueLabel,
            style = peakValueStyle.copy(color = scheme.onPrimaryContainer),
        )
        val xLabelLayouts = visibleXIndices.associateWith { index ->
            val style = if (index == peakIndex) {
                peakDateStyle.copy(color = scheme.onPrimaryContainer)
            } else {
                axisLabelStyle.copy(color = colors.inkSub)
            }
            textMeasurer.measure(
                text = xDateLabels[index],
                style = style,
            )
        }

        if (size.width <= 0f || size.height <= 0f) return@Canvas
        val maxYLabelWidth = yTickLayouts.maxOfOrNull { it.size.width }?.toFloat() ?: 0f
        val xLabelHeight = xLabelLayouts.values.maxOfOrNull { it.size.height }?.toFloat() ?: 0f
        val peakLabelHeight = peakValueLayout.size.height.toFloat()

        val labelToPlotGap = 12.dp.toPx()
        val endHorizontalInset = 14.dp.toPx()
        val plotLeft = maxYLabelWidth + labelToPlotGap
        val plotRight = (size.width - endHorizontalInset).coerceAtLeast(plotLeft + 1f)
        val plotTop = (peakLabelHeight + 10.dp.toPx()).coerceAtLeast(16.dp.toPx())
        val plotBottom = (size.height - xLabelHeight - 10.dp.toPx()).coerceAtLeast(plotTop + 1f)
        val plotMidY = (plotTop + plotBottom) / 2f

        val gridYs = listOf(plotTop, plotMidY, plotBottom)
        val gridStrokePx = 1.dp.toPx()

        gridYs.forEachIndexed { index, gridY ->
            drawLine(
                color = colors.border,
                start = Offset(plotLeft, gridY),
                end = Offset(plotRight, gridY),
                strokeWidth = gridStrokePx,
            )
            val tickLayout = yTickLayouts[index]
            val maxTickY = (size.height - tickLayout.size.height).coerceAtLeast(0f)
            drawText(
                textLayoutResult = tickLayout,
                topLeft = Offset(
                    x = (maxYLabelWidth - tickLayout.size.width).coerceAtLeast(0f),
                    y = (gridY - tickLayout.size.height / 2f).coerceIn(0f, maxTickY),
                ),
            )
        }

        val minVal = yAxisTicks.first
        val maxVal = yAxisTicks.third
        val span = (maxVal - minVal).coerceAtLeast(1e-6)
        val pointCount = points.size
        val coords = values.mapIndexed { index, value ->
            val x = if (pointCount == 1) {
                (plotLeft + plotRight) / 2f
            } else {
                plotLeft + (plotRight - plotLeft) * (index.toFloat() / (pointCount - 1).toFloat())
            }
            val ratio = ((value - minVal) / span).toFloat().coerceIn(0f, 1f)
            val y = plotBottom - (plotBottom - plotTop) * ratio
            Offset(x, y)
        }

        if (coords.size >= 2) {
            val fillPath = Path().apply {
                moveTo(coords.first().x, plotBottom)
                coords.forEach { pt -> lineTo(pt.x, pt.y) }
                lineTo(coords.last().x, plotBottom)
                close()
            }
            drawPath(
                path = fillPath,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        colors.primary.copy(alpha = 0.14f),
                        colors.primary.copy(alpha = 0f),
                    ),
                    startY = plotTop,
                    endY = plotBottom,
                ),
            )

            val linePath = Path().apply {
                moveTo(coords.first().x, coords.first().y)
                for (i in 1 until coords.size) {
                    lineTo(coords[i].x, coords[i].y)
                }
            }
            drawPath(
                path = linePath,
                color = colors.primary,
                style = Stroke(
                    width = 2.dp.toPx(),
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round,
                ),
            )
        }

        val normalRadius = 4.dp.toPx()
        val strokeWidth = 2.dp.toPx()
        val peakHaloRadius = 6.dp.toPx()
        val peakRadius = 4.5.dp.toPx()

        coords.forEachIndexed { index, center ->
            if (index == peakIndex) {
                drawCircle(
                    color = colors.surface,
                    radius = peakHaloRadius,
                    center = center,
                )
                drawCircle(
                    color = colors.primary,
                    radius = peakRadius,
                    center = center,
                )
            } else {
                drawCircle(
                    color = colors.surface,
                    radius = normalRadius,
                    center = center,
                )
                drawCircle(
                    color = colors.primary,
                    radius = normalRadius,
                    center = center,
                    style = Stroke(width = strokeWidth),
                )
            }
        }

        val peakCenter = coords[peakIndex]
        val peakLabelX = (peakCenter.x - peakValueLayout.size.width / 2f)
            .coerceIn(plotLeft, (size.width - peakValueLayout.size.width).coerceAtLeast(plotLeft))
        val peakLabelY = (peakCenter.y - peakHaloRadius - 4.dp.toPx() - peakValueLayout.size.height)
            .coerceAtLeast(0f)
        drawText(
            textLayoutResult = peakValueLayout,
            topLeft = Offset(peakLabelX, peakLabelY),
        )

        val xLabelY = (plotBottom + 8.dp.toPx()).coerceAtMost((size.height - xLabelHeight).coerceAtLeast(0f))
        val minGapPx = 6.dp.toPx()
        val minLabelX = (plotLeft - 4.dp.toPx()).coerceAtLeast(0f)
        val peakDateLayout = xLabelLayouts[peakIndex]
        val peakDateLeft = peakDateLayout?.let {
            val maxX = (size.width - it.size.width).coerceAtLeast(0f)
            val clampedMinX = minLabelX.coerceAtMost(maxX)
            (coords[peakIndex].x - it.size.width / 2f).coerceIn(clampedMinX, maxX)
        }
        val peakDateRight = peakDateLeft?.let { it + peakDateLayout.size.width }
        var lastRightEdge = Float.NEGATIVE_INFINITY
        visibleXIndices.forEach { index ->
            val layout = xLabelLayouts[index] ?: return@forEach
            val maxX = (size.width - layout.size.width).coerceAtLeast(0f)
            val clampedMinX = minLabelX.coerceAtMost(maxX)
            val targetX = (coords[index].x - layout.size.width / 2f).coerceIn(clampedMinX, maxX)
            val targetRight = targetX + layout.size.width
            val overlapsPeak = index != peakIndex &&
                peakDateLeft != null &&
                peakDateRight != null &&
                targetRight + minGapPx > peakDateLeft &&
                targetX < peakDateRight + minGapPx
            if (index == peakIndex || (!overlapsPeak && targetX >= lastRightEdge + minGapPx)) {
                drawText(
                    textLayoutResult = layout,
                    topLeft = Offset(targetX, xLabelY),
                )
                lastRightEdge = targetRight
            }
        }
    }
}

private fun computeYAxisTicks(
    values: List<Double>,
    metric: ExerciseHistoryMetric,
): Triple<Double, Double, Double> {
    val rawMin = values.minOrNull() ?: 0.0
    val rawMax = values.maxOrNull() ?: 0.0
    val minStep = if (metric == ExerciseHistoryMetric.WEIGHT) 5.0 else 100.0

    if (rawMax <= 0.0) {
        return Triple(0.0, minStep, minStep * 2.0)
    }

    if (rawMax == rawMin) {
        val step = niceStep((rawMax * 0.2).coerceAtLeast(minStep))
        val lower = (floor(rawMin / step) * step - step).coerceAtLeast(0.0)
        var resolvedStep = step
        while (lower + resolvedStep * 2.0 < rawMax) {
            resolvedStep = nextNiceStep(resolvedStep)
        }
        return Triple(lower, lower + resolvedStep, lower + resolvedStep * 2.0)
    }

    val rawSpan = rawMax - rawMin
    val paddedLow = (rawMin - rawSpan * 0.15).coerceAtLeast(0.0)
    val paddedHigh = rawMax + rawSpan * 0.15
    var step = niceStep(((paddedHigh - paddedLow) / 2.0).coerceAtLeast(minStep))
    var lower = (floor(paddedLow / step) * step).coerceAtLeast(0.0)
    while (lower + step * 2.0 < rawMax) {
        step = nextNiceStep(step)
        lower = (floor(paddedLow / step) * step).coerceAtLeast(0.0)
    }
    return Triple(lower, lower + step, lower + step * 2.0)
}

private fun niceStep(rawStep: Double): Double {
    if (rawStep <= 0.0) return 5.0
    val exponent = floor(log10(rawStep))
    val magnitude = 10.0.pow(exponent)
    val normalized = rawStep / magnitude
    val niceNormalized = when {
        normalized <= 1.0 -> 1.0
        normalized <= 1.5 -> 1.5
        normalized <= 2.0 -> 2.0
        normalized <= 2.5 -> 2.5
        normalized <= 5.0 -> 5.0
        else -> 10.0
    }
    return niceNormalized * magnitude
}

private fun nextNiceStep(currentStep: Double): Double = niceStep(currentStep * 1.26)

private fun formatChartValue(
    value: Double,
    metric: ExerciseHistoryMetric,
): String = when (metric) {
    ExerciseHistoryMetric.WEIGHT -> formatKgValue(value)
    ExerciseHistoryMetric.VOLUME -> {
        val (formatted, isTon) = formatVolumeTonsOrKg(value)
        if (isTon) "${formatted}t" else "${formatted}kg"
    }
}

private fun formatChartDate(date: DiaryDate): String {
    val parsed = runCatching { LocalDate.parse(date.iso) }.getOrNull()
    return parsed?.format(ShortDateFormatter) ?: date.iso.takeLast(5).replace('-', '/')
}

private fun selectVisibleXIndices(
    count: Int,
    peakIndex: Int,
): List<Int> {
    if (count <= 0) return emptyList()
    if (count <= 6) return (0 until count).toList()

    val chosen = linkedSetOf(0, count - 1, peakIndex)
    val targetCount = 6
    val step = (count - 1).toDouble() / (targetCount - 1).toDouble()
    for (i in 1 until targetCount - 1) {
        val idx = (i * step).roundToInt().coerceIn(0, count - 1)
        if (chosen.size < targetCount) {
            chosen.add(idx)
        }
    }
    return chosen.sorted()
}

@Preview(name = "ExerciseTrendChart - 重量趋势", showBackground = true, widthDp = 358)
@Composable
private fun ExerciseTrendChartPreview() {
    FitLogTheme {
        Surface(color = FitLogTokens.colors.surface) {
            ExerciseTrendChart(
                points = listOf(
                    ExerciseHistoryPoint(DiaryDate("2026-12-04"), 60.0, 1920.0, false),
                    ExerciseHistoryPoint(DiaryDate("2026-12-06"), 65.0, 1170.0, false),
                    ExerciseHistoryPoint(DiaryDate("2026-12-08"), 75.0, 375.0, true),
                    ExerciseHistoryPoint(DiaryDate("2026-12-10"), 60.0, 1920.0, false),
                ),
                metric = ExerciseHistoryMetric.WEIGHT,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(176.dp)
                    .padding(16.dp),
            )
        }
    }
}
