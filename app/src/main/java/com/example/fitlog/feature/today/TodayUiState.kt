package com.example.fitlog.feature.today

import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.dp
import com.example.fitlog.R
import com.example.fitlog.core.model.DiaryDate
import com.example.fitlog.core.model.DiaryDraft
import com.example.fitlog.core.model.ExerciseDefinition
import com.example.fitlog.core.model.ExerciseEntry
import com.example.fitlog.core.model.Load
import com.example.fitlog.core.model.SetGroup
import com.example.fitlog.core.model.WeightBasis
import java.time.LocalDate

enum class EntryField {
    WEIGHT,
    REPS,
    SETS,
}

enum class LoadMode(
    @param:StringRes val labelRes: Int,
    @param:StringRes val compactLabelRes: Int,
) {
    TOTAL(R.string.exercise_load_total, R.string.exercise_load_total_short),
    PER_SIDE(R.string.exercise_load_per_side, R.string.exercise_load_per_side_short),
    BODYWEIGHT(R.string.exercise_load_bodyweight, R.string.exercise_load_bodyweight_short),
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

enum class DayBodyMode {
    RestDay,
    EmptyWorkout,
    Exercises,
}

@Immutable
sealed interface TodayInputSource {
    data object None : TodayInputSource
    data object QuickKeyboard : TodayInputSource
    data object SystemIme : TodayInputSource
}

enum class ScrollIntoViewTarget {
    None,
    ActiveExercise,
    AddExerciseButton,
    DailyNoteCard,
}

internal val KeyboardClearanceDp = 12.dp

internal fun resolveInputSource(
    isNoteFocused: Boolean,
    isImeVisible: Boolean,
    isKeyboardVisible: Boolean,
): TodayInputSource = when {
    isNoteFocused || isImeVisible -> TodayInputSource.SystemIme
    isKeyboardVisible -> TodayInputSource.QuickKeyboard
    else -> TodayInputSource.None
}

internal fun resolveScrollIntoViewTarget(
    inputSource: TodayInputSource,
    exercises: List<ExerciseEntry>,
    activeExerciseId: String?,
): ScrollIntoViewTarget = when (inputSource) {
    TodayInputSource.None -> ScrollIntoViewTarget.None
    TodayInputSource.SystemIme -> ScrollIntoViewTarget.DailyNoteCard
    TodayInputSource.QuickKeyboard -> {
        val activeIndex = activeExerciseId?.let { id ->
            exercises.indexOfFirst { it.localId == id }
        } ?: -1
        when {
            activeIndex < 0 -> ScrollIntoViewTarget.None
            activeIndex == exercises.lastIndex -> ScrollIntoViewTarget.AddExerciseButton
            else -> ScrollIntoViewTarget.ActiveExercise
        }
    }
}

internal fun computeBringIntoViewRect(
    widthPx: Int,
    heightPx: Int,
    extraBottomPx: Float,
): Rect? {
    if (widthPx <= 0 || heightPx <= 0) return null
    return Rect(
        left = 0f,
        top = 0f,
        right = widthPx.toFloat(),
        bottom = heightPx.toFloat() + extraBottomPx,
    )
}

@Immutable
sealed interface FieldInput {
    val text: String

    @Immutable
    data class Pristine(override val text: String) : FieldInput

    @Immutable
    data class Editing(override val text: String) : FieldInput
}

@Immutable
sealed interface QuickEditorState {
    data object Hidden : QuickEditorState

    @Immutable
    data class Active(
        val exerciseId: String,
        val groupIndex: Int,
        val field: EntryField = EntryField.WEIGHT,
        val input: FieldInput = FieldInput.Pristine(""),
        val isExercisePickerOpen: Boolean = false,
    ) : QuickEditorState
}

@Immutable
sealed interface TodayOverlay {
    data object None : TodayOverlay
    data object FocusPicker : TodayOverlay
    data object CustomExercise : TodayOverlay
    data object CustomMood : TodayOverlay
}

@Immutable
sealed interface TodayError {
    data object Generic : TodayError

    @Immutable
    data class Message(val text: String) : TodayError

    companion object {
        fun fromThrowable(error: Throwable): TodayError {
            val text = error.message?.trim().orEmpty()
            return if (text.isNotEmpty()) Message(text) else Generic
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
    val persistentMoodLabels: List<String> = emptyList(),
    val quickEditor: QuickEditorState = QuickEditorState.Hidden,
    val overlay: TodayOverlay = TodayOverlay.None,
    val pendingDeletion: PendingExerciseDeletion? = null,
    val error: TodayError? = null,
) {
    val activeEditor: QuickEditorState.Active?
        get() = quickEditor as? QuickEditorState.Active

    val activeExercise: ExerciseEntry?
        get() = activeEditor?.let { editor ->
            draft.exercises.firstOrNull { it.localId == editor.exerciseId }
        }

    val activeGroup: SetGroup?
        get() = activeEditor?.let { editor ->
            activeExercise?.groups?.getOrNull(editor.groupIndex)
        }

    val isKeyboardVisible: Boolean
        get() = !draft.isRestDay &&
            overlay !is TodayOverlay.CustomExercise &&
            activeExercise != null &&
            activeGroup != null

    val dayBodyMode: DayBodyMode
        get() = when {
            draft.isRestDay -> DayBodyMode.RestDay
            draft.exercises.isEmpty() -> DayBodyMode.EmptyWorkout
            else -> DayBodyMode.Exercises
        }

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
