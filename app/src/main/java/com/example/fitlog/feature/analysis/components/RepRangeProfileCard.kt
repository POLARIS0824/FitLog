package com.example.fitlog.feature.analysis.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.fitlog.R
import com.example.fitlog.core.analysis.RepRangeFocus
import com.example.fitlog.core.analysis.RepRangeProfileStats
import com.example.fitlog.core.ui.components.FitLogCard
import com.example.fitlog.core.ui.components.FitLogPill
import com.example.fitlog.core.ui.components.FitLogPillTone
import com.example.fitlog.core.ui.theme.FitLogTokens
import com.example.fitlog.core.ui.theme.tabular
import com.example.fitlog.feature.analysis.repRangeFocusLabelRes

private val RepRangeBarHeight = 10.dp
private val RepRangeBarGap = 4.dp
private val LegendDotRadius = 3.5.dp
private val LegendDotStartPadding = 11.dp

@Composable
fun RepRangeProfileCard(
    stats: RepRangeProfileStats,
    onInfoClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FitLogTokens.colors
    val palette = repRangePalette(colors)
    val focusLabelRes = repRangeFocusLabelRes(stats.focus)
    val focusTone = if (stats.focus == RepRangeFocus.BALANCED) {
        FitLogPillTone.Neutral
    } else {
        FitLogPillTone.Accent
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        AnalysisSectionHeader(
            title = stringResource(R.string.analysis_rep_range_title),
            onInfoClick = onInfoClick,
            trailing = focusLabelRes?.let { resId ->
                {
                    FitLogPill(
                        text = stringResource(resId),
                        tone = focusTone,
                    )
                }
            },
        )

        FitLogCard {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                if (stats.totalSets <= 0) {
                    Text(
                        text = stringResource(R.string.analysis_rep_range_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.inkMuted,
                    )
                } else {
                    RepRangeSegmentedBar(
                        strengthSets = stats.strengthSets,
                        hypertrophySets = stats.hypertrophySets,
                        enduranceSets = stats.enduranceSets,
                        palette = palette,
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        RepRangeLegendItem(
                            dotColor = palette.strength,
                            label = stringResource(R.string.analysis_rep_range_strength),
                            percent = stats.strengthPercent,
                            desc = stringResource(R.string.analysis_rep_range_strength_sets, stats.strengthSets),
                            emphasize = stats.focus == RepRangeFocus.STRENGTH,
                            modifier = Modifier.weight(1f),
                        )
                        RepRangeLegendItem(
                            dotColor = palette.hypertrophy,
                            label = stringResource(R.string.analysis_rep_range_hypertrophy),
                            percent = stats.hypertrophyPercent,
                            desc = stringResource(R.string.analysis_rep_range_hypertrophy_sets, stats.hypertrophySets),
                            emphasize = stats.focus == RepRangeFocus.HYPERTROPHY,
                            modifier = Modifier.weight(1f),
                        )
                        RepRangeLegendItem(
                            dotColor = palette.endurance,
                            label = stringResource(R.string.analysis_rep_range_endurance),
                            percent = stats.endurancePercent,
                            desc = stringResource(R.string.analysis_rep_range_endurance_sets, stats.enduranceSets),
                            emphasize = stats.focus == RepRangeFocus.ENDURANCE,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RepRangeSegmentedBar(
    strengthSets: Int,
    hypertrophySets: Int,
    enduranceSets: Int,
    palette: RepRangePalette,
) {
    Spacer(
        modifier = Modifier
            .fillMaxWidth()
            .height(RepRangeBarHeight)
            .drawWithCache {
                val counts = intArrayOf(strengthSets, hypertrophySets, enduranceSets)
                val segColors = arrayOf(palette.strength, palette.hypertrophy, palette.endurance)
                var total = 0
                var activeCount = 0
                for (i in 0 until 3) {
                    if (counts[i] > 0) {
                        total += counts[i]
                        activeCount += 1
                    }
                }
                val gapPx = RepRangeBarGap.toPx()
                val usableWidth = (size.width - gapPx * (activeCount - 1).coerceAtLeast(0)).coerceAtLeast(0f)
                val radius = CornerRadius(size.height / 2f, size.height / 2f)

                onDrawBehind {
                    if (total <= 0) return@onDrawBehind
                    var currentX = 0f
                    for (i in 0 until 3) {
                        val count = counts[i]
                        if (count <= 0) continue
                        val segWidth = usableWidth * (count.toFloat() / total.toFloat())
                        drawRoundRect(
                            color = segColors[i],
                            topLeft = Offset(currentX, 0f),
                            size = Size(segWidth, size.height),
                            cornerRadius = radius,
                        )
                        currentX += segWidth + gapPx
                    }
                }
            },
    )
}

@Composable
private fun RepRangeLegendItem(
    dotColor: Color,
    label: String,
    percent: Int,
    desc: String,
    emphasize: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = FitLogTokens.colors
    val labelColor = if (emphasize) colors.ink else colors.inkSub
    val valueColor = if (emphasize) MaterialTheme.colorScheme.onPrimaryContainer else colors.ink

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = if (emphasize) FontWeight.SemiBold else FontWeight.Medium,
            ),
            color = labelColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .drawWithCache {
                    val radiusPx = LegendDotRadius.toPx()
                    onDrawBehind {
                        drawCircle(
                            color = dotColor,
                            radius = radiusPx,
                            center = Offset(radiusPx, size.height / 2f),
                        )
                    }
                }
                .padding(start = LegendDotStartPadding),
        )
        Text(
            text = "$percent%",
            style = MaterialTheme.typography.titleLarge.tabular.copy(fontWeight = FontWeight.Bold),
            color = valueColor,
            maxLines = 1,
        )
        Text(
            text = desc,
            style = MaterialTheme.typography.labelSmall.tabular,
            color = colors.inkSub,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
