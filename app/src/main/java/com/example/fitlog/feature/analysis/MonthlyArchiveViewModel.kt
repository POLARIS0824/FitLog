package com.example.fitlog.feature.analysis

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.fitlog.core.analysis.AnalysisEngine
import com.example.fitlog.core.index.VaultWorkoutIndex
import com.example.fitlog.core.model.Vault
import com.example.fitlog.core.vault.AnalysisPreferences
import com.example.fitlog.core.vault.ExerciseCatalogStore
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
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class MonthlyArchiveViewModel(
    private val vaults: VaultRepository,
    private val workoutIndex: VaultWorkoutIndex,
    private val exerciseCatalog: ExerciseCatalogStore,
    private val todayProvider: () -> LocalDate = { LocalDate.now() },
) : ViewModel() {

    private val retryTrigger = MutableSharedFlow<Unit>(
        extraBufferCapacity = 1,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )

    private val _uiState = MutableStateFlow(MonthlyArchiveUiState())
    val uiState: StateFlow<MonthlyArchiveUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            vaults.status.flatMapLatest { status ->
                when (status) {
                    VaultStatus.Checking -> flowOf(MonthlyArchiveLoadState.Loading)
                    VaultStatus.None, is VaultStatus.Unavailable -> flowOf(
                        MonthlyArchiveLoadState.Ready(emptyList()),
                    )
                    is VaultStatus.Ready -> retryTrigger
                        .onStart { emit(Unit) }
                        .flatMapLatest { observeVaultSession(status.vault) }
                }
            }.collect { loadState ->
                _uiState.value = MonthlyArchiveUiState(loadState = loadState)
            }
        }
    }

    fun retry() {
        retryTrigger.tryEmit(Unit)
    }

    fun refreshIfNeeded() {
        val readyVault = (vaults.status.value as? VaultStatus.Ready)?.vault ?: return
        viewModelScope.launch {
            try {
                workoutIndex.refreshIfChanged(readyVault)
            } catch (cause: CancellationException) {
                throw cause
            } catch (_: Exception) {
            }
        }
    }

    private fun observeVaultSession(vault: Vault): Flow<MonthlyArchiveLoadState> =
        combine(
            workoutIndex.observe(vault),
            exerciseCatalog.observe(vault),
        ) { snapshot, catalog ->
            val dashboard = AnalysisEngine.computeDashboard(
                records = snapshot.records,
                catalog = catalog,
                weeklyTargetSets = AnalysisPreferences.DEFAULT_WEEKLY_TARGET_SETS,
                today = todayProvider(),
            )
            MonthlyArchiveLoadState.Ready(dashboard.profileArchive.monthlyArchive) as MonthlyArchiveLoadState
        }
            .flowOn(Dispatchers.Default)
            .onStart { emit(MonthlyArchiveLoadState.Loading) }
            .catch { cause ->
                if (cause is CancellationException || cause !is Exception) throw cause
                val error = cause.message?.takeIf { it.isNotBlank() }
                    ?.let { AnalysisError.Message(it) }
                    ?: AnalysisError.Generic
                emit(MonthlyArchiveLoadState.Error(error))
            }

    companion object {
        fun factory(
            vaults: VaultRepository,
            workoutIndex: VaultWorkoutIndex,
            exerciseCatalog: ExerciseCatalogStore,
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                MonthlyArchiveViewModel(
                    vaults = vaults,
                    workoutIndex = workoutIndex,
                    exerciseCatalog = exerciseCatalog,
                )
            }
        }
    }
}
