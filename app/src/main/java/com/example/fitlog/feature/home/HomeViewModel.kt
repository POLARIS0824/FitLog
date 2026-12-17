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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.retryWhen
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModel(
    private val vaults: VaultRepository,
    private val diaryFileStore: DiaryFileStore,
    private val trainingTemplateStore: TrainingTemplateStore,
    private val todayProvider: () -> LocalDate = { LocalDate.now() },
) : ViewModel() {
    private sealed interface SessionUpdate {
        data object Loading : SessionUpdate
        data object Empty : SessionUpdate
        data class Ready(val sections: List<HomeDiarySection>) : SessionUpdate
        data class LoadError(val error: HomeError) : SessionUpdate
    }

    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    private val retryTrigger = MutableSharedFlow<Unit>(
        extraBufferCapacity = 1,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )
    private val refreshTrigger = MutableSharedFlow<Unit>(
        extraBufferCapacity = 1,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )

    init {
        viewModelScope.launch {
            vaults.status
                .flatMapLatest { status ->
                    when (status) {
                        VaultStatus.Checking -> flowOf(SessionUpdate.Loading)
                        VaultStatus.None, is VaultStatus.Unavailable -> flowOf(SessionUpdate.Empty)
                        is VaultStatus.Ready -> retryTrigger
                            .onStart { emit(Unit) }
                            .flatMapLatest { observeVaultSession(status.vault) }
                    }
                }
                .collect { update ->
                    when (update) {
                        SessionUpdate.Loading -> {
                            _uiState.value = HomeUiState(loadState = HomeLoadState.Loading)
                        }
                        SessionUpdate.Empty -> {
                            _uiState.value = HomeUiState(
                                loadState = HomeLoadState.Ready(emptyList()),
                            )
                        }
                        is SessionUpdate.Ready -> {
                            _uiState.update {
                                it.copy(loadState = HomeLoadState.Ready(update.sections))
                            }
                        }
                        is SessionUpdate.LoadError -> {
                            _uiState.update {
                                it.copy(loadState = HomeLoadState.Error(update.error))
                            }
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
            HomeAction.RetryLoad -> {
                retryTrigger.tryEmit(Unit)
            }
            HomeAction.ClearError -> {
                _uiState.update { it.copy(error = null) }
            }
        }
    }

    fun refreshIfNeeded() {
        if (_uiState.value.loadState is HomeLoadState.Ready) {
            refreshTrigger.tryEmit(Unit)
        }
    }

    private fun observeVaultSession(vault: Vault): Flow<SessionUpdate> =
        combine(
            observeSummariesSafely(vault),
            observeTemplatesSafely(vault),
        ) { summaries, templates ->
            buildHomeSections(
                summaries = summaries,
                templates = templates,
                today = todayProvider(),
            )
        }
            .flowOn(Dispatchers.Default)
            .map<List<HomeDiarySection>, SessionUpdate> { sections ->
                SessionUpdate.Ready(sections)
            }
            .onStart { emit(SessionUpdate.Loading) }
            .catch { cause ->
                if (cause is CancellationException || cause !is Exception) throw cause
                emit(SessionUpdate.LoadError(cause.toHomeError()))
            }

    private fun observeSummariesSafely(vault: Vault): Flow<List<DiarySummary>> {
        var hasEmitted = false
        return diaryFileStore.observeSummaries(vault, refreshTrigger)
            .onEach { hasEmitted = true }
            .retryWhen { cause, _ ->
                if (cause is CancellationException || cause !is Exception) throw cause
                if (!hasEmitted) {
                    false
                } else {
                    _uiState.update { it.copy(error = cause.toHomeError()) }
                    merge(
                        diaryFileStore.observeChanges(vault).map { Unit },
                        refreshTrigger,
                    ).first()
                    true
                }
            }
    }

    private fun observeTemplatesSafely(vault: Vault): Flow<List<TrainingTemplate>> {
        var hasEmitted = false
        return trainingTemplateStore.observe(vault)
            .onEach { hasEmitted = true }
            .retryWhen { cause, _ ->
                if (cause is CancellationException || cause !is Exception) throw cause
                if (!hasEmitted) {
                    false
                } else {
                    trainingTemplateStore.changes.first()
                    true
                }
            }
    }

    private fun Throwable.toHomeError(): HomeError =
        message?.takeIf { it.isNotBlank() }
            ?.let { HomeError.Message(it) }
            ?: HomeError.Generic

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
