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
                        lastSavedMarkdown = null
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                catalog = emptyList(),
                                activeExerciseId = null,
                                isExercisePickerOpen = false,
                            )
                        }
                    }
                }
            }
        }
    }

    // ---- Focus & Day State ----

    fun openFocusPicker() {
        _uiState.update { it.copy(isFocusPickerOpen = true, isExercisePickerOpen = false) }
    }

    fun closeFocusPicker() {
        _uiState.update { it.copy(isFocusPickerOpen = false) }
    }

    fun selectFocusPreset(preset: TrainingFocusPreset) {
        val nextFocus = TrainingFocus.Preset(preset)
        _uiState.update { state ->
            state.copy(
                draft = state.draft.copy(focus = nextFocus),
                isFocusPickerOpen = false,
                activeExerciseId = if (preset.isRestDay) null else state.activeExerciseId,
                isExercisePickerOpen = false,
                errorMessage = null,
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
                isFocusPickerOpen = false,
                errorMessage = null,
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
                isFocusPickerOpen = true,
                errorMessage = null,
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
                activeExerciseId = entry.localId,
                activeGroupIndex = 0,
                activeField = EntryField.WEIGHT,
                fieldInputBuffer = entry.groups.first().formatField(EntryField.WEIGHT),
                isFieldFresh = true,
                isExercisePickerOpen = false,
                pendingDeletion = null,
            )
        }
        if (added) persistDraftImmediate()
    }

    fun selectExercise(localId: String, groupIndex: Int? = null) {
        _uiState.update { state ->
            val entry = state.draft.exercises.firstOrNull { it.localId == localId } ?: return@update state
            val targetIdx = (groupIndex ?: entry.groups.lastIndex).coerceIn(0, entry.groups.lastIndex)
            val group = entry.groups[targetIdx]
            state.copy(
                activeExerciseId = entry.localId,
                activeGroupIndex = targetIdx,
                activeField = EntryField.WEIGHT,
                fieldInputBuffer = group.formatField(EntryField.WEIGHT),
                isFieldFresh = true,
                isExercisePickerOpen = false,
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
            val nextGroupIdx = if (state.activeExerciseId == localId) {
                state.activeGroupIndex.coerceAtMost(updatedGroups.lastIndex)
            } else {
                state.activeGroupIndex
            }
            val activeGroup = if (state.activeExerciseId == localId) updatedGroups[nextGroupIdx] else state.activeGroup
            state.copy(
                draft = state.draft.copy(exercises = updatedExercises),
                activeGroupIndex = nextGroupIdx,
                fieldInputBuffer = activeGroup?.formatField(state.activeField) ?: state.fieldInputBuffer,
                isFieldFresh = true,
            )
        }
        if (changed) persistDraftImmediate()
    }

    fun addSetGroup() {
        var changed = false
        _uiState.update { state ->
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
                activeGroupIndex = updatedGroups.lastIndex,
                fieldInputBuffer = nextGroup.formatField(state.activeField),
                isFieldFresh = true,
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
            val wasActive = state.activeExerciseId == localId
            val nextActiveId = if (wasActive) null else state.activeExerciseId
            state.copy(
                draft = state.draft.copy(exercises = remaining),
                activeExerciseId = nextActiveId,
                activeGroupIndex = if (wasActive) 0 else state.activeGroupIndex,
                isExercisePickerOpen = false,
                pendingDeletion = PendingExerciseDeletion(entry = removed, originalIndex = index),
            )
        }
        if (changed) persistDraftImmediate()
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
        if (changed) persistDraftImmediate()
    }

    fun dismissPendingDeletion() {
        _uiState.update { it.copy(pendingDeletion = null) }
    }

    // ---- Keyboard & Exercise Picker ----

    fun setExercisePickerOpen(open: Boolean) {
        _uiState.update { it.copy(isExercisePickerOpen = open) }
    }

    fun replaceActiveExercise(definition: ExerciseDefinition) {
        var changed = false
        _uiState.update { state ->
            val entry = state.activeExercise ?: return@update state
            val updated = entry.copy(
                exerciseId = definition.id,
                canonicalName = definition.canonicalName,
            )
            val updatedExercises = state.draft.exercises.map { item ->
                if (item.localId == entry.localId) updated else item
            }
            changed = true
            state.copy(
                draft = state.draft.copy(exercises = updatedExercises),
                isExercisePickerOpen = false,
            )
        }
        if (changed) persistDraftImmediate()
    }

    fun setActiveLoadMode(mode: LoadMode) {
        var changed = false
        _uiState.update { state ->
            val entry = state.activeExercise ?: return@update state
            val group = state.activeGroup ?: return@update state
            val nextGroup = group.withLoadMode(mode)
            val updatedGroups = entry.groups.toMutableList().apply { set(state.activeGroupIndex, nextGroup) }
            val updatedExercises = state.draft.exercises.map { item ->
                if (item.localId == entry.localId) item.copy(groups = updatedGroups) else item
            }
            changed = true
            state.copy(
                draft = state.draft.copy(exercises = updatedExercises),
                fieldInputBuffer = nextGroup.formatField(state.activeField),
                isFieldFresh = true,
            )
        }
        if (changed) persistDraftImmediate()
    }

    fun focusField(field: EntryField) {
        _uiState.update { state ->
            val group = state.activeGroup ?: return@update state
            state.copy(
                activeField = field,
                fieldInputBuffer = group.formatField(field),
                isFieldFresh = true,
            )
        }
    }

    fun inputDigit(digit: Char) {
        if (!digit.isDigit()) return
        mutateActiveBuffer { current, fresh, field ->
            val base = if (fresh || current == "0") "" else current
            val candidate = base + digit
            val maxLen = if (field == EntryField.WEIGHT) 6 else 3
            if (candidate.length > maxLen) current else candidate
        }
    }

    fun inputDecimal() {
        mutateActiveBuffer { current, fresh, field ->
            if (field != EntryField.WEIGHT) return@mutateActiveBuffer current
            val base = if (fresh) "0" else current.ifEmpty { "0" }
            if ('.' in base) base else "$base."
        }
    }

    fun backspace() {
        mutateActiveBuffer { current, _, _ ->
            if (current.length <= 1) "0" else current.dropLast(1)
        }
    }

    fun clearActiveField() {
        mutateActiveBuffer { _, _, field ->
            if (field == EntryField.WEIGHT) "0" else "1"
        }
    }

    fun stepActiveField(direction: Int) {
        var changed = false
        _uiState.update { state ->
            val entry = state.activeExercise ?: return@update state
            val group = state.activeGroup ?: return@update state
            val updatedGroup = group.stepped(state.activeField, direction)
            val updatedGroups = entry.groups.toMutableList().apply { set(state.activeGroupIndex, updatedGroup) }
            val updatedExercises = state.draft.exercises.map { item ->
                if (item.localId == entry.localId) item.copy(groups = updatedGroups) else item
            }
            changed = true
            state.copy(
                draft = state.draft.copy(exercises = updatedExercises),
                fieldInputBuffer = updatedGroup.formatField(state.activeField),
                isFieldFresh = true,
            )
        }
        if (changed) persistDraftImmediate()
    }

    fun dismissKeyboard() {
        _uiState.update {
            it.copy(
                activeExerciseId = null,
                isExercisePickerOpen = false,
            )
        }
        persistDraftImmediate()
    }

    // ---- Custom Exercise Dialog ----

    fun openCustomExerciseDialog() {
        _uiState.update { it.copy(isCustomExerciseDialogOpen = true, isExercisePickerOpen = false) }
    }

    fun closeCustomExerciseDialog() {
        _uiState.update { it.copy(isCustomExerciseDialogOpen = false) }
    }

    fun createCustomExercise(rawName: String, defaultBasis: WeightBasis) {
        val trimmed = rawName.trim()
        if (trimmed.isEmpty()) return
        val vault = (vaults.status.value as? VaultStatus.Ready)?.vault ?: activeVault ?: return
        val focusTags = _uiState.value.draft.focus?.tag?.takeIf { it.isNotBlank() && !_uiState.value.draft.isRestDay }
            ?.let(::listOf)
            .orEmpty()

        viewModelScope.launch {
            try {
                val (definition, updatedCatalog) = exerciseCatalogStore.addCustomIfAbsent(
                    vault = vault,
                    rawName = trimmed,
                    defaultBasis = defaultBasis,
                    focusTags = focusTags,
                )
                _uiState.update { state ->
                    val active = state.activeExercise
                    if (active != null) {
                        val targetMode = LoadMode.fromBasis(definition.defaultBasis)
                        val updatedGroups = active.groups.mapIndexed { idx, group ->
                            if (idx == state.activeGroupIndex) group.withLoadMode(targetMode) else group
                        }
                        val updatedEntry = active.copy(
                            exerciseId = definition.id,
                            canonicalName = definition.canonicalName,
                            groups = updatedGroups,
                        )
                        val updatedExercises = state.draft.exercises.map {
                            if (it.localId == active.localId) updatedEntry else it
                        }
                        state.copy(
                            catalog = updatedCatalog,
                            draft = state.draft.copy(exercises = updatedExercises),
                            fieldInputBuffer = updatedGroups[state.activeGroupIndex].formatField(state.activeField),
                            isFieldFresh = true,
                            isCustomExerciseDialogOpen = false,
                        )
                    } else {
                        val newEntry = definition.toDefaultEntry()
                        state.copy(
                            catalog = updatedCatalog,
                            draft = state.draft.copy(exercises = state.draft.exercises + newEntry),
                            activeExerciseId = newEntry.localId,
                            activeGroupIndex = 0,
                            activeField = EntryField.WEIGHT,
                            fieldInputBuffer = newEntry.groups.first().formatField(EntryField.WEIGHT),
                            isFieldFresh = true,
                            isCustomExerciseDialogOpen = false,
                        )
                    }
                }
                persistDraftImmediate()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(errorMessage = e.message.orEmpty()) }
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
        _uiState.update { it.copy(persistentMoodLabels = labels) }
        todayPreferencesStore?.let { store ->
            viewModelScope.launch { store.setPersistentMoodLabels(labels) }
        }
    }

    fun setMoodBarEnabled(enabled: Boolean) {
        _uiState.update { it.copy(isMoodBarEnabled = enabled) }
        todayPreferencesStore?.let { store ->
            viewModelScope.launch { store.setMoodBarEnabled(enabled) }
        }
    }

    fun openCustomMoodDialog() {
        _uiState.update { it.copy(isCustomMoodDialogOpen = true) }
    }

    fun closeCustomMoodDialog() {
        _uiState.update { it.copy(isCustomMoodDialogOpen = false) }
    }

    fun saveCustomMoodLabels(labels: List<String>) {
        val sanitized = List(TodayPreferencesStore.SLOT_COUNT) { idx ->
            labels.getOrNull(idx)?.trim().orEmpty().ifEmpty { TodayPreferencesStore.DEFAULT_MOOD_LABELS[idx] }
        }
        _uiState.update {
            it.copy(
                persistentMoodLabels = sanitized,
                isCustomMoodDialogOpen = false,
            )
        }
        todayPreferencesStore?.let { store ->
            viewModelScope.launch { store.setPersistentMoodLabels(sanitized) }
        }
    }

    fun clearError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    // ---- Internal orchestration ----

    private inline fun mutateActiveBuffer(
        transform: (current: String, fresh: Boolean, field: EntryField) -> String,
    ) {
        var changed = false
        _uiState.update { state ->
            val entry = state.activeExercise ?: return@update state
            val group = state.activeGroup ?: return@update state
            val nextBuffer = transform(state.fieldInputBuffer, state.isFieldFresh, state.activeField)
            val nextGroup = group.withFieldBuffer(state.activeField, nextBuffer)
            val updatedGroups = entry.groups.toMutableList().apply { set(state.activeGroupIndex, nextGroup) }
            val updatedExercises = state.draft.exercises.map { item ->
                if (item.localId == entry.localId) item.copy(groups = updatedGroups) else item
            }
            changed = true
            state.copy(
                draft = state.draft.copy(exercises = updatedExercises),
                fieldInputBuffer = nextBuffer,
                isFieldFresh = false,
            )
        }
        if (changed) persistDraftDebounced()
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
                _uiState.update { it.copy(errorMessage = e.message.orEmpty()) }
            }
        }
    }

    private fun loadVault(vault: Vault, resetDraft: Boolean) {
        val today = DiaryDate(LocalDate.now().toString())
        if (resetDraft) {
            lastSavedMarkdown = null
            _uiState.update {
                it.copy(
                    vaultName = vault.name,
                    isLoading = true,
                    draft = DiaryDraft(date = today),
                    activeExerciseId = null,
                    isExercisePickerOpen = false,
                    pendingDeletion = null,
                    errorMessage = null,
                )
            }
        }

        catalogJob?.cancel()
        catalogJob = viewModelScope.launch {
            exerciseCatalogStore.observe(vault)
                .catch { e ->
                    if (e is CancellationException) throw e
                    _uiState.update { it.copy(isLoading = false, errorMessage = e.message.orEmpty()) }
                }
                .collect { catalog ->
                    _uiState.update { state ->
                        state.copy(
                            vaultName = vault.name,
                            catalog = catalog,
                            isLoading = false,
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
                        errorMessage = null,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(isLoading = false, errorMessage = e.message.orEmpty()) }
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
                                    preservedExternalLines = hydrated.preservedExternalLines,
                                    extraFrontmatterLines = hydrated.extraFrontmatterLines,
                                ),
                            )
                        }
                    }
                }
        }
    }

    companion object {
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
