package com.example.fitlog.feature.today

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.fitlog.R
import com.example.fitlog.core.markdown.DiaryMarkdownFormatter
import com.example.fitlog.core.model.ExerciseDefinition
import com.example.fitlog.core.model.ExerciseEntry
import com.example.fitlog.core.model.WeightBasis
import com.example.fitlog.core.ui.theme.FitLogTokens

@Composable
internal fun ExerciseQuickKeyboard(
    state: QuickEntryState,
    catalog: List<ExerciseDefinition>,
    lastEntryForSelected: ExerciseEntry?,
    onSelectExercise: (ExerciseDefinition) -> Unit,
    onApplyLast: () -> Unit,
    onToggleSearch: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onQuickCreateExercise: (String) -> Unit,
    onSetBasis: (WeightBasis) -> Unit,
    onFocusField: (EntryField) -> Unit,
    onDigit: (Char) -> Unit,
    onDecimal: () -> Unit,
    onBackspace: () -> Unit,
    onStep: (Int) -> Unit,
    onAddGroup: () -> Unit,
    onRemoveExtraGroup: (Int) -> Unit,
    onCommit: () -> Unit,
    onRemoveEditing: () -> Unit,
    onCollapse: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val trimmedQuery = state.searchQuery.trim()
    val filteredCatalog = remember(catalog, trimmedQuery) {
        if (trimmedQuery.isEmpty()) {
            catalog
        } else {
            catalog.filter { def ->
                def.canonicalName.contains(trimmedQuery, ignoreCase = true) ||
                    def.aliases.any { it.contains(trimmedQuery, ignoreCase = true) }
            }
        }
    }
    val hasExactMatch = remember(catalog, trimmedQuery) {
        trimmedQuery.isNotEmpty() && catalog.any { def ->
            def.canonicalName.equals(trimmedQuery, ignoreCase = true) ||
                def.aliases.any { it.equals(trimmedQuery, ignoreCase = true) }
        }
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        color = FitLogTokens.colors.sheet,
        tonalElevation = 3.dp,
        shadowElevation = 8.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // Row 1: Horizontal dictionary chip strip + search toggle + collapse
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                LazyRow(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    contentPadding = PaddingValues(end = 4.dp),
                ) {
                    item(key = "search_toggle") {
                        FilterChip(
                            selected = state.searchExpanded,
                            onClick = onToggleSearch,
                            label = {
                                Text(
                                    text = stringResource(R.string.quick_entry_search),
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 1,
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    painter = painterResource(R.drawable.search_24px),
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                            },
                        )
                    }
                    items(filteredCatalog, key = { it.id.value }) { def ->
                        FilterChip(
                            selected = def.id == state.selectedExercise.id,
                            onClick = { onSelectExercise(def) },
                            label = {
                                Text(
                                    text = def.canonicalName,
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            },
                        )
                    }
                }
                if (state.isEditingExisting) {
                    IconButton(
                        onClick = onRemoveEditing,
                        modifier = Modifier.size(36.dp),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.remove_24px),
                            contentDescription = stringResource(R.string.exercise_remove),
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
                IconButton(
                    onClick = onCollapse,
                    modifier = Modifier.size(36.dp),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.close_24px),
                        contentDescription = stringResource(R.string.quick_entry_collapse),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }

            // Optional compact inline search / quick-create bar
            AnimatedVisibility(visible = state.searchExpanded) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(
                        value = state.searchQuery,
                        onValueChange = onSearchQueryChange,
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        shape = MaterialTheme.shapes.large,
                        placeholder = {
                            Text(
                                text = stringResource(R.string.exercise_search_placeholder),
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        },
                        trailingIcon = {
                            if (state.searchQuery.isNotEmpty()) {
                                IconButton(onClick = { onSearchQueryChange("") }) {
                                    Icon(
                                        painter = painterResource(R.drawable.close_24px),
                                        contentDescription = null,
                                    )
                                }
                            }
                        },
                    )
                    if (trimmedQuery.isNotEmpty() && !hasExactMatch) {
                        Surface(
                            onClick = { onQuickCreateExercise(trimmedQuery) },
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.tertiaryContainer,
                        ) {
                            Text(
                                text = stringResource(R.string.exercise_create_quick, trimmedQuery),
                                style = MaterialTheme.typography.labelMediumEmphasized,
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            )
                        }
                    }
                }
            }

            // Row 2: Last-used 1-tap shortcut + basis chips + "+ Group" action
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (lastEntryForSelected != null && !state.isEditingExisting) {
                    val lastSummary = DiaryMarkdownFormatter.formatExerciseSummary(lastEntryForSelected)
                    if (lastSummary.isNotBlank()) {
                        item(key = "last_entry") {
                            Surface(
                                onClick = onApplyLast,
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.tertiaryContainer,
                            ) {
                                Text(
                                    text = stringResource(R.string.quick_entry_last_chip, lastSummary),
                                    style = MaterialTheme.typography.labelMediumEmphasized,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                )
                            }
                        }
                    }
                }
                item(key = "add_group") {
                    Surface(
                        onClick = onAddGroup,
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.secondaryContainer,
                    ) {
                        Text(
                            text = stringResource(R.string.quick_entry_add_group),
                            style = MaterialTheme.typography.labelMediumEmphasized,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        )
                    }
                }
                items(WeightBasis.entries, key = { it.name }) { basis ->
                    FilterChip(
                        selected = state.basis == basis,
                        onClick = { onSetBasis(basis) },
                        label = {
                            Text(
                                text = stringResource(basis.labelRes()),
                                style = MaterialTheme.typography.labelMedium,
                            )
                        },
                    )
                }
            }

            // Optional locked extra groups strip (e.g., 4×6 + ...)
            if (state.extraGroups.isNotEmpty()) {
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    itemsIndexed(state.extraGroups) { index, group ->
                        InputChip(
                            selected = false,
                            onClick = { onRemoveExtraGroup(index) },
                            label = {
                                Text(
                                    text = DiaryMarkdownFormatter.formatSetGroup(group),
                                    style = FitLogTokens.type.count,
                                )
                            },
                            trailingIcon = {
                                Icon(
                                    painter = painterResource(R.drawable.close_24px),
                                    contentDescription = stringResource(R.string.exercise_remove),
                                    modifier = Modifier.size(14.dp),
                                )
                            },
                        )
                    }
                }
            }

            // Row 3: 3-column focus field bar (Weight | Sets | Reps) with select-all highlight
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                val isBodyweight = state.basis == WeightBasis.BODYWEIGHT
                FieldFocusCell(
                    label = if (isBodyweight) {
                        stringResource(R.string.exercise_load_bodyweight)
                    } else {
                        "${stringResource(R.string.exercise_weight_label)} ${state.unit.name}"
                    },
                    value = if (isBodyweight) {
                        stringResource(R.string.quick_entry_bw_short)
                    } else {
                        state.weightText.ifEmpty { "0" }
                    },
                    focused = state.focusedField == EntryField.WEIGHT,
                    selectAll = state.focusedField == EntryField.WEIGHT && state.selectAllOnNextInput,
                    onClick = { onFocusField(EntryField.WEIGHT) },
                    modifier = Modifier.weight(1f),
                )
                FieldFocusCell(
                    label = stringResource(R.string.exercise_sets_label),
                    value = state.setsText.ifEmpty { "0" },
                    focused = state.focusedField == EntryField.SETS,
                    selectAll = state.focusedField == EntryField.SETS && state.selectAllOnNextInput,
                    onClick = { onFocusField(EntryField.SETS) },
                    modifier = Modifier.weight(1f),
                )
                FieldFocusCell(
                    label = stringResource(R.string.exercise_reps_label),
                    value = state.repsText.ifEmpty { "0" },
                    focused = state.focusedField == EntryField.REPS,
                    selectAll = state.focusedField == EntryField.REPS && state.selectAllOnNextInput,
                    onClick = { onFocusField(EntryField.REPS) },
                    modifier = Modifier.weight(1f),
                )
            }

            // Row 4: 4x4 Expressive thumb keypad
            val stepMinusLabel = if (state.focusedField == EntryField.WEIGHT) "−2.5" else "−1"
            val stepPlusLabel = if (state.focusedField == EntryField.WEIGHT) "+2.5" else "+1"
            val canCommit = state.allGroups().isNotEmpty()
            val commitLabel = if (state.isEditingExisting) {
                stringResource(R.string.quick_entry_update_short)
            } else {
                stringResource(R.string.quick_entry_commit)
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    DigitKey("1", { onDigit('1') }, Modifier.weight(1f))
                    DigitKey("2", { onDigit('2') }, Modifier.weight(1f))
                    DigitKey("3", { onDigit('3') }, Modifier.weight(1f))
                    OperatorKey(stepMinusLabel, { onStep(-1) }, Modifier.weight(1f))
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    DigitKey("4", { onDigit('4') }, Modifier.weight(1f))
                    DigitKey("5", { onDigit('5') }, Modifier.weight(1f))
                    DigitKey("6", { onDigit('6') }, Modifier.weight(1f))
                    OperatorKey(stepPlusLabel, { onStep(1) }, Modifier.weight(1f))
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(102.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Column(
                        modifier = Modifier
                            .weight(3f)
                            .fillMaxHeight(),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            DigitKey("7", { onDigit('7') }, Modifier.weight(1f))
                            DigitKey("8", { onDigit('8') }, Modifier.weight(1f))
                            DigitKey("9", { onDigit('9') }, Modifier.weight(1f))
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            DigitKey(
                                label = ".",
                                onClick = onDecimal,
                                modifier = Modifier.weight(1f),
                                enabled = state.focusedField == EntryField.WEIGHT && state.basis != WeightBasis.BODYWEIGHT,
                            )
                            DigitKey("0", { onDigit('0') }, Modifier.weight(1f))
                            DigitKey("⌫", onBackspace, Modifier.weight(1f))
                        }
                    }

                    // Tall primary commit key spanning rows 3-4
                    Surface(
                        onClick = onCommit,
                        enabled = canCommit,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        shape = MaterialTheme.shapes.large,
                        color = if (canCommit) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHighest
                        },
                        contentColor = if (canCommit) {
                            MaterialTheme.colorScheme.onPrimary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.check_24px),
                                contentDescription = null,
                                modifier = Modifier.size(22.dp),
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = commitLabel,
                                style = MaterialTheme.typography.labelLargeEmphasized,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FieldFocusCell(
    label: String,
    value: String,
    focused: Boolean,
    selectAll: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        color = if (focused) MaterialTheme.colorScheme.surface else FitLogTokens.colors.card,
        border = if (focused) {
            BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
        } else {
            BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = if (selectAll) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surface.copy(alpha = 0f)
                },
            ) {
                Text(
                    text = value,
                    style = MaterialTheme.typography.titleMediumEmphasized,
                    color = if (selectAll) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun DigitKey(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.height(48.dp),
        shape = MaterialTheme.shapes.medium,
        color = if (enabled) FitLogTokens.colors.card else MaterialTheme.colorScheme.surfaceContainerLow,
        contentColor = if (enabled) {
            MaterialTheme.colorScheme.onSurface
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
        },
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleLarge,
            )
        }
    }
}

@Composable
private fun OperatorKey(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        modifier = modifier.height(48.dp),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLargeEmphasized,
            )
        }
    }
}
