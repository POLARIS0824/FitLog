package com.example.fitlog.feature.template.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.example.fitlog.core.model.WeightMode
import com.example.fitlog.core.ui.components.FitLogPill
import com.example.fitlog.core.ui.components.FitLogPopoverAnchor
import com.example.fitlog.core.ui.components.FitLogPopoverMenuItem
import com.example.fitlog.core.ui.components.FitLogPopoverPlacement
import com.example.fitlog.core.ui.theme.FitLogTokens
import com.example.fitlog.core.ui.theme.tabular
import com.example.fitlog.feature.template.templateLabelRes

@Composable
fun WeightBasisPill(
    mode: WeightMode,
    enabled: Boolean,
    onSelectMode: (WeightMode) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FitLogTokens.colors
    var expanded by remember { mutableStateOf(false) }

    if (!enabled) {
        FitLogPill(
            text = stringResource(mode.templateLabelRes),
            modifier = modifier,
        )
        return
    }

    val modes = WeightMode.entries
    val selectedIndex = modes.indexOf(mode).coerceAtLeast(0)

    FitLogPopoverAnchor(
        expanded = expanded,
        onExpandedChange = { expanded = it },
        placement = FitLogPopoverPlacement.MorphOverEnd(
            selectedIndex = selectedIndex,
            itemCount = modes.size,
        ),
        menuWidth = 148.dp,
        onSelectKey = { picked ->
            expanded = false
            if (picked != mode) {
                onSelectMode(picked)
            }
        },
        trigger = { anchorModifier ->
            Box(
                modifier = modifier
                    .then(anchorModifier)
                    .clip(CircleShape)
                    .background(colors.stone)
                    .clickable(role = Role.DropdownList) { expanded = true }
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(mode.templateLabelRes),
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.inkSub,
                    maxLines = 1,
                )
            }
        },
    ) {
        modes.forEach { option ->
            FitLogPopoverMenuItem(
                key = option,
                label = stringResource(option.templateLabelRes),
                selected = option == mode,
                onClick = {
                    expanded = false
                    if (option != mode) {
                        onSelectMode(option)
                    }
                },
            )
        }
    }
}
