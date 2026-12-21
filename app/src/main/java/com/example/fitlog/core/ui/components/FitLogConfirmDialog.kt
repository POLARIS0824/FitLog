package com.example.fitlog.core.ui.components

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Devices
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import com.example.fitlog.core.ui.theme.FitLogShadow
import com.example.fitlog.core.ui.theme.FitLogTheme
import com.example.fitlog.core.ui.theme.FitLogTokens
import com.example.fitlog.core.ui.theme.fitLogShadow
import com.example.fitlog.core.ui.theme.fitLogSurfaceBorder

private val DialogMinWidth = 248.dp
private val DialogCompactMaxWidth = 296.dp
private val DialogExpandedMaxWidth = 320.dp
private val DialogExpandedBreakpoint = 600.dp
private val DialogPreferredHorizontalMargin = 40.dp
private val DialogMinSafetyMargin = 16.dp
private val DialogActionMinHeight = 48.dp
private const val DialogScrimAlphaLight = 0.16f
private const val DialogScrimAlphaDark = 0.48f
private const val DisabledActionAlpha = 0.38f

internal fun resolveFitLogDialogWidth(windowWidth: Dp): Dp {
    val maxAllowed = (windowWidth - DialogMinSafetyMargin * 2).coerceAtLeast(0.dp)
    val preferred = windowWidth - DialogPreferredHorizontalMargin * 2
    val targetMax = if (windowWidth >= DialogExpandedBreakpoint) {
        DialogExpandedMaxWidth
    } else {
        DialogCompactMaxWidth
    }
    val upperBound = minOf(targetMax, maxAllowed)
    val lowerBound = minOf(DialogMinWidth, upperBound)
    return preferred.coerceIn(lowerBound, upperBound)
}

enum class FitLogDialogActionTone {
    DEFAULT,
    MUTED,
    PRIMARY,
    DESTRUCTIVE,
}

@Immutable
data class FitLogDialogAction(
    val label: String,
    val onClick: () -> Unit,
    val tone: FitLogDialogActionTone = FitLogDialogActionTone.DEFAULT,
    val enabled: Boolean = true,
)

@Composable
fun FitLogDialog(
    title: String,
    message: String,
    actions: List<FitLogDialogAction>,
    onDismiss: () -> Unit,
    dismissOnBackPress: Boolean = true,
    dismissOnClickOutside: Boolean = true,
) {
    val windowWidth = with(LocalDensity.current) {
        LocalWindowInfo.current.containerSize.width.toDp()
    }
    val dialogWidth = resolveFitLogDialogWidth(windowWidth)

    val isDark = FitLogTokens.isDark
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            dismissOnBackPress = dismissOnBackPress,
            dismissOnClickOutside = dismissOnClickOutside,
            usePlatformDefaultWidth = false,
        ),
    ) {
        val dialogWindow = (LocalView.current.parent as? DialogWindowProvider)?.window
        SideEffect {
            dialogWindow?.setDimAmount(if (isDark) DialogScrimAlphaDark else DialogScrimAlphaLight)
        }
        FitLogDialogCard(
            title = title,
            message = message,
            actions = actions,
            width = dialogWidth,
        )
    }
}

@Composable
private fun FitLogDialogCard(
    title: String,
    message: String,
    actions: List<FitLogDialogAction>,
    width: Dp,
) {
    val colors = FitLogTokens.colors
    val shape = MaterialTheme.shapes.large

    Surface(
        modifier = Modifier
            .width(width)
            .fitLogShadow(FitLogShadow.Popover, shape),
        shape = shape,
        color = colors.surface,
        border = fitLogSurfaceBorder(),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 24.dp, top = 24.dp, end = 24.dp, bottom = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMediumEmphasized,
                    color = colors.ink,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.inkSub,
                    textAlign = TextAlign.Center,
                )
            }

            if (actions.isNotEmpty()) {
                FitLogDivider()
                if (actions.size == 2) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Min),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        FitLogDialogActionCell(
                            action = actions[0],
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                        )
                        VerticalDivider(
                            modifier = Modifier.fillMaxHeight(),
                            thickness = 1.dp,
                            color = colors.border,
                        )
                        FitLogDialogActionCell(
                            action = actions[1],
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                        )
                    }
                } else {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        actions.forEachIndexed { index, action ->
                            if (index > 0) {
                                FitLogDivider()
                            }
                            FitLogDialogActionCell(
                                action = action,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FitLogDialogActionCell(
    action: FitLogDialogAction,
    modifier: Modifier = Modifier,
) {
    val colors = FitLogTokens.colors
    val baseColor = when (action.tone) {
        FitLogDialogActionTone.DEFAULT -> colors.ink
        FitLogDialogActionTone.MUTED -> colors.inkSub
        FitLogDialogActionTone.PRIMARY -> MaterialTheme.colorScheme.onPrimaryContainer
        FitLogDialogActionTone.DESTRUCTIVE -> MaterialTheme.colorScheme.error
    }
    val textColor = if (action.enabled) baseColor else baseColor.copy(alpha = DisabledActionAlpha)
    val textStyle = when (action.tone) {
        FitLogDialogActionTone.PRIMARY,
        FitLogDialogActionTone.DESTRUCTIVE,
        -> MaterialTheme.typography.labelLargeEmphasized
        FitLogDialogActionTone.DEFAULT,
        FitLogDialogActionTone.MUTED,
        -> MaterialTheme.typography.labelLarge
    }

    Box(
        modifier = modifier
            .heightIn(min = DialogActionMinHeight)
            .clickable(
                enabled = action.enabled,
                role = Role.Button,
                onClick = action.onClick,
            )
            .padding(horizontal = 16.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = action.label,
            style = textStyle,
            color = textColor,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
fun FitLogConfirmDialog(
    title: String,
    message: String,
    confirmLabel: String,
    dismissLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    isDestructive: Boolean = false,
    confirmEnabled: Boolean = true,
    dismissEnabled: Boolean = true,
    dismissTone: FitLogDialogActionTone = FitLogDialogActionTone.DEFAULT,
) {
    FitLogDialog(
        title = title,
        message = message,
        actions = listOf(
            FitLogDialogAction(
                label = dismissLabel,
                onClick = onDismiss,
                tone = dismissTone,
                enabled = dismissEnabled,
            ),
            FitLogDialogAction(
                label = confirmLabel,
                onClick = onConfirm,
                tone = if (isDestructive) {
                    FitLogDialogActionTone.DESTRUCTIVE
                } else {
                    FitLogDialogActionTone.PRIMARY
                },
                enabled = confirmEnabled,
            ),
        ),
        onDismiss = onDismiss,
        dismissOnBackPress = dismissEnabled,
        dismissOnClickOutside = dismissEnabled,
    )
}

@Composable
private fun FitLogDialogPreview(
    title: String,
    message: String,
    actions: List<FitLogDialogAction>,
) {
    val colors = FitLogTokens.colors
    val windowWidth = with(LocalDensity.current) {
        LocalWindowInfo.current.containerSize.width.toDp()
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.paperBg),
        contentAlignment = Alignment.Center,
    ) {
        FitLogDialogCard(
            title = title,
            message = message,
            actions = actions,
            width = resolveFitLogDialogWidth(windowWidth),
        )
    }
}

@Preview(name = "双选项删除弹窗 - 手机", device = Devices.PHONE, showBackground = true, locale = "zh-rCN")
@Preview(name = "双选项删除弹窗 - 折叠屏", device = Devices.FOLDABLE, showBackground = true, locale = "zh-rCN")
@Preview(name = "双选项删除弹窗 - 平板", device = Devices.TABLET, showBackground = true, locale = "zh-rCN")
@Composable
private fun FitLogConfirmDialogLightPreview() {
    FitLogTheme {
        FitLogDialogPreview(
            title = "删除今日记录？",
            message = "将清空 12月10日 的 3 个动作与日常随记，且无法恢复。",
            actions = listOf(
                FitLogDialogAction(
                    label = "取消",
                    onClick = {},
                ),
                FitLogDialogAction(
                    label = "删除",
                    onClick = {},
                    tone = FitLogDialogActionTone.DESTRUCTIVE,
                ),
            ),
        )
    }
}

@Preview(name = "三选项纵向分格弹窗 - 浅色", showBackground = true, locale = "zh-rCN")
@Composable
private fun FitLogDialogThreeActionsPreview() {
    FitLogTheme {
        FitLogDialogPreview(
            title = "切换今日训练部位？",
            message = "当前已记录 3 个动作，覆盖导入将替换现有动作，请选择切换「背部与二头」的方式。",
            actions = listOf(
                FitLogDialogAction(
                    label = "覆盖并导入新动作",
                    onClick = {},
                    tone = FitLogDialogActionTone.DESTRUCTIVE,
                ),
                FitLogDialogAction(
                    label = "仅更换部位名称",
                    onClick = {},
                    tone = FitLogDialogActionTone.DEFAULT,
                ),
                FitLogDialogAction(
                    label = "取消",
                    onClick = {},
                    tone = FitLogDialogActionTone.MUTED,
                ),
            ),
        )
    }
}

@Preview(
    name = "双选项强调弹窗 - 深色",
    showBackground = true,
    locale = "zh-rCN",
    uiMode = Configuration.UI_MODE_NIGHT_YES,
)
@Composable
private fun FitLogConfirmDialogDarkPreview() {
    FitLogTheme(darkTheme = true) {
        FitLogDialogPreview(
            title = "删除「胸肌与三头」？",
            message = "将删除该训练部位及其 4 个模板动作，不影响已记录的历史训练日志。",
            actions = listOf(
                FitLogDialogAction(
                    label = "取消",
                    onClick = {},
                ),
                FitLogDialogAction(
                    label = "删除",
                    onClick = {},
                    tone = FitLogDialogActionTone.DESTRUCTIVE,
                ),
            ),
        )
    }
}
