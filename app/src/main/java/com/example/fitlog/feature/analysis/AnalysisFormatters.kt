package com.example.fitlog.feature.analysis

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.example.fitlog.R
import com.example.fitlog.core.analysis.AnalysisMuscleCategory
import com.example.fitlog.core.analysis.BestSetPerformance
import com.example.fitlog.core.analysis.ExerciseHistoryRange
import com.example.fitlog.core.analysis.PushPullBalance
import com.example.fitlog.core.model.Load
import com.example.fitlog.core.model.MuscleGroup
import com.example.fitlog.core.model.RepsSpec
import com.example.fitlog.core.model.SetGroup
import com.example.fitlog.core.model.WeightBasis
import com.example.fitlog.core.model.WeightUnit
import java.text.DecimalFormat
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

private val IntegerGroupingFormat = DecimalFormat("#,##0")

fun formatCompactNumber(value: Double): String {
    val rounded = (value * 10.0).roundToInt() / 10.0
    return if (abs(rounded - rounded.toLong().toDouble()) < 1e-6) {
        rounded.toLong().toString()
    } else {
        String.format(Locale.US, "%.1f", rounded)
    }
}

fun formatKgValue(kg: Double): String = "${formatCompactNumber(kg)}kg"

fun formatVolumeTonsOrKg(totalKg: Double): Pair<String, Boolean> {
    return if (totalKg >= 1000.0) {
        val tons = totalKg / 1000.0
        String.format(Locale.US, "%.1f", tons) to true
    } else {
        IntegerGroupingFormat.format(totalKg.roundToInt()) to false
    }
}

fun formatSessionVolumeKg(volumeKg: Double): String =
    IntegerGroupingFormat.format(volumeKg.roundToInt())

@Composable
fun formatBestSetPill(bestSet: BestSetPerformance): String {
    val weightKg = bestSet.displayWeightKg
    return when (bestSet.originalBasis) {
        WeightBasis.BODYWEIGHT -> "${stringResource(R.string.analysis_basis_bodyweight)} × ${bestSet.reps}"
        WeightBasis.ADDED -> if (weightKg != null && weightKg > 0.0) {
            "+${formatKgValue(weightKg)} × ${bestSet.reps}"
        } else {
            "${stringResource(R.string.analysis_basis_bodyweight)} × ${bestSet.reps}"
        }
        WeightBasis.ASSISTED -> if (weightKg != null && weightKg > 0.0) {
            "-${formatKgValue(weightKg)} × ${bestSet.reps}"
        } else {
            "${stringResource(R.string.analysis_basis_assisted)} × ${bestSet.reps}"
        }
        WeightBasis.TOTAL, WeightBasis.PER_SIDE -> if (weightKg != null && weightKg > 0.0) {
            "${formatKgValue(weightKg)} × ${bestSet.reps}"
        } else {
            "× ${bestSet.reps}"
        }
    }
}

@Composable
fun formatSetGroupsPill(groups: List<SetGroup>): String {
    val primary = groups.firstOrNull { it.sets > 0 } ?: return ""
    val loadLabel = when (val load = primary.load) {
        Load.Bodyweight -> stringResource(R.string.analysis_basis_bodyweight)
        is Load.Weighted -> {
            val unitSuffix = if (load.unit == WeightUnit.KG) "kg" else "lb"
            val amountStr = formatCompactNumber(load.amount)
            when (load.basis) {
                WeightBasis.ADDED -> "+$amountStr$unitSuffix"
                WeightBasis.ASSISTED -> "-$amountStr$unitSuffix"
                WeightBasis.BODYWEIGHT -> stringResource(R.string.analysis_basis_bodyweight)
                WeightBasis.TOTAL, WeightBasis.PER_SIDE -> "$amountStr$unitSuffix"
            }
        }
    }
    val repsPart = when (val reps = primary.reps) {
        is RepsSpec.Uniform -> if (primary.sets == 1) "× ${reps.reps}" else "${primary.sets}×${reps.reps}"
        is RepsSpec.PerSet -> reps.counts.joinToString("/")
    }
    return if (groups.size > 1) {
        "$loadLabel $repsPart +${groups.size - 1}"
    } else {
        "$loadLabel $repsPart"
    }
}

@StringRes
fun categoryLabelRes(category: AnalysisMuscleCategory): Int = when (category) {
    AnalysisMuscleCategory.BACK -> R.string.analysis_category_back
    AnalysisMuscleCategory.CHEST -> R.string.analysis_category_chest
    AnalysisMuscleCategory.LEGS -> R.string.analysis_category_legs
    AnalysisMuscleCategory.SHOULDERS -> R.string.analysis_category_shoulders
    AnalysisMuscleCategory.ARMS -> R.string.analysis_category_arms
    AnalysisMuscleCategory.CORE -> R.string.analysis_category_core
    AnalysisMuscleCategory.CARDIO -> R.string.analysis_category_cardio
    AnalysisMuscleCategory.OTHER -> R.string.analysis_category_other
}

@StringRes
fun balanceLabelRes(balance: PushPullBalance): Int? = when (balance) {
    PushPullBalance.BALANCED -> R.string.analysis_balance_balanced
    PushPullBalance.PUSH_HEAVY -> R.string.analysis_balance_push_heavy
    PushPullBalance.PULL_HEAVY -> R.string.analysis_balance_pull_heavy
    PushPullBalance.INSUFFICIENT_DATA -> null
}

@StringRes
fun basisLabelRes(basis: WeightBasis): Int = when (basis) {
    WeightBasis.TOTAL -> R.string.analysis_basis_total
    WeightBasis.PER_SIDE -> R.string.analysis_basis_per_side
    WeightBasis.BODYWEIGHT -> R.string.analysis_basis_bodyweight
    WeightBasis.ADDED -> R.string.analysis_basis_added
    WeightBasis.ASSISTED -> R.string.analysis_basis_assisted
}

@StringRes
fun rangeLabelRes(range: ExerciseHistoryRange): Int = when (range) {
    ExerciseHistoryRange.WEEK -> R.string.analysis_history_range_week
    ExerciseHistoryRange.MONTH -> R.string.analysis_history_range_month
    ExerciseHistoryRange.THREE_MONTHS -> R.string.analysis_history_range_three_months
    ExerciseHistoryRange.ALL -> R.string.analysis_history_range_all
}

@Composable
fun formatMuscleFilterLabel(filter: MuscleFilter): String = when (filter) {
    MuscleFilter.All -> stringResource(R.string.analysis_library_filter_all)
    is MuscleFilter.Specific -> filter.muscle.displayNameZh
    MuscleFilter.Other -> stringResource(R.string.analysis_library_filter_other)
}

@Composable
fun formatMuscleDisplayName(muscle: MuscleGroup?): String =
    muscle?.displayNameZh ?: stringResource(R.string.analysis_library_filter_other)
