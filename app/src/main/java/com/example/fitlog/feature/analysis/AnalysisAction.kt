package com.example.fitlog.feature.analysis

import com.example.fitlog.core.analysis.ExerciseHistoryRange
import com.example.fitlog.core.model.DiaryDate

sealed interface AnalysisAction {
    data class SelectTab(val tab: AnalysisTab) : AnalysisAction
    data object OpenWeeklyTargetSetsSheet : AnalysisAction
    data class OpenMetricInfo(val topic: AnalysisInfoTopic) : AnalysisAction
    data object ClickPushPullBalance : AnalysisAction
    data object DismissOverlay : AnalysisAction
    data class SaveWeeklyTargetSets(val sets: Int) : AnalysisAction
    data class OpenExerciseHistory(val exerciseKey: String) : AnalysisAction
    data object OpenExerciseLibrary : AnalysisAction
    data object OpenMonthlyTonnageArchive : AnalysisAction
    data object RetryLoad : AnalysisAction
}

sealed interface ExerciseLibraryAction {
    data class UpdateSearchQuery(val query: String) : ExerciseLibraryAction
    data class SelectMuscleFilter(val filter: MuscleFilter) : ExerciseLibraryAction
    data class OpenExerciseHistory(val exerciseKey: String) : ExerciseLibraryAction
    data object RetryLoad : ExerciseLibraryAction
}

sealed interface ExerciseHistoryAction {
    data class SelectMetric(val metric: ExerciseHistoryMetric) : ExerciseHistoryAction
    data class SelectRange(val range: ExerciseHistoryRange) : ExerciseHistoryAction
    data class OpenDiaryDate(val date: DiaryDate) : ExerciseHistoryAction
    data object RetryLoad : ExerciseHistoryAction
}
