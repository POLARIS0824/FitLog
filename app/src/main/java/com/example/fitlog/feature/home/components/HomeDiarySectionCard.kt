package com.example.fitlog.feature.home.components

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.fitlog.R
import com.example.fitlog.core.ui.components.FitLogCard
import com.example.fitlog.core.ui.components.FitLogCardActionRow
import com.example.fitlog.core.ui.components.FitLogDivider
import com.example.fitlog.core.ui.components.FitLogPill
import com.example.fitlog.core.ui.components.FitLogSectionHeader
import com.example.fitlog.core.ui.components.FitLogSharedKeys
import com.example.fitlog.core.ui.components.SwipeToDeleteRow
import com.example.fitlog.core.ui.components.fitLogLeadingAccentBar
import com.example.fitlog.core.ui.components.fitLogSharedTextBounds
import com.example.fitlog.core.ui.components.pageMargin
import com.example.fitlog.core.ui.format.displayName
import com.example.fitlog.core.ui.format.formatMonthLabel
import com.example.fitlog.core.ui.theme.FitLogTokens
import com.example.fitlog.core.ui.theme.tabular
import com.example.fitlog.feature.home.HomeDiaryBadge
import com.example.fitlog.feature.home.HomeDiaryItem
import com.example.fitlog.feature.home.HomeDiarySection
import com.example.fitlog.feature.home.HomeDiaryTitle
import com.example.fitlog.feature.home.HomeGroupKey

@Composable
fun HomeDiarySectionBlock(
    section: HomeDiarySection,
    onOpenDiary: (HomeDiaryItem) -> Unit,
    onRequestDelete: (HomeDiaryItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        FitLogSectionHeader(text = section.key.displayLabel())
        FitLogCard(
            modifier = Modifier.padding(horizontal = pageMargin()),
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                section.items.forEachIndexed { index, item ->
                    key(item.date.iso) {
                        val dateText = item.date.iso
                        SwipeToDeleteRow(
                            deleteDescription = stringResource(
                                R.string.home_cd_delete_diary,
                                dateText,
                            ),
                            onDelete = { onRequestDelete(item) },
                        ) {
                            HomeDiaryRow(
                                item = item,
                                dateText = dateText,
                                onClick = { onOpenDiary(item) },
                            )
                        }
                        if (index < section.items.lastIndex) {
                            FitLogDivider()
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeDiaryRow(
    item: HomeDiaryItem,
    dateText: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FitLogTokens.colors
    val titleText = item.title.displayText()

    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(colors.surface)
            .then(
                if (item.isToday) {
                    Modifier.fitLogLeadingAccentBar(color = colors.primary)
                } else {
                    Modifier
                },
            )
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = titleText,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                color = colors.ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fitLogSharedTextBounds(
                    FitLogSharedKeys.DiaryTitle(item.date.iso),
                ),
            )
            Text(
                text = dateText,
                style = MaterialTheme.typography.labelMedium.tabular,
                color = colors.inkSub,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fitLogSharedTextBounds(
                    FitLogSharedKeys.DiaryDate(item.date.iso),
                ),
            )
        }

        when (val badge = item.badge) {
            is HomeDiaryBadge.ExerciseCount -> {
                FitLogPill(
                    text = stringResource(R.string.home_badge_exercises, badge.count),
                )
            }
            HomeDiaryBadge.RestDay -> {
                FitLogPill(
                    text = stringResource(R.string.home_badge_rest_day),
                )
            }
            HomeDiaryBadge.None -> Unit
        }
    }
}

@Composable
fun HomeEmptyCard(
    onStartToday: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FitLogTokens.colors
    FitLogCard(
        modifier = modifier.padding(horizontal = pageMargin()),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .background(colors.primarySoft, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        painter = painterResource(R.drawable.menu_book_24px),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(22.dp),
                    )
                }
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = stringResource(R.string.home_empty_title),
                    style = MaterialTheme.typography.titleMediumEmphasized,
                    color = colors.ink,
                    textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.home_empty_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.inkSub,
                    textAlign = TextAlign.Center,
                )
            }
            FitLogDivider()
            FitLogCardActionRow(
                label = stringResource(R.string.home_empty_action),
                onClick = onStartToday,
            )
        }
    }
}

@Composable
private fun HomeGroupKey.displayLabel(): String = when (this) {
    HomeGroupKey.ThisWeek -> stringResource(R.string.home_section_this_week)
    HomeGroupKey.LastWeek -> stringResource(R.string.home_section_last_week)
    is HomeGroupKey.Month -> {
        val monthLabel = formatMonthLabel(month)
        if (showYear) {
            stringResource(R.string.home_section_year_month, year, monthLabel)
        } else {
            monthLabel
        }
    }
}

@Composable
private fun HomeDiaryTitle.displayText(): String = when (this) {
    is HomeDiaryTitle.Template -> name
    is HomeDiaryTitle.Focus -> focus.displayName()
    HomeDiaryTitle.RestDay -> stringResource(R.string.today_rest_title)
    HomeDiaryTitle.DailyNote -> stringResource(R.string.home_fallback_daily_note)
}
