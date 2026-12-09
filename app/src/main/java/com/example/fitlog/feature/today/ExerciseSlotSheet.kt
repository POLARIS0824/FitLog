package com.example.fitlog.feature.today

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import com.example.fitlog.core.model.Load
import com.example.fitlog.core.model.RepsSpec
import com.example.fitlog.core.model.SetGroup
import com.example.fitlog.core.model.WeightBasis
import com.example.fitlog.core.model.WeightUnit
import com.example.fitlog.core.ui.theme.FitLogTokens
import java.util.UUID
import kotlin.math.max
import kotlin.math.round

private data class EditableSetGroup(
    val basis: WeightBasis,
    val amount: Double,
    val unit: WeightUnit,
    val sets: Int,
    val reps: Int,
) {
    fun toSetGroup(): SetGroup {
        val load = if (basis == WeightBasis.BODYWEIGHT) {
            Load.Bodyweight
        } else {
            Load.Weighted(amount = amount, unit = unit, basis = basis)
        }
        return SetGroup(
            load = load,
            sets = sets,
            reps = RepsSpec.Uniform(reps),
        )
    }

    companion object {
        fun from(group: SetGroup, fallbackUnit: WeightUnit): EditableSetGroup {
            val (basis, amount, unit) = when (val load = group.load) {
                Load.Bodyweight -> Triple(WeightBasis.BODYWEIGHT, 0.0, fallbackUnit)
                is Load.Weighted -> Triple(load.basis, load.amount, load.unit)
            }
            val reps = when (val r = group.reps) {
                is RepsSpec.Uniform -> r.reps
                is RepsSpec.PerSet -> r.counts.firstOrNull() ?: DEFAULT_REPS
            }
            return EditableSetGroup(
                basis = basis,
                amount = amount,
                unit = unit,
                sets = max(1, group.sets),
                reps = max(1, reps),
            )
        }

        fun defaultFor(definition: ExerciseDefinition): EditableSetGroup = EditableSetGroup(
            basis = definition.defaultBasis,
            amount = if (definition.defaultBasis == WeightBasis.BODYWEIGHT) 0.0 else DEFAULT_WEIGHT_KG,
            unit = definition.defaultUnit,
            sets = DEFAULT_SETS,
            reps = DEFAULT_REPS,
        )
    }
}

private const val DEFAULT_WEIGHT_KG = 20.0
private const val WEIGHT_STEP = 2.5
private const val DEFAULT_SETS = 4
private const val DEFAULT_REPS = 8

private val OrderedBases = listOf(
    WeightBasis.BODYWEIGHT,
    WeightBasis.TOTAL,
    WeightBasis.PER_SIDE,
    WeightBasis.ADDED,
    WeightBasis.ASSISTED,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ExerciseSlotSheet(
    state: ExerciseSheetState.Open,
    catalog: List<ExerciseDefinition>,
    onDismiss: () -> Unit,
    onQuickCreateExercise: (String, (ExerciseDefinition) -> Unit) -> Unit,
    onConfirm: (ExerciseEntry) -> Unit,
    onRemove: (String) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val initialEntry = state.initialEntry
    val initialDefinition = remember(initialEntry, catalog) {
        initialEntry?.let { entry ->
            catalog.firstOrNull { it.id == entry.exerciseId } ?: ExerciseDefinition(
                id = entry.exerciseId,
                canonicalName = entry.canonicalName,
            )
        }
    }

    var searchQuery by remember(state) { mutableStateOf("") }
    var selectedDefinition by remember(state) { mutableStateOf(initialDefinition) }
    val groups = remember(state) {
        mutableStateListOf<EditableSetGroup>().apply {
            if (initialEntry != null && initialEntry.groups.isNotEmpty()) {
                val unit = initialDefinition?.defaultUnit ?: WeightUnit.KG
                addAll(initialEntry.groups.map { EditableSetGroup.from(it, unit) })
            } else if (initialDefinition != null) {
                add(EditableSetGroup.defaultFor(initialDefinition))
            }
        }
    }

    val selectExercise: (ExerciseDefinition) -> Unit = { def ->
        val wasDifferent = selectedDefinition?.id != def.id
        selectedDefinition = def
        searchQuery = ""
        if (groups.isEmpty() || (initialEntry == null && wasDifferent)) {
            groups.clear()
            groups.add(EditableSetGroup.defaultFor(def))
        }
    }

    val trimmedQuery = searchQuery.trim()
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

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = FitLogTokens.colors.sheet,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = selectedDefinition?.canonicalName
                        ?: stringResource(R.string.exercise_sheet_title),
                    style = MaterialTheme.typography.titleLargeEmphasized,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (selectedDefinition != null) {
                    IconButton(
                        onClick = {
                            selectedDefinition = null
                            searchQuery = ""
                        },
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.close_24px),
                            contentDescription = stringResource(R.string.exercise_sheet_title),
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 480.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (selectedDefinition == null) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        shape = MaterialTheme.shapes.large,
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
                                modifier = Modifier.size(20.dp),
                            )
                        },
                        trailingIcon = if (searchQuery.isNotEmpty()) {
                            {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(
                                        painter = painterResource(R.drawable.close_24px),
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        } else {
                            null
                        },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = FitLogTokens.colors.searchField,
                            unfocusedContainerColor = FitLogTokens.colors.searchField,
                        ),
                    )

                    if (trimmedQuery.isNotEmpty() && !hasExactMatch) {
                        AssistChip(
                            onClick = {
                                onQuickCreateExercise(trimmedQuery) { created ->
                                    selectExercise(created)
                                }
                            },
                            label = {
                                Text(
                                    text = stringResource(R.string.exercise_create_quick, trimmedQuery),
                                    style = MaterialTheme.typography.labelLarge,
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    painter = painterResource(R.drawable.add_24px),
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                            },
                        )
                    }

                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        filteredCatalog.forEach { def ->
                            Surface(
                                onClick = { selectExercise(def) },
                                shape = MaterialTheme.shapes.medium,
                                color = FitLogTokens.colors.card,
                            ) {
                                Text(
                                    text = def.canonicalName,
                                    style = MaterialTheme.typography.bodyMediumEmphasized,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                )
                            }
                        }
                    }
                } else {
                    groups.forEachIndexed { index, group ->
                        SetGroupEditorCard(
                            group = group,
                            canRemove = groups.size > 1,
                            onChange = { updated -> groups[index] = updated },
                            onRemove = { groups.removeAt(index) },
                        )
                    }

                    TextButton(
                        onClick = {
                            val last = groups.lastOrNull()
                            val next = last?.copy(sets = max(1, last.sets - 1))
                                ?: selectedDefinition?.let { EditableSetGroup.defaultFor(it) }
                            if (next != null) {
                                groups.add(next)
                            }
                        },
                    ) {
                        Text(
                            text = stringResource(R.string.exercise_add_group),
                            style = MaterialTheme.typography.labelLargeEmphasized,
                        )
                    }
                }
            }

            if (selectedDefinition != null) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (state.editingLocalId != null) {
                        TextButton(
                            onClick = { onRemove(state.editingLocalId) },
                        ) {
                            Text(
                                text = stringResource(R.string.exercise_remove),
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.labelLarge,
                            )
                        }
                    } else {
                        Spacer(modifier = Modifier.width(1.dp))
                    }

                    Button(
                        onClick = {
                            val def = selectedDefinition ?: return@Button
                            if (groups.isEmpty()) return@Button
                            val entry = ExerciseEntry(
                                localId = state.editingLocalId ?: UUID.randomUUID().toString(),
                                exerciseId = def.id,
                                canonicalName = def.canonicalName,
                                groups = groups.map { it.toSetGroup() },
                                completed = initialEntry?.completed ?: false,
                            )
                            onConfirm(entry)
                        },
                        enabled = groups.isNotEmpty(),
                        shape = CircleShape,
                    ) {
                        Text(
                            text = stringResource(
                                if (state.editingLocalId != null) {
                                    R.string.exercise_update
                                } else {
                                    R.string.exercise_confirm
                                },
                            ),
                            style = MaterialTheme.typography.labelLargeEmphasized,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SetGroupEditorCard(
    group: EditableSetGroup,
    canRemove: Boolean,
    onChange: (EditableSetGroup) -> Unit,
    onRemove: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = FitLogTokens.colors.card,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                FlowRow(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    OrderedBases.forEach { basis ->
                        FilterChip(
                            selected = group.basis == basis,
                            onClick = {
                                val nextAmount = if (basis == WeightBasis.BODYWEIGHT) {
                                    0.0
                                } else if (group.amount <= 0.0) {
                                    DEFAULT_WEIGHT_KG
                                } else {
                                    group.amount
                                }
                                onChange(group.copy(basis = basis, amount = nextAmount))
                            },
                            label = {
                                Text(
                                    text = stringResource(basis.labelRes()),
                                    style = MaterialTheme.typography.labelMedium,
                                )
                            },
                        )
                    }
                }
                if (canRemove) {
                    IconButton(
                        onClick = onRemove,
                        modifier = Modifier.size(32.dp),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.close_24px),
                            contentDescription = stringResource(R.string.exercise_remove),
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }

            if (group.basis != WeightBasis.BODYWEIGHT) {
                val unitLabel = when (group.unit) {
                    WeightUnit.KG -> "kg"
                    WeightUnit.LB -> "lb"
                }
                StepperRow(
                    label = stringResource(R.string.exercise_weight_label),
                    valueText = "${DiaryMarkdownFormatter.formatNumber(group.amount)} $unitLabel",
                    onDecrement = {
                        val next = max(0.0, round((group.amount - WEIGHT_STEP) * 10.0) / 10.0)
                        onChange(group.copy(amount = next))
                    },
                    onIncrement = {
                        val next = round((group.amount + WEIGHT_STEP) * 10.0) / 10.0
                        onChange(group.copy(amount = next))
                    },
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                CompactStepper(
                    label = stringResource(R.string.exercise_sets_label),
                    valueText = group.sets.toString(),
                    onDecrement = { onChange(group.copy(sets = max(1, group.sets - 1))) },
                    onIncrement = { onChange(group.copy(sets = group.sets + 1)) },
                    modifier = Modifier.weight(1f),
                )
                CompactStepper(
                    label = stringResource(R.string.exercise_reps_label),
                    valueText = group.reps.toString(),
                    onDecrement = { onChange(group.copy(reps = max(1, group.reps - 1))) },
                    onIncrement = { onChange(group.copy(reps = group.reps + 1)) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun StepperRow(
    label: String,
    valueText: String,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FilledTonalIconButton(
                onClick = onDecrement,
                modifier = Modifier.size(34.dp),
            ) {
                Icon(
                    painter = painterResource(R.drawable.remove_24px),
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
            }
            Text(
                text = valueText,
                style = MaterialTheme.typography.titleMediumEmphasized,
                color = MaterialTheme.colorScheme.onSurface,
            )
            FilledTonalIconButton(
                onClick = onIncrement,
                modifier = Modifier.size(34.dp),
            ) {
                Icon(
                    painter = painterResource(R.drawable.add_24px),
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
private fun CompactStepper(
    label: String,
    valueText: String,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        color = FitLogTokens.colors.cardInset,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = label,
                style = FitLogTokens.type.cardMeta,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FilledTonalIconButton(
                    onClick = onDecrement,
                    modifier = Modifier.size(32.dp),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.remove_24px),
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                }
                Text(
                    text = valueText,
                    style = MaterialTheme.typography.titleMediumEmphasized,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                FilledTonalIconButton(
                    onClick = onIncrement,
                    modifier = Modifier.size(32.dp),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.add_24px),
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
    }
}
