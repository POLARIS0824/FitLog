package com.example.fitlog.feature.analysis.components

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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.fitlog.R
import com.example.fitlog.core.analysis.MonthlyTonnageItem
import com.example.fitlog.core.analysis.PrBreakthroughItem
import com.example.fitlog.core.analysis.ProfileArchiveTabStats
import com.example.fitlog.core.analysis.RepRangeProfileStats
import com.example.fitlog.core.ui.components.FitLogCard
import com.example.fitlog.core.ui.components.FitLogDivider
import com.example.fitlog.core.ui.components.FitLogPill
import com.example.fitlog.core.ui.components.FitLogPillTone
import com.example.fitlog.core.ui.components.pageMargin
import com.example.fitlog.core.ui.format.formatMonthDay
import com.example.fitlog.core.ui.theme.FitLogTokens
import com.example.fitlog.core.ui.theme.tabular
import com.example.fitlog.feature.analysis.basisLabelRes
import com.example.fitlog.feature.analysis.formatBestSetPill
import com.example.fitlog.feature.analysis.formatKgValue
import com.example.fitlog.feature.analysis.formatMonthlyTonnageSubtitle

fun LazyListScope.profileArchiveSectionItems(
    profileArchive: ProfileArchiveTabStats,
    onOpenExerciseHistory: (String) -> Unit,
    onOpenExerciseLibrary: () -> Unit,
    onOpenMonthlyTonnageArchive: () -> Unit,
) {
    item(key = "profile_rep_range_card", contentType = "rep_range_profile") {
        RepRangeProfileCard(
            stats = profileArchive.repRangeProfile,
            modifier = Modifier.padding(horizontal = pageMargin()),
        )
    }

    item(key = "profile_recent_pr_card", contentType = "recent_prs") {
        RecentPrCard(
            items = profileArchive.recentPrs,
            onOpenExerciseHistory = onOpenExerciseHistory,
            modifier = Modifier.padding(horizontal = pageMargin()),
        )
    }

    item(key = "profile_archive_entries_card", contentType = "archive_entries") {
        ArchiveEntriesCard(
            totalExerciseCount = profileArchive.totalExerciseCount,
            currentMonthTonnage = profileArchive.currentMonthTonnage,
            onOpenExerciseLibrary = onOpenExerciseLibrary,
            onOpenMonthlyTonnageArchive = onOpenMonthlyTonnageArchive,
            modifier = Modifier.padding(horizontal = pageMargin()),
        )
    }
}

@Composable
private fun RepRangeProfileCard(
    stats: RepRangeProfileStats,
    modifier: Modifier = Modifier,
) {
    val colors = FitLogTokens.colors
    val palette = repRangePalette(colors)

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
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.analysis_rep_range_title),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.ink,
                )
                Text(
                    text = stringResource(R.string.analysis_rep_range_subtitle, stats.totalSets),
                    style = MaterialTheme.typography.labelMedium.tabular,
                    color = colors.inkSub,
                )
            }

            if (stats.totalSets <= 0) {
                Text(
                    text = stringResource(R.string.analysis_rep_range_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.inkMuted,
                )
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (stats.strengthSets > 0) {
                        Box(
                            modifier = Modifier
                                .weight(stats.strengthSets.toFloat())
                                .height(10.dp)
                                .clip(CircleShape)
                                .background(palette.strength),
                        )
                    }
                    if (stats.hypertrophySets > 0) {
                        Box(
                            modifier = Modifier
                                .weight(stats.hypertrophySets.toFloat())
                                .height(10.dp)
                                .clip(CircleShape)
                                .background(palette.hypertrophy),
                        )
                    }
                    if (stats.enduranceSets > 0) {
                        Box(
                            modifier = Modifier
                                .weight(stats.enduranceSets.toFloat())
                                .height(10.dp)
                                .clip(CircleShape)
                                .background(palette.endurance),
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    RepRangeLegendItem(
                        dotColor = palette.strength,
                        label = stringResource(R.string.analysis_rep_range_strength),
                        percent = stats.strengthPercent,
                        desc = stringResource(R.string.analysis_rep_range_strength_desc),
                        emphasize = false,
                        modifier = Modifier.weight(1f),
                    )
                    RepRangeLegendItem(
                        dotColor = palette.hypertrophy,
                        label = stringResource(R.string.analysis_rep_range_hypertrophy),
                        percent = stats.hypertrophyPercent,
                        desc = stringResource(R.string.analysis_rep_range_hypertrophy_desc),
                        emphasize = true,
                        modifier = Modifier.weight(1f),
                    )
                    RepRangeLegendItem(
                        dotColor = palette.endurance,
                        label = stringResource(R.string.analysis_rep_range_endurance),
                        percent = stats.endurancePercent,
                        desc = stringResource(R.string.analysis_rep_range_endurance_desc),
                        emphasize = false,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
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
    val labelColor = if (emphasize) MaterialTheme.colorScheme.onPrimaryContainer else colors.inkSub
    val valueColor = if (emphasize) colors.primary else colors.ink

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(dotColor),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = if (emphasize) FontWeight.SemiBold else FontWeight.Medium,
                ),
                color = labelColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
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
            maxLines = 1,
        )
    }
}

@Composable
private fun RecentPrCard(
    items: List<PrBreakthroughItem>,
    onOpenExerciseHistory: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FitLogTokens.colors

    FitLogCard(modifier = modifier) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.analysis_recent_pr_title),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.ink,
                )
                Text(
                    text = stringResource(R.string.analysis_recent_pr_month_count, items.size),
                    style = MaterialTheme.typography.labelMedium.tabular,
                    color = colors.inkSub,
                )
            }

            if (items.isEmpty()) {
                FitLogDivider()
                Text(
                    text = stringResource(R.string.analysis_recent_pr_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.inkMuted,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 18.dp),
                )
            } else {
                items.forEach { item ->
                    FitLogDivider()
                    RecentPrRow(
                        item = item,
                        onClick = { onOpenExerciseHistory(item.exerciseKey) },
                    )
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
        horizontalArrangement = Arrangement.spacedBy(12.dp),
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
    }
}

@Composable
private fun ArchiveEntriesCard(
    totalExerciseCount: Int,
    currentMonthTonnage: MonthlyTonnageItem,
    onOpenExerciseLibrary: () -> Unit,
    onOpenMonthlyTonnageArchive: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FitLogTokens.colors

    FitLogCard(modifier = modifier) {
        Column(modifier = Modifier.fillMaxWidth()) {
            ArchiveEntryRow(
                iconRes = R.drawable.list_alt_24px,
                iconTint = colors.primary,
                title = stringResource(R.string.analysis_archive_library_title),
                subtitle = stringResource(R.string.analysis_archive_library_subtitle, totalExerciseCount),
                onClick = onOpenExerciseLibrary,
            )
            FitLogDivider()
            ArchiveEntryRow(
                iconRes = R.drawable.inbox_24px,
                iconTint = colors.ink,
                title = stringResource(R.string.analysis_archive_tonnage_title),
                subtitle = formatMonthlyTonnageSubtitle(currentMonthTonnage),
                onClick = onOpenMonthlyTonnageArchive,
            )
        }
    }
}

@Composable
private fun ArchiveEntryRow(
    iconRes: Int,
    iconTint: Color,
    title: String,
    subtitle: String,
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
            modifier = Modifier.size(22.dp),
        )
        Spacer(modifier = Modifier.width(14.dp))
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
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Icon(
            painter = painterResource(R.drawable.chevron_right_24px),
            contentDescription = null,
            tint = colors.inkMuted,
            modifier = Modifier.size(20.dp),
        )
    }
}
