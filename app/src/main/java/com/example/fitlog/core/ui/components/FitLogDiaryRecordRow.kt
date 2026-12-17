package com.example.fitlog.core.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.fitlog.R
import com.example.fitlog.core.ui.format.displayName
import com.example.fitlog.core.ui.model.DiaryRecordBadge
import com.example.fitlog.core.ui.model.DiaryRecordItem
import com.example.fitlog.core.ui.model.DiaryRecordTitle
import com.example.fitlog.core.ui.theme.FitLogTokens
import com.example.fitlog.core.ui.theme.tabular

@Composable
fun FitLogDiaryRecordRow(
    item: DiaryRecordItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    transitionSource: DiaryTransitionSource,
) {
    val colors = FitLogTokens.colors
    val titleText = item.title.displayText()
    val dateText = item.date.iso

    Row(
        modifier = modifier
            .fillMaxWidth()
            .fitLogSharedContainerBounds(
                key = FitLogSharedKeys.DiaryCard(dateText, transitionSource),
                shape = MaterialTheme.shapes.large,
            )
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
                    FitLogSharedKeys.DiaryTitle(dateText, transitionSource),
                ),
            )
            Text(
                text = dateText,
                style = MaterialTheme.typography.labelMedium.tabular,
                color = colors.inkSub,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        when (val badge = item.badge) {
            is DiaryRecordBadge.ExerciseCount -> {
                FitLogPill(
                    text = stringResource(R.string.home_badge_exercises, badge.count),
                )
            }
            DiaryRecordBadge.RestDay -> {
                FitLogPill(
                    text = stringResource(R.string.home_badge_rest_day),
                )
            }
            DiaryRecordBadge.None -> Unit
        }
    }
}

@Composable
private fun DiaryRecordTitle.displayText(): String = when (this) {
    is DiaryRecordTitle.Template -> name
    is DiaryRecordTitle.Focus -> focus.displayName()
    DiaryRecordTitle.RestDay -> stringResource(R.string.today_rest_title)
    DiaryRecordTitle.DailyNote -> stringResource(R.string.home_fallback_daily_note)
}
