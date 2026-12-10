package com.example.fitlog.feature.today.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.fitlog.R
import com.example.fitlog.core.model.DiaryDate
import com.example.fitlog.core.model.TrainingFocus
import com.example.fitlog.core.ui.theme.FitLogTheme
import com.example.fitlog.core.ui.theme.FitLogTokens
import java.time.DayOfWeek
import java.time.LocalDate

@Composable
fun TopBar(
    onOpenCalendar: () -> Unit,
    onOpenCatalog: () -> Unit,
    onChangeVault: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 8.dp, end = 8.dp, top = 12.dp, bottom = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(
            onClick = onOpenCalendar,
            shapes = IconButtonDefaults.shapes(),
        ) {
            Icon(
                painter = painterResource(R.drawable.calendar_today_24px),
                contentDescription = "日历",
                tint = scheme.onSurfaceVariant,
                modifier = Modifier.size(22.dp),
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(
                onClick = onOpenCatalog,
                shapes = IconButtonDefaults.shapes(),
            ) {
                Icon(
                    painter = painterResource(R.drawable.menu_book_24px),
                    contentDescription = "动作库",
                    tint = scheme.onSurfaceVariant,
                    modifier = Modifier.size(22.dp),
                )
            }
            IconButton(
                onClick = onChangeVault,
                shapes = IconButtonDefaults.shapes(),
            ) {
                Icon(
                    painter = painterResource(R.drawable.folder_open_24px),
                    contentDescription = "笔记库",
                    tint = scheme.onSurfaceVariant,
                    modifier = Modifier.size(22.dp),
                )
            }
        }
    }
}

@Composable
fun DateFocusHeader(
    date: DiaryDate,
    focus: TrainingFocus?,
    onOpenFocusPicker: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val isRestDay = focus?.isRestDay == true
    val prefixLabel = if (isRestDay) "今天" else "今天练"
    val pillLabel = focus?.label ?: "选择部位"
    val pillContainerColor by animateColorAsState(
        targetValue = if (isRestDay) scheme.tertiaryContainer else scheme.primaryContainer,
        animationSpec = motion.defaultEffectsSpec(),
        label = "focus_pill_container",
    )
    val pillContentColor by animateColorAsState(
        targetValue = if (isRestDay) scheme.onTertiaryContainer else scheme.onPrimaryContainer,
        animationSpec = motion.defaultEffectsSpec(),
        label = "focus_pill_content",
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 8.dp, bottom = 4.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            text = formatDisplayDate(date),
            style = FitLogTokens.type.cardMeta,
            color = scheme.onSurfaceVariant,
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            AnimatedContent(
                targetState = prefixLabel,
                transitionSpec = {
                    (fadeIn(motion.defaultEffectsSpec()) + slideInVertically(motion.fastSpatialSpec()) { it / 3 })
                        .togetherWith(
                            fadeOut(motion.defaultEffectsSpec()) + slideOutVertically(motion.fastSpatialSpec()) { -it / 3 },
                        )
                },
                label = "focus_prefix",
            ) { label ->
                Text(
                    text = label,
                    style = MaterialTheme.typography.headlineSmall,
                    color = scheme.onSurfaceVariant,
                )
            }
            FilledTonalButton(
                onClick = onOpenFocusPicker,
                shapes = ButtonDefaults.shapes(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = pillContainerColor,
                    contentColor = pillContentColor,
                ),
            ) {
                AnimatedContent(
                    targetState = pillLabel,
                    transitionSpec = {
                        (fadeIn(motion.defaultEffectsSpec()) + scaleIn(
                            animationSpec = motion.fastSpatialSpec(),
                            initialScale = 0.92f,
                        )).togetherWith(
                            fadeOut(motion.defaultEffectsSpec()) + scaleOut(
                                animationSpec = motion.fastSpatialSpec(),
                                targetScale = 0.92f,
                            ),
                        )
                    },
                    label = "focus_pill",
                ) { label ->
                    Text(
                        text = label,
                        style = MaterialTheme.typography.headlineSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

private fun formatDisplayDate(date: DiaryDate): String {
    val localDate = runCatching { LocalDate.parse(date.iso) }.getOrNull() ?: return date.iso
    val weekday = when (localDate.dayOfWeek) {
        DayOfWeek.MONDAY -> "周一"
        DayOfWeek.TUESDAY -> "周二"
        DayOfWeek.WEDNESDAY -> "周三"
        DayOfWeek.THURSDAY -> "周四"
        DayOfWeek.FRIDAY -> "周五"
        DayOfWeek.SATURDAY -> "周六"
        DayOfWeek.SUNDAY -> "周日"
    }
    return "${localDate.monthValue}月${localDate.dayOfMonth}日 $weekday"
}

@Preview(name = "Header - 训练日", showBackground = true)
@Composable
private fun HeaderTrainingPreview() {
    FitLogTheme(dynamicColor = false) {
        androidx.compose.material3.Surface(color = FitLogTokens.colors.page) {
            Column {
                TopBar(onOpenCalendar = {}, onOpenCatalog = {}, onChangeVault = {})
                DateFocusHeader(
                    date = DiaryDate("2026-04-15"),
                    focus = TrainingFocus.CHEST_TRICEPS,
                    onOpenFocusPicker = {},
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            }
        }
    }
}

@Preview(name = "Header - 休息日", showBackground = true)
@Composable
private fun HeaderRestDayPreview() {
    FitLogTheme(dynamicColor = false) {
        androidx.compose.material3.Surface(color = FitLogTokens.colors.page) {
            DateFocusHeader(
                date = DiaryDate("2026-04-15"),
                focus = TrainingFocus.REST,
                onOpenFocusPicker = {},
                modifier = Modifier.padding(16.dp),
            )
        }
    }
}
