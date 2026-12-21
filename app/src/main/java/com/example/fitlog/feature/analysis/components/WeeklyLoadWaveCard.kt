package com.example.fitlog.feature.analysis.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.fitlog.R
import com.example.fitlog.core.analysis.WeeklyLoadWaveStats
import com.example.fitlog.core.ui.components.FitLogCard
import com.example.fitlog.core.ui.components.FitLogPill
import com.example.fitlog.core.ui.components.FitLogPillTone
import com.example.fitlog.core.ui.theme.FitLogTokens
import com.example.fitlog.core.ui.theme.tabular
import kotlin.math.max

private val BarMaxHeight = 104.dp
private val ValueLabelReserve = 22.dp
private val TargetLabelWidth = 30.dp
private val WaveBarSpacing = 8.dp
private val WaveBarShape = RoundedCornerShape(
    topStart = 6.dp,
    topEnd = 6.dp,
    bottomStart = 2.dp,
    bottomEnd = 2.dp,
)

@Composable
fun WeeklyLoadWaveCard(
    stats: WeeklyLoadWaveStats,
    onClickTarget: () -> Unit,
    onInfoClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FitLogTokens.colors
    val wavePalette = weeklyLoadWavePalette(
        colors = colors,
        accentTextColor = MaterialTheme.colorScheme.onPrimaryContainer,
    )
    val maxBarSets = max(
        stats.targetSets,
        stats.weeks.maxOfOrNull { it.effectiveSets } ?: 0,
    ).coerceAtLeast(10)
    val chartMax = (maxBarSets * 1.12f).coerceAtLeast(stats.targetSets.toFloat())
    val targetFraction = (stats.targetSets.toFloat() / chartMax).coerceIn(0.05f, 0.95f)
    val targetLineTop = ValueLabelReserve + BarMaxHeight * (1f - targetFraction)

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        AnalysisSectionHeader(
            title = stringResource(R.string.analysis_weekly_wave_title),
            onInfoClick = onInfoClick,
            trailing = {
                FitLogPill(
                    text = stringResource(R.string.analysis_weekly_wave_target_pill, stats.targetSets),
                    tone = FitLogPillTone.Neutral,
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable(role = Role.Button, onClick = onClickTarget),
                )
            },
        )

        FitLogCard {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 18.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Top,
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(ValueLabelReserve + BarMaxHeight)
                            .drawWithCache {
                                val y = targetLineTop.toPx()
                                val strokePx = 1.2.dp.toPx()
                                val dashEffect = PathEffect.dashPathEffect(
                                    floatArrayOf(4.dp.toPx(), 3.dp.toPx()),
                                    0f,
                                )
                                onDrawBehind {
                                    drawLine(
                                        color = wavePalette.targetLine,
                                        start = Offset(0f, y),
                                        end = Offset(size.width, y),
                                        strokeWidth = strokePx,
                                        pathEffect = dashEffect,
                                    )
                                }
                            },
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().fillMaxHeight(),
                            horizontalArrangement = Arrangement.spacedBy(WaveBarSpacing),
                            verticalAlignment = Alignment.Bottom,
                        ) {
                            stats.weeks.forEach { week ->
                                val heightFraction = (week.effectiveSets.toFloat() / chartMax).coerceIn(0f, 1f)
                                val barHeight = if (week.effectiveSets > 0) {
                                    (BarMaxHeight * heightFraction).coerceAtLeast(8.dp)
                                } else {
                                    4.dp
                                }
                                val barColor = weeklyLoadBarColor(
                                    effectiveSets = week.effectiveSets,
                                    targetSets = stats.targetSets,
                                    colors = colors,
                                )

                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight(),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Bottom,
                                ) {
                                    Text(
                                        text = week.effectiveSets.toString(),
                                        style = MaterialTheme.typography.labelSmall.tabular.copy(
                                            fontWeight = if (week.isCurrentWeek) FontWeight.SemiBold else FontWeight.Medium,
                                        ),
                                        color = if (week.isCurrentWeek) {
                                            wavePalette.currentWeekLabel
                                        } else {
                                            wavePalette.defaultLabel
                                        },
                                        maxLines = 1,
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(barHeight)
                                            .clip(WaveBarShape)
                                            .background(barColor),
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.width(6.dp))

                    Box(
                        modifier = Modifier
                            .width(TargetLabelWidth)
                            .height(ValueLabelReserve + BarMaxHeight),
                    ) {
                        Text(
                            text = stats.targetSets.toString(),
                            style = MaterialTheme.typography.labelSmall.tabular.copy(
                                fontWeight = FontWeight.SemiBold,
                            ),
                            color = wavePalette.currentWeekLabel,
                            maxLines = 1,
                            modifier = Modifier.offset(y = (targetLineTop - 8.dp).coerceAtLeast(0.dp)),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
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
                                    color = if (week.isCurrentWeek) {
                                        wavePalette.currentWeekLabel
                                    } else {
                                        wavePalette.defaultLabel
                                    },
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.width(6.dp + TargetLabelWidth))
                }
            }
        }
    }
}
