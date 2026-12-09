package com.example.fitlog.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.fitlog.core.model.Vault
import com.example.fitlog.core.vault.DiaryFileStore
import com.example.fitlog.core.vault.ExerciseCatalogStore
import com.example.fitlog.core.vault.VaultRepository
import com.example.fitlog.core.vault.VaultStatus
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class HomeViewModel(
    private val vaults: VaultRepository,
    private val diaryFileStore: DiaryFileStore,
    private val exerciseCatalogStore: ExerciseCatalogStore,
) : ViewModel() {
    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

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
                            _uiState.update { it.copy(diaries = emptyList(), errorMessage = null) }
                        }
                        if (changed || _uiState.value.isLoading) {
                            loadVault(status.vault, isRefresh = false)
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
                                isRefreshing = false,
                                diaries = emptyList(),
                            )
                        }
                    }
                }
            }
        }
    }

    fun refresh() {
        vaults.refresh()
        val vault = (vaults.status.value as? VaultStatus.Ready)?.vault ?: activeVault ?: return
        loadVault(vault, isRefresh = true)
    }

    private fun loadVault(vault: Vault, isRefresh: Boolean) {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            _uiState.update { state ->
                state.copy(
                    vaultName = vault.name,
                    isLoading = !isRefresh && state.diaries.isEmpty(),
                    isRefreshing = isRefresh,
                    errorMessage = null,
                )
            }
            try {
                exerciseCatalogStore.ensureInitialized(vault)
                val diaries = diaryFileStore.listDiaries(vault)
                _uiState.update { state ->
                    state.copy(
                        vaultName = vault.name,
                        isLoading = false,
                        isRefreshing = false,
                        diaries = diaries,
                        errorMessage = null,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { state ->
                    state.copy(
                        isLoading = false,
                        isRefreshing = false,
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
                HomeViewModel(
                    vaults = vaults,
                    diaryFileStore = diaryFileStore,
                    exerciseCatalogStore = exerciseCatalogStore,
                )
            }
        }
    }
}
