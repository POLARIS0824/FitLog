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
import java.util.UUID

internal fun ExerciseDefinition.toDefaultEntry(): ExerciseEntry {
    val defaultLoad = when (defaultBasis) {
        WeightBasis.BODYWEIGHT, WeightBasis.ADDED -> Load.Bodyweight
        WeightBasis.PER_SIDE -> Load.Weighted(15.0, defaultUnit, WeightBasis.PER_SIDE)
        WeightBasis.ASSISTED -> Load.Weighted(15.0, defaultUnit, WeightBasis.ASSISTED)
        WeightBasis.TOTAL -> Load.Weighted(40.0, defaultUnit, WeightBasis.TOTAL)
    }
    return ExerciseEntry(
        localId = UUID.randomUUID().toString(),
        exerciseId = id,
        canonicalName = canonicalName,
        groups = listOf(SetGroup(load = defaultLoad, sets = 3, reps = RepsSpec.Uniform(10))),
    )
}

internal fun SetGroup.withLoadMode(mode: WeightMode): SetGroup {
    val unit = (load as? Load.Weighted)?.unit ?: WeightUnit.KG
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

internal fun SetGroup.withFieldBuffer(field: EntryField, buffer: String): SetGroup = when (field) {
    EntryField.WEIGHT -> {
        val parsed = buffer.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
        copy(load = load.withAmount(parsed))
    }
    EntryField.REPS -> {
        val parsed = (buffer.toIntOrNull() ?: 1).coerceIn(1, 999)
        copy(reps = RepsSpec.Uniform(parsed))
    }
    EntryField.SETS -> {
        val parsed = (buffer.toIntOrNull() ?: 1).coerceIn(1, 99)
        copy(sets = parsed)
    }
}

internal fun SetGroup.stepped(field: EntryField, direction: Int): SetGroup = when (field) {
    EntryField.WEIGHT -> {
        val nextAmount = (load.weightAmount() + direction * 2.5).coerceAtLeast(0.0)
        copy(load = load.withAmount(nextAmount))
    }
    EntryField.REPS -> {
        val nextReps = (latestRepsCount() + direction).coerceIn(1, 999)
        copy(reps = RepsSpec.Uniform(nextReps))
    }
    EntryField.SETS -> {
        copy(sets = (sets + direction).coerceIn(1, 99))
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

private fun Load.withAmount(amount: Double): Load = when (this) {
    Load.Bodyweight -> {
        if (amount <= 0.0) Load.Bodyweight
        else Load.Weighted(amount = amount, unit = WeightUnit.KG, basis = WeightBasis.ADDED)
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
