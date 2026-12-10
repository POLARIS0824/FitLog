package com.example.fitlog.feature.today

import androidx.compose.runtime.Immutable
import com.example.fitlog.core.model.DiaryDate
import com.example.fitlog.core.model.DiaryDraft
import com.example.fitlog.core.model.ExerciseDefinition
import com.example.fitlog.core.model.ExerciseEntry
import com.example.fitlog.core.model.Load
import com.example.fitlog.core.model.SetGroup
import com.example.fitlog.core.model.WeightBasis
import com.example.fitlog.core.vault.TodayPreferencesStore
import java.time.LocalDate

enum class EntryField {
    WEIGHT,
    REPS,
    SETS,
}

enum class LoadMode(val label: String) {
    TOTAL("总重"),
    PER_SIDE("单边"),
    BODYWEIGHT("自重"),
    ;

    fun toWeightBasis(): WeightBasis = when (this) {
        TOTAL -> WeightBasis.TOTAL
        PER_SIDE -> WeightBasis.PER_SIDE
        BODYWEIGHT -> WeightBasis.BODYWEIGHT
    }

    companion object {
        fun fromLoad(load: Load): LoadMode = when (load) {
            Load.Bodyweight -> BODYWEIGHT
            is Load.Weighted -> when (load.basis) {
                WeightBasis.TOTAL -> TOTAL
                WeightBasis.PER_SIDE -> PER_SIDE
                WeightBasis.BODYWEIGHT, WeightBasis.ADDED, WeightBasis.ASSISTED -> BODYWEIGHT
            }
        }

        fun fromBasis(basis: WeightBasis): LoadMode = when (basis) {
            WeightBasis.TOTAL -> TOTAL
            WeightBasis.PER_SIDE -> PER_SIDE
            WeightBasis.BODYWEIGHT, WeightBasis.ADDED, WeightBasis.ASSISTED -> BODYWEIGHT
        }
    }
}

@Immutable
data class PendingExerciseDeletion(
    val entry: ExerciseEntry,
    val originalIndex: Int,
)

@Immutable
data class TodayUiState(
    val isLoading: Boolean = true,
    val vaultName: String = "",
    val draft: DiaryDraft = DiaryDraft(date = DiaryDate(LocalDate.now().toString())),
    val catalog: List<ExerciseDefinition> = emptyList(),
    val isMoodBarEnabled: Boolean = true,
    val persistentMoodLabels: List<String> = TodayPreferencesStore.DEFAULT_MOOD_LABELS,
    val activeExerciseId: String? = null,
    val activeGroupIndex: Int = 0,
    val activeField: EntryField = EntryField.WEIGHT,
    val fieldInputBuffer: String = "",
    val isFieldFresh: Boolean = true,
    val isExercisePickerOpen: Boolean = false,
    val isFocusPickerOpen: Boolean = false,
    val isCustomExerciseDialogOpen: Boolean = false,
    val isCustomMoodDialogOpen: Boolean = false,
    val pendingDeletion: PendingExerciseDeletion? = null,
    val errorMessage: String? = null,
) {
    val activeExercise: ExerciseEntry?
        get() = activeExerciseId?.let { id -> draft.exercises.firstOrNull { it.localId == id } }

    val activeGroup: SetGroup?
        get() = activeExercise?.groups?.getOrNull(activeGroupIndex)

    val isKeyboardVisible: Boolean
        get() = !draft.isRestDay && activeExercise != null && activeGroup != null

    val isEmptyWorkoutDay: Boolean
        get() = !draft.isRestDay && draft.exercises.isEmpty()

    val activeLoadMode: LoadMode
        get() = activeGroup?.let { LoadMode.fromLoad(it.load) } ?: LoadMode.TOTAL

    val suggestedExercises: List<ExerciseDefinition>
        get() {
            if (catalog.isEmpty()) return emptyList()
            val focusTag = draft.focus?.tag?.takeIf { it.isNotBlank() && !draft.isRestDay }
            val matched = if (focusTag != null) {
                catalog.filter { focusTag in it.focusTags }
            } else {
                emptyList()
            }
            return if (matched.size >= 5) {
                matched.take(5)
            } else {
                val ids = matched.mapTo(HashSet()) { it.id }
                (matched + catalog.filterNot { it.id in ids }).take(5)
            }
        }
}
