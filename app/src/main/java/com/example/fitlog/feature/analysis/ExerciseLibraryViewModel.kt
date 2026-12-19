package com.example.fitlog.feature.analysis

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.fitlog.core.analysis.AnalysisEngine
import com.example.fitlog.core.analysis.AnalysisMuscleCategory
import com.example.fitlog.core.analysis.ExerciseLibraryItem
import com.example.fitlog.core.analysis.ExerciseLibraryStats
import com.example.fitlog.core.index.VaultWorkoutIndex
import com.example.fitlog.core.model.Vault
import com.example.fitlog.core.model.normalizeLookupKey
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
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class ExerciseLibraryViewModel(
    private val vaults: VaultRepository,
    private val workoutIndex: VaultWorkoutIndex,
    private val exerciseCatalog: ExerciseCatalogStore,
    private val todayProvider: () -> LocalDate = { LocalDate.now() },
) : ViewModel() {

    private sealed interface SessionUpdate {
        data object Loading : SessionUpdate
        data object Empty : SessionUpdate
        data class Ready(val stats: ExerciseLibraryStats) : SessionUpdate
        data class LoadError(val error: AnalysisError) : SessionUpdate
    }

    private val searchQuery = MutableStateFlow("")
    private val selectedFilter = MutableStateFlow<MuscleFilter>(MuscleFilter.All)

    private val retryTrigger = MutableSharedFlow<Unit>(
        extraBufferCapacity = 1,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )

    private val _uiState = MutableStateFlow(ExerciseLibraryUiState())
    val uiState: StateFlow<ExerciseLibraryUiState> = _uiState.asStateFlow()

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
                searchQuery,
                selectedFilter,
            ) { session, query, filter ->
                buildUiState(session, query, filter)
            }.collect { state ->
                _uiState.value = state
            }
        }
    }

    fun onAction(action: ExerciseLibraryAction) {
        when (action) {
            is ExerciseLibraryAction.UpdateSearchQuery -> {
                searchQuery.value = action.query
            }
            is ExerciseLibraryAction.SelectMuscleFilter -> {
                selectedFilter.value = action.filter
            }
            is ExerciseLibraryAction.OpenExerciseHistory -> Unit
            ExerciseLibraryAction.RetryLoad -> {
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
        ) { snapshot, catalog ->
            val stats = AnalysisEngine.computeExerciseLibrary(
                records = snapshot.records,
                catalog = catalog,
                recentPrMonth = YearMonth.from(todayProvider()),
            )
            SessionUpdate.Ready(stats) as SessionUpdate
        }
            .flowOn(Dispatchers.Default)
            .onStart { emit(SessionUpdate.Loading) }
            .catch { cause ->
                if (cause is CancellationException || cause !is Exception) throw cause
                emit(SessionUpdate.LoadError(cause.toAnalysisError()))
            }

    private fun buildUiState(
        session: SessionUpdate,
        query: String,
        filter: MuscleFilter,
    ): ExerciseLibraryUiState = when (session) {
        SessionUpdate.Loading -> ExerciseLibraryUiState(
            searchQuery = query,
            selectedFilter = filter,
            loadState = ExerciseLibraryLoadState.Loading,
        )

        SessionUpdate.Empty -> ExerciseLibraryUiState(
            searchQuery = query,
            selectedFilter = MuscleFilter.All,
            loadState = ExerciseLibraryLoadState.Ready(
                availableFilters = listOf(MuscleFilter.All),
                filteredExercises = emptyList(),
                totalExerciseCount = 0,
            ),
        )

        is SessionUpdate.LoadError -> ExerciseLibraryUiState(
            searchQuery = query,
            selectedFilter = filter,
            loadState = ExerciseLibraryLoadState.Error(session.error),
        )

        is SessionUpdate.Ready -> {
            val availableFilters = listOf(MuscleFilter.All) + session.stats.availableMuscles.map { muscle ->
                if (muscle == null) MuscleFilter.Other else MuscleFilter.Specific(muscle)
            }
            val effectiveFilter = if (filter in availableFilters) filter else MuscleFilter.All
            val filtered = session.stats.items.filter { item ->
                matchesFilter(item, effectiveFilter) && matchesSearch(item, query)
            }
            ExerciseLibraryUiState(
                searchQuery = query,
                selectedFilter = effectiveFilter,
                loadState = ExerciseLibraryLoadState.Ready(
                    availableFilters = availableFilters,
                    filteredExercises = filtered,
                    totalExerciseCount = session.stats.items.size,
                ),
            )
        }
    }

    private fun matchesFilter(item: ExerciseLibraryItem, filter: MuscleFilter): Boolean = when (filter) {
        MuscleFilter.All -> true
        is MuscleFilter.Specific -> item.category == AnalysisMuscleCategory.fromMuscleGroup(filter.muscle)
        MuscleFilter.Other -> item.category == AnalysisMuscleCategory.OTHER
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
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                ExerciseLibraryViewModel(
                    vaults = vaults,
                    workoutIndex = workoutIndex,
                    exerciseCatalog = exerciseCatalog,
                )
            }
        }
    }
}
