package com.example.fitlog.feature.today

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.FilledTonalToggleButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.fitlog.R
import com.example.fitlog.core.markdown.DiaryMarkdownFormatter
import com.example.fitlog.core.model.ExerciseDefinition
import com.example.fitlog.core.model.ExerciseEntry
import com.example.fitlog.core.model.ExerciseId
import com.example.fitlog.core.model.WeightBasis
import com.example.fitlog.core.ui.theme.FitLogTokens

private val PrimaryBases = listOf(
    WeightBasis.BODYWEIGHT,
    WeightBasis.TOTAL,
    WeightBasis.PER_SIDE,
)

@Composable
internal fun ExerciseQuickKeyboard(
    state: QuickEntryState,
    catalog: List<ExerciseDefinition>,
    recentByExerciseId: Map<ExerciseId, ExerciseEntry>,
    actions: QuickEntryActions,
    modifier: Modifier = Modifier,
) {
    val motion = MaterialTheme.motionScheme
    val lastEntryForSelected = recentByExerciseId[state.selectedExercise.id]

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
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Top anchor row: Split-style exercise anchor + optional 1-tap Last pill + remove/collapse
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Surface(
                    onClick = actions.onTogglePicker,
                    modifier = Modifier.weight(1f),
                    shape = if (state.pickerOpen) CircleShape else MaterialTheme.shapes.large,
                    color = if (state.pickerOpen) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surface
                    },
                    contentColor = if (state.pickerOpen) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = state.selectedExercise.canonicalName,
                            style = MaterialTheme.typography.titleSmallEmphasized,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = stringResource(
                                if (state.pickerOpen) {
                                    R.string.quick_entry_picker_close
                                } else {
                                    R.string.quick_entry_switch_exercise
                                },
                            ),
                            style = MaterialTheme.typography.labelMedium,
                            color = if (state.pickerOpen) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                    }
                }

                if (lastEntryForSelected != null && !state.isEditingExisting && !state.pickerOpen) {
                    val lastSummary = DiaryMarkdownFormatter.formatExerciseSummary(lastEntryForSelected)
                    if (lastSummary.isNotBlank()) {
                        Surface(
                            onClick = actions.onApplyLast,
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.tertiaryContainer,
                            contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                        ) {
                            Text(
                                text = stringResource(R.string.quick_entry_last_chip, lastSummary),
                                style = MaterialTheme.typography.labelMediumEmphasized,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            )
                        }
                    }
                }

                if (state.isEditingExisting) {
                    IconButton(
                        onClick = actions.onRemoveEditing,
                        modifier = Modifier.size(38.dp),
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
                    onClick = actions.onCollapse,
                    modifier = Modifier.size(38.dp),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.close_24px),
                        contentDescription = stringResource(R.string.quick_entry_collapse),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }

            // In-place flip between 2-column exercise grid and M3 Expressive formula keypad
            AnimatedContent(
                targetState = state.pickerOpen,
                transitionSpec = {
                    fadeIn(motion.defaultEffectsSpec()) togetherWith fadeOut(motion.fastEffectsSpec())
                },
                label = "quickEntryBodyFlip",
            ) { showingPicker ->
                if (showingPicker) {
                    ExerciseGridPicker(
                        selectedId = state.selectedExercise.id,
                        searchQuery = state.searchQuery,
                        catalog = catalog,
                        recentByExerciseId = recentByExerciseId,
                        onSearchQueryChange = actions.onSearchQueryChange,
                        onSelectExercise = actions.onSelectExercise,
                        onQuickCreateExercise = actions.onQuickCreateExercise,
                    )
                } else {
                    ExpressionKeypadBody(
                        state = state,
                        actions = actions,
                    )
                }
            }
        }
    }
}

@Composable
private fun ExerciseGridPicker(
    selectedId: ExerciseId,
    searchQuery: String,
    catalog: List<ExerciseDefinition>,
    recentByExerciseId: Map<ExerciseId, ExerciseEntry>,
    onSearchQueryChange: (String) -> Unit,
    onSelectExercise: (ExerciseDefinition) -> Unit,
    onQuickCreateExercise: (String) -> Unit,
) {
    val trimmedQuery = searchQuery.trim()
    val filtered = remember(catalog, trimmedQuery) {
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

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchQueryChange,
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            shape = CircleShape,
            placeholder = {
                Text(
                    text = stringResource(R.string.exercise_search_placeholder),
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            leadingIcon = {
                Icon(
                    painter = painterResource(R.drawable.search_24px),
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
            },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { onSearchQueryChange("") }) {
                        Icon(
                            painter = painterResource(R.drawable.close_24px),
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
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
                contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
            ) {
                Text(
                    text = stringResource(R.string.exercise_create_quick, trimmedQuery),
                    style = MaterialTheme.typography.labelMediumEmphasized,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                )
            }
        }

        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 264.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(bottom = 4.dp),
        ) {
            items(filtered, key = { it.id.value }) { def ->
                val selected = def.id == selectedId
                val last = recentByExerciseId[def.id]?.let { DiaryMarkdownFormatter.formatExerciseSummary(it) }
                Surface(
                    onClick = { onSelectExercise(def) },
                    shape = if (selected) MaterialTheme.shapes.largeIncreased else MaterialTheme.shapes.medium,
                    color = if (selected) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surface
                    },
                    contentColor = if (selected) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = def.canonicalName,
                            style = MaterialTheme.typography.titleSmallEmphasized,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = last ?: stringResource(def.defaultBasis.labelRes()),
                            style = FitLogTokens.type.cardMeta,
                            color = if (selected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ExpressionKeypadBody(
    state: QuickEntryState,
    actions: QuickEntryActions,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // M3 Expressive Connected ToggleButton group for WeightBasis (zero horizontal scroll)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
        ) {
            PrimaryBases.forEachIndexed { index, basis ->
                val checked = state.basis == basis
                FilledTonalToggleButton(
                    checked = checked,
                    onCheckedChange = { if (it) actions.onSetBasis(basis) },
                    shapes = when (index) {
                        0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                        PrimaryBases.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                        else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                    },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(38.dp)
                        .semantics { role = Role.RadioButton },
                ) {
                    Text(
                        text = stringResource(basis.labelRes()),
                        style = if (checked) {
                            MaterialTheme.typography.labelLargeEmphasized
                        } else {
                            MaterialTheme.typography.labelLarge
                        },
                        maxLines = 1,
                    )
                }
            }
        }

        // Unified Set-Group Formula Card: top expression chain + bottom 3-slot focus strip
        SetGroupFormulaCard(
            state = state,
            onSelectGroup = actions.onSelectGroup,
            onAddGroup = actions.onAddGroup,
            onRemoveGroup = actions.onRemoveGroup,
            onFocusField = actions.onFocusField,
        )

        // 4x4 Expressive thumb keypad
        val isBodyweight = state.basis == WeightBasis.BODYWEIGHT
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
                DigitKey("1", { actions.onDigit('1') }, Modifier.weight(1f))
                DigitKey("2", { actions.onDigit('2') }, Modifier.weight(1f))
                DigitKey("3", { actions.onDigit('3') }, Modifier.weight(1f))
                OperatorKey(stepMinusLabel, { actions.onStep(-1) }, Modifier.weight(1f))
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                DigitKey("4", { actions.onDigit('4') }, Modifier.weight(1f))
                DigitKey("5", { actions.onDigit('5') }, Modifier.weight(1f))
                DigitKey("6", { actions.onDigit('6') }, Modifier.weight(1f))
                OperatorKey(stepPlusLabel, { actions.onStep(1) }, Modifier.weight(1f))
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
                        DigitKey("7", { actions.onDigit('7') }, Modifier.weight(1f))
                        DigitKey("8", { actions.onDigit('8') }, Modifier.weight(1f))
                        DigitKey("9", { actions.onDigit('9') }, Modifier.weight(1f))
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        DigitKey(
                            label = ".",
                            onClick = actions.onDecimal,
                            modifier = Modifier.weight(1f),
                            enabled = state.focusedField == EntryField.WEIGHT && !isBodyweight,
                        )
                        DigitKey("0", { actions.onDigit('0') }, Modifier.weight(1f))
                        DigitKey("⌫", actions.onBackspace, Modifier.weight(1f))
                    }
                }

                Surface(
                    onClick = actions.onCommit,
                    enabled = canCommit,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    shape = MaterialTheme.shapes.largeIncreased,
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

@Composable
private fun SetGroupFormulaCard(
    state: QuickEntryState,
    onSelectGroup: (Int) -> Unit,
    onAddGroup: () -> Unit,
    onRemoveGroup: (Int) -> Unit,
    onFocusField: (EntryField) -> Unit,
) {
    val isBodyweight = state.basis == WeightBasis.BODYWEIGHT

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Top bar inside card: clean set-group formula chain (e.g. [4×6] + [2×5] [+])
            FlowRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                state.groups.forEachIndexed { index, group ->
                    if (index > 0) {
                        Text(
                            text = "+",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    val isActive = index == state.activeGroupIndex
                    val canDelete = state.groups.size > 1 && isActive
                    Surface(
                        onClick = { onSelectGroup(index) },
                        shape = CircleShape,
                        color = if (isActive) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerLow
                        },
                        border = if (isActive) {
                            BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
                        } else {
                            null
                        },
                    ) {
                        Row(
                            modifier = Modifier.padding(
                                start = 11.dp,
                                end = if (canDelete) 6.dp else 11.dp,
                                top = 4.dp,
                                bottom = 4.dp,
                            ),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = group.compactLabel(),
                                style = FitLogTokens.type.count,
                                color = if (isActive) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                maxLines = 1,
                            )
                            if (canDelete) {
                                Surface(
                                    onClick = { onRemoveGroup(index) },
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.close_24px),
                                        contentDescription = stringResource(R.string.exercise_remove),
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier
                                            .padding(2.dp)
                                            .size(12.dp),
                                    )
                                }
                            }
                        }
                    }
                }

                // Subtle circular "+" action inline at the end of the formula chain
                Surface(
                    onClick = onAddGroup,
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.add_24px),
                            contentDescription = stringResource(R.string.quick_entry_add_group),
                            modifier = Modifier.size(14.dp),
                        )
                        if (state.groups.size == 1) {
                            Text(
                                text = stringResource(R.string.quick_entry_add_group).removePrefix("+ "),
                                style = MaterialTheme.typography.labelSmallEmphasized,
                            )
                        }
                    }
                }
            }

            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
            )

            // Bottom half inside card: seamless 3-column field focus slots
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                FormulaFieldSlot(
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
                FormulaFieldSlot(
                    label = stringResource(R.string.exercise_sets_label),
                    value = state.setsText.ifEmpty { "0" },
                    focused = state.focusedField == EntryField.SETS,
                    selectAll = state.focusedField == EntryField.SETS && state.selectAllOnNextInput,
                    onClick = { onFocusField(EntryField.SETS) },
                    modifier = Modifier.weight(1f),
                )
                FormulaFieldSlot(
                    label = stringResource(R.string.exercise_reps_label),
                    value = state.repsText.ifEmpty { "0" },
                    focused = state.focusedField == EntryField.REPS,
                    selectAll = state.focusedField == EntryField.REPS && state.selectAllOnNextInput,
                    onClick = { onFocusField(EntryField.REPS) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun FormulaFieldSlot(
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
        color = if (focused) {
            MaterialTheme.colorScheme.surfaceContainerLow
        } else {
            MaterialTheme.colorScheme.surface
        },
        border = if (focused) {
            BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
        } else {
            null
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = if (focused) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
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
                    style = FitLogTokens.type.noteCode,
                    color = if (selectAll) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                    modifier = Modifier.padding(horizontal = 6.dp),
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
        color = if (enabled) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.surfaceContainerLow,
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
