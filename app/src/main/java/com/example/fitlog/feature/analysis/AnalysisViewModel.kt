package com.example.fitlog.feature.analysis

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.fitlog.core.analysis.AnalysisDashboardStats
import com.example.fitlog.core.analysis.AnalysisEngine
import com.example.fitlog.core.index.VaultWorkoutIndex
import com.example.fitlog.core.model.Vault
import com.example.fitlog.core.vault.AnalysisPreferences
import com.example.fitlog.core.vault.AnalysisPreferencesStore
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
class AnalysisViewModel(
    private val vaults: VaultRepository,
    private val workoutIndex: VaultWorkoutIndex,
    private val exerciseCatalog: ExerciseCatalogStore,
    private val analysisPreferences: AnalysisPreferencesStore,
    private val todayProvider: () -> LocalDate = { LocalDate.now() },
) : ViewModel() {

    private data class ComputedAnalysis(
        val weeklyTargetSets: Int,
        val dashboard: AnalysisDashboardStats,
    )

    private sealed interface SessionUpdate {
        data object Loading : SessionUpdate
        data object Empty : SessionUpdate
        data class Ready(val computed: ComputedAnalysis) : SessionUpdate
        data class LoadError(val error: AnalysisError) : SessionUpdate
    }

    private val selectedTab = MutableStateFlow(AnalysisTab.DIAGNOSIS)
    private val overlay = MutableStateFlow<AnalysisOverlay>(AnalysisOverlay.None)

    private val retryTrigger = MutableSharedFlow<Unit>(
        extraBufferCapacity = 1,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )

    private val _uiState = MutableStateFlow(AnalysisUiState())
    val uiState: StateFlow<AnalysisUiState> = _uiState.asStateFlow()

    init {
        val sessionFlow = vaults.status.flatMapLatest { status ->
            when (status) {
                VaultStatus.Checking -> flowOf(SessionUpdate.Loading)
                VaultStatus.None, is VaultStatus.Unavailable -> flowOf(SessionUpdate.Empty)
                is VaultStatus.Ready -> retryTrigger
                    .onStart { emit(Unit) }
                    .flatMapLatest { observeVaultSession(status.vault) }
            }
        }

        viewModelScope.launch {
            combine(
                sessionFlow,
                selectedTab,
                overlay,
            ) { session, tab, currentOverlay ->
                buildUiState(
                    session = session,
                    tab = tab,
                    currentOverlay = currentOverlay,
                )
            }.collect { state ->
                _uiState.value = state
            }
        }
    }

    fun onAction(action: AnalysisAction) {
        when (action) {
            is AnalysisAction.SelectTab -> {
                selectedTab.value = action.tab
            }
            AnalysisAction.OpenWeeklyTargetSetsSheet -> {
                overlay.value = AnalysisOverlay.WeeklyTargetSetsSheet
            }
            is AnalysisAction.OpenMetricInfo -> {
                overlay.value = AnalysisOverlay.MetricInfoDialog(action.topic)
            }
            AnalysisAction.ClickPushPullBalance -> {
                overlay.value = AnalysisOverlay.MetricInfoDialog(AnalysisInfoTopic.MUSCLE_STIMULUS)
            }
            AnalysisAction.DismissOverlay -> {
                overlay.value = AnalysisOverlay.None
            }
            is AnalysisAction.SaveWeeklyTargetSets -> {
                overlay.value = AnalysisOverlay.None
                viewModelScope.launch {
                    try {
                        analysisPreferences.setWeeklyTargetSets(action.sets)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                    }
                }
            }
            is AnalysisAction.OpenExerciseHistory -> Unit
            AnalysisAction.OpenExerciseLibrary -> Unit
            AnalysisAction.OpenMonthlyTonnageArchive -> Unit
            AnalysisAction.RetryLoad -> {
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
            analysisPreferences.preferences,
        ) { snapshot, catalog, prefs ->
            val dashboard = AnalysisEngine.computeDashboard(
                records = snapshot.records,
                catalog = catalog,
                weeklyTargetSets = prefs.weeklyTargetSets,
                today = todayProvider(),
            )
            SessionUpdate.Ready(
                ComputedAnalysis(
                    weeklyTargetSets = prefs.weeklyTargetSets,
                    dashboard = dashboard,
                ),
            ) as SessionUpdate
        }
            .flowOn(Dispatchers.Default)
            .onStart { emit(SessionUpdate.Loading) }
            .catch { cause ->
                if (cause is CancellationException || cause !is Exception) throw cause
                emit(SessionUpdate.LoadError(cause.toAnalysisError()))
            }

    private fun buildUiState(
        session: SessionUpdate,
        tab: AnalysisTab,
        currentOverlay: AnalysisOverlay,
    ): AnalysisUiState = when (session) {
        SessionUpdate.Loading -> AnalysisUiState(
            selectedTab = tab,
            weeklyTargetSets = _uiState.value.weeklyTargetSets,
            overlay = currentOverlay,
            loadState = AnalysisLoadState.Loading,
        )

        SessionUpdate.Empty -> {
            val dashboard = AnalysisEngine.computeDashboard(
                records = emptyList(),
                catalog = emptyList(),
                weeklyTargetSets = AnalysisPreferences.DEFAULT_WEEKLY_TARGET_SETS,
                today = todayProvider(),
            )
            AnalysisUiState(
                selectedTab = tab,
                weeklyTargetSets = AnalysisPreferences.DEFAULT_WEEKLY_TARGET_SETS,
                overlay = currentOverlay,
                loadState = AnalysisLoadState.Ready(
                    diagnosis = dashboard.diagnosis,
                    profileArchive = dashboard.profileArchive,
                ),
            )
        }

        is SessionUpdate.LoadError -> AnalysisUiState(
            selectedTab = tab,
            weeklyTargetSets = _uiState.value.weeklyTargetSets,
            overlay = currentOverlay,
            loadState = AnalysisLoadState.Error(session.error),
        )

        is SessionUpdate.Ready -> AnalysisUiState(
            selectedTab = tab,
            weeklyTargetSets = session.computed.weeklyTargetSets,
            overlay = currentOverlay,
            loadState = AnalysisLoadState.Ready(
                diagnosis = session.computed.dashboard.diagnosis,
                profileArchive = session.computed.dashboard.profileArchive,
            ),
        )
    }

    private fun Throwable.toAnalysisError(): AnalysisError =
        message?.takeIf { it.isNotBlank() }
            ?.let { AnalysisError.Message(it) }
            ?: AnalysisError.Generic

    companion object {
        fun factory(
            vaults: VaultRepository,
            workoutIndex: VaultWorkoutIndex,
            exerciseCatalog: ExerciseCatalogStore,
            analysisPreferences: AnalysisPreferencesStore,
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                AnalysisViewModel(
                    vaults = vaults,
                    workoutIndex = workoutIndex,
                    exerciseCatalog = exerciseCatalog,
                    analysisPreferences = analysisPreferences,
                )
            }
        }
    }
}
