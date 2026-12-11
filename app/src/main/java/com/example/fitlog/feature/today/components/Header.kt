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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.fitlog.R
import com.example.fitlog.core.model.DiaryDate
import com.example.fitlog.core.model.TrainingFocus
import com.example.fitlog.core.model.TrainingFocusPreset
import com.example.fitlog.core.ui.theme.FitLogTheme
import com.example.fitlog.core.ui.theme.FitLogTokens
import com.example.fitlog.core.ui.theme.TABULAR_FIGURES
import java.time.DayOfWeek
import java.time.LocalDate

@Composable
fun TopBar(
    date: DiaryDate,
    onChangeVault: () -> Unit,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    scrollBehavior: TopAppBarScrollBehavior? = null,
) {
    val scheme = MaterialTheme.colorScheme
    TopAppBar(
        title = {
            Text(
                text = formatDisplayDate(date),
                style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = TABULAR_FIGURES),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.semantics { heading() },
            )
        },
        modifier = modifier,
        navigationIcon = {
            onBack?.let { back ->
                IconButton(
                    onClick = back,
                    shapes = IconButtonDefaults.shapes(),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.arrow_back_24px),
                        contentDescription = stringResource(R.string.common_back),
                    )
                }
            }
        },
        actions = {
            IconButton(
                onClick = onChangeVault,
                shapes = IconButtonDefaults.shapes(),
            ) {
                Icon(
                    painter = painterResource(R.drawable.folder_open_24px),
                    contentDescription = stringResource(R.string.today_cd_vault),
                )
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = FitLogTokens.colors.page,
            scrolledContainerColor = scheme.surfaceContainerHigh,
            navigationIconContentColor = scheme.onSurfaceVariant,
            titleContentColor = scheme.onSurfaceVariant,
            actionIconContentColor = scheme.onSurfaceVariant,
        ),
        scrollBehavior = scrollBehavior,
    )
}

@Composable
fun FocusHeader(
    focus: TrainingFocus?,
    onOpenFocusPicker: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val isRestDay = focus?.isRestDay == true
    val prefixLabel = stringResource(
        if (isRestDay) R.string.today_prefix_rest else R.string.today_prefix_train,
    )
    val pillLabel = when (focus) {
        is TrainingFocus.Preset -> stringResource(
            when (focus.preset) {
                TrainingFocusPreset.CHEST_TRICEPS -> R.string.focus_chest_triceps
                TrainingFocusPreset.BACK_BICEPS -> R.string.focus_back_biceps
                TrainingFocusPreset.LEGS_CORE -> R.string.focus_legs_core
                TrainingFocusPreset.SHOULDERS -> R.string.focus_shoulders
                TrainingFocusPreset.FULL_BODY -> R.string.focus_full_body
                TrainingFocusPreset.REST -> R.string.focus_rest
            },
        )
        is TrainingFocus.Custom -> focus.label
        null -> stringResource(R.string.today_pick_focus)
    }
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

    FlowRow(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 4.dp, bottom = 4.dp),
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
                    style = MaterialTheme.typography.headlineSmallEmphasized,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
internal fun formatDisplayDate(date: DiaryDate): String {
    val localDate = runCatching { LocalDate.parse(date.iso) }.getOrNull() ?: return date.iso
    val weekday = stringResource(
        when (localDate.dayOfWeek) {
            DayOfWeek.MONDAY -> R.string.weekday_mon
            DayOfWeek.TUESDAY -> R.string.weekday_tue
            DayOfWeek.WEDNESDAY -> R.string.weekday_wed
            DayOfWeek.THURSDAY -> R.string.weekday_thu
            DayOfWeek.FRIDAY -> R.string.weekday_fri
            DayOfWeek.SATURDAY -> R.string.weekday_sat
            DayOfWeek.SUNDAY -> R.string.weekday_sun
        },
    )
    val month = stringResource(
        when (localDate.monthValue) {
            1 -> R.string.month_1
            2 -> R.string.month_2
            3 -> R.string.month_3
            4 -> R.string.month_4
            5 -> R.string.month_5
            6 -> R.string.month_6
            7 -> R.string.month_7
            8 -> R.string.month_8
            9 -> R.string.month_9
            10 -> R.string.month_10
            11 -> R.string.month_11
            else -> R.string.month_12
        },
    )
    return stringResource(R.string.today_date_format, weekday, month, localDate.dayOfMonth)
}

@Preview(name = "Header - 训练日", showBackground = true, locale = "zh-rCN")
@Composable
private fun HeaderTrainingPreview() {
    FitLogTheme(dynamicColor = false) {
        Surface(color = FitLogTokens.colors.page) {
            Column {
                TopBar(
                    date = DiaryDate.fromFileName("2026-12-11.md") ?: DiaryDate("2026-12-11"),
                    onChangeVault = {},
                    onBack = {},
                )
                FocusHeader(
                    focus = TrainingFocus.CHEST_TRICEPS,
                    onOpenFocusPicker = {},
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            }
        }
    }
}

@Preview(name = "Header - 休息日", showBackground = true, locale = "zh-rCN")
@Composable
private fun HeaderRestDayPreview() {
    FitLogTheme(dynamicColor = false) {
        Surface(color = FitLogTokens.colors.page) {
            Column {
                TopBar(
                    date = DiaryDate("2026-12-11"),
                    onChangeVault = {},
                )
                FocusHeader(
                    focus = TrainingFocus.REST,
                    onOpenFocusPicker = {},
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            }
        }
    }
}
