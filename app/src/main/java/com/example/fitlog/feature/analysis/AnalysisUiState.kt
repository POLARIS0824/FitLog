package com.example.fitlog.feature.analysis

import com.example.fitlog.core.analysis.DiagnosisTabStats
import com.example.fitlog.core.analysis.ExerciseHistoryRange
import com.example.fitlog.core.analysis.ExerciseHistoryStats
import com.example.fitlog.core.analysis.ExerciseLibraryItem
import com.example.fitlog.core.analysis.MonthlyTonnageItem
import com.example.fitlog.core.analysis.ProfileArchiveTabStats
import com.example.fitlog.core.model.MuscleGroup
import com.example.fitlog.core.vault.AnalysisPreferences

enum class AnalysisTab {
    DIAGNOSIS,
    PROFILE_ARCHIVE,
}

sealed interface MuscleFilter {
    data object All : MuscleFilter
    data class Specific(val muscle: MuscleGroup) : MuscleFilter
    data object Other : MuscleFilter
}

enum class AnalysisInfoTopic {
    CORE_LIFTS,
    MUSCLE_STIMULUS,
    WEEKLY_LOAD_WAVE,
    TRAINING_RHYTHM,
    REP_RANGE_PROFILE,
    RECENT_PRS,
}

sealed interface AnalysisOverlay {
    data object None : AnalysisOverlay
    data object WeeklyTargetSetsSheet : AnalysisOverlay
    data class MetricInfoDialog(val topic: AnalysisInfoTopic) : AnalysisOverlay
}

sealed interface AnalysisError {
    data object Generic : AnalysisError
    data class Message(val text: String) : AnalysisError
}

sealed interface AnalysisLoadState {
    data object Loading : AnalysisLoadState
    data class Error(val error: AnalysisError) : AnalysisLoadState
    data class Ready(
        val diagnosis: DiagnosisTabStats,
        val profileArchive: ProfileArchiveTabStats,
    ) : AnalysisLoadState
}

data class AnalysisUiState(
    val selectedTab: AnalysisTab = AnalysisTab.DIAGNOSIS,
    val weeklyTargetSets: Int = AnalysisPreferences.DEFAULT_WEEKLY_TARGET_SETS,
    val overlay: AnalysisOverlay = AnalysisOverlay.None,
    val loadState: AnalysisLoadState = AnalysisLoadState.Loading,
)

sealed interface ExerciseLibraryLoadState {
    data object Loading : ExerciseLibraryLoadState
    data class Error(val error: AnalysisError) : ExerciseLibraryLoadState
    data class Ready(
        val availableFilters: List<MuscleFilter>,
        val filteredExercises: List<ExerciseLibraryItem>,
        val totalExerciseCount: Int,
    ) : ExerciseLibraryLoadState
}

data class ExerciseLibraryUiState(
    val searchQuery: String = "",
    val selectedFilter: MuscleFilter = MuscleFilter.All,
    val loadState: ExerciseLibraryLoadState = ExerciseLibraryLoadState.Loading,
)

sealed interface MonthlyArchiveLoadState {
    data object Loading : MonthlyArchiveLoadState
    data class Error(val error: AnalysisError) : MonthlyArchiveLoadState
    data class Ready(
        val months: List<MonthlyTonnageItem>,
    ) : MonthlyArchiveLoadState
}

data class MonthlyArchiveUiState(
    val loadState: MonthlyArchiveLoadState = MonthlyArchiveLoadState.Loading,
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
