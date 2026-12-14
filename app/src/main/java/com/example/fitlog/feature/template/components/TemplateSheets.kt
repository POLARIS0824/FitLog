package com.example.fitlog.feature.template.components

import android.content.res.Configuration
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.fitlog.R
import com.example.fitlog.core.model.ExerciseDefinition
import com.example.fitlog.core.model.ExerciseId
import com.example.fitlog.core.model.TrainingTemplate
import com.example.fitlog.core.model.TrainingTemplateId
import com.example.fitlog.core.model.WeightBasis
import com.example.fitlog.core.model.WeightMode
import com.example.fitlog.core.ui.components.FitLogCard
import com.example.fitlog.core.ui.components.FitLogDivider
import com.example.fitlog.core.ui.components.FitLogPill
import com.example.fitlog.core.ui.components.FitLogModalBottomSheet
import com.example.fitlog.core.ui.components.FitLogSheetLayout
import com.example.fitlog.core.ui.components.FitLogSheetPrimaryButton
import com.example.fitlog.core.ui.theme.FitLogTheme
import com.example.fitlog.core.ui.theme.FitLogTokens
import com.example.fitlog.feature.template.templateLabelRes
import kotlinx.coroutines.flow.distinctUntilChanged

private enum class SuggestionSlotMode {
    None,
    CompactDynamic,
    FixedBrowsable,
}

@Composable
fun TemplateNameSheet(
    title: String,
    initialName: String,
    confirmLabel: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
    suggestions: List<TrainingTemplate> = emptyList(),
    onQueryChange: (String) -> Unit = {},
    onSelectExisting: ((TrainingTemplateId) -> Unit)? = null,
    onDelete: (() -> Unit)? = null,
) {
    TemplateInputSheet(
        title = title,
        initialText = initialName,
        placeholder = stringResource(R.string.template_name_hint),
        confirmLabel = confirmLabel,
        slotMode = if (onSelectExisting != null) SuggestionSlotMode.CompactDynamic else SuggestionSlotMode.None,
        suggestions = if (onSelectExisting != null) suggestions else emptyList(),
        suggestionKey = { it.id.value },
        suggestionLabel = { it.name },
        suggestionBadge = { stringResource(R.string.focus_exercise_count, it.exerciseIds.size) },
        onQueryChange = onQueryChange,
        onSelectSuggestion = { onSelectExisting?.invoke(it.id) },
        onConfirm = onConfirm,
        onDismiss = onDismiss,
        secondaryAction = onDelete?.let { deleteAction ->
            { DeleteTemplateTextButton(onClick = deleteAction) }
        },
    )
}

@Composable
fun AddTemplateExerciseSheet(
    suggestions: List<ExerciseDefinition>,
    onQueryChange: (String) -> Unit,
    onSelectExisting: (ExerciseId) -> Unit,
    onCreateAndAdd: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    TemplateInputSheet(
        title = stringResource(R.string.template_add_exercise_sheet_title),
        initialText = "",
        placeholder = stringResource(R.string.template_exercise_search_hint),
        confirmLabel = stringResource(R.string.template_create_and_add_exercise),
        slotMode = SuggestionSlotMode.FixedBrowsable,
        suggestions = suggestions,
        suggestionKey = { it.id.value },
        suggestionLabel = { it.canonicalName },
        suggestionBadge = {
            stringResource(WeightMode.fromBasis(it.defaultBasis).templateLabelRes)
        },
        onQueryChange = onQueryChange,
        onSelectSuggestion = { onSelectExisting(it.id) },
        onConfirm = onCreateAndAdd,
        onDismiss = onDismiss,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun <T> TemplateInputSheet(
    title: String,
    initialText: String,
    placeholder: String,
    confirmLabel: String,
    slotMode: SuggestionSlotMode,
    suggestions: List<T>,
    suggestionKey: (T) -> Any,
    suggestionLabel: (T) -> String,
    suggestionBadge: @Composable (T) -> String?,
    onQueryChange: (String) -> Unit,
    onSelectSuggestion: (T) -> Unit,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
    secondaryAction: (@Composable ColumnScope.() -> Unit)? = null,
) {
    TemplateInputSheetContent(
        initialText = initialText,
        placeholder = placeholder,
        confirmLabel = confirmLabel,
        slotMode = slotMode,
        suggestions = suggestions,
        suggestionKey = suggestionKey,
        suggestionLabel = suggestionLabel,
        suggestionBadge = suggestionBadge,
        onQueryChange = onQueryChange,
        onSelectSuggestion = onSelectSuggestion,
        onConfirm = onConfirm,
        secondaryAction = secondaryAction,
    ) { footer, body ->
        FitLogModalBottomSheet(
            title = title,
            onDismissRequest = onDismiss,
            footer = footer,
            content = body,
        )
    }
}

@Composable
private fun <T> TemplateInputSheetContent(
    initialText: String,
    placeholder: String,
    confirmLabel: String,
    slotMode: SuggestionSlotMode,
    suggestions: List<T>,
    suggestionKey: (T) -> Any,
    suggestionLabel: (T) -> String,
    suggestionBadge: @Composable (T) -> String?,
    onQueryChange: (String) -> Unit,
    onSelectSuggestion: (T) -> Unit,
    onConfirm: (String) -> Unit,
    secondaryAction: (@Composable ColumnScope.() -> Unit)? = null,
    sheetWrapper: @Composable (
        footer: @Composable ColumnScope.() -> Unit,
        body: @Composable ColumnScope.() -> Unit,
    ) -> Unit,
) {
    val inputState = key(initialText) {
        rememberTextFieldState(initialText = initialText)
    }
    val canConfirm by remember(inputState) {
        derivedStateOf { inputState.text.toString().trim().isNotEmpty() }
    }
    val currentOnQueryChange by rememberUpdatedState(onQueryChange)
    LaunchedEffect(inputState) {
        snapshotFlow { inputState.text.toString() }
            .distinctUntilChanged()
            .collect { currentOnQueryChange(it) }
    }
    val currentOnConfirm by rememberUpdatedState(onConfirm)
    val submit = remember(inputState) {
        {
            val trimmed = inputState.text.toString().trim()
            if (trimmed.isNotEmpty()) {
                currentOnConfirm(trimmed)
            }
        }
    }

    sheetWrapper(
        {
            TemplateInputSheetFooter(
                confirmLabel = confirmLabel,
                canConfirm = canConfirm,
                onConfirm = submit,
                secondaryAction = secondaryAction,
            )
        },
        {
            TemplateInputSheetBody(
                state = inputState,
                placeholder = placeholder,
                slotMode = slotMode,
                hasQuery = canConfirm,
                suggestions = suggestions,
                suggestionKey = suggestionKey,
                suggestionLabel = suggestionLabel,
                suggestionBadge = suggestionBadge,
                onSelectSuggestion = onSelectSuggestion,
                onDone = submit,
            )
        },
    )
}

@Composable
private fun ColumnScope.TemplateInputSheetFooter(
    confirmLabel: String,
    canConfirm: Boolean,
    onConfirm: () -> Unit,
    secondaryAction: (@Composable ColumnScope.() -> Unit)?,
) {
    FitLogSheetPrimaryButton(
        text = confirmLabel,
        enabled = canConfirm,
        onClick = onConfirm,
    )
    secondaryAction?.invoke(this)
}

@Composable
private fun DeleteTemplateTextButton(onClick: () -> Unit) {
    TextButton(
        onClick = onClick,
        shape = ButtonDefaults.textShape,
        colors = ButtonDefaults.textButtonColors(
            contentColor = MaterialTheme.colorScheme.error,
        ),
        contentPadding = ButtonDefaults.contentPaddingFor(
            ButtonDefaults.ExtraSmallContainerHeight,
        ),
        modifier = Modifier
            .padding(top = 8.dp)
            .heightIn(min = ButtonDefaults.ExtraSmallContainerHeight),
    ) {
        Text(
            text = stringResource(R.string.template_delete_action),
            style = MaterialTheme.typography.labelLarge,
        )
    }
}

@Composable
private fun <T> TemplateInputSheetBody(
    state: TextFieldState,
    placeholder: String,
    slotMode: SuggestionSlotMode,
    hasQuery: Boolean,
    suggestions: List<T>,
    suggestionKey: (T) -> Any,
    suggestionLabel: (T) -> String,
    suggestionBadge: @Composable (T) -> String?,
    onSelectSuggestion: (T) -> Unit,
    onDone: () -> Unit,
) {
    val motion = MaterialTheme.motionScheme

    SheetInputCard(
        state = state,
        placeholder = placeholder,
        onDone = onDone,
    )

    when (slotMode) {
        SuggestionSlotMode.None -> Unit
        SuggestionSlotMode.CompactDynamic -> {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .animateContentSize(animationSpec = motion.defaultEffectsSpec()),
            ) {
                if (suggestions.isNotEmpty()) {
                    SuggestionListCard(
                        suggestions = suggestions,
                        suggestionKey = suggestionKey,
                        suggestionLabel = suggestionLabel,
                        suggestionBadge = suggestionBadge,
                        onSelectSuggestion = onSelectSuggestion,
                        modifier = Modifier
                            .padding(top = 12.dp)
                            .heightIn(max = 192.dp),
                    )
                }
            }
        }
        SuggestionSlotMode.FixedBrowsable -> {
            val lastSuggestions = remember { SuggestionListHolder<T>() }
            if (suggestions.isNotEmpty()) {
                lastSuggestions.items = suggestions
            }
            val displayedSuggestions = if (suggestions.isNotEmpty()) suggestions else lastSuggestions.items

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(240.dp)
                    .padding(top = 12.dp),
            ) {
                AnimatedContent(
                    targetState = suggestions.isNotEmpty(),
                    transitionSpec = {
                        fadeIn(motion.defaultEffectsSpec()) togetherWith fadeOut(motion.fastEffectsSpec())
                    },
                    label = "browsable_suggestions_state",
                ) { hasSuggestions ->
                    if (hasSuggestions) {
                        SuggestionListCard(
                            suggestions = displayedSuggestions,
                            suggestionKey = suggestionKey,
                            suggestionLabel = suggestionLabel,
                            suggestionBadge = suggestionBadge,
                            onSelectSuggestion = onSelectSuggestion,
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 16.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = stringResource(
                                    if (hasQuery) {
                                        R.string.template_exercise_no_match
                                    } else {
                                        R.string.template_exercise_all_added
                                    },
                                ),
                                style = MaterialTheme.typography.bodyMedium,
                                color = FitLogTokens.colors.inkMuted,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun <T> SuggestionListCard(
    suggestions: List<T>,
    suggestionKey: (T) -> Any,
    suggestionLabel: (T) -> String,
    suggestionBadge: @Composable (T) -> String?,
    onSelectSuggestion: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    FitLogCard(modifier = modifier) {
        LazyColumn(modifier = Modifier.fillMaxWidth()) {
            itemsIndexed(
                items = suggestions,
                key = { _, item -> suggestionKey(item) },
                contentType = { _, _ -> "suggestion" },
            ) { index, item ->
                if (index > 0) {
                    FitLogDivider()
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clickable(
                            role = Role.Button,
                        ) { onSelectSuggestion(item) }
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = suggestionLabel(item),
                        style = MaterialTheme.typography.bodyLarge,
                        color = FitLogTokens.colors.ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    suggestionBadge(item)?.let { badge ->
                        FitLogPill(text = badge)
                    }
                }
            }
        }
    }
}

private class SuggestionListHolder<T>(
    var items: List<T> = emptyList(),
)

@Composable
private fun SheetInputCard(
    state: TextFieldState,
    placeholder: String,
    onDone: () -> Unit,
) {
    val colors = FitLogTokens.colors

    FitLogCard(shape = MaterialTheme.shapes.medium) {
        BasicTextField(
            state = state,
            lineLimits = TextFieldLineLimits.SingleLine,
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = colors.ink),
            cursorBrush = SolidColor(colors.primary),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            onKeyboardAction = { performDefaultAction ->
                if (state.text.isNotBlank()) {
                    onDone()
                } else {
                    performDefaultAction()
                }
            },
            decorator = { innerTextField ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (state.text.isEmpty()) {
                        Text(
                            text = placeholder,
                            style = MaterialTheme.typography.bodyLarge,
                            color = colors.inkMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    innerTextField()
                }
            },
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun <T> TemplateInputSheetPreview(
    title: String,
    initialText: String,
    placeholder: String,
    confirmLabel: String,
    suggestions: List<T> = emptyList(),
    slotMode: SuggestionSlotMode = if (suggestions.isNotEmpty()) {
        SuggestionSlotMode.CompactDynamic
    } else {
        SuggestionSlotMode.None
    },
    suggestionKey: (T) -> Any = { it.hashCode() },
    suggestionLabel: (T) -> String = { "" },
    suggestionBadge: @Composable (T) -> String? = { null },
    secondaryAction: (@Composable ColumnScope.() -> Unit)? = null,
) {
    TemplateInputSheetContent(
        initialText = initialText,
        placeholder = placeholder,
        confirmLabel = confirmLabel,
        slotMode = slotMode,
        suggestions = suggestions,
        suggestionKey = suggestionKey,
        suggestionLabel = suggestionLabel,
        suggestionBadge = suggestionBadge,
        onQueryChange = {},
        onSelectSuggestion = {},
        onConfirm = {},
        secondaryAction = secondaryAction,
    ) { footer, body ->
        Surface(
            shape = BottomSheetDefaults.ExpandedShape,
            color = FitLogTokens.colors.paperBg,
        ) {
            FitLogSheetLayout(
                title = title,
                showDragHandle = true,
                footer = footer,
                content = body,
            )
        }
    }
}

private fun sampleTemplates(): List<TrainingTemplate> = listOf(
    TrainingTemplate(
        id = TrainingTemplateId("preset_chest_triceps"),
        name = "胸肌与三头",
        exerciseIds = List(4) { ExerciseId("chest_$it") },
    ),
    TrainingTemplate(
        id = TrainingTemplateId("preset_back_biceps"),
        name = "背部与二头",
        exerciseIds = List(4) { ExerciseId("back_$it") },
    ),
)

private fun sampleAvailableExercises(): List<ExerciseDefinition> = listOf(
    ExerciseDefinition(
        id = ExerciseId("barbell_incline_bench_press"),
        canonicalName = "杠铃上斜卧推",
        defaultBasis = WeightBasis.TOTAL,
    ),
    ExerciseDefinition(
        id = ExerciseId("dumbbell_bench_press"),
        canonicalName = "平板哑铃卧推",
        defaultBasis = WeightBasis.PER_SIDE,
    ),
    ExerciseDefinition(
        id = ExerciseId("bodyweight_pull_up"),
        canonicalName = "自重引体向上",
        defaultBasis = WeightBasis.BODYWEIGHT,
    ),
    ExerciseDefinition(
        id = ExerciseId("machine_row"),
        canonicalName = "器械划船",
        defaultBasis = WeightBasis.TOTAL,
    ),
)

@Preview(name = "TemplateNameSheet - 新建浅色", showBackground = true, widthDp = 390, locale = "zh-rCN")
@Composable
private fun TemplateNameSheetCreateLightPreview() {
    FitLogTheme {
        TemplateInputSheetPreview<TrainingTemplate>(
            title = stringResource(R.string.template_create_sheet_title),
            initialText = "",
            placeholder = stringResource(R.string.template_name_hint),
            confirmLabel = stringResource(R.string.template_create_action),
            slotMode = SuggestionSlotMode.FixedBrowsable,
        )
    }
}

@Preview(name = "TemplateNameSheet - 推荐展开浅色", showBackground = true, widthDp = 390, locale = "zh-rCN")
@Composable
private fun TemplateNameSheetSuggestLightPreview() {
    FitLogTheme {
        TemplateInputSheetPreview(
            title = stringResource(R.string.template_create_sheet_title),
            initialText = "胸",
            placeholder = stringResource(R.string.template_name_hint),
            confirmLabel = stringResource(R.string.template_create_action),
            suggestions = sampleTemplates().take(1),
            suggestionKey = { it.id.value },
            suggestionLabel = { it.name },
            suggestionBadge = { stringResource(R.string.focus_exercise_count, it.exerciseIds.size) },
        )
    }
}

@Preview(name = "TemplateNameSheet - 编辑浅色", showBackground = true, widthDp = 390, locale = "zh-rCN")
@Composable
private fun TemplateNameSheetEditLightPreview() {
    FitLogTheme {
        TemplateInputSheetPreview<TrainingTemplate>(
            title = stringResource(R.string.template_rename_sheet_title),
            initialText = "胸肌与三头",
            placeholder = stringResource(R.string.template_name_hint),
            confirmLabel = stringResource(R.string.common_save),
            secondaryAction = { DeleteTemplateTextButton(onClick = {}) },
        )
    }
}

@Preview(
    name = "TemplateNameSheet - 编辑深色",
    showBackground = true,
    widthDp = 390,
    locale = "zh-rCN",
    uiMode = Configuration.UI_MODE_NIGHT_YES,
)
@Composable
private fun TemplateNameSheetEditDarkPreview() {
    FitLogTheme(darkTheme = true) {
        TemplateInputSheetPreview<TrainingTemplate>(
            title = stringResource(R.string.template_rename_sheet_title),
            initialText = "胸肌与三头",
            placeholder = stringResource(R.string.template_name_hint),
            confirmLabel = stringResource(R.string.common_save),
            secondaryAction = { DeleteTemplateTextButton(onClick = {}) },
        )
    }
}

@Preview(
    name = "AddTemplateExerciseSheet - 默认浅色",
    showBackground = true,
    widthDp = 390,
    locale = "zh-rCN",
)
@Composable
private fun AddTemplateExerciseSheetDefaultLightPreview() {
    FitLogTheme {
        TemplateInputSheetPreview<ExerciseDefinition>(
            title = stringResource(R.string.template_add_exercise_sheet_title),
            initialText = "",
            placeholder = stringResource(R.string.template_exercise_search_hint),
            confirmLabel = stringResource(R.string.template_create_and_add_exercise),
            slotMode = SuggestionSlotMode.FixedBrowsable,
        )
    }
}

@Preview(
    name = "AddTemplateExerciseSheet - 搜索推荐浅色",
    showBackground = true,
    widthDp = 390,
    locale = "zh-rCN",
)
@Composable
private fun AddTemplateExerciseSheetSuggestLightPreview() {
    FitLogTheme {
        TemplateInputSheetPreview(
            title = stringResource(R.string.template_add_exercise_sheet_title),
            initialText = "卧推",
            placeholder = stringResource(R.string.template_exercise_search_hint),
            confirmLabel = stringResource(R.string.template_create_and_add_exercise),
            suggestions = sampleAvailableExercises().take(2),
            suggestionKey = { it.id.value },
            suggestionLabel = { it.canonicalName },
            suggestionBadge = {
                stringResource(WeightMode.fromBasis(it.defaultBasis).templateLabelRes)
            },
        )
    }
}

@Preview(
    name = "AddTemplateExerciseSheet - 搜索推荐深色",
    showBackground = true,
    widthDp = 390,
    locale = "zh-rCN",
    uiMode = Configuration.UI_MODE_NIGHT_YES,
)
@Composable
private fun AddTemplateExerciseSheetSuggestDarkPreview() {
    FitLogTheme(darkTheme = true) {
        TemplateInputSheetPreview(
            title = stringResource(R.string.template_add_exercise_sheet_title),
            initialText = "卧推",
            placeholder = stringResource(R.string.template_exercise_search_hint),
            confirmLabel = stringResource(R.string.template_create_and_add_exercise),
            suggestions = sampleAvailableExercises().take(2),
            suggestionKey = { it.id.value },
            suggestionLabel = { it.canonicalName },
            suggestionBadge = {
                stringResource(WeightMode.fromBasis(it.defaultBasis).templateLabelRes)
            },
        )
    }
}
