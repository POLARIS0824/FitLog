package com.example.fitlog.feature.analysis

import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.fitlog.core.analysis.ExerciseHistoryPoint
import com.example.fitlog.core.model.DiaryDate
import com.example.fitlog.core.ui.theme.FitLogTheme
import com.example.fitlog.feature.analysis.components.ExerciseTrendChart
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ExerciseTrendChartBugsAndroidTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val samplePoints = listOf(
        ExerciseHistoryPoint(
            date = DiaryDate("2026-06-01"),
            maxWeightKg = 80.0,
            sessionVolumeKg = 2400.0,
            isPr = false,
        ),
        ExerciseHistoryPoint(
            date = DiaryDate("2026-06-08"),
            maxWeightKg = 85.0,
            sessionVolumeKg = 2550.0,
            isPr = true,
        ),
    )

    @Test
    fun narrowWidth_doesNotCrashWithCoerceInEmptyRange() {
        composeRule.setContent {
            FitLogTheme {
                ExerciseTrendChart(
                    points = samplePoints,
                    metric = ExerciseHistoryMetric.WEIGHT,
                    modifier = Modifier.size(width = 40.dp, height = 180.dp),
                )
            }
        }
        composeRule.waitForIdle()
    }

    @Test
    fun compactHeight_doesNotCrashWithCoerceInEmptyRange() {
        composeRule.setContent {
            FitLogTheme {
                ExerciseTrendChart(
                    points = samplePoints,
                    metric = ExerciseHistoryMetric.WEIGHT,
                    modifier = Modifier.size(width = 240.dp, height = 10.dp),
                )
            }
        }
        composeRule.waitForIdle()
    }
}
