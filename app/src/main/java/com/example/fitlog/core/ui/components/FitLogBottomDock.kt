package com.example.fitlog.core.ui.components

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.fitlog.R
import com.example.fitlog.core.ui.theme.FitLogShadow
import com.example.fitlog.core.ui.theme.FitLogTokens
import com.example.fitlog.core.ui.theme.fitLogShadow

enum class FitLogDockTab(
    @param:DrawableRes val iconRes: Int,
    @param:DrawableRes val selectedIconRes: Int,
    @param:StringRes val labelRes: Int,
) {
    DIARY(R.drawable.article_24px, R.drawable.article_filled_24px, R.string.dock_tab_diary),
    ANALYSIS(R.drawable.analytics_24px, R.drawable.bar_chart_24px, R.string.dock_tab_analysis),
    TEMPLATES(R.drawable.tune_24px, R.drawable.tune_filled_24px, R.string.dock_tab_templates),
}

@Composable
fun FitLogBottomDock(
    selectedTab: FitLogDockTab,
    onSelectTab: (FitLogDockTab) -> Unit,
    onNewLog: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FitLogTokens.colors
    val labelStyle = MaterialTheme.typography.labelSmall.copy(
        lineHeight = MaterialTheme.typography.labelSmall.fontSize,
    )
    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 20.dp),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FitLogFloatingPill(
                modifier = Modifier.height(56.dp),
                border = null,
            ) {
                Row(
                    modifier = Modifier.padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FitLogDockTab.entries.forEach { tab ->
                        val isSelected = tab == selectedTab
                        val label = stringResource(tab.labelRes)
                        val contentColor = if (isSelected) colors.ink else colors.inkSub
                        Box(
                            modifier = Modifier
                                .height(48.dp)
                                .widthIn(min = 68.dp)
                                .clip(CircleShape)
                                .then(if (isSelected) Modifier.background(colors.stone) else Modifier)
                                .semantics { selected = isSelected }
                                .clickable(
                                    role = Role.Tab,
                                    onClick = { onSelectTab(tab) },
                                )
                                .padding(horizontal = 16.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Icon(
                                    painter = painterResource(
                                        if (isSelected) tab.selectedIconRes else tab.iconRes,
                                    ),
                                    contentDescription = null,
                                    tint = contentColor,
                                    modifier = Modifier.size(20.dp),
                                )
                                Text(
                                    text = label,
                                    style = labelStyle.copy(
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    ),
                                    color = contentColor,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
            }

            FilledIconButton(
                onClick = onNewLog,
                shape = CircleShape,
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = colors.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ),
                modifier = Modifier
                    .size(56.dp)
                    .fitLogShadow(
                        level = FitLogShadow.PrimaryBlue,
                        shape = CircleShape,
                    ),
            ) {
                Icon(
                    painter = painterResource(R.drawable.add_24px),
                    contentDescription = stringResource(R.string.home_cd_new_log),
                    modifier = Modifier.size(24.dp),
                )
            }
        }
    }
}
