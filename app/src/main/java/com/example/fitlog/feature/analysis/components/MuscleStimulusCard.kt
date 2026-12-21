package com.example.fitlog.feature.analysis.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.fitlog.R
import com.example.fitlog.core.analysis.MuscleStimulusItem
import com.example.fitlog.core.analysis.PushPullBalance
import com.example.fitlog.core.ui.components.FitLogCard
import com.example.fitlog.core.ui.components.FitLogPill
import com.example.fitlog.core.ui.components.FitLogPillTone
import com.example.fitlog.core.ui.theme.FitLogTokens
import com.example.fitlog.core.ui.theme.tabular
import com.example.fitlog.feature.analysis.balanceLabelRes
import com.example.fitlog.feature.analysis.categoryLabelRes
import com.example.fitlog.feature.analysis.formatDaysSinceTrained
import kotlin.math.max

private const val LOW_ZONE_SETS = 10
private const val SWEET_ZONE_END_SETS = 18
private const val WARNING_MIN_SETS = 6
private const val DEFAULT_HIGH_ZONE_SPAN = 6
private const val LOW_WEIGHT = 10f
private const val SWEET_WEIGHT = 8f
private const val HIGH_WEIGHT = 6f
private const val TOTAL_WEIGHT = LOW_WEIGHT + SWEET_WEIGHT + HIGH_WEIGHT

@Composable
fun MuscleStimulusCard(
    items: List<MuscleStimulusItem>,
    pushPullBalance: PushPullBalance,
    onInfoClick: () -> Unit,
    onClickPushPullBalance: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val maxSets = items.maxOfOrNull { it.effectiveSets } ?: 0
    val highZoneSpan = max(DEFAULT_HIGH_ZONE_SPAN, maxSets - SWEET_ZONE_END_SETS)
    val balanceRes = balanceLabelRes(pushPullBalance)

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        AnalysisSectionHeader(
            title = stringResource(R.string.analysis_muscle_stimulus_title),
            onInfoClick = onInfoClick,
            trailing = balanceRes?.let { resId ->
                {
                    FitLogPill(
                        text = stringResource(resId),
                        tone = if (pushPullBalance == PushPullBalance.BALANCED) {
                            FitLogPillTone.Accent
                        } else {
                            FitLogPillTone.Caution
                        },
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable(role = Role.Button, onClick = onClickPushPullBalance),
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
                items.forEach { item ->
                    MuscleStimulusRow(
                        item = item,
                        highZoneSpan = highZoneSpan,
                    )
                }
            }
        }
    }
}

@Composable
private fun MuscleStimulusRow(
    item: MuscleStimulusItem,
    highZoneSpan: Int,
) {
    val colors = FitLogTokens.colors
    val trackPalette = muscleStimulusTrackPalette(colors)
    val isWarning = item.isOverdue || item.effectiveSets < WARNING_MIN_SETS
    val showDaysHint = isWarning && (item.daysSinceLastTrained == null || item.daysSinceLastTrained > 0)
    val fillColor = muscleStimulusBarColor(
        effectiveSets = item.effectiveSets,
        isWarning = isWarning,
        colors = colors,
    )

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(categoryLabelRes(item.category)),
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                color = colors.ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (showDaysHint) {
                    Text(
                        text = formatDaysSinceTrained(item.daysSinceLastTrained),
                        style = MaterialTheme.typography.labelMedium.tabular,
                        color = colors.onCautionSoft,
                        maxLines = 1,
                    )
                }
                Text(
                    text = stringResource(R.string.analysis_muscle_sets_count, item.effectiveSets),
                    style = MaterialTheme.typography.labelMedium.tabular.copy(
                        fontWeight = if (isWarning) FontWeight.SemiBold else FontWeight.Medium,
                    ),
                    color = if (isWarning) colors.onCautionSoft else colors.inkSub,
                    maxLines = 1,
                )
            }
        }

        SegmentedMuscleBar(
            effectiveSets = item.effectiveSets,
            highZoneSpan = highZoneSpan,
            fillColor = fillColor,
            trackPalette = trackPalette,
        )
    }
}

@Composable
private fun SegmentedMuscleBar(
    effectiveSets: Int,
    highZoneSpan: Int,
    fillColor: Color,
    trackPalette: MuscleStimulusTrackPalette,
) {
    val lowFraction = (effectiveSets.toFloat() / LOW_ZONE_SETS.toFloat()).coerceIn(0f, 1f)
    val sweetFraction = ((effectiveSets - LOW_ZONE_SETS).toFloat() / (SWEET_ZONE_END_SETS - LOW_ZONE_SETS).toFloat())
        .coerceIn(0f, 1f)
    val highFraction = ((effectiveSets - SWEET_ZONE_END_SETS).toFloat() / highZoneSpan.toFloat())
        .coerceIn(0f, 1f)

    Spacer(
        modifier = Modifier
            .fillMaxWidth()
            .height(8.dp)
            .drawWithCache {
                val gapPx = 4.dp.toPx()
                val usableWidth = (size.width - gapPx * 2f).coerceAtLeast(0f)
                val lowWidth = usableWidth * (LOW_WEIGHT / TOTAL_WEIGHT)
                val sweetWidth = usableWidth * (SWEET_WEIGHT / TOTAL_WEIGHT)
                val highWidth = usableWidth * (HIGH_WEIGHT / TOTAL_WEIGHT)
                val sweetStartX = lowWidth + gapPx
                val highStartX = sweetStartX + sweetWidth + gapPx
                val radius = CornerRadius(size.height / 2f, size.height / 2f)
                val lowSize = Size(lowWidth, size.height)
                val sweetSize = Size(sweetWidth, size.height)
                val highSize = Size(highWidth, size.height)
                val lowFillWidth = lowWidth * lowFraction
                val sweetFillWidth = sweetWidth * sweetFraction
                val highFillWidth = highWidth * highFraction

                onDrawBehind {
                    drawRoundRect(
                        color = trackPalette.lowTrack,
                        topLeft = Offset.Zero,
                        size = lowSize,
                        cornerRadius = radius,
                    )
                    if (lowFillWidth > 0f) {
                        drawRoundRect(
                            color = fillColor,
                            topLeft = Offset.Zero,
                            size = Size(lowFillWidth, size.height),
                            cornerRadius = radius,
                        )
                    }

                    drawRoundRect(
                        color = trackPalette.sweetTrack,
                        topLeft = Offset(sweetStartX, 0f),
                        size = sweetSize,
                        cornerRadius = radius,
                    )
                    if (sweetFillWidth > 0f) {
                        drawRoundRect(
                            color = fillColor,
                            topLeft = Offset(sweetStartX, 0f),
                            size = Size(sweetFillWidth, size.height),
                            cornerRadius = radius,
                        )
                    }

                    drawRoundRect(
                        color = trackPalette.highTrack,
                        topLeft = Offset(highStartX, 0f),
                        size = highSize,
                        cornerRadius = radius,
                    )
                    if (highFillWidth > 0f) {
                        drawRoundRect(
                            color = fillColor,
                            topLeft = Offset(highStartX, 0f),
                            size = Size(highFillWidth, size.height),
                            cornerRadius = radius,
                        )
                    }
                }
            },
    )
}
