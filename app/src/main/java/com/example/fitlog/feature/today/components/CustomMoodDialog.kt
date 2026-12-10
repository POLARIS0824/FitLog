package com.example.fitlog.feature.today.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.fitlog.R
import com.example.fitlog.core.ui.theme.FitLogTheme
import com.example.fitlog.core.ui.theme.FitLogTokens
import com.example.fitlog.core.vault.TodayPreferencesStore

private val DialogShape = RoundedCornerShape(28.dp)
private val DialogFieldOuterRadius = 20.dp
private val DialogFieldInnerRadius = 4.dp

private val DialogSlotIcons = listOf(
    R.drawable.wb_sunny_24px,
    R.drawable.coffee_24px,
    R.drawable.bedtime_24px,
)

private val DialogSlotDescriptions = listOf(
    "第一个心情标签",
    "第二个心情标签",
    "第三个心情标签",
)

private val DialogSlotShapes = listOf(
    RoundedCornerShape(
        topStart = DialogFieldOuterRadius,
        topEnd = DialogFieldOuterRadius,
        bottomStart = DialogFieldInnerRadius,
        bottomEnd = DialogFieldInnerRadius,
    ),
    RoundedCornerShape(DialogFieldInnerRadius),
    RoundedCornerShape(
        topStart = DialogFieldInnerRadius,
        topEnd = DialogFieldInnerRadius,
        bottomStart = DialogFieldOuterRadius,
        bottomEnd = DialogFieldOuterRadius,
    ),
)

@Composable
fun CustomMoodDialog(
    currentLabels: List<String>,
    onDismiss: () -> Unit,
    onSave: (List<String>) -> Unit,
) {
    val initialSlot0 = currentLabels.getOrNull(0)?.trim().orEmpty()
        .ifEmpty { TodayPreferencesStore.DEFAULT_MOOD_LABELS[0] }
    val initialSlot1 = currentLabels.getOrNull(1)?.trim().orEmpty()
        .ifEmpty { TodayPreferencesStore.DEFAULT_MOOD_LABELS[1] }
    val initialSlot2 = currentLabels.getOrNull(2)?.trim().orEmpty()
        .ifEmpty { TodayPreferencesStore.DEFAULT_MOOD_LABELS[2] }

    val slot0State = rememberTextFieldState(initialText = initialSlot0)
    val slot1State = rememberTextFieldState(initialText = initialSlot1)
    val slot2State = rememberTextFieldState(initialText = initialSlot2)
    val slotStates = listOf(slot0State, slot1State, slot2State)

    LaunchedEffect(currentLabels) {
        val synced = listOf(initialSlot0, initialSlot1, initialSlot2)
        slotStates.forEachIndexed { index, state ->
            if (state.text.toString() != synced[index]) {
                state.setTextAndPlaceCursorAtEnd(synced[index])
            }
        }
    }

    val submit: () -> Unit = {
        val sanitized = slotStates.mapIndexed { index, state ->
            state.text.toString().trim().ifEmpty { TodayPreferencesStore.DEFAULT_MOOD_LABELS[index] }
        }
        onSave(sanitized)
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        CustomMoodDialogCard(
            slotStates = slotStates,
            onDismiss = onDismiss,
            onSave = submit,
            modifier = Modifier.padding(horizontal = 16.dp),
        )
    }
}

@Composable
private fun CustomMoodDialogCard(
    slotStates: List<TextFieldState>,
    onDismiss: () -> Unit,
    onSave: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val focusManager = LocalFocusManager.current

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 420.dp),
        shape = DialogShape,
        color = FitLogTokens.colors.noteCanvas,
        shadowElevation = 8.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "自定义常驻心情",
                    style = MaterialTheme.typography.headlineSmall,
                    color = scheme.onSurface,
                )
                IconButton(
                    onClick = onDismiss,
                    shapes = IconButtonDefaults.shapes(),
                    colors = IconButtonDefaults.iconButtonColors(
                        containerColor = FitLogTokens.colors.cardInset,
                        contentColor = scheme.onSurfaceVariant,
                    ),
                    modifier = Modifier.size(40.dp),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.close_24px),
                        contentDescription = "关闭",
                        modifier = Modifier.size(20.dp),
                    )
                }
            }

            Text(
                text = "设置随记顶部的 3 个快捷状态标签，建议控制在 4 个字以内。",
                style = MaterialTheme.typography.bodyMedium,
                color = scheme.onSurfaceVariant,
            )

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                slotStates.forEachIndexed { index, state ->
                    val isLast = index == TodayPreferencesStore.SLOT_COUNT - 1
                    MoodSlotField(
                        state = state,
                        placeholder = TodayPreferencesStore.DEFAULT_MOOD_LABELS[index],
                        contentDescription = DialogSlotDescriptions[index],
                        iconRes = DialogSlotIcons[index],
                        iconTint = if (index == 0) {
                            scheme.tertiary
                        } else {
                            scheme.onSurfaceVariant
                        },
                        shape = DialogSlotShapes[index],
                        imeAction = if (isLast) ImeAction.Done else ImeAction.Next,
                        onImeAction = {
                            if (isLast) {
                                onSave()
                            } else {
                                focusManager.moveFocus(FocusDirection.Down)
                            }
                        },
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(
                    onClick = onDismiss,
                    shapes = ButtonDefaults.shapes(),
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = scheme.onSurfaceVariant,
                    ),
                ) {
                    Text(
                        text = "取消",
                        style = MaterialTheme.typography.labelLarge,
                    )
                }

                Button(
                    onClick = onSave,
                    shapes = ButtonDefaults.shapes(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = scheme.primary,
                        contentColor = scheme.onPrimary,
                    ),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.check_24px),
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.size(ButtonDefaults.IconSpacing))
                    Text(
                        text = "保存",
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }
    }
}

@Composable
private fun MoodSlotField(
    state: TextFieldState,
    placeholder: String,
    contentDescription: String,
    @DrawableRes iconRes: Int,
    iconTint: Color,
    shape: Shape,
    imeAction: ImeAction,
    onImeAction: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(shape)
            .background(FitLogTokens.colors.cardInset)
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = null,
            modifier = Modifier.size(18.dp),
            tint = iconTint,
        )
        BasicTextField(
            state = state,
            modifier = Modifier
                .weight(1f)
                .semantics {
                    this.contentDescription = contentDescription
                },
            lineLimits = TextFieldLineLimits.SingleLine,
            textStyle = MaterialTheme.typography.bodyMedium.copy(
                color = scheme.onSurface,
            ),
            cursorBrush = SolidColor(scheme.primary),
            keyboardOptions = KeyboardOptions(imeAction = imeAction),
            onKeyboardAction = { onImeAction() },
            decorator = { innerTextField ->
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (state.text.isEmpty()) {
                        Text(
                            text = placeholder,
                            style = MaterialTheme.typography.bodyMedium,
                            color = scheme.onSurfaceVariant,
                        )
                    }
                    innerTextField()
                }
            },
        )
    }
}

@Preview(name = "自定义常驻心情弹窗", showBackground = true)
@Composable
private fun CustomMoodDialogPreview() {
    FitLogTheme(dynamicColor = false) {
        Surface(color = FitLogTokens.colors.page) {
            CustomMoodDialogCard(
                slotStates = TodayPreferencesStore.DEFAULT_MOOD_LABELS.map {
                    rememberTextFieldState(initialText = it)
                },
                onDismiss = {},
                onSave = {},
                modifier = Modifier.padding(16.dp),
            )
        }
    }
}
