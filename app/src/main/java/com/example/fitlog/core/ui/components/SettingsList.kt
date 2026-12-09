@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3Api::class,
)

package com.example.fitlog.core.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.ListItemColors
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import com.example.fitlog.core.ui.theme.FitLogTokens

@Composable
fun rememberExpandedSheetState() = rememberBottomSheetState(
    initialValue = SheetValue.Hidden,
    enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
)

@Composable
private fun settingsListColors(): ListItemColors =
    ListItemDefaults.segmentedColors(containerColor = FitLogTokens.colors.card)

@Composable
fun SettingsSwitchRow(
    index: Int,
    count: Int,
    title: String,
    description: String,
    checked: Boolean,
    enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    colors: ListItemColors = settingsListColors(),
) {
    SegmentedListItem(
        onClick = { onCheckedChange(!checked) },
        shapes = ListItemDefaults.segmentedShapes(index, count),
        enabled = enabled,
        modifier = Modifier
            .fillMaxWidth()
            .semantics {
                role = Role.Switch
                toggleableState = ToggleableState(checked)
            },
        supportingContent = { Text(description) },
        trailingContent = {
            Switch(checked = checked, onCheckedChange = null, enabled = enabled)
        },
        colors = colors,
    ) {
        Text(title)
    }
}

@Composable
fun SettingsRow(
    index: Int,
    count: Int,
    title: String,
    description: String? = null,
    hint: String? = null,
    trailing: (@Composable () -> Unit)? = null,
    colors: ListItemColors = settingsListColors(),
    onClick: (() -> Unit)? = null,
) {
    val supporting: (@Composable () -> Unit)? = description?.let { text ->
        {
            Column {
                Text(text)
                hint?.let { Text(it) }
            }
        }
    }
    val shapes = ListItemDefaults.segmentedShapes(index, count)
    if (onClick != null) {
        SegmentedListItem(
            onClick = onClick,
            shapes = shapes,
            modifier = Modifier.fillMaxWidth(),
            supportingContent = supporting,
            trailingContent = trailing,
            colors = colors,
        ) {
            Text(title)
        }
    } else {
        SegmentedListItem(
            shapes = shapes,
            modifier = Modifier.fillMaxWidth(),
            supportingContent = supporting,
            trailingContent = trailing,
            colors = colors,
        ) {
            Text(title)
        }
    }
}

val SettingsGroupGap = SectionHeaderDefaults.GroupGap

@Composable
fun SettingsGroup(
    title: String,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Column(modifier.fillMaxWidth()) {
        SectionHeader(title = title)
        Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
            content()
        }
    }
}
