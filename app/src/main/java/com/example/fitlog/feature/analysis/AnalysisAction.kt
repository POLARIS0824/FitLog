package com.example.fitlog.feature.analysis

import com.example.fitlog.core.analysis.ExerciseHistoryRange
import com.example.fitlog.core.model.DiaryDate

sealed interface AnalysisAction {
    data class SelectTab(val tab: AnalysisTab) : AnalysisAction
    data object PreviousMonth : AnalysisAction
    data object NextMonth : AnalysisAction
    data object ResetToCurrentMonth : AnalysisAction
    data class UpdateSearchQuery(val query: String) : AnalysisAction
    data class SelectMuscleFilter(val filter: MuscleFilter) : AnalysisAction
    data object OpenWeeklyGoalSheet : AnalysisAction
    data object DismissOverlay : AnalysisAction
    data class SaveWeeklyGoalDays(val days: Int) : AnalysisAction
    data class OpenExerciseHistory(val exerciseKey: String) : AnalysisAction
    data object RetryLoad : AnalysisAction
}

sealed interface ExerciseHistoryAction {
    data class SelectMetric(val metric: ExerciseHistoryMetric) : ExerciseHistoryAction
    data class SelectRange(val range: ExerciseHistoryRange) : ExerciseHistoryAction
    data class OpenDiaryDate(val date: DiaryDate) : ExerciseHistoryAction
    data object RetryLoad : ExerciseHistoryAction
}
