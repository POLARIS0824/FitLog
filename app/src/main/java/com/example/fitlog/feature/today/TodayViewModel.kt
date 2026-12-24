package com.example.fitlog.feature.today

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.fitlog.core.markdown.DiaryMarkdownFormatter
import com.example.fitlog.core.markdown.DiaryMarkdownParser
import com.example.fitlog.core.model.DiaryDate
import com.example.fitlog.core.model.DiaryDraft
import com.example.fitlog.core.model.ExerciseDefinition
import com.example.fitlog.core.model.ExerciseEntry
import com.example.fitlog.core.model.RepsSpec
import com.example.fitlog.core.model.TrainingFocus
import com.example.fitlog.core.model.TrainingFocusPreset
import com.example.fitlog.core.model.Vault
import com.example.fitlog.core.model.WeightMode
import com.example.fitlog.core.model.WeightUnit
import com.example.fitlog.core.model.mergeIdenticalLoadAndReps
import com.example.fitlog.core.vault.AppPreferencesStore
import com.example.fitlog.core.vault.DiaryFileStore
import com.example.fitlog.core.vault.ExerciseCatalogStore
import com.example.fitlog.core.vault.TrainingTemplateStore
import com.example.fitlog.core.vault.VaultRepository
import com.example.fitlog.core.vault.VaultStatus
import java.time.LocalDate
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class TodayViewModel(
    private val vaults: VaultRepository,
    private val diaryFileStore: DiaryFileStore,
    private val exerciseCatalogStore: ExerciseCatalogStore,
    private val trainingTemplateStore: TrainingTemplateStore = TrainingTemplateStore(),
    private val targetDate: DiaryDate = DiaryDate(LocalDate.now().toString()),
    private val appPreferences: AppPreferencesStore? = null,
) : ViewModel() {
    private val _uiState = MutableStateFlow(
        TodayUiState(draft = DiaryDraft(date = targetDate)),
    )
    val uiState: StateFlow<TodayUiState> = _uiState.asStateFlow()

    private val _navEvents = Channel<TodayNavEvent>(Channel.BUFFERED)
    val navEvents: Flow<TodayNavEvent> = _navEvents.receiveAsFlow()

    private val syncCoordinator = TodayDraftSyncCoordinator(
        diaryFileStore = diaryFileStore,
        scope = viewModelScope,
    )

    private var activeVault: Vault? = null
    private var defaultWeightUnit: WeightUnit = WeightUnit.KG
    private var loadJob: Job? = null
    private var catalogJob: Job? = null
    private var templateJob: Job? = null
    private var diaryObserverJob: Job? = null
    private var pendingDeletionJob: Job? = null

    init {
        if (appPreferences != null) {
            viewModelScope.launch {
                appPreferences.preferences.collect { prefs ->
                    defaultWeightUnit = prefs.defaultWeightUnit
                }
            }
        }
        viewModelScope.launch {
            vaults.status.collectLatest { status ->
                when (status) {
                    is VaultStatus.Ready -> {
                        val changed = activeVault?.id != status.vault.id
                        activeVault = status.vault
                        if (changed || _uiState.value.isLoading) {
                            loadVault(status.vault, resetDraft = changed)
                        }
                    }
                    VaultStatus.Checking -> {
                        _uiState.update { it.copy(isLoading = true) }
                    }
                    VaultStatus.None, is VaultStatus.Unavailable -> {
                        activeVault = null
                        loadJob?.cancel()
                        catalogJob?.cancel()
                        templateJob?.cancel()
                        diaryObserverJob?.cancel()
                        pendingDeletionJob?.cancel()
                        syncCoordinator.reset()
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                hasLoaded = false,
                                catalog = emptyList(),
                                templates = emptyList(),
                                quickEditor = QuickEditorState.Hidden,
                                overlay = TodayOverlay.None,
                                pendingDeletion = null,
                                hasExternalConflict = false,
                            )
                        }
                    }
                }
            }
        }
    }

    // ---- Action Dispatch ----

    fun onAction(action: TodayAction) {
        when (action) {
            TodayAction.Back,
            TodayAction.ChangeVault,
            -> Unit
            TodayAction.OpenTemplateManagement -> openTemplateManagement()
            TodayAction.OpenCurrentTemplateEdit -> openCurrentTemplateEdit()
            TodayAction.SetRestDay -> setRestDay()
            TodayAction.CompleteEditing -> completeEditing()
            TodayAction.OpenFocusPicker -> openFocusPicker()
            TodayAction.OpenMarkdownSource -> openMarkdownSource()
            TodayAction.RequestDeleteTodayRecord -> requestDeleteTodayRecord()
            TodayAction.CloseOverlay -> closeOverlay()
            TodayAction.ConfirmOverlayAction -> confirmOverlayAction()
            is TodayAction.SelectFocusPreset -> selectFocusPreset(action.preset)
            is TodayAction.SubmitCustomFocus -> selectCustomFocus(action.label)
            is TodayAction.ApplyFocusWithImport -> applyFocus(action.focus, importExercises = true)
            is TodayAction.ApplyFocusOnly -> applyFocus(action.focus, importExercises = false)
            TodayAction.SwitchFromRestToTraining -> switchFromRestToTraining()
            TodayAction.ClearRestDay -> clearRestDay()
            TodayAction.AddExercise -> addExercise()
            is TodayAction.SelectExercise -> selectExercise(action.localId)
            is TodayAction.SelectGroup -> selectExercise(action.localId, action.groupIndex)
            is TodayAction.RemoveGroup -> removeSetGroup(action.localId, action.groupIndex)
            is TodayAction.DeleteExercise -> deleteExercise(action.localId)
            TodayAction.UndoDelete -> undoDeleteExercise()
            TodayAction.DismissPendingDeletion -> dismissPendingDeletion()
            is TodayAction.SetExercisePickerOpen -> setExercisePickerOpen(action.open)
            is TodayAction.ReplaceActiveExercise -> replaceActiveExercise(action.definition)
            is TodayAction.SelectLoadMode -> setActiveLoadMode(action.mode)
            is TodayAction.FocusField -> focusField(action.field)
            TodayAction.AddSetGroup -> addSetGroup()
            is TodayAction.InputDigit -> inputDigit(action.digit)
            TodayAction.InputDecimal -> inputDecimal()
            TodayAction.Backspace -> backspace()
            TodayAction.ClearField -> clearActiveField()
            is TodayAction.StepField -> stepActiveField(action.direction)
            TodayAction.DismissKeyboard -> dismissKeyboard()
            is TodayAction.UpdateNote -> updateNote(action.text)
            TodayAction.NoteFocusLost -> flushPendingSave()
            TodayAction.ClearNote -> clearNote()
            TodayAction.ClearError -> clearError()
            TodayAction.RetryLoad -> retryLoad()
            TodayAction.ReloadExternalConflict -> reloadExternalConflict()
            TodayAction.ForceOverwriteConflict -> forceOverwriteConflict()
        }
    }

    fun retryLoad() {
        val vault = currentVault() ?: return
        loadVault(vault, resetDraft = false)
    }

    fun completeEditing() {
        dismissKeyboard()
    }

    fun openTemplateManagement() {
        var merged = false
        _uiState.update { state ->
            val (nextExercises, didMerge) = mergeActiveExerciseIfNeeded(state)
            if (didMerge) merged = true
            state.copy(
                draft = if (didMerge) state.draft.copy(exercises = nextExercises) else state.draft,
                quickEditor = QuickEditorState.Hidden,
                overlay = TodayOverlay.None,
            )
        }
        if (merged || syncCoordinator.hasPendingSave()) {
            persistDraftImmediate()
        }
        _navEvents.trySend(TodayNavEvent.OpenTemplateManagement)
    }

    fun openCurrentTemplateEdit() {
        var merged = false
        var targetEvent: TodayNavEvent = TodayNavEvent.OpenTemplateManagement
        _uiState.update { state ->
            val (nextExercises, didMerge) = mergeActiveExerciseIfNeeded(state)
            if (didMerge) merged = true
            targetEvent = state.activeTemplate?.let { TodayNavEvent.OpenTemplateEdit(it.id) }
                ?: TodayNavEvent.OpenTemplateManagement
            state.copy(
                draft = if (didMerge) state.draft.copy(exercises = nextExercises) else state.draft,
                quickEditor = QuickEditorState.Hidden,
                overlay = TodayOverlay.None,
            )
        }
        if (merged || syncCoordinator.hasPendingSave()) {
            persistDraftImmediate()
        }
        _navEvents.trySend(targetEvent)
    }

    fun refreshFromDiskIfChanged() {
        if (!_uiState.value.hasLoaded) return
        val vault = currentVault() ?: return
        syncCoordinator.refreshFromDiskIfChanged(
            vault = vault,
            date = _uiState.value.draft.date,
            isBusy = _uiState.value.isLoading || loadJob?.isActive == true,
            hasExternalConflict = _uiState.value.hasExternalConflict,
            resolveCatalog = { resolveCatalogForSync(vault) },
            onHydrated = ::applyHydratedDraft,
        )
    }

    // ---- Focus & Day State ----

    fun openFocusPicker() {
        if (!_uiState.value.hasLoaded) return
        var merged = false
        _uiState.update { state ->
            val (nextExercises, didMerge) = mergeActiveExerciseIfNeeded(state)
            if (didMerge) merged = true
            state.copy(
                draft = if (didMerge) state.draft.copy(exercises = nextExercises) else state.draft,
                quickEditor = QuickEditorState.Hidden,
                overlay = TodayOverlay.FocusPicker,
            )
        }
        if (merged) persistDraftImmediate()
    }

    fun openMarkdownSource() {
        if (!_uiState.value.hasLoaded) return
        var merged = false
        var draftSnapshot = _uiState.value.draft
        _uiState.update { state ->
            val (nextExercises, didMerge) = mergeActiveExerciseIfNeeded(state)
            if (didMerge) merged = true
            val nextDraft = if (didMerge) state.draft.copy(exercises = nextExercises) else state.draft
            draftSnapshot = nextDraft
            state.copy(
                draft = nextDraft,
                quickEditor = QuickEditorState.Hidden,
            )
        }
        if (merged || syncCoordinator.hasPendingSave()) {
            persistDraftImmediate()
        }
        val vault = currentVault()
        viewModelScope.launch {
            syncCoordinator.awaitPendingSave()
            val raw = if (vault != null) {
                runCatching { diaryFileStore.readRaw(vault, draftSnapshot.date) }.getOrNull()
            } else {
                null
            }
            val content = raw ?: DiaryMarkdownFormatter.formatDraft(draftSnapshot)
            val warnings = DiaryMarkdownParser.parse(
                date = draftSnapshot.date,
                raw = content,
                catalog = _uiState.value.catalog,
            ).parseWarnings
            _uiState.update { state ->
                state.copy(
                    overlay = TodayOverlay.MarkdownSource(
                        fileName = "${draftSnapshot.date.iso}.md",
                        content = content,
                        warnings = warnings,
                    ),
                )
            }
        }
    }

    fun closeOverlay() {
        _uiState.update { it.copy(overlay = TodayOverlay.None) }
    }

    fun selectFocusPreset(preset: TrainingFocusPreset) {
        applyFocus(TrainingFocus.Preset(preset), importExercises = false)
    }

    fun selectCustomFocus(rawLabel: String) {
        val trimmed = rawLabel.trim()
        if (trimmed.isEmpty()) return
        applyFocus(TrainingFocus.Custom(trimmed), importExercises = false)
    }

    fun applyFocus(focus: TrainingFocus, importExercises: Boolean) {
        if (!_uiState.value.hasLoaded) return
        val normalizedFocus = when (focus) {
            is TrainingFocus.Preset -> focus
            is TrainingFocus.Custom -> {
                val trimmed = focus.label.trim()
                if (trimmed.isEmpty()) return
                TrainingFocus.Custom(trimmed)
            }
        }
        var shouldPersist = false
        var cancelPendingDeletion = false
        _uiState.update { state ->
            if (normalizedFocus.isRestDay) {
                if (state.draft.exercises.isNotEmpty()) {
                    state.copy(
                        quickEditor = QuickEditorState.Hidden,
                        overlay = TodayOverlay.ConfirmSwitchToRestDay(
                            currentCount = state.draft.exercises.size,
                        ),
                        error = null,
                    )
                } else {
                    shouldPersist = true
                    cancelPendingDeletion = true
                    state.copy(
                        draft = state.draft.copy(
                            focus = TrainingFocus.REST,
                            exercises = emptyList(),
                        ),
                        overlay = TodayOverlay.None,
                        quickEditor = QuickEditorState.Hidden,
                        pendingDeletion = null,
                        error = null,
                    )
                }
            } else if (importExercises) {
                val defs = state.exercisesForFocus(normalizedFocus)
                if (defs.isNotEmpty() && state.draft.exercises.isNotEmpty() && state.draft.focus != normalizedFocus) {
                    state.copy(
                        quickEditor = QuickEditorState.Hidden,
                        overlay = TodayOverlay.ConfirmReplaceExercises(
                            targetFocus = normalizedFocus,
                            currentCount = state.draft.exercises.size,
                            importCount = defs.size,
                        ),
                        error = null,
                    )
                } else {
                    val nextExercises = if (defs.isNotEmpty()) {
                        if (state.draft.focus == normalizedFocus && state.draft.exercises.isNotEmpty()) {
                            val existingIds = state.draft.exercises.mapTo(HashSet()) { it.exerciseId }
                            val missing = defs.filterNot { it.id in existingIds }
                                .map { it.toDefaultEntry(defaultWeightUnit) }
                            state.draft.exercises + missing
                        } else {
                            defs.map { it.toDefaultEntry(defaultWeightUnit) }
                        }
                    } else {
                        state.draft.exercises
                    }
                    shouldPersist = true
                    cancelPendingDeletion = true
                    state.copy(
                        draft = state.draft.copy(
                            focus = normalizedFocus,
                            exercises = nextExercises,
                        ),
                        overlay = TodayOverlay.None,
                        quickEditor = state.quickEditor.withPickerClosed(),
                        pendingDeletion = null,
                        error = null,
                    )
                }
            } else {
                shouldPersist = true
                state.copy(
                    draft = state.draft.copy(focus = normalizedFocus),
                    overlay = TodayOverlay.None,
                    quickEditor = state.quickEditor.withPickerClosed(),
                    error = null,
                )
            }
        }
        if (cancelPendingDeletion) {
            pendingDeletionJob?.cancel()
        }
        if (shouldPersist) {
            persistDraftImmediate()
        }
    }

    fun confirmOverlayAction() {
        if (!_uiState.value.hasLoaded) return
        var shouldPersist = false
        _uiState.update { state ->
            when (val overlay = state.overlay) {
                is TodayOverlay.ConfirmReplaceExercises -> {
                    val defs = state.exercisesForFocus(overlay.targetFocus)
                    val nextExercises = defs.map { it.toDefaultEntry(defaultWeightUnit) }
                    shouldPersist = true
                    state.copy(
                        draft = state.draft.copy(
                            focus = overlay.targetFocus,
                            exercises = nextExercises,
                        ),
                        overlay = TodayOverlay.None,
                        quickEditor = QuickEditorState.Hidden,
                        pendingDeletion = null,
                        error = null,
                    )
                }
                is TodayOverlay.ConfirmSwitchToRestDay -> {
                    shouldPersist = true
                    state.copy(
                        draft = state.draft.copy(
                            focus = TrainingFocus.REST,
                            exercises = emptyList(),
                        ),
                        overlay = TodayOverlay.None,
                        quickEditor = QuickEditorState.Hidden,
                        pendingDeletion = null,
                        error = null,
                    )
                }
                is TodayOverlay.ConfirmDeleteTodayRecord -> {
                    shouldPersist = true
                    state.copy(
                        draft = state.draft.copy(
                            focus = null,
                            exercises = emptyList(),
                            note = "",
                        ),
                        overlay = TodayOverlay.None,
                        quickEditor = QuickEditorState.Hidden,
                        pendingDeletion = null,
                        error = null,
                    )
                }
                TodayOverlay.None,
                TodayOverlay.FocusPicker,
                is TodayOverlay.MarkdownSource,
                -> state
            }
        }
        if (shouldPersist) {
            pendingDeletionJob?.cancel()
            persistDraftImmediate()
        }
    }

    fun requestDeleteTodayRecord() {
        if (!_uiState.value.hasLoaded) return
        _uiState.update { state ->
            val draft = state.draft
            val hasManagedContent = draft.focus != null ||
                draft.exercises.isNotEmpty() ||
                draft.note.isNotBlank()
            if (!hasManagedContent) return@update state
            state.copy(
                quickEditor = QuickEditorState.Hidden,
                overlay = TodayOverlay.ConfirmDeleteTodayRecord(
                    exerciseCount = draft.exercises.size,
                    hasNote = draft.note.isNotBlank(),
                ),
                error = null,
            )
        }
    }

    fun setRestDay() {
        applyFocus(TrainingFocus.REST, importExercises = false)
    }

    fun switchFromRestToTraining() {
        if (!_uiState.value.hasLoaded) return
        _uiState.update { state ->
            state.copy(
                quickEditor = QuickEditorState.Hidden,
                overlay = TodayOverlay.FocusPicker,
                error = null,
            )
        }
    }

    fun clearRestDay() {
        if (!_uiState.value.hasLoaded) return
        var changed = false
        _uiState.update { state ->
            if (!state.draft.isRestDay) return@update state
            changed = true
            state.copy(
                draft = state.draft.copy(focus = null),
                quickEditor = QuickEditorState.Hidden,
                overlay = TodayOverlay.None,
                error = null,
            )
        }
        if (changed) {
            persistDraftImmediate()
        }
    }

    // ---- Exercises & Set Groups ----

    fun addExercise() {
        if (!_uiState.value.hasLoaded) return
        var added = false
        var merged = false
        var navEvent: TodayNavEvent? = null
        _uiState.update { state ->
            if (state.draft.focus == null || state.draft.isRestDay) {
                return@update state.copy(
                    quickEditor = QuickEditorState.Hidden,
                    overlay = TodayOverlay.FocusPicker,
                )
            }
            val pool = if (state.activeTemplate == null) {
                state.suggestedExercises.ifEmpty { state.catalog }
            } else {
                state.suggestedExercises
            }
            val candidate = pool.firstOrNull { def ->
                state.draft.exercises.none { it.exerciseId == def.id }
            } ?: pool.firstOrNull()
            if (candidate == null) {
                val (nextExercises, didMerge) = mergeActiveExerciseIfNeeded(state)
                if (didMerge) merged = true
                navEvent = state.activeTemplate?.let { TodayNavEvent.OpenTemplateEdit(it.id) }
                    ?: TodayNavEvent.OpenTemplateManagement
                return@update state.copy(
                    draft = if (didMerge) state.draft.copy(exercises = nextExercises) else state.draft,
                    quickEditor = QuickEditorState.Hidden,
                    overlay = TodayOverlay.None,
                )
            }
            val (baseExercises, _) = mergeActiveExerciseIfNeeded(state)
            val entry = candidate.toDefaultEntry(defaultWeightUnit)
            added = true
            val nextDraft = state.draft.copy(
                exercises = baseExercises + entry,
            )
            state.copy(
                draft = nextDraft,
                quickEditor = QuickEditorState.Active(
                    exerciseId = entry.localId,
                    groupIndex = 0,
                    field = EntryField.WEIGHT,
                    input = FieldInput.Pristine(entry.groups.first().formatField(EntryField.WEIGHT)),
                ),
                overlay = TodayOverlay.None,
                pendingDeletion = null,
            )
        }
        if (added) {
            pendingDeletionJob?.cancel()
            persistDraftImmediate()
        } else if (navEvent != null) {
            if (merged || syncCoordinator.hasPendingSave()) {
                persistDraftImmediate()
            }
            _navEvents.trySend(navEvent)
        }
    }

    fun selectExercise(localId: String, groupIndex: Int? = null) {
        if (!_uiState.value.hasLoaded) return
        val current = _uiState.value
        val active = current.activeEditor
        val isSameSelection = current.isKeyboardVisible &&
            active?.exerciseId == localId &&
            (groupIndex == null || active.groupIndex == groupIndex)
        if (isSameSelection) {
            dismissKeyboard()
            return
        }
        var merged = false
        _uiState.update { state ->
            val prevActiveId = state.activeEditor?.exerciseId
            val trackedForSameExercise = if (prevActiveId == localId) groupIndex else null
            val (nextExercises, didMerge, mappedTrackedIdx) = mergeExerciseGroups(
                exercises = state.draft.exercises,
                targetExerciseId = prevActiveId,
                trackedIndex = trackedForSameExercise,
            )
            if (didMerge) merged = true
            val entry = nextExercises.firstOrNull { it.localId == localId } ?: return@update state
            val resolvedIndex = if (prevActiveId == localId && groupIndex != null) {
                mappedTrackedIdx
            } else {
                groupIndex ?: entry.groups.lastIndex
            }
            val targetIdx = resolvedIndex.coerceIn(0, entry.groups.lastIndex)
            val group = entry.groups[targetIdx]
            state.copy(
                draft = if (didMerge) state.draft.copy(exercises = nextExercises) else state.draft,
                quickEditor = QuickEditorState.Active(
                    exerciseId = entry.localId,
                    groupIndex = targetIdx,
                    field = EntryField.WEIGHT,
                    input = FieldInput.Pristine(group.formatField(EntryField.WEIGHT)),
                ),
                overlay = TodayOverlay.None,
            )
        }
        if (merged) persistDraftImmediate()
    }

    fun removeSetGroup(localId: String, groupIndex: Int) {
        if (!_uiState.value.hasLoaded) return
        var changed = false
        _uiState.update { state ->
            val target = state.draft.exercises.firstOrNull { it.localId == localId } ?: return@update state
            if (target.groups.size <= 1 || groupIndex !in target.groups.indices) return@update state
            val updatedGroups = target.groups.toMutableList().apply { removeAt(groupIndex) }
            val updatedExercises = state.draft.exercises.map { entry ->
                if (entry.localId == localId) entry.copy(groups = updatedGroups) else entry
            }
            changed = true
            val editor = state.quickEditor
            val nextEditor = if (editor is QuickEditorState.Active && editor.exerciseId == localId) {
                when {
                    groupIndex < editor.groupIndex -> editor.copy(groupIndex = editor.groupIndex - 1)
                    groupIndex == editor.groupIndex -> {
                        val nextIdx = editor.groupIndex.coerceAtMost(updatedGroups.lastIndex)
                        editor.copy(
                            groupIndex = nextIdx,
                            input = FieldInput.Pristine(updatedGroups[nextIdx].formatField(editor.field)),
                        )
                    }
                    else -> editor
                }
            } else {
                editor
            }
            state.copy(
                draft = state.draft.copy(exercises = updatedExercises),
                quickEditor = nextEditor,
            )
        }
        if (changed) persistDraftImmediate()
    }

    fun addSetGroup() {
        if (!_uiState.value.hasLoaded) return
        var changed = false
        _uiState.update { state ->
            val editor = state.activeEditor ?: return@update state
            val entry = state.activeExercise ?: return@update state
            val currentGroup = state.activeGroup ?: entry.groups.lastOrNull() ?: return@update state
            val nextReps = when (val reps = currentGroup.reps) {
                is RepsSpec.PerSet -> RepsSpec.Uniform(reps.counts.lastOrNull() ?: 1)
                is RepsSpec.Uniform -> reps
            }
            val nextGroup = currentGroup.copy(reps = nextReps, sets = 1)
            val updatedGroups = entry.groups + nextGroup
            val updatedExercises = state.draft.exercises.map { item ->
                if (item.localId == entry.localId) item.copy(groups = updatedGroups) else item
            }
            changed = true
            state.copy(
                draft = state.draft.copy(exercises = updatedExercises),
                quickEditor = editor.copy(
                    groupIndex = updatedGroups.lastIndex,
                    input = FieldInput.Pristine(nextGroup.formatField(editor.field)),
                ),
            )
        }
        if (changed) persistDraftImmediate()
    }

    fun deleteExercise(localId: String) {
        if (!_uiState.value.hasLoaded) return
        var changed = false
        _uiState.update { state ->
            val index = state.draft.exercises.indexOfFirst { it.localId == localId }
            if (index < 0) return@update state
            val removed = state.draft.exercises[index]
            val remaining = state.draft.exercises.toMutableList().apply { removeAt(index) }
            changed = true
            val editor = state.quickEditor
            val nextEditor = if (editor is QuickEditorState.Active && editor.exerciseId == localId) {
                QuickEditorState.Hidden
            } else {
                editor.withPickerClosed()
            }
            state.copy(
                draft = state.draft.copy(exercises = remaining),
                quickEditor = nextEditor,
                pendingDeletion = PendingExerciseDeletion(
                    entry = removed,
                    originalIndex = index,
                ),
            )
        }
        if (changed) {
            schedulePendingDeletionDismiss()
            persistDraftImmediate()
        }
    }

    fun undoDeleteExercise() {
        if (!_uiState.value.hasLoaded) return
        var changed = false
        _uiState.update { state ->
            val pending = state.pendingDeletion ?: return@update state
            val insertIdx = pending.originalIndex.coerceIn(0, state.draft.exercises.size)
            val restored = state.draft.exercises.toMutableList().apply { add(insertIdx, pending.entry) }
            changed = true
            state.copy(
                draft = state.draft.copy(exercises = restored),
                pendingDeletion = null,
            )
        }
        if (changed) {
            pendingDeletionJob?.cancel()
            persistDraftImmediate()
        }
    }

    fun dismissPendingDeletion() {
        pendingDeletionJob?.cancel()
        _uiState.update { it.copy(pendingDeletion = null) }
    }

    // ---- Keyboard & Exercise Picker ----

    fun setExercisePickerOpen(open: Boolean) {
        _uiState.update { state ->
            val editor = state.activeEditor ?: return@update state
            state.copy(quickEditor = editor.copy(isExercisePickerOpen = open))
        }
    }

    fun replaceActiveExercise(definition: ExerciseDefinition) {
        if (!_uiState.value.hasLoaded) return
        var changed = false
        _uiState.update { state ->
            val editor = state.activeEditor ?: return@update state
            val entry = state.activeExercise ?: return@update state
            val updatedGroups = entry.groups.map { it.withDefaultBasis(definition.defaultBasis, defaultWeightUnit) }
            val updated = entry.copy(
                exerciseId = definition.id,
                canonicalName = definition.canonicalName,
                groups = updatedGroups,
                sourceName = null,
            )
            val updatedExercises = state.draft.exercises.map { item ->
                if (item.localId == entry.localId) updated else item
            }
            changed = true
            state.copy(
                draft = state.draft.copy(exercises = updatedExercises),
                quickEditor = editor.copy(
                    input = FieldInput.Pristine(updatedGroups[editor.groupIndex].formatField(editor.field)),
                    isExercisePickerOpen = false,
                ),
            )
        }
        if (changed) persistDraftImmediate()
    }

    fun setActiveLoadMode(mode: WeightMode) {
        if (!_uiState.value.hasLoaded) return
        var changed = false
        _uiState.update { state ->
            val editor = state.activeEditor ?: return@update state
            val entry = state.activeExercise ?: return@update state
            val group = state.activeGroup ?: return@update state
            val nextGroup = group.withLoadMode(mode, defaultWeightUnit)
            val updatedGroups = entry.groups.toMutableList().apply { set(editor.groupIndex, nextGroup) }
            val updatedExercises = state.draft.exercises.map { item ->
                if (item.localId == entry.localId) item.copy(groups = updatedGroups) else item
            }
            changed = true
            state.copy(
                draft = state.draft.copy(exercises = updatedExercises),
                quickEditor = editor.copy(
                    input = FieldInput.Pristine(nextGroup.formatField(editor.field)),
                ),
            )
        }
        if (changed) persistDraftImmediate()
    }

    fun focusField(field: EntryField) {
        if (!_uiState.value.hasLoaded) return
        _uiState.update { state ->
            val editor = state.activeEditor ?: return@update state
            val group = state.activeGroup ?: return@update state
            state.copy(
                quickEditor = editor.copy(
                    field = field,
                    input = FieldInput.Pristine(group.formatField(field)),
                ),
            )
        }
    }

    fun inputDigit(digit: Char) {
        if (!digit.isDigit()) return
        mutateActiveBuffer { input, field ->
            val current = input.text
            val base = if (input is FieldInput.Pristine || current == "0") "" else current
            val candidate = base + digit
            val maxLen = if (field == EntryField.WEIGHT) 6 else 3
            val rawNext = if (candidate.length > maxLen) current else candidate
            val next = when (field) {
                EntryField.SETS -> {
                    val parsed = rawNext.toIntOrNull()
                    if (parsed != null && parsed > 99) "99" else rawNext
                }
                else -> rawNext
            }
            FieldInput.Editing(next)
        }
    }

    fun inputDecimal() {
        mutateActiveBuffer { input, field ->
            if (field != EntryField.WEIGHT) return@mutateActiveBuffer input
            val base = if (input is FieldInput.Pristine) "0" else input.text.ifEmpty { "0" }
            val next = if ('.' in base) base else "$base."
            FieldInput.Editing(next)
        }
    }

    fun backspace() {
        mutateActiveBuffer { input, field ->
            val current = input.text
            if (current.length <= 1) {
                if (field == EntryField.WEIGHT) {
                    FieldInput.Pristine("0")
                } else {
                    FieldInput.Pristine("1")
                }
            } else {
                FieldInput.Editing(current.dropLast(1))
            }
        }
    }

    fun clearActiveField() {
        mutateActiveBuffer { _, field ->
            FieldInput.Pristine(if (field == EntryField.WEIGHT) "0" else "1")
        }
    }

    fun stepActiveField(direction: Int) {
        if (!_uiState.value.hasLoaded) return
        var changed = false
        _uiState.update { state ->
            val editor = state.activeEditor ?: return@update state
            val entry = state.activeExercise ?: return@update state
            val group = state.activeGroup ?: return@update state
            val updatedGroup = group.stepped(editor.field, direction, defaultWeightUnit)
            val updatedGroups = entry.groups.toMutableList().apply { set(editor.groupIndex, updatedGroup) }
            val updatedExercises = state.draft.exercises.map { item ->
                if (item.localId == entry.localId) item.copy(groups = updatedGroups) else item
            }
            changed = true
            state.copy(
                draft = state.draft.copy(exercises = updatedExercises),
                quickEditor = editor.copy(
                    input = FieldInput.Pristine(updatedGroup.formatField(editor.field)),
                ),
            )
        }
        if (changed) persistDraftImmediate()
    }

    fun dismissKeyboard() {
        if (!_uiState.value.hasLoaded) return
        if (_uiState.value.quickEditor is QuickEditorState.Hidden) {
            flushPendingSave()
            return
        }
        _uiState.update { state ->
            val (nextExercises, didMerge) = mergeActiveExerciseIfNeeded(state)
            state.copy(
                draft = if (didMerge) state.draft.copy(exercises = nextExercises) else state.draft,
                quickEditor = QuickEditorState.Hidden,
            )
        }
        persistDraftImmediate()
    }

    fun updateNote(text: String) {
        if (!_uiState.value.hasLoaded) return
        _uiState.update { state ->
            state.copy(draft = state.draft.copy(note = text))
        }
        persistDraftDebounced()
    }

    fun flushPendingSave() {
        if (!_uiState.value.hasLoaded) return
        val vault = currentVault() ?: return
        syncCoordinator.flushIfPending(
            vault = vault,
            draft = _uiState.value.draft,
            resolveCatalog = { resolveCatalogForSync(vault) },
            onMerged = ::applyHydratedDraft,
            onConflict = { _uiState.update { it.copy(hasExternalConflict = true) } },
            onError = ::reportError,
        )
    }

    fun reloadExternalConflict() {
        val vault = currentVault() ?: return
        val date = _uiState.value.draft.date
        _uiState.update { it.copy(hasExternalConflict = false) }
        viewModelScope.launch {
            try {
                val diskRaw = diaryFileStore.readRaw(vault, date)
                val catalog = resolveCatalogForSync(vault)
                val hydrated = if (diskRaw != null) {
                    DiaryMarkdownParser.parse(date, diskRaw, catalog)
                } else {
                    DiaryDraft(date = date)
                }
                syncCoordinator.markLoaded(diskRaw)
                applyHydratedDraft(hydrated)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                reportError(e)
            }
        }
    }

    fun forceOverwriteConflict() {
        val vault = currentVault() ?: return
        _uiState.update { it.copy(hasExternalConflict = false) }
        syncCoordinator.scheduleSave(
            vault = vault,
            draft = _uiState.value.draft,
            debounceMs = 0L,
            forceOverwrite = true,
            resolveCatalog = { resolveCatalogForSync(vault) },
            onMerged = ::applyHydratedDraft,
            onError = ::reportError,
        )
    }

    fun clearNote() {
        if (!_uiState.value.hasLoaded) return
        _uiState.update { state ->
            state.copy(draft = state.draft.copy(note = ""))
        }
        persistDraftImmediate()
    }

    fun clearError() {
        _uiState.update { it.copy(error = null) }
    }

    // ---- Internal orchestration ----

    private inline fun mutateActiveBuffer(
        transform: (input: FieldInput, field: EntryField) -> FieldInput,
    ) {
        if (!_uiState.value.hasLoaded) return
        var changed = false
        _uiState.update { state ->
            val editor = state.activeEditor ?: return@update state
            val entry = state.activeExercise ?: return@update state
            val group = state.activeGroup ?: return@update state
            val nextInput = transform(editor.input, editor.field)
            val nextGroup = group.withFieldBuffer(editor.field, nextInput.text, defaultWeightUnit)
            val updatedGroups = entry.groups.toMutableList().apply { set(editor.groupIndex, nextGroup) }
            val updatedExercises = state.draft.exercises.map { item ->
                if (item.localId == entry.localId) item.copy(groups = updatedGroups) else item
            }
            changed = true
            state.copy(
                draft = state.draft.copy(exercises = updatedExercises),
                quickEditor = editor.copy(input = nextInput),
            )
        }
        if (changed) persistDraftDebounced()
    }

    private fun schedulePendingDeletionDismiss() {
        pendingDeletionJob?.cancel()
        pendingDeletionJob = viewModelScope.launch {
            delay(PENDING_DELETION_TIMEOUT_MS)
            _uiState.update { it.copy(pendingDeletion = null) }
        }
    }

    private fun currentVault(): Vault? =
        (vaults.status.value as? VaultStatus.Ready)?.vault ?: activeVault

    private fun reportError(error: Throwable) {
        _uiState.update { it.copy(error = TodayError.fromThrowable(error)) }
    }

    private fun persistDraftImmediate() {
        persistDraft(debounceMs = 0L)
    }

    private fun persistDraftDebounced() {
        persistDraft(debounceMs = 300L)
    }

    private suspend fun resolveCatalogForSync(vault: Vault): List<ExerciseDefinition> =
        _uiState.value.catalog.ifEmpty {
            runCatching { exerciseCatalogStore.ensureInitialized(vault) }
                .getOrDefault(ExerciseCatalogStore.DEFAULT_EXERCISES)
        }

    override fun onCleared() {
        val state = _uiState.value
        val vault = currentVault()
        if (state.hasLoaded && vault != null) {
            syncCoordinator.flushDetachedIfPending(vault, state.draft)
        }
        super.onCleared()
    }

    private fun applyHydratedDraft(hydrated: DiaryDraft) {
        _uiState.update { state ->
            val usedOldIds = HashSet<String>()
            val stabilizedExercises = hydrated.exercises.mapIndexed { index, incoming ->
                val matched = state.draft.exercises.firstOrNull { old ->
                    old.localId !in usedOldIds &&
                        ((incoming.sourceLineIndex != null && old.sourceLineIndex == incoming.sourceLineIndex) ||
                            (old.exerciseId == incoming.exerciseId && state.draft.exercises.getOrNull(index)?.localId == old.localId))
                } ?: state.draft.exercises.firstOrNull { old ->
                    old.localId !in usedOldIds && old.exerciseId == incoming.exerciseId
                }
                if (matched != null) {
                    usedOldIds += matched.localId
                    incoming.copy(localId = matched.localId)
                } else {
                    incoming
                }
            }
            val stabilizedDraft = hydrated.copy(exercises = stabilizedExercises)
            val currentEditor = state.activeEditor
            val activeEntry = currentEditor?.let { editor ->
                stabilizedDraft.exercises.firstOrNull { it.localId == editor.exerciseId }
            }
            val nextEditor = if (
                currentEditor != null &&
                (activeEntry == null || currentEditor.groupIndex !in activeEntry.groups.indices)
            ) {
                QuickEditorState.Hidden
            } else {
                state.quickEditor
            }
            state.copy(
                draft = stabilizedDraft,
                quickEditor = nextEditor,
                pendingDeletion = null,
                hasExternalConflict = false,
            )
        }
    }

    private fun persistDraft(debounceMs: Long) {
        if (!_uiState.value.hasLoaded) return
        val vault = currentVault() ?: return
        syncCoordinator.scheduleSave(
            vault = vault,
            draft = _uiState.value.draft,
            debounceMs = debounceMs,
            resolveCatalog = { resolveCatalogForSync(vault) },
            onMerged = ::applyHydratedDraft,
            onConflict = { _uiState.update { it.copy(hasExternalConflict = true) } },
            onError = ::reportError,
        )
    }

    private fun loadVault(vault: Vault, resetDraft: Boolean) {
        val today = targetDate
        if (resetDraft) {
            syncCoordinator.reset()
            pendingDeletionJob?.cancel()
            _uiState.update {
                it.copy(
                    vaultName = vault.name,
                    isLoading = true,
                    hasLoaded = false,
                    draft = DiaryDraft(date = today),
                    quickEditor = QuickEditorState.Hidden,
                    overlay = TodayOverlay.None,
                    pendingDeletion = null,
                    error = null,
                    hasExternalConflict = false,
                )
            }
        } else {
            syncCoordinator.cancelRefresh()
            if (!_uiState.value.hasLoaded) {
                _uiState.update {
                    it.copy(
                        vaultName = vault.name,
                        isLoading = true,
                        error = null,
                    )
                }
            }
        }

        loadJob?.cancel()
        catalogJob?.cancel()
        templateJob?.cancel()
        diaryObserverJob?.cancel()

        loadJob = viewModelScope.launch {
            try {
                val catalog = exerciseCatalogStore.ensureInitialized(vault)
                val templates = trainingTemplateStore.ensureInitialized(vault, catalog)
                val raw = diaryFileStore.readRaw(vault, today)
                val hydrated = if (raw != null) {
                    DiaryMarkdownParser.parse(today, raw, catalog)
                } else {
                    DiaryDraft(date = today)
                }
                syncCoordinator.markLoaded(raw)
                _uiState.update { state ->
                    state.copy(
                        vaultName = vault.name,
                        catalog = catalog,
                        templates = templates,
                        draft = hydrated,
                        isLoading = false,
                        hasLoaded = true,
                        error = null,
                        hasExternalConflict = false,
                    )
                }
                startVaultObservers(vault, today, catalog)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        error = TodayError.fromThrowable(e),
                    )
                }
            }
        }
    }

    private fun startVaultObservers(
        vault: Vault,
        today: DiaryDate,
        seedCatalog: List<ExerciseDefinition>,
    ) {
        catalogJob?.cancel()
        catalogJob = viewModelScope.launch {
            exerciseCatalogStore.observe(vault)
                .catch { e ->
                    if (e is CancellationException) throw e
                    reportError(e)
                }
                .collect { catalog ->
                    _uiState.update { state ->
                        state.copy(
                            vaultName = vault.name,
                            catalog = catalog,
                        )
                    }
                }
        }

        templateJob?.cancel()
        templateJob = viewModelScope.launch {
            trainingTemplateStore.observe(vault, seedCatalog)
                .catch { e ->
                    if (e is CancellationException) throw e
                    reportError(e)
                }
                .collect { templates ->
                    _uiState.update { state ->
                        state.copy(templates = templates)
                    }
                }
        }

        diaryObserverJob?.cancel()
        diaryObserverJob = viewModelScope.launch {
            diaryFileStore.observeChanges(vault)
                .filter { it == today }
                .collect {
                    if (syncCoordinator.hasPendingSave()) return@collect
                    val hydrated = syncCoordinator.realignExternalChange(
                        vault = vault,
                        date = today,
                        catalog = _uiState.value.catalog,
                        hasExternalConflict = _uiState.value.hasExternalConflict,
                    ) ?: return@collect
                    if (syncCoordinator.hasPendingSave()) return@collect
                    applyHydratedDraft(hydrated)
                }
        }
    }

    private fun mergeActiveExerciseIfNeeded(
        state: TodayUiState,
    ): Pair<List<ExerciseEntry>, Boolean> {
        val (exercises, didMerge, _) = mergeExerciseGroups(
            exercises = state.draft.exercises,
            targetExerciseId = state.activeEditor?.exerciseId,
        )
        return exercises to didMerge
    }

    private fun mergeExerciseGroups(
        exercises: List<ExerciseEntry>,
        targetExerciseId: String?,
        trackedIndex: Int? = null,
    ): Triple<List<ExerciseEntry>, Boolean, Int> {
        if (targetExerciseId == null) {
            return Triple(exercises, false, trackedIndex ?: 0)
        }
        val targetIdx = exercises.indexOfFirst { it.localId == targetExerciseId }
        if (targetIdx < 0) {
            return Triple(exercises, false, trackedIndex ?: 0)
        }
        val entry = exercises[targetIdx]
        val merged = entry.groups.mergeIdenticalLoadAndReps(trackedIndex)
        if (merged.groups == entry.groups) {
            return Triple(exercises, false, merged.trackedIndex)
        }
        val updated = exercises.toMutableList().apply {
            set(targetIdx, entry.copy(groups = merged.groups))
        }
        return Triple(updated, true, merged.trackedIndex)
    }

    private fun QuickEditorState.withPickerClosed(): QuickEditorState = when (this) {
        QuickEditorState.Hidden -> QuickEditorState.Hidden
        is QuickEditorState.Active -> copy(isExercisePickerOpen = false)
    }

    companion object {
        private const val PENDING_DELETION_TIMEOUT_MS = 4_500L

        fun factory(
            vaults: VaultRepository,
            diaryFileStore: DiaryFileStore,
            exerciseCatalogStore: ExerciseCatalogStore,
            trainingTemplateStore: TrainingTemplateStore = TrainingTemplateStore(),
            targetDate: DiaryDate = DiaryDate(LocalDate.now().toString()),
            appPreferences: AppPreferencesStore? = null,
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                TodayViewModel(
                    vaults = vaults,
                    diaryFileStore = diaryFileStore,
                    exerciseCatalogStore = exerciseCatalogStore,
                    trainingTemplateStore = trainingTemplateStore,
                    targetDate = targetDate,
                    appPreferences = appPreferences,
                )
            }
        }
    }
}
