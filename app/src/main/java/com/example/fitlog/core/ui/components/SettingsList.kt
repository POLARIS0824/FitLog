@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3Api::class,
)

package com.example.fitlog.core.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemColors
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.fitlog.R
import com.example.fitlog.core.ui.theme.FitLogTheme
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

@Preview(name = "SettingsList - 设置分组", showBackground = true)
@Composable
private fun SettingsListPreviewLight() {
    FitLogTheme(dynamicColor = false) {
        Surface(color = FitLogTokens.colors.page) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(SettingsGroupGap),
            ) {
                SettingsGroup(title = "记录体验") {
                    SettingsSwitchRow(
                        index = 0,
                        count = 3,
                        title = "显示今日心情",
                        description = "在今日随记区展示心情选择栏",
                        checked = true,
                        enabled = true,
                        onCheckedChange = {},
                    )
                    SettingsSwitchRow(
                        index = 1,
                        count = 3,
                        title = "快捷数字键盘",
                        description = "录入重量和次数时优先弹出自定义键盘",
                        checked = false,
                        enabled = true,
                        onCheckedChange = {},
                    )
                    SettingsSwitchRow(
                        index = 2,
                        count = 3,
                        title = "自动同步（未配置）",
                        description = "绑定远端存储后可开启后台增量同步",
                        checked = false,
                        enabled = false,
                        onCheckedChange = {},
                    )
                }
                SettingsGroup(title = "存储与连接") {
                    SettingsRow(
                        index = 0,
                        count = 2,
                        title = "本地 Vault 目录",
                        description = "FitLog-Notes",
                        hint = "已授权持久化读写权限",
                        trailing = {
                            Icon(
                                painter = painterResource(R.drawable.chevron_right_24px),
                                contentDescription = null,
                            )
                        },
                        onClick = {},
                    )
                    SettingsRow(
                        index = 1,
                        count = 2,
                        title = "文件格式版本",
                        description = "Markdown v2 · YAML Frontmatter",
                    )
                }
            }
        }
    }
}

@Preview(name = "SettingsList - 深色", showBackground = true)
@Composable
private fun SettingsListPreviewDark() {
    FitLogTheme(darkTheme = true, dynamicColor = false) {
        Surface(color = FitLogTokens.colors.page) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(SettingsGroupGap),
            ) {
                SettingsGroup(title = "记录体验") {
                    SettingsSwitchRow(
                        index = 0,
                        count = 2,
                        title = "显示今日心情",
                        description = "在今日随记区展示心情选择栏",
                        checked = true,
                        enabled = true,
                        onCheckedChange = {},
                    )
                    SettingsRow(
                        index = 1,
                        count = 2,
                        title = "外观预设",
                        description = "默认配色 · 跟随系统",
                        trailing = {
                            Icon(
                                painter = painterResource(R.drawable.chevron_right_24px),
                                contentDescription = null,
                            )
                        },
                        onClick = {},
                    )
                }
            }
        }
    }
}
