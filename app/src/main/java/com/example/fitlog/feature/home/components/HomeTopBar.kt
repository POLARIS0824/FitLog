package com.example.fitlog.feature.home.components

import androidx.compose.animation.animateColor
import androidx.compose.animation.core.animateDp
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.updateTransition
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.example.fitlog.R
import com.example.fitlog.core.ui.components.FitLogFloatingIconButton
import com.example.fitlog.core.ui.components.FitLogTopBarDefaults
import com.example.fitlog.core.ui.components.PageMaxWidth
import com.example.fitlog.core.ui.components.fitLogTopBarFade
import com.example.fitlog.core.ui.components.pageMargin
import com.example.fitlog.core.ui.theme.FitLogMotion
import com.example.fitlog.core.ui.theme.FitLogShadow
import com.example.fitlog.core.ui.theme.FitLogTokens
import com.example.fitlog.core.ui.theme.fitLogShadow
import com.example.fitlog.core.ui.theme.fitLogSurfaceBorder
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.distinctUntilChanged

private val SearchControlCharFilter = InputTransformation {
    val chars = asCharSequence()
    for (i in chars.length - 1 downTo 0) {
        val ch = chars[i]
        if (ch == '\n' || ch == '\r' || ch == '\t' || ch.isISOControl()) {
            replace(i, i + 1, "")
        }
    }
}

@Composable
fun HomeTopBar(
    isSearchExpanded: Boolean,
    searchQuery: String,
    onOpenCalendar: () -> Unit,
    onOpenSearch: () -> Unit,
    onCloseSearch: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onClearSearchQuery: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FitLogTokens.colors
    val reduced = FitLogMotion.isReduced
    val margin = pageMargin()
    val horizontalPadding = (margin - 4.dp).coerceAtLeast(0.dp)
    val focusManager = LocalFocusManager.current
    val isInspectionMode = LocalInspectionMode.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusRequester = remember { FocusRequester() }
    val searchState = rememberTextFieldState(initialText = searchQuery)
    val currentOnQueryChange by rememberUpdatedState(onSearchQueryChange)

    LaunchedEffect(searchState) {
        snapshotFlow { searchState.text.toString() }
            .distinctUntilChanged()
            .collect { currentOnQueryChange(it) }
    }

    LaunchedEffect(searchQuery) {
        if (searchState.text.toString() != searchQuery) {
            searchState.edit { replace(0, length, searchQuery) }
        }
    }

    LaunchedEffect(isSearchExpanded, isInspectionMode) {
        if (isSearchExpanded && !isInspectionMode) {
            focusRequester.requestFocus()
        }
    }

    val transition = updateTransition(
        targetState = isSearchExpanded,
        label = "home_search_top_bar",
    )

    val morphProgress = transition.animateFloat(
        transitionSpec = { FitLogMotion.searchMorphSpec(reduced) },
        label = "search_morph_progress",
    ) { expanded -> if (expanded) 1f else 0f }

    val iconTint by transition.animateColor(
        transitionSpec = { FitLogMotion.searchIconTintSpec(reduced) },
        label = "search_icon_tint",
    ) { expanded -> if (expanded) colors.primary else colors.ink }

    val inputAlpha = transition.animateFloat(
        transitionSpec = { FitLogMotion.searchInputSpec(targetState, reduced) },
        label = "search_input_alpha",
    ) { expanded -> if (expanded) 1f else 0f }

    val inputTranslationX = transition.animateDp(
        transitionSpec = { FitLogMotion.searchInputSpec(targetState, reduced) },
        label = "search_input_translation_x",
    ) { expanded -> if (expanded) 0.dp else 6.dp }

    val calendarAlpha = transition.animateFloat(
        transitionSpec = { FitLogMotion.searchCalendarSpec(reduced) },
        label = "search_calendar_alpha",
    ) { expanded -> if (expanded) 0f else 1f }

    val calendarScale = transition.animateFloat(
        transitionSpec = { FitLogMotion.searchCalendarSpec(reduced) },
        label = "search_calendar_scale",
    ) { expanded -> if (expanded) 0.82f else 1f }

    val closeAlpha = transition.animateFloat(
        transitionSpec = { FitLogMotion.searchCloseSpec(targetState, reduced) },
        label = "search_close_alpha",
    ) { expanded -> if (expanded) 1f else 0f }

    val closeScale = transition.animateFloat(
        transitionSpec = { FitLogMotion.searchCloseSpec(targetState, reduced) },
        label = "search_close_scale",
    ) { expanded -> if (expanded) 1f else 0.76f }

    val closeRotation = transition.animateFloat(
        transitionSpec = { FitLogMotion.searchCloseSpec(targetState, reduced) },
        label = "search_close_rotation",
    ) { expanded -> if (expanded) 0f else -25f }

    val searchOpenLabel = stringResource(R.string.home_cd_search)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .fitLogTopBarFade(colors.paperBg)
            .windowInsetsPadding(FitLogTopBarDefaults.windowInsets),
        contentAlignment = Alignment.TopCenter,
    ) {
        Layout(
            modifier = Modifier
                .widthIn(max = PageMaxWidth)
                .fillMaxWidth()
                .padding(
                    start = horizontalPadding,
                    end = horizontalPadding,
                    top = 8.dp,
                    bottom = 12.dp,
                )
                .height(48.dp),
            content = {
                FitLogFloatingIconButton(
                    onClick = onOpenCalendar,
                    enabled = !isSearchExpanded,
                    modifier = Modifier.graphicsLayer {
                        alpha = calendarAlpha.value
                        scaleX = calendarScale.value
                        scaleY = calendarScale.value
                    },
                ) {
                    Icon(
                        painter = painterResource(R.drawable.calendar_today_24px),
                        contentDescription = stringResource(R.string.home_cd_calendar),
                        modifier = Modifier.size(20.dp),
                    )
                }

                IconButton(
                    onClick = {
                        focusManager.clearFocus(force = true)
                        keyboardController?.hide()
                        onCloseSearch()
                    },
                    enabled = isSearchExpanded,
                    modifier = Modifier.graphicsLayer {
                        alpha = closeAlpha.value
                        scaleX = closeScale.value
                        scaleY = closeScale.value
                        rotationZ = closeRotation.value
                    },
                ) {
                    Icon(
                        painter = painterResource(R.drawable.close_24px),
                        contentDescription = stringResource(R.string.home_search_cd_close),
                        tint = colors.ink,
                        modifier = Modifier.size(20.dp),
                    )
                }

                Surface(
                    modifier = Modifier
                        .fitLogShadow(level = FitLogShadow.FloatingPill, shape = CircleShape)
                        .clipToBounds()
                        .then(
                            if (!isSearchExpanded) {
                                Modifier.clickable(
                                    role = Role.Button,
                                    onClickLabel = searchOpenLabel,
                                    onClick = onOpenSearch,
                                )
                            } else {
                                Modifier.clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                    onClick = { focusRequester.requestFocus() },
                                )
                            },
                        ),
                    shape = CircleShape,
                    color = colors.surface,
                    contentColor = colors.ink,
                    border = fitLogSurfaceBorder(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .layout { measurable, constraints ->
                                val t = morphProgress.value.coerceIn(0f, 1f)
                                val startPadPx = ((10f + 4f * t).dp).roundToPx()
                                val endPadPx = if (isSearchExpanded && searchState.text.isNotEmpty()) {
                                    2.dp.roundToPx()
                                } else {
                                    ((10f + 4f * t).dp).roundToPx()
                                }
                                val innerWidth = (constraints.maxWidth - startPadPx - endPadPx).coerceAtLeast(0)
                                val placeable = measurable.measure(
                                    Constraints(
                                        minWidth = innerWidth,
                                        maxWidth = innerWidth,
                                        minHeight = constraints.minHeight,
                                        maxHeight = constraints.maxHeight,
                                    ),
                                )
                                layout(constraints.maxWidth, constraints.maxHeight) {
                                    placeable.placeRelative(startPadPx, 0)
                                }
                            },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.search_24px),
                            contentDescription = if (isSearchExpanded) null else searchOpenLabel,
                            tint = iconTint,
                            modifier = Modifier.size(20.dp),
                        )

                        if (isSearchExpanded || inputAlpha.value > 0.01f) {
                            Spacer(modifier = Modifier.width(8.dp))
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .graphicsLayer {
                                        alpha = inputAlpha.value
                                        translationX = inputTranslationX.value.toPx()
                                    },
                                contentAlignment = Alignment.CenterStart,
                            ) {
                                BasicTextField(
                                    state = searchState,
                                    enabled = isSearchExpanded,
                                    inputTransformation = SearchControlCharFilter,
                                    lineLimits = TextFieldLineLimits.SingleLine,
                                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.ink),
                                    cursorBrush = SolidColor(colors.primary),
                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                    onKeyboardAction = {
                                        focusManager.clearFocus(force = true)
                                        keyboardController?.hide()
                                    },
                                    decorator = { innerTextField ->
                                        Box(
                                            modifier = Modifier.fillMaxWidth(),
                                            contentAlignment = Alignment.CenterStart,
                                        ) {
                                            if (searchState.text.isEmpty()) {
                                                Text(
                                                    text = stringResource(R.string.home_search_placeholder),
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = colors.inkMuted,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                            innerTextField()
                                        }
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .focusRequester(focusRequester),
                                )
                            }

                            if (isSearchExpanded && searchState.text.isNotEmpty()) {
                                IconButton(
                                    onClick = {
                                        searchState.clearText()
                                        onClearSearchQuery()
                                        focusRequester.requestFocus()
                                    },
                                    modifier = Modifier
                                        .size(36.dp)
                                        .graphicsLayer {
                                            alpha = inputAlpha.value
                                        },
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.close_24px),
                                        contentDescription = stringResource(R.string.home_search_cd_clear),
                                        tint = colors.inkMuted,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            },
        ) { measurables, constraints ->
            val totalWidth = constraints.maxWidth
            val barHeight = 48.dp.roundToPx()
            val capsuleHeight = 40.dp.roundToPx()
            val edgeInset = 4.dp.roundToPx()
            val collapsedWidth = 40.dp.roundToPx()
            val closeGap = 4.dp.roundToPx()

            val looseConstraints = Constraints(
                minWidth = 0,
                maxWidth = totalWidth,
                minHeight = 0,
                maxHeight = barHeight,
            )
            val calendarPlaceable = measurables[0].measure(looseConstraints)
            val closePlaceable = measurables[1].measure(looseConstraints)

            val expandedWidth = (totalWidth - edgeInset - closePlaceable.width - closeGap)
                .coerceAtLeast(collapsedWidth)
            val collapsedX = (totalWidth - edgeInset - collapsedWidth).coerceAtLeast(0)
            val expandedX = edgeInset

            val t = morphProgress.value.coerceIn(0f, 1f)
            val capsuleWidth = (collapsedWidth + (expandedWidth - collapsedWidth) * t).roundToInt()
            val capsuleX = (collapsedX + (expandedX - collapsedX) * t).roundToInt()

            val capsulePlaceable = measurables[2].measure(
                Constraints.fixed(width = capsuleWidth, height = capsuleHeight),
            )

            layout(totalWidth, barHeight) {
                calendarPlaceable.placeRelative(
                    x = 0,
                    y = (barHeight - calendarPlaceable.height) / 2,
                )
                closePlaceable.placeRelative(
                    x = totalWidth - closePlaceable.width,
                    y = (barHeight - closePlaceable.height) / 2,
                )
                capsulePlaceable.placeRelative(
                    x = capsuleX,
                    y = (barHeight - capsulePlaceable.height) / 2,
                )
            }
        }
    }
}
