package com.example.fitlog.feature.template

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.res.stringResource
import com.example.fitlog.R
import com.example.fitlog.core.model.ExerciseDefinition
import com.example.fitlog.core.model.ExerciseId
import com.example.fitlog.core.model.MuscleGroup
import com.example.fitlog.core.model.NameValidationError
import com.example.fitlog.core.model.TemplateNameConstraints
import com.example.fitlog.core.model.TrainingTemplate
import com.example.fitlog.core.model.TrainingTemplateId
import com.example.fitlog.core.model.WeightMode
import com.example.fitlog.core.vault.DuplicateExerciseNameException
import com.example.fitlog.core.vault.DuplicateTemplateNameException
import com.example.fitlog.core.vault.ExerciseCatalogStore
import com.example.fitlog.core.vault.ExerciseInUseException
import com.example.fitlog.core.vault.InvalidExerciseNameException
import com.example.fitlog.core.vault.InvalidTemplateNameException
import com.example.fitlog.core.vault.LastTemplateDeletionException
import com.example.fitlog.core.vault.PresetExerciseDeletionException
import com.example.fitlog.core.vault.TemplateExerciseLimitExceededException
import com.example.fitlog.core.vault.TemplateLimitExceededException
import com.example.fitlog.core.vault.VaultUnmatchedReport

enum class TemplateManagementTab {
    TEMPLATES,
    EXERCISES,
}

@Immutable
sealed interface ExerciseLibraryFilter {
    data object All : ExerciseLibraryFilter
    data object Custom : ExerciseLibraryFilter
    data object Unused : ExerciseLibraryFilter

    @Immutable
    data class Muscle(val group: MuscleGroup) : ExerciseLibraryFilter

    @Immutable
    data class Template(val templateId: TrainingTemplateId) : ExerciseLibraryFilter
}

@get:StringRes
val TemplateManagementTab.labelRes: Int
    get() = when (this) {
        TemplateManagementTab.TEMPLATES -> R.string.template_tab_templates
        TemplateManagementTab.EXERCISES -> R.string.template_tab_exercises
    }

@get:StringRes
val WeightMode.templateLabelRes: Int
    get() = when (this) {
        WeightMode.TOTAL -> R.string.template_basis_total
        WeightMode.PER_SIDE -> R.string.template_basis_per_side
        WeightMode.BODYWEIGHT -> R.string.template_basis_bodyweight
    }

@get:StringRes
val WeightMode.shortLabelRes: Int
    get() = when (this) {
        WeightMode.TOTAL -> R.string.exercise_load_total_short
        WeightMode.PER_SIDE -> R.string.exercise_load_per_side_short
        WeightMode.BODYWEIGHT -> R.string.exercise_load_bodyweight_short
    }

@Immutable
sealed interface TemplateError {
    data object Generic : TemplateError

    @Immutable
    data class DuplicateName(val name: String) : TemplateError

    @Immutable
    data class Message(val text: String) : TemplateError

    data object BlankName : TemplateError

    @Immutable
    data class NameTooLong(val maxLength: Int) : TemplateError

    data object InvalidCharacters : TemplateError

    data object ReservedName : TemplateError

    @Immutable
    data class TemplateLimitReached(val maxCount: Int) : TemplateError

    @Immutable
    data class ExerciseLimitReached(val maxCount: Int) : TemplateError

    data object CannotDeleteLastTemplate : TemplateError

    @Immutable
    data class DuplicateExerciseName(val name: String) : TemplateError

    data object ExerciseInUse : TemplateError

    data object PresetExerciseCannotDelete : TemplateError

    companion object {
        fun fromValidationError(error: NameValidationError): TemplateError = when (error) {
            NameValidationError.Blank -> BlankName
            is NameValidationError.TooLong -> NameTooLong(error.maxLength)
            NameValidationError.InvalidCharacters -> InvalidCharacters
            NameValidationError.ReservedName -> ReservedName
            is NameValidationError.Duplicate -> DuplicateName(error.name)
        }

        fun fromThrowable(error: Throwable): TemplateError = when (error) {
            is DuplicateTemplateNameException -> DuplicateName(error.templateName)
            is DuplicateExerciseNameException -> DuplicateExerciseName(error.exerciseName)
            is ExerciseInUseException -> ExerciseInUse
            is PresetExerciseDeletionException -> PresetExerciseCannotDelete
            is InvalidTemplateNameException -> fromValidationError(error.error)
            is InvalidExerciseNameException -> fromValidationError(error.error)
            is TemplateLimitExceededException -> TemplateLimitReached(error.maxCount)
            is TemplateExerciseLimitExceededException -> ExerciseLimitReached(error.maxCount)
            is LastTemplateDeletionException -> CannotDeleteLastTemplate
            else -> {
                val text = error.message?.trim().orEmpty()
                if (text.isNotEmpty()) Message(text) else Generic
            }
        }
    }
}

@Composable
fun TemplateError.toLocalizedMessage(): String = when (this) {
    TemplateError.Generic -> stringResource(R.string.template_error_generic)
    is TemplateError.DuplicateName -> stringResource(R.string.template_error_duplicate_name, name)
    is TemplateError.DuplicateExerciseName -> stringResource(R.string.template_error_duplicate_exercise_name, name)
    TemplateError.ExerciseInUse -> stringResource(R.string.template_error_exercise_in_use)
    TemplateError.PresetExerciseCannotDelete -> stringResource(R.string.template_error_preset_exercise_cannot_delete)
    is TemplateError.Message -> text
    TemplateError.BlankName -> stringResource(R.string.template_error_blank_name)
    is TemplateError.NameTooLong -> stringResource(R.string.template_error_name_too_long, maxLength)
    TemplateError.InvalidCharacters -> stringResource(R.string.template_error_invalid_characters)
    TemplateError.ReservedName -> stringResource(R.string.template_error_reserved_name)
    is TemplateError.TemplateLimitReached -> stringResource(R.string.template_error_template_limit, maxCount)
    is TemplateError.ExerciseLimitReached -> stringResource(R.string.template_error_exercise_limit, maxCount)
    TemplateError.CannotDeleteLastTemplate -> stringResource(R.string.template_error_cannot_delete_last)
}

@Immutable
sealed interface TemplateListOverlay {
    data object None : TemplateListOverlay

    @Immutable
    data class CreateTemplate(
        val isSubmitting: Boolean = false,
        val error: TemplateError? = null,
    ) : TemplateListOverlay

    @Immutable
    data class CreateExercise(
        val isSubmitting: Boolean = false,
        val error: TemplateError? = null,
    ) : TemplateListOverlay

    @Immutable
    data class ExerciseDetail(
        val exerciseId: ExerciseId,
        val isSubmitting: Boolean = false,
        val error: TemplateError? = null,
    ) : TemplateListOverlay

    @Immutable
    data class ConfirmDeleteExercise(
        val exerciseId: ExerciseId,
        val exerciseName: String,
        val isSubmitting: Boolean = false,
    ) : TemplateListOverlay

    @Immutable
    data class ConfirmMergeExercise(
        val sourceId: ExerciseId,
        val sourceName: String,
        val targetId: ExerciseId,
        val targetName: String,
        val isSubmitting: Boolean = false,
    ) : TemplateListOverlay

    @Immutable
    data class UnmatchedInbox(
        val isSubmitting: Boolean = false,
        val error: TemplateError? = null,
    ) : TemplateListOverlay
}

@Immutable
sealed interface TemplateListNavEvent {
    @Immutable
    data class OpenTemplate(val templateId: TrainingTemplateId) : TemplateListNavEvent
}

@Immutable
sealed interface TemplateListLoadState {
    data object Loading : TemplateListLoadState

    @Immutable
    data class Ready(
        val templates: List<TrainingTemplate>,
        val exercises: List<ExerciseDefinition>,
    ) : TemplateListLoadState
}

@Immutable
data class TemplateListUiState(
    val isLoading: Boolean = true,
    val activeTab: TemplateManagementTab = TemplateManagementTab.TEMPLATES,
    val templates: List<TrainingTemplate> = emptyList(),
    val searchQuery: String = "",
    val filteredTemplates: List<TrainingTemplate> = emptyList(),
    val exercises: List<ExerciseDefinition> = emptyList(),
    val exerciseSearchQuery: String = "",
    val exerciseFilter: ExerciseLibraryFilter = ExerciseLibraryFilter.All,
    val filteredLibraryExercises: List<ExerciseDefinition> = emptyList(),
    val referencedExerciseIds: Set<ExerciseId> = emptySet(),
    val presetExerciseIds: Set<ExerciseId> = ExerciseCatalogStore.presetExerciseIds(),
    val protectedPresetNames: Map<ExerciseId, String> = ExerciseCatalogStore.protectedPresetNames(),
    val unmatchedReport: VaultUnmatchedReport? = null,
    val isScanningUnmatched: Boolean = false,
    val isReordering: Boolean = false,
    val overlay: TemplateListOverlay = TemplateListOverlay.None,
    val error: TemplateError? = null,
) {
    val canCreateTemplate: Boolean
        get() = templates.size < TemplateNameConstraints.MAX_TEMPLATES
}

val TemplateListUiState.loadState: TemplateListLoadState
    get() = if (isLoading) {
        TemplateListLoadState.Loading
    } else {
        TemplateListLoadState.Ready(
            templates = templates,
            exercises = exercises,
        )
    }

@Immutable
sealed interface TemplateListAction {
    data object Back : TemplateListAction
    data class SelectTab(val tab: TemplateManagementTab) : TemplateListAction
    data class OpenTemplate(val templateId: TrainingTemplateId) : TemplateListAction
    data object ToggleReordering : TemplateListAction
    data class MoveTemplate(val fromIndex: Int, val toIndex: Int) : TemplateListAction
    data object CommitReorder : TemplateListAction
    data object OpenCreateSheet : TemplateListAction
    data object DismissOverlay : TemplateListAction
    data class UpdateSearchQuery(val query: String) : TemplateListAction
    data class CreateTemplate(val name: String) : TemplateListAction
    data class ImportPresetTemplate(val presetId: TrainingTemplateId) : TemplateListAction
    data class UpdateExerciseSearchQuery(val query: String) : TemplateListAction
    data class SelectExerciseFilter(val filter: ExerciseLibraryFilter) : TemplateListAction
    data object OpenCreateExerciseSheet : TemplateListAction
    data class CreateExercise(val name: String) : TemplateListAction
    data class OpenExerciseDetail(val exerciseId: ExerciseId) : TemplateListAction
    data class RenameExercise(val exerciseId: ExerciseId, val name: String) : TemplateListAction
    data class ChangeExerciseBasis(val exerciseId: ExerciseId, val mode: WeightMode) : TemplateListAction
    data class ChangeExercisePrimaryMuscle(val exerciseId: ExerciseId, val muscle: MuscleGroup?) : TemplateListAction
    data class AddExerciseAlias(val exerciseId: ExerciseId, val alias: String) : TemplateListAction
    data class RemoveExerciseAlias(val exerciseId: ExerciseId, val alias: String) : TemplateListAction
    data class RequestMergeExercise(val sourceId: ExerciseId, val targetId: ExerciseId) : TemplateListAction
    data object ConfirmMergeExercise : TemplateListAction
    data class RequestDeleteExercise(val exerciseId: ExerciseId) : TemplateListAction
    data object ConfirmDeleteExercise : TemplateListAction
    data object ScanUnmatchedVaultItems : TemplateListAction
    data object OpenUnmatchedInbox : TemplateListAction
    data class BindUnmatchedExerciseAsAlias(val rawName: String, val targetExerciseId: ExerciseId) : TemplateListAction
    data class CreateExerciseFromUnmatched(val rawName: String) : TemplateListAction
    data class BindUnmatchedTagAsTemplateAlias(val rawTag: String, val targetTemplateId: TrainingTemplateId) : TemplateListAction
    data class CreateTemplateFromUnmatched(val rawTag: String) : TemplateListAction
    data object ClearOverlayError : TemplateListAction
    data object ClearError : TemplateListAction
}

@Immutable
sealed interface TemplateEditOverlay {
    data object None : TemplateEditOverlay

    @Immutable
    data class RenameTemplate(
        val isSubmitting: Boolean = false,
        val error: TemplateError? = null,
    ) : TemplateEditOverlay

    @Immutable
    data class ConfirmDeleteTemplate(
        val exerciseCount: Int,
        val isSubmitting: Boolean = false,
    ) : TemplateEditOverlay

    @Immutable
    data class AddExercise(
        val isSubmitting: Boolean = false,
        val error: TemplateError? = null,
    ) : TemplateEditOverlay
}

@Immutable
sealed interface TemplateEditLoadState {
    data object Loading : TemplateEditLoadState

    @Immutable
    data class Ready(
        val template: TrainingTemplate?,
        val exercises: List<ExerciseDefinition>,
    ) : TemplateEditLoadState
}

@Immutable
data class PendingTemplateExerciseDeletion(
    val exercise: ExerciseDefinition,
    val originalIndex: Int,
)

@Immutable
data class TemplateEditUiState(
    val isLoading: Boolean = true,
    val template: TrainingTemplate? = null,
    val totalTemplateCount: Int = 0,
    val exercises: List<ExerciseDefinition> = emptyList(),
    val availableExercises: List<ExerciseDefinition> = emptyList(),
    val searchQuery: String = "",
    val filteredExercises: List<ExerciseDefinition> = emptyList(),
    val isReordering: Boolean = false,
    val overlay: TemplateEditOverlay = TemplateEditOverlay.None,
    val pendingDeletion: PendingTemplateExerciseDeletion? = null,
    val error: TemplateError? = null,
    val isDeleted: Boolean = false,
) {
    val canDeleteTemplate: Boolean
        get() = totalTemplateCount > TemplateNameConstraints.MIN_TEMPLATES

    val canAddExercise: Boolean
        get() = exercises.size < TemplateNameConstraints.MAX_EXERCISES_PER_TEMPLATE
}

val TemplateEditUiState.loadState: TemplateEditLoadState
    get() = if (isLoading) {
        TemplateEditLoadState.Loading
    } else {
        TemplateEditLoadState.Ready(
            template = template,
            exercises = exercises,
        )
    }

@Immutable
sealed interface TemplateEditAction {
    data object Back : TemplateEditAction
    data object ToggleReordering : TemplateEditAction
    data class MoveExercise(val fromIndex: Int, val toIndex: Int) : TemplateEditAction
    data object CommitReorder : TemplateEditAction
    data object OpenRenameSheet : TemplateEditAction
    data object OpenAddExerciseSheet : TemplateEditAction
    data object DismissOverlay : TemplateEditAction
    data class UpdateSearchQuery(val query: String) : TemplateEditAction
    data class RenameTemplate(val name: String) : TemplateEditAction
    data object RequestDeleteTemplate : TemplateEditAction
    data object ConfirmDeleteTemplate : TemplateEditAction
    data object DeleteTemplate : TemplateEditAction
    data class RemoveExercise(val exerciseId: ExerciseId) : TemplateEditAction
    data object UndoRemoveExercise : TemplateEditAction
    data object DismissPendingDeletion : TemplateEditAction
    data class ChangeExerciseBasis(val exerciseId: ExerciseId, val mode: WeightMode) : TemplateEditAction
    data class AddExistingExercise(val exerciseId: ExerciseId) : TemplateEditAction
    data class CreateAndAddExercise(val name: String) : TemplateEditAction
    data object ClearError : TemplateEditAction
}
