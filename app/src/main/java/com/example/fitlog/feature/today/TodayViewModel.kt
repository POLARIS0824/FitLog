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
import com.example.fitlog.core.model.TrainingFocus
import com.example.fitlog.core.model.TrainingFocusPreset
import com.example.fitlog.core.model.Vault
import com.example.fitlog.core.model.WeightMode
import com.example.fitlog.core.model.mergeIdenticalLoadAndReps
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
) : ViewModel() {
    private val _uiState = MutableStateFlow(TodayUiState())
    val uiState: StateFlow<TodayUiState> = _uiState.asStateFlow()

    private val _navEvents = Channel<TodayNavEvent>(Channel.BUFFERED)
    val navEvents: Flow<TodayNavEvent> = _navEvents.receiveAsFlow()

    private var activeVault: Vault? = null
    private var loadJob: Job? = null
    private var catalogJob: Job? = null
    private var templateJob: Job? = null
    private var diaryObserverJob: Job? = null
    private var refreshJob: Job? = null
    private var saveJob: Job? = null
    private var pendingDeletionJob: Job? = null
    private var lastSavedMarkdown: String? = null

    init {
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
                        refreshJob?.cancel()
                        saveJob?.cancel()
                        pendingDeletionJob?.cancel()
                        lastSavedMarkdown = null
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                catalog = emptyList(),
                                templates = emptyList(),
                                quickEditor = QuickEditorState.Hidden,
                                overlay = TodayOverlay.None,
                                pendingDeletion = null,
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
            TodayAction.CloseOverlay -> closeOverlay()
            TodayAction.ConfirmOverlayAction -> confirmOverlayAction()
            is TodayAction.SelectFocusPreset -> selectFocusPreset(action.preset)
            is TodayAction.SubmitCustomFocus -> selectCustomFocus(action.label)
            is TodayAction.ApplyFocusWithImport -> applyFocus(action.focus, importExercises = true)
            is TodayAction.ApplyFocusOnly -> applyFocus(action.focus, importExercises = false)
            TodayAction.SwitchFromRestToTraining -> switchFromRestToTraining()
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
        }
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
        if (merged || saveJob?.isActive == true) {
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
        if (merged || saveJob?.isActive == true) {
            persistDraftImmediate()
        }
        _navEvents.trySend(targetEvent)
    }

    fun refreshFromDiskIfChanged() {
        val vault = (vaults.status.value as? VaultStatus.Ready)?.vault ?: activeVault ?: return
        if (_uiState.value.isLoading || loadJob?.isActive == true || saveJob?.isActive == true) return
        val today = _uiState.value.draft.date
        refreshJob?.cancel()
        refreshJob = viewModelScope.launch {
            if (saveJob?.isActive == true) return@launch
            val diskRaw = runCatching { diaryFileStore.readRaw(vault, today) }.getOrNull()
            if (saveJob?.isActive == true) return@launch
            if (diskRaw.orEmpty() == lastSavedMarkdown.orEmpty()) return@launch
            lastSavedMarkdown = diskRaw
            val catalog = _uiState.value.catalog.ifEmpty {
                runCatching { exerciseCatalogStore.ensureInitialized(vault) }
                    .getOrDefault(ExerciseCatalogStore.DEFAULT_EXERCISES)
            }
            val hydrated = if (diskRaw != null) {
                DiaryMarkdownParser.parse(today, diskRaw, catalog)
            } else {
                DiaryDraft(date = today)
            }
            _uiState.update { state ->
                val currentEditor = state.activeEditor
                val nextEditor = if (
                    currentEditor != null &&
                    hydrated.exercises.none { it.localId == currentEditor.exerciseId }
                ) {
                    QuickEditorState.Hidden
                } else {
                    state.quickEditor
                }
                state.copy(
                    draft = hydrated,
                    quickEditor = nextEditor,
                    pendingDeletion = null,
                )
            }
        }
    }

    // ---- Focus & Day State ----

    fun openFocusPicker() {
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
        if (merged || saveJob?.isActive == true) {
            persistDraftImmediate()
        }
        val vault = (vaults.status.value as? VaultStatus.Ready)?.vault ?: activeVault
        val pendingSave = saveJob
        viewModelScope.launch {
            pendingSave?.join()
            val raw = if (vault != null) {
                runCatching { diaryFileStore.readRaw(vault, draftSnapshot.date) }.getOrNull()
            } else {
                null
            }
            val content = raw ?: DiaryMarkdownFormatter.formatDraft(draftSnapshot)
            _uiState.update { state ->
                state.copy(
                    overlay = TodayOverlay.MarkdownSource(
                        fileName = "${draftSnapshot.date.iso}.md",
                        content = content,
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
                            val missing = defs.filterNot { it.id in existingIds }.map { it.toDefaultEntry() }
                            state.draft.exercises + missing
                        } else {
                            defs.map { it.toDefaultEntry() }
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
        var shouldPersist = false
        _uiState.update { state ->
            when (val overlay = state.overlay) {
                is TodayOverlay.ConfirmReplaceExercises -> {
                    val defs = state.exercisesForFocus(overlay.targetFocus)
                    val nextExercises = defs.map { it.toDefaultEntry() }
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

    fun setRestDay() {
        applyFocus(TrainingFocus.REST, importExercises = false)
    }

    fun switchFromRestToTraining() {
        _uiState.update { state ->
            state.copy(
                draft = state.draft.copy(focus = null),
                quickEditor = QuickEditorState.Hidden,
                overlay = TodayOverlay.FocusPicker,
                error = null,
            )
        }
        persistDraftImmediate()
    }

    // ---- Exercises & Set Groups ----

    fun addExercise() {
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
            val candidate = state.suggestedExercises.firstOrNull { def ->
                state.draft.exercises.none { it.exerciseId == def.id }
            } ?: state.suggestedExercises.firstOrNull()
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
            val entry = candidate.toDefaultEntry()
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
            if (merged || saveJob?.isActive == true) {
                persistDraftImmediate()
            }
            _navEvents.trySend(navEvent)
        }
    }

    fun selectExercise(localId: String, groupIndex: Int? = null) {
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
                val nextGroupIdx = editor.groupIndex.coerceAtMost(updatedGroups.lastIndex)
                editor.copy(
                    groupIndex = nextGroupIdx,
                    input = FieldInput.Pristine(updatedGroups[nextGroupIdx].formatField(editor.field)),
                )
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
        var changed = false
        _uiState.update { state ->
            val editor = state.activeEditor ?: return@update state
            val entry = state.activeExercise ?: return@update state
            val currentGroup = state.activeGroup ?: entry.groups.lastOrNull() ?: return@update state
            val nextGroup = currentGroup.copy(sets = 1)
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
        var changed = false
        _uiState.update { state ->
            val editor = state.activeEditor ?: return@update state
            val entry = state.activeExercise ?: return@update state
            val targetMode = WeightMode.fromBasis(definition.defaultBasis)
            val updatedGroups = entry.groups.mapIndexed { idx, group ->
                if (idx == editor.groupIndex) group.withLoadMode(targetMode) else group
            }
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
        var changed = false
        _uiState.update { state ->
            val editor = state.activeEditor ?: return@update state
            val entry = state.activeExercise ?: return@update state
            val group = state.activeGroup ?: return@update state
            val nextGroup = group.withLoadMode(mode)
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
            val next = if (candidate.length > maxLen) current else candidate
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
        var changed = false
        _uiState.update { state ->
            val editor = state.activeEditor ?: return@update state
            val entry = state.activeExercise ?: return@update state
            val group = state.activeGroup ?: return@update state
            val updatedGroup = group.stepped(editor.field, direction)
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
        _uiState.update { state ->
            state.copy(draft = state.draft.copy(note = text))
        }
        persistDraftDebounced()
    }

    fun flushPendingSave() {
        if (saveJob?.isActive == true) {
            persistDraftImmediate()
        }
    }

    fun clearNote() {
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
        var changed = false
        _uiState.update { state ->
            val editor = state.activeEditor ?: return@update state
            val entry = state.activeExercise ?: return@update state
            val group = state.activeGroup ?: return@update state
            val nextInput = transform(editor.input, editor.field)
            val nextGroup = group.withFieldBuffer(editor.field, nextInput.text)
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

    private fun persistDraftImmediate() {
        persistDraft(debounceMs = 0L)
    }

    private fun persistDraftDebounced() {
        persistDraft(debounceMs = 300L)
    }

    private fun persistDraft(debounceMs: Long) {
        val vault = (vaults.status.value as? VaultStatus.Ready)?.vault ?: activeVault ?: return
        val draftSnapshot = _uiState.value.draft
        saveJob?.cancel()
        saveJob = viewModelScope.launch {
            if (debounceMs > 0L) delay(debounceMs)
            try {
                val formatted = DiaryMarkdownFormatter.formatDraft(draftSnapshot)
                lastSavedMarkdown = formatted
                diaryFileStore.saveOrClearDraft(vault, draftSnapshot)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(error = TodayError.fromThrowable(e)) }
            }
        }
    }

    private fun loadVault(vault: Vault, resetDraft: Boolean) {
        val today = DiaryDate(LocalDate.now().toString())
        if (resetDraft) {
            saveJob?.cancel()
            pendingDeletionJob?.cancel()
            lastSavedMarkdown = null
            _uiState.update {
                it.copy(
                    vaultName = vault.name,
                    isLoading = true,
                    draft = DiaryDraft(date = today),
                    quickEditor = QuickEditorState.Hidden,
                    overlay = TodayOverlay.None,
                    pendingDeletion = null,
                    error = null,
                )
            }
        }

        loadJob?.cancel()
        catalogJob?.cancel()
        templateJob?.cancel()
        diaryObserverJob?.cancel()
        refreshJob?.cancel()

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
                lastSavedMarkdown = raw
                _uiState.update { state ->
                    state.copy(
                        vaultName = vault.name,
                        catalog = catalog,
                        templates = templates,
                        draft = hydrated,
                        isLoading = false,
                        error = null,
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
                    _uiState.update { it.copy(error = TodayError.fromThrowable(e)) }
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
                    _uiState.update { it.copy(error = TodayError.fromThrowable(e)) }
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
                    val diskRaw = runCatching { diaryFileStore.readRaw(vault, today) }.getOrNull()
                    if (diskRaw != null && diskRaw != lastSavedMarkdown) {
                        val hydrated = DiaryMarkdownParser.parse(today, diskRaw, _uiState.value.catalog)
                        lastSavedMarkdown = diskRaw
                        _uiState.update { state ->
                            state.copy(
                                draft = state.draft.copy(
                                    exercises = realignExerciseSourceLines(
                                        current = state.draft.exercises,
                                        hydrated = hydrated.exercises,
                                    ),
                                    extraTags = hydrated.extraTags,
                                    preservedExternalLines = hydrated.preservedExternalLines,
                                    extraFrontmatterLines = hydrated.extraFrontmatterLines,
                                    sourceMarkdown = hydrated.sourceMarkdown,
                                    parseWarnings = hydrated.parseWarnings,
                                ),
                            )
                        }
                    }
                }
        }
    }

    private fun realignExerciseSourceLines(
        current: List<ExerciseEntry>,
        hydrated: List<ExerciseEntry>,
    ): List<ExerciseEntry> {
        val usedHydratedIndices = mutableSetOf<Int>()
        val matchedLineIndices = arrayOfNulls<Int>(current.size)

        for (i in current.indices) {
            val entry = current[i]
            val exactIdx = hydrated.indices.firstOrNull { j ->
                j !in usedHydratedIndices &&
                    hydrated[j].exerciseId == entry.exerciseId &&
                    hydrated[j].groups == entry.groups
            }
            if (exactIdx != null) {
                usedHydratedIndices += exactIdx
                matchedLineIndices[i] = hydrated[exactIdx].sourceLineIndex
            }
        }

        for (i in current.indices) {
            if (matchedLineIndices[i] != null) continue
            val entry = current[i]
            val idIdx = hydrated.indices.firstOrNull { j ->
                j !in usedHydratedIndices &&
                    hydrated[j].exerciseId == entry.exerciseId
            }
            if (idIdx != null) {
                usedHydratedIndices += idIdx
                matchedLineIndices[i] = hydrated[idIdx].sourceLineIndex
            }
        }

        return current.mapIndexed { index, entry ->
            entry.copy(sourceLineIndex = matchedLineIndices[index])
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
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                TodayViewModel(
                    vaults = vaults,
                    diaryFileStore = diaryFileStore,
                    exerciseCatalogStore = exerciseCatalogStore,
                    trainingTemplateStore = trainingTemplateStore,
                )
            }
        }
    }
}
