package com.example.fitlog.feature.today.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.example.fitlog.R
import com.example.fitlog.core.model.TrainingFocus
import com.example.fitlog.core.ui.components.FitLogDocumentTitle
import com.example.fitlog.core.ui.format.displayName
import com.example.fitlog.core.ui.theme.FitLogTokens

@Composable
fun DocumentTitle(
    focus: TrainingFocus?,
    onOpenFocusPicker: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FitLogTokens.colors
    val titleText = focus?.displayName() ?: stringResource(R.string.today_pick_focus)

    FitLogDocumentTitle(
        text = titleText,
        color = if (focus == null) colors.inkMuted else colors.ink,
        onClick = onOpenFocusPicker,
        modifier = modifier,
    )
}
