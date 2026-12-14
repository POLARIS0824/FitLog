package com.example.fitlog.feature.template

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.fitlog.core.model.TrainingTemplate
import com.example.fitlog.core.model.Vault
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
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class TemplateListViewModel(
    private val vaults: VaultRepository,
    private val templateStore: TrainingTemplateStore,
    private val catalogStore: ExerciseCatalogStore,
) : ViewModel() {
    private val _uiState = MutableStateFlow(TemplateListUiState())
    val uiState: StateFlow<TemplateListUiState> = _uiState.asStateFlow()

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
                                templates = emptyList(),
                                searchQuery = "",
                                filteredTemplates = emptyList(),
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
            -> Unit
            TemplateListAction.ToggleReordering -> toggleReordering()
            is TemplateListAction.MoveTemplate -> moveTemplate(action.fromIndex, action.toIndex)
            TemplateListAction.CommitReorder -> commitReorder()
            TemplateListAction.OpenCreateSheet -> _uiState.update {
                it.copy(
                    isReordering = false,
                    overlay = TemplateListOverlay.CreateTemplate,
                    searchQuery = "",
                    filteredTemplates = emptyList(),
                )
            }
            TemplateListAction.DismissOverlay -> _uiState.update {
                it.copy(
                    overlay = TemplateListOverlay.None,
                    searchQuery = "",
                    filteredTemplates = emptyList(),
                )
            }
            is TemplateListAction.UpdateSearchQuery -> updateSearchQuery(action.query)
            is TemplateListAction.CreateTemplate -> createTemplate(action.name)
            TemplateListAction.ClearError -> _uiState.update { it.copy(error = null) }
        }
    }

    private fun startObserving(vault: Vault) {
        observeJob?.cancel()
        observeJob = viewModelScope.launch {
            val catalog = runCatching { catalogStore.ensureInitialized(vault) }
                .getOrDefault(ExerciseCatalogStore.DEFAULT_EXERCISES)
            templateStore.observe(vault, catalog)
                .catch { e ->
                    if (e is CancellationException) throw e
                    _uiState.update { it.copy(isLoading = false, error = TemplateError.fromThrowable(e)) }
                }
                .collect { templates ->
                    _uiState.update { state ->
                        if (state.isReordering && reorderDirty) {
                            state.copy(isLoading = false)
                        } else {
                            state.copy(
                                isLoading = false,
                                templates = templates,
                                filteredTemplates = filterTemplates(templates, state.searchQuery),
                            )
                        }
                    }
                }
        }
    }

    private fun toggleReordering() {
        val wasReordering = _uiState.value.isReordering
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
        val trimmed = rawName.trim()
        if (trimmed.isEmpty()) return
        val vault = currentVault() ?: return
        _uiState.update {
            it.copy(
                overlay = TemplateListOverlay.None,
                searchQuery = "",
                filteredTemplates = emptyList(),
            )
        }
        viewModelScope.launch {
            try {
                templateStore.createTemplate(vault, trimmed)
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
                filteredTemplates = filterTemplates(state.templates, query),
            )
        }
    }

    private fun filterTemplates(
        templates: List<TrainingTemplate>,
        query: String,
    ): List<TrainingTemplate> = if (query.isBlank()) {
        emptyList()
    } else {
        CatalogSearchMatcher.searchTemplates(templates, query)
    }

    private fun currentVault(): Vault? =
        (vaults.status.value as? VaultStatus.Ready)?.vault ?: activeVault

    companion object {
        fun factory(
            vaults: VaultRepository,
            templateStore: TrainingTemplateStore,
            catalogStore: ExerciseCatalogStore,
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                TemplateListViewModel(vaults, templateStore, catalogStore)
            }
        }
    }
}
