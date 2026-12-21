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
        val CORE_FIVE: List<AnalysisMuscleCategory> = listOf(
            BACK,
            CHEST,
            SHOULDERS,
            ARMS,
            LEGS,
        )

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

sealed interface SetsSummary {
    data object Empty : SetsSummary
    data class Uniform(val sets: Int, val reps: Int) : SetsSummary
    data class PerSet(val counts: List<Int>) : SetsSummary
    data class MixedTotal(val totalSets: Int) : SetsSummary
}

data class BestSetPerformance(
    val date: DiaryDate,
    val axis: PrAxis,
    val originalBasis: WeightBasis,
    val displayWeightKg: Double?,
    val reps: Int,
    val estimated1RmKg: Double?,
)

data class PrBreakthroughItem(
    val exerciseKey: String,
    val exerciseId: ExerciseId?,
    val exerciseName: String,
    val date: DiaryDate,
    val bestSet: BestSetPerformance,
)

enum class CoachHeadline {
    NO_RECENT_DATA,
    PROGRESSION_STRONG,
    LIFT_TRENDING_UP,
    WEEKLY_VOLUME_ON_TRACK,
    VOLUME_LOW,
    STEADY,
}

sealed interface CoachActionAdvice {
    data class NeglectedMuscle(
        val category: AnalysisMuscleCategory,
        val daysSinceLastTrained: Int?,
    ) : CoachActionAdvice

    data class PushPullImbalance(
        val balance: PushPullBalance,
    ) : CoachActionAdvice

    data class BelowSweetSpot(
        val category: AnalysisMuscleCategory,
        val effectiveSets: Int,
    ) : CoachActionAdvice
}

data class CoachDiagnosis(
    val headline: CoachHeadline,
    val advice: CoachActionAdvice?,
)

enum class LiftTrendDirection {
    UP,
    DOWN,
    FLAT,
}

data class CoreLiftPoint(
    val date: DiaryDate,
    val estimated1RmKg: Double,
)

data class CoreLiftTrendCard(
    val exerciseKey: String,
    val exerciseId: ExerciseId?,
    val name: String,
    val latestEstimated1RmKg: Double,
    val deltaPercent: Double?,
    val trendDirection: LiftTrendDirection,
    val points: List<CoreLiftPoint>,
)

enum class MuscleVolumeZone {
    LOW,
    SWEET_SPOT,
    HIGH,
}

data class MuscleStimulusItem(
    val category: AnalysisMuscleCategory,
    val effectiveSets: Int,
    val daysSinceLastTrained: Int?,
    val zone: MuscleVolumeZone,
    val isOverdue: Boolean,
)

data class WeeklyLoadBar(
    val weekStart: LocalDate,
    val effectiveSets: Int,
    val isCurrentWeek: Boolean,
    val meetsTarget: Boolean,
)

data class WeeklyLoadWaveStats(
    val targetSets: Int,
    val consecutiveTargetWeeks: Int,
    val weeks: List<WeeklyLoadBar>,
)

data class DiagnosisTabStats(
    val coachDiagnosis: CoachDiagnosis,
    val coreLifts: List<CoreLiftTrendCard>,
    val muscleStimulus: List<MuscleStimulusItem>,
    val pushPullBalance: PushPullBalance,
    val weeklyLoadWave: WeeklyLoadWaveStats,
)

enum class TrainingRhythmStatus {
    CONSISTENT,
    BUILDING,
    IRREGULAR,
    NO_DATA,
}

data class TrainingRhythmStats(
    val status: TrainingRhythmStatus,
    val weeklyAverage90d: Double,
    val bestTargetStreakWeeks: Int,
    val totalTrainingDays: Int,
    val heatmapLevels: List<Int>,
)

enum class RepRangeFocus {
    STRENGTH,
    HYPERTROPHY,
    ENDURANCE,
    BALANCED,
    NONE,
}

data class RepRangeProfileStats(
    val totalSets: Int,
    val strengthSets: Int,
    val hypertrophySets: Int,
    val enduranceSets: Int,
    val strengthPercent: Int,
    val hypertrophyPercent: Int,
    val endurancePercent: Int,
    val focus: RepRangeFocus = RepRangeFocus.NONE,
)

data class MonthlyTonnageItem(
    val yearMonth: YearMonth,
    val totalVolumeKg: Double,
    val trainingDays: Int,
    val totalEffectiveSets: Int,
    val prBreakthroughCount: Int,
)

data class ProfileArchiveTabStats(
    val trainingRhythm: TrainingRhythmStats,
    val repRangeProfile: RepRangeProfileStats,
    val currentMonth: YearMonth,
    val recentPrs: List<PrBreakthroughItem>,
    val totalExerciseCount: Int,
    val currentMonthTonnage: MonthlyTonnageItem,
    val currentMonthTonnageDeltaPercent: Double?,
    val monthlyArchive: List<MonthlyTonnageItem>,
)

data class AnalysisDashboardStats(
    val diagnosis: DiagnosisTabStats,
    val profileArchive: ProfileArchiveTabStats,
    val exerciseLibrary: ExerciseLibraryStats,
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
    val lastSetsSummary: SetsSummary,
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
