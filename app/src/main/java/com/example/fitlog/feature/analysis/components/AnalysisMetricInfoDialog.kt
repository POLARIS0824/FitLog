package com.example.fitlog.feature.analysis.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.example.fitlog.R
import com.example.fitlog.core.ui.components.FitLogDialog
import com.example.fitlog.core.ui.components.FitLogDialogAction
import com.example.fitlog.core.ui.components.FitLogDialogActionTone
import com.example.fitlog.feature.analysis.AnalysisInfoTopic

@Composable
fun AnalysisMetricInfoDialog(
    topic: AnalysisInfoTopic,
    onDismiss: () -> Unit,
) {
    val titleRes = when (topic) {
        AnalysisInfoTopic.CORE_LIFTS -> R.string.analysis_info_core_lifts_title
        AnalysisInfoTopic.MUSCLE_STIMULUS -> R.string.analysis_info_muscle_stimulus_title
        AnalysisInfoTopic.WEEKLY_LOAD_WAVE -> R.string.analysis_info_weekly_wave_title
        AnalysisInfoTopic.TRAINING_RHYTHM -> R.string.analysis_info_training_rhythm_title
        AnalysisInfoTopic.REP_RANGE_PROFILE -> R.string.analysis_info_rep_range_title
        AnalysisInfoTopic.RECENT_PRS -> R.string.analysis_info_recent_prs_title
    }
    val messageRes = when (topic) {
        AnalysisInfoTopic.CORE_LIFTS -> R.string.analysis_info_core_lifts_message
        AnalysisInfoTopic.MUSCLE_STIMULUS -> R.string.analysis_info_muscle_stimulus_message
        AnalysisInfoTopic.WEEKLY_LOAD_WAVE -> R.string.analysis_info_weekly_wave_message
        AnalysisInfoTopic.TRAINING_RHYTHM -> R.string.analysis_info_training_rhythm_message
        AnalysisInfoTopic.REP_RANGE_PROFILE -> R.string.analysis_info_rep_range_message
        AnalysisInfoTopic.RECENT_PRS -> R.string.analysis_info_recent_prs_message
    }

    FitLogDialog(
        title = stringResource(titleRes),
        message = stringResource(messageRes),
        actions = listOf(
            FitLogDialogAction(
                label = stringResource(R.string.analysis_info_dismiss),
                onClick = onDismiss,
                tone = FitLogDialogActionTone.PRIMARY,
            ),
        ),
        onDismiss = onDismiss,
    )
}
