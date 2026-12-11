package com.example.fitlog.feature.today.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.ToggleButtonShapes
import androidx.compose.material3.ToggleButtonSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.fitlog.R
import com.example.fitlog.core.model.ExerciseDefinition
import com.example.fitlog.core.model.ExerciseEntry
import com.example.fitlog.core.model.ExerciseId
import com.example.fitlog.core.model.Load
import com.example.fitlog.core.model.RepsSpec
import com.example.fitlog.core.model.SetGroup
import com.example.fitlog.core.model.WeightBasis
import com.example.fitlog.core.model.WeightUnit
import com.example.fitlog.core.ui.theme.FitLogTheme
import com.example.fitlog.core.ui.theme.FitLogTokens
import com.example.fitlog.core.ui.theme.TABULAR_FIGURES
import com.example.fitlog.feature.today.EntryField
import com.example.fitlog.feature.today.LoadMode
import com.example.fitlog.feature.today.formatField

private val TopShadowHeight = 16.dp

@Composable
fun QuickKeyboard(
    activeExercise: ExerciseEntry,
    activeGroup: SetGroup,
    activeLoadMode: LoadMode,
    activeField: EntryField,
    fieldInputBuffer: String,
    isExercisePickerOpen: Boolean,
    suggestedExercises: List<ExerciseDefinition>,
    onSetExercisePickerOpen: (Boolean) -> Unit,
    onSelectExercise: (ExerciseDefinition) -> Unit,
    onOpenCustomExerciseDialog: () -> Unit,
    onSelectLoadMode: (LoadMode) -> Unit,
    onFocusField: (EntryField) -> Unit,
    onAddSetGroup: () -> Unit,
    onInputDigit: (Char) -> Unit,
    onInputDecimal: () -> Unit,
    onBackspace: () -> Unit,
    onClearField: () -> Unit,
    onStepField: (Int) -> Unit,
    onFinish: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val isDark = scheme.surface.luminance() < 0.5f
    val dockColor = FitLogTokens.colors.page
    val toolbarContainerColor = if (isDark) scheme.surfaceContainerHigh else scheme.surfaceContainerLowest
    val topShadowAlpha = if (isDark) 0.38f else 0.14f
    val surfaceInteractionSource = remember { MutableInteractionSource() }
    Surface(
        shape = RectangleShape,
        color = dockColor,
        modifier = modifier
            .fillMaxWidth()
            .topUpwardShadow(
                height = TopShadowHeight,
                color = Color.Black,
                peakAlpha = topShadowAlpha,
            )
            .clickable(
                interactionSource = surfaceInteractionSource,
                indication = null,
            ) {},
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 20.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ExercisePickerPill(
                    activeExercise = activeExercise,
                    isPickerOpen = isExercisePickerOpen,
                    suggestedExercises = suggestedExercises,
                    onSetPickerOpen = onSetExercisePickerOpen,
                    onSelectExercise = onSelectExercise,
                    onOpenCustomExerciseDialog = onOpenCustomExerciseDialog,
                    modifier = Modifier.weight(1f, fill = false),
                )

                Spacer(modifier = Modifier.width(12.dp))

                LoadModeToggleGroup(
                    selectedMode = activeLoadMode,
                    onSelectMode = onSelectLoadMode,
                    compact = true,
                    containerColor = toolbarContainerColor,
                    checkedContainerColor = scheme.primaryContainer,
                    checkedContentColor = scheme.onPrimaryContainer,
                    buttonHeight = 36.dp,
                    modifier = Modifier.width(192.dp),
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            ActiveGroupEditorBar(
                activeGroup = activeGroup,
                activeLoadMode = activeLoadMode,
                activeField = activeField,
                fieldInputBuffer = fieldInputBuffer,
                onFocusField = onFocusField,
                onAddSetGroup = onAddSetGroup,
            )

            Spacer(modifier = Modifier.height(12.dp))

            NumericKeypad(
                activeField = activeField,
                onInputDigit = onInputDigit,
                onInputDecimal = onInputDecimal,
                onBackspace = onBackspace,
                onClearField = onClearField,
                onStepField = onStepField,
                onFinish = onFinish,
            )
        }
    }
}

@Composable
internal fun LoadModeToggleGroup(
    selectedMode: LoadMode,
    onSelectMode: (LoadMode) -> Unit,
    compact: Boolean,
    containerColor: Color,
    checkedContainerColor: Color,
    checkedContentColor: Color,
    buttonHeight: Dp,
    modifier: Modifier = Modifier,
    showSelectedIcon: Boolean = false,
) {
    val scheme = MaterialTheme.colorScheme
    val haptic = LocalHapticFeedback.current
    val modes = LoadMode.entries

    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        modes.forEachIndexed { index, mode ->
            val isSelected = mode == selectedMode
            val fullLabel = stringResource(mode.labelRes)
            ToggleButton(
                checked = isSelected,
                onCheckedChange = {
                    if (!isSelected) {
                        haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                    }
                    onSelectMode(mode)
                },
                buttonSize = if (compact) ToggleButtonSize.ExtraSmall else ToggleButtonSize.Small,
                shapes = when (index) {
                    0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                    modes.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                    else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                },
                colors = ToggleButtonDefaults.colors(
                    containerColor = containerColor,
                    contentColor = scheme.onSurfaceVariant,
                    checkedContainerColor = checkedContainerColor,
                    checkedContentColor = checkedContentColor,
                ),
                contentPadding = PaddingValues(horizontal = if (compact) 4.dp else 8.dp, vertical = 0.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(buttonHeight)
                    .semantics {
                        role = Role.RadioButton
                        if (compact) {
                            contentDescription = fullLabel
                        }
                    },
            ) {
                if (showSelectedIcon && isSelected) {
                    Icon(
                        painter = painterResource(R.drawable.check_24px),
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                }
                Text(
                    text = stringResource(if (compact) mode.compactLabelRes else mode.labelRes),
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
}

@Composable
private fun ActiveGroupEditorBar(
    activeGroup: SetGroup,
    activeLoadMode: LoadMode,
    activeField: EntryField,
    fieldInputBuffer: String,
    onFocusField: (EntryField) -> Unit,
    onAddSetGroup: () -> Unit,
) {
    val weightLabel = stringResource(
        if (activeLoadMode == LoadMode.BODYWEIGHT) {
            R.string.exercise_added_weight_label
        } else {
            R.string.exercise_weight_label
        },
    )
    val unitSuffix = stringResource(
        when ((activeGroup.load as? Load.Weighted)?.unit) {
            WeightUnit.LB -> R.string.exercise_unit_lb
            else -> R.string.exercise_unit_kg
        },
    )
    val rawWeightNumber = if (activeField == EntryField.WEIGHT && fieldInputBuffer.isNotEmpty()) {
        fieldInputBuffer
    } else {
        activeGroup.formatField(EntryField.WEIGHT)
    }
    val weightValueText = if (activeLoadMode == LoadMode.BODYWEIGHT) {
        val numeric = rawWeightNumber.toDoubleOrNull() ?: 0.0
        if (numeric > 0.0) {
            stringResource(R.string.exercise_field_added_weight_value, rawWeightNumber, unitSuffix)
        } else {
            stringResource(R.string.exercise_field_weight_value, rawWeightNumber, unitSuffix)
        }
    } else {
        stringResource(R.string.exercise_field_weight_value, rawWeightNumber, unitSuffix)
    }

    val repsNumber = if (activeField == EntryField.REPS && fieldInputBuffer.isNotEmpty()) {
        fieldInputBuffer
    } else {
        activeGroup.formatField(EntryField.REPS)
    }
    val setsNumber = if (activeField == EntryField.SETS && fieldInputBuffer.isNotEmpty()) {
        fieldInputBuffer
    } else {
        activeGroup.formatField(EntryField.SETS)
    }
    val addSetGroupDescription = stringResource(R.string.today_cd_add_set_group)

    val scheme = MaterialTheme.colorScheme
    val haptic = LocalHapticFeedback.current

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FieldEditorTile(
            label = weightLabel,
            value = weightValueText,
            isFocused = activeField == EntryField.WEIGHT,
            onClick = { onFocusField(EntryField.WEIGHT) },
            modifier = Modifier.weight(1f),
        )
        FieldEditorTile(
            label = stringResource(R.string.exercise_reps_label),
            value = stringResource(R.string.exercise_field_reps_value, repsNumber),
            isFocused = activeField == EntryField.REPS,
            onClick = { onFocusField(EntryField.REPS) },
            modifier = Modifier.weight(1f),
        )
        FieldEditorTile(
            label = stringResource(R.string.exercise_sets_label),
            value = stringResource(R.string.exercise_field_sets_value, setsNumber),
            isFocused = activeField == EntryField.SETS,
            onClick = { onFocusField(EntryField.SETS) },
            modifier = Modifier.weight(1f),
        )

        FilledTonalIconButton(
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                onAddSetGroup()
            },
            shapes = IconButtonDefaults.shapes(
                shape = MaterialTheme.shapes.medium,
                pressedShape = MaterialTheme.shapes.small,
            ),
            colors = IconButtonDefaults.filledTonalIconButtonColors(
                containerColor = scheme.secondaryContainer,
                contentColor = scheme.onSecondaryContainer,
            ),
            modifier = Modifier
                .width(44.dp)
                .fillMaxHeight()
                .semantics { contentDescription = addSetGroupDescription },
        ) {
            Icon(
                painter = painterResource(R.drawable.add_24px),
                contentDescription = null,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun FieldEditorTile(
    label: String,
    value: String,
    isFocused: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val haptic = LocalHapticFeedback.current
    val isDark = scheme.surface.luminance() < 0.5f
    val unfocusedContainerColor = if (isDark) scheme.surfaceContainer else scheme.surfaceContainerLowest
    ToggleButton(
        checked = isFocused,
        onCheckedChange = {
            if (!isFocused) {
                haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
            }
            onClick()
        },
        shapes = ToggleButtonShapes(
            shape = MaterialTheme.shapes.medium,
            pressedShape = MaterialTheme.shapes.small,
            checkedShape = MaterialTheme.shapes.medium,
        ),
        colors = ToggleButtonDefaults.colors(
            containerColor = unfocusedContainerColor,
            contentColor = scheme.onSurface,
            checkedContainerColor = scheme.primaryContainer,
            checkedContentColor = scheme.onPrimaryContainer,
        ),
        border = if (isFocused) {
            BorderStroke(1.dp, scheme.primary.copy(alpha = 0.30f))
        } else {
            null
        },
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
        modifier = modifier.semantics { role = Role.Tab },
    ) {
        val contentColor = LocalContentColor.current
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = if (isFocused) contentColor.copy(alpha = 0.85f) else scheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth(),
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = TABULAR_FIGURES),
                textAlign = TextAlign.Center,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

private fun Modifier.topUpwardShadow(
    height: Dp,
    color: Color,
    peakAlpha: Float,
): Modifier = drawWithCache {
    val shadowHeightPx = height.toPx()
    val brush = Brush.verticalGradient(
        0.0f to Color.Transparent,
        0.35f to color.copy(alpha = peakAlpha * 0.10f),
        0.65f to color.copy(alpha = peakAlpha * 0.32f),
        0.85f to color.copy(alpha = peakAlpha * 0.65f),
        1.0f to color.copy(alpha = peakAlpha),
        startY = -shadowHeightPx,
        endY = 0f,
    )
    val topLeft = Offset(0f, -shadowHeightPx)
    val rectSize = Size(size.width, shadowHeightPx)
    onDrawBehind {
        drawRect(
            brush = brush,
            topLeft = topLeft,
            size = rectSize,
        )
    }
}

@Preview(name = "快捷录入键盘（浅色）", showBackground = true)
@Composable
private fun QuickKeyboardPreview() {
    QuickKeyboardPreviewContent(darkTheme = false)
}

@Preview(name = "快捷录入键盘（深色）", showBackground = true)
@Composable
private fun QuickKeyboardDarkPreview() {
    QuickKeyboardPreviewContent(darkTheme = true)
}

@Composable
private fun QuickKeyboardPreviewContent(darkTheme: Boolean) {
    val activeGroup = SetGroup(
        load = Load.Weighted(22.5, WeightUnit.KG, WeightBasis.PER_SIDE),
        sets = 4,
        reps = RepsSpec.Uniform(10),
    )
    FitLogTheme(darkTheme = darkTheme, dynamicColor = false) {
        Surface(color = FitLogTokens.colors.page) {
            Box(modifier = Modifier.padding(top = 24.dp)) {
                QuickKeyboard(
                    activeExercise = ExerciseEntry(
                        localId = "ex-1",
                        exerciseId = ExerciseId("dumbbell_flat_bench_press"),
                        canonicalName = "哑铃平板卧推",
                        groups = listOf(activeGroup),
                    ),
                    activeGroup = activeGroup,
                    activeLoadMode = LoadMode.PER_SIDE,
                    activeField = EntryField.WEIGHT,
                    fieldInputBuffer = "22.5",
                    isExercisePickerOpen = false,
                    suggestedExercises = listOf(
                        ExerciseDefinition(
                            id = ExerciseId("dumbbell_flat_bench_press"),
                            canonicalName = "哑铃平板卧推",
                            defaultBasis = WeightBasis.PER_SIDE,
                        ),
                    ),
                    onSetExercisePickerOpen = {},
                    onSelectExercise = {},
                    onOpenCustomExerciseDialog = {},
                    onSelectLoadMode = {},
                    onFocusField = {},
                    onAddSetGroup = {},
                    onInputDigit = {},
                    onInputDecimal = {},
                    onBackspace = {},
                    onClearField = {},
                    onStepField = {},
                    onFinish = {},
                )
            }
        }
    }
}
