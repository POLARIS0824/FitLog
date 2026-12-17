package com.example.fitlog.core.analysis

import com.example.fitlog.core.model.DiaryDate
import com.example.fitlog.core.model.ExerciseId
import com.example.fitlog.core.model.MuscleGroup
import com.example.fitlog.core.model.SetGroup
import com.example.fitlog.core.model.WeightBasis
import java.time.LocalDate
import java.time.YearMonth

enum class AnalysisMuscleCategory {
    BACK,
    CHEST,
    LEGS,
    SHOULDERS,
    ARMS,
    CORE,
    CARDIO,
    OTHER,
    ;

    companion object {
        fun fromMuscleGroup(muscle: MuscleGroup?): AnalysisMuscleCategory = when (muscle) {
            MuscleGroup.BACK -> BACK
            MuscleGroup.CHEST -> CHEST
            MuscleGroup.LEGS, MuscleGroup.GLUTES -> LEGS
            MuscleGroup.SHOULDERS -> SHOULDERS
            MuscleGroup.BICEPS, MuscleGroup.TRICEPS -> ARMS
            MuscleGroup.CORE -> CORE
            MuscleGroup.CARDIO -> CARDIO
            null -> OTHER
        }
    }
}

enum class PrAxis {
    TOTAL,
    PER_SIDE,
    BODYWEIGHT_PROGRESSION,
    ASSISTED,
}

enum class PushPullBalance {
    BALANCED,
    PUSH_HEAVY,
    PULL_HEAVY,
    INSUFFICIENT_DATA,
}

data class BestSetPerformance(
    val date: DiaryDate,
    val axis: PrAxis,
    val originalBasis: WeightBasis,
    val displayWeightKg: Double?,
    val reps: Int,
    val estimated1RmKg: Double?,
)

data class WeeklyRhythmStats(
    val weekStart: LocalDate,
    val completedDays: Int,
    val targetDays: Int,
    val dayTrained: List<Boolean>,
    val todayIndex: Int?,
)

data class MuscleGroupSetStat(
    val category: AnalysisMuscleCategory,
    val effectiveSets: Int,
    val ratio: Float,
)

data class PrBreakthroughItem(
    val exerciseKey: String,
    val exerciseId: ExerciseId?,
    val exerciseName: String,
    val date: DiaryDate,
    val bestSet: BestSetPerformance,
)

data class MonthlyOverviewStats(
    val yearMonth: YearMonth,
    val totalVolumeKg: Double,
    val trainingDays: Int,
    val prBreakthroughCount: Int,
    val weeklyRhythm: WeeklyRhythmStats,
    val weeklyMuscleSets: List<MuscleGroupSetStat>,
    val pushPullBalance: PushPullBalance,
    val recentPrs: List<PrBreakthroughItem>,
)

data class ExerciseLibraryItem(
    val exerciseKey: String,
    val exerciseId: ExerciseId?,
    val name: String,
    val aliases: List<String>,
    val primaryMuscle: MuscleGroup?,
    val category: AnalysisMuscleCategory,
    val lastDate: DiaryDate,
    val lastBasis: WeightBasis,
    val lastDisplayWeightKg: Double?,
    val lastSetsSummary: String,
    val bestPr: BestSetPerformance?,
    val isRecentPr: Boolean,
)

data class ExerciseLibraryStats(
    val availableMuscles: List<MuscleGroup?>,
    val items: List<ExerciseLibraryItem>,
)

enum class ExerciseHistoryRange {
    WEEK,
    MONTH,
    THREE_MONTHS,
    ALL,
}

data class ExerciseHistoryPoint(
    val date: DiaryDate,
    val maxWeightKg: Double?,
    val sessionVolumeKg: Double,
    val isPr: Boolean,
)

data class ExerciseHistoryRecord(
    val date: DiaryDate,
    val focusLabel: String?,
    val noteSummary: String?,
    val groups: List<SetGroup>,
    val sessionVolumeKg: Double,
    val isPr: Boolean,
    val bestSet: BestSetPerformance?,
)

data class ExerciseHistoryStats(
    val exerciseKey: String,
    val exerciseId: ExerciseId?,
    val name: String,
    val primaryMuscle: MuscleGroup?,
    val dominantBasis: WeightBasis,
    val lastDate: DiaryDate,
    val totalSessions: Int,
    val bestPr: BestSetPerformance?,
    val estimated1RmKg: Double?,
    val lastSessionVolumeKg: Double,
    val points: List<ExerciseHistoryPoint>,
    val records: List<ExerciseHistoryRecord>,
)
