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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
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
import com.example.fitlog.core.ui.theme.TABULAR_FIGURES
import com.example.fitlog.core.vault.TodayPreferencesStore

private val DialogSlotIcons = listOf(
    R.drawable.wb_sunny_24px,
    R.drawable.coffee_24px,
    R.drawable.bedtime_24px,
)

private val DialogSlotDescriptionRes = listOf(
    R.string.today_mood_slot_1_cd,
    R.string.today_mood_slot_2_cd,
    R.string.today_mood_slot_3_cd,
)

@Composable
fun CustomMoodDialog(
    currentLabels: List<String>,
    onDismiss: () -> Unit,
    onSave: (List<String>) -> Unit,
) {
    val defaultLabels = stringArrayResource(R.array.mood_preset_1).toList()
    val resolved = List(TodayPreferencesStore.SLOT_COUNT) { idx ->
        currentLabels.getOrNull(idx)?.trim().orEmpty().ifEmpty { defaultLabels[idx] }
    }

    val slot0State = rememberTextFieldState(initialText = resolved[0])
    val slot1State = rememberTextFieldState(initialText = resolved[1])
    val slot2State = rememberTextFieldState(initialText = resolved[2])
    val slotStates = listOf(slot0State, slot1State, slot2State)

    SideEffect(resolved) {
        slotStates.forEachIndexed { index, state ->
            if (state.text.toString() != resolved[index]) {
                state.setTextAndPlaceCursorAtEnd(resolved[index])
            }
        }
    }

    val submit: () -> Unit = {
        val sanitized = slotStates.mapIndexed { index, state ->
            TodayPreferencesStore.sanitizeMoodLabel(state.text.toString())
                .ifEmpty { defaultLabels[index] }
        }
        onSave(sanitized)
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        CustomMoodDialogCard(
            slotStates = slotStates,
            defaultLabels = defaultLabels,
            onDismiss = onDismiss,
            onSave = submit,
            modifier = Modifier
                .imePadding()
                .padding(horizontal = 16.dp),
        )
    }
}

@Composable
private fun CustomMoodDialogCard(
    slotStates: List<TextFieldState>,
    defaultLabels: List<String>,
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
        shape = MaterialTheme.shapes.extraLarge,
        color = FitLogTokens.colors.noteCanvas,
        shadowElevation = 8.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.today_mood_customize),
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
                        contentDescription = stringResource(R.string.common_close),
                        modifier = Modifier.size(20.dp),
                    )
                }
            }

            Text(
                text = stringResource(R.string.today_custom_mood_hint),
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
                        placeholder = defaultLabels[index],
                        contentDescription = stringResource(DialogSlotDescriptionRes[index]),
                        iconRes = DialogSlotIcons[index],
                        iconTint = if (index == 0) {
                            scheme.tertiary
                        } else {
                            scheme.onSurfaceVariant
                        },
                        shape = ListItemDefaults.segmentedShapes(
                            index = index,
                            count = slotStates.size,
                        ).shape,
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
                        text = stringResource(R.string.common_cancel),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }

                Button(
                    onClick = onSave,
                    shapes = ButtonDefaults.shapes(),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.check_24px),
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.size(ButtonDefaults.IconSpacing))
                    Text(
                        text = stringResource(R.string.common_save),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }
    }
}

private val MoodLabelInputTransformation = InputTransformation {
    for (i in length - 1 downTo 0) {
        val ch = charAt(i)
        if (ch == '\n' || ch == '\r') {
            replace(i, i + 1, "")
        }
    }
    if (length > TodayPreferencesStore.MAX_LABEL_LENGTH) {
        replace(TodayPreferencesStore.MAX_LABEL_LENGTH, length, "")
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
            inputTransformation = MoodLabelInputTransformation,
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
        Text(
            text = "${state.text.length}/${TodayPreferencesStore.MAX_LABEL_LENGTH}",
            style = MaterialTheme.typography.labelSmall.copy(
                fontFeatureSettings = TABULAR_FIGURES,
            ),
            color = scheme.onSurfaceVariant.copy(alpha = 0.7f),
        )
    }
}

@Preview(name = "自定义常驻心情弹窗", showBackground = true)
@Composable
private fun CustomMoodDialogPreview() {
    FitLogTheme(dynamicColor = false) {
        Surface(color = FitLogTokens.colors.page) {
            val defaults = stringArrayResource(R.array.mood_preset_1).toList()
            CustomMoodDialogCard(
                slotStates = defaults.map {
                    rememberTextFieldState(initialText = it)
                },
                defaultLabels = defaults,
                onDismiss = {},
                onSave = {},
                modifier = Modifier.padding(16.dp),
            )
        }
    }
}
