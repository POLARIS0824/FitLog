package com.example.fitlog.feature.analysis.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.fitlog.R
import com.example.fitlog.core.analysis.PrBreakthroughItem
import com.example.fitlog.core.ui.components.FitLogCard
import com.example.fitlog.core.ui.components.FitLogDivider
import com.example.fitlog.core.ui.components.FitLogPill
import com.example.fitlog.core.ui.components.FitLogPillTone
import com.example.fitlog.core.ui.format.formatMonthDay
import com.example.fitlog.core.ui.theme.FitLogTokens
import com.example.fitlog.core.ui.theme.tabular
import com.example.fitlog.feature.analysis.basisLabelRes
import com.example.fitlog.feature.analysis.formatBestSetPill
import com.example.fitlog.feature.analysis.formatKgValue

@Composable
fun RecentPrsCard(
    items: List<PrBreakthroughItem>,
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
            title = stringResource(R.string.analysis_recent_pr_title),
            onInfoClick = onInfoClick,
            trailing = {
                FitLogPill(
                    text = stringResource(R.string.analysis_recent_pr_month_count, items.size),
                    tone = FitLogPillTone.Neutral,
                )
            },
        )

        FitLogCard {
            Column(modifier = Modifier.fillMaxWidth()) {
                if (items.isEmpty()) {
                    Text(
                        text = stringResource(R.string.analysis_recent_pr_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.inkMuted,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 18.dp),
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
}

@Composable
private fun RecentPrRow(
    item: PrBreakthroughItem,
    onClick: () -> Unit,
) {
    val colors = FitLogTokens.colors
    val dateLabel = formatMonthDay(item.date)
    val detailLabel = item.bestSet.estimated1RmKg?.let { est1Rm ->
        stringResource(R.string.analysis_est_1rm_prefix, formatKgValue(est1Rm))
    } ?: stringResource(basisLabelRes(item.bestSet.originalBasis))

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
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
                text = "$dateLabel · $detailLabel",
                style = MaterialTheme.typography.bodySmall.tabular,
                color = colors.inkSub,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        FitLogPill(
            text = formatBestSetPill(item.bestSet),
            tone = FitLogPillTone.Accent,
        )
        Icon(
            painter = painterResource(R.drawable.chevron_right_24px),
            contentDescription = null,
            tint = colors.inkMuted,
            modifier = Modifier.size(18.dp),
        )
    }
}
