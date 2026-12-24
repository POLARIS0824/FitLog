package com.example.fitlog.feature.template.components

import android.content.res.Configuration
import androidx.compose.animation.AnimatedContent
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
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.fitlog.R
import com.example.fitlog.core.model.ExerciseDefinition
import com.example.fitlog.core.model.ExerciseId
import com.example.fitlog.core.model.ExerciseNameConstraints
import com.example.fitlog.core.model.TemplateNameConstraints
import com.example.fitlog.core.model.TrainingTemplate
import com.example.fitlog.core.model.TrainingTemplateId
import com.example.fitlog.core.model.WeightBasis
import com.example.fitlog.core.model.WeightMode
import com.example.fitlog.core.model.normalizeDisplayName
import com.example.fitlog.core.ui.components.FitLogCard
import com.example.fitlog.core.ui.components.FitLogDivider
import com.example.fitlog.core.ui.components.FitLogInputHelperRow
import com.example.fitlog.core.ui.components.FitLogModalBottomSheet
import com.example.fitlog.core.ui.components.FitLogPill
import com.example.fitlog.core.ui.components.FitLogSheetLayout
import com.example.fitlog.core.ui.components.FitLogSheetPrimaryButton
import com.example.fitlog.core.ui.components.FitLogSheetSecondaryButton
import com.example.fitlog.core.ui.components.FitLogTextField
import com.example.fitlog.core.ui.theme.FitLogMotion
import com.example.fitlog.core.ui.theme.FitLogTheme
import com.example.fitlog.core.ui.theme.FitLogTokens
import com.example.fitlog.feature.template.templateLabelRes
import kotlinx.coroutines.flow.distinctUntilChanged

@Composable
fun AddTemplateSheet(
    suggestions: List<TrainingTemplate>,
    onQueryChange: (String) -> Unit,
    onSelectPreset: (TrainingTemplateId) -> Unit,
    onCreateCustom: (String) -> Unit,
    onDismiss: () -> Unit,
    maxLength: Int = TemplateNameConstraints.MAX_LENGTH,
    errorMessage: String? = null,
    isSubmitting: Boolean = false,
) {
    TemplateInputSheet(
        title = stringResource(R.string.template_create_sheet_title),
        initialText = "",
        placeholder = stringResource(R.string.template_search_hint),
        confirmLabel = stringResource(R.string.template_create_action),
        maxLength = maxLength,
        errorMessage = errorMessage,
        isSubmitting = isSubmitting,
        browsableSuggestions = true,
        emptySuggestionsText = stringResource(R.string.template_preset_all_added),
        noMatchSuggestionsText = stringResource(R.string.template_preset_no_match),
        suggestions = suggestions,
        suggestionKey = { it.id.value },
        suggestionLabel = { it.name },
        suggestionBadge = { stringResource(R.string.focus_exercise_count, it.exerciseIds.size) },
        onQueryChange = onQueryChange,
        onSelectSuggestion = { onSelectPreset(it.id) },
        onConfirm = onCreateCustom,
        onDismiss = onDismiss,
    )
}

@Composable
fun TemplateNameSheet(
    title: String,
    initialName: String,
    confirmLabel: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
    maxLength: Int = TemplateNameConstraints.MAX_LENGTH,
    errorMessage: String? = null,
    isSubmitting: Boolean = false,
    onQueryChange: (String) -> Unit = {},
    onDelete: (() -> Unit)? = null,
    canDelete: Boolean = true,
    deleteDisabledHint: String? = null,
) {
    TemplateInputSheet(
        title = title,
        initialText = initialName,
        placeholder = stringResource(R.string.template_name_hint),
        confirmLabel = confirmLabel,
        maxLength = maxLength,
        errorMessage = errorMessage,
        isSubmitting = isSubmitting,
        browsableSuggestions = false,
        suggestions = emptyList<TrainingTemplate>(),
        suggestionKey = { it.id.value },
        suggestionLabel = { it.name },
        suggestionBadge = { null },
        onQueryChange = onQueryChange,
        onSelectSuggestion = {},
        onConfirm = onConfirm,
        onDismiss = onDismiss,
        secondaryAction = onDelete?.let { deleteAction ->
            {
                FitLogSheetSecondaryButton(
                    text = stringResource(R.string.template_delete_action),
                    onClick = { if (!isSubmitting) deleteAction() },
                    enabled = canDelete,
                    isDestructive = true,
                    disabledHint = if (!canDelete) deleteDisabledHint else null,
                )
            }
        },
    )
}

@Composable
fun ExerciseNameSheet(
    title: String,
    initialName: String,
    confirmLabel: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
    maxLength: Int = ExerciseNameConstraints.MAX_LENGTH,
    errorMessage: String? = null,
    isSubmitting: Boolean = false,
    onQueryChange: (String) -> Unit = {},
) {
    TemplateInputSheet(
        title = title,
        initialText = initialName,
        placeholder = stringResource(R.string.exercise_library_name_hint),
        confirmLabel = confirmLabel,
        maxLength = maxLength,
        errorMessage = errorMessage,
        isSubmitting = isSubmitting,
        browsableSuggestions = false,
        suggestions = emptyList<ExerciseDefinition>(),
        suggestionKey = { it.id.value },
        suggestionLabel = { it.canonicalName },
        suggestionBadge = { null },
        onQueryChange = onQueryChange,
        onSelectSuggestion = {},
        onConfirm = onConfirm,
        onDismiss = onDismiss,
    )
}

@Composable
fun AddTemplateExerciseSheet(
    suggestions: List<ExerciseDefinition>,
    onQueryChange: (String) -> Unit,
    onSelectExisting: (ExerciseId) -> Unit,
    onCreateAndAdd: (String) -> Unit,
    onDismiss: () -> Unit,
    maxLength: Int = ExerciseNameConstraints.MAX_LENGTH,
    errorMessage: String? = null,
    isSubmitting: Boolean = false,
) {
    TemplateInputSheet(
        title = stringResource(R.string.template_add_exercise_sheet_title),
        initialText = "",
        placeholder = stringResource(R.string.template_exercise_search_hint),
        confirmLabel = stringResource(R.string.template_create_and_add_exercise),
        maxLength = maxLength,
        errorMessage = errorMessage,
        isSubmitting = isSubmitting,
        browsableSuggestions = true,
        emptySuggestionsText = stringResource(R.string.template_exercise_all_added),
        noMatchSuggestionsText = stringResource(R.string.template_exercise_no_match),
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
    maxLength: Int,
    errorMessage: String?,
    isSubmitting: Boolean,
    browsableSuggestions: Boolean,
    suggestions: List<T>,
    suggestionKey: (T) -> Any,
    suggestionLabel: (T) -> String,
    suggestionBadge: @Composable (T) -> String?,
    onQueryChange: (String) -> Unit,
    onSelectSuggestion: (T) -> Unit,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
    emptySuggestionsText: String = "",
    noMatchSuggestionsText: String = "",
    secondaryAction: (@Composable ColumnScope.() -> Unit)? = null,
) {
    TemplateInputSheetContent(
        initialText = initialText,
        placeholder = placeholder,
        confirmLabel = confirmLabel,
        maxLength = maxLength,
        errorMessage = errorMessage,
        isSubmitting = isSubmitting,
        browsableSuggestions = browsableSuggestions,
        emptySuggestionsText = emptySuggestionsText,
        noMatchSuggestionsText = noMatchSuggestionsText,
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
    maxLength: Int,
    errorMessage: String?,
    isSubmitting: Boolean,
    browsableSuggestions: Boolean,
    suggestions: List<T>,
    suggestionKey: (T) -> Any,
    suggestionLabel: (T) -> String,
    suggestionBadge: @Composable (T) -> String?,
    onQueryChange: (String) -> Unit,
    onSelectSuggestion: (T) -> Unit,
    onConfirm: (String) -> Unit,
    emptySuggestionsText: String = "",
    noMatchSuggestionsText: String = "",
    secondaryAction: (@Composable ColumnScope.() -> Unit)? = null,
    sheetWrapper: @Composable (
        footer: @Composable ColumnScope.() -> Unit,
        body: @Composable ColumnScope.() -> Unit,
    ) -> Unit,
) {
    val inputState = key(initialText) {
        rememberTextFieldState(initialText = initialText)
    }
    val normalizedLength by remember(inputState) {
        derivedStateOf { normalizeDisplayName(inputState.text.toString()).length }
    }
    val hasQuery by remember(inputState) {
        derivedStateOf { normalizedLength > 0 }
    }
    val canConfirm by remember(inputState, maxLength) {
        derivedStateOf { normalizedLength in 1..maxLength }
    }
    val currentOnQueryChange by rememberUpdatedState(onQueryChange)
    LaunchedEffect(inputState) {
        snapshotFlow { inputState.text.toString() }
            .distinctUntilChanged()
            .collect { currentOnQueryChange(it) }
    }
    val currentOnConfirm by rememberUpdatedState(onConfirm)
    val currentCanConfirm by rememberUpdatedState(canConfirm)
    val currentIsSubmitting by rememberUpdatedState(isSubmitting)
    val submit = remember(inputState) {
        {
            if (currentCanConfirm && !currentIsSubmitting) {
                currentOnConfirm(inputState.text.toString())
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
                maxLength = maxLength,
                normalizedLength = normalizedLength,
                errorMessage = errorMessage,
                canConfirm = canConfirm,
                browsableSuggestions = browsableSuggestions,
                emptySuggestionsText = emptySuggestionsText,
                noMatchSuggestionsText = noMatchSuggestionsText,
                hasQuery = hasQuery,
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
private fun <T> TemplateInputSheetBody(
    state: TextFieldState,
    placeholder: String,
    maxLength: Int,
    normalizedLength: Int,
    errorMessage: String?,
    canConfirm: Boolean,
    browsableSuggestions: Boolean,
    emptySuggestionsText: String,
    noMatchSuggestionsText: String,
    hasQuery: Boolean,
    suggestions: List<T>,
    suggestionKey: (T) -> Any,
    suggestionLabel: (T) -> String,
    suggestionBadge: @Composable (T) -> String?,
    onSelectSuggestion: (T) -> Unit,
    onDone: () -> Unit,
) {
    val enterSpec = FitLogMotion.t2EnterSpec<Float>()
    val exitSpec = FitLogMotion.t2ExitSpec<Float>()

    FitLogTextField(
        state = state,
        placeholder = placeholder,
        onDone = if (canConfirm) onDone else null,
    )

    FitLogInputHelperRow(
        normalizedLength = normalizedLength,
        maxLength = maxLength,
        errorMessage = errorMessage,
    )

    if (browsableSuggestions) {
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
                    fadeIn(enterSpec) togetherWith fadeOut(exitSpec)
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
                            text = if (hasQuery) noMatchSuggestionsText else emptySuggestionsText,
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun <T> TemplateInputSheetPreview(
    title: String,
    initialText: String,
    placeholder: String,
    confirmLabel: String,
    maxLength: Int = TemplateNameConstraints.MAX_LENGTH,
    errorMessage: String? = null,
    isSubmitting: Boolean = false,
    suggestions: List<T> = emptyList(),
    browsableSuggestions: Boolean = suggestions.isNotEmpty(),
    emptySuggestionsText: String = "",
    noMatchSuggestionsText: String = "",
    suggestionKey: (T) -> Any = { it.hashCode() },
    suggestionLabel: (T) -> String = { "" },
    suggestionBadge: @Composable (T) -> String? = { null },
    secondaryAction: (@Composable ColumnScope.() -> Unit)? = null,
) {
    TemplateInputSheetContent(
        initialText = initialText,
        placeholder = placeholder,
        confirmLabel = confirmLabel,
        maxLength = maxLength,
        errorMessage = errorMessage,
        isSubmitting = isSubmitting,
        browsableSuggestions = browsableSuggestions,
        emptySuggestionsText = emptySuggestionsText,
        noMatchSuggestionsText = noMatchSuggestionsText,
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
            maxLength = TemplateNameConstraints.MAX_LENGTH,
            browsableSuggestions = true,
            emptySuggestionsText = stringResource(R.string.template_preset_all_added),
            noMatchSuggestionsText = stringResource(R.string.template_preset_no_match),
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
            maxLength = TemplateNameConstraints.MAX_LENGTH,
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
            maxLength = TemplateNameConstraints.MAX_LENGTH,
            secondaryAction = {
                FitLogSheetSecondaryButton(
                    text = stringResource(R.string.template_delete_action),
                    onClick = {},
                    isDestructive = true,
                )
            },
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
            maxLength = TemplateNameConstraints.MAX_LENGTH,
            secondaryAction = {
                FitLogSheetSecondaryButton(
                    text = stringResource(R.string.template_delete_action),
                    onClick = {},
                    isDestructive = true,
                )
            },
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
            maxLength = ExerciseNameConstraints.MAX_LENGTH,
            browsableSuggestions = true,
            emptySuggestionsText = stringResource(R.string.template_exercise_all_added),
            noMatchSuggestionsText = stringResource(R.string.template_exercise_no_match),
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
            maxLength = ExerciseNameConstraints.MAX_LENGTH,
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
            maxLength = ExerciseNameConstraints.MAX_LENGTH,
            suggestions = sampleAvailableExercises().take(2),
            suggestionKey = { it.id.value },
            suggestionLabel = { it.canonicalName },
            suggestionBadge = {
                stringResource(WeightMode.fromBasis(it.defaultBasis).templateLabelRes)
            },
        )
    }
}
