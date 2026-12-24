package com.example.fitlog.feature.template

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.fitlog.core.model.ExerciseDefinition
import com.example.fitlog.core.model.ExerciseId
import com.example.fitlog.core.model.MuscleGroup
import com.example.fitlog.core.model.NameValidationResult
import com.example.fitlog.core.model.TemplateNameConstraints
import com.example.fitlog.core.model.TrainingTemplate
import com.example.fitlog.core.model.TrainingTemplateId
import com.example.fitlog.core.model.Vault
import com.example.fitlog.core.model.WeightMode
import com.example.fitlog.core.model.normalizeLookupKey
import com.example.fitlog.core.model.validateExerciseName
import com.example.fitlog.core.model.validateTemplateName
import com.example.fitlog.core.vault.CatalogSearchMatcher
import com.example.fitlog.core.vault.DiaryFileStore
import com.example.fitlog.core.vault.ExerciseCatalogStore
import com.example.fitlog.core.vault.PresetCatalogLoader
import com.example.fitlog.core.vault.TrainingTemplateStore
import com.example.fitlog.core.vault.VaultRepository
import com.example.fitlog.core.vault.VaultStatus
import com.example.fitlog.core.vault.VaultUnmatchedCache
import com.example.fitlog.core.vault.VaultUnmatchedScanner
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class TemplateListViewModel(
    private val vaults: VaultRepository,
    private val templateStore: TrainingTemplateStore,
    private val catalogStore: ExerciseCatalogStore,
    private val diaryFileStore: DiaryFileStore? = null,
    private val unmatchedCache: VaultUnmatchedCache? = null,
) : ViewModel() {
    private val _uiState = MutableStateFlow(
        TemplateListUiState(
            presetExerciseIds = ExerciseCatalogStore.presetExerciseIds(),
        ),
    )
    val uiState: StateFlow<TemplateListUiState> = _uiState.asStateFlow()

    private val _navEvents = Channel<TemplateListNavEvent>(Channel.BUFFERED)
    val navEvents: Flow<TemplateListNavEvent> = _navEvents.receiveAsFlow()

    private var activeVault: Vault? = null
    private var observeJob: Job? = null
    private var unmatchedInvalidationJob: Job? = null
    private var unmatchedScanJob: Job? = null
    private var unmatchedScanSeq: Long = 0L
    private var overlayGeneration = 0L
    private var reorderDirty = false
    private var initialUnmatchedChecked = false
    private var isMutatingUnmatched = false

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
                        initialUnmatchedChecked = false
                        observeJob?.cancel()
                        unmatchedInvalidationJob?.cancel()
                        unmatchedScanJob?.cancel()
                        unmatchedScanJob = null
                        unmatchedScanSeq++
                        overlayGeneration++
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                templates = emptyList(),
                                searchQuery = "",
                                filteredTemplates = emptyList(),
                                exercises = emptyList(),
                                exerciseSearchQuery = "",
                                exerciseFilter = ExerciseLibraryFilter.All,
                                filteredLibraryExercises = emptyList(),
                                referencedExerciseIds = emptySet(),
                                unmatchedReport = null,
                                isScanningUnmatched = false,
                                isReordering = false,
                                overlay = TemplateListOverlay.None,
                            )
                        }
                    }
                }
            }
        }
    }

    fun onAction(action: TemplateListAction) {
        when (action) {
            TemplateListAction.Back,
            is TemplateListAction.OpenTemplate,
            -> {
                if (reorderDirty) commitReorder()
                _uiState.update { it.copy(isReordering = false) }
            }
            is TemplateListAction.SelectTab -> selectTab(action.tab)
            TemplateListAction.ToggleReordering -> toggleReordering()
            is TemplateListAction.MoveTemplate -> moveTemplate(action.fromIndex, action.toIndex)
            TemplateListAction.CommitReorder -> commitReorder()
            TemplateListAction.OpenCreateSheet -> {
                if (reorderDirty) commitReorder()
                openCreateSheet()
            }
            TemplateListAction.DismissOverlay -> {
                overlayGeneration++
                _uiState.update {
                    it.copy(
                        overlay = TemplateListOverlay.None,
                        searchQuery = "",
                        filteredTemplates = emptyList(),
                    )
                }
            }
            is TemplateListAction.UpdateSearchQuery -> updateSearchQuery(action.query)
            is TemplateListAction.CreateTemplate -> createTemplate(action.name)
            is TemplateListAction.ImportPresetTemplate -> importPresetTemplate(action.presetId)
            is TemplateListAction.UpdateExerciseSearchQuery -> updateExerciseSearchQuery(action.query)
            is TemplateListAction.SelectExerciseFilter -> selectExerciseFilter(action.filter)
            TemplateListAction.OpenCreateExerciseSheet -> {
                if (reorderDirty) commitReorder()
                overlayGeneration++
                _uiState.update {
                    it.copy(
                        isReordering = false,
                        overlay = TemplateListOverlay.CreateExercise(),
                    )
                }
            }
            is TemplateListAction.CreateExercise -> createExercise(action.name)
            is TemplateListAction.OpenExerciseDetail -> {
                if (reorderDirty) commitReorder()
                overlayGeneration++
                _uiState.update {
                    it.copy(
                        isReordering = false,
                        overlay = TemplateListOverlay.ExerciseDetail(exerciseId = action.exerciseId),
                    )
                }
            }
            is TemplateListAction.RenameExercise -> renameExercise(action.exerciseId, action.name)
            is TemplateListAction.ChangeExerciseBasis -> changeExerciseBasis(action.exerciseId, action.mode)
            is TemplateListAction.ChangeExercisePrimaryMuscle -> changeExercisePrimaryMuscle(
                action.exerciseId,
                action.muscle,
            )
            is TemplateListAction.AddExerciseAlias -> addExerciseAlias(action.exerciseId, action.alias)
            is TemplateListAction.RemoveExerciseAlias -> removeExerciseAlias(action.exerciseId, action.alias)
            is TemplateListAction.RequestMergeExercise -> requestMergeExercise(action.sourceId, action.targetId)
            TemplateListAction.ConfirmMergeExercise -> confirmMergeExercise()
            is TemplateListAction.RequestDeleteExercise -> requestDeleteExercise(action.exerciseId)
            TemplateListAction.ConfirmDeleteExercise -> confirmDeleteExercise()
            TemplateListAction.ScanUnmatchedVaultItems -> scanUnmatchedVaultItems(openOverlay = true)
            TemplateListAction.OpenUnmatchedInbox -> openUnmatchedInbox()
            is TemplateListAction.BindUnmatchedExerciseAsAlias -> bindUnmatchedExerciseAsAlias(
                action.rawName,
                action.targetExerciseId,
            )
            is TemplateListAction.CreateExerciseFromUnmatched -> createExerciseFromUnmatched(action.rawName)
            is TemplateListAction.BindUnmatchedTagAsTemplateAlias -> bindUnmatchedTagAsTemplateAlias(
                action.rawTag,
                action.targetTemplateId,
            )
            is TemplateListAction.CreateTemplateFromUnmatched -> createTemplateFromUnmatched(action.rawTag)
            TemplateListAction.ClearOverlayError -> clearOverlayError()
            TemplateListAction.ClearError -> _uiState.update { it.copy(error = null) }
        }
    }

    private fun selectTab(tab: TemplateManagementTab) {
        val wasReordering = _uiState.value.isReordering
        _uiState.update {
            it.copy(
                activeTab = tab,
                isReordering = false,
            )
        }
        if (wasReordering && reorderDirty) {
            commitReorder()
        }
    }

    private fun openCreateSheet() {
        _uiState.update { state ->
            if (!state.canCreateTemplate) {
                state.copy(
                    error = TemplateError.TemplateLimitReached(TemplateNameConstraints.MAX_TEMPLATES),
                )
            } else {
                overlayGeneration++
                state.copy(
                    isReordering = false,
                    overlay = TemplateListOverlay.CreateTemplate(),
                    searchQuery = "",
                    filteredTemplates = filterPresetTemplates(state.templates, ""),
                )
            }
        }
    }

    private fun startObserving(vault: Vault) {
        observeJob?.cancel()
        unmatchedInvalidationJob?.cancel()
        unmatchedScanJob?.cancel()
        unmatchedScanJob = null
        unmatchedScanSeq++
        initialUnmatchedChecked = false
        val cachedReport = unmatchedCache?.get(vault)
        if (cachedReport != null) {
            _uiState.update { it.copy(unmatchedReport = cachedReport) }
            initialUnmatchedChecked = true
        }
        unmatchedInvalidationJob = if (unmatchedCache != null) {
            viewModelScope.launch {
                unmatchedCache.observeInvalidations(vault).collect {
                    if (isMutatingUnmatched) return@collect
                    _uiState.update { it.copy(unmatchedReport = null) }
                    if (diaryFileStore != null) {
                        scanUnmatchedVaultItems(openOverlay = false)
                    }
                }
            }
        } else {
            null
        }
        observeJob = viewModelScope.launch {
            val seedCatalog = runCatching { catalogStore.ensureInitialized(vault) }
                .getOrDefault(ExerciseCatalogStore.DEFAULT_EXERCISES)
            combine(
                templateStore.observe(vault, seedCatalog),
                catalogStore.observe(vault),
            ) { templates, exercises -> templates to exercises }
                .catch { e ->
                    if (e is CancellationException) throw e
                    _uiState.update { it.copy(isLoading = false, error = TemplateError.fromThrowable(e)) }
                }
                .collect { (templates, exercises) ->
                    val referencedIds = templates.flatMapTo(HashSet()) { it.exerciseIds }
                    val cached = unmatchedCache?.get(vault)
                    var staleReportCleared = false
                    _uiState.update { state ->
                        val activeFilter = when (val filter = state.exerciseFilter) {
                            is ExerciseLibraryFilter.Template -> if (templates.any { it.id == filter.templateId }) {
                                filter
                            } else {
                                ExerciseLibraryFilter.All
                            }
                            else -> filter
                        }
                        val filteredExercises = filterLibraryExercises(
                            exercises = exercises,
                            query = state.exerciseSearchQuery,
                            filter = activeFilter,
                            templates = templates,
                            presetExerciseIds = state.presetExerciseIds,
                            referencedExerciseIds = referencedIds,
                        )
                        val shouldClearStaleReport = cached == null && state.unmatchedReport != null
                        if (shouldClearStaleReport) {
                            staleReportCleared = true
                        }
                        val updatedUnmatchedReport = if (shouldClearStaleReport) null else state.unmatchedReport
                        if (state.isReordering && reorderDirty) {
                            state.copy(
                                isLoading = false,
                                exercises = exercises,
                                referencedExerciseIds = referencedIds,
                                exerciseFilter = activeFilter,
                                filteredLibraryExercises = filteredExercises,
                                unmatchedReport = updatedUnmatchedReport,
                            )
                        } else {
                            state.copy(
                                isLoading = false,
                                templates = templates,
                                filteredTemplates = filterTemplates(templates, state.searchQuery),
                                exercises = exercises,
                                referencedExerciseIds = referencedIds,
                                exerciseFilter = activeFilter,
                                filteredLibraryExercises = filteredExercises,
                                unmatchedReport = updatedUnmatchedReport,
                            )
                        }
                    }
                    if ((!initialUnmatchedChecked || staleReportCleared) && !isMutatingUnmatched && diaryFileStore != null) {
                        initialUnmatchedChecked = true
                        scanUnmatchedVaultItems(openOverlay = false)
                    }
                }
        }
    }

    private fun toggleReordering() {
        val wasReordering = _uiState.value.isReordering
        overlayGeneration++
        _uiState.update {
            it.copy(
                isReordering = !wasReordering,
                overlay = TemplateListOverlay.None,
                searchQuery = "",
                filteredTemplates = emptyList(),
            )
        }
        if (wasReordering && reorderDirty) {
            commitReorder()
        }
    }

    private fun moveTemplate(fromIndex: Int, toIndex: Int) {
        _uiState.update { state ->
            if (fromIndex !in state.templates.indices || toIndex !in state.templates.indices || fromIndex == toIndex) {
                return@update state
            }
            val mutable = state.templates.toMutableList()
            val item = mutable.removeAt(fromIndex)
            mutable.add(toIndex, item)
            reorderDirty = true
            state.copy(templates = mutable)
        }
    }

    private fun commitReorder() {
        if (!reorderDirty) return
        val vault = currentVault() ?: return
        val orderedIds = _uiState.value.templates.map { it.id }
        reorderDirty = false
        viewModelScope.launch {
            try {
                templateStore.reorderTemplates(vault, orderedIds)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(error = TemplateError.fromThrowable(e)) }
            }
        }
    }

    private fun createTemplate(rawName: String) {
        val currentState = _uiState.value
        val currentOverlay = currentState.overlay as? TemplateListOverlay.CreateTemplate
        if (currentOverlay?.isSubmitting == true) return

        when (val validation = validateTemplateName(rawName, currentState.templates)) {
            is NameValidationResult.Invalid -> {
                _uiState.update {
                    it.copy(
                        overlay = TemplateListOverlay.CreateTemplate(
                            isSubmitting = false,
                            error = TemplateError.fromValidationError(validation.error),
                        ),
                    )
                }
                return
            }
            is NameValidationResult.Valid -> {
                val vault = currentVault() ?: return
                _uiState.update {
                    it.copy(
                        overlay = TemplateListOverlay.CreateTemplate(
                            isSubmitting = true,
                            error = null,
                        ),
                    )
                }
                viewModelScope.launch {
                    try {
                        val (created, _) = templateStore.createTemplate(vault, validation.normalized)
                        overlayGeneration++
                        _uiState.update {
                            it.copy(
                                overlay = TemplateListOverlay.None,
                                searchQuery = "",
                                filteredTemplates = emptyList(),
                            )
                        }
                        _navEvents.trySend(TemplateListNavEvent.OpenTemplate(created.id))
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        _uiState.update {
                            it.copy(
                                overlay = TemplateListOverlay.CreateTemplate(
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

    private fun importPresetTemplate(presetId: TrainingTemplateId) {
        val currentOverlay = _uiState.value.overlay as? TemplateListOverlay.CreateTemplate
        if (currentOverlay?.isSubmitting == true) return
        val preset = PresetCatalogLoader.templates.firstOrNull { it.id == presetId } ?: return
        val vault = currentVault() ?: return
        _uiState.update {
            it.copy(
                overlay = TemplateListOverlay.CreateTemplate(
                    isSubmitting = true,
                    error = null,
                ),
            )
        }
        viewModelScope.launch {
            try {
                val (imported, _) = templateStore.importPresetTemplate(
                    vault = vault,
                    preset = preset,
                    seedCatalog = _uiState.value.exercises,
                )
                overlayGeneration++
                _uiState.update {
                    it.copy(
                        overlay = TemplateListOverlay.None,
                        searchQuery = "",
                        filteredTemplates = emptyList(),
                    )
                }
                _navEvents.trySend(TemplateListNavEvent.OpenTemplate(imported.id))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        overlay = TemplateListOverlay.CreateTemplate(
                            isSubmitting = false,
                            error = TemplateError.fromThrowable(e),
                        ),
                    )
                }
            }
        }
    }

    private fun createExercise(rawName: String) {
        val currentState = _uiState.value
        val currentOverlay = currentState.overlay as? TemplateListOverlay.CreateExercise
        if (currentOverlay?.isSubmitting == true) return

        when (val validation = validateExerciseName(rawName)) {
            is NameValidationResult.Invalid -> {
                _uiState.update {
                    it.copy(
                        overlay = TemplateListOverlay.CreateExercise(
                            isSubmitting = false,
                            error = TemplateError.fromValidationError(validation.error),
                        ),
                    )
                }
                return
            }
            is NameValidationResult.Valid -> {
                val lookupKey = normalizeLookupKey(validation.normalized)
                val hasDuplicate = currentState.exercises.any { def ->
                    normalizeLookupKey(def.canonicalName) == lookupKey ||
                        def.aliases.any { normalizeLookupKey(it) == lookupKey }
                }
                if (hasDuplicate) {
                    _uiState.update {
                        it.copy(
                            overlay = TemplateListOverlay.CreateExercise(
                                isSubmitting = false,
                                error = TemplateError.DuplicateExerciseName(validation.normalized),
                            ),
                        )
                    }
                    return
                }
                val vault = currentVault() ?: return
                _uiState.update {
                    it.copy(
                        overlay = TemplateListOverlay.CreateExercise(
                            isSubmitting = true,
                            error = null,
                        ),
                    )
                }
                viewModelScope.launch {
                    try {
                        catalogStore.addCustomIfAbsent(vault, validation.normalized)
                        overlayGeneration++
                        _uiState.update {
                            it.copy(overlay = TemplateListOverlay.None)
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        _uiState.update {
                            it.copy(
                                overlay = TemplateListOverlay.CreateExercise(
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

    private fun renameExercise(exerciseId: ExerciseId, rawName: String) {
        val currentOverlay = _uiState.value.overlay as? TemplateListOverlay.ExerciseDetail
        if (currentOverlay?.isSubmitting == true) return

        when (val validation = validateExerciseName(rawName)) {
            is NameValidationResult.Invalid -> {
                _uiState.update {
                    it.copy(
                        overlay = TemplateListOverlay.ExerciseDetail(
                            exerciseId = exerciseId,
                            isSubmitting = false,
                            error = TemplateError.fromValidationError(validation.error),
                        ),
                    )
                }
                return
            }
            is NameValidationResult.Valid -> {
                val vault = currentVault() ?: return
                _uiState.update {
                    it.copy(
                        overlay = TemplateListOverlay.ExerciseDetail(
                            exerciseId = exerciseId,
                            isSubmitting = true,
                            error = null,
                        ),
                    )
                }
                viewModelScope.launch {
                    try {
                        catalogStore.renameExercise(vault, exerciseId, validation.normalized)
                        _uiState.update { state ->
                            val detail = state.overlay as? TemplateListOverlay.ExerciseDetail
                            if (detail != null && detail.exerciseId == exerciseId) {
                                state.copy(
                                    overlay = detail.copy(
                                        isSubmitting = false,
                                        error = null,
                                    ),
                                )
                            } else {
                                state
                            }
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        _uiState.update { state ->
                            val detail = state.overlay as? TemplateListOverlay.ExerciseDetail
                            if (detail != null && detail.exerciseId == exerciseId) {
                                state.copy(
                                    overlay = detail.copy(
                                        isSubmitting = false,
                                        error = TemplateError.fromThrowable(e),
                                    ),
                                )
                            } else {
                                state
                            }
                        }
                    }
                }
            }
        }
    }

    private fun changeExerciseBasis(exerciseId: ExerciseId, mode: WeightMode) {
        val currentOverlay = _uiState.value.overlay as? TemplateListOverlay.ExerciseDetail
        if (currentOverlay?.isSubmitting == true) return
        val vault = currentVault() ?: return
        if (currentOverlay != null && currentOverlay.exerciseId == exerciseId) {
            _uiState.update { state ->
                val detail = state.overlay as? TemplateListOverlay.ExerciseDetail
                if (detail != null && detail.exerciseId == exerciseId) {
                    state.copy(
                        overlay = detail.copy(isSubmitting = true, error = null),
                    )
                } else {
                    state
                }
            }
        }
        viewModelScope.launch {
            try {
                catalogStore.updateDefaultBasis(vault, exerciseId, mode.toWeightBasis())
                _uiState.update { state ->
                    val detail = state.overlay as? TemplateListOverlay.ExerciseDetail
                    if (detail != null && detail.exerciseId == exerciseId) {
                        state.copy(overlay = detail.copy(isSubmitting = false, error = null))
                    } else {
                        state
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { state ->
                    val detail = state.overlay as? TemplateListOverlay.ExerciseDetail
                    if (detail != null && detail.exerciseId == exerciseId) {
                        state.copy(
                            overlay = detail.copy(
                                isSubmitting = false,
                                error = TemplateError.fromThrowable(e),
                            ),
                        )
                    } else {
                        state.copy(error = TemplateError.fromThrowable(e))
                    }
                }
            }
        }
    }

    private fun changeExercisePrimaryMuscle(exerciseId: ExerciseId, muscle: MuscleGroup?) {
        val currentOverlay = _uiState.value.overlay as? TemplateListOverlay.ExerciseDetail
        if (currentOverlay?.isSubmitting == true) return
        val vault = currentVault() ?: return
        if (currentOverlay != null && currentOverlay.exerciseId == exerciseId) {
            _uiState.update { state ->
                val detail = state.overlay as? TemplateListOverlay.ExerciseDetail
                if (detail != null && detail.exerciseId == exerciseId) {
                    state.copy(overlay = detail.copy(isSubmitting = true, error = null))
                } else {
                    state
                }
            }
        }
        viewModelScope.launch {
            try {
                catalogStore.updatePrimaryMuscle(vault, exerciseId, muscle)
                _uiState.update { state ->
                    val detail = state.overlay as? TemplateListOverlay.ExerciseDetail
                    if (detail != null && detail.exerciseId == exerciseId) {
                        state.copy(overlay = detail.copy(isSubmitting = false, error = null))
                    } else {
                        state
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { state ->
                    val detail = state.overlay as? TemplateListOverlay.ExerciseDetail
                    if (detail != null && detail.exerciseId == exerciseId) {
                        state.copy(
                            overlay = detail.copy(
                                isSubmitting = false,
                                error = TemplateError.fromThrowable(e),
                            ),
                        )
                    } else {
                        state.copy(error = TemplateError.fromThrowable(e))
                    }
                }
            }
        }
    }

    private fun addExerciseAlias(exerciseId: ExerciseId, rawAlias: String) {
        val currentOverlay = _uiState.value.overlay as? TemplateListOverlay.ExerciseDetail
        if (currentOverlay?.isSubmitting == true) return

        when (val validation = validateExerciseName(rawAlias)) {
            is NameValidationResult.Invalid -> {
                _uiState.update {
                    it.copy(
                        overlay = TemplateListOverlay.ExerciseDetail(
                            exerciseId = exerciseId,
                            isSubmitting = false,
                            error = TemplateError.fromValidationError(validation.error),
                        ),
                    )
                }
                return
            }
            is NameValidationResult.Valid -> {
                val vault = currentVault() ?: return
                _uiState.update {
                    it.copy(
                        overlay = TemplateListOverlay.ExerciseDetail(
                            exerciseId = exerciseId,
                            isSubmitting = true,
                            error = null,
                        ),
                    )
                }
                viewModelScope.launch {
                    try {
                        catalogStore.addAlias(vault, exerciseId, validation.normalized)
                        _uiState.update { state ->
                            val detail = state.overlay as? TemplateListOverlay.ExerciseDetail
                            if (detail != null && detail.exerciseId == exerciseId) {
                                state.copy(
                                    overlay = detail.copy(
                                        isSubmitting = false,
                                        error = null,
                                    ),
                                )
                            } else {
                                state
                            }
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        _uiState.update { state ->
                            val detail = state.overlay as? TemplateListOverlay.ExerciseDetail
                            if (detail != null && detail.exerciseId == exerciseId) {
                                state.copy(
                                    overlay = detail.copy(
                                        isSubmitting = false,
                                        error = TemplateError.fromThrowable(e),
                                    ),
                                )
                            } else {
                                state
                            }
                        }
                    }
                }
            }
        }
    }

    private fun removeExerciseAlias(exerciseId: ExerciseId, alias: String) {
        val currentOverlay = _uiState.value.overlay as? TemplateListOverlay.ExerciseDetail
        if (currentOverlay?.isSubmitting == true) return
        val vault = currentVault() ?: return
        _uiState.update {
            it.copy(
                overlay = TemplateListOverlay.ExerciseDetail(
                    exerciseId = exerciseId,
                    isSubmitting = true,
                    error = null,
                ),
            )
        }
        viewModelScope.launch {
            try {
                catalogStore.removeAlias(vault, exerciseId, alias)
                _uiState.update { state ->
                    val detail = state.overlay as? TemplateListOverlay.ExerciseDetail
                    if (detail != null && detail.exerciseId == exerciseId) {
                        state.copy(
                            overlay = detail.copy(
                                isSubmitting = false,
                                error = null,
                            ),
                        )
                    } else {
                        state
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { state ->
                    val detail = state.overlay as? TemplateListOverlay.ExerciseDetail
                    if (detail != null && detail.exerciseId == exerciseId) {
                        state.copy(
                            overlay = detail.copy(
                                isSubmitting = false,
                                error = TemplateError.fromThrowable(e),
                            ),
                        )
                    } else {
                        state
                    }
                }
            }
        }
    }

    private fun requestMergeExercise(sourceId: ExerciseId, targetId: ExerciseId) {
        if (sourceId == targetId) return
        val state = _uiState.value
        val currentOverlay = state.overlay as? TemplateListOverlay.ExerciseDetail
        if (currentOverlay?.isSubmitting == true) return
        if (sourceId in state.presetExerciseIds) {
            _uiState.update {
                it.copy(
                    overlay = TemplateListOverlay.ExerciseDetail(
                        exerciseId = sourceId,
                        isSubmitting = false,
                        error = TemplateError.PresetExerciseCannotDelete,
                    ),
                )
            }
            return
        }
        val source = state.exercises.firstOrNull { it.id == sourceId } ?: return
        val target = state.exercises.firstOrNull { it.id == targetId } ?: return
        overlayGeneration++
        _uiState.update {
            it.copy(
                overlay = TemplateListOverlay.ConfirmMergeExercise(
                    sourceId = sourceId,
                    sourceName = source.canonicalName,
                    targetId = targetId,
                    targetName = target.canonicalName,
                ),
            )
        }
    }

    private fun confirmMergeExercise() {
        val state = _uiState.value
        val overlay = state.overlay as? TemplateListOverlay.ConfirmMergeExercise ?: return
        if (overlay.isSubmitting) return
        val vault = currentVault() ?: return
        _uiState.update {
            it.copy(overlay = overlay.copy(isSubmitting = true))
        }
        viewModelScope.launch {
            var previousTemplates: List<TrainingTemplate>? = null
            var templatesUpdated = false
            try {
                previousTemplates = templateStore.load(vault)
                templateStore.replaceExerciseId(vault, overlay.sourceId, overlay.targetId)
                templatesUpdated = true
                catalogStore.mergeExercises(vault, overlay.sourceId, overlay.targetId)
                _uiState.update { current ->
                    val currentMerge = current.overlay as? TemplateListOverlay.ConfirmMergeExercise
                    if (currentMerge != null && currentMerge.sourceId == overlay.sourceId) {
                        overlayGeneration++
                        current.copy(
                            overlay = TemplateListOverlay.ExerciseDetail(
                                exerciseId = overlay.targetId,
                                isSubmitting = false,
                                error = null,
                            ),
                        )
                    } else {
                        current
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (templatesUpdated && previousTemplates != null) {
                    runCatching { templateStore.save(vault, previousTemplates) }
                }
                val mappedError = TemplateError.fromThrowable(e)
                _uiState.update { current ->
                    val currentMerge = current.overlay as? TemplateListOverlay.ConfirmMergeExercise
                    val currentDetail = current.overlay as? TemplateListOverlay.ExerciseDetail
                    val stillSameExercise = (currentMerge != null && currentMerge.sourceId == overlay.sourceId) ||
                        (currentDetail != null && currentDetail.exerciseId == overlay.sourceId)
                    if (!stillSameExercise) {
                        current
                    } else {
                        val sourceStillExists = current.exercises.any { it.id == overlay.sourceId }
                        overlayGeneration++
                        if (sourceStillExists) {
                            current.copy(
                                overlay = TemplateListOverlay.ExerciseDetail(
                                    exerciseId = overlay.sourceId,
                                    isSubmitting = false,
                                    error = mappedError,
                                ),
                            )
                        } else {
                            current.copy(
                                overlay = TemplateListOverlay.None,
                                error = mappedError,
                            )
                        }
                    }
                }
            }
        }
    }

    private fun requestDeleteExercise(exerciseId: ExerciseId) {
        val state = _uiState.value
        if (exerciseId in state.presetExerciseIds) {
            _uiState.update {
                it.copy(
                    overlay = TemplateListOverlay.ExerciseDetail(
                        exerciseId = exerciseId,
                        isSubmitting = false,
                        error = TemplateError.PresetExerciseCannotDelete,
                    ),
                )
            }
            return
        }
        if (exerciseId in state.referencedExerciseIds) {
            _uiState.update {
                it.copy(
                    overlay = TemplateListOverlay.ExerciseDetail(
                        exerciseId = exerciseId,
                        isSubmitting = false,
                        error = TemplateError.ExerciseInUse,
                    ),
                )
            }
            return
        }
        val exercise = state.exercises.firstOrNull { it.id == exerciseId } ?: return
        overlayGeneration++
        _uiState.update {
            it.copy(
                overlay = TemplateListOverlay.ConfirmDeleteExercise(
                    exerciseId = exerciseId,
                    exerciseName = exercise.canonicalName,
                ),
            )
        }
    }

    private fun confirmDeleteExercise() {
        val state = _uiState.value
        val overlay = state.overlay as? TemplateListOverlay.ConfirmDeleteExercise ?: return
        if (overlay.isSubmitting) return
        val vault = currentVault() ?: return
        _uiState.update {
            it.copy(overlay = overlay.copy(isSubmitting = true))
        }
        viewModelScope.launch {
            try {
                catalogStore.deleteExercise(vault, overlay.exerciseId, _uiState.value.referencedExerciseIds)
                _uiState.update { current ->
                    val currentDelete = current.overlay as? TemplateListOverlay.ConfirmDeleteExercise
                    if (currentDelete != null && currentDelete.exerciseId == overlay.exerciseId) {
                        overlayGeneration++
                        current.copy(overlay = TemplateListOverlay.None)
                    } else {
                        current
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { current ->
                    val currentDelete = current.overlay as? TemplateListOverlay.ConfirmDeleteExercise
                    val currentDetail = current.overlay as? TemplateListOverlay.ExerciseDetail
                    val stillSameExercise = (currentDelete != null && currentDelete.exerciseId == overlay.exerciseId) ||
                        (currentDetail != null && currentDetail.exerciseId == overlay.exerciseId)
                    if (stillSameExercise) {
                        overlayGeneration++
                        current.copy(
                            overlay = TemplateListOverlay.ExerciseDetail(
                                exerciseId = overlay.exerciseId,
                                isSubmitting = false,
                                error = TemplateError.fromThrowable(e),
                            ),
                        )
                    } else {
                        current
                    }
                }
            }
        }
    }

    private fun openUnmatchedInbox() {
        val vault = currentVault()
        val cached = vault?.let { unmatchedCache?.get(it) }
        if (cached != null) {
            overlayGeneration++
            _uiState.update {
                it.copy(
                    unmatchedReport = cached,
                    isReordering = false,
                    overlay = TemplateListOverlay.UnmatchedInbox(),
                )
            }
        } else {
            scanUnmatchedVaultItems(openOverlay = true)
        }
    }

    private fun scanUnmatchedVaultItems(openOverlay: Boolean) {
        if (_uiState.value.isLoading) return
        val store = diaryFileStore ?: return
        val vault = currentVault() ?: return
        unmatchedScanJob?.cancel()
        val seq = ++unmatchedScanSeq
        val requestGeneration = overlayGeneration
        _uiState.update { it.copy(isScanningUnmatched = true) }
        unmatchedScanJob = viewModelScope.launch {
            try {
                val state = _uiState.value
                val report = VaultUnmatchedScanner(store).scan(
                    vault = vault,
                    catalog = state.exercises,
                    templates = state.templates,
                )
                if (seq != unmatchedScanSeq) return@launch
                unmatchedCache?.put(vault, report)
                _uiState.update { current ->
                    if (seq != unmatchedScanSeq) return@update current
                    val shouldOpenInbox = openOverlay && requestGeneration == overlayGeneration
                    if (shouldOpenInbox) {
                        overlayGeneration++
                    }
                    current.copy(
                        unmatchedReport = report,
                        isScanningUnmatched = false,
                        isReordering = if (shouldOpenInbox) false else current.isReordering,
                        overlay = if (shouldOpenInbox) {
                            TemplateListOverlay.UnmatchedInbox()
                        } else {
                            current.overlay
                        },
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (seq != unmatchedScanSeq) return@launch
                val mappedError = TemplateError.fromThrowable(e)
                _uiState.update { state ->
                    if (seq != unmatchedScanSeq) return@update state
                    when {
                        state.overlay is TemplateListOverlay.UnmatchedInbox -> state.copy(
                            isScanningUnmatched = false,
                            overlay = TemplateListOverlay.UnmatchedInbox(
                                isSubmitting = false,
                                error = mappedError,
                            ),
                        )
                        openOverlay && requestGeneration == overlayGeneration -> state.copy(
                            isScanningUnmatched = false,
                            error = mappedError,
                        )
                        else -> state.copy(isScanningUnmatched = false)
                    }
                }
            }
        }
    }

    private fun bindUnmatchedExerciseAsAlias(rawName: String, targetExerciseId: ExerciseId) {
        mutateUnmatchedInbox { vault, _, templates ->
            val updatedCatalog = catalogStore.addAlias(vault, targetExerciseId, rawName)
            updatedCatalog to templates
        }
    }

    private fun createExerciseFromUnmatched(rawName: String) {
        mutateUnmatchedInbox { vault, _, templates ->
            val (_, updatedCatalog) = catalogStore.addCustomIfAbsent(vault, rawName)
            updatedCatalog to templates
        }
    }

    private fun bindUnmatchedTagAsTemplateAlias(rawTag: String, targetTemplateId: TrainingTemplateId) {
        mutateUnmatchedInbox { vault, exercises, _ ->
            val updatedTemplates = templateStore.addAlias(vault, targetTemplateId, rawTag)
            exercises to updatedTemplates
        }
    }

    private fun createTemplateFromUnmatched(rawTag: String) {
        mutateUnmatchedInbox { vault, exercises, _ ->
            val (_, updatedTemplates) = templateStore.createTemplate(vault, rawTag)
            exercises to updatedTemplates
        }
    }

    private fun mutateUnmatchedInbox(
        mutation: suspend (
            vault: Vault,
            exercises: List<ExerciseDefinition>,
            templates: List<TrainingTemplate>,
        ) -> Pair<List<ExerciseDefinition>, List<TrainingTemplate>>,
    ) {
        val currentOverlay = _uiState.value.overlay as? TemplateListOverlay.UnmatchedInbox
        if (currentOverlay?.isSubmitting == true) return
        val vault = currentVault() ?: return
        unmatchedScanJob?.cancel()
        unmatchedScanJob = null
        val seq = ++unmatchedScanSeq
        isMutatingUnmatched = true
        _uiState.update {
            it.copy(
                isScanningUnmatched = false,
                overlay = TemplateListOverlay.UnmatchedInbox(
                    isSubmitting = true,
                    error = null,
                ),
            )
        }
        viewModelScope.launch {
            try {
                val snapshot = _uiState.value
                val (updatedCatalog, updatedTemplates) = mutation(
                    vault,
                    snapshot.exercises,
                    snapshot.templates,
                )
                val refreshedReport = diaryFileStore?.let { store ->
                    VaultUnmatchedScanner(store).scan(
                        vault = vault,
                        catalog = updatedCatalog,
                        templates = updatedTemplates,
                    )
                }
                if (refreshedReport != null && seq == unmatchedScanSeq) {
                    unmatchedCache?.put(vault, refreshedReport)
                }
                _uiState.update { state ->
                    val updatedReport = if (refreshedReport != null && seq == unmatchedScanSeq) {
                        refreshedReport
                    } else {
                        state.unmatchedReport
                    }
                    state.copy(
                        unmatchedReport = updatedReport,
                        overlay = if (state.overlay is TemplateListOverlay.UnmatchedInbox) {
                            TemplateListOverlay.UnmatchedInbox(
                                isSubmitting = false,
                                error = null,
                            )
                        } else {
                            state.overlay
                        },
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { state ->
                    if (state.overlay is TemplateListOverlay.UnmatchedInbox) {
                        state.copy(
                            overlay = TemplateListOverlay.UnmatchedInbox(
                                isSubmitting = false,
                                error = TemplateError.fromThrowable(e),
                            ),
                        )
                    } else {
                        state
                    }
                }
            } finally {
                isMutatingUnmatched = false
            }
        }
    }

    private fun clearOverlayError() {
        _uiState.update { state ->
            val updatedOverlay = when (val overlay = state.overlay) {
                is TemplateListOverlay.CreateTemplate -> overlay.copy(error = null)
                is TemplateListOverlay.CreateExercise -> overlay.copy(error = null)
                is TemplateListOverlay.ExerciseDetail -> overlay.copy(error = null)
                is TemplateListOverlay.UnmatchedInbox -> overlay.copy(error = null)
                is TemplateListOverlay.ConfirmDeleteExercise,
                is TemplateListOverlay.ConfirmMergeExercise,
                TemplateListOverlay.None,
                -> overlay
            }
            state.copy(overlay = updatedOverlay)
        }
    }

    private fun updateSearchQuery(query: String) {
        _uiState.update { state ->
            val updatedOverlay = when (val overlay = state.overlay) {
                is TemplateListOverlay.CreateTemplate -> if (overlay.error != null) {
                    overlay.copy(error = null)
                } else {
                    overlay
                }
                is TemplateListOverlay.CreateExercise -> if (overlay.error != null) {
                    overlay.copy(error = null)
                } else {
                    overlay
                }
                is TemplateListOverlay.ExerciseDetail,
                is TemplateListOverlay.ConfirmDeleteExercise,
                is TemplateListOverlay.ConfirmMergeExercise,
                is TemplateListOverlay.UnmatchedInbox,
                TemplateListOverlay.None,
                -> overlay
            }
            state.copy(
                searchQuery = query,
                filteredTemplates = filterTemplates(state.templates, query),
                overlay = updatedOverlay,
            )
        }
    }

    private fun updateExerciseSearchQuery(query: String) {
        _uiState.update { state ->
            state.copy(
                exerciseSearchQuery = query,
                filteredLibraryExercises = filterLibraryExercises(
                    exercises = state.exercises,
                    query = query,
                    filter = state.exerciseFilter,
                    templates = state.templates,
                    presetExerciseIds = state.presetExerciseIds,
                    referencedExerciseIds = state.referencedExerciseIds,
                ),
            )
        }
    }

    private fun selectExerciseFilter(filter: ExerciseLibraryFilter) {
        _uiState.update { state ->
            state.copy(
                exerciseFilter = filter,
                filteredLibraryExercises = filterLibraryExercises(
                    exercises = state.exercises,
                    query = state.exerciseSearchQuery,
                    filter = filter,
                    templates = state.templates,
                    presetExerciseIds = state.presetExerciseIds,
                    referencedExerciseIds = state.referencedExerciseIds,
                ),
            )
        }
    }

    private fun filterTemplates(
        templates: List<TrainingTemplate>,
        query: String,
    ): List<TrainingTemplate> = filterPresetTemplates(templates, query)

    private fun filterPresetTemplates(
        currentTemplates: List<TrainingTemplate>,
        query: String,
    ): List<TrainingTemplate> {
        val existingIds = currentTemplates.mapTo(HashSet()) { it.id }
        val existingKeys = buildSet {
            currentTemplates.forEach { template ->
                add(normalizeLookupKey(template.name))
                template.aliases.forEach { add(normalizeLookupKey(it)) }
            }
        }
        val available = PresetCatalogLoader.templates.filter { preset ->
            preset.id !in existingIds && normalizeLookupKey(preset.name) !in existingKeys
        }
        return if (query.isBlank()) {
            available
        } else {
            CatalogSearchMatcher.searchTemplates(available, query)
        }
    }

    private fun filterLibraryExercises(
        exercises: List<ExerciseDefinition>,
        query: String,
        filter: ExerciseLibraryFilter,
        templates: List<TrainingTemplate>,
        presetExerciseIds: Set<ExerciseId>,
        referencedExerciseIds: Set<ExerciseId>,
    ): List<ExerciseDefinition> {
        val scoped = when (filter) {
            ExerciseLibraryFilter.All -> exercises
            ExerciseLibraryFilter.Custom -> exercises.filter { it.id !in presetExerciseIds }
            ExerciseLibraryFilter.Unused -> exercises.filter { it.id !in referencedExerciseIds }
            is ExerciseLibraryFilter.Muscle -> exercises.filter { it.primaryMuscle == filter.group }
            is ExerciseLibraryFilter.Template -> {
                val ids = templates.firstOrNull { it.id == filter.templateId }
                    ?.exerciseIds
                    ?.toHashSet()
                    ?: emptySet()
                exercises.filter { it.id in ids }
            }
        }
        return if (query.isBlank()) {
            scoped
        } else {
            CatalogSearchMatcher.searchExercises(scoped, query)
        }
    }

    private fun currentVault(): Vault? =
        (vaults.status.value as? VaultStatus.Ready)?.vault ?: activeVault

    companion object {
        fun factory(
            vaults: VaultRepository,
            templateStore: TrainingTemplateStore,
            catalogStore: ExerciseCatalogStore,
            diaryFileStore: DiaryFileStore? = null,
            unmatchedCache: VaultUnmatchedCache? = null,
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                TemplateListViewModel(
                    vaults = vaults,
                    templateStore = templateStore,
                    catalogStore = catalogStore,
                    diaryFileStore = diaryFileStore,
                    unmatchedCache = unmatchedCache,
                )
            }
        }
    }
}
