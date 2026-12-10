package com.example.fitlog.feature.catalog

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.fitlog.core.model.ExerciseDefinition
import com.example.fitlog.core.model.ExerciseId
import com.example.fitlog.core.model.Vault
import com.example.fitlog.core.model.WeightBasis
import com.example.fitlog.core.model.WeightUnit
import com.example.fitlog.core.vault.ExerciseCatalogStore
import com.example.fitlog.core.vault.VaultRepository
import com.example.fitlog.core.vault.VaultStatus
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class CatalogViewModel(
    private val vaults: VaultRepository,
    private val exerciseCatalogStore: ExerciseCatalogStore,
) : ViewModel() {
    private val _uiState = MutableStateFlow(CatalogUiState())
    val uiState: StateFlow<CatalogUiState> = _uiState.asStateFlow()

    private var activeVault: Vault? = null
    private var loadJob: Job? = null

    init {
        viewModelScope.launch {
            vaults.status.collectLatest { status ->
                when (status) {
                    is VaultStatus.Ready -> {
                        val changed = activeVault?.id != status.vault.id
                        activeVault = status.vault
                        if (changed) {
                            _uiState.update {
                                it.copy(
                                    exercises = emptyList(),
                                    editor = null,
                                    errorMessage = null,
                                )
                            }
                        }
                        if (changed || _uiState.value.isLoading) {
                            observeCatalog(status.vault)
                        }
                    }
                    VaultStatus.Checking -> {
                        _uiState.update { it.copy(isLoading = true) }
                    }
                    VaultStatus.None, is VaultStatus.Unavailable -> {
                        activeVault = null
                        loadJob?.cancel()
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                isSaving = false,
                                exercises = emptyList(),
                                editor = null,
                            )
                        }
                    }
                }
            }
        }
    }

    fun retry() {
        vaults.refresh()
        val vault = currentVault() ?: return
        observeCatalog(vault)
    }

    fun onQueryChange(query: String) {
        _uiState.update { it.copy(query = query) }
    }

    fun openNewEditor() {
        _uiState.update { it.copy(editor = CatalogEditorState(), errorMessage = null) }
    }

    fun openEditEditor(exercise: ExerciseDefinition) {
        _uiState.update {
            it.copy(
                editor = CatalogEditorState(
                    editingId = exercise.id,
                    canonicalName = exercise.canonicalName,
                    aliasesInput = exercise.aliases.joinToString(", "),
                    defaultBasis = exercise.defaultBasis,
                ),
                errorMessage = null,
            )
        }
    }

    fun dismissEditor() {
        if (_uiState.value.isSaving) return
        _uiState.update { it.copy(editor = null) }
    }

    fun onEditorNameChange(value: String) {
        _uiState.update { state ->
            val editor = state.editor ?: return@update state
            state.copy(editor = editor.copy(canonicalName = value))
        }
    }

    fun onEditorAliasesChange(value: String) {
        _uiState.update { state ->
            val editor = state.editor ?: return@update state
            state.copy(editor = editor.copy(aliasesInput = value))
        }
    }

    fun onEditorBasisChange(basis: WeightBasis) {
        _uiState.update { state ->
            val editor = state.editor ?: return@update state
            state.copy(editor = editor.copy(defaultBasis = basis))
        }
    }

    fun saveEditor() {
        val state = _uiState.value
        if (state.isSaving) return
        val editor = state.editor ?: return
        val canonicalName = editor.canonicalName.trim()
        if (canonicalName.isEmpty()) return
        val vault = currentVault() ?: return

        val aliases = parseAliases(editor.aliasesInput, canonicalName)
        val currentList = state.exercises
        val updated = if (editor.editingId != null) {
            currentList.map { existing ->
                if (existing.id == editor.editingId) {
                    existing.copy(
                        canonicalName = canonicalName,
                        aliases = aliases,
                        defaultBasis = editor.defaultBasis,
                    )
                } else {
                    existing
                }
            }
        } else {
            val existingIds = currentList.mapTo(HashSet()) { it.id.value }
            val newId = generateExerciseId(existingIds)
            currentList + ExerciseDefinition(
                id = newId,
                canonicalName = canonicalName,
                aliases = aliases,
                defaultBasis = editor.defaultBasis,
                defaultUnit = WeightUnit.KG,
            )
        }

        persistCatalog(vault, updated)
    }

    fun deleteEditing() {
        val state = _uiState.value
        if (state.isSaving) return
        val editingId = state.editor?.editingId ?: return
        val vault = currentVault() ?: return

        val updated = state.exercises.filterNot { it.id == editingId }
        persistCatalog(vault, updated)
    }

    private fun currentVault(): Vault? =
        (vaults.status.value as? VaultStatus.Ready)?.vault ?: activeVault

    private fun observeCatalog(vault: Vault) {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            _uiState.update { state ->
                state.copy(
                    isLoading = state.exercises.isEmpty(),
                    errorMessage = null,
                )
            }
            exerciseCatalogStore.observe(vault)
                .catch { e ->
                    if (e is CancellationException) throw e
                    _uiState.update { state ->
                        state.copy(
                            isLoading = false,
                            errorMessage = e.message.orEmpty(),
                        )
                    }
                }
                .collect { exercises ->
                    _uiState.update { state ->
                        state.copy(
                            isLoading = false,
                            exercises = exercises,
                            errorMessage = null,
                        )
                    }
                }
        }
    }

    private fun persistCatalog(vault: Vault, updated: List<ExerciseDefinition>) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, errorMessage = null) }
            try {
                exerciseCatalogStore.save(vault, updated)
                _uiState.update { state ->
                    state.copy(
                        isSaving = false,
                        exercises = updated,
                        editor = null,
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

    private fun parseAliases(raw: String, canonicalName: String): List<String> {
        val seen = LinkedHashSet<String>()
        val result = ArrayList<String>()
        raw.split(',', '，', '、', '\n')
            .map { it.trim() }
            .filter { it.isNotEmpty() && !it.equals(canonicalName, ignoreCase = true) }
            .forEach { alias ->
                val key = alias.lowercase()
                if (seen.add(key)) {
                    result += alias
                }
            }
        return result
    }

    private fun generateExerciseId(existingIds: Set<String>): ExerciseId {
        var candidate: String
        do {
            candidate = "ex_${UUID.randomUUID().toString().replace("-", "").take(12)}"
        } while (candidate in existingIds)
        return ExerciseId(candidate)
    }

    companion object {
        fun factory(
            vaults: VaultRepository,
            exerciseCatalogStore: ExerciseCatalogStore,
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                CatalogViewModel(
                    vaults = vaults,
                    exerciseCatalogStore = exerciseCatalogStore,
                )
            }
        }
    }
}
