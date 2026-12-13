package com.example.fitlog.feature.today.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import com.example.fitlog.R
import com.example.fitlog.core.markdown.DiaryMarkdownFormatter
import com.example.fitlog.core.model.Load
import com.example.fitlog.core.model.RepsSpec
import com.example.fitlog.core.model.SetGroup
import com.example.fitlog.core.model.WeightBasis
import com.example.fitlog.core.model.WeightUnit
import com.example.fitlog.feature.today.mergeIdenticalLoadAndReps

internal fun aggregateDisplayCapsules(groups: List<SetGroup>): List<List<SetGroup>> {
    if (groups.isEmpty()) return emptyList()
    val merged = groups.mergeIdenticalLoadAndReps().groups
    val byLoad = LinkedHashMap<Load, MutableList<SetGroup>>()
    for (group in merged) {
        byLoad.getOrPut(group.load) { mutableListOf() }.add(group)
    }
    return byLoad.values.toList()
}

@Composable
internal fun formatSameLoadCapsule(
    groups: List<SetGroup>,
    loadColor: Color,
    repsColor: Color,
): AnnotatedString {
    if (groups.isEmpty()) return AnnotatedString("")
    val loadLabel = formatLoadLabel(groups.first().load)
    val setsRepsLabels = groups.map { formatSetsRepsLabel(it) }
    return buildAnnotatedString {
        if (loadLabel.isNotEmpty()) {
            withStyle(SpanStyle(color = loadColor, fontWeight = FontWeight.SemiBold)) {
                append(loadLabel)
            }
            append(" ")
        }
        withStyle(SpanStyle(color = repsColor, fontWeight = FontWeight.Normal)) {
            append(setsRepsLabels.joinToString(" + "))
        }
    }
}

@Composable
internal fun formatLoadLabel(load: Load): String = when (load) {
    Load.Bodyweight -> stringResource(R.string.exercise_load_bodyweight_short)
    is Load.Weighted -> {
        val unitSuffix = stringResource(
            when (load.unit) {
                WeightUnit.KG -> R.string.exercise_unit_kg
                WeightUnit.LB -> R.string.exercise_unit_lb
            },
        )
        val weightText = stringResource(
            R.string.exercise_capsule_weight,
            DiaryMarkdownFormatter.formatNumber(load.amount),
            unitSuffix,
        )
        when (load.basis) {
            WeightBasis.TOTAL -> weightText
            WeightBasis.PER_SIDE -> stringResource(R.string.exercise_capsule_per_side, weightText)
            WeightBasis.ADDED, WeightBasis.BODYWEIGHT -> {
                if (load.amount <= 0.0) {
                    stringResource(R.string.exercise_load_bodyweight_short)
                } else {
                    stringResource(R.string.exercise_capsule_added_bw, weightText)
                }
            }
            WeightBasis.ASSISTED -> stringResource(R.string.exercise_capsule_assisted, weightText)
        }
    }
}

@Composable
internal fun formatSetsRepsLabel(group: SetGroup): String {
    val repsCountText = when (val reps = group.reps) {
        is RepsSpec.Uniform -> reps.reps.toString()
        is RepsSpec.PerSet -> reps.counts.joinToString("/")
    }
    return stringResource(R.string.exercise_capsule_reps_sets, repsCountText, group.sets)
}
