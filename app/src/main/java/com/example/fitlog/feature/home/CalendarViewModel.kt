package com.example.fitlog.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.fitlog.core.model.Vault
import com.example.fitlog.core.vault.DiaryFileStore
import com.example.fitlog.core.vault.VaultRepository
import com.example.fitlog.core.vault.VaultStatus
import java.time.LocalDate
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class CalendarViewModel(
    private val vaults: VaultRepository,
    private val diaryFileStore: DiaryFileStore,
) : ViewModel() {
    private val _uiState = MutableStateFlow(CalendarUiState())
    val uiState: StateFlow<CalendarUiState> = _uiState.asStateFlow()

    private var activeVault: Vault? = null
    private var loadJob: Job? = null
    private var observerJob: Job? = null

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
                                    vaultName = status.vault.name,
                                    months = emptyList(),
                                    totalRecordedDays = 0,
                                    errorMessage = null,
                                )
                            }
                        }
                        if (changed || _uiState.value.isLoading) {
                            loadVault(status.vault, isRefresh = false)
                            observeVaultChanges(status.vault)
                        }
                    }
                    VaultStatus.Checking -> {
                        _uiState.update { it.copy(isLoading = true) }
                    }
                    VaultStatus.None, is VaultStatus.Unavailable -> {
                        activeVault = null
                        loadJob?.cancel()
                        observerJob?.cancel()
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                isRefreshing = false,
                                months = emptyList(),
                                totalRecordedDays = 0,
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

    private fun observeVaultChanges(vault: Vault) {
        observerJob?.cancel()
        observerJob = viewModelScope.launch {
            diaryFileStore.observeChanges(vault).collect {
                loadVault(vault, isRefresh = false)
            }
        }
    }

    private fun loadVault(vault: Vault, isRefresh: Boolean) {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            _uiState.update { state ->
                state.copy(
                    vaultName = vault.name,
                    isLoading = !isRefresh && state.months.isEmpty(),
                    isRefreshing = isRefresh,
                    errorMessage = null,
                )
            }
            try {
                val diaries = diaryFileStore.listDiaries(vault)
                val months = buildCalendarMonths(entries = diaries, today = LocalDate.now())
                _uiState.update { state ->
                    state.copy(
                        vaultName = vault.name,
                        isLoading = false,
                        isRefreshing = false,
                        months = months,
                        totalRecordedDays = diaries.size,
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
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                CalendarViewModel(
                    vaults = vaults,
                    diaryFileStore = diaryFileStore,
                )
            }
        }
    }
}
