package com.example.fitlog.core.ui.components

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.fitlog.R
import com.example.fitlog.core.ui.theme.FitLogMotion
import com.example.fitlog.core.ui.theme.FitLogShadow
import com.example.fitlog.core.ui.theme.FitLogTokens
import com.example.fitlog.core.ui.theme.fitLogShadow
import kotlin.math.roundToInt
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val DockHeight = 56.dp
private val DockTabHeight = 48.dp
private val DockTabWidth = 68.dp
private val DockTabGap = 4.dp
private val DockInset = 4.dp

enum class FitLogDockTab(
    @param:DrawableRes val iconRes: Int,
    @param:DrawableRes val selectedIconRes: Int,
    @param:StringRes val labelRes: Int,
) {
    DIARY(R.drawable.article_24px, R.drawable.article_filled_24px, R.string.dock_tab_diary),
    ANALYSIS(R.drawable.analytics_24px, R.drawable.analytics_filled_24px, R.string.dock_tab_analysis),
    TEMPLATES(R.drawable.settings_24px, R.drawable.settings_filled_24px, R.string.dock_tab_templates),
}

@Composable
fun FitLogBottomDock(
    selectedTab: FitLogDockTab,
    onSelectTab: (FitLogDockTab) -> Unit,
    onNewLog: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FitLogTokens.colors
    val selectedContent = MaterialTheme.colorScheme.onPrimaryContainer
    val tabs = FitLogDockTab.entries
    val selectedIndex = tabs.indexOf(selectedTab).coerceAtLeast(0)
    val indicatorIndex = remember { Animatable(selectedIndex.toFloat()) }
    var isDraggingIndicator by remember { mutableStateOf(false) }
    val activeVisualIndex by remember(tabs.size) {
        derivedStateOf { indicatorIndex.value.roundToInt().coerceIn(0, tabs.lastIndex) }
    }
    val indicatorSpec by rememberUpdatedState(FitLogMotion.t2FloatSpec())
    val currentSelectedIndex by rememberUpdatedState(selectedIndex)
    val currentOnSelectTab by rememberUpdatedState(onSelectTab)
    val scope = rememberCoroutineScope()
    var pendingSelectionJob by remember { mutableStateOf<Job?>(null) }
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val firstSlotCenterPx = with(density) { (DockTabWidth / 2).toPx() }
    val slotStepPx = with(density) { (DockTabWidth + DockTabGap).toPx() }
    val tabsWidth = DockTabWidth * tabs.size + DockTabGap * (tabs.size - 1)
    val labelStyle = MaterialTheme.typography.labelSmall.copy(
        lineHeight = MaterialTheme.typography.labelSmall.fontSize,
        letterSpacing = 0.sp,
    )

    LaunchedEffect(selectedIndex) {
        if (!isDraggingIndicator) {
            indicatorIndex.animateTo(
                targetValue = selectedIndex.toFloat(),
                animationSpec = indicatorSpec,
            )
        }
    }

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
                modifier = Modifier.height(DockHeight),
                border = null,
            ) {
                Box(
                    modifier = Modifier
                        .padding(DockInset)
                        .width(tabsWidth)
                        .height(DockTabHeight),
                ) {
                    Box(
                        modifier = Modifier
                            .width(DockTabWidth)
                            .height(DockTabHeight)
                            .graphicsLayer {
                                translationX = indicatorIndex.value * slotStepPx
                            }
                            .clip(CircleShape)
                            .background(colors.primarySoft),
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .selectableGroup()
                            .pointerInput(tabs, firstSlotCenterPx, slotStepPx) {
                                fitLogPressDragSelection(
                                    itemCount = tabs.size,
                                    geometry = {
                                        FitLogDragGeometry(
                                            firstSlotCenter = firstSlotCenterPx,
                                            slotStep = slotStepPx,
                                        )
                                    },
                                    selectedIndex = { currentSelectedIndex },
                                    onPressStart = {
                                        pendingSelectionJob?.cancel()
                                        pendingSelectionJob = null
                                    },
                                    onSelectIndex = { index, fromDrag ->
                                        pendingSelectionJob?.cancel()
                                        if (fromDrag) {
                                            pendingSelectionJob = null
                                            currentOnSelectTab(tabs[index])
                                        } else {
                                            pendingSelectionJob = scope.launch {
                                                delay(FitLogMotion.T3EnterMillis.toLong())
                                                currentOnSelectTab(tabs[index])
                                            }
                                        }
                                    },
                                    indicator = indicatorIndex,
                                    animationSpec = indicatorSpec,
                                    onDraggingChange = { isDraggingIndicator = it },
                                    haptic = haptic,
                                )
                            },
                        horizontalArrangement = Arrangement.spacedBy(DockTabGap),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        tabs.forEachIndexed { index, tab ->
                            DockTabItem(
                                tab = tab,
                                isSelected = index == activeVisualIndex,
                                selectedContent = selectedContent,
                                labelStyle = labelStyle,
                                onSelect = { currentOnSelectTab(tab) },
                                modifier = Modifier
                                    .width(DockTabWidth)
                                    .fillMaxHeight(),
                            )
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
                    .size(DockHeight)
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

@Composable
private fun DockTabItem(
    tab: FitLogDockTab,
    isSelected: Boolean,
    selectedContent: Color,
    labelStyle: TextStyle,
    onSelect: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FitLogTokens.colors
    val fillProgress = remember { Animatable(if (isSelected) 1f else 0f) }
    val label = stringResource(tab.labelRes)
    val enterSpec = FitLogMotion.t3EnterSpec<Float>()
    val exitSpec = FitLogMotion.t3ExitSpec<Float>()

    LaunchedEffect(isSelected) {
        fillProgress.animateTo(
            targetValue = if (isSelected) 1f else 0f,
            animationSpec = if (isSelected) enterSpec else exitSpec,
        )
    }

    val contentColor = lerp(colors.inkSub, selectedContent, fillProgress.value)

    Box(
        modifier = modifier
            .clip(CircleShape)
            .semantics(mergeDescendants = true) {
                role = Role.Tab
                selected = isSelected
                onClick(label = label) {
                    onSelect()
                    true
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Box(
                modifier = Modifier.size(20.dp),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(tab.iconRes),
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            alpha = 1f - fillProgress.value
                        },
                )
                Icon(
                    painter = painterResource(tab.selectedIconRes),
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            alpha = fillProgress.value
                        },
                )
            }
            Text(
                text = label,
                style = labelStyle.copy(
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                ),
                color = contentColor,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
