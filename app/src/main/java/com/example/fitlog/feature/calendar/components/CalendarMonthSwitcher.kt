package com.example.fitlog.feature.calendar.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.fitlog.R
import com.example.fitlog.core.ui.components.FitLogFloatingPill
import com.example.fitlog.core.ui.format.formatMonthLabel
import com.example.fitlog.core.ui.theme.FitLogMotion
import com.example.fitlog.core.ui.theme.FitLogTokens
import com.example.fitlog.core.ui.theme.tabular
import java.time.YearMonth

@Composable
fun CalendarMonthSwitcher(
    yearMonth: YearMonth,
    canGoPrevious: Boolean,
    canGoNext: Boolean,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FitLogTokens.colors
    val reduced = FitLogMotion.isReduced
    FitLogFloatingPill(modifier = modifier.height(40.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(
                onClick = onPreviousMonth,
                enabled = canGoPrevious,
                modifier = Modifier.size(40.dp),
            ) {
                Icon(
                    painter = painterResource(R.drawable.chevron_left_24px),
                    contentDescription = stringResource(R.string.calendar_cd_previous_month),
                    modifier = Modifier.size(20.dp),
                )
            }
            AnimatedContent(
                targetState = yearMonth,
                transitionSpec = {
                    FitLogMotion.directionalContentTransform(
                        forward = targetState > initialState,
                        reduced = reduced,
                        slideFraction = 5,
                    )
                },
                contentAlignment = Alignment.Center,
                label = "calendar_month_title",
            ) { targetMonth ->
                val monthTitle = stringResource(
                    R.string.calendar_month_title,
                    targetMonth.year,
                    formatMonthLabel(targetMonth.monthValue),
                )
                Text(
                    text = monthTitle,
                    style = MaterialTheme.typography.titleSmall.tabular,
                    color = colors.ink,
                    maxLines = 1,
                    modifier = Modifier.padding(horizontal = 2.dp),
                )
            }
            IconButton(
                onClick = onNextMonth,
                enabled = canGoNext,
                modifier = Modifier.size(40.dp),
            ) {
                Icon(
                    painter = painterResource(R.drawable.chevron_right_24px),
                    contentDescription = stringResource(R.string.calendar_cd_next_month),
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}
