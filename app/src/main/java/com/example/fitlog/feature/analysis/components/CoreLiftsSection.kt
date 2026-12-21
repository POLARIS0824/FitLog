package com.example.fitlog.feature.analysis.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.fitlog.R
import com.example.fitlog.core.analysis.CoreLiftTrendCard
import com.example.fitlog.core.analysis.LiftTrendDirection
import com.example.fitlog.core.ui.components.FitLogCard
import com.example.fitlog.core.ui.components.FitLogPill
import com.example.fitlog.core.ui.components.FitLogPillTone
import com.example.fitlog.core.ui.theme.FitLogTokens
import com.example.fitlog.core.ui.theme.tabular
import com.example.fitlog.feature.analysis.formatCompactNumber
import com.example.fitlog.feature.analysis.formatLiftTrendPill

@Composable
fun CoreLiftsSection(
    lifts: List<CoreLiftTrendCard>,
    onOpenExerciseHistory: (String) -> Unit,
    onInfoClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FitLogTokens.colors

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        AnalysisSectionHeader(
            title = stringResource(R.string.analysis_core_lifts_title),
            onInfoClick = onInfoClick,
        )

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
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Min),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        rowItems.forEach { card ->
                            CoreLiftMiniCard(
                                card = card,
                                onClick = { onOpenExerciseHistory(card.exerciseKey) },
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight(),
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
        LiftTrendDirection.FLAT -> FitLogPillTone.Neutral
        LiftTrendDirection.DOWN -> FitLogPillTone.Caution
    }
    val lineColor = when (card.trendDirection) {
        LiftTrendDirection.UP -> colors.primary
        LiftTrendDirection.FLAT -> colors.inkSub
        LiftTrendDirection.DOWN -> colors.cautionBar
    }

    FitLogCard(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight()
                .clickable(role = Role.Button, onClick = onClick)
                .padding(horizontal = 14.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val numberStyle = MaterialTheme.typography.titleLarge.tabular.copy(
                    fontWeight = FontWeight.Bold,
                )
                val unitStyle = MaterialTheme.typography.labelMedium
                val unitText = stringResource(R.string.analysis_metric_volume_unit_kg)
                val valueAnnotated = buildAnnotatedString {
                    withStyle(SpanStyle(color = colors.ink, fontWeight = FontWeight.Bold)) {
                        append(formatCompactNumber(card.latestEstimated1RmKg))
                    }
                    withStyle(
                        SpanStyle(
                            color = colors.inkSub,
                            fontSize = unitStyle.fontSize,
                            fontWeight = unitStyle.fontWeight,
                        ),
                    ) {
                        append(" ")
                        append(unitText)
                    }
                }
                BasicText(
                    text = valueAnnotated,
                    style = numberStyle,
                    maxLines = 1,
                    softWrap = false,
                    autoSize = TextAutoSize.StepBased(
                        minFontSize = 15.sp,
                        maxFontSize = numberStyle.fontSize,
                        stepSize = 1.sp,
                    ),
                    modifier = Modifier.weight(1f, fill = false),
                )
                Spacer(modifier = Modifier.width(6.dp))
                FitLogPill(
                    text = formatLiftTrendPill(card.trendDirection, card.deltaPercent),
                    tone = trendTone,
                    horizontalPadding = 7.dp,
                )
            }

            CoreLiftSparkline(
                points = card.points,
                lineColor = lineColor,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(40.dp),
            )

            Spacer(modifier = Modifier.weight(1f))

            Text(
                text = card.name,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                color = colors.ink,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
