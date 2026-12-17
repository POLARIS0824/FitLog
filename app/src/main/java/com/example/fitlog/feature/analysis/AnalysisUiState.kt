package com.example.fitlog.feature.analysis

import com.example.fitlog.core.analysis.ExerciseHistoryRange
import com.example.fitlog.core.analysis.ExerciseHistoryStats
import com.example.fitlog.core.analysis.ExerciseLibraryItem
import com.example.fitlog.core.analysis.MonthlyOverviewStats
import com.example.fitlog.core.model.MuscleGroup
import java.time.YearMonth

enum class AnalysisTab {
    OVERVIEW,
    LIBRARY,
}

sealed interface MuscleFilter {
    data object All : MuscleFilter
    data class Specific(val muscle: MuscleGroup) : MuscleFilter
    data object Other : MuscleFilter
}

sealed interface AnalysisOverlay {
    data object None : AnalysisOverlay
    data object WeeklyGoalSheet : AnalysisOverlay
}

sealed interface AnalysisError {
    data object Generic : AnalysisError
    data class Message(val text: String) : AnalysisError
}

sealed interface AnalysisLoadState {
    data object Loading : AnalysisLoadState
    data class Error(val error: AnalysisError) : AnalysisLoadState
    data class Ready(
        val overview: MonthlyOverviewStats,
        val availableFilters: List<MuscleFilter>,
        val filteredExercises: List<ExerciseLibraryItem>,
        val totalExerciseCount: Int,
        val canGoPreviousMonth: Boolean,
        val canGoNextMonth: Boolean,
    ) : AnalysisLoadState
}

data class AnalysisUiState(
    val selectedYearMonth: YearMonth = YearMonth.now(),
    val selectedTab: AnalysisTab = AnalysisTab.OVERVIEW,
    val searchQuery: String = "",
    val selectedFilter: MuscleFilter = MuscleFilter.All,
    val weeklyGoalDays: Int = 5,
    val overlay: AnalysisOverlay = AnalysisOverlay.None,
    val loadState: AnalysisLoadState = AnalysisLoadState.Loading,
)

enum class ExerciseHistoryMetric {
    WEIGHT,
    VOLUME,
}

sealed interface ExerciseHistoryLoadState {
    data object Loading : ExerciseHistoryLoadState
    data object NotFound : ExerciseHistoryLoadState
    data class Error(val error: AnalysisError) : ExerciseHistoryLoadState
    data class Ready(val stats: ExerciseHistoryStats) : ExerciseHistoryLoadState
}

data class ExerciseHistoryUiState(
    val exerciseKey: String = "",
    val selectedMetric: ExerciseHistoryMetric = ExerciseHistoryMetric.WEIGHT,
    val selectedRange: ExerciseHistoryRange = ExerciseHistoryRange.WEEK,
    val loadState: ExerciseHistoryLoadState = ExerciseHistoryLoadState.Loading,
)
