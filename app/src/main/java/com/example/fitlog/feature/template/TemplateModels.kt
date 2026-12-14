package com.example.fitlog.feature.template

import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable
import com.example.fitlog.R
import com.example.fitlog.core.model.ExerciseDefinition
import com.example.fitlog.core.model.ExerciseId
import com.example.fitlog.core.model.TrainingTemplate
import com.example.fitlog.core.model.TrainingTemplateId
import com.example.fitlog.core.model.WeightMode
import com.example.fitlog.core.vault.DuplicateTemplateNameException

@get:StringRes
val WeightMode.templateLabelRes: Int
    get() = when (this) {
        WeightMode.TOTAL -> R.string.template_basis_total
        WeightMode.PER_SIDE -> R.string.template_basis_per_side
        WeightMode.BODYWEIGHT -> R.string.template_basis_bodyweight
    }

@Immutable
sealed interface TemplateError {
    data object Generic : TemplateError

    @Immutable
    data class DuplicateName(val name: String) : TemplateError

    @Immutable
    data class Message(val text: String) : TemplateError

    companion object {
        fun fromThrowable(error: Throwable): TemplateError = when (error) {
            is DuplicateTemplateNameException -> DuplicateName(error.templateName)
            else -> {
                val text = error.message?.trim().orEmpty()
                if (text.isNotEmpty()) Message(text) else Generic
            }
        }
    }
}

@Immutable
sealed interface TemplateListOverlay {
    data object None : TemplateListOverlay
    data object CreateTemplate : TemplateListOverlay
}

@Immutable
data class TemplateListUiState(
    val isLoading: Boolean = true,
    val templates: List<TrainingTemplate> = emptyList(),
    val searchQuery: String = "",
    val filteredTemplates: List<TrainingTemplate> = emptyList(),
    val isReordering: Boolean = false,
    val overlay: TemplateListOverlay = TemplateListOverlay.None,
    val error: TemplateError? = null,
)

@Immutable
sealed interface TemplateListAction {
    data object Back : TemplateListAction
    data class OpenTemplate(val templateId: TrainingTemplateId) : TemplateListAction
    data object ToggleReordering : TemplateListAction
    data class MoveTemplate(val fromIndex: Int, val toIndex: Int) : TemplateListAction
    data object CommitReorder : TemplateListAction
    data object OpenCreateSheet : TemplateListAction
    data object DismissOverlay : TemplateListAction
    data class UpdateSearchQuery(val query: String) : TemplateListAction
    data class CreateTemplate(val name: String) : TemplateListAction
    data object ClearError : TemplateListAction
}

@Immutable
sealed interface TemplateEditOverlay {
    data object None : TemplateEditOverlay
    data object RenameTemplate : TemplateEditOverlay
    data object AddExercise : TemplateEditOverlay
}

@Immutable
data class TemplateEditUiState(
    val isLoading: Boolean = true,
    val template: TrainingTemplate? = null,
    val exercises: List<ExerciseDefinition> = emptyList(),
    val availableExercises: List<ExerciseDefinition> = emptyList(),
    val searchQuery: String = "",
    val filteredExercises: List<ExerciseDefinition> = emptyList(),
    val isReordering: Boolean = false,
    val overlay: TemplateEditOverlay = TemplateEditOverlay.None,
    val error: TemplateError? = null,
    val isDeleted: Boolean = false,
)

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
    data object DeleteTemplate : TemplateEditAction
    data class RemoveExercise(val exerciseId: ExerciseId) : TemplateEditAction
    data class ChangeExerciseBasis(val exerciseId: ExerciseId, val mode: WeightMode) : TemplateEditAction
    data class AddExistingExercise(val exerciseId: ExerciseId) : TemplateEditAction
    data class CreateAndAddExercise(val name: String) : TemplateEditAction
    data object ClearError : TemplateEditAction
}
