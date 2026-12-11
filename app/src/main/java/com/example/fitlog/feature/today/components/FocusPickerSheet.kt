package com.example.fitlog.feature.today.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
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
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.constrainWidth
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.offset
import com.example.fitlog.R
import com.example.fitlog.core.model.TrainingFocus
import com.example.fitlog.core.model.TrainingFocusPreset
import com.example.fitlog.core.ui.components.pageMargin
import com.example.fitlog.core.ui.theme.FitLogTheme
import com.example.fitlog.core.ui.theme.FitLogTokens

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

    SideEffect(currentFocus) {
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
        containerColor = FitLogTokens.colors.sheet,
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
    customFocusState: TextFieldState,
    onSelectPreset: (TrainingFocusPreset) -> Unit,
    onSubmitCustom: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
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
                text = stringResource(R.string.focus_question),
                style = MaterialTheme.typography.titleMediumEmphasized,
                color = scheme.onSurface,
                modifier = Modifier.semantics { heading() },
            )
            IconButton(
                onClick = onDismiss,
                shapes = IconButtonDefaults.shapes(),
                colors = IconButtonDefaults.iconButtonColors(
                    containerColor = scheme.surfaceContainerHighest,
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

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .selectableGroup(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            TrainingFocusPreset.entries.chunked(2).forEach { rowPresets ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Max),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    rowPresets.forEach { preset ->
                        val isSelected =
                            (currentFocus is TrainingFocus.Preset) && (currentFocus.preset == preset)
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

        CustomFocusInputBar(
            customFocusState = customFocusState,
            onSubmitCustom = onSubmitCustom,
        )
    }
}

@Composable
private fun CustomFocusInputBar(
    customFocusState: TextFieldState,
    onSubmitCustom: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val hasCustomInput by remember(customFocusState) {
        derivedStateOf { customFocusState.text.isNotBlank() }
    }
    val inputEndPaddingState = animateDpAsState(
        targetValue = if (hasCustomInput) 6.dp else 16.dp,
        animationSpec = motion.fastSpatialSpec(),
        label = "custom_focus_input_end_padding",
    )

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
                .heightIn(min = 48.dp)
                .padding(start = 16.dp)
                .layout { measurable, constraints ->
                    val endPx = inputEndPaddingState.value.roundToPx()
                    val placeable = measurable.measure(constraints.offset(horizontal = -endPx))
                    val width = constraints.constrainWidth(placeable.width + endPx)
                    val height = constraints.constrainHeight(placeable.height)
                    layout(width, height) {
                        placeable.placeRelative(0, 0)
                    }
                },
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
                                text = stringResource(R.string.focus_custom_hint),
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
                visible = hasCustomInput,
                enter = scaleIn(motion.fastSpatialSpec()) + fadeIn(motion.fastEffectsSpec()),
                exit = scaleOut(motion.fastSpatialSpec()) + fadeOut(motion.fastEffectsSpec()),
            ) {
                FilledIconButton(
                    onClick = onSubmitCustom,
                    shapes = IconButtonDefaults.shapes(),
                    modifier = Modifier.size(36.dp),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.check_24px),
                        contentDescription = stringResource(R.string.focus_cd_confirm_custom),
                        modifier = Modifier.size(18.dp),
                    )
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
    val titleColor by animateColorAsState(
        targetValue = if (selected) scheme.onTertiaryContainer else scheme.onSurface,
        animationSpec = motion.fastEffectsSpec(),
        label = "focus_card_title_color",
    )
    val subtitleColor by animateColorAsState(
        targetValue = if (selected) scheme.onTertiaryContainer else scheme.onSurfaceVariant,
        animationSpec = motion.fastEffectsSpec(),
        label = "focus_card_subtitle_color",
    )

    ToggleButton(
        checked = selected,
        onCheckedChange = { onClick() },
        shapes = ToggleButtonShapes(
            shape = MaterialTheme.shapes.largeIncreased,
            pressedShape = MaterialTheme.shapes.medium,
            checkedShape = MaterialTheme.shapes.largeIncreased,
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
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.Top),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(
                        when (preset) {
                            TrainingFocusPreset.CHEST_TRICEPS -> R.string.focus_chest_triceps
                            TrainingFocusPreset.BACK_BICEPS -> R.string.focus_back_biceps
                            TrainingFocusPreset.LEGS_CORE -> R.string.focus_legs_core
                            TrainingFocusPreset.SHOULDERS -> R.string.focus_shoulders
                            TrainingFocusPreset.FULL_BODY -> R.string.focus_full_body
                            TrainingFocusPreset.REST -> R.string.focus_rest
                        },
                    ),
                    style = MaterialTheme.typography.titleMediumEmphasized,
                    color = titleColor,
                    maxLines = 2,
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
                text = stringResource(
                    when (preset) {
                        TrainingFocusPreset.CHEST_TRICEPS -> R.string.focus_chest_triceps_sub
                        TrainingFocusPreset.BACK_BICEPS -> R.string.focus_back_biceps_sub
                        TrainingFocusPreset.LEGS_CORE -> R.string.focus_legs_core_sub
                        TrainingFocusPreset.SHOULDERS -> R.string.focus_shoulders_sub
                        TrainingFocusPreset.FULL_BODY -> R.string.focus_full_body_sub
                        TrainingFocusPreset.REST -> R.string.focus_rest_sub
                    },
                ),
                style = MaterialTheme.typography.labelSmall,
                color = subtitleColor,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Preview(name = "训练主题选择面板")
@Composable
private fun FocusPickerSheetPreview() {
    FitLogTheme(dynamicColor = false) {
        Surface(
            shape = BottomSheetDefaults.ExpandedShape,
            color = FitLogTokens.colors.sheet,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                BottomSheetDefaults.DragHandle()
                FocusPickerSheetContent(
                    currentFocus = TrainingFocus.CHEST_TRICEPS,
                    customFocusState = rememberTextFieldState(),
                    onSelectPreset = {},
                    onSubmitCustom = {},
                    onDismiss = {},
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Preview(name = "训练主题选择面板 - 深色")
@Composable
private fun FocusPickerSheetDarkPreview() {
    FitLogTheme(darkTheme = true, dynamicColor = false) {
        Surface(
            shape = BottomSheetDefaults.ExpandedShape,
            color = FitLogTokens.colors.sheet,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                BottomSheetDefaults.DragHandle()
                FocusPickerSheetContent(
                    currentFocus = TrainingFocus.Custom("手臂超级组"),
                    customFocusState = rememberTextFieldState(initialText = "手臂超级组"),
                    onSelectPreset = {},
                    onSubmitCustom = {},
                    onDismiss = {},
                )
            }
        }
    }
}
