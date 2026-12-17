package com.example.fitlog.feature.analysis

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.fitlog.core.analysis.AnalysisEngine
import com.example.fitlog.core.analysis.ExerciseLibraryItem
import com.example.fitlog.core.analysis.ExerciseLibraryStats
import com.example.fitlog.core.analysis.MonthlyOverviewStats
import com.example.fitlog.core.index.VaultWorkoutIndex
import com.example.fitlog.core.model.Vault
import com.example.fitlog.core.model.normalizeLookupKey
import com.example.fitlog.core.vault.AnalysisPreferences
import com.example.fitlog.core.vault.AnalysisPreferencesStore
import com.example.fitlog.core.vault.ExerciseCatalogStore
import com.example.fitlog.core.vault.VaultRepository
import com.example.fitlog.core.vault.VaultStatus
import java.time.LocalDate
import java.time.YearMonth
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
import kotlinx.coroutines.flow.update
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
        val selectedYearMonth: YearMonth,
        val earliestMonth: YearMonth,
        val currentMonth: YearMonth,
        val weeklyGoalDays: Int,
        val overview: MonthlyOverviewStats,
        val library: ExerciseLibraryStats,
    )

    private sealed interface SessionUpdate {
        data object Loading : SessionUpdate
        data class Empty(val selectedYearMonth: YearMonth, val currentMonth: YearMonth) : SessionUpdate
        data class Ready(val computed: ComputedAnalysis) : SessionUpdate
        data class LoadError(val error: AnalysisError) : SessionUpdate
    }

    private val initialMonth = YearMonth.from(todayProvider())
    private val selectedYearMonth = MutableStateFlow(initialMonth)
    private val selectedTab = MutableStateFlow(AnalysisTab.OVERVIEW)
    private val searchQuery = MutableStateFlow("")
    private val selectedFilter = MutableStateFlow<MuscleFilter>(MuscleFilter.All)
    private val overlay = MutableStateFlow<AnalysisOverlay>(AnalysisOverlay.None)

    @Volatile
    private var earliestMonth: YearMonth = initialMonth

    private val retryTrigger = MutableSharedFlow<Unit>(
        extraBufferCapacity = 1,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )

    private val _uiState = MutableStateFlow(
        AnalysisUiState(selectedYearMonth = initialMonth),
    )
    val uiState: StateFlow<AnalysisUiState> = _uiState.asStateFlow()

    init {
        val sessionFlow = vaults.status.flatMapLatest { status ->
            when (status) {
                VaultStatus.Checking -> flowOf(SessionUpdate.Loading)
                VaultStatus.None, is VaultStatus.Unavailable -> selectedYearMonth.flatMapLatest { month ->
                    flowOf(SessionUpdate.Empty(month, YearMonth.from(todayProvider())))
                }
                is VaultStatus.Ready -> retryTrigger
                    .onStart { emit(Unit) }
                    .flatMapLatest { observeVaultSession(status.vault) }
            }
        }

        viewModelScope.launch {
            combine(
                sessionFlow,
                selectedTab,
                searchQuery,
                selectedFilter,
                overlay,
            ) { session, tab, query, filter, currentOverlay ->
                buildUiState(
                    session = session,
                    tab = tab,
                    query = query,
                    filter = filter,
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
            AnalysisAction.PreviousMonth -> {
                val currentMonth = YearMonth.from(todayProvider())
                val minMonth = minOf(earliestMonth, currentMonth)
                selectedYearMonth.update { current ->
                    current.minusMonths(1).coerceIn(minMonth, currentMonth)
                }
            }
            AnalysisAction.NextMonth -> {
                val currentMonth = YearMonth.from(todayProvider())
                val minMonth = minOf(earliestMonth, currentMonth)
                selectedYearMonth.update { current ->
                    current.plusMonths(1).coerceIn(minMonth, currentMonth)
                }
            }
            AnalysisAction.ResetToCurrentMonth -> {
                selectedYearMonth.value = YearMonth.from(todayProvider())
            }
            is AnalysisAction.UpdateSearchQuery -> {
                searchQuery.value = action.query
            }
            is AnalysisAction.SelectMuscleFilter -> {
                selectedFilter.value = action.filter
            }
            AnalysisAction.OpenWeeklyGoalSheet -> {
                overlay.value = AnalysisOverlay.WeeklyGoalSheet
            }
            AnalysisAction.DismissOverlay -> {
                overlay.value = AnalysisOverlay.None
            }
            is AnalysisAction.SaveWeeklyGoalDays -> {
                overlay.value = AnalysisOverlay.None
                viewModelScope.launch {
                    analysisPreferences.setWeeklyGoalDays(action.days)
                }
            }
            is AnalysisAction.OpenExerciseHistory -> Unit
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
            selectedYearMonth,
        ) { snapshot, catalog, prefs, month ->
            val today = todayProvider()
            val currentMonth = YearMonth.from(today)
            val earliest = snapshot.records.firstOrNull()
                ?.let { YearMonth.from(LocalDate.parse(it.date.iso)) }
                ?: currentMonth
            earliestMonth = earliest
            val overview = AnalysisEngine.computeOverview(
                records = snapshot.records,
                catalog = catalog,
                selectedYearMonth = month,
                weeklyGoalDays = prefs.weeklyGoalDays,
                today = today,
            )
            val library = AnalysisEngine.computeExerciseLibrary(
                records = snapshot.records,
                catalog = catalog,
                selectedYearMonth = month,
            )
            SessionUpdate.Ready(
                ComputedAnalysis(
                    selectedYearMonth = month,
                    earliestMonth = earliest,
                    currentMonth = currentMonth,
                    weeklyGoalDays = prefs.weeklyGoalDays,
                    overview = overview,
                    library = library,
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
        query: String,
        filter: MuscleFilter,
        currentOverlay: AnalysisOverlay,
    ): AnalysisUiState = when (session) {
        SessionUpdate.Loading -> AnalysisUiState(
            selectedYearMonth = selectedYearMonth.value,
            selectedTab = tab,
            searchQuery = query,
            selectedFilter = filter,
            weeklyGoalDays = _uiState.value.weeklyGoalDays,
            overlay = currentOverlay,
            loadState = AnalysisLoadState.Loading,
        )

        is SessionUpdate.Empty -> {
            earliestMonth = session.currentMonth
            val overview = AnalysisEngine.computeOverview(
                records = emptyList(),
                catalog = emptyList(),
                selectedYearMonth = session.selectedYearMonth,
                weeklyGoalDays = AnalysisPreferences.DEFAULT_WEEKLY_GOAL_DAYS,
                today = todayProvider(),
            )
            AnalysisUiState(
                selectedYearMonth = session.selectedYearMonth,
                selectedTab = tab,
                searchQuery = query,
                selectedFilter = MuscleFilter.All,
                weeklyGoalDays = AnalysisPreferences.DEFAULT_WEEKLY_GOAL_DAYS,
                overlay = currentOverlay,
                loadState = AnalysisLoadState.Ready(
                    overview = overview,
                    availableFilters = listOf(MuscleFilter.All),
                    filteredExercises = emptyList(),
                    totalExerciseCount = 0,
                    canGoPreviousMonth = session.selectedYearMonth > session.currentMonth,
                    canGoNextMonth = session.selectedYearMonth < session.currentMonth,
                ),
            )
        }

        is SessionUpdate.LoadError -> AnalysisUiState(
            selectedYearMonth = selectedYearMonth.value,
            selectedTab = tab,
            searchQuery = query,
            selectedFilter = filter,
            weeklyGoalDays = _uiState.value.weeklyGoalDays,
            overlay = currentOverlay,
            loadState = AnalysisLoadState.Error(session.error),
        )

        is SessionUpdate.Ready -> {
            val computed = session.computed
            val availableFilters = listOf(MuscleFilter.All) + computed.library.availableMuscles.map { muscle ->
                if (muscle == null) MuscleFilter.Other else MuscleFilter.Specific(muscle)
            }
            val effectiveFilter = if (filter in availableFilters) filter else MuscleFilter.All
            val filteredExercises = computed.library.items.filter { item ->
                matchesFilter(item, effectiveFilter) && matchesSearch(item, query)
            }
            AnalysisUiState(
                selectedYearMonth = computed.selectedYearMonth,
                selectedTab = tab,
                searchQuery = query,
                selectedFilter = effectiveFilter,
                weeklyGoalDays = computed.weeklyGoalDays,
                overlay = currentOverlay,
                loadState = AnalysisLoadState.Ready(
                    overview = computed.overview,
                    availableFilters = availableFilters,
                    filteredExercises = filteredExercises,
                    totalExerciseCount = computed.library.items.size,
                    canGoPreviousMonth = computed.selectedYearMonth > computed.earliestMonth,
                    canGoNextMonth = computed.selectedYearMonth < computed.currentMonth,
                ),
            )
        }
    }

    private fun matchesFilter(item: ExerciseLibraryItem, filter: MuscleFilter): Boolean = when (filter) {
        MuscleFilter.All -> true
        is MuscleFilter.Specific -> item.primaryMuscle == filter.muscle
        MuscleFilter.Other -> item.primaryMuscle == null
    }

    private fun matchesSearch(item: ExerciseLibraryItem, rawQuery: String): Boolean {
        val trimmed = rawQuery.trim()
        if (trimmed.isEmpty()) return true
        val normalizedQuery = normalizeLookupKey(trimmed)
        if (item.name.contains(trimmed, ignoreCase = true)) return true
        if (normalizedQuery.isNotEmpty() && normalizeLookupKey(item.name).contains(normalizedQuery)) return true
        return item.aliases.any { alias ->
            alias.contains(trimmed, ignoreCase = true) ||
                (normalizedQuery.isNotEmpty() && normalizeLookupKey(alias).contains(normalizedQuery))
        }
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
