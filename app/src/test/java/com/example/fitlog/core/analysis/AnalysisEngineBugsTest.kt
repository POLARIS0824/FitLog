package com.example.fitlog.core.analysis

import com.example.fitlog.core.model.DiaryDate
import com.example.fitlog.core.model.ExerciseDefinition
import com.example.fitlog.core.model.ExerciseId
import com.example.fitlog.core.model.Load
import com.example.fitlog.core.model.MuscleGroup
import com.example.fitlog.core.model.ParsedDiaryRecord
import com.example.fitlog.core.model.ParsedExerciseRecord
import com.example.fitlog.core.model.RepsSpec
import com.example.fitlog.core.model.SetGroup
import com.example.fitlog.core.model.TrainingFocus
import com.example.fitlog.core.model.WeightBasis
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AnalysisEngineBugsTest {
    private val bench = ExerciseDefinition(
        id = ExerciseId("barbell_bench_press"),
        canonicalName = "杠铃卧推",
        primaryMuscle = MuscleGroup.CHEST,
        defaultBasis = WeightBasis.TOTAL,
    )

    @Test
    fun computeDashboard_coreLiftTrendUsesMaxEstimated1RmAcrossAllDaySets() {
        val today = LocalDate.of(2026, 6, 10)
        val record = ParsedDiaryRecord(
            date = DiaryDate("2026-06-09"),
            focus = TrainingFocus.Custom("推日"),
            exercises = listOf(
                ParsedExerciseRecord(
                    rawName = "杠铃卧推",
                    groups = listOf(
                        SetGroup(load = Load.Weighted(80.0), sets = 1, reps = RepsSpec.Uniform(8)),
                        SetGroup(load = Load.Weighted(85.0), sets = 1, reps = RepsSpec.Uniform(1)),
                    ),
                ),
            ),
        )

        val dashboard = AnalysisEngine.computeDashboard(
            records = listOf(record),
            catalog = listOf(bench),
            weeklyTargetSets = 12,
            today = today,
        )

        val benchTrend = dashboard.diagnosis.coreLifts.first { it.exerciseId == bench.id }
        val expectedE1Rm = 80.0 * (1.0 + 8.0 / 30.0)
        assertEquals(expectedE1Rm, benchTrend.points.single().estimated1RmKg, 0.05)
    }

    @Test
    fun computeDashboard_coreLiftTrendDoesNotDropDayWhenHeaviestSetExceeds15Reps() {
        val today = LocalDate.of(2026, 6, 10)
        val record = ParsedDiaryRecord(
            date = DiaryDate("2026-06-09"),
            focus = TrainingFocus.Custom("推日"),
            exercises = listOf(
                ParsedExerciseRecord(
                    rawName = "杠铃卧推",
                    groups = listOf(
                        SetGroup(load = Load.Weighted(70.0), sets = 1, reps = RepsSpec.Uniform(16)),
                        SetGroup(load = Load.Weighted(65.0), sets = 1, reps = RepsSpec.Uniform(12)),
                    ),
                ),
            ),
        )

        val dashboard = AnalysisEngine.computeDashboard(
            records = listOf(record),
            catalog = listOf(bench),
            weeklyTargetSets = 12,
            today = today,
        )

        val benchTrend = dashboard.diagnosis.coreLifts.firstOrNull { it.exerciseId == bench.id }
        assertTrue(benchTrend != null && benchTrend.points.size == 1)
    }

    @Test
    fun computeDashboard_exerciseLibraryMuscleFiltersHaveNoDuplicateDisplayCategories() {
        val today = LocalDate.of(2026, 6, 10)
        val catalog = listOf(
            ExerciseDefinition(
                id = ExerciseId("curl"),
                canonicalName = "哑铃弯举",
                primaryMuscle = MuscleGroup.BICEPS,
                defaultBasis = WeightBasis.PER_SIDE,
            ),
            ExerciseDefinition(
                id = ExerciseId("pushdown"),
                canonicalName = "绳索下压",
                primaryMuscle = MuscleGroup.TRICEPS,
                defaultBasis = WeightBasis.TOTAL,
            ),
            ExerciseDefinition(
                id = ExerciseId("squat"),
                canonicalName = "深蹲",
                primaryMuscle = MuscleGroup.LEGS,
                defaultBasis = WeightBasis.TOTAL,
            ),
            ExerciseDefinition(
                id = ExerciseId("hip_thrust"),
                canonicalName = "臀推",
                primaryMuscle = MuscleGroup.GLUTES,
                defaultBasis = WeightBasis.TOTAL,
            ),
        )
        val record = ParsedDiaryRecord(
            date = DiaryDate("2026-06-09"),
            focus = TrainingFocus.Custom("综合"),
            exercises = catalog.map {
                ParsedExerciseRecord(
                    rawName = it.canonicalName,
                    groups = listOf(SetGroup(load = Load.Weighted(20.0), sets = 3, reps = RepsSpec.Uniform(10))),
                )
            },
        )

        val dashboard = AnalysisEngine.computeDashboard(
            records = listOf(record),
            catalog = catalog,
            weeklyTargetSets = 12,
            today = today,
        )

        val mappedCategories = dashboard.exerciseLibrary.availableMuscles.map {
            AnalysisMuscleCategory.fromMuscleGroup(it)
        }
        assertEquals(mappedCategories.distinct().size, mappedCategories.size)
    }
}
