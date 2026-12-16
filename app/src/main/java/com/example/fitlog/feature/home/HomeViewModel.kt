package com.example.fitlog.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.fitlog.core.model.DiarySummary
import com.example.fitlog.core.model.TrainingTemplate
import com.example.fitlog.core.model.Vault
import com.example.fitlog.core.vault.DiaryFileStore
import com.example.fitlog.core.vault.TrainingTemplateStore
import com.example.fitlog.core.vault.VaultRepository
import com.example.fitlog.core.vault.VaultStatus
import java.time.LocalDate
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class HomeViewModel(
    private val vaults: VaultRepository,
    private val diaryFileStore: DiaryFileStore,
    private val trainingTemplateStore: TrainingTemplateStore,
    private val todayProvider: () -> LocalDate = { LocalDate.now() },
) : ViewModel() {
    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    private var activeVault: Vault? = null
    private var latestSummaries: List<DiarySummary> = emptyList()
    private var latestTemplates: List<TrainingTemplate> = emptyList()
    private var hasLoadedOnce: Boolean = false

    private var loadJob: Job? = null
    private var diaryObserverJob: Job? = null
    private var templateObserverJob: Job? = null
    private var deleteJob: Job? = null

    init {
        viewModelScope.launch {
            vaults.status.collectLatest { status ->
                when (status) {
                    is VaultStatus.Ready -> {
                        val changed = activeVault?.id != status.vault.id
                        activeVault = status.vault
                        if (changed || !hasLoadedOnce) {
                            startVaultSession(status.vault)
                        }
                    }
                    VaultStatus.Checking -> {
                        _uiState.update { it.copy(loadState = HomeLoadState.Loading) }
                    }
                    VaultStatus.None, is VaultStatus.Unavailable -> {
                        activeVault = null
                        hasLoadedOnce = false
                        latestSummaries = emptyList()
                        latestTemplates = emptyList()
                        cancelVaultJobs()
                        _uiState.value = HomeUiState(
                            loadState = HomeLoadState.Ready(emptyList()),
                        )
                    }
                }
            }
        }
    }

    fun onAction(action: HomeAction) {
        when (action) {
            is HomeAction.OpenDiary,
            HomeAction.OpenToday,
            HomeAction.OpenCalendar,
            HomeAction.OpenSearch,
            -> Unit
            is HomeAction.RequestDelete -> {
                _uiState.update {
                    it.copy(overlay = HomeOverlay.ConfirmDelete(item = action.item))
                }
            }
            HomeAction.ConfirmDelete -> confirmDelete()
            HomeAction.DismissOverlay -> {
                _uiState.update { it.copy(overlay = HomeOverlay.None) }
            }
            HomeAction.RetryLoad -> {
                activeVault?.let { startVaultSession(it) }
            }
            HomeAction.ClearError -> {
                _uiState.update { it.copy(error = null) }
            }
        }
    }

    fun refreshIfNeeded() {
        val vault = activeVault ?: return
        if (!hasLoadedOnce) return
        reloadSummaries(vault, showLoading = false)
    }

    private fun startVaultSession(vault: Vault) {
        cancelVaultJobs()
        hasLoadedOnce = false
        _uiState.update {
            it.copy(
                loadState = HomeLoadState.Loading,
                overlay = HomeOverlay.None,
                error = null,
            )
        }

        loadJob = viewModelScope.launch {
            try {
                val templates = trainingTemplateStore.load(vault)
                val summaries = diaryFileStore.listDiarySummaries(vault)
                latestTemplates = templates
                latestSummaries = summaries
                hasLoadedOnce = true
                publishSections()
                observeVaultUpdates(vault)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val error = e.message?.takeIf { it.isNotBlank() }
                    ?.let { HomeError.Message(it) }
                    ?: HomeError.Generic
                _uiState.update {
                    it.copy(loadState = HomeLoadState.Error(error))
                }
            }
        }
    }

    private fun observeVaultUpdates(vault: Vault) {
        diaryObserverJob?.cancel()
        diaryObserverJob = viewModelScope.launch {
            diaryFileStore.observeChanges(vault)
                .catch { }
                .collectLatest {
                    reloadSummaries(vault, showLoading = false)
                }
        }

        templateObserverJob?.cancel()
        templateObserverJob = viewModelScope.launch {
            trainingTemplateStore.observe(vault)
                .catch { }
                .collectLatest { templates ->
                    latestTemplates = templates
                    if (hasLoadedOnce) {
                        publishSections()
                    }
                }
        }
    }

    private fun reloadSummaries(vault: Vault, showLoading: Boolean) {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            if (showLoading) {
                _uiState.update { it.copy(loadState = HomeLoadState.Loading) }
            }
            try {
                latestSummaries = diaryFileStore.listDiarySummaries(vault)
                hasLoadedOnce = true
                publishSections()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val error = e.message?.takeIf { it.isNotBlank() }
                    ?.let { HomeError.Message(it) }
                    ?: HomeError.Generic
                if (!hasLoadedOnce) {
                    _uiState.update { it.copy(loadState = HomeLoadState.Error(error)) }
                } else {
                    _uiState.update { it.copy(error = error) }
                }
            }
        }
    }

    private fun confirmDelete() {
        val vault = activeVault ?: return
        val current = _uiState.value.overlay as? HomeOverlay.ConfirmDelete ?: return
        if (current.isSubmitting) return

        _uiState.update {
            it.copy(overlay = current.copy(isSubmitting = true))
        }

        deleteJob?.cancel()
        deleteJob = viewModelScope.launch {
            try {
                diaryFileStore.deleteDiary(vault, current.item.date)
                latestSummaries = latestSummaries.filterNot { it.date == current.item.date }
                _uiState.update {
                    it.copy(
                        overlay = HomeOverlay.None,
                        error = null,
                    )
                }
                publishSections()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val error = e.message?.takeIf { it.isNotBlank() }
                    ?.let { HomeError.Message(it) }
                    ?: HomeError.Generic
                _uiState.update {
                    it.copy(
                        overlay = HomeOverlay.None,
                        error = error,
                    )
                }
            }
        }
    }

    private fun publishSections() {
        val sections = buildHomeSections(
            summaries = latestSummaries,
            templates = latestTemplates,
            today = todayProvider(),
        )
        _uiState.update {
            it.copy(loadState = HomeLoadState.Ready(sections))
        }
    }

    private fun cancelVaultJobs() {
        loadJob?.cancel()
        diaryObserverJob?.cancel()
        templateObserverJob?.cancel()
        deleteJob?.cancel()
    }

    companion object {
        fun factory(
            vaults: VaultRepository,
            diaryFileStore: DiaryFileStore,
            trainingTemplateStore: TrainingTemplateStore,
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                HomeViewModel(
                    vaults = vaults,
                    diaryFileStore = diaryFileStore,
                    trainingTemplateStore = trainingTemplateStore,
                )
            }
        }
    }
}
