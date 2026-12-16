package com.example.fitlog.feature.today

import androidx.compose.runtime.Immutable
import com.example.fitlog.core.model.ExerciseDefinition
import com.example.fitlog.core.model.TrainingFocus
import com.example.fitlog.core.model.TrainingFocusPreset
import com.example.fitlog.core.model.WeightMode

@Immutable
sealed interface TodayAction {
    // Top bar / page
    data object Back : TodayAction
    data object ChangeVault : TodayAction
    data object SetRestDay : TodayAction
    data object CompleteEditing : TodayAction

    // Focus / overlay
    data object OpenFocusPicker : TodayAction
    data object OpenTemplateManagement : TodayAction
    data object OpenCurrentTemplateEdit : TodayAction
    data object OpenMarkdownSource : TodayAction
    data object RequestDeleteTodayRecord : TodayAction
    data object CloseOverlay : TodayAction
    data object ConfirmOverlayAction : TodayAction

    @Immutable
    data class SelectFocusPreset(val preset: TrainingFocusPreset) : TodayAction

    @Immutable
    data class SubmitCustomFocus(val label: String) : TodayAction

    @Immutable
    data class ApplyFocusWithImport(val focus: TrainingFocus) : TodayAction

    @Immutable
    data class ApplyFocusOnly(val focus: TrainingFocus) : TodayAction

    data object SwitchFromRestToTraining : TodayAction
    data object ClearRestDay : TodayAction

    // Exercises / sets
    data object AddExercise : TodayAction

    @Immutable
    data class SelectExercise(val localId: String) : TodayAction

    @Immutable
    data class SelectGroup(val localId: String, val groupIndex: Int) : TodayAction

    @Immutable
    data class RemoveGroup(val localId: String, val groupIndex: Int) : TodayAction

    @Immutable
    data class DeleteExercise(val localId: String) : TodayAction

    data object UndoDelete : TodayAction

    data object DismissPendingDeletion : TodayAction

    // Quick keypad
    @Immutable
    data class SetExercisePickerOpen(val open: Boolean) : TodayAction

    @Immutable
    data class ReplaceActiveExercise(val definition: ExerciseDefinition) : TodayAction

    @Immutable
    data class SelectLoadMode(val mode: WeightMode) : TodayAction

    @Immutable
    data class FocusField(val field: EntryField) : TodayAction

    data object AddSetGroup : TodayAction

    @Immutable
    data class InputDigit(val digit: Char) : TodayAction

    data object InputDecimal : TodayAction
    data object Backspace : TodayAction
    data object ClearField : TodayAction

    @Immutable
    data class StepField(val direction: Int) : TodayAction

    data object DismissKeyboard : TodayAction

    // Note / error
    @Immutable
    data class UpdateNote(val text: String) : TodayAction

    data object NoteFocusLost : TodayAction
    data object ClearNote : TodayAction
    data object ClearError : TodayAction
    data object RetryLoad : TodayAction
    data object ReloadExternalConflict : TodayAction
    data object ForceOverwriteConflict : TodayAction
}
