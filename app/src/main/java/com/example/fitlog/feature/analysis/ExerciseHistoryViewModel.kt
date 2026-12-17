package com.example.fitlog.feature.analysis

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.fitlog.core.analysis.AnalysisEngine
import com.example.fitlog.core.analysis.ExerciseHistoryRange
import com.example.fitlog.core.analysis.ExerciseHistoryStats
import com.example.fitlog.core.index.VaultWorkoutIndex
import com.example.fitlog.core.model.Vault
import com.example.fitlog.core.vault.ExerciseCatalogStore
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
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class ExerciseHistoryViewModel(
    private val exerciseKey: String,
    private val vaults: VaultRepository,
    private val workoutIndex: VaultWorkoutIndex,
    private val exerciseCatalog: ExerciseCatalogStore,
    private val trainingTemplates: TrainingTemplateStore,
    private val todayProvider: () -> LocalDate = { LocalDate.now() },
) : ViewModel() {

    private sealed interface SessionUpdate {
        data object Loading : SessionUpdate
        data object NotFound : SessionUpdate
        data class Ready(val stats: ExerciseHistoryStats) : SessionUpdate
        data class LoadError(val error: AnalysisError) : SessionUpdate
    }

    private val selectedMetric = MutableStateFlow(ExerciseHistoryMetric.WEIGHT)
    private val selectedRange = MutableStateFlow(ExerciseHistoryRange.WEEK)

    private val retryTrigger = MutableSharedFlow<Unit>(
        extraBufferCapacity = 1,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )

    private val _uiState = MutableStateFlow(
        ExerciseHistoryUiState(exerciseKey = exerciseKey),
    )
    val uiState: StateFlow<ExerciseHistoryUiState> = _uiState.asStateFlow()

    init {
        val sessionFlow = vaults.status.flatMapLatest { status ->
            when (status) {
                VaultStatus.Checking -> flowOf(SessionUpdate.Loading)
                VaultStatus.None, is VaultStatus.Unavailable -> flowOf(SessionUpdate.NotFound)
                is VaultStatus.Ready -> retryTrigger
                    .onStart { emit(Unit) }
                    .flatMapLatest { observeVaultSession(status.vault) }
            }
        }

        viewModelScope.launch {
            combine(
                sessionFlow,
                selectedMetric,
                selectedRange,
            ) { session, metric, range ->
                val loadState = when (session) {
                    SessionUpdate.Loading -> ExerciseHistoryLoadState.Loading
                    SessionUpdate.NotFound -> ExerciseHistoryLoadState.NotFound
                    is SessionUpdate.Ready -> ExerciseHistoryLoadState.Ready(session.stats)
                    is SessionUpdate.LoadError -> ExerciseHistoryLoadState.Error(session.error)
                }
                ExerciseHistoryUiState(
                    exerciseKey = exerciseKey,
                    selectedMetric = metric,
                    selectedRange = range,
                    loadState = loadState,
                )
            }.collect { state ->
                _uiState.value = state
            }
        }
    }

    fun onAction(action: ExerciseHistoryAction) {
        when (action) {
            is ExerciseHistoryAction.SelectMetric -> {
                selectedMetric.value = action.metric
            }
            is ExerciseHistoryAction.SelectRange -> {
                selectedRange.value = action.range
            }
            is ExerciseHistoryAction.OpenDiaryDate -> Unit
            ExerciseHistoryAction.RetryLoad -> {
                retryTrigger.tryEmit(Unit)
            }
        }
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

    private fun observeVaultSession(vault: Vault): Flow<SessionUpdate> =
        combine(
            workoutIndex.observe(vault),
            exerciseCatalog.observe(vault),
            trainingTemplates.observe(vault),
            selectedRange,
        ) { snapshot, catalog, templates, range ->
            val stats = AnalysisEngine.computeExerciseHistory(
                records = snapshot.records,
                catalog = catalog,
                exerciseKey = exerciseKey,
                range = range,
                today = todayProvider(),
                templates = templates,
            )
            if (stats == null) {
                SessionUpdate.NotFound
            } else {
                SessionUpdate.Ready(stats)
            }
        }
            .flowOn(Dispatchers.Default)
            .onStart { emit(SessionUpdate.Loading) }
            .catch { cause ->
                if (cause is CancellationException || cause !is Exception) throw cause
                emit(SessionUpdate.LoadError(cause.toAnalysisError()))
            }

    private fun Throwable.toAnalysisError(): AnalysisError =
        message?.takeIf { it.isNotBlank() }
            ?.let { AnalysisError.Message(it) }
            ?: AnalysisError.Generic

    companion object {
        fun factory(
            exerciseKey: String,
            vaults: VaultRepository,
            workoutIndex: VaultWorkoutIndex,
            exerciseCatalog: ExerciseCatalogStore,
            trainingTemplates: TrainingTemplateStore,
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                ExerciseHistoryViewModel(
                    exerciseKey = exerciseKey,
                    vaults = vaults,
                    workoutIndex = workoutIndex,
                    exerciseCatalog = exerciseCatalog,
                    trainingTemplates = trainingTemplates,
                )
            }
        }
    }
}
