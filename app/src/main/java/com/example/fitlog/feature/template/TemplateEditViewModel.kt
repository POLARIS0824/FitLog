package com.example.fitlog.feature.template

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.fitlog.core.model.ExerciseDefinition
import com.example.fitlog.core.model.ExerciseId
import com.example.fitlog.core.model.NameValidationResult
import com.example.fitlog.core.model.TemplateNameConstraints
import com.example.fitlog.core.model.TrainingTemplate
import com.example.fitlog.core.model.TrainingTemplateId
import com.example.fitlog.core.model.Vault
import com.example.fitlog.core.model.WeightBasis
import com.example.fitlog.core.model.WeightMode
import com.example.fitlog.core.model.validateExerciseName
import com.example.fitlog.core.model.validateTemplateName
import com.example.fitlog.core.vault.CatalogSearchMatcher
import com.example.fitlog.core.vault.ExerciseCatalogStore
import com.example.fitlog.core.vault.TrainingTemplateStore
import com.example.fitlog.core.vault.VaultRepository
import com.example.fitlog.core.vault.VaultStatus
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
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
    private var pendingDeletionJob: Job? = null
    private var reorderDirty = false
    private var allTemplates: List<TrainingTemplate> = emptyList()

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
                        allTemplates = emptyList()
                        observeJob?.cancel()
                        pendingDeletionJob?.cancel()
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                template = null,
                                totalTemplateCount = 0,
                                exercises = emptyList(),
                                availableExercises = emptyList(),
                                searchQuery = "",
                                filteredExercises = emptyList(),
                                isReordering = false,
                                overlay = TemplateEditOverlay.None,
                                pendingDeletion = null,
                            )
                        }
                    }
                }
            }
        }
    }

    fun onAction(action: TemplateEditAction) {
        when (action) {
            TemplateEditAction.Back -> {
                if (reorderDirty) commitReorder()
                _uiState.update { it.copy(isReordering = false) }
            }
            TemplateEditAction.ToggleReordering -> toggleReordering()
            is TemplateEditAction.MoveExercise -> moveExercise(action.fromIndex, action.toIndex)
            TemplateEditAction.CommitReorder -> commitReorder()
            TemplateEditAction.OpenRenameSheet -> {
                if (reorderDirty) commitReorder()
                _uiState.update {
                    it.copy(
                        isReordering = false,
                        overlay = TemplateEditOverlay.RenameTemplate(),
                        searchQuery = "",
                        filteredExercises = filterExercises(it.availableExercises, it.template, ""),
                    )
                }
            }
            TemplateEditAction.OpenAddExerciseSheet -> {
                if (reorderDirty) commitReorder()
                openAddExerciseSheet()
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
            TemplateEditAction.RequestDeleteTemplate,
            TemplateEditAction.DeleteTemplate,
            -> requestDeleteTemplate()
            TemplateEditAction.ConfirmDeleteTemplate -> confirmDeleteTemplate()
            is TemplateEditAction.RemoveExercise -> removeExercise(action.exerciseId)
            TemplateEditAction.UndoRemoveExercise -> undoRemoveExercise()
            TemplateEditAction.DismissPendingDeletion -> dismissPendingDeletion()
            is TemplateEditAction.ChangeExerciseBasis -> changeExerciseBasis(action.exerciseId, action.mode)
            is TemplateEditAction.AddExistingExercise -> addExistingExercise(action.exerciseId)
            is TemplateEditAction.CreateAndAddExercise -> createAndAddExercise(action.name)
            TemplateEditAction.ClearError -> _uiState.update { it.copy(error = null) }
        }
    }

    private fun openAddExerciseSheet() {
        _uiState.update { state ->
            if (!state.canAddExercise) {
                state.copy(
                    error = TemplateError.ExerciseLimitReached(TemplateNameConstraints.MAX_EXERCISES_PER_TEMPLATE),
                )
            } else {
                state.copy(
                    isReordering = false,
                    overlay = TemplateEditOverlay.AddExercise(),
                    searchQuery = "",
                    filteredExercises = filterExercises(state.availableExercises, state.template, ""),
                )
            }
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
                    allTemplates = templates
                    val template = templates.firstOrNull { it.id == templateId }
                    _uiState.update { state ->
                        if (template == null) {
                            state.copy(
                                isLoading = false,
                                template = null,
                                totalTemplateCount = templates.size,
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
                                totalTemplateCount = templates.size,
                                exercises = updatedExercises,
                                availableExercises = available,
                                filteredExercises = filterExercises(available, template, state.searchQuery),
                            )
                        } else {
                            val (ordered, available) = resolveExercises(template, catalog)
                            state.copy(
                                isLoading = false,
                                template = template,
                                totalTemplateCount = templates.size,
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
        val currentState = _uiState.value
        val currentOverlay = currentState.overlay as? TemplateEditOverlay.RenameTemplate
        if (currentOverlay?.isSubmitting == true) return

        when (val validation = validateTemplateName(rawName, allTemplates, excludeId = templateId)) {
            is NameValidationResult.Invalid -> {
                _uiState.update {
                    it.copy(
                        overlay = TemplateEditOverlay.RenameTemplate(
                            isSubmitting = false,
                            error = TemplateError.fromValidationError(validation.error),
                        ),
                    )
                }
                return
            }
            is NameValidationResult.Valid -> {
                val vault = currentVault() ?: return
                val normalized = validation.normalized
                _uiState.update {
                    it.copy(
                        overlay = TemplateEditOverlay.RenameTemplate(
                            isSubmitting = true,
                            error = null,
                        ),
                    )
                }
                viewModelScope.launch {
                    try {
                        templateStore.renameTemplate(vault, templateId, normalized)
                        _uiState.update { state ->
                            state.copy(
                                overlay = TemplateEditOverlay.None,
                                searchQuery = "",
                                filteredExercises = filterExercises(state.availableExercises, state.template, ""),
                            )
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        _uiState.update {
                            it.copy(
                                overlay = TemplateEditOverlay.RenameTemplate(
                                    isSubmitting = false,
                                    error = TemplateError.fromThrowable(e),
                                ),
                            )
                        }
                    }
                }
            }
        }
    }

    private fun requestDeleteTemplate() {
        val currentState = _uiState.value
        if (!currentState.canDeleteTemplate) {
            _uiState.update {
                it.copy(
                    overlay = TemplateEditOverlay.RenameTemplate(
                        isSubmitting = false,
                        error = TemplateError.CannotDeleteLastTemplate,
                    ),
                )
            }
            return
        }
        val exerciseCount = currentState.exercises.size
        _uiState.update { state ->
            state.copy(
                overlay = TemplateEditOverlay.ConfirmDeleteTemplate(
                    exerciseCount = exerciseCount,
                ),
            )
        }
    }

    private fun confirmDeleteTemplate() {
        val currentOverlay = _uiState.value.overlay as? TemplateEditOverlay.ConfirmDeleteTemplate
        if (currentOverlay?.isSubmitting == true) return
        val vault = currentVault() ?: return
        if (currentOverlay != null) {
            _uiState.update {
                it.copy(overlay = currentOverlay.copy(isSubmitting = true))
            }
        }
        viewModelScope.launch {
            try {
                templateStore.deleteTemplate(vault, templateId)
                _uiState.update {
                    it.copy(
                        isDeleted = true,
                        overlay = TemplateEditOverlay.None,
                        searchQuery = "",
                        filteredExercises = emptyList(),
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        overlay = TemplateEditOverlay.None,
                        error = TemplateError.fromThrowable(e),
                    )
                }
            }
        }
    }

    private fun removeExercise(exerciseId: ExerciseId) {
        val vault = currentVault() ?: return
        val currentExercises = _uiState.value.exercises
        val originalIndex = currentExercises.indexOfFirst { it.id == exerciseId }
        val removed = if (originalIndex >= 0) currentExercises[originalIndex] else null
        pendingDeletionJob?.cancel()
        if (removed != null) {
            _uiState.update {
                it.copy(
                    pendingDeletion = PendingTemplateExerciseDeletion(
                        exercise = removed,
                        originalIndex = originalIndex,
                    ),
                )
            }
            pendingDeletionJob = viewModelScope.launch {
                delay(UNDO_TIMEOUT_MS)
                _uiState.update { state ->
                    if (state.pendingDeletion?.exercise?.id == exerciseId) {
                        state.copy(pendingDeletion = null)
                    } else {
                        state
                    }
                }
            }
        }
        viewModelScope.launch {
            try {
                templateStore.removeExercise(vault, templateId, exerciseId)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                pendingDeletionJob?.cancel()
                _uiState.update {
                    it.copy(
                        pendingDeletion = null,
                        error = TemplateError.fromThrowable(e),
                    )
                }
            }
        }
    }

    private fun undoRemoveExercise() {
        val pending = _uiState.value.pendingDeletion ?: return
        val vault = currentVault() ?: return
        pendingDeletionJob?.cancel()
        _uiState.update { it.copy(pendingDeletion = null) }
        viewModelScope.launch {
            try {
                templateStore.insertExerciseAt(
                    vault = vault,
                    templateId = templateId,
                    exerciseId = pending.exercise.id,
                    index = pending.originalIndex,
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(error = TemplateError.fromThrowable(e)) }
            }
        }
    }

    private fun dismissPendingDeletion() {
        pendingDeletionJob?.cancel()
        _uiState.update { it.copy(pendingDeletion = null) }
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
        val currentState = _uiState.value
        val currentOverlay = currentState.overlay as? TemplateEditOverlay.AddExercise
        if (currentOverlay?.isSubmitting == true) return
        if (!currentState.canAddExercise) {
            _uiState.update {
                it.copy(
                    overlay = TemplateEditOverlay.AddExercise(
                        isSubmitting = false,
                        error = TemplateError.ExerciseLimitReached(TemplateNameConstraints.MAX_EXERCISES_PER_TEMPLATE),
                    ),
                )
            }
            return
        }
        val vault = currentVault() ?: return
        _uiState.update {
            it.copy(
                overlay = TemplateEditOverlay.AddExercise(
                    isSubmitting = true,
                    error = null,
                ),
            )
        }
        viewModelScope.launch {
            try {
                templateStore.addExercise(vault, templateId, exerciseId)
                _uiState.update { state ->
                    state.copy(
                        overlay = TemplateEditOverlay.None,
                        searchQuery = "",
                        filteredExercises = filterExercises(state.availableExercises, state.template, ""),
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        overlay = TemplateEditOverlay.AddExercise(
                            isSubmitting = false,
                            error = TemplateError.fromThrowable(e),
                        ),
                    )
                }
            }
        }
    }

    private fun createAndAddExercise(rawName: String) {
        val currentState = _uiState.value
        val currentOverlay = currentState.overlay as? TemplateEditOverlay.AddExercise
        if (currentOverlay?.isSubmitting == true) return

        when (val validation = validateExerciseName(rawName)) {
            is NameValidationResult.Invalid -> {
                _uiState.update {
                    it.copy(
                        overlay = TemplateEditOverlay.AddExercise(
                            isSubmitting = false,
                            error = TemplateError.fromValidationError(validation.error),
                        ),
                    )
                }
                return
            }
            is NameValidationResult.Valid -> {
                if (!currentState.canAddExercise) {
                    _uiState.update {
                        it.copy(
                            overlay = TemplateEditOverlay.AddExercise(
                                isSubmitting = false,
                                error = TemplateError.ExerciseLimitReached(TemplateNameConstraints.MAX_EXERCISES_PER_TEMPLATE),
                            ),
                        )
                    }
                    return
                }
                val vault = currentVault() ?: return
                _uiState.update {
                    it.copy(
                        overlay = TemplateEditOverlay.AddExercise(
                            isSubmitting = true,
                            error = null,
                        ),
                    )
                }
                viewModelScope.launch {
                    try {
                        val (definition, _) = catalogStore.addCustomIfAbsent(
                            vault = vault,
                            rawName = validation.normalized,
                            defaultBasis = WeightBasis.TOTAL,
                        )
                        templateStore.addExercise(vault, templateId, definition.id)
                        _uiState.update { state ->
                            state.copy(
                                overlay = TemplateEditOverlay.None,
                                searchQuery = "",
                                filteredExercises = filterExercises(state.availableExercises, state.template, ""),
                            )
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        _uiState.update {
                            it.copy(
                                overlay = TemplateEditOverlay.AddExercise(
                                    isSubmitting = false,
                                    error = TemplateError.fromThrowable(e),
                                ),
                            )
                        }
                    }
                }
            }
        }
    }

    private fun updateSearchQuery(query: String) {
        _uiState.update { state ->
            val updatedOverlay = when (val overlay = state.overlay) {
                is TemplateEditOverlay.RenameTemplate -> if (overlay.error != null) {
                    overlay.copy(error = null)
                } else {
                    overlay
                }
                is TemplateEditOverlay.AddExercise -> if (overlay.error != null) {
                    overlay.copy(error = null)
                } else {
                    overlay
                }
                TemplateEditOverlay.None,
                is TemplateEditOverlay.ConfirmDeleteTemplate,
                -> overlay
            }
            state.copy(
                searchQuery = query,
                filteredExercises = filterExercises(state.availableExercises, state.template, query),
                overlay = updatedOverlay,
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
        private const val UNDO_TIMEOUT_MS = 5_000L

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
