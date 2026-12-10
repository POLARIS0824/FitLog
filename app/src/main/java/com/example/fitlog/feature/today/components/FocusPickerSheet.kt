package com.example.fitlog.feature.today.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.ToggleButtonShapes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.fitlog.R
import com.example.fitlog.core.model.TrainingFocus
import com.example.fitlog.core.model.TrainingFocusPreset
import com.example.fitlog.core.ui.components.pageMargin
import com.example.fitlog.core.ui.theme.FitLogTheme
import com.example.fitlog.core.ui.theme.FitLogTokens

private val FocusSheetShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FocusPickerSheet(
    currentFocus: TrainingFocus?,
    onSelectPreset: (TrainingFocusPreset) -> Unit,
    onSubmitCustomFocus: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val customFocusState = rememberTextFieldState(
        initialText = (currentFocus as? TrainingFocus.Custom)?.label.orEmpty(),
    )

    LaunchedEffect(currentFocus) {
        val expected = (currentFocus as? TrainingFocus.Custom)?.label.orEmpty()
        if (customFocusState.text.toString() != expected) {
            customFocusState.setTextAndPlaceCursorAtEnd(expected)
        }
    }

    fun submitCustom() {
        val trimmed = customFocusState.text.toString().trim()
        if (trimmed.isNotEmpty()) {
            onSubmitCustomFocus(trimmed)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        shape = FocusSheetShape,
        containerColor = FitLogTokens.colors.noteCanvas,
        dragHandle = { BottomSheetDefaults.DragHandle() },
    ) {
        FocusPickerSheetContent(
            currentFocus = currentFocus,
            customFocusState = customFocusState,
            onSelectPreset = onSelectPreset,
            onSubmitCustom = ::submitCustom,
            onDismiss = onDismiss,
        )
    }
}

@Composable
private fun FocusPickerSheetContent(
    currentFocus: TrainingFocus?,
    customFocusState: androidx.compose.foundation.text.input.TextFieldState,
    onSelectPreset: (TrainingFocusPreset) -> Unit,
    onSubmitCustom: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme

    Column(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .imePadding()
            .padding(horizontal = pageMargin())
            .padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "今天练什么",
                style = MaterialTheme.typography.titleMedium,
                color = scheme.onSurface,
            )
            IconButton(
                onClick = onDismiss,
                shapes = IconButtonDefaults.shapes(),
            ) {
                Icon(
                    painter = painterResource(R.drawable.close_24px),
                    contentDescription = "关闭",
                    tint = scheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            TrainingFocusPreset.entries.chunked(2).forEach { rowPresets ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Max),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    rowPresets.forEach { preset ->
                        val isSelected =
                            currentFocus is TrainingFocus.Preset && currentFocus.preset == preset
                        FocusPresetCard(
                            preset = preset,
                            selected = isSelected,
                            onClick = { onSelectPreset(preset) },
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                        )
                    }
                }
            }
        }

        Surface(
            shape = CircleShape,
            color = FitLogTokens.colors.card,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    painter = painterResource(R.drawable.edit_24px),
                    contentDescription = null,
                    tint = scheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
                BasicTextField(
                    state = customFocusState,
                    lineLimits = TextFieldLineLimits.SingleLine,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                        color = scheme.onSurface,
                    ),
                    cursorBrush = SolidColor(scheme.primary),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    onKeyboardAction = { onSubmitCustom() },
                    modifier = Modifier.weight(1f),
                    decorator = { innerTextField ->
                        Box(contentAlignment = Alignment.CenterStart) {
                            if (customFocusState.text.isEmpty()) {
                                Text(
                                    text = "自定义今日训练主题…",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = scheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            innerTextField()
                        }
                    },
                )
                AnimatedVisibility(
                    visible = customFocusState.text.isNotBlank(),
                    enter = scaleIn(motion.fastSpatialSpec()) + fadeIn(motion.fastEffectsSpec()),
                    exit = scaleOut(motion.fastSpatialSpec()) + fadeOut(motion.fastEffectsSpec()),
                ) {
                    FilledIconButton(
                        onClick = onSubmitCustom,
                        shapes = IconButtonDefaults.shapes(),
                        modifier = Modifier.size(36.dp),
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = scheme.primary,
                            contentColor = scheme.onPrimary,
                        ),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.check_24px),
                            contentDescription = "确认自定义主题",
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FocusPresetCard(
    preset: TrainingFocusPreset,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val titleColor = if (selected) scheme.onTertiaryContainer else scheme.onSurface
    val subtitleColor = if (selected) scheme.onTertiaryContainer else scheme.onSurfaceVariant

    ToggleButton(
        checked = selected,
        onCheckedChange = { onClick() },
        shapes = ToggleButtonShapes(
            shape = MaterialTheme.shapes.large,
            pressedShape = MaterialTheme.shapes.medium,
            checkedShape = MaterialTheme.shapes.extraLarge,
        ),
        colors = ToggleButtonDefaults.colors(
            containerColor = FitLogTokens.colors.card,
            contentColor = scheme.onSurface,
            checkedContainerColor = scheme.tertiaryContainer,
            checkedContentColor = scheme.onTertiaryContainer,
        ),
        contentPadding = PaddingValues(14.dp),
        modifier = modifier.semantics {
            role = Role.RadioButton
        },
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = preset.displayName,
                    style = MaterialTheme.typography.titleMedium,
                    color = titleColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                AnimatedVisibility(
                    visible = selected,
                    enter = scaleIn(motion.fastSpatialSpec()) + fadeIn(motion.fastEffectsSpec()),
                    exit = scaleOut(motion.fastSpatialSpec()) + fadeOut(motion.fastEffectsSpec()),
                ) {
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .background(
                                color = scheme.tertiary,
                                shape = CircleShape,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.check_24px),
                            contentDescription = null,
                            tint = scheme.onTertiary,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
            Text(
                text = preset.subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = subtitleColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Preview(name = "训练主题选择面板", showBackground = true)
@Composable
private fun FocusPickerSheetPreview() {
    FitLogTheme(dynamicColor = false) {
        Surface(
            shape = FocusSheetShape,
            color = FitLogTokens.colors.noteCanvas,
        ) {
            FocusPickerSheetContent(
                currentFocus = TrainingFocus.CHEST_TRICEPS,
                customFocusState = rememberTextFieldState(),
                onSelectPreset = {},
                onSubmitCustom = {},
                onDismiss = {},
                modifier = Modifier.padding(top = 16.dp),
            )
        }
    }
}
