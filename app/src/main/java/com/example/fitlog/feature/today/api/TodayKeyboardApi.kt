package com.example.fitlog.feature.today.api

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.example.fitlog.core.model.DiaryDate
import com.example.fitlog.core.model.ExerciseDefinition
import com.example.fitlog.core.model.ExerciseEntry
import com.example.fitlog.core.model.SetGroup
import com.example.fitlog.core.model.WeightMode
import com.example.fitlog.core.model.WeightUnit
import com.example.fitlog.core.ui.components.DiaryTransitionSource
import com.example.fitlog.feature.today.formatField as todayFormatField
import com.example.fitlog.feature.today.stepped as todayStepped
import com.example.fitlog.feature.today.withFieldBuffer as todayWithFieldBuffer
import com.example.fitlog.feature.today.withLoadMode as todayWithLoadMode

typealias EntryField = com.example.fitlog.feature.today.EntryField
typealias QuickKeyboardSpotlightModifiers = com.example.fitlog.feature.today.components.QuickKeyboardSpotlightModifiers

internal fun SetGroup.withLoadMode(
    mode: WeightMode,
    defaultUnit: WeightUnit = WeightUnit.KG,
): SetGroup = todayWithLoadMode(mode = mode, defaultUnit = defaultUnit)

internal fun SetGroup.withFieldBuffer(
    field: EntryField,
    buffer: String,
    defaultUnit: WeightUnit = WeightUnit.KG,
): SetGroup = todayWithFieldBuffer(field = field, buffer = buffer, defaultUnit = defaultUnit)

internal fun SetGroup.stepped(
    field: EntryField,
    direction: Int,
    defaultUnit: WeightUnit = WeightUnit.KG,
): SetGroup = todayStepped(field = field, direction = direction, defaultUnit = defaultUnit)

internal fun SetGroup.formatField(field: EntryField): String = todayFormatField(field)

@Composable
fun ExerciseDatabaseCard(
    exercises: List<ExerciseEntry>,
    activeExerciseId: String?,
    activeGroupIndex: Int,
    onSelectExercise: (String) -> Unit,
    onSelectGroup: (String, Int) -> Unit,
    onRemoveGroup: (String, Int) -> Unit,
    onDeleteExercise: (String) -> Unit,
    onAddExercise: () -> Unit,
    modifier: Modifier = Modifier,
    activeExerciseModifier: Modifier = Modifier,
    addButtonModifier: Modifier = Modifier,
    sharedTransitionDate: DiaryDate? = null,
    sharedTransitionSource: DiaryTransitionSource = DiaryTransitionSource.Home,
    swipeEnabled: Boolean = true,
    showAddRow: Boolean = true,
) {
    com.example.fitlog.feature.today.components.ExerciseDatabaseCard(
        exercises = exercises,
        activeExerciseId = activeExerciseId,
        activeGroupIndex = activeGroupIndex,
        onSelectExercise = onSelectExercise,
        onSelectGroup = onSelectGroup,
        onRemoveGroup = onRemoveGroup,
        onDeleteExercise = onDeleteExercise,
        onAddExercise = onAddExercise,
        modifier = modifier,
        activeExerciseModifier = activeExerciseModifier,
        addButtonModifier = addButtonModifier,
        sharedTransitionDate = sharedTransitionDate,
        sharedTransitionSource = sharedTransitionSource,
        swipeEnabled = swipeEnabled,
        showAddRow = showAddRow,
    )
}

@Composable
fun QuickKeyboard(
    activeExercise: ExerciseEntry,
    activeGroup: SetGroup,
    activeLoadMode: WeightMode,
    activeField: EntryField,
    fieldInputBuffer: String,
    isExercisePickerOpen: Boolean,
    suggestedExercises: List<ExerciseDefinition>,
    onSetExercisePickerOpen: (Boolean) -> Unit,
    onSelectExercise: (ExerciseDefinition) -> Unit,
    onSelectOtherExercises: () -> Unit,
    onSelectLoadMode: (WeightMode) -> Unit,
    onFocusField: (EntryField) -> Unit,
    onAddSetGroup: () -> Unit,
    onInputDigit: (Char) -> Unit,
    onInputDecimal: () -> Unit,
    onBackspace: () -> Unit,
    onClearField: () -> Unit,
    onStepField: (Int) -> Unit,
    onFinish: () -> Unit,
    modifier: Modifier = Modifier,
    onDismiss: () -> Unit = onFinish,
    embedded: Boolean = false,
    spotlightModifiers: QuickKeyboardSpotlightModifiers = QuickKeyboardSpotlightModifiers(),
) {
    com.example.fitlog.feature.today.components.QuickKeyboard(
        activeExercise = activeExercise,
        activeGroup = activeGroup,
        activeLoadMode = activeLoadMode,
        activeField = activeField,
        fieldInputBuffer = fieldInputBuffer,
        isExercisePickerOpen = isExercisePickerOpen,
        suggestedExercises = suggestedExercises,
        onSetExercisePickerOpen = onSetExercisePickerOpen,
        onSelectExercise = onSelectExercise,
        onSelectOtherExercises = onSelectOtherExercises,
        onSelectLoadMode = onSelectLoadMode,
        onFocusField = onFocusField,
        onAddSetGroup = onAddSetGroup,
        onInputDigit = onInputDigit,
        onInputDecimal = onInputDecimal,
        onBackspace = onBackspace,
        onClearField = onClearField,
        onStepField = onStepField,
        onFinish = onFinish,
        modifier = modifier,
        onDismiss = onDismiss,
        embedded = embedded,
        spotlightModifiers = spotlightModifiers,
    )
}
