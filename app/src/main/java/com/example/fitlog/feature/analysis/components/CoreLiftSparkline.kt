package com.example.fitlog.feature.analysis.components

import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.example.fitlog.core.analysis.CoreLiftPoint
import kotlin.math.max

@Composable
fun CoreLiftSparkline(
    points: List<CoreLiftPoint>,
    lineColor: Color,
    modifier: Modifier = Modifier,
) {
    Spacer(
        modifier = modifier.drawWithCache {
            if (points.isEmpty()) {
                return@drawWithCache onDrawBehind {}
            }
            val padH = 4.dp.toPx()
            val padTop = 4.dp.toPx()
            val padBottom = 4.dp.toPx()
            val usableWidth = (size.width - padH * 2f).coerceAtLeast(1f)
            val usableHeight = (size.height - padTop - padBottom).coerceAtLeast(1f)
            val strokeWidth = 2.dp.toPx()
            val dotRadius = 3.2.dp.toPx()
            val strokeStyle = Stroke(
                width = strokeWidth,
                cap = StrokeCap.Round,
                join = StrokeJoin.Round,
            )

            if (points.size == 1) {
                val y = padTop + usableHeight / 2f
                val fillPath = Path().apply {
                    moveTo(padH, y)
                    lineTo(size.width - padH, y)
                    lineTo(size.width - padH, size.height)
                    lineTo(padH, size.height)
                    close()
                }
                val fillBrush = Brush.verticalGradient(
                    colors = listOf(lineColor.copy(alpha = 0.16f), lineColor.copy(alpha = 0f)),
                    startY = y,
                    endY = size.height,
                )
                val endOffset = Offset(size.width - padH, y)
                val startOffset = Offset(padH, y)
                return@drawWithCache onDrawBehind {
                    drawPath(path = fillPath, brush = fillBrush)
                    drawLine(
                        color = lineColor,
                        start = startOffset,
                        end = endOffset,
                        strokeWidth = strokeWidth,
                        cap = StrokeCap.Round,
                    )
                    drawCircle(
                        color = lineColor,
                        radius = dotRadius,
                        center = endOffset,
                    )
                }
            }

            val rawMin = points.minOf { it.estimated1RmKg }
            val rawMax = points.maxOf { it.estimated1RmKg }
            val rawSpan = rawMax - rawMin
            val minSpan = max(rawMax * 0.08, 4.0)
            val effectiveSpan = max(rawSpan, minSpan)
            val midVal = (rawMin + rawMax) / 2.0
            val domainMin = midVal - effectiveSpan / 2.0

            val linePath = Path()
            var firstX = 0f
            var lastX = 0f
            var lastY = 0f
            var minY = Float.POSITIVE_INFINITY

            for (index in points.indices) {
                val x = padH + usableWidth * index.toFloat() / (points.size - 1).toFloat()
                val normalizedY = ((points[index].estimated1RmKg - domainMin) / effectiveSpan)
                    .toFloat()
                    .coerceIn(0f, 1f)
                val y = size.height - padBottom - normalizedY * usableHeight
                if (index == 0) {
                    firstX = x
                    linePath.moveTo(x, y)
                } else {
                    linePath.lineTo(x, y)
                }
                if (y < minY) minY = y
                lastX = x
                lastY = y
            }

            val fillPath = Path().apply {
                addPath(linePath)
                lineTo(lastX, size.height)
                lineTo(firstX, size.height)
                close()
            }
            val fillBrush = Brush.verticalGradient(
                colors = listOf(lineColor.copy(alpha = 0.16f), lineColor.copy(alpha = 0f)),
                startY = minY,
                endY = size.height,
            )
            val lastOffset = Offset(lastX, lastY)

            onDrawBehind {
                drawPath(path = fillPath, brush = fillBrush)
                drawPath(path = linePath, color = lineColor, style = strokeStyle)
                drawCircle(color = lineColor, radius = dotRadius, center = lastOffset)
            }
        },
    )
}
