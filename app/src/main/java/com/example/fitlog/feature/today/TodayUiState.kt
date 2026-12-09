package com.example.fitlog.feature.today

import androidx.annotation.StringRes
import com.example.fitlog.R
import com.example.fitlog.core.model.DiaryDate
import com.example.fitlog.core.model.DiaryDraft
import com.example.fitlog.core.model.ExerciseDefinition
import com.example.fitlog.core.model.ExerciseEntry
import com.example.fitlog.core.model.ExerciseId
import com.example.fitlog.core.model.TrainingFocus
import com.example.fitlog.core.model.WeightBasis
import java.time.LocalDate

enum class TodayMode {
    FOCUS_PICKER,
    EDITING,
    READING,
}

data class QuickEntryActions(
    val onTogglePicker: () -> Unit = {},
    val onSelectExercise: (ExerciseDefinition) -> Unit = {},
    val onApplyLast: () -> Unit = {},
    val onSearchQueryChange: (String) -> Unit = {},
    val onQuickCreateExercise: (String) -> Unit = {},
    val onSetBasis: (WeightBasis) -> Unit = {},
    val onSelectGroup: (Int) -> Unit = {},
    val onAddGroup: () -> Unit = {},
    val onRemoveGroup: (Int) -> Unit = {},
    val onFocusField: (EntryField) -> Unit = {},
    val onDigit: (Char) -> Unit = {},
    val onDecimal: () -> Unit = {},
    val onBackspace: () -> Unit = {},
    val onStep: (Int) -> Unit = {},
    val onCommit: () -> Unit = {},
    val onRemoveEditing: () -> Unit = {},
    val onCollapse: () -> Unit = {},
)

data class TodayUiState(
    val draft: DiaryDraft = DiaryDraft(date = DiaryDate(LocalDate.now().toString())),
    val mode: TodayMode = TodayMode.FOCUS_PICKER,
    val catalog: List<ExerciseDefinition> = emptyList(),
    val recentByExerciseId: Map<ExerciseId, ExerciseEntry> = emptyMap(),
    val noteInput: String = "",
    val vaultName: String = "",
    val isLoading: Boolean = true,
    val isSaving: Boolean = false,
    val ownsTodayFile: Boolean = false,
    val hasExistingDiaryOnDisk: Boolean = false,
    val savedFileName: String? = null,
    val errorMessage: String? = null,
    val quickEntry: QuickEntryState? = null,
)

@StringRes
internal fun TrainingFocus.titleRes(): Int = when (this) {
    TrainingFocus.CHEST_TRICEPS -> R.string.focus_chest_triceps
    TrainingFocus.BACK_BICEPS -> R.string.focus_back_biceps
    TrainingFocus.LEGS_SHOULDERS -> R.string.focus_legs_shoulders
    TrainingFocus.FULL_BODY -> R.string.focus_full_body
    TrainingFocus.CARDIO -> R.string.focus_cardio
    TrainingFocus.REST -> R.string.focus_rest
    TrainingFocus.NOTE_ONLY -> R.string.focus_note_only
}

@StringRes
internal fun TrainingFocus.subtitleRes(): Int = when (this) {
    TrainingFocus.CHEST_TRICEPS -> R.string.focus_chest_triceps_sub
    TrainingFocus.BACK_BICEPS -> R.string.focus_back_biceps_sub
    TrainingFocus.LEGS_SHOULDERS -> R.string.focus_legs_shoulders_sub
    TrainingFocus.FULL_BODY -> R.string.focus_full_body_sub
    TrainingFocus.CARDIO -> R.string.focus_cardio_sub
    TrainingFocus.REST -> R.string.focus_rest_sub
    TrainingFocus.NOTE_ONLY -> R.string.focus_note_only_sub
}

internal fun TrainingFocus.supportsExercises(): Boolean =
    this != TrainingFocus.REST && this != TrainingFocus.NOTE_ONLY

@StringRes
internal fun WeightBasis.labelRes(): Int = when (this) {
    WeightBasis.BODYWEIGHT -> R.string.exercise_load_bodyweight
    WeightBasis.TOTAL -> R.string.exercise_load_total
    WeightBasis.PER_SIDE -> R.string.exercise_load_per_side
    WeightBasis.ADDED -> R.string.exercise_load_added
    WeightBasis.ASSISTED -> R.string.exercise_load_assisted
}
