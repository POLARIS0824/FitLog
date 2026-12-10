package com.example.fitlog.feature.today.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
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
import com.example.fitlog.feature.today.EntryField
import com.example.fitlog.feature.today.LoadMode
import com.example.fitlog.feature.today.formatField

private val KeyCornerRadius = 12.dp
private val FocusedFieldCornerRadius = 16.dp
private val EditorCardRadius = 20.dp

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

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(FitLogTokens.colors.page),
    ) {
        HorizontalDivider(color = scheme.outlineVariant)

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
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

                Spacer(modifier = Modifier.width(8.dp))

                LoadModeToggleGroup(
                    activeMode = activeLoadMode,
                    onSelectMode = onSelectLoadMode,
                )
            }

            ActiveGroupEditorBar(
                activeGroup = activeGroup,
                activeLoadMode = activeLoadMode,
                activeField = activeField,
                fieldInputBuffer = fieldInputBuffer,
                onFocusField = onFocusField,
                onAddSetGroup = onAddSetGroup,
            )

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
private fun LoadModeToggleGroup(
    activeMode: LoadMode,
    onSelectMode: (LoadMode) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val modes = LoadMode.entries

    Row(
        modifier = Modifier.width(192.dp),
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        modes.forEachIndexed { index, mode ->
            val isSelected = mode == activeMode
            ToggleButton(
                checked = isSelected,
                onCheckedChange = { onSelectMode(mode) },
                shapes = when (index) {
                    0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                    modes.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                    else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                },
                colors = ToggleButtonDefaults.colors(
                    containerColor = FitLogTokens.colors.card,
                    contentColor = scheme.onSurfaceVariant,
                    checkedContainerColor = scheme.primaryContainer,
                    checkedContentColor = scheme.onPrimaryContainer,
                ),
                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(36.dp)
                    .semantics { role = Role.RadioButton },
            ) {
                Text(
                    text = mode.label,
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
    val scheme = MaterialTheme.colorScheme
    val weightLabel = if (activeLoadMode == LoadMode.BODYWEIGHT) "附加负重" else "重量"
    val unitSuffix = when ((activeGroup.load as? Load.Weighted)?.unit) {
        WeightUnit.LB -> "lb"
        else -> "kg"
    }
    val rawWeightNumber = if (activeField == EntryField.WEIGHT && fieldInputBuffer.isNotEmpty()) {
        fieldInputBuffer
    } else {
        activeGroup.formatField(EntryField.WEIGHT)
    }
    val weightValueText = if (activeLoadMode == LoadMode.BODYWEIGHT) {
        val numeric = rawWeightNumber.toDoubleOrNull() ?: 0.0
        if (numeric > 0.0) "+$rawWeightNumber $unitSuffix" else "$rawWeightNumber $unitSuffix"
    } else {
        "$rawWeightNumber $unitSuffix"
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

    Surface(
        shape = RoundedCornerShape(EditorCardRadius),
        color = FitLogTokens.colors.noteCanvas,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
                .padding(6.dp),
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
                label = "次数",
                value = "$repsNumber 次",
                isFocused = activeField == EntryField.REPS,
                onClick = { onFocusField(EntryField.REPS) },
                modifier = Modifier.weight(1f),
            )
            FieldEditorTile(
                label = "组数",
                value = "$setsNumber 组",
                isFocused = activeField == EntryField.SETS,
                onClick = { onFocusField(EntryField.SETS) },
                modifier = Modifier.weight(1f),
            )

            FilledTonalIconButton(
                onClick = onAddSetGroup,
                shapes = IconButtonDefaults.shapes(),
                colors = IconButtonDefaults.filledTonalIconButtonColors(
                    containerColor = scheme.secondaryContainer,
                    contentColor = scheme.onSecondaryContainer,
                ),
                modifier = Modifier
                    .width(44.dp)
                    .fillMaxHeight()
                    .semantics { contentDescription = "保存当前组并新增下一组" },
            ) {
                Icon(
                    painter = painterResource(R.drawable.add_24px),
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                )
            }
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
    val motion = MaterialTheme.motionScheme

    val corner by animateDpAsState(
        targetValue = if (isFocused) FocusedFieldCornerRadius else KeyCornerRadius,
        animationSpec = motion.fastSpatialSpec(),
        label = "field_corner_$label",
    )
    val bg by animateColorAsState(
        targetValue = if (isFocused) {
            scheme.primaryContainer
        } else {
            FitLogTokens.colors.cardInset
        },
        animationSpec = motion.fastEffectsSpec(),
        label = "field_bg_$label",
    )
    val labelColor by animateColorAsState(
        targetValue = if (isFocused) {
            scheme.onPrimaryContainer
        } else {
            scheme.onSurfaceVariant
        },
        animationSpec = motion.fastEffectsSpec(),
        label = "field_label_$label",
    )
    val valueColor by animateColorAsState(
        targetValue = if (isFocused) {
            scheme.onPrimaryContainer
        } else {
            scheme.onSurface
        },
        animationSpec = motion.fastEffectsSpec(),
        label = "field_value_$label",
    )

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(corner))
            .background(bg)
            .semantics { selected = isFocused }
            .clickable(role = Role.Tab, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = labelColor,
            maxLines = 1,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            color = valueColor,
            maxLines = 1,
        )
    }
}

@Preview(name = "快捷录入键盘", showBackground = true)
@Composable
private fun QuickKeyboardPreview() {
    val activeGroup = SetGroup(
        load = Load.Weighted(22.5, WeightUnit.KG, WeightBasis.PER_SIDE),
        sets = 4,
        reps = RepsSpec.Uniform(10),
    )
    FitLogTheme(dynamicColor = false) {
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
