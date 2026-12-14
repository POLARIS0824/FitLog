package com.example.fitlog.feature.onboarding

import com.example.fitlog.core.model.TrainingTemplate
import com.example.fitlog.core.model.TrainingTemplateId

data class OnboardingUiState(
    val presets: List<TrainingTemplate> = emptyList(),
    val selectedIds: Set<TrainingTemplateId> = emptySet(),
    val isSaving: Boolean = false,
    val error: Boolean = false,
    val completed: Boolean = false,
) {
    val canConfirm: Boolean
        get() = selectedIds.isNotEmpty() && !isSaving
}
