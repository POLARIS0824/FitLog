package com.example.fitlog.feature.today

import com.example.fitlog.core.markdown.DiaryMarkdownFormatter
import com.example.fitlog.core.model.ExerciseDefinition
import com.example.fitlog.core.model.ExerciseEntry
import com.example.fitlog.core.model.Load
import com.example.fitlog.core.model.RepsSpec
import com.example.fitlog.core.model.SetGroup
import com.example.fitlog.core.model.WeightBasis
import com.example.fitlog.core.model.WeightMode
import com.example.fitlog.core.model.WeightUnit
import java.math.BigDecimal
import java.util.UUID

internal fun ExerciseDefinition.toDefaultEntry(
    defaultUnitOverride: WeightUnit? = null,
): ExerciseEntry {
    val unit = defaultUnitOverride ?: defaultUnit
    val defaultLoad = when (defaultBasis) {
        WeightBasis.BODYWEIGHT, WeightBasis.ADDED -> Load.Bodyweight
        WeightBasis.PER_SIDE -> Load.Weighted(15.0, unit, WeightBasis.PER_SIDE)
        WeightBasis.ASSISTED -> Load.Weighted(15.0, unit, WeightBasis.ASSISTED)
        WeightBasis.TOTAL -> Load.Weighted(40.0, unit, WeightBasis.TOTAL)
    }
    return ExerciseEntry(
        localId = UUID.randomUUID().toString(),
        exerciseId = id,
        canonicalName = canonicalName,
        groups = listOf(SetGroup(load = defaultLoad, sets = 3, reps = RepsSpec.Uniform(10))),
    )
}

internal fun SetGroup.withDefaultBasis(
    basis: WeightBasis,
    defaultUnit: WeightUnit = WeightUnit.KG,
): SetGroup {
    val unit = (load as? Load.Weighted)?.unit ?: defaultUnit
    val amount = load.weightAmount()
    val nextLoad = when (basis) {
        WeightBasis.TOTAL -> Load.Weighted(
            amount = if (amount > 0.0) amount else 40.0,
            unit = unit,
            basis = WeightBasis.TOTAL,
        )
        WeightBasis.PER_SIDE -> Load.Weighted(
            amount = if (amount > 0.0) amount else 15.0,
            unit = unit,
            basis = WeightBasis.PER_SIDE,
        )
        WeightBasis.ASSISTED -> Load.Weighted(
            amount = if (amount > 0.0) amount else 15.0,
            unit = unit,
            basis = WeightBasis.ASSISTED,
        )
        WeightBasis.BODYWEIGHT, WeightBasis.ADDED -> Load.Bodyweight
    }
    return copy(load = nextLoad)
}

internal fun SetGroup.withLoadMode(
    mode: WeightMode,
    defaultUnit: WeightUnit = WeightUnit.KG,
): SetGroup {
    val unit = (load as? Load.Weighted)?.unit ?: defaultUnit
    val amount = load.weightAmount()
    val nextLoad = when (mode) {
        WeightMode.TOTAL -> Load.Weighted(
            amount = if (amount > 0.0) amount else 40.0,
            unit = unit,
            basis = WeightBasis.TOTAL,
        )
        WeightMode.PER_SIDE -> Load.Weighted(
            amount = if (amount > 0.0) amount else 15.0,
            unit = unit,
            basis = WeightBasis.PER_SIDE,
        )
        WeightMode.BODYWEIGHT -> Load.Bodyweight
    }
    return copy(load = nextLoad)
}

internal fun SetGroup.withFieldBuffer(
    field: EntryField,
    buffer: String,
    defaultUnit: WeightUnit = WeightUnit.KG,
): SetGroup = when (field) {
    EntryField.WEIGHT -> {
        val parsed = buffer.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
        copy(load = load.withAmount(parsed, defaultUnit))
    }
    EntryField.REPS -> {
        val parsed = (buffer.toIntOrNull() ?: 1).coerceIn(1, 999)
        copy(reps = RepsSpec.Uniform(parsed))
    }
    EntryField.SETS -> {
        val parsed = (buffer.toIntOrNull() ?: 1).coerceIn(1, 99)
        copy(sets = parsed, reps = reps.resizedForSets(parsed))
    }
}

internal fun SetGroup.stepped(
    field: EntryField,
    direction: Int,
    defaultUnit: WeightUnit = WeightUnit.KG,
): SetGroup = when (field) {
    EntryField.WEIGHT -> {
        val step = BigDecimal("2.5").multiply(BigDecimal.valueOf(direction.toLong()))
        val nextAmount = BigDecimal.valueOf(load.weightAmount())
            .add(step)
            .coerceAtLeast(BigDecimal.ZERO)
            .stripTrailingZeros()
            .toDouble()
        copy(load = load.withAmount(nextAmount, defaultUnit))
    }
    EntryField.REPS -> {
        val nextReps = (latestRepsCount() + direction).coerceIn(1, 999)
        copy(reps = RepsSpec.Uniform(nextReps))
    }
    EntryField.SETS -> {
        val nextSets = (sets + direction).coerceIn(1, 99)
        copy(sets = nextSets, reps = reps.resizedForSets(nextSets))
    }
}

private fun RepsSpec.resizedForSets(newSets: Int): RepsSpec = when (this) {
    is RepsSpec.Uniform -> this
    is RepsSpec.PerSet -> {
        val target = newSets.coerceAtLeast(1)
        val fill = counts.lastOrNull() ?: 10
        val nextCounts = when {
            counts.size == target -> counts
            counts.size > target -> counts.take(target)
            else -> counts + List(target - counts.size) { fill }
        }
        RepsSpec.PerSet(nextCounts)
    }
}

internal fun SetGroup.formatField(field: EntryField): String = when (field) {
    EntryField.WEIGHT -> DiaryMarkdownFormatter.formatNumber(load.weightAmount())
    EntryField.REPS -> latestRepsCount().toString()
    EntryField.SETS -> sets.toString()
}

internal fun SetGroup.latestRepsCount(): Int = when (val r = reps) {
    is RepsSpec.Uniform -> r.reps
    is RepsSpec.PerSet -> r.counts.lastOrNull() ?: 10
}

internal fun Load.weightAmount(): Double = when (this) {
    Load.Bodyweight -> 0.0
    is Load.Weighted -> amount
}

private fun Load.withAmount(amount: Double, defaultUnit: WeightUnit): Load = when (this) {
    Load.Bodyweight -> {
        if (amount <= 0.0) Load.Bodyweight
        else Load.Weighted(amount = amount, unit = defaultUnit, basis = WeightBasis.ADDED)
    }
    is Load.Weighted -> {
        when (basis) {
            WeightBasis.BODYWEIGHT, WeightBasis.ADDED -> {
                if (amount <= 0.0) Load.Bodyweight
                else copy(amount = amount, basis = WeightBasis.ADDED)
            }
            else -> copy(amount = amount)
        }
    }
}
