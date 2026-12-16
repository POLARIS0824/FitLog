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
import com.example.fitlog.core.model.TrainingFocus
import com.example.fitlog.core.model.TrainingTemplate
import com.example.fitlog.core.model.TrainingTemplateId
import com.example.fitlog.core.model.WeightMode
import com.example.fitlog.core.model.normalizeLookupKey
import java.time.LocalDate

enum class EntryField {
    WEIGHT,
    REPS,
    SETS,
}

@get:StringRes
val WeightMode.labelRes: Int
    get() = when (this) {
        WeightMode.TOTAL -> R.string.exercise_load_total
        WeightMode.PER_SIDE -> R.string.exercise_load_per_side
        WeightMode.BODYWEIGHT -> R.string.exercise_load_bodyweight
    }

@get:StringRes
val WeightMode.compactLabelRes: Int
    get() = when (this) {
        WeightMode.TOTAL -> R.string.exercise_load_total_short
        WeightMode.PER_SIDE -> R.string.exercise_load_per_side_short
        WeightMode.BODYWEIGHT -> R.string.exercise_load_bodyweight_short
    }

@Immutable
sealed interface TodayNavEvent {
    data object OpenTemplateManagement : TodayNavEvent

    @Immutable
    data class OpenTemplateEdit(val templateId: TrainingTemplateId) : TodayNavEvent
}

enum class DayBodyMode {
    RestDay,
    PickFocus,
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

    @Immutable
    data class MarkdownSource(
        val fileName: String,
        val content: String,
    ) : TodayOverlay

    @Immutable
    data class ConfirmReplaceExercises(
        val targetFocus: TrainingFocus,
        val currentCount: Int,
        val importCount: Int,
    ) : TodayOverlay

    @Immutable
    data class ConfirmSwitchToRestDay(
        val currentCount: Int,
    ) : TodayOverlay

    @Immutable
    data class ConfirmDeleteTodayRecord(
        val exerciseCount: Int,
        val hasNote: Boolean,
    ) : TodayOverlay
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
sealed interface TodayLoadState {
    data object Loading : TodayLoadState

    @Immutable
    data class Error(val error: TodayError) : TodayLoadState

    @Immutable
    data class Ready(
        val draft: DiaryDraft,
        val dayBodyMode: DayBodyMode,
    ) : TodayLoadState
}

@Immutable
data class TodayUiState(
    val isLoading: Boolean = true,
    val hasLoaded: Boolean = false,
    val vaultName: String = "",
    val draft: DiaryDraft = DiaryDraft(date = DiaryDate(LocalDate.now().toString())),
    val catalog: List<ExerciseDefinition> = emptyList(),
    val templates: List<TrainingTemplate> = emptyList(),
    val quickEditor: QuickEditorState = QuickEditorState.Hidden,
    val overlay: TodayOverlay = TodayOverlay.None,
    val pendingDeletion: PendingExerciseDeletion? = null,
    val error: TodayError? = null,
    val hasExternalConflict: Boolean = false,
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
            overlay is TodayOverlay.None &&
            activeExercise != null &&
            activeGroup != null

    val dayBodyMode: DayBodyMode
        get() = when {
            draft.isRestDay -> DayBodyMode.RestDay
            draft.exercises.isNotEmpty() -> DayBodyMode.Exercises
            draft.focus == null -> DayBodyMode.PickFocus
            else -> DayBodyMode.EmptyWorkout
        }

    val loadState: TodayLoadState
        get() = when {
            isLoading -> TodayLoadState.Loading
            !hasLoaded && error != null -> TodayLoadState.Error(error)
            else -> TodayLoadState.Ready(
                draft = draft,
                dayBodyMode = dayBodyMode,
            )
        }

    val activeLoadMode: WeightMode
        get() = activeGroup?.let { WeightMode.fromLoad(it.load) } ?: WeightMode.TOTAL

    private fun findTemplateByTag(tag: String): TrainingTemplate? {
        val key = normalizeLookupKey(tag)
        if (key.isEmpty()) return null
        return templates.firstOrNull { normalizeLookupKey(it.name) == key }
            ?: templates.firstOrNull { template ->
                template.aliases.any { normalizeLookupKey(it) == key }
            }
    }

    val activeTemplate: TrainingTemplate?
        get() {
            val tag = draft.focus?.tag?.takeIf { it.isNotBlank() && !draft.isRestDay } ?: return null
            return findTemplateByTag(tag)
        }

    fun exercisesForFocus(focus: TrainingFocus?): List<ExerciseDefinition> {
        val tag = focus?.tag?.takeIf { it.isNotBlank() && !focus.isRestDay } ?: return emptyList()
        val template = findTemplateByTag(tag) ?: return emptyList()
        val byId = catalog.associateBy { it.id }
        return template.exerciseIds.mapNotNull { byId[it] }
    }

    val suggestedExercises: List<ExerciseDefinition>
        get() = exercisesForFocus(draft.focus)
}
