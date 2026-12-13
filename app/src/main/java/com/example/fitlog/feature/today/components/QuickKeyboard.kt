package com.example.fitlog.feature.today.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.indication
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.fitlog.R
import com.example.fitlog.core.model.ExerciseDefinition
import com.example.fitlog.core.model.ExerciseEntry
import com.example.fitlog.core.model.ExerciseId
import com.example.fitlog.core.model.Load
import com.example.fitlog.core.model.RepsSpec
import com.example.fitlog.core.model.SetGroup
import com.example.fitlog.core.model.WeightBasis
import com.example.fitlog.core.model.WeightUnit
import com.example.fitlog.core.ui.theme.FitLogShadow
import com.example.fitlog.core.ui.theme.FitLogTheme
import com.example.fitlog.core.ui.theme.FitLogTokens
import com.example.fitlog.core.ui.theme.fitLogShadow
import com.example.fitlog.core.ui.theme.fitLogSurfaceBorder
import com.example.fitlog.core.ui.theme.tabular
import com.example.fitlog.feature.today.EntryField
import com.example.fitlog.feature.today.LoadMode
import com.example.fitlog.feature.today.formatField
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

internal val KeyboardHeaderControlHeight = 34.dp
private const val RepeatInitialDelayMs = 350L
private const val RepeatIntervalMs = 75L

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuickKeyboard(
    activeExercise: ExerciseEntry,
    activeGroup: SetGroup,
    activeLoadMode: LoadMode,
    activeField: EntryField,
    fieldInputBuffer: String,
    isExercisePickerOpen: Boolean,
    suggestedExercises: List<ExerciseDefinition>,
    onSetExercisePickerOpen: (Boolean) -> Unit,
    onSelectExercise: (ExerciseDefinition) -> Unit,
    onOpenCustomExerciseDialog: () -> Unit,
    onSelectLoadMode: (LoadMode) -> Unit,
    onFocusField: (EntryField) -> Unit,
    onAddSetGroup: () -> Unit,
    onInputDigit: (Char) -> Unit,
    onInputDecimal: () -> Unit,
    onBackspace: () -> Unit,
    onClearField: () -> Unit,
    onStepField: (Int) -> Unit,
    onFinish: () -> Unit,
    modifier: Modifier = Modifier,
    onDismiss: () -> Unit = onFinish,
) {
    val colors = FitLogTokens.colors
    val surfaceInteractionSource = remember { MutableInteractionSource() }
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val bottomPadding = maxOf(navBarBottom + 8.dp, 14.dp)

    val sheetShape = BottomSheetDefaults.ExpandedShape

    Surface(
        shape = sheetShape,
        color = colors.dock,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        border = fitLogSurfaceBorder(),
        modifier = modifier
            .fillMaxWidth()
            .fitLogShadow(level = FitLogShadow.BottomSheet, shape = sheetShape)
            .clickable(
                interactionSource = surfaceInteractionSource,
                indication = null,
            ) {},
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 14.dp, top = 14.dp, bottom = bottomPadding),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            KeyboardHeaderBar(
                activeExercise = activeExercise,
                activeLoadMode = activeLoadMode,
                isExercisePickerOpen = isExercisePickerOpen,
                suggestedExercises = suggestedExercises,
                onSetExercisePickerOpen = onSetExercisePickerOpen,
                onSelectExercise = onSelectExercise,
                onOpenCustomExerciseDialog = onOpenCustomExerciseDialog,
                onSelectLoadMode = onSelectLoadMode,
                onDismiss = onDismiss,
            )

            ParameterSelectorRow(
                activeGroup = activeGroup,
                activeLoadMode = activeLoadMode,
                activeField = activeField,
                fieldInputBuffer = fieldInputBuffer,
                onFocusField = onFocusField,
                onAddSetGroup = onAddSetGroup,
            )

            NumericKeypadGrid(
                activeField = activeField,
                onInputDigit = onInputDigit,
                onInputDecimal = onInputDecimal,
                onBackspace = onBackspace,
                onClearField = onClearField,
                onStepField = onStepField,
                onFinish = onFinish,
            )
        }
    }
}

@Composable
private fun KeyboardHeaderBar(
    activeExercise: ExerciseEntry,
    activeLoadMode: LoadMode,
    isExercisePickerOpen: Boolean,
    suggestedExercises: List<ExerciseDefinition>,
    onSetExercisePickerOpen: (Boolean) -> Unit,
    onSelectExercise: (ExerciseDefinition) -> Unit,
    onOpenCustomExerciseDialog: () -> Unit,
    onSelectLoadMode: (LoadMode) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = FitLogTokens.colors
    val haptic = LocalHapticFeedback.current

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ExercisePickerPill(
            activeExercise = activeExercise,
            isPickerOpen = isExercisePickerOpen,
            suggestedExercises = suggestedExercises,
            onSetPickerOpen = onSetExercisePickerOpen,
            onSelectExercise = onSelectExercise,
            onOpenCustomExerciseDialog = onOpenCustomExerciseDialog,
            modifier = Modifier
                .weight(1f)
                .wrapContentWidth(Alignment.Start),
        )

        LoadModeSegmentedControl(
            selectedMode = activeLoadMode,
            onSelectMode = onSelectLoadMode,
        )

        KeypadKey(
            containerColor = colors.keyMuted,
            contentColor = colors.ink,
            shadow = null,
            baseCornerRadius = KeyboardHeaderControlHeight / 2,
            pressedCornerRadius = 10.dp,
            contentDescription = stringResource(R.string.today_cd_collapse_keyboard),
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.KeyboardTap)
                onDismiss()
            },
            modifier = Modifier.size(KeyboardHeaderControlHeight),
        ) {
            Icon(
                painter = painterResource(R.drawable.close_24px),
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
private fun LoadModeSegmentedControl(
    selectedMode: LoadMode,
    onSelectMode: (LoadMode) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FitLogTokens.colors
    val motion = MaterialTheme.motionScheme
    val haptic = LocalHapticFeedback.current
    val modes = LoadMode.entries
    val selectedIndex = modes.indexOf(selectedMode).coerceAtLeast(0)
    val groupDesc = stringResource(R.string.today_cd_load_mode)
    val indicatorIndex = remember { Animatable(selectedIndex.toFloat()) }
    var isDraggingIndicator by remember { mutableStateOf(false) }
    val activeVisualIndex by remember {
        derivedStateOf { indicatorIndex.value.roundToInt().coerceIn(0, modes.lastIndex) }
    }
    val currentSelectedIndex by rememberUpdatedState(selectedIndex)
    val currentSelectedMode by rememberUpdatedState(selectedMode)
    val currentOnSelectMode by rememberUpdatedState(onSelectMode)

    LaunchedEffect(selectedIndex) {
        if (!isDraggingIndicator) {
            indicatorIndex.animateTo(
                targetValue = selectedIndex.toFloat(),
                animationSpec = motion.fastEffectsSpec(),
            )
        }
    }

    Box(
        modifier = modifier
            .width(150.dp)
            .height(KeyboardHeaderControlHeight)
            .background(colors.keyMuted, CircleShape)
            .padding(3.dp)
            .semantics { contentDescription = groupDesc },
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .layout { measurable, constraints ->
                    val slotWidth = (constraints.maxWidth.toFloat() / modes.size).roundToInt()
                    val placeable = measurable.measure(
                        Constraints.fixed(slotWidth, constraints.maxHeight),
                    )
                    val offsetX = (constraints.maxWidth.toFloat() / modes.size * indicatorIndex.value).roundToInt()
                    layout(constraints.maxWidth, constraints.maxHeight) {
                        placeable.placeRelative(offsetX, 0)
                    }
                }
                .fitLogShadow(level = FitLogShadow.TactileKey, shape = CircleShape)
                .background(colors.surface, CircleShape),
        )

        Row(
            modifier = Modifier
                .fillMaxSize()
                .selectableGroup()
                .pointerInput(modes) {
                    val slotWidth = size.width.toFloat() / modes.size
                    if (slotWidth <= 0f) return@pointerInput
                    coroutineScope {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            launch { indicatorIndex.stop() }
                            var isDragging = false
                            var lastHoveredIndex = (down.position.x / slotWidth).toInt().coerceIn(0, modes.lastIndex)
                            var settledTargetIndex = currentSelectedIndex
                            try {
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val change = event.changes.firstOrNull { it.id == down.id }
                                        ?: event.changes.firstOrNull()
                                        ?: break

                                    if (!change.pressed) {
                                        val targetIndex = (change.position.x / slotWidth).toInt().coerceIn(0, modes.lastIndex)
                                        settledTargetIndex = targetIndex
                                        val targetMode = modes[targetIndex]
                                        if (targetMode != currentSelectedMode) {
                                            if (!isDragging) {
                                                haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                                            }
                                            currentOnSelectMode(targetMode)
                                        }
                                        change.consume()
                                        break
                                    }

                                    if (!isDragging && abs(change.position.x - down.position.x) > viewConfiguration.touchSlop) {
                                        isDragging = true
                                        isDraggingIndicator = true
                                    }

                                    if (isDragging) {
                                        change.consume()
                                        val nextProgress = ((change.position.x / slotWidth) - 0.5f)
                                            .coerceIn(0f, modes.lastIndex.toFloat())
                                        launch { indicatorIndex.snapTo(nextProgress) }
                                        val hoveredIndex = (change.position.x / slotWidth).toInt().coerceIn(0, modes.lastIndex)
                                        settledTargetIndex = hoveredIndex
                                        if (hoveredIndex != lastHoveredIndex) {
                                            lastHoveredIndex = hoveredIndex
                                            haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                                        }
                                    }
                                }
                            } finally {
                                isDraggingIndicator = false
                                launch {
                                    indicatorIndex.animateTo(
                                        targetValue = settledTargetIndex.toFloat(),
                                        animationSpec = motion.fastEffectsSpec(),
                                    )
                                }
                            }
                        }
                    }
                },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            modes.forEachIndexed { index, mode ->
                val isSelected = index == activeVisualIndex
                val fullLabel = stringResource(mode.labelRes)
                val textColor by animateColorAsState(
                    targetValue = if (isSelected) colors.ink else colors.inkSub,
                    animationSpec = motion.fastEffectsSpec(),
                    label = "load_mode_text_color",
                )

                Text(
                    text = stringResource(mode.compactLabelRes),
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                    ),
                    color = textColor,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .semantics {
                            role = Role.Tab
                            selected = mode == selectedMode
                            contentDescription = fullLabel
                            onClick(label = fullLabel) {
                                onSelectMode(mode)
                                true
                            }
                        }
                        .wrapContentHeight(Alignment.CenterVertically),
                )
            }
        }
    }
}

@Composable
private fun ParameterSelectorRow(
    activeGroup: SetGroup,
    activeLoadMode: LoadMode,
    activeField: EntryField,
    fieldInputBuffer: String,
    onFocusField: (EntryField) -> Unit,
    onAddSetGroup: () -> Unit,
) {
    val colors = FitLogTokens.colors
    val haptic = LocalHapticFeedback.current

    val weightLabel = stringResource(
        if (activeLoadMode == LoadMode.BODYWEIGHT) {
            R.string.exercise_added_weight_label
        } else {
            R.string.exercise_weight_label
        },
    )
    val unitSuffix = stringResource(
        when ((activeGroup.load as? Load.Weighted)?.unit) {
            WeightUnit.LB -> R.string.exercise_unit_lb
            else -> R.string.exercise_unit_kg
        },
    )
    val rawWeightNumber = if (activeField == EntryField.WEIGHT && fieldInputBuffer.isNotEmpty()) {
        fieldInputBuffer
    } else {
        activeGroup.formatField(EntryField.WEIGHT)
    }
    val weightValueText = if (activeLoadMode == LoadMode.BODYWEIGHT) {
        val numeric = rawWeightNumber.toDoubleOrNull() ?: 0.0
        if (numeric > 0.0) {
            stringResource(R.string.exercise_field_added_weight_value, rawWeightNumber, unitSuffix)
        } else {
            stringResource(R.string.exercise_field_weight_value, rawWeightNumber, unitSuffix)
        }
    } else {
        stringResource(R.string.exercise_field_weight_value, rawWeightNumber, unitSuffix)
    }

    val repsNumber = if (activeField == EntryField.REPS && fieldInputBuffer.isNotEmpty()) {
        fieldInputBuffer
    } else {
        activeGroup.formatField(EntryField.REPS)
    }
    val setsNumber = if (activeField == EntryField.SETS && fieldInputBuffer.isNotEmpty()) {
        fieldInputBuffer
    } else {
        activeGroup.formatField(EntryField.SETS)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(50.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ParameterTile(
                label = weightLabel,
                value = weightValueText,
                selected = activeField == EntryField.WEIGHT,
                onClick = { onFocusField(EntryField.WEIGHT) },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            )
            ParameterTile(
                label = stringResource(R.string.exercise_reps_label),
                value = stringResource(R.string.exercise_field_reps_value, repsNumber),
                selected = activeField == EntryField.REPS,
                onClick = { onFocusField(EntryField.REPS) },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            )
            ParameterTile(
                label = stringResource(R.string.exercise_sets_label),
                value = stringResource(R.string.exercise_field_sets_value, setsNumber),
                selected = activeField == EntryField.SETS,
                onClick = { onFocusField(EntryField.SETS) },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            )
        }

        KeypadKey(
            containerColor = colors.keyMuted,
            contentColor = colors.ink,
            shadow = null,
            baseCornerRadius = 12.dp,
            pressedCornerRadius = 16.dp,
            contentDescription = stringResource(R.string.today_cd_add_set_group),
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                onAddSetGroup()
            },
            modifier = Modifier
                .width(44.dp)
                .fillMaxHeight(),
        ) {
            Icon(
                painter = painterResource(R.drawable.add_24px),
                contentDescription = null,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun ParameterTile(
    label: String,
    value: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FitLogTokens.colors
    val scheme = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val haptic = LocalHapticFeedback.current
    val shape = MaterialTheme.shapes.medium

    val containerColor by animateColorAsState(
        targetValue = if (selected) colors.primary else colors.surface,
        animationSpec = motion.fastEffectsSpec(),
        label = "parameter_tile_bg",
    )
    val labelColor by animateColorAsState(
        targetValue = if (selected) scheme.onPrimary else colors.inkSub,
        animationSpec = motion.fastEffectsSpec(),
        label = "parameter_tile_label",
    )
    val valueColor by animateColorAsState(
        targetValue = if (selected) scheme.onPrimary else colors.ink,
        animationSpec = motion.fastEffectsSpec(),
        label = "parameter_tile_value",
    )
    val shadowLevel = if (selected) FitLogShadow.PrimaryBlue else FitLogShadow.TactileKey

    Column(
        modifier = modifier
            .fitLogShadow(level = shadowLevel, shape = shape)
            .clip(shape)
            .background(containerColor)
            .selectable(
                selected = selected,
                role = Role.Tab,
                onClick = {
                    if (!selected) {
                        haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                    }
                    onClick()
                },
            )
            .padding(horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = labelColor,
            textAlign = TextAlign.Center,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium.tabular.copy(
                fontWeight = FontWeight.SemiBold,
            ),
            color = valueColor,
            textAlign = TextAlign.Center,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun NumericKeypadGrid(
    activeField: EntryField,
    onInputDigit: (Char) -> Unit,
    onInputDecimal: () -> Unit,
    onBackspace: () -> Unit,
    onClearField: () -> Unit,
    onStepField: (Int) -> Unit,
    onFinish: () -> Unit,
) {
    val colors = FitLogTokens.colors
    val scheme = MaterialTheme.colorScheme
    val haptic = LocalHapticFeedback.current
    val isWeightField = activeField == EntryField.WEIGHT
    val plusLabel = if (isWeightField) "+2.5" else "+1"
    val minusLabel = if (isWeightField) "-2.5" else "-1"
    val digitStyle = MaterialTheme.typography.titleLarge.tabular
    val actionStyle = MaterialTheme.typography.labelLarge.tabular.copy(
        fontWeight = FontWeight.SemiBold,
    )

    val handleDigit: (Char) -> Unit = { digit ->
        haptic.performHapticFeedback(HapticFeedbackType.KeyboardTap)
        onInputDigit(digit)
    }
    val handleStep: (Int) -> Unit = { direction ->
        haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
        onStepField(direction)
    }

    FixedGridLayout(
        columns = 4,
        horizontalSpacing = 8.dp,
        verticalSpacing = 8.dp,
        rowHeight = 46.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        DigitKey('1', digitStyle, handleDigit)
        DigitKey('2', digitStyle, handleDigit)
        DigitKey('3', digitStyle, handleDigit)
        KeypadKey(
            containerColor = colors.keyMuted,
            contentColor = colors.ink,
            shadow = null,
            repeatOnHold = true,
            onClick = { handleStep(1) },
        ) {
            Text(text = plusLabel, style = actionStyle, maxLines = 1, softWrap = false)
        }

        DigitKey('4', digitStyle, handleDigit)
        DigitKey('5', digitStyle, handleDigit)
        DigitKey('6', digitStyle, handleDigit)
        KeypadKey(
            containerColor = colors.keyMuted,
            contentColor = colors.ink,
            shadow = null,
            repeatOnHold = true,
            onClick = { handleStep(-1) },
        ) {
            Text(text = minusLabel, style = actionStyle, maxLines = 1, softWrap = false)
        }

        DigitKey('7', digitStyle, handleDigit)
        DigitKey('8', digitStyle, handleDigit)
        DigitKey('9', digitStyle, handleDigit)
        KeypadKey(
            containerColor = colors.keyMuted,
            contentColor = colors.ink,
            shadow = null,
            repeatOnHold = true,
            contentDescription = stringResource(R.string.today_cd_backspace),
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.KeyboardTap)
                onBackspace()
            },
        ) {
            Icon(
                painter = painterResource(R.drawable.backspace_24px),
                contentDescription = null,
                modifier = Modifier.size(20.dp),
            )
        }

        KeypadKey(
            containerColor = colors.surface,
            contentColor = if (isWeightField) colors.ink else colors.inkMuted,
            shadow = if (isWeightField) FitLogShadow.TactileKey else null,
            enabled = isWeightField,
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.KeyboardTap)
                onInputDecimal()
            },
            modifier = Modifier.alpha(if (isWeightField) 1f else 0.45f),
        ) {
            Text(text = ".", style = digitStyle)
        }
        DigitKey('0', digitStyle, handleDigit)
        KeypadKey(
            containerColor = colors.keyMuted,
            contentColor = colors.ink,
            shadow = null,
            contentDescription = stringResource(R.string.common_clear),
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.ContextClick)
                onClearField()
            },
        ) {
            Text(
                text = stringResource(R.string.keypad_clear),
                style = actionStyle,
                maxLines = 1,
                softWrap = false,
            )
        }
        KeypadKey(
            containerColor = colors.primary,
            contentColor = scheme.onPrimary,
            shadow = FitLogShadow.PrimaryBlue,
            baseCornerRadius = 23.dp,
            pressedCornerRadius = 14.dp,
            contentDescription = stringResource(R.string.common_done),
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                onFinish()
            },
        ) {
            Icon(
                painter = painterResource(R.drawable.check_24px),
                contentDescription = null,
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

@Composable
private fun DigitKey(
    digit: Char,
    textStyle: androidx.compose.ui.text.TextStyle,
    onInputDigit: (Char) -> Unit,
) {
    val colors = FitLogTokens.colors
    KeypadKey(
        containerColor = colors.surface,
        contentColor = colors.ink,
        shadow = FitLogShadow.TactileKey,
        onClick = { onInputDigit(digit) },
    ) {
        Text(text = digit.toString(), style = textStyle)
    }
}

@Composable
private fun KeypadKey(
    containerColor: Color,
    contentColor: Color,
    shadow: FitLogShadow?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    repeatOnHold: Boolean = false,
    baseCornerRadius: Dp = 8.dp,
    pressedCornerRadius: Dp = 14.dp,
    contentDescription: String? = null,
    content: @Composable () -> Unit,
) {
    val motion = MaterialTheme.motionScheme
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val cornerRadius by animateDpAsState(
        targetValue = if (isPressed) pressedCornerRadius else baseCornerRadius,
        animationSpec = motion.fastSpatialSpec(),
        label = "keypad_key_corner",
    )
    val shape: Shape = RoundedCornerShape(cornerRadius)
    val currentOnClick by rememberUpdatedState(onClick)
    val scope = rememberCoroutineScope()

    val interactionModifier = if (repeatOnHold && enabled) {
        Modifier
            .indication(interactionSource = interactionSource, indication = ripple())
            .semantics {
                role = Role.Button
                if (contentDescription != null) {
                    this.contentDescription = contentDescription
                }
                onClick {
                    currentOnClick()
                    true
                }
            }
            .pointerInput(interactionSource) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val press = PressInteraction.Press(down.position)
                    interactionSource.tryEmit(press)
                    currentOnClick()
                    val repeatJob = scope.launch {
                        delay(RepeatInitialDelayMs)
                        while (true) {
                            currentOnClick()
                            delay(RepeatIntervalMs)
                        }
                    }
                    val up = waitForUpOrCancellation()
                    repeatJob.cancel()
                    interactionSource.tryEmit(
                        if (up != null) PressInteraction.Release(press) else PressInteraction.Cancel(press),
                    )
                }
            }
    } else {
        Modifier
            .semantics {
                if (contentDescription != null) {
                    this.contentDescription = contentDescription
                }
            }
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(),
                enabled = enabled,
                role = Role.Button,
                onClick = currentOnClick,
            )
    }

    Box(
        modifier = modifier
            .then(if (shadow != null) Modifier.fitLogShadow(shadow, shape) else Modifier)
            .clip(shape)
            .background(containerColor)
            .then(interactionModifier),
        contentAlignment = Alignment.Center,
    ) {
        CompositionLocalProvider(LocalContentColor provides contentColor) {
            content()
        }
    }
}

@Composable
private fun FixedGridLayout(
    columns: Int,
    horizontalSpacing: Dp,
    verticalSpacing: Dp,
    rowHeight: Dp,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Layout(
        content = content,
        modifier = modifier,
    ) { measurables, constraints ->
        val hGap = horizontalSpacing.roundToPx()
        val vGap = verticalSpacing.roundToPx()
        val itemHeight = rowHeight.roundToPx()
        val availableWidth = (constraints.maxWidth - hGap * (columns - 1)).coerceAtLeast(0)
        val colLeft = IntArray(columns + 1) { col ->
            (availableWidth.toFloat() * col / columns).roundToInt()
        }

        val placeables = measurables.mapIndexed { index, measurable ->
            val col = index % columns
            val itemWidth = (colLeft[col + 1] - colLeft[col]).coerceAtLeast(0)
            measurable.measure(Constraints.fixed(itemWidth, itemHeight))
        }

        val rows = (measurables.size + columns - 1) / columns
        val totalHeight = if (rows > 0) rows * itemHeight + (rows - 1) * vGap else 0

        layout(constraints.maxWidth, totalHeight) {
            placeables.forEachIndexed { index, placeable ->
                val row = index / columns
                val col = index % columns
                val x = colLeft[col] + col * hGap
                val y = row * (itemHeight + vGap)
                placeable.placeRelative(x, y)
            }
        }
    }
}

@Preview(name = "快捷录入键盘（浅色）")
@Composable
private fun QuickKeyboardPreview() {
    QuickKeyboardPreviewContent(darkTheme = false)
}

@Preview(name = "快捷录入键盘（深色）")
@Composable
private fun QuickKeyboardDarkPreview() {
    QuickKeyboardPreviewContent(darkTheme = true)
}

@Composable
private fun QuickKeyboardPreviewContent(darkTheme: Boolean) {
    val activeGroup = SetGroup(
        load = Load.Weighted(25.0, WeightUnit.KG, WeightBasis.TOTAL),
        sets = 2,
        reps = RepsSpec.Uniform(6),
    )
    FitLogTheme(darkTheme = darkTheme) {
        Surface(color = FitLogTokens.colors.paperBg) {
            Box(modifier = Modifier.padding(top = 16.dp)) {
                QuickKeyboard(
                    activeExercise = ExerciseEntry(
                        localId = "ex-1",
                        exerciseId = ExerciseId("cable_pushdown"),
                        canonicalName = "绳索下压",
                        groups = listOf(activeGroup),
                    ),
                    activeGroup = activeGroup,
                    activeLoadMode = LoadMode.TOTAL,
                    activeField = EntryField.WEIGHT,
                    fieldInputBuffer = "25",
                    isExercisePickerOpen = false,
                    suggestedExercises = listOf(
                        ExerciseDefinition(
                            id = ExerciseId("cable_pushdown"),
                            canonicalName = "绳索下压",
                            defaultBasis = WeightBasis.TOTAL,
                        ),
                    ),
                    onSetExercisePickerOpen = {},
                    onSelectExercise = {},
                    onOpenCustomExerciseDialog = {},
                    onSelectLoadMode = {},
                    onFocusField = {},
                    onAddSetGroup = {},
                    onInputDigit = {},
                    onInputDecimal = {},
                    onBackspace = {},
                    onClearField = {},
                    onStepField = {},
                    onFinish = {},
                )
            }
        }
    }
}
