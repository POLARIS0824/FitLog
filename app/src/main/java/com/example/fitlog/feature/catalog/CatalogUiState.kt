package com.example.fitlog.feature.catalog

import androidx.compose.runtime.Immutable
import com.example.fitlog.core.model.ExerciseDefinition
import com.example.fitlog.core.model.ExerciseId
import com.example.fitlog.core.model.WeightBasis

@Immutable
data class CatalogEditorState(
    val editingId: ExerciseId? = null,
    val canonicalName: String = "",
    val aliasesInput: String = "",
    val defaultBasis: WeightBasis = WeightBasis.TOTAL,
) {
    val isEditingExisting: Boolean
        get() = editingId != null

    val canSave: Boolean
        get() = canonicalName.isNotBlank()
}

@Immutable
data class CatalogUiState(
    val isLoading: Boolean = true,
    val isSaving: Boolean = false,
    val query: String = "",
    val exercises: List<ExerciseDefinition> = emptyList(),
    val editor: CatalogEditorState? = null,
    val errorMessage: String? = null,
) {
    val filteredExercises: List<ExerciseDefinition>
        get() {
            val needle = query.trim()
            if (needle.isEmpty()) return exercises
            return exercises.filter { exercise ->
                exercise.canonicalName.contains(needle, ignoreCase = true) ||
                    exercise.aliases.any { alias -> alias.contains(needle, ignoreCase = true) }
            }
        }
}
