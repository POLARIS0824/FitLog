package com.example.fitlog.feature.today.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.example.fitlog.core.model.DiaryDate
import com.example.fitlog.core.model.TrainingFocus
import com.example.fitlog.core.ui.components.DiaryTransitionSource
import com.example.fitlog.core.ui.components.FitLogDocumentTitle
import com.example.fitlog.core.ui.components.FitLogSharedKeys
import com.example.fitlog.core.ui.components.fitLogSharedTextBounds
import com.example.fitlog.core.ui.format.formatTrainingTitle
import com.example.fitlog.core.ui.theme.FitLogTokens

@Composable
fun DocumentTitle(
    focus: TrainingFocus?,
    onOpenFocusPicker: () -> Unit,
    modifier: Modifier = Modifier,
    templateName: String? = null,
    date: DiaryDate? = null,
    sharedTransitionSource: DiaryTransitionSource = DiaryTransitionSource.Home,
) {
    val colors = FitLogTokens.colors
    val titleText = formatTrainingTitle(focus, templateName)
    val sharedTitleModifier = if (date != null) {
        Modifier.fitLogSharedTextBounds(
            FitLogSharedKeys.DiaryTitle(
                dateIso = date.iso,
                source = sharedTransitionSource,
            ),
        )
    } else {
        Modifier
    }

    FitLogDocumentTitle(
        text = titleText,
        color = if (focus == null) colors.inkMuted else colors.ink,
        onClick = onOpenFocusPicker,
        modifier = modifier,
        titleModifier = sharedTitleModifier,
    )
}
