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

data class QuickEntryState(
    val editingLocalId: String? = null,
    val selectedExercise: ExerciseDefinition,
    val basis: WeightBasis = selectedExercise.defaultBasis,
    val unit: WeightUnit = selectedExercise.defaultUnit,
    val weightText: String = "",
    val setsText: String = DEFAULT_SETS,
    val repsText: String = DEFAULT_REPS,
    val extraGroups: List<SetGroup> = emptyList(),
    val focusedField: EntryField = if (basis == WeightBasis.BODYWEIGHT) EntryField.SETS else EntryField.WEIGHT,
    val selectAllOnNextInput: Boolean = true,
    val searchExpanded: Boolean = false,
    val searchQuery: String = "",
) {
    val isEditingExisting: Boolean get() = editingLocalId != null

    fun selectExercise(
        definition: ExerciseDefinition,
        lastEntry: ExerciseEntry?,
    ): QuickEntryState {
        val seed = forNew(definition, lastEntry)
        return seed.copy(
            editingLocalId = editingLocalId,
            searchExpanded = false,
            searchQuery = "",
        )
    }

    fun setBasis(newBasis: WeightBasis): QuickEntryState {
        val nextFocus = if (newBasis == WeightBasis.BODYWEIGHT && focusedField == EntryField.WEIGHT) {
            EntryField.SETS
        } else {
            focusedField
        }
        val nextWeight = if (newBasis == WeightBasis.BODYWEIGHT) {
            ""
        } else if (weightText.isBlank()) {
            DEFAULT_WEIGHT
        } else {
            weightText
        }
        return copy(
            basis = newBasis,
            weightText = nextWeight,
            focusedField = nextFocus,
            selectAllOnNextInput = true,
        )
    }

    fun focus(field: EntryField): QuickEntryState {
        val nextBasis = if (field == EntryField.WEIGHT && basis == WeightBasis.BODYWEIGHT) {
            WeightBasis.TOTAL
        } else {
            basis
        }
        val nextWeight = if (field == EntryField.WEIGHT && weightText.isBlank()) {
            DEFAULT_WEIGHT
        } else {
            weightText
        }
        return copy(
            basis = nextBasis,
            weightText = nextWeight,
            focusedField = field,
            selectAllOnNextInput = true,
        )
    }

    fun inputDigit(digit: Char): QuickEntryState {
        if (!digit.isDigit()) return this
        return when (focusedField) {
            EntryField.WEIGHT -> {
                val base = if (selectAllOnNextInput) "" else weightText
                if (base.length >= MAX_WEIGHT_LEN) return this
                val next = if (base == "0") digit.toString() else base + digit
                copy(weightText = next, selectAllOnNextInput = false)
            }
            EntryField.SETS -> {
                val base = if (selectAllOnNextInput) "" else setsText
                if (base.length >= MAX_INT_LEN) return this
                val next = if (base == "0") digit.toString() else base + digit
                copy(setsText = next, selectAllOnNextInput = false)
            }
            EntryField.REPS -> {
                val base = if (selectAllOnNextInput) "" else repsText
                if (base.length >= MAX_REPS_LEN) return this
                val next = if (base == "0") digit.toString() else base + digit
                copy(repsText = next, selectAllOnNextInput = false)
            }
        }
    }

    fun inputDecimal(): QuickEntryState {
        if (focusedField != EntryField.WEIGHT || basis == WeightBasis.BODYWEIGHT) return this
        val next = if (selectAllOnNextInput) {
            "0."
        } else if (weightText.contains('.')) {
            return this
        } else if (weightText.isEmpty()) {
            "0."
        } else {
            "$weightText."
        }
        return copy(weightText = next, selectAllOnNextInput = false)
    }

    fun backspace(): QuickEntryState = when (focusedField) {
        EntryField.WEIGHT -> {
            val next = if (selectAllOnNextInput || weightText.length <= 1) "" else weightText.dropLast(1)
            copy(weightText = next, selectAllOnNextInput = false)
        }
        EntryField.SETS -> {
            val next = if (selectAllOnNextInput || setsText.length <= 1) "" else setsText.dropLast(1)
            copy(setsText = next, selectAllOnNextInput = false)
        }
        EntryField.REPS -> {
            val next = if (selectAllOnNextInput || repsText.length <= 1) "" else repsText.dropLast(1)
            copy(repsText = next, selectAllOnNextInput = false)
        }
    }

    fun step(direction: Int): QuickEntryState {
        if (direction == 0) return this
        val sign = if (direction > 0) 1 else -1
        return when (focusedField) {
            EntryField.WEIGHT -> {
                if (basis == WeightBasis.BODYWEIGHT) return this
                val current = weightText.toDoubleOrNull() ?: 0.0
                val next = (current + sign * WEIGHT_STEP).coerceAtLeast(0.0)
                copy(
                    weightText = DiaryMarkdownFormatter.formatNumber(next),
                    selectAllOnNextInput = false,
                )
            }
            EntryField.SETS -> {
                val current = setsText.toIntOrNull() ?: 1
                val next = (current + sign).coerceIn(1, 99)
                copy(setsText = next.toString(), selectAllOnNextInput = false)
            }
            EntryField.REPS -> {
                val current = repsText.toIntOrNull() ?: 1
                val next = (current + sign).coerceIn(1, 999)
                copy(repsText = next.toString(), selectAllOnNextInput = false)
            }
        }
    }

    fun addGroup(): QuickEntryState {
        val currentGroup = buildCurrentGroup() ?: return this
        val currentReps = repsText.toIntOrNull() ?: 8
        val nextReps = (currentReps - 1).coerceAtLeast(1)
        return copy(
            extraGroups = extraGroups + currentGroup,
            setsText = "2",
            repsText = nextReps.toString(),
            focusedField = EntryField.SETS,
            selectAllOnNextInput = true,
        )
    }

    fun removeExtraGroup(index: Int): QuickEntryState {
        if (index !in extraGroups.indices) return this
        return copy(extraGroups = extraGroups.toMutableList().apply { removeAt(index) })
    }

    fun toggleSearch(): QuickEntryState = copy(
        searchExpanded = !searchExpanded,
        searchQuery = if (searchExpanded) "" else searchQuery,
    )

    fun updateSearchQuery(query: String): QuickEntryState = copy(searchQuery = query)

    fun buildCurrentGroup(): SetGroup? {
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

    fun allGroups(): List<SetGroup> {
        val current = buildCurrentGroup()
        return if (current != null) extraGroups + current else extraGroups
    }

    fun previewSummary(): String {
        val groups = allGroups()
        if (groups.isEmpty()) return ""
        return DiaryMarkdownFormatter.formatExerciseSummary(
            ExerciseEntry(
                localId = editingLocalId ?: "preview",
                exerciseId = selectedExercise.id,
                canonicalName = selectedExercise.canonicalName,
                groups = groups,
            ),
        )
    }

    fun toExerciseEntry(completed: Boolean = false): ExerciseEntry? {
        val groups = allGroups()
        if (groups.isEmpty()) return null
        return ExerciseEntry(
            localId = editingLocalId ?: UUID.randomUUID().toString(),
            exerciseId = selectedExercise.id,
            canonicalName = selectedExercise.canonicalName,
            groups = groups,
            completed = completed,
        )
    }

    companion object {
        private const val DEFAULT_WEIGHT = "20"
        private const val DEFAULT_SETS = "4"
        private const val DEFAULT_REPS = "8"
        private const val WEIGHT_STEP = 2.5
        private const val MAX_WEIGHT_LEN = 6
        private const val MAX_INT_LEN = 2
        private const val MAX_REPS_LEN = 3

        fun forNew(
            definition: ExerciseDefinition,
            lastEntry: ExerciseEntry?,
        ): QuickEntryState {
            val seedGroup = lastEntry?.groups?.lastOrNull()
            val basis = when (val load = seedGroup?.load) {
                is Load.Bodyweight -> WeightBasis.BODYWEIGHT
                is Load.Weighted -> load.basis
                null -> definition.defaultBasis
            }
            val unit = (seedGroup?.load as? Load.Weighted)?.unit ?: definition.defaultUnit
            val weightText = when (val load = seedGroup?.load) {
                is Load.Weighted -> DiaryMarkdownFormatter.formatNumber(load.amount)
                is Load.Bodyweight -> ""
                null -> if (basis == WeightBasis.BODYWEIGHT) "" else DEFAULT_WEIGHT
            }
            val setsText = seedGroup?.sets?.toString() ?: DEFAULT_SETS
            val repsText = when (val reps = seedGroup?.reps) {
                is RepsSpec.Uniform -> reps.reps.toString()
                is RepsSpec.PerSet -> reps.counts.firstOrNull()?.toString() ?: DEFAULT_REPS
                null -> DEFAULT_REPS
            }
            return QuickEntryState(
                editingLocalId = null,
                selectedExercise = definition,
                basis = basis,
                unit = unit,
                weightText = weightText,
                setsText = setsText,
                repsText = repsText,
                extraGroups = emptyList(),
                focusedField = if (basis == WeightBasis.BODYWEIGHT) EntryField.SETS else EntryField.WEIGHT,
                selectAllOnNextInput = true,
            )
        }

        fun forEdit(
            entry: ExerciseEntry,
            definition: ExerciseDefinition,
        ): QuickEntryState {
            val prefix = if (entry.groups.size > 1) entry.groups.dropLast(1) else emptyList()
            val tail = entry.groups.lastOrNull()
            val basis = when (val load = tail?.load) {
                is Load.Bodyweight -> WeightBasis.BODYWEIGHT
                is Load.Weighted -> load.basis
                null -> definition.defaultBasis
            }
            val unit = (tail?.load as? Load.Weighted)?.unit ?: definition.defaultUnit
            val weightText = when (val load = tail?.load) {
                is Load.Weighted -> DiaryMarkdownFormatter.formatNumber(load.amount)
                is Load.Bodyweight -> ""
                null -> if (basis == WeightBasis.BODYWEIGHT) "" else DEFAULT_WEIGHT
            }
            val setsText = tail?.sets?.toString() ?: DEFAULT_SETS
            val repsText = when (val reps = tail?.reps) {
                is RepsSpec.Uniform -> reps.reps.toString()
                is RepsSpec.PerSet -> reps.counts.firstOrNull()?.toString() ?: DEFAULT_REPS
                null -> DEFAULT_REPS
            }
            return QuickEntryState(
                editingLocalId = entry.localId,
                selectedExercise = definition,
                basis = basis,
                unit = unit,
                weightText = weightText,
                setsText = setsText,
                repsText = repsText,
                extraGroups = prefix,
                focusedField = if (basis == WeightBasis.BODYWEIGHT) EntryField.SETS else EntryField.WEIGHT,
                selectAllOnNextInput = true,
            )
        }
    }
}
