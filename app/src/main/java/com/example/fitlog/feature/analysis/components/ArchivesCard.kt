package com.example.fitlog.feature.analysis.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.fitlog.R
import com.example.fitlog.core.analysis.MonthlyTonnageItem
import com.example.fitlog.core.ui.components.FitLogCard
import com.example.fitlog.core.ui.components.FitLogDivider
import com.example.fitlog.core.ui.components.FitLogPill
import com.example.fitlog.core.ui.components.FitLogPillTone
import com.example.fitlog.core.ui.theme.FitLogTokens
import com.example.fitlog.core.ui.theme.tabular
import com.example.fitlog.feature.analysis.formatMonthlyTonnageSubtitle
import com.example.fitlog.feature.analysis.formatTonnageDeltaPill

@Composable
fun ArchivesCard(
    totalExerciseCount: Int,
    currentMonthTonnage: MonthlyTonnageItem,
    currentMonthTonnageDeltaPercent: Double?,
    onOpenExerciseLibrary: () -> Unit,
    onOpenMonthlyTonnageArchive: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FitLogTokens.colors
    val colorScheme = MaterialTheme.colorScheme

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        AnalysisSectionHeader(
            title = stringResource(R.string.analysis_archives_title),
        )

        FitLogCard {
            Column(modifier = Modifier.fillMaxWidth()) {
                ArchiveEntryRow(
                    iconRes = R.drawable.list_alt_24px,
                    iconContainerColor = colors.primarySoft,
                    iconTint = colorScheme.onPrimaryContainer,
                    title = stringResource(R.string.analysis_archive_library_title),
                    subtitle = stringResource(R.string.analysis_archive_library_subtitle, totalExerciseCount),
                    trailingPillText = null,
                    trailingPillTone = FitLogPillTone.Neutral,
                    onClick = onOpenExerciseLibrary,
                )
                FitLogDivider()
                val deltaText = currentMonthTonnageDeltaPercent?.let { formatTonnageDeltaPill(it) }
                val deltaTone = when {
                    currentMonthTonnageDeltaPercent == null -> FitLogPillTone.Neutral
                    currentMonthTonnageDeltaPercent > 0.0 -> FitLogPillTone.Accent
                    currentMonthTonnageDeltaPercent < 0.0 -> FitLogPillTone.Caution
                    else -> FitLogPillTone.Neutral
                }
                ArchiveEntryRow(
                    iconRes = R.drawable.inbox_24px,
                    iconContainerColor = colors.stone,
                    iconTint = colors.ink,
                    title = stringResource(R.string.analysis_archive_tonnage_title),
                    subtitle = formatMonthlyTonnageSubtitle(currentMonthTonnage),
                    trailingPillText = deltaText,
                    trailingPillTone = deltaTone,
                    onClick = onOpenMonthlyTonnageArchive,
                )
            }
        }
    }
}

@Composable
private fun ArchiveEntryRow(
    iconRes: Int,
    iconContainerColor: Color,
    iconTint: Color,
    title: String,
    subtitle: String,
    trailingPillText: String?,
    trailingPillTone: FitLogPillTone,
    onClick: () -> Unit,
) {
    val colors = FitLogTokens.colors

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier
                .size(38.dp)
                .clip(MaterialTheme.shapes.small)
                .background(iconContainerColor)
                .padding(8.dp),
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                color = colors.ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall.tabular,
                color = colors.inkSub,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (trailingPillText != null) {
            Spacer(modifier = Modifier.width(8.dp))
            FitLogPill(
                text = trailingPillText,
                tone = trailingPillTone,
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Icon(
            painter = painterResource(R.drawable.chevron_right_24px),
            contentDescription = null,
            tint = colors.inkMuted,
            modifier = Modifier.size(18.dp),
        )
    }
}
