package com.example.fitlog.feature.home.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.fitlog.R
import com.example.fitlog.core.ui.components.DiaryTransitionSource
import com.example.fitlog.core.ui.components.FitLogCard
import com.example.fitlog.core.ui.components.FitLogCardActionRow
import com.example.fitlog.core.ui.components.FitLogDiaryRecordRow
import com.example.fitlog.core.ui.components.FitLogDivider
import com.example.fitlog.core.ui.components.FitLogSectionHeader
import com.example.fitlog.core.ui.components.pageMargin
import com.example.fitlog.core.ui.format.formatMonthLabel
import com.example.fitlog.core.ui.model.DiaryRecordItem
import com.example.fitlog.core.ui.theme.FitLogTokens
import com.example.fitlog.feature.home.HomeDiarySection
import com.example.fitlog.feature.home.HomeGroupKey

@Composable
fun HomeDiarySectionBlock(
    section: HomeDiarySection,
    onOpenDiary: (DiaryRecordItem) -> Unit,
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
                        FitLogDiaryRecordRow(
                            item = item,
                            onClick = { onOpenDiary(item) },
                            transitionSource = DiaryTransitionSource.Home,
                        )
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
