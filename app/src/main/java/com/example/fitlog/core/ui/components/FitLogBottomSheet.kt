package com.example.fitlog.core.ui.components

import android.content.res.Configuration
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetState
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.fitlog.R
import com.example.fitlog.core.ui.theme.FitLogShadow
import com.example.fitlog.core.ui.theme.FitLogTheme
import com.example.fitlog.core.ui.theme.FitLogTokens
import com.example.fitlog.core.ui.theme.fitLogShadow
import com.example.fitlog.core.ui.theme.tabular

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun rememberExpandedSheetState(): SheetState = rememberBottomSheetState(
    initialValue = SheetValue.Hidden,
    enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FitLogModalBottomSheet(
    title: String,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    sheetState: SheetState = rememberExpandedSheetState(),
    titleStyle: TextStyle = MaterialTheme.typography.titleMediumEmphasized,
    headerLeading: (@Composable () -> Unit)? = null,
    headerAction: (@Composable RowScope.() -> Unit)? = null,
    footer: (@Composable ColumnScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = FitLogTokens.colors

    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        modifier = modifier,
        sheetState = sheetState,
        shape = BottomSheetDefaults.ExpandedShape,
        containerColor = colors.paperBg,
        contentColor = colors.ink,
        scrimColor = FitLogTokens.scrim,
        dragHandle = null,
    ) {
        FitLogSheetLayout(
            title = title,
            titleStyle = titleStyle,
            showDragHandle = true,
            headerLeading = headerLeading,
            headerAction = headerAction,
            footer = footer,
            content = content,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun <S> FitLogMultiPageModalBottomSheet(
    currentPage: S,
    isForwardTransition: (from: S, to: S) -> Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    sheetState: SheetState = rememberExpandedSheetState(),
    pageContent: @Composable (S) -> Unit,
) {
    val colors = FitLogTokens.colors

    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        modifier = modifier,
        sheetState = sheetState,
        shape = BottomSheetDefaults.ExpandedShape,
        containerColor = colors.paperBg,
        contentColor = colors.ink,
        scrimColor = FitLogTokens.scrim,
        dragHandle = null,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clearFocusOnOutsideTap()
                .navigationBarsPadding()
                .imePadding(),
        ) {
            FitLogSheetDragHandle()
            FitLogSheetPageTransition(
                currentPage = currentPage,
                isForwardTransition = isForwardTransition,
                pageContent = pageContent,
            )
        }
    }
}

@Composable
fun <S> FitLogSheetPageTransition(
    currentPage: S,
    isForwardTransition: (from: S, to: S) -> Boolean,
    modifier: Modifier = Modifier,
    pageContent: @Composable (S) -> Unit,
) {
    val motion = MaterialTheme.motionScheme

    AnimatedContent(
        targetState = currentPage,
        modifier = modifier.fillMaxWidth(),
        transitionSpec = {
            val forward = isForwardTransition(initialState, targetState)
            val enter = slideInHorizontally(
                animationSpec = motion.defaultEffectsSpec(),
                initialOffsetX = { fullWidth -> if (forward) fullWidth / 3 else -fullWidth / 3 },
            ) + fadeIn(animationSpec = motion.fastEffectsSpec())
            val exit = slideOutHorizontally(
                animationSpec = motion.defaultEffectsSpec(),
                targetOffsetX = { fullWidth -> if (forward) -fullWidth / 4 else fullWidth / 4 },
            ) + fadeOut(animationSpec = motion.fastEffectsSpec())
            (enter togetherWith exit).using(
                SizeTransform(clip = true) { _, _ -> motion.defaultEffectsSpec() },
            )
        },
        label = "fitlog_sheet_page",
    ) { page ->
        pageContent(page)
    }
}

@Composable
fun FitLogSheetLayout(
    title: String,
    modifier: Modifier = Modifier,
    titleStyle: TextStyle = MaterialTheme.typography.titleMediumEmphasized,
    showDragHandle: Boolean = false,
    includeInsets: Boolean = true,
    headerLeading: (@Composable () -> Unit)? = null,
    headerAction: (@Composable RowScope.() -> Unit)? = null,
    footer: (@Composable ColumnScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (includeInsets) {
                    Modifier
                        .clearFocusOnOutsideTap()
                        .navigationBarsPadding()
                        .imePadding()
                } else {
                    Modifier
                },
            ),
    ) {
        if (showDragHandle) {
            FitLogSheetDragHandle()
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = pageMargin())
                .padding(top = 4.dp, bottom = 24.dp),
        ) {
            FitLogSheetHeader(
                title = title,
                titleStyle = titleStyle,
                leading = headerLeading,
                actions = headerAction,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = 8.dp),
                content = content,
            )
            if (footer != null) {
                Spacer(modifier = Modifier.height(8.dp))
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    content = footer,
                )
            }
        }
    }
}

@Composable
fun FitLogSheetDragHandle(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 12.dp, bottom = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(width = 36.dp, height = 4.dp)
                .background(color = FitLogTokens.colors.keyMuted, shape = CircleShape),
        )
    }
}

@Composable
fun FitLogSheetHeader(
    title: String,
    modifier: Modifier = Modifier,
    titleStyle: TextStyle = MaterialTheme.typography.titleMediumEmphasized,
    leading: (@Composable () -> Unit)? = null,
    actions: (@Composable RowScope.() -> Unit)? = null,
) {
    val colors = FitLogTokens.colors

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leading != null) {
            leading()
            Spacer(modifier = Modifier.width(4.dp))
        }
        Text(
            text = title,
            style = titleStyle,
            color = colors.ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .semantics { heading() },
        )
        if (actions != null) {
            Spacer(modifier = Modifier.width(8.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                content = actions,
            )
        }
    }
}

@Composable
fun FitLogSheetOptionRow(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leading: (@Composable () -> Unit)? = null,
    badge: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    val colors = FitLogTokens.colors
    val motion = MaterialTheme.motionScheme
    val selectedColor = MaterialTheme.colorScheme.onPrimaryContainer
    val labelColor = animateColorAsState(
        targetValue = if (selected) selectedColor else colors.ink,
        animationSpec = motion.fastEffectsSpec(),
        label = "sheet_option_label_color",
    )
    val checkAlpha = animateFloatAsState(
        targetValue = if (selected) 1f else 0f,
        animationSpec = motion.fastEffectsSpec(),
        label = "sheet_option_check_alpha",
    )
    val checkScale = animateFloatAsState(
        targetValue = if (selected) 1f else 0f,
        animationSpec = motion.fastSpatialSpec(),
        label = "sheet_option_check_scale",
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .selectable(
                selected = selected,
                role = Role.RadioButton,
                onClick = onClick,
            )
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leading != null) {
            val leadingColor by animateColorAsState(
                targetValue = if (selected) selectedColor else colors.inkSub,
                animationSpec = motion.fastEffectsSpec(),
                label = "sheet_option_leading_color",
            )
            CompositionLocalProvider(LocalContentColor provides leadingColor) {
                leading()
            }
            Spacer(modifier = Modifier.width(10.dp))
        }
        Row(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BasicText(
                text = label,
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                ),
                color = { labelColor.value },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            badge?.invoke()
        }
        if (trailing != null) {
            Spacer(modifier = Modifier.width(12.dp))
            trailing()
        }
        Spacer(modifier = Modifier.width(10.dp))
        Icon(
            painter = painterResource(R.drawable.check_24px),
            contentDescription = null,
            tint = selectedColor,
            modifier = Modifier
                .size(20.dp)
                .graphicsLayer {
                    val scale = 0.75f + 0.25f * checkScale.value
                    alpha = checkAlpha.value
                    scaleX = scale
                    scaleY = scale
                },
        )
    }
}

@Composable
fun FitLogSheetPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leadingIcon: (@Composable () -> Unit)? = null,
) {
    val colors = FitLogTokens.colors
    val scheme = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val lastLeadingIcon = remember { ContentSlotHolder() }
    if (leadingIcon != null) {
        lastLeadingIcon.content = leadingIcon
    }

    Button(
        onClick = onClick,
        enabled = enabled,
        shapes = ButtonDefaults.shapes(),
        colors = ButtonDefaults.buttonColors(
            containerColor = colors.primary,
            contentColor = scheme.onPrimary,
        ),
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .then(
                if (enabled) {
                    Modifier.fitLogShadow(level = FitLogShadow.PrimaryBlue, shape = CircleShape)
                } else {
                    Modifier
                },
            ),
    ) {
        AnimatedVisibility(
            visible = leadingIcon != null,
            enter = fadeIn(motion.fastEffectsSpec()) + expandHorizontally(motion.fastEffectsSpec()),
            exit = fadeOut(motion.fastEffectsSpec()) + shrinkHorizontally(motion.fastEffectsSpec()),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                lastLeadingIcon.content?.invoke()
                Spacer(modifier = Modifier.width(8.dp))
            }
        }
        Text(
            text = text,
            style = MaterialTheme.typography.titleSmall.tabular.copy(
                fontWeight = FontWeight.SemiBold,
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun ColumnScope.FitLogSheetSecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    visible: Boolean = true,
    enabled: Boolean = true,
    isDestructive: Boolean = false,
    disabledHint: String? = null,
) {
    val colors = FitLogTokens.colors
    val motion = MaterialTheme.motionScheme
    val contentColor = if (isDestructive) {
        MaterialTheme.colorScheme.error
    } else {
        colors.inkSub
    }

    AnimatedVisibility(
        visible = visible,
        enter = expandVertically(
            animationSpec = motion.defaultEffectsSpec(),
            expandFrom = Alignment.Top,
        ) + fadeIn(motion.fastEffectsSpec()),
        exit = shrinkVertically(
            animationSpec = motion.fastEffectsSpec(),
            shrinkTowards = Alignment.Top,
        ) + fadeOut(motion.fastEffectsSpec()),
    ) {
        Column(
            modifier = modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            TextButton(
                onClick = {
                    if (visible) {
                        onClick()
                    }
                },
                enabled = enabled,
                shape = ButtonDefaults.textShape,
                colors = ButtonDefaults.textButtonColors(
                    contentColor = contentColor,
                ),
                contentPadding = ButtonDefaults.contentPaddingFor(
                    ButtonDefaults.ExtraSmallContainerHeight,
                ),
                modifier = Modifier
                    .padding(top = 8.dp)
                    .heightIn(min = ButtonDefaults.ExtraSmallContainerHeight),
            ) {
                Text(
                    text = text,
                    style = MaterialTheme.typography.labelLarge,
                )
            }
            if (!enabled && disabledHint != null) {
                Text(
                    text = disabledHint,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.inkMuted,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
        }
    }
}

private class ContentSlotHolder(
    var content: (@Composable () -> Unit)? = null,
)

@OptIn(ExperimentalMaterial3Api::class)
@Preview(name = "FitLogBottomSheet - 浅色", showBackground = true)
@Composable
private fun FitLogBottomSheetLightPreview() {
    FitLogTheme {
        Surface(
            shape = BottomSheetDefaults.ExpandedShape,
            color = FitLogTokens.colors.paperBg,
        ) {
            FitLogSheetLayout(
                title = "更改训练部位",
                showDragHandle = true,
                headerAction = {
                    FitLogFloatingIconButton(onClick = {}) {
                        Icon(
                            painter = painterResource(R.drawable.tune_24px),
                            contentDescription = null,
                        )
                    }
                },
                footer = {
                    FitLogSheetPrimaryButton(
                        text = "切换并导入",
                        onClick = {},
                    )
                },
            ) {
                FitLogCard {
                    Column(modifier = Modifier.selectableGroup()) {
                        FitLogSheetOptionRow(
                            label = "胸肌与三头",
                            selected = true,
                            onClick = {},
                        )
                        FitLogDivider()
                        FitLogSheetOptionRow(
                            label = "背部与二头",
                            selected = false,
                            onClick = {},
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Preview(
    name = "FitLogBottomSheet - 深色",
    showBackground = true,
    uiMode = Configuration.UI_MODE_NIGHT_YES,
)
@Composable
private fun FitLogBottomSheetDarkPreview() {
    FitLogTheme(darkTheme = true) {
        Surface(
            shape = BottomSheetDefaults.ExpandedShape,
            color = FitLogTokens.colors.paperBg,
        ) {
            FitLogSheetLayout(
                title = "更改训练部位",
                showDragHandle = true,
                headerAction = {
                    FitLogFloatingIconButton(onClick = {}) {
                        Icon(
                            painter = painterResource(R.drawable.tune_24px),
                            contentDescription = null,
                        )
                    }
                },
                footer = {
                    FitLogSheetPrimaryButton(
                        text = "切换并导入",
                        onClick = {},
                    )
                },
            ) {
                FitLogCard {
                    Column(modifier = Modifier.selectableGroup()) {
                        FitLogSheetOptionRow(
                            label = "胸肌与三头",
                            selected = true,
                            onClick = {},
                        )
                        FitLogDivider()
                        FitLogSheetOptionRow(
                            label = "背部与二头",
                            selected = false,
                            onClick = {},
                        )
                    }
                }
            }
        }
    }
}
