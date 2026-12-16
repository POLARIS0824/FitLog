package com.example.fitlog.feature.today.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.example.fitlog.R
import com.example.fitlog.core.model.DiaryDate
import com.example.fitlog.core.model.TrainingFocus
import com.example.fitlog.core.ui.components.FitLogDocumentTitle
import com.example.fitlog.core.ui.components.FitLogSharedKeys
import com.example.fitlog.core.ui.components.fitLogSharedTextBounds
import com.example.fitlog.core.ui.format.displayName
import com.example.fitlog.core.ui.theme.FitLogTokens

@Composable
fun DocumentTitle(
    focus: TrainingFocus?,
    onOpenFocusPicker: () -> Unit,
    modifier: Modifier = Modifier,
    templateName: String? = null,
    date: DiaryDate? = null,
) {
    val colors = FitLogTokens.colors
    val titleText = when {
        focus == null -> stringResource(R.string.today_pick_focus)
        focus.isRestDay -> stringResource(R.string.today_rest_title)
        else -> templateName ?: focus.displayName()
    }
    val sharedTitleModifier = if (date != null) {
        Modifier.fitLogSharedTextBounds(FitLogSharedKeys.DiaryTitle(date.iso))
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
