package com.example.fitlog.feature.today.components

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.fitlog.R
import com.example.fitlog.core.model.DiaryDate
import com.example.fitlog.core.model.TrainingFocus
import com.example.fitlog.core.ui.components.FitLogBackButton
import com.example.fitlog.core.ui.components.FitLogDivider
import com.example.fitlog.core.ui.components.FitLogFloatingIconButton
import com.example.fitlog.core.ui.components.FitLogPopoverAnchor
import com.example.fitlog.core.ui.components.FitLogPopoverHost
import com.example.fitlog.core.ui.components.FitLogPopoverItemTone
import com.example.fitlog.core.ui.components.FitLogPopoverMenuItem
import com.example.fitlog.core.ui.components.FitLogPopoverPlacement
import com.example.fitlog.core.ui.components.FitLogSharedKeys
import com.example.fitlog.core.ui.components.FitLogTopBar
import com.example.fitlog.core.ui.components.fitLogSharedTextBounds
import com.example.fitlog.core.ui.format.formatDisplayDate
import com.example.fitlog.core.ui.theme.FitLogTheme
import com.example.fitlog.core.ui.theme.FitLogTokens

private enum class TodayMoreAction {
    ChangeFocus,
    ManageTemplates,
    ToggleMoodBar,
    ViewMarkdown,
    DeleteRecord,
}

@Composable
fun TodayTopBar(
    date: DiaryDate,
    onBack: () -> Unit,
    onOpenFocusPicker: () -> Unit,
    onManageTemplates: () -> Unit,
    onViewMarkdown: () -> Unit,
    onDeleteRecord: () -> Unit,
    modifier: Modifier = Modifier,
    canEdit: Boolean = true,
    initialMenuExpanded: Boolean = false,
) {
    val haptic = LocalHapticFeedback.current
    var menuExpanded by remember { mutableStateOf(initialMenuExpanded) }

    val handleAction: (TodayMoreAction) -> Unit = { action ->
        menuExpanded = false
        when (action) {
            TodayMoreAction.ChangeFocus -> if (canEdit) onOpenFocusPicker()
            TodayMoreAction.ManageTemplates -> onManageTemplates()
            TodayMoreAction.ToggleMoodBar -> Unit
            TodayMoreAction.ViewMarkdown -> if (canEdit) onViewMarkdown()
            TodayMoreAction.DeleteRecord -> if (canEdit) onDeleteRecord()
        }
    }

    FitLogTopBar(
        title = formatDisplayDate(date),
        modifier = modifier,
        titleModifier = Modifier.fitLogSharedTextBounds(
            FitLogSharedKeys.DiaryDate(date.iso),
        ),
        navigationIcon = { FitLogBackButton(onClick = onBack) },
        actions = {
            FitLogPopoverAnchor(
                expanded = menuExpanded,
                onExpandedChange = { menuExpanded = it },
                placement = FitLogPopoverPlacement.BelowEnd,
                menuWidth = 204.dp,
                menuGap = 4.dp,
                onSelectKey = handleAction,
                trigger = { anchorModifier ->
                    FitLogFloatingIconButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                            menuExpanded = !menuExpanded
                        },
                        modifier = anchorModifier,
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.more_horiz_24px),
                            contentDescription = stringResource(R.string.today_menu_more),
                            modifier = Modifier.size(20.dp),
                        )
                    }
                },
                elevatedTrigger = { onDismiss ->
                    FitLogFloatingIconButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                            onDismiss()
                        },
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.more_horiz_24px),
                            contentDescription = stringResource(R.string.today_menu_more),
                            modifier = Modifier.size(20.dp),
                        )
                    }
                },
            ) {
                if (canEdit) {
                    FitLogPopoverMenuItem(
                        key = TodayMoreAction.ChangeFocus,
                        label = stringResource(R.string.today_menu_change_focus),
                        onClick = { handleAction(TodayMoreAction.ChangeFocus) },
                    )
                }
                FitLogPopoverMenuItem(
                    key = TodayMoreAction.ManageTemplates,
                    label = stringResource(R.string.template_manage_title),
                    onClick = { handleAction(TodayMoreAction.ManageTemplates) },
                )
                if (canEdit) {
                    FitLogPopoverMenuItem(
                        key = TodayMoreAction.ToggleMoodBar,
                        label = stringResource(R.string.today_menu_toggle_mood),
                        onClick = { handleAction(TodayMoreAction.ToggleMoodBar) },
                    )
                    FitLogPopoverMenuItem(
                        key = TodayMoreAction.ViewMarkdown,
                        label = stringResource(R.string.today_menu_view_markdown),
                        onClick = { handleAction(TodayMoreAction.ViewMarkdown) },
                    )
                    FitLogDivider(modifier = Modifier.padding(vertical = 4.dp))
                    FitLogPopoverMenuItem(
                        key = TodayMoreAction.DeleteRecord,
                        label = stringResource(R.string.today_menu_delete_record),
                        tone = FitLogPopoverItemTone.Danger,
                        onClick = { handleAction(TodayMoreAction.DeleteRecord) },
                    )
                }
            }
        },
    )
}

@Preview(name = "TodayTopBar - 菜单展开", showBackground = true, widthDp = 390, heightDp = 360, locale = "zh-rCN")
@Composable
private fun TodayTopBarExpandedPreview() {
    FitLogTheme {
        FitLogPopoverHost(
            modifier = Modifier.background(FitLogTokens.colors.paperBg),
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                TodayTopBar(
                    date = DiaryDate("2026-12-10"),
                    onBack = {},
                    onOpenFocusPicker = {},
                    onManageTemplates = {},
                    onViewMarkdown = {},
                    onDeleteRecord = {},
                    initialMenuExpanded = true,
                )
                DocumentTitle(
                    focus = TrainingFocus.CHEST_TRICEPS,
                    onOpenFocusPicker = {},
                )
            }
        }
    }
}

@Preview(
    name = "TodayTopBar - 深色菜单展开",
    showBackground = true,
    widthDp = 390,
    heightDp = 360,
    locale = "zh-rCN",
    uiMode = Configuration.UI_MODE_NIGHT_YES,
)
@Composable
private fun TodayTopBarDarkExpandedPreview() {
    FitLogTheme(darkTheme = true) {
        Surface(color = FitLogTokens.colors.paperBg) {
            FitLogPopoverHost {
                Column(modifier = Modifier.fillMaxSize()) {
                    TodayTopBar(
                        date = DiaryDate("2026-12-10"),
                        onBack = {},
                        onOpenFocusPicker = {},
                        onManageTemplates = {},
                        onViewMarkdown = {},
                        onDeleteRecord = {},
                        initialMenuExpanded = true,
                    )
                    DocumentTitle(
                        focus = TrainingFocus.CHEST_TRICEPS,
                        onOpenFocusPicker = {},
                    )
                }
            }
        }
    }
}
