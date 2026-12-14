package com.example.fitlog.feature.onboarding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.fitlog.core.model.TrainingTemplate
import com.example.fitlog.core.model.TrainingTemplateId
import com.example.fitlog.core.vault.ExerciseCatalogStore
import com.example.fitlog.core.vault.PresetCatalogLoader
import com.example.fitlog.core.vault.TrainingTemplateStore
import com.example.fitlog.core.vault.VaultRepository
import com.example.fitlog.core.vault.VaultStatus
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class OnboardingViewModel(
    private val vaults: VaultRepository,
    private val catalogStore: ExerciseCatalogStore,
    private val templateStore: TrainingTemplateStore,
    presets: List<TrainingTemplate> = TrainingTemplateStore.PRESET_TEMPLATES,
    initialSelectedIds: Set<TrainingTemplateId> = PresetCatalogLoader.defaultStarterTemplates
        .mapTo(LinkedHashSet()) { it.id },
) : ViewModel() {
    private val _uiState = MutableStateFlow(
        OnboardingUiState(
            presets = presets,
            selectedIds = initialSelectedIds.intersect(presets.mapTo(HashSet()) { it.id }),
        ),
    )
    val uiState: StateFlow<OnboardingUiState> = _uiState.asStateFlow()

    fun togglePreset(id: TrainingTemplateId) {
        _uiState.update { state ->
            if (state.isSaving || state.completed) return@update state
            val updated = if (id in state.selectedIds) {
                state.selectedIds - id
            } else {
                state.selectedIds + id
            }
            state.copy(selectedIds = updated, error = false)
        }
    }

    fun confirm() {
        val snapshot = _uiState.value
        if (!snapshot.canConfirm || snapshot.completed) return
        val vault = (vaults.status.value as? VaultStatus.Ready)?.vault
        if (vault == null) {
            _uiState.update { it.copy(error = true) }
            return
        }
        val selectedTemplates = snapshot.presets.filter { it.id in snapshot.selectedIds }
        if (selectedTemplates.isEmpty()) return

        _uiState.update { it.copy(isSaving = true, error = false) }
        viewModelScope.launch {
            try {
                catalogStore.ensureInitialized(vault)
                templateStore.save(vault, selectedTemplates)
                _uiState.update { it.copy(isSaving = false, completed = true) }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Throwable) {
                _uiState.update { it.copy(isSaving = false, error = true) }
            }
        }
    }

    companion object {
        fun factory(
            vaults: VaultRepository,
            catalogStore: ExerciseCatalogStore,
            templateStore: TrainingTemplateStore,
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer { OnboardingViewModel(vaults, catalogStore, templateStore) }
        }
    }
}
