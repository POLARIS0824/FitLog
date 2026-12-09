package com.example.fitlog.feature.today

import com.example.fitlog.core.markdown.DiaryMarkdownFormatter
import com.example.fitlog.core.model.ExerciseDefinition
import com.example.fitlog.core.model.ExerciseEntry
import com.example.fitlog.core.model.Load
import com.example.fitlog.core.model.RepsSpec
import com.example.fitlog.core.model.SetGroup
import com.example.fitlog.core.model.WeightBasis
import com.example.fitlog.core.model.WeightUnit
import java.util.UUID

enum class EntryField {
    WEIGHT,
    SETS,
    REPS,
}

data class EditableSetGroup(
    val basis: WeightBasis = WeightBasis.TOTAL,
    val unit: WeightUnit = WeightUnit.KG,
    val weightText: String = DEFAULT_WEIGHT,
    val setsText: String = DEFAULT_SETS,
    val repsText: String = DEFAULT_REPS,
) {
    fun toSetGroup(): SetGroup? {
        val sets = setsText.toIntOrNull()?.takeIf { it > 0 } ?: return null
        val reps = repsText.toIntOrNull()?.takeIf { it > 0 } ?: return null
        val load = when (basis) {
            WeightBasis.BODYWEIGHT -> Load.Bodyweight
            else -> {
                val amount = weightText.toDoubleOrNull()?.takeIf { it >= 0.0 } ?: 0.0
                Load.Weighted(amount = amount, unit = unit, basis = basis)
            }
        }
        return SetGroup(load = load, sets = sets, reps = RepsSpec.Uniform(reps))
    }

    fun compactLabel(): String {
        val group = toSetGroup()
        return if (group != null) {
            DiaryMarkdownFormatter.formatSetGroup(group)
        } else {
            val s = setsText.ifEmpty { "0" }
            val r = repsText.ifEmpty { "0" }
            "${s}×${r}"
        }
    }

    companion object {
        internal const val DEFAULT_WEIGHT = "20"
        internal const val DEFAULT_SETS = "4"
        internal const val DEFAULT_REPS = "8"

        fun fromSetGroup(group: SetGroup, fallbackUnit: WeightUnit = WeightUnit.KG): EditableSetGroup {
            val basis = when (val load = group.load) {
                is Load.Bodyweight -> WeightBasis.BODYWEIGHT
                is Load.Weighted -> load.basis
            }
            val unit = (group.load as? Load.Weighted)?.unit ?: fallbackUnit
            val weightText = when (val load = group.load) {
                is Load.Weighted -> DiaryMarkdownFormatter.formatNumber(load.amount)
                is Load.Bodyweight -> ""
            }
            val repsText = when (val reps = group.reps) {
                is RepsSpec.Uniform -> reps.reps.toString()
                is RepsSpec.PerSet -> reps.counts.firstOrNull()?.toString() ?: DEFAULT_REPS
            }
            return EditableSetGroup(
                basis = basis,
                unit = unit,
                weightText = weightText,
                setsText = group.sets.toString(),
                repsText = repsText,
            )
        }
    }
}

data class QuickEntryState(
    val editingLocalId: String? = null,
    val selectedExercise: ExerciseDefinition,
    val groups: List<EditableSetGroup>,
    val activeGroupIndex: Int = 0,
    val focusedField: EntryField = if (groups.firstOrNull()?.basis == WeightBasis.BODYWEIGHT) {
        EntryField.SETS
    } else {
        EntryField.WEIGHT
    },
    val selectAllOnNextInput: Boolean = true,
    val pickerOpen: Boolean = false,
    val searchQuery: String = "",
) {
    val isEditingExisting: Boolean get() = editingLocalId != null

    val activeGroup: EditableSetGroup
        get() = groups[activeGroupIndex.coerceIn(groups.indices)]

    val basis: WeightBasis get() = activeGroup.basis
    val unit: WeightUnit get() = activeGroup.unit
    val weightText: String get() = activeGroup.weightText
    val setsText: String get() = activeGroup.setsText
    val repsText: String get() = activeGroup.repsText

    fun togglePicker(): QuickEntryState = copy(
        pickerOpen = !pickerOpen,
        searchQuery = if (pickerOpen) "" else searchQuery,
    )

    fun updateSearchQuery(query: String): QuickEntryState = copy(searchQuery = query)

    fun selectExercise(
        definition: ExerciseDefinition,
        lastEntry: ExerciseEntry?,
    ): QuickEntryState {
        val seed = forNew(definition, lastEntry)
        return seed.copy(
            editingLocalId = editingLocalId,
            pickerOpen = false,
            searchQuery = "",
        )
    }

    fun selectGroup(index: Int): QuickEntryState {
        if (index !in groups.indices) return this
        val target = groups[index]
        val nextFocus = if (target.basis == WeightBasis.BODYWEIGHT && focusedField == EntryField.WEIGHT) {
            EntryField.SETS
        } else {
            focusedField
        }
        return copy(
            activeGroupIndex = index,
            focusedField = nextFocus,
            selectAllOnNextInput = true,
        )
    }

    fun addGroup(): QuickEntryState {
        val current = activeGroup
        val currentReps = current.repsText.toIntOrNull() ?: 8
        val nextReps = (currentReps - 1).coerceAtLeast(1)
        val appended = current.copy(
            setsText = "2",
            repsText = nextReps.toString(),
        )
        val updated = groups + appended
        return copy(
            groups = updated,
            activeGroupIndex = updated.lastIndex,
            focusedField = EntryField.SETS,
            selectAllOnNextInput = true,
        )
    }

    fun removeGroup(index: Int): QuickEntryState {
        if (groups.size <= 1 || index !in groups.indices) return this
        val updated = groups.toMutableList().apply { removeAt(index) }
        val nextIndex = activeGroupIndex.coerceAtMost(updated.lastIndex)
        val target = updated[nextIndex]
        val nextFocus = if (target.basis == WeightBasis.BODYWEIGHT && focusedField == EntryField.WEIGHT) {
            EntryField.SETS
        } else {
            focusedField
        }
        return copy(
            groups = updated,
            activeGroupIndex = nextIndex,
            focusedField = nextFocus,
            selectAllOnNextInput = true,
        )
    }

    fun setBasis(newBasis: WeightBasis): QuickEntryState {
        val nextFocus = if (newBasis == WeightBasis.BODYWEIGHT && focusedField == EntryField.WEIGHT) {
            EntryField.SETS
        } else {
            focusedField
        }
        return updateActiveGroup { g ->
            val nextWeight = if (newBasis == WeightBasis.BODYWEIGHT) {
                ""
            } else if (g.weightText.isBlank()) {
                EditableSetGroup.DEFAULT_WEIGHT
            } else {
                g.weightText
            }
            g.copy(basis = newBasis, weightText = nextWeight)
        }.copy(
            focusedField = nextFocus,
            selectAllOnNextInput = true,
        )
    }

    fun focus(field: EntryField): QuickEntryState {
        val updated = if (field == EntryField.WEIGHT && activeGroup.basis == WeightBasis.BODYWEIGHT) {
            updateActiveGroup { g ->
                g.copy(
                    basis = WeightBasis.TOTAL,
                    weightText = g.weightText.ifBlank { EditableSetGroup.DEFAULT_WEIGHT },
                )
            }
        } else {
            this
        }
        return updated.copy(
            focusedField = field,
            selectAllOnNextInput = true,
        )
    }

    fun inputDigit(digit: Char): QuickEntryState {
        if (!digit.isDigit()) return this
        return when (focusedField) {
            EntryField.WEIGHT -> updateActiveGroup { g ->
                val base = if (selectAllOnNextInput) "" else g.weightText
                if (base.length >= MAX_WEIGHT_LEN) return this
                val next = if (base == "0") digit.toString() else base + digit
                g.copy(weightText = next)
            }.copy(selectAllOnNextInput = false)

            EntryField.SETS -> updateActiveGroup { g ->
                val base = if (selectAllOnNextInput) "" else g.setsText
                if (base.length >= MAX_INT_LEN) return this
                val next = if (base == "0") digit.toString() else base + digit
                g.copy(setsText = next)
            }.copy(selectAllOnNextInput = false)

            EntryField.REPS -> updateActiveGroup { g ->
                val base = if (selectAllOnNextInput) "" else g.repsText
                if (base.length >= MAX_REPS_LEN) return this
                val next = if (base == "0") digit.toString() else base + digit
                g.copy(repsText = next)
            }.copy(selectAllOnNextInput = false)
        }
    }

    fun inputDecimal(): QuickEntryState {
        if (focusedField != EntryField.WEIGHT || activeGroup.basis == WeightBasis.BODYWEIGHT) return this
        val current = activeGroup.weightText
        val next = if (selectAllOnNextInput) {
            "0."
        } else if (current.contains('.')) {
            return this
        } else if (current.isEmpty()) {
            "0."
        } else {
            "$current."
        }
        return updateActiveGroup { it.copy(weightText = next) }.copy(selectAllOnNextInput = false)
    }

    fun backspace(): QuickEntryState = when (focusedField) {
        EntryField.WEIGHT -> updateActiveGroup { g ->
            val next = if (selectAllOnNextInput || g.weightText.length <= 1) "" else g.weightText.dropLast(1)
            g.copy(weightText = next)
        }.copy(selectAllOnNextInput = false)

        EntryField.SETS -> updateActiveGroup { g ->
            val next = if (selectAllOnNextInput || g.setsText.length <= 1) "" else g.setsText.dropLast(1)
            g.copy(setsText = next)
        }.copy(selectAllOnNextInput = false)

        EntryField.REPS -> updateActiveGroup { g ->
            val next = if (selectAllOnNextInput || g.repsText.length <= 1) "" else g.repsText.dropLast(1)
            g.copy(repsText = next)
        }.copy(selectAllOnNextInput = false)
    }

    fun step(direction: Int): QuickEntryState {
        if (direction == 0) return this
        val sign = if (direction > 0) 1 else -1
        return when (focusedField) {
            EntryField.WEIGHT -> {
                if (activeGroup.basis == WeightBasis.BODYWEIGHT) return this
                val current = activeGroup.weightText.toDoubleOrNull() ?: 0.0
                val next = (current + sign * WEIGHT_STEP).coerceAtLeast(0.0)
                updateActiveGroup { it.copy(weightText = DiaryMarkdownFormatter.formatNumber(next)) }
                    .copy(selectAllOnNextInput = false)
            }
            EntryField.SETS -> {
                val current = activeGroup.setsText.toIntOrNull() ?: 1
                val next = (current + sign).coerceIn(1, 99)
                updateActiveGroup { it.copy(setsText = next.toString()) }
                    .copy(selectAllOnNextInput = false)
            }
            EntryField.REPS -> {
                val current = activeGroup.repsText.toIntOrNull() ?: 1
                val next = (current + sign).coerceIn(1, 999)
                updateActiveGroup { it.copy(repsText = next.toString()) }
                    .copy(selectAllOnNextInput = false)
            }
        }
    }

    fun allGroups(): List<SetGroup> = groups.mapNotNull { it.toSetGroup() }

    fun previewSummary(): String {
        val valid = allGroups()
        if (valid.isEmpty()) return ""
        return DiaryMarkdownFormatter.formatExerciseSummary(
            ExerciseEntry(
                localId = editingLocalId ?: "preview",
                exerciseId = selectedExercise.id,
                canonicalName = selectedExercise.canonicalName,
                groups = valid,
            ),
        )
    }

    fun toExerciseEntry(completed: Boolean = false): ExerciseEntry? {
        val valid = allGroups()
        if (valid.isEmpty()) return null
        return ExerciseEntry(
            localId = editingLocalId ?: UUID.randomUUID().toString(),
            exerciseId = selectedExercise.id,
            canonicalName = selectedExercise.canonicalName,
            groups = valid,
            completed = completed,
        )
    }

    private inline fun updateActiveGroup(transform: (EditableSetGroup) -> EditableSetGroup): QuickEntryState {
        val idx = activeGroupIndex.coerceIn(groups.indices)
        val updated = groups.toMutableList().apply { set(idx, transform(this[idx])) }
        return copy(groups = updated)
    }

    companion object {
        private const val WEIGHT_STEP = 2.5
        private const val MAX_WEIGHT_LEN = 6
        private const val MAX_INT_LEN = 2
        private const val MAX_REPS_LEN = 3

        fun forNew(
            definition: ExerciseDefinition,
            lastEntry: ExerciseEntry?,
        ): QuickEntryState {
            val seedGroups = if (!lastEntry?.groups.isNullOrEmpty()) {
                lastEntry.groups.map { EditableSetGroup.fromSetGroup(it, definition.defaultUnit) }
            } else {
                listOf(
                    EditableSetGroup(
                        basis = definition.defaultBasis,
                        unit = definition.defaultUnit,
                        weightText = if (definition.defaultBasis == WeightBasis.BODYWEIGHT) {
                            ""
                        } else {
                            EditableSetGroup.DEFAULT_WEIGHT
                        },
                    ),
                )
            }
            val firstBasis = seedGroups.first().basis
            return QuickEntryState(
                editingLocalId = null,
                selectedExercise = definition,
                groups = seedGroups,
                activeGroupIndex = seedGroups.lastIndex,
                focusedField = if (firstBasis == WeightBasis.BODYWEIGHT) EntryField.SETS else EntryField.WEIGHT,
                selectAllOnNextInput = true,
            )
        }

        fun forEdit(
            entry: ExerciseEntry,
            definition: ExerciseDefinition,
        ): QuickEntryState {
            val editableGroups = if (entry.groups.isNotEmpty()) {
                entry.groups.map { EditableSetGroup.fromSetGroup(it, definition.defaultUnit) }
            } else {
                listOf(EditableSetGroup(basis = definition.defaultBasis, unit = definition.defaultUnit))
            }
            val active = editableGroups.last()
            return QuickEntryState(
                editingLocalId = entry.localId,
                selectedExercise = definition,
                groups = editableGroups,
                activeGroupIndex = editableGroups.lastIndex,
                focusedField = if (active.basis == WeightBasis.BODYWEIGHT) EntryField.SETS else EntryField.WEIGHT,
                selectAllOnNextInput = true,
            )
        }
    }
}
