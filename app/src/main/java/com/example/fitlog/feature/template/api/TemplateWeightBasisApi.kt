package com.example.fitlog.feature.template.api

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.example.fitlog.core.model.WeightMode

@Composable
fun WeightBasisPill(
    mode: WeightMode,
    enabled: Boolean,
    onSelectMode: (WeightMode) -> Unit,
    modifier: Modifier = Modifier,
) {
    com.example.fitlog.feature.template.components.WeightBasisPill(
        mode = mode,
        enabled = enabled,
        onSelectMode = onSelectMode,
        modifier = modifier,
    )
}
