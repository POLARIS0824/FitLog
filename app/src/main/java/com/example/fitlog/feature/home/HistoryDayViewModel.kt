package com.example.fitlog.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.fitlog.core.model.DiaryDate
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
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class HistoryDayViewModel(
    private val dateIso: String,
    private val vaults: VaultRepository,
    private val diaryFileStore: DiaryFileStore,
) : ViewModel() {
    private val targetDate: DiaryDate? = DiaryDate.parseOrNull(dateIso)

    private val _uiState = MutableStateFlow(HistoryDayUiState(dateIso = dateIso))
    val uiState: StateFlow<HistoryDayUiState> = _uiState.asStateFlow()

    private var activeVault: Vault? = null
    private var loadJob: Job? = null
    private var observerJob: Job? = null

    init {
        if (targetDate == null) {
            _uiState.update {
                it.copy(
                    isLoading = false,
                    errorMessage = "Invalid diary date: $dateIso",
                )
            }
        } else {
            viewModelScope.launch {
                vaults.status.collectLatest { status ->
                    when (status) {
                        is VaultStatus.Ready -> {
                            activeVault = status.vault
                            loadDay(status.vault, targetDate)
                            observeDayChanges(status.vault, targetDate)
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
                                    content = "",
                                    fileExists = false,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    fun retry() {
        val date = targetDate ?: return
        vaults.refresh()
        val vault = (vaults.status.value as? VaultStatus.Ready)?.vault ?: activeVault ?: return
        loadDay(vault, date)
    }

    fun clearReviewError() {
        _uiState.update { it.copy(reviewErrorMessage = null) }
    }

    fun appendReview(text: String, onSuccess: () -> Unit) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return
        val date = targetDate ?: return
        val vault = (vaults.status.value as? VaultStatus.Ready)?.vault ?: activeVault ?: return
        if (_uiState.value.isAppendingReview) return

        viewModelScope.launch {
            _uiState.update { it.copy(isAppendingReview = true, reviewErrorMessage = null) }
            try {
                val todayDate = DiaryDate(LocalDate.now().toString())
                diaryFileStore.appendReview(
                    vault = vault,
                    targetDate = date,
                    reviewDate = todayDate,
                    text = trimmed,
                )
                val updatedRaw = diaryFileStore.readRaw(vault, date)
                _uiState.update {
                    it.copy(
                        isAppendingReview = false,
                        content = updatedRaw.orEmpty(),
                        fileExists = updatedRaw != null,
                        errorMessage = null,
                        reviewErrorMessage = null,
                    )
                }
                onSuccess()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isAppendingReview = false,
                        reviewErrorMessage = e.message.orEmpty(),
                    )
                }
            }
        }
    }

    private fun observeDayChanges(vault: Vault, date: DiaryDate) {
        observerJob?.cancel()
        observerJob = viewModelScope.launch {
            diaryFileStore.observeChanges(vault)
                .filter { it == date }
                .collect {
                    loadDay(vault, date)
                }
        }
    }

    private fun loadDay(vault: Vault, date: DiaryDate) {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            _uiState.update { state ->
                state.copy(
                    isLoading = state.content.isEmpty(),
                    errorMessage = null,
                )
            }
            try {
                val raw = diaryFileStore.readRaw(vault, date)
                _uiState.update { state ->
                    state.copy(
                        isLoading = false,
                        content = raw.orEmpty(),
                        fileExists = raw != null,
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
            dateIso: String,
            vaults: VaultRepository,
            diaryFileStore: DiaryFileStore,
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                HistoryDayViewModel(
                    dateIso = dateIso,
                    vaults = vaults,
                    diaryFileStore = diaryFileStore,
                )
            }
        }
    }
}
