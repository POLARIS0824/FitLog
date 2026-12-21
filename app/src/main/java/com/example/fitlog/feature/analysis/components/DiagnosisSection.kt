package com.example.fitlog.feature.analysis.components

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.ui.Modifier
import com.example.fitlog.core.analysis.DiagnosisTabStats
import com.example.fitlog.core.ui.components.pageMargin
import com.example.fitlog.feature.analysis.AnalysisInfoTopic

fun LazyListScope.diagnosisSectionItems(
    diagnosis: DiagnosisTabStats,
    onOpenExerciseHistory: (String) -> Unit,
    onOpenWeeklyTargetSetsSheet: () -> Unit,
    onOpenMetricInfo: (AnalysisInfoTopic) -> Unit,
    onClickPushPullBalance: () -> Unit,
) {
    item(key = "diagnosis_coach_card", contentType = "coach_diagnosis") {
        CoachDiagnosisCard(
            diagnosis = diagnosis.coachDiagnosis,
            modifier = Modifier.padding(horizontal = pageMargin()),
        )
    }

    item(key = "diagnosis_core_lifts", contentType = "core_lifts") {
        CoreLiftsSection(
            lifts = diagnosis.coreLifts,
            onOpenExerciseHistory = onOpenExerciseHistory,
            onInfoClick = { onOpenMetricInfo(AnalysisInfoTopic.CORE_LIFTS) },
            modifier = Modifier.padding(horizontal = pageMargin()),
        )
    }

    item(key = "diagnosis_muscle_stimulus", contentType = "muscle_stimulus") {
        MuscleStimulusCard(
            items = diagnosis.muscleStimulus,
            pushPullBalance = diagnosis.pushPullBalance,
            onInfoClick = { onOpenMetricInfo(AnalysisInfoTopic.MUSCLE_STIMULUS) },
            onClickPushPullBalance = onClickPushPullBalance,
            modifier = Modifier.padding(horizontal = pageMargin()),
        )
    }

    item(key = "diagnosis_weekly_wave", contentType = "weekly_load_wave") {
        WeeklyLoadWaveCard(
            stats = diagnosis.weeklyLoadWave,
            onClickTarget = onOpenWeeklyTargetSetsSheet,
            onInfoClick = { onOpenMetricInfo(AnalysisInfoTopic.WEEKLY_LOAD_WAVE) },
            modifier = Modifier.padding(horizontal = pageMargin()),
        )
    }
}
