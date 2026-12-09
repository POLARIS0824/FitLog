package com.example.fitlog.feature.today

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.fitlog.core.model.DiaryDate
import com.example.fitlog.core.model.DiaryDraft
import com.example.fitlog.core.model.ExerciseDefinition
import com.example.fitlog.core.model.ExerciseEntry
import com.example.fitlog.core.model.ExerciseId
import com.example.fitlog.core.model.TrainingFocus
import com.example.fitlog.core.model.Vault
import com.example.fitlog.core.model.WeightBasis
import com.example.fitlog.core.model.WeightUnit
import com.example.fitlog.core.vault.DiaryFileStore
import com.example.fitlog.core.vault.ExerciseCatalogStore
import com.example.fitlog.core.vault.VaultRepository
import com.example.fitlog.core.vault.VaultStatus
import java.time.LocalDate
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class TodayViewModel(
    private val vaults: VaultRepository,
    private val diaryFileStore: DiaryFileStore,
    private val exerciseCatalogStore: ExerciseCatalogStore,
) : ViewModel() {
    private val _uiState = MutableStateFlow(TodayUiState())
    val uiState: StateFlow<TodayUiState> = _uiState.asStateFlow()

    private var activeVault: Vault? = null
    private var loadJob: Job? = null
    private var saveJob: Job? = null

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
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                isSaving = false,
                                catalog = emptyList(),
                            )
                        }
                    }
                }
            }
        }
    }

    fun selectFocus(focus: TrainingFocus) {
        _uiState.update { state ->
            state.copy(
                draft = state.draft.copy(focus = focus),
                mode = TodayMode.EDITING,
                errorMessage = null,
            )
        }
    }

    fun openFocusPicker() {
        _uiState.update { it.copy(mode = TodayMode.FOCUS_PICKER) }
    }

    fun enterEditMode() {
        _uiState.update { state ->
            val nextMode = if (state.draft.focus == null) TodayMode.FOCUS_PICKER else TodayMode.EDITING
            state.copy(mode = nextMode)
        }
    }

    fun openAddExerciseSheet() {
        _uiState.update { it.copy(sheetState = ExerciseSheetState.Open()) }
    }

    fun openEditExerciseSheet(entry: ExerciseEntry) {
        _uiState.update {
            it.copy(
                sheetState = ExerciseSheetState.Open(
                    editingLocalId = entry.localId,
                    initialEntry = entry,
                ),
            )
        }
    }

    fun dismissExerciseSheet() {
        _uiState.update { it.copy(sheetState = ExerciseSheetState.Closed) }
    }

    fun upsertExercise(entry: ExerciseEntry) {
        _uiState.update { state ->
            val current = state.draft.exercises
            val existingIndex = current.indexOfFirst { it.localId == entry.localId }
            val updated = if (existingIndex >= 0) {
                current.toMutableList().apply { set(existingIndex, entry) }
            } else {
                current + entry
            }
            state.copy(
                draft = state.draft.copy(exercises = updated),
                sheetState = ExerciseSheetState.Closed,
            )
        }
    }

    fun removeExercise(localId: String) {
        _uiState.update { state ->
            state.copy(
                draft = state.draft.copy(
                    exercises = state.draft.exercises.filterNot { it.localId == localId },
                ),
                sheetState = ExerciseSheetState.Closed,
            )
        }
    }

    fun quickCreateExercise(
        rawName: String,
        onCreated: (ExerciseDefinition) -> Unit,
    ) {
        val trimmed = rawName.trim()
        if (trimmed.isEmpty()) return
        val vault = (vaults.status.value as? VaultStatus.Ready)?.vault ?: activeVault ?: return

        val existing = _uiState.value.catalog.firstOrNull { def ->
            def.canonicalName.equals(trimmed, ignoreCase = true) ||
                def.aliases.any { it.equals(trimmed, ignoreCase = true) }
        }
        if (existing != null) {
            onCreated(existing)
            return
        }

        val definition = ExerciseDefinition(
            id = ExerciseId("custom_${UUID.randomUUID().toString().replace("-", "").take(12)}"),
            canonicalName = trimmed,
            aliases = emptyList(),
            defaultBasis = WeightBasis.TOTAL,
            defaultUnit = WeightUnit.KG,
        )
        val updatedCatalog = _uiState.value.catalog + definition
        _uiState.update { it.copy(catalog = updatedCatalog) }
        onCreated(definition)

        viewModelScope.launch {
            try {
                exerciseCatalogStore.save(vault, updatedCatalog)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(errorMessage = e.message.orEmpty()) }
            }
        }
    }

    fun updateNoteInput(text: String) {
        _uiState.update { it.copy(noteInput = text) }
    }

    fun appendNote() {
        _uiState.update { state ->
            val trimmed = state.noteInput.trim()
            if (trimmed.isEmpty()) {
                state.copy(noteInput = "")
            } else {
                state.copy(
                    draft = state.draft.copy(notes = state.draft.notes + trimmed),
                    noteInput = "",
                )
            }
        }
    }

    fun removeNote(index: Int) {
        _uiState.update { state ->
            if (index !in state.draft.notes.indices) return@update state
            val updated = state.draft.notes.toMutableList().apply { removeAt(index) }
            state.copy(draft = state.draft.copy(notes = updated))
        }
    }

    fun finishToday() {
        val vault = (vaults.status.value as? VaultStatus.Ready)?.vault ?: activeVault ?: return
        val pendingNote = _uiState.value.noteInput.trim()
        val draftToSave = if (pendingNote.isNotEmpty()) {
            _uiState.value.draft.copy(notes = _uiState.value.draft.notes + pendingNote)
        } else {
            _uiState.value.draft
        }
        val overwriteIfOwned = _uiState.value.ownsTodayFile
        val hadExternalFile = _uiState.value.hasExistingDiaryOnDisk && !overwriteIfOwned

        _uiState.update { state ->
            state.copy(
                draft = draftToSave,
                noteInput = "",
                isSaving = true,
                errorMessage = null,
            )
        }

        saveJob?.cancel()
        saveJob = viewModelScope.launch {
            try {
                val savedFile = diaryFileStore.saveDraft(
                    vault = vault,
                    draft = draftToSave,
                    overwriteIfOwned = overwriteIfOwned,
                )
                _uiState.update { state ->
                    state.copy(
                        isSaving = false,
                        mode = TodayMode.READING,
                        ownsTodayFile = !hadExternalFile,
                        hasExistingDiaryOnDisk = true,
                        savedFileName = savedFile.name,
                        errorMessage = null,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { state ->
                    state.copy(
                        isSaving = false,
                        errorMessage = e.message.orEmpty(),
                    )
                }
            }
        }
    }

    fun toggleExerciseCompleted(localId: String) {
        val vault = (vaults.status.value as? VaultStatus.Ready)?.vault ?: activeVault
        var updatedDraft: DiaryDraft? = null
        var overwriteIfOwned = false
        var hadExternalFile = false

        _uiState.update { state ->
            val updatedExercises = state.draft.exercises.map { entry ->
                if (entry.localId == localId) entry.copy(completed = !entry.completed) else entry
            }
            val nextDraft = state.draft.copy(exercises = updatedExercises)
            updatedDraft = nextDraft
            overwriteIfOwned = state.ownsTodayFile
            hadExternalFile = state.hasExistingDiaryOnDisk && !overwriteIfOwned
            state.copy(draft = nextDraft)
        }

        val targetVault = vault ?: return
        val draftToPersist = updatedDraft ?: return

        saveJob?.cancel()
        saveJob = viewModelScope.launch {
            try {
                diaryFileStore.saveDraft(
                    vault = targetVault,
                    draft = draftToPersist,
                    overwriteIfOwned = overwriteIfOwned,
                )
                _uiState.update { state ->
                    state.copy(
                        ownsTodayFile = !hadExternalFile,
                        hasExistingDiaryOnDisk = true,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(errorMessage = e.message.orEmpty()) }
            }
        }
    }

    fun consumeSavedToast() {
        _uiState.update { it.copy(savedFileName = null) }
    }

    fun clearError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    private fun loadVault(vault: Vault, resetDraft: Boolean) {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            val today = DiaryDate(LocalDate.now().toString())
            _uiState.update { state ->
                state.copy(
                    vaultName = vault.name,
                    isLoading = true,
                    errorMessage = null,
                    draft = if (resetDraft) DiaryDraft(date = today) else state.draft.copy(date = today),
                    mode = if (resetDraft) TodayMode.FOCUS_PICKER else state.mode,
                    ownsTodayFile = if (resetDraft) false else state.ownsTodayFile,
                )
            }
            try {
                val catalog = exerciseCatalogStore.ensureInitialized(vault)
                val existingContent = diaryFileStore.readRaw(vault, today)
                val existsOnDisk = existingContent != null
                _uiState.update { state ->
                    state.copy(
                        vaultName = vault.name,
                        catalog = catalog,
                        isLoading = false,
                        hasExistingDiaryOnDisk = existsOnDisk,
                        ownsTodayFile = if (resetDraft) false else state.ownsTodayFile,
                        errorMessage = null,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { state ->
                    state.copy(
                        isLoading = false,
                        errorMessage = e.message.orEmpty(),
                    )
                }
            }
        }
    }

    companion object {
        fun factory(
            vaults: VaultRepository,
            diaryFileStore: DiaryFileStore,
            exerciseCatalogStore: ExerciseCatalogStore,
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                TodayViewModel(
                    vaults = vaults,
                    diaryFileStore = diaryFileStore,
                    exerciseCatalogStore = exerciseCatalogStore,
                )
            }
        }
    }
}
