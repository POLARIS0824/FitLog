package com.example.fitlog.feature.template.components

import android.content.res.Configuration
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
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
import com.example.fitlog.core.model.MuscleGroup
import com.example.fitlog.core.model.WeightBasis
import com.example.fitlog.core.model.WeightMode
import com.example.fitlog.core.model.normalizeDisplayName
import com.example.fitlog.core.model.normalizeLookupKey
import com.example.fitlog.core.ui.components.FitLogBackButton
import com.example.fitlog.core.ui.components.FitLogCard
import com.example.fitlog.core.ui.components.FitLogDivider
import com.example.fitlog.core.ui.components.FitLogErrorBanner
import com.example.fitlog.core.ui.components.FitLogInlineTextField
import com.example.fitlog.core.ui.components.FitLogInputHelperRow
import com.example.fitlog.core.ui.components.FitLogMultiPageModalBottomSheet
import com.example.fitlog.core.ui.components.FitLogPill
import com.example.fitlog.core.ui.components.FitLogSearchField
import com.example.fitlog.core.ui.components.FitLogSegmentedControl
import com.example.fitlog.core.ui.components.FitLogSheetDragHandle
import com.example.fitlog.core.ui.components.FitLogSheetLayout
import com.example.fitlog.core.ui.components.FitLogSheetOptionRow
import com.example.fitlog.core.ui.components.FitLogSheetPageTransition
import com.example.fitlog.core.ui.components.FitLogSheetPrimaryButton
import com.example.fitlog.core.ui.theme.FitLogMotion
import com.example.fitlog.core.ui.theme.FitLogTheme
import com.example.fitlog.core.ui.theme.FitLogTokens
import com.example.fitlog.core.vault.CatalogSearchMatcher
import com.example.fitlog.feature.template.shortLabelRes
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExerciseDetailSheet(
    exercise: ExerciseDefinition,
    otherExercises: List<ExerciseDefinition>,
    isPreset: Boolean,
    protectedPresetName: String?,
    isReferenced: Boolean,
    isSubmitting: Boolean,
    errorMessage: String?,
    onPromoteAlias: (String) -> Unit,
    onChangeBasis: (WeightMode) -> Unit,
    onChangePrimaryMuscle: (MuscleGroup?) -> Unit = {},
    onAddAlias: (String) -> Unit,
    onRemoveAlias: (String) -> Unit,
    onMergeInto: (ExerciseId) -> Unit,
    onRequestDelete: () -> Unit,
    onClearError: () -> Unit,
    onDismiss: () -> Unit,
) {
    var isMergeSubpage by remember(exercise.id) { mutableStateOf(false) }
    val showMergeSubpage = isMergeSubpage && !isPreset

    BackHandler(enabled = showMergeSubpage) {
        isMergeSubpage = false
    }

    FitLogMultiPageModalBottomSheet(
        currentPage = showMergeSubpage,
        isForwardTransition = { from, to -> !from && to },
        onDismissRequest = onDismiss,
    ) { mergePage ->
        ExerciseDetailSheetPage(
            isMergeSubpage = mergePage,
            exercise = exercise,
            otherExercises = otherExercises,
            isPreset = isPreset,
            protectedPresetName = protectedPresetName,
            isReferenced = isReferenced,
            isSubmitting = isSubmitting,
            errorMessage = errorMessage,
            onEnterMergeSubpage = { isMergeSubpage = true },
            onExitMergeSubpage = { isMergeSubpage = false },
            onPromoteAlias = onPromoteAlias,
            onChangeBasis = onChangeBasis,
            onChangePrimaryMuscle = onChangePrimaryMuscle,
            onAddAlias = onAddAlias,
            onRemoveAlias = onRemoveAlias,
            onMergeInto = onMergeInto,
            onRequestDelete = onRequestDelete,
            onClearError = onClearError,
        )
    }
}

@Composable
private fun ExerciseDetailSheetPage(
    isMergeSubpage: Boolean,
    exercise: ExerciseDefinition,
    otherExercises: List<ExerciseDefinition>,
    isPreset: Boolean,
    protectedPresetName: String?,
    isReferenced: Boolean,
    isSubmitting: Boolean,
    errorMessage: String?,
    onEnterMergeSubpage: () -> Unit,
    onExitMergeSubpage: () -> Unit,
    onPromoteAlias: (String) -> Unit,
    onChangeBasis: (WeightMode) -> Unit,
    onChangePrimaryMuscle: (MuscleGroup?) -> Unit,
    onAddAlias: (String) -> Unit,
    onRemoveAlias: (String) -> Unit,
    onMergeInto: (ExerciseId) -> Unit,
    onRequestDelete: () -> Unit,
    onClearError: () -> Unit,
) {
    val colors = FitLogTokens.colors
    val aliasState = key(exercise.id) {
        rememberTextFieldState(initialText = "")
    }
    val normalizedAliasLength by remember(aliasState) {
        derivedStateOf { normalizeDisplayName(aliasState.text.toString()).length }
    }
    val canAddAlias by remember(aliasState) {
        derivedStateOf { normalizedAliasLength in 1..ExerciseNameConstraints.MAX_LENGTH }
    }
    val currentOnClearError by rememberUpdatedState(onClearError)
    LaunchedEffect(aliasState) {
        snapshotFlow { aliasState.text.toString() }
            .distinctUntilChanged()
            .drop(1)
            .collect { currentOnClearError() }
    }
    LaunchedEffect(exercise.aliases) {
        if (aliasState.text.isNotEmpty()) {
            aliasState.clearText()
        }
    }

    var isMuscleExpanded by remember(exercise.id) { mutableStateOf(false) }
    var mergeSearchQuery by remember(exercise.id, isMergeSubpage) { mutableStateOf("") }
    var selectedMergeTargetId by remember(exercise.id, isMergeSubpage) { mutableStateOf<ExerciseId?>(null) }
    val filteredMergeTargets = remember(otherExercises, mergeSearchQuery) {
        if (mergeSearchQuery.isBlank()) {
            otherExercises
        } else {
            CatalogSearchMatcher.searchExercises(otherExercises, mergeSearchQuery)
        }
    }
    val selectedMergeTarget = otherExercises.firstOrNull { it.id == selectedMergeTargetId }
    val protectedKey = remember(protectedPresetName) {
        protectedPresetName?.let(::normalizeLookupKey)
    }
    val canDelete = !isPreset && !isReferenced
    val deleteDisabledHint = when {
        isPreset -> stringResource(R.string.exercise_detail_delete_preset_hint)
        isReferenced -> stringResource(R.string.exercise_detail_delete_in_use_hint)
        else -> null
    }

    if (isMergeSubpage) {
        FitLogSheetLayout(
            title = stringResource(R.string.exercise_detail_merge_subpage_title),
            showDragHandle = false,
            includeInsets = false,
            headerLeading = {
                FitLogBackButton(onClick = onExitMergeSubpage)
            },
            footer = {
                FitLogSheetPrimaryButton(
                    text = if (selectedMergeTarget != null) {
                        stringResource(
                            R.string.exercise_detail_merge_confirm,
                            selectedMergeTarget.canonicalName,
                        )
                    } else {
                        stringResource(R.string.exercise_detail_merge_pick_target)
                    },
                    enabled = selectedMergeTarget != null,
                    onClick = {
                        if (isSubmitting) return@FitLogSheetPrimaryButton
                        val target = selectedMergeTarget ?: return@FitLogSheetPrimaryButton
                        onMergeInto(target.id)
                    },
                )
            },
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = stringResource(R.string.exercise_detail_merge_hint, exercise.canonicalName),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.inkMuted,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
                FitLogSearchField(
                    query = mergeSearchQuery,
                    onQueryChange = { mergeSearchQuery = it },
                    placeholder = stringResource(R.string.exercise_detail_merge_search_hint),
                )
                FitLogCard {
                    if (filteredMergeTargets.isEmpty()) {
                        Text(
                            text = stringResource(R.string.exercise_library_empty),
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.inkMuted,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 20.dp),
                        )
                    } else {
                        Column(modifier = Modifier.selectableGroup()) {
                            filteredMergeTargets.forEachIndexed { index, target ->
                                if (index > 0) {
                                    FitLogDivider()
                                }
                                FitLogSheetOptionRow(
                                    label = target.canonicalName,
                                    selected = target.id == selectedMergeTargetId,
                                    onClick = { selectedMergeTargetId = target.id },
                                )
                            }
                        }
                    }
                }
            }
        }
        return
    }

    FitLogSheetLayout(
        title = exercise.canonicalName,
        showDragHandle = false,
        includeInsets = false,
        headerAction = {
            FitLogPill(
                text = stringResource(
                    if (isPreset) {
                        R.string.exercise_detail_preset_badge
                    } else {
                        R.string.exercise_library_custom_badge
                    },
                ),
            )
        },
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (errorMessage != null) {
                FitLogErrorBanner(message = errorMessage)
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                FitLogCard {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 50.dp)
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = stringResource(R.string.exercise_detail_display_name_label),
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.inkSub,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = exercise.canonicalName,
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.ink,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.End,
                                modifier = Modifier.weight(1f),
                            )
                        }
                        FitLogDivider()
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 50.dp)
                                .padding(horizontal = 16.dp, vertical = 9.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = stringResource(R.string.exercise_detail_basis_label),
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.inkSub,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            FitLogSegmentedControl(
                                items = WeightMode.entries,
                                selectedItem = WeightMode.fromBasis(exercise.defaultBasis),
                                onSelectItem = { mode ->
                                    if (!isSubmitting) {
                                        onChangeBasis(mode)
                                    }
                                },
                                label = { stringResource(it.shortLabelRes) },
                                height = 32.dp,
                                containerColor = colors.keyMuted,
                                modifier = Modifier.width(174.dp),
                            )
                        }
                        FitLogDivider()
                        val currentMuscleText = exercise.primaryMuscle?.let {
                            stringResource(muscleGroupLabelRes(it))
                        } ?: stringResource(R.string.exercise_detail_muscle_unset)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 50.dp)
                                .then(
                                    if (!isPreset) {
                                        Modifier.clickable(
                                            role = Role.Button,
                                            onClick = { isMuscleExpanded = !isMuscleExpanded },
                                        )
                                    } else {
                                        Modifier
                                    },
                                )
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = stringResource(R.string.exercise_detail_muscle_label),
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.inkSub,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = currentMuscleText,
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (exercise.primaryMuscle != null) colors.ink else colors.inkMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (!isPreset) {
                                Icon(
                                    painter = painterResource(R.drawable.keyboard_arrow_down_24px),
                                    contentDescription = null,
                                    tint = colors.inkMuted,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                        if (!isPreset) {
                            AnimatedVisibility(
                                visible = isMuscleExpanded,
                                enter = fadeIn(FitLogMotion.t2EnterSpec()) + expandVertically(FitLogMotion.t2SizeSpec()),
                                exit = fadeOut(FitLogMotion.t2ExitSpec()) + shrinkVertically(FitLogMotion.t2SizeSpec()),
                            ) {
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    FitLogDivider()
                                    FlowRow(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 12.dp),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        MuscleChipOption(
                                            label = stringResource(R.string.exercise_detail_muscle_unset),
                                            selected = exercise.primaryMuscle == null,
                                            onClick = {
                                                if (!isSubmitting) {
                                                    onChangePrimaryMuscle(null)
                                                    isMuscleExpanded = false
                                                }
                                            },
                                        )
                                        MuscleGroup.entries.forEach { group ->
                                            MuscleChipOption(
                                                label = stringResource(muscleGroupLabelRes(group)),
                                                selected = exercise.primaryMuscle == group,
                                                onClick = {
                                                    if (!isSubmitting) {
                                                        onChangePrimaryMuscle(group)
                                                        isMuscleExpanded = false
                                                    }
                                                },
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                SheetGroupFooter(text = stringResource(R.string.exercise_detail_basis_footer))
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SheetSectionLabel(text = stringResource(R.string.exercise_detail_aliases_label))
                FitLogCard {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        if (exercise.aliases.isNotEmpty()) {
                            FlowRow(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                exercise.aliases.forEach { alias ->
                                    val isProtected = protectedKey != null &&
                                        normalizeLookupKey(alias) == protectedKey
                                    AliasPill(
                                        alias = alias,
                                        isProtected = isProtected,
                                        onPromote = { if (!isSubmitting) onPromoteAlias(alias) },
                                        onRemove = { if (!isSubmitting) onRemoveAlias(alias) },
                                    )
                                }
                            }
                            FitLogDivider()
                        }
                        val submitAlias = {
                            if (!isSubmitting) {
                                val text = aliasState.text.toString()
                                onAddAlias(text)
                            }
                        }
                        FitLogInlineTextField(
                            state = aliasState,
                            placeholder = stringResource(R.string.exercise_detail_alias_hint),
                            onDone = if (canAddAlias) submitAlias else null,
                            trailing = {
                                IconButton(
                                    onClick = submitAlias,
                                    enabled = canAddAlias,
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.add_24px),
                                        contentDescription = stringResource(R.string.exercise_detail_add_alias_action),
                                        tint = if (canAddAlias) {
                                            MaterialTheme.colorScheme.onPrimaryContainer
                                        } else {
                                            colors.inkMuted.copy(alpha = 0.45f)
                                        },
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            },
                        )
                    }
                }
                FitLogInputHelperRow(
                    normalizedLength = normalizedAliasLength,
                    maxLength = ExerciseNameConstraints.MAX_LENGTH,
                    errorMessage = null,
                )
                SheetGroupFooter(text = stringResource(R.string.exercise_detail_aliases_footer))
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                FitLogCard {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        if (!isPreset && otherExercises.isNotEmpty()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 50.dp)
                                    .clickable(
                                        role = Role.Button,
                                        onClick = {
                                            if (!isSubmitting) {
                                                onEnterMergeSubpage()
                                            }
                                        },
                                    )
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = stringResource(R.string.exercise_detail_merge_action),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.ink,
                                    modifier = Modifier.weight(1f),
                                )
                                Icon(
                                    painter = painterResource(R.drawable.chevron_right_24px),
                                    contentDescription = null,
                                    tint = colors.inkMuted,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                            FitLogDivider()
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 50.dp)
                                .clickable(
                                    enabled = canDelete,
                                    role = Role.Button,
                                    onClick = { if (!isSubmitting) onRequestDelete() },
                                )
                                .alpha(if (canDelete) 1f else 0.42f)
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = stringResource(R.string.exercise_detail_delete_action),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                }
                if (deleteDisabledHint != null) {
                    SheetGroupFooter(text = deleteDisabledHint)
                }
            }
        }
    }
}

@Composable
private fun MuscleChipOption(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val colors = FitLogTokens.colors
    val scheme = MaterialTheme.colorScheme
    Text(
        text = label,
        style = MaterialTheme.typography.labelMedium,
        color = if (selected) scheme.onPrimaryContainer else colors.inkSub,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier
            .clip(CircleShape)
            .background(if (selected) colors.primarySoft else colors.stone)
            .clickable(role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
    )
}

@Composable
private fun AliasPill(
    alias: String,
    isProtected: Boolean,
    onPromote: () -> Unit,
    onRemove: () -> Unit,
) {
    val colors = FitLogTokens.colors

    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(colors.stone)
            .clickable(
                role = Role.Button,
                onClickLabel = stringResource(R.string.exercise_detail_cd_promote_alias, alias),
                onClick = onPromote,
            )
            .padding(start = 11.dp, end = if (isProtected) 10.dp else 6.dp, top = 5.dp, bottom = 5.dp),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = alias,
            style = MaterialTheme.typography.labelMedium,
            color = colors.ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
        )
        if (isProtected) {
            Text(
                text = stringResource(R.string.exercise_detail_preset_badge),
                style = MaterialTheme.typography.labelSmall,
                color = colors.inkMuted,
            )
        } else {
            Icon(
                painter = painterResource(R.drawable.close_24px),
                contentDescription = stringResource(R.string.exercise_detail_cd_remove_alias, alias),
                tint = colors.inkMuted,
                modifier = Modifier
                    .size(18.dp)
                    .clip(CircleShape)
                    .clickable(
                        role = Role.Button,
                        onClick = onRemove,
                    )
                    .padding(2.dp),
            )
        }
    }
}

@Composable
internal fun SheetSectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = FitLogTokens.colors.inkSub,
        modifier = Modifier.padding(horizontal = 4.dp),
    )
}

@Composable
internal fun SheetGroupFooter(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = FitLogTokens.colors.inkMuted,
        modifier = Modifier.padding(horizontal = 4.dp),
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ExerciseDetailSheetPreviewContent(
    exercise: ExerciseDefinition,
    otherExercises: List<ExerciseDefinition>,
    isPreset: Boolean = false,
    protectedPresetName: String? = null,
    isReferenced: Boolean = false,
    initialMergeSubpage: Boolean = false,
) {
    Surface(
        color = FitLogTokens.colors.paperBg,
        shape = BottomSheetDefaults.ExpandedShape,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            FitLogSheetDragHandle()
            FitLogSheetPageTransition(
                currentPage = initialMergeSubpage,
                isForwardTransition = { from, to -> !from && to },
            ) { mergePage ->
                ExerciseDetailSheetPage(
                    isMergeSubpage = mergePage,
                    exercise = exercise,
                    otherExercises = otherExercises,
                    isPreset = isPreset,
                    protectedPresetName = protectedPresetName,
                    isReferenced = isReferenced,
                    isSubmitting = false,
                    errorMessage = null,
                    onEnterMergeSubpage = {},
                    onExitMergeSubpage = {},
                    onPromoteAlias = {},
                    onChangeBasis = {},
                    onChangePrimaryMuscle = {},
                    onAddAlias = {},
                    onRemoveAlias = {},
                    onMergeInto = {},
                    onRequestDelete = {},
                    onClearError = {},
                )
            }
        }
    }
}

@Preview(name = "动作详情 - 预设动作", showBackground = true, widthDp = 390, locale = "zh-rCN")
@Composable
private fun ExerciseDetailPresetPreview() {
    FitLogTheme {
        ExerciseDetailSheetPreviewContent(
            exercise = ExerciseDefinition(
                id = ExerciseId("barbell_bench_press"),
                canonicalName = "平板杠铃卧推",
                aliases = listOf("杠铃卧推", "卧推", "平推"),
                defaultBasis = WeightBasis.TOTAL,
            ),
            otherExercises = listOf(
                ExerciseDefinition(ExerciseId("incline_db_press"), "上斜哑铃卧推"),
                ExerciseDefinition(ExerciseId("cable_fly"), "龙门架夹胸"),
            ),
            isPreset = true,
            protectedPresetName = "杠铃卧推",
            isReferenced = true,
        )
    }
}

@Preview(
    name = "动作详情 - 深色合并子页",
    showBackground = true,
    widthDp = 390,
    locale = "zh-rCN",
    uiMode = Configuration.UI_MODE_NIGHT_YES,
)
@Composable
private fun ExerciseDetailMergeDarkPreview() {
    FitLogTheme(darkTheme = true) {
        ExerciseDetailSheetPreviewContent(
            exercise = ExerciseDefinition(
                id = ExerciseId("custom_fly"),
                canonicalName = "蝴蝶机夹胸",
                aliases = listOf("坐姿夹胸"),
                defaultBasis = WeightBasis.TOTAL,
            ),
            otherExercises = listOf(
                ExerciseDefinition(ExerciseId("barbell_bench_press"), "杠铃卧推"),
                ExerciseDefinition(ExerciseId("cable_fly"), "龙门架夹胸"),
            ),
            initialMergeSubpage = true,
        )
    }
}
