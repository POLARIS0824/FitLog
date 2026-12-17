package com.example.fitlog.core.ui.format

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.example.fitlog.R
import com.example.fitlog.core.model.TrainingFocus
import com.example.fitlog.core.model.TrainingFocusPreset

@Composable
fun TrainingFocus.displayName(): String = when (this) {
    is TrainingFocus.Preset -> stringResource(
        when (preset) {
            TrainingFocusPreset.CHEST_TRICEPS -> R.string.focus_chest_triceps
            TrainingFocusPreset.BACK_BICEPS -> R.string.focus_back_biceps
            TrainingFocusPreset.LEGS_CORE -> R.string.focus_legs_core
            TrainingFocusPreset.SHOULDERS -> R.string.focus_shoulders
            TrainingFocusPreset.FULL_BODY -> R.string.focus_full_body
            TrainingFocusPreset.REST -> R.string.focus_rest
        },
    )
    is TrainingFocus.Custom -> label
}

@Composable
fun formatTrainingTitle(focus: TrainingFocus?, templateName: String?): String = when {
    focus == null -> stringResource(R.string.today_pick_focus)
    focus.isRestDay -> stringResource(R.string.today_rest_title)
    else -> templateName ?: focus.displayName()
}
