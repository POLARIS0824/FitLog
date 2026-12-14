package com.example.fitlog.feature.template

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.fitlog.core.model.ExerciseDefinition
import com.example.fitlog.core.model.ExerciseId
import com.example.fitlog.core.model.TrainingTemplate
import com.example.fitlog.core.model.TrainingTemplateId
import com.example.fitlog.core.model.Vault
import com.example.fitlog.core.model.WeightBasis
import com.example.fitlog.core.model.WeightMode
import com.example.fitlog.core.vault.CatalogSearchMatcher
import com.example.fitlog.core.vault.ExerciseCatalogStore
import com.example.fitlog.core.vault.TrainingTemplateStore
import com.example.fitlog.core.vault.VaultRepository
import com.example.fitlog.core.vault.VaultStatus
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class TemplateEditViewModel(
    private val templateId: TrainingTemplateId,
    private val vaults: VaultRepository,
    private val templateStore: TrainingTemplateStore,
    private val catalogStore: ExerciseCatalogStore,
) : ViewModel() {
    private val _uiState = MutableStateFlow(TemplateEditUiState())
    val uiState: StateFlow<TemplateEditUiState> = _uiState.asStateFlow()

    private var activeVault: Vault? = null
    private var observeJob: Job? = null
    private var reorderDirty = false

    init {
        viewModelScope.launch {
            vaults.status.collectLatest { status ->
                when (status) {
                    is VaultStatus.Ready -> {
                        activeVault = status.vault
                        startObserving(status.vault)
                    }
                    VaultStatus.Checking -> {
                        _uiState.update { it.copy(isLoading = true) }
                    }
                    VaultStatus.None, is VaultStatus.Unavailable -> {
                        activeVault = null
                        observeJob?.cancel()
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                template = null,
                                exercises = emptyList(),
                                availableExercises = emptyList(),
                                searchQuery = "",
                                filteredExercises = emptyList(),
                                isReordering = false,
                                overlay = TemplateEditOverlay.None,
                            )
                        }
                    }
                }
            }
        }
    }

    fun onAction(action: TemplateEditAction) {
        when (action) {
            TemplateEditAction.Back -> Unit
            TemplateEditAction.ToggleReordering -> toggleReordering()
            is TemplateEditAction.MoveExercise -> moveExercise(action.fromIndex, action.toIndex)
            TemplateEditAction.CommitReorder -> commitReorder()
            TemplateEditAction.OpenRenameSheet -> _uiState.update {
                it.copy(
                    isReordering = false,
                    overlay = TemplateEditOverlay.RenameTemplate,
                    searchQuery = "",
                    filteredExercises = filterExercises(it.availableExercises, it.template, ""),
                )
            }
            TemplateEditAction.OpenAddExerciseSheet -> _uiState.update {
                it.copy(
                    isReordering = false,
                    overlay = TemplateEditOverlay.AddExercise,
                    searchQuery = "",
                    filteredExercises = filterExercises(it.availableExercises, it.template, ""),
                )
            }
            TemplateEditAction.DismissOverlay -> _uiState.update {
                it.copy(
                    overlay = TemplateEditOverlay.None,
                    searchQuery = "",
                    filteredExercises = filterExercises(it.availableExercises, it.template, ""),
                )
            }
            is TemplateEditAction.UpdateSearchQuery -> updateSearchQuery(action.query)
            is TemplateEditAction.RenameTemplate -> renameTemplate(action.name)
            TemplateEditAction.DeleteTemplate -> deleteTemplate()
            is TemplateEditAction.RemoveExercise -> removeExercise(action.exerciseId)
            is TemplateEditAction.ChangeExerciseBasis -> changeExerciseBasis(action.exerciseId, action.mode)
            is TemplateEditAction.AddExistingExercise -> addExistingExercise(action.exerciseId)
            is TemplateEditAction.CreateAndAddExercise -> createAndAddExercise(action.name)
            TemplateEditAction.ClearError -> _uiState.update { it.copy(error = null) }
        }
    }

    private fun startObserving(vault: Vault) {
        observeJob?.cancel()
        observeJob = viewModelScope.launch {
            val seedCatalog = runCatching { catalogStore.ensureInitialized(vault) }
                .getOrDefault(ExerciseCatalogStore.DEFAULT_EXERCISES)
            combine(
                templateStore.observe(vault, seedCatalog),
                catalogStore.observe(vault),
            ) { templates, catalog ->
                templates to catalog
            }
                .catch { e ->
                    if (e is CancellationException) throw e
                    _uiState.update { it.copy(isLoading = false, error = TemplateError.fromThrowable(e)) }
                }
                .collect { (templates, catalog) ->
                    val template = templates.firstOrNull { it.id == templateId }
                    _uiState.update { state ->
                        if (template == null) {
                            state.copy(
                                isLoading = false,
                                template = null,
                                exercises = emptyList(),
                                availableExercises = catalog,
                                filteredExercises = filterExercises(catalog, null, state.searchQuery),
                                isDeleted = !state.isLoading || state.isDeleted,
                            )
                        } else if (state.isReordering && reorderDirty) {
                            val byId = catalog.associateBy { it.id }
                            val updatedExercises = state.exercises.mapNotNull { byId[it.id] }
                            val includedIds = updatedExercises.mapTo(HashSet()) { it.id }
                            val available = catalog.filterNot { it.id in includedIds }
                            state.copy(
                                isLoading = false,
                                template = template,
                                exercises = updatedExercises,
                                availableExercises = available,
                                filteredExercises = filterExercises(available, template, state.searchQuery),
                            )
                        } else {
                            val (ordered, available) = resolveExercises(template, catalog)
                            state.copy(
                                isLoading = false,
                                template = template,
                                exercises = ordered,
                                availableExercises = available,
                                filteredExercises = filterExercises(available, template, state.searchQuery),
                            )
                        }
                    }
                }
        }
    }

    private fun resolveExercises(
        template: TrainingTemplate,
        catalog: List<ExerciseDefinition>,
    ): Pair<List<ExerciseDefinition>, List<ExerciseDefinition>> {
        val byId = catalog.associateBy { it.id }
        val ordered = template.exerciseIds.mapNotNull { byId[it] }
        val includedIds = ordered.mapTo(HashSet()) { it.id }
        val available = catalog.filterNot { it.id in includedIds }
        return ordered to available
    }

    private fun toggleReordering() {
        val wasReordering = _uiState.value.isReordering
        _uiState.update {
            it.copy(
                isReordering = !wasReordering,
                overlay = TemplateEditOverlay.None,
                searchQuery = "",
                filteredExercises = emptyList(),
            )
        }
        if (wasReordering && reorderDirty) {
            commitReorder()
        }
    }

    private fun moveExercise(fromIndex: Int, toIndex: Int) {
        _uiState.update { state ->
            if (fromIndex !in state.exercises.indices || toIndex !in state.exercises.indices || fromIndex == toIndex) {
                return@update state
            }
            val mutable = state.exercises.toMutableList()
            val item = mutable.removeAt(fromIndex)
            mutable.add(toIndex, item)
            reorderDirty = true
            state.copy(exercises = mutable)
        }
    }

    private fun commitReorder() {
        if (!reorderDirty) return
        val vault = currentVault() ?: return
        val orderedIds = _uiState.value.exercises.map { it.id }
        reorderDirty = false
        viewModelScope.launch {
            try {
                templateStore.reorderExercises(vault, templateId, orderedIds)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(error = TemplateError.fromThrowable(e)) }
            }
        }
    }

    private fun renameTemplate(rawName: String) {
        val trimmed = rawName.trim()
        if (trimmed.isEmpty()) return
        val vault = currentVault() ?: return
        _uiState.update {
            it.copy(
                overlay = TemplateEditOverlay.None,
                searchQuery = "",
                filteredExercises = emptyList(),
            )
        }
        viewModelScope.launch {
            try {
                templateStore.renameTemplate(vault, templateId, trimmed)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(error = TemplateError.fromThrowable(e)) }
            }
        }
    }

    private fun deleteTemplate() {
        val vault = currentVault() ?: return
        _uiState.update {
            it.copy(
                overlay = TemplateEditOverlay.None,
                searchQuery = "",
                filteredExercises = emptyList(),
            )
        }
        viewModelScope.launch {
            try {
                templateStore.deleteTemplate(vault, templateId)
                _uiState.update { it.copy(isDeleted = true) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(error = TemplateError.fromThrowable(e)) }
            }
        }
    }

    private fun removeExercise(exerciseId: ExerciseId) {
        val vault = currentVault() ?: return
        viewModelScope.launch {
            try {
                templateStore.removeExercise(vault, templateId, exerciseId)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(error = TemplateError.fromThrowable(e)) }
            }
        }
    }

    private fun changeExerciseBasis(exerciseId: ExerciseId, mode: WeightMode) {
        val vault = currentVault() ?: return
        viewModelScope.launch {
            try {
                catalogStore.updateDefaultBasis(vault, exerciseId, mode.toWeightBasis())
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(error = TemplateError.fromThrowable(e)) }
            }
        }
    }

    private fun addExistingExercise(exerciseId: ExerciseId) {
        val vault = currentVault() ?: return
        _uiState.update {
            it.copy(
                overlay = TemplateEditOverlay.None,
                searchQuery = "",
                filteredExercises = emptyList(),
            )
        }
        viewModelScope.launch {
            try {
                templateStore.addExercise(vault, templateId, exerciseId)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(error = TemplateError.fromThrowable(e)) }
            }
        }
    }

    private fun createAndAddExercise(rawName: String) {
        val trimmed = rawName.trim()
        if (trimmed.isEmpty()) return
        val vault = currentVault() ?: return
        _uiState.update {
            it.copy(
                overlay = TemplateEditOverlay.None,
                searchQuery = "",
                filteredExercises = emptyList(),
            )
        }
        viewModelScope.launch {
            try {
                val (definition, _) = catalogStore.addCustomIfAbsent(
                    vault = vault,
                    rawName = trimmed,
                    defaultBasis = WeightBasis.TOTAL,
                )
                templateStore.addExercise(vault, templateId, definition.id)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(error = TemplateError.fromThrowable(e)) }
            }
        }
    }

    private fun updateSearchQuery(query: String) {
        _uiState.update { state ->
            state.copy(
                searchQuery = query,
                filteredExercises = filterExercises(state.availableExercises, state.template, query),
            )
        }
    }

    private fun filterExercises(
        exercises: List<ExerciseDefinition>,
        template: TrainingTemplate?,
        query: String,
    ): List<ExerciseDefinition> {
        if (query.isNotBlank()) {
            return CatalogSearchMatcher.searchExercises(exercises, query)
        }
        val targetMuscles = template?.muscleGroups.orEmpty().toSet()
        if (targetMuscles.isEmpty()) return exercises
        return exercises.sortedBy { exercise ->
            when {
                exercise.primaryMuscle in targetMuscles -> 0
                exercise.secondaryMuscles.any { it in targetMuscles } -> 1
                else -> 2
            }
        }
    }

    private fun currentVault(): Vault? =
        (vaults.status.value as? VaultStatus.Ready)?.vault ?: activeVault

    companion object {
        fun factory(
            templateId: TrainingTemplateId,
            vaults: VaultRepository,
            templateStore: TrainingTemplateStore,
            catalogStore: ExerciseCatalogStore,
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                TemplateEditViewModel(templateId, vaults, templateStore, catalogStore)
            }
        }
    }
}
