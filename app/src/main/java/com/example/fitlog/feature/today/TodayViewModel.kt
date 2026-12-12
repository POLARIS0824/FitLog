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
import com.example.fitlog.core.model.WeightBasis
import com.example.fitlog.core.vault.DiaryFileStore
import com.example.fitlog.core.vault.ExerciseCatalogStore
import com.example.fitlog.core.vault.TodayPreferencesStore
import com.example.fitlog.core.vault.VaultRepository
import com.example.fitlog.core.vault.VaultStatus
import java.time.LocalDate
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class TodayViewModel(
    private val vaults: VaultRepository,
    private val diaryFileStore: DiaryFileStore,
    private val exerciseCatalogStore: ExerciseCatalogStore,
    private val todayPreferencesStore: TodayPreferencesStore? = null,
) : ViewModel() {
    private val _uiState = MutableStateFlow(TodayUiState())
    val uiState: StateFlow<TodayUiState> = _uiState.asStateFlow()

    private var activeVault: Vault? = null
    private var loadJob: Job? = null
    private var catalogJob: Job? = null
    private var diaryObserverJob: Job? = null
    private var saveJob: Job? = null
    private var pendingDeletionJob: Job? = null
    private var createExerciseJob: Job? = null
    private var lastSavedMarkdown: String? = null

    init {
        todayPreferencesStore?.let { store ->
            viewModelScope.launch {
                store.preferences.collect { prefs ->
                    _uiState.update {
                        it.copy(
                            isMoodBarEnabled = prefs.isMoodBarEnabled,
                            persistentMoodLabels = prefs.persistentMoodLabels,
                        )
                    }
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
                        diaryObserverJob?.cancel()
                        saveJob?.cancel()
                        pendingDeletionJob?.cancel()
                        lastSavedMarkdown = null
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                catalog = emptyList(),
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

    // ---- Focus & Day State ----

    fun openFocusPicker() {
        _uiState.update {
            it.copy(
                quickEditor = QuickEditorState.Hidden,
                overlay = TodayOverlay.FocusPicker,
            )
        }
    }

    fun closeOverlay() {
        _uiState.update { it.copy(overlay = TodayOverlay.None) }
    }

    fun selectFocusPreset(preset: TrainingFocusPreset) {
        val nextFocus = TrainingFocus.Preset(preset)
        _uiState.update { state ->
            state.copy(
                draft = state.draft.copy(focus = nextFocus),
                overlay = TodayOverlay.None,
                quickEditor = if (preset.isRestDay) {
                    QuickEditorState.Hidden
                } else {
                    state.quickEditor.withPickerClosed()
                },
                error = null,
            )
        }
        persistDraftImmediate()
    }

    fun selectCustomFocus(rawLabel: String) {
        val trimmed = rawLabel.trim()
        if (trimmed.isEmpty()) return
        _uiState.update { state ->
            state.copy(
                draft = state.draft.copy(focus = TrainingFocus.Custom(trimmed)),
                overlay = TodayOverlay.None,
                error = null,
            )
        }
        persistDraftImmediate()
    }

    fun setRestDay() {
        selectFocusPreset(TrainingFocusPreset.REST)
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
        _uiState.update { state ->
            val candidate = state.suggestedExercises.firstOrNull { def ->
                state.draft.exercises.none { it.exerciseId == def.id }
            } ?: state.suggestedExercises.firstOrNull()
                ?: state.catalog.firstOrNull()
                ?: return@update state
            val entry = candidate.toDefaultEntry()
            added = true
            val nextDraft = state.draft.copy(
                focus = if (state.draft.isRestDay) null else state.draft.focus,
                exercises = state.draft.exercises + entry,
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
        _uiState.update { state ->
            val entry = state.draft.exercises.firstOrNull { it.localId == localId } ?: return@update state
            val targetIdx = (groupIndex ?: entry.groups.lastIndex).coerceIn(0, entry.groups.lastIndex)
            val group = entry.groups[targetIdx]
            state.copy(
                quickEditor = QuickEditorState.Active(
                    exerciseId = entry.localId,
                    groupIndex = targetIdx,
                    field = EntryField.WEIGHT,
                    input = FieldInput.Pristine(group.formatField(EntryField.WEIGHT)),
                ),
                overlay = TodayOverlay.None,
            )
        }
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
                pendingDeletion = PendingExerciseDeletion(entry = removed, originalIndex = index),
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
            val updated = entry.copy(
                exerciseId = definition.id,
                canonicalName = definition.canonicalName,
                sourceName = null,
            )
            val updatedExercises = state.draft.exercises.map { item ->
                if (item.localId == entry.localId) updated else item
            }
            changed = true
            state.copy(
                draft = state.draft.copy(exercises = updatedExercises),
                quickEditor = editor.copy(isExercisePickerOpen = false),
            )
        }
        if (changed) persistDraftImmediate()
    }

    fun setActiveLoadMode(mode: LoadMode) {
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
        _uiState.update { it.copy(quickEditor = QuickEditorState.Hidden) }
        persistDraftImmediate()
    }

    // ---- Custom Exercise Dialog ----

    fun openCustomExerciseDialog() {
        _uiState.update { state ->
            state.copy(
                quickEditor = state.quickEditor.withPickerClosed(),
                overlay = TodayOverlay.CustomExercise,
            )
        }
    }

    fun createCustomExercise(rawName: String, defaultBasis: WeightBasis) {
        val trimmed = rawName.trim()
        if (trimmed.isEmpty()) return
        if (createExerciseJob?.isActive == true) return
        val vault = (vaults.status.value as? VaultStatus.Ready)?.vault ?: activeVault ?: return
        val focusTags = _uiState.value.draft.focus?.tag?.takeIf { it.isNotBlank() && !_uiState.value.draft.isRestDay }
            ?.let(::listOf)
            .orEmpty()

        createExerciseJob = viewModelScope.launch {
            try {
                val (definition, updatedCatalog) = exerciseCatalogStore.addCustomIfAbsent(
                    vault = vault,
                    rawName = trimmed,
                    defaultBasis = defaultBasis,
                    focusTags = focusTags,
                )
                _uiState.update { state ->
                    val editor = state.activeEditor
                    val active = state.activeExercise
                    if (editor != null && active != null) {
                        val targetMode = LoadMode.fromBasis(definition.defaultBasis)
                        val updatedGroups = active.groups.mapIndexed { idx, group ->
                            if (idx == editor.groupIndex) group.withLoadMode(targetMode) else group
                        }
                        val updatedEntry = active.copy(
                            exerciseId = definition.id,
                            canonicalName = definition.canonicalName,
                            groups = updatedGroups,
                            sourceName = null,
                        )
                        val updatedExercises = state.draft.exercises.map {
                            if (it.localId == active.localId) updatedEntry else it
                        }
                        state.copy(
                            catalog = updatedCatalog,
                            draft = state.draft.copy(exercises = updatedExercises),
                            quickEditor = editor.copy(
                                input = FieldInput.Pristine(updatedGroups[editor.groupIndex].formatField(editor.field)),
                                isExercisePickerOpen = false,
                            ),
                            overlay = TodayOverlay.None,
                        )
                    } else {
                        val newEntry = definition.toDefaultEntry()
                        state.copy(
                            catalog = updatedCatalog,
                            draft = state.draft.copy(exercises = state.draft.exercises + newEntry),
                            quickEditor = QuickEditorState.Active(
                                exerciseId = newEntry.localId,
                                groupIndex = 0,
                                field = EntryField.WEIGHT,
                                input = FieldInput.Pristine(newEntry.groups.first().formatField(EntryField.WEIGHT)),
                            ),
                            overlay = TodayOverlay.None,
                        )
                    }
                }
                persistDraftImmediate()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        overlay = TodayOverlay.None,
                        error = TodayError.fromThrowable(e),
                    )
                }
            }
        }
    }

    // ---- Daily Note & Mood Bar ----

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

    fun toggleMood(label: String) {
        _uiState.update { state ->
            val nextMood = if (state.draft.mood == label) null else label
            state.copy(draft = state.draft.copy(mood = nextMood))
        }
        persistDraftImmediate()
    }

    fun selectMoodPreset(labels: List<String>) {
        val sanitized = labels.map(TodayPreferencesStore::sanitizeMoodLabel)
        _uiState.update { it.copy(persistentMoodLabels = sanitized) }
        todayPreferencesStore?.let { store ->
            viewModelScope.launch { store.setPersistentMoodLabels(sanitized) }
        }
    }

    fun setMoodBarEnabled(enabled: Boolean) {
        _uiState.update { it.copy(isMoodBarEnabled = enabled) }
        todayPreferencesStore?.let { store ->
            viewModelScope.launch { store.setMoodBarEnabled(enabled) }
        }
    }

    fun openCustomMoodDialog() {
        _uiState.update {
            it.copy(
                quickEditor = QuickEditorState.Hidden,
                overlay = TodayOverlay.CustomMood,
            )
        }
    }

    fun saveCustomMoodLabels(labels: List<String>) {
        val defaults = todayPreferencesStore?.defaultMoodLabels().orEmpty()
        val sanitized = List(TodayPreferencesStore.SLOT_COUNT) { idx ->
            TodayPreferencesStore.sanitizeMoodLabel(labels.getOrNull(idx).orEmpty())
                .ifEmpty { defaults.getOrNull(idx).orEmpty() }
        }
        _uiState.update {
            it.copy(
                persistentMoodLabels = sanitized,
                overlay = TodayOverlay.None,
            )
        }
        todayPreferencesStore?.let { store ->
            viewModelScope.launch { store.setPersistentMoodLabels(sanitized) }
        }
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

        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            try {
                val catalog = exerciseCatalogStore.ensureInitialized(vault)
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
                        draft = hydrated,
                        isLoading = false,
                        error = null,
                    )
                }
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
            todayPreferencesStore: TodayPreferencesStore? = null,
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                TodayViewModel(
                    vaults = vaults,
                    diaryFileStore = diaryFileStore,
                    exerciseCatalogStore = exerciseCatalogStore,
                    todayPreferencesStore = todayPreferencesStore,
                )
            }
        }
    }
}
