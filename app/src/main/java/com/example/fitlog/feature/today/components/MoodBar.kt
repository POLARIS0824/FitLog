package com.example.fitlog.feature.today.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.DropdownMenuGroup
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenuPopup
import androidx.compose.material3.FilledTonalIconToggleButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.SelectableDropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.fitlog.R
import com.example.fitlog.core.ui.theme.FitLogTheme
import com.example.fitlog.core.ui.theme.FitLogTokens
import com.example.fitlog.core.vault.TodayPreferencesStore

private val MoodSlotIcons = listOf(
    R.drawable.wb_sunny_24px,
    R.drawable.coffee_24px,
    R.drawable.bedtime_24px,
)

@Composable
internal fun MoodBar(
    labels: List<String>,
    selectedMood: String?,
    onToggleMood: (String) -> Unit,
    onSelectPreset: (List<String>) -> Unit,
    onOpenCustomMoodDialog: () -> Unit,
    onDisableMoodBar: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    var menuExpanded by remember { mutableStateOf(false) }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(bottom = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            labels.forEachIndexed { index, label ->
                val isSelected = selectedMood == label
                ToggleButton(
                    checked = isSelected,
                    onCheckedChange = { onToggleMood(label) },
                    shapes = when (index) {
                        0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                        labels.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                        else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                    },
                    colors = ToggleButtonDefaults.colors(
                        containerColor = FitLogTokens.colors.card,
                        contentColor = scheme.onSurfaceVariant,
                        checkedContainerColor = scheme.tertiaryContainer,
                        checkedContentColor = scheme.onTertiaryContainer,
                    ),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(40.dp)
                        .semantics { role = Role.RadioButton },
                ) {
                    Icon(
                        painter = painterResource(MoodSlotIcons[index]),
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.size(4.dp))
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        Box {
            FilledTonalIconToggleButton(
                checked = menuExpanded,
                onCheckedChange = { menuExpanded = it },
                shapes = IconButtonDefaults.toggleableShapes(),
                colors = IconButtonDefaults.filledTonalIconToggleButtonColors(
                    containerColor = FitLogTokens.colors.card,
                    contentColor = scheme.onSurfaceVariant,
                    checkedContainerColor = scheme.primaryContainer,
                    checkedContentColor = scheme.onPrimaryContainer,
                ),
                modifier = Modifier.size(40.dp),
            ) {
                Icon(
                    painter = painterResource(R.drawable.more_vert_24px),
                    contentDescription = "心情栏设置",
                    modifier = Modifier.size(18.dp),
                )
            }

            MoodOptionsMenu(
                expanded = menuExpanded,
                activeLabels = labels,
                onDismissRequest = { menuExpanded = false },
                onSelectPreset = { preset ->
                    menuExpanded = false
                    onSelectPreset(preset)
                },
                onOpenCustomMood = {
                    menuExpanded = false
                    onOpenCustomMoodDialog()
                },
                onDisableMoodBar = {
                    menuExpanded = false
                    onDisableMoodBar()
                },
            )
        }
    }
}

@Composable
private fun MoodOptionsMenu(
    expanded: Boolean,
    activeLabels: List<String>,
    onDismissRequest: () -> Unit,
    onSelectPreset: (List<String>) -> Unit,
    onOpenCustomMood: () -> Unit,
    onDisableMoodBar: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val presets = TodayPreferencesStore.PRESET_MOOD_TRIPLETS

    DropdownMenuPopup(
        expanded = expanded,
        onDismissRequest = onDismissRequest,
    ) {
        DropdownMenuGroup(
            shapes = MenuDefaults.groupShape(index = 0, count = 2),
            containerColor = FitLogTokens.colors.noteCanvas,
        ) {
            presets.forEachIndexed { index, preset ->
                val isActive = preset == activeLabels
                SelectableDropdownMenuItem(
                    selected = isActive,
                    onClick = { onSelectPreset(preset) },
                    shapes = MenuDefaults.itemShape(index = index, count = presets.size),
                    colors = MenuDefaults.selectableItemColors(
                        textColor = scheme.onSurface,
                        containerColor = Color.Transparent,
                        trailingContentColor = scheme.onSurfaceVariant,
                        selectedTextColor = scheme.onTertiaryContainer,
                        selectedContainerColor = scheme.tertiaryContainer,
                        selectedTrailingContentColor = scheme.onTertiaryContainer,
                    ),
                    text = {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            preset.forEach { item ->
                                Text(
                                    text = item,
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 1,
                                )
                            }
                        }
                    },
                    trailingContent = if (isActive) {
                        {
                            Icon(
                                painter = painterResource(R.drawable.check_24px),
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    } else {
                        null
                    },
                )
            }
        }

        Spacer(Modifier.height(MenuDefaults.GroupSpacing))

        DropdownMenuGroup(
            shapes = MenuDefaults.groupShape(index = 1, count = 2),
            containerColor = FitLogTokens.colors.noteCanvas,
        ) {
            DropdownMenuItem(
                onClick = onOpenCustomMood,
                shape = MenuDefaults.itemShape(index = 0, count = 2).shape,
                colors = MenuDefaults.itemColors(
                    textColor = scheme.onSurface,
                    leadingIconColor = scheme.onSurfaceVariant,
                ),
                leadingIcon = {
                    Icon(
                        painter = painterResource(R.drawable.edit_24px),
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                },
                text = {
                    Text(
                        text = "自定义常驻心情",
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
            )
            DropdownMenuItem(
                onClick = onDisableMoodBar,
                shape = MenuDefaults.itemShape(index = 1, count = 2).shape,
                colors = MenuDefaults.itemColors(
                    textColor = scheme.onSurface,
                    leadingIconColor = scheme.onSurfaceVariant,
                ),
                leadingIcon = {
                    Icon(
                        painter = painterResource(R.drawable.visibility_off_24px),
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                },
                text = {
                    Text(
                        text = "关闭心情栏",
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
            )
        }
    }
}

@Preview(name = "心情栏", showBackground = true)
@Composable
private fun MoodBarPreview() {
    FitLogTheme(dynamicColor = false) {
        androidx.compose.material3.Surface(color = FitLogTokens.colors.page) {
            MoodBar(
                labels = TodayPreferencesStore.DEFAULT_MOOD_LABELS,
                selectedMood = TodayPreferencesStore.DEFAULT_MOOD_LABELS.first(),
                onToggleMood = {},
                onSelectPreset = {},
                onOpenCustomMoodDialog = {},
                onDisableMoodBar = {},
                modifier = Modifier.padding(16.dp),
            )
        }
    }
}
