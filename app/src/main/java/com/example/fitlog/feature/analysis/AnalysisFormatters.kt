package com.example.fitlog.feature.analysis

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.example.fitlog.R
import com.example.fitlog.core.analysis.AnalysisMuscleCategory
import com.example.fitlog.core.analysis.BestSetPerformance
import com.example.fitlog.core.analysis.CoachActionAdvice
import com.example.fitlog.core.analysis.CoachDiagnosis
import com.example.fitlog.core.analysis.CoachHeadline
import com.example.fitlog.core.analysis.ExerciseHistoryRange
import com.example.fitlog.core.analysis.LiftTrendDirection
import com.example.fitlog.core.analysis.MonthlyTonnageItem
import com.example.fitlog.core.analysis.PushPullBalance
import com.example.fitlog.core.analysis.RepRangeFocus
import com.example.fitlog.core.analysis.SetsSummary
import com.example.fitlog.core.analysis.TrainingRhythmStatus
import com.example.fitlog.core.model.Load
import com.example.fitlog.core.model.MuscleGroup
import com.example.fitlog.core.model.RepsSpec
import com.example.fitlog.core.model.SetGroup
import com.example.fitlog.core.model.WeightBasis
import com.example.fitlog.core.model.WeightUnit
import com.example.fitlog.core.ui.format.formatMonthLabel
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
fun formatSetsSummary(summary: SetsSummary): String = when (summary) {
    SetsSummary.Empty -> ""
    is SetsSummary.Uniform -> "${summary.sets}×${summary.reps}"
    is SetsSummary.PerSet -> summary.counts.joinToString("/")
    is SetsSummary.MixedTotal -> stringResource(R.string.analysis_sets_summary_total, summary.totalSets)
}

@Composable
fun formatDaysSinceTrained(days: Int?): String = when {
    days == null -> stringResource(R.string.analysis_days_ago_never)
    days <= 0 -> stringResource(R.string.analysis_days_ago_today)
    days == 1 -> stringResource(R.string.analysis_days_ago_yesterday)
    else -> stringResource(R.string.analysis_days_ago_n, days)
}

@Composable
fun formatLiftTrendPill(direction: LiftTrendDirection, deltaPercent: Double?): String = when (direction) {
    LiftTrendDirection.UP -> {
        val pct = String.format(Locale.US, "%.1f", abs(deltaPercent ?: 0.0))
        "↑ $pct%"
    }
    LiftTrendDirection.DOWN -> {
        val pct = String.format(Locale.US, "%.1f", abs(deltaPercent ?: 0.0))
        "↓ $pct%"
    }
    LiftTrendDirection.FLAT -> "→ ${stringResource(R.string.analysis_core_lifts_flat)}"
}

@Composable
fun formatCoachDiagnosis(diagnosis: CoachDiagnosis): String {
    val headlineText = stringResource(
        when (diagnosis.headline) {
            CoachHeadline.NO_RECENT_DATA -> R.string.analysis_coach_headline_no_data
            CoachHeadline.PROGRESSION_STRONG -> R.string.analysis_coach_headline_progression_strong
            CoachHeadline.LIFT_TRENDING_UP -> R.string.analysis_coach_headline_lift_trending_up
            CoachHeadline.WEEKLY_VOLUME_ON_TRACK -> R.string.analysis_coach_headline_volume_on_track
            CoachHeadline.VOLUME_LOW -> R.string.analysis_coach_headline_volume_low
            CoachHeadline.STEADY -> R.string.analysis_coach_headline_steady
        },
    )
    val advice = diagnosis.advice ?: return headlineText

    val adviceText = when (advice) {
        is CoachActionAdvice.NeglectedMuscle -> {
            val muscleName = stringResource(categoryLabelRes(advice.category))
            if (advice.daysSinceLastTrained != null) {
                stringResource(
                    R.string.analysis_coach_advice_neglected_days,
                    muscleName,
                    advice.daysSinceLastTrained,
                )
            } else {
                stringResource(
                    R.string.analysis_coach_advice_neglected_none,
                    muscleName,
                )
            }
        }
        is CoachActionAdvice.PushPullImbalance -> {
            when (advice.balance) {
                PushPullBalance.PUSH_HEAVY -> stringResource(R.string.analysis_coach_advice_push_heavy)
                PushPullBalance.PULL_HEAVY -> stringResource(R.string.analysis_coach_advice_pull_heavy)
                else -> ""
            }
        }
        is CoachActionAdvice.BelowSweetSpot -> {
            val muscleName = stringResource(categoryLabelRes(advice.category))
            stringResource(
                R.string.analysis_coach_advice_below_sweet_spot,
                muscleName,
                advice.effectiveSets,
            )
        }
    }
    if (adviceText.isEmpty()) return headlineText
    val separator = if (headlineText.endsWith(".")) " " else ""
    return headlineText + separator + adviceText
}

@Composable
fun formatMonthlyTonnageSubtitle(item: MonthlyTonnageItem): String {
    val monthTitle = stringResource(
        R.string.calendar_month_title,
        item.yearMonth.year,
        formatMonthLabel(item.yearMonth.monthValue),
    )
    val (valueText, isTon) = formatVolumeTonsOrKg(item.totalVolumeKg)
    return if (isTon) {
        stringResource(R.string.analysis_archive_tonnage_subtitle_ton, monthTitle, valueText)
    } else {
        stringResource(R.string.analysis_archive_tonnage_subtitle_kg, monthTitle, valueText)
    }
}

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
            val unitSuffix = stringResource(
                if (load.unit == WeightUnit.KG) R.string.exercise_unit_kg else R.string.exercise_unit_lb,
            )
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
fun trainingRhythmStatusLabelRes(status: TrainingRhythmStatus): Int? = when (status) {
    TrainingRhythmStatus.CONSISTENT -> R.string.analysis_training_rhythm_status_consistent
    TrainingRhythmStatus.BUILDING -> R.string.analysis_training_rhythm_status_building
    TrainingRhythmStatus.IRREGULAR -> R.string.analysis_training_rhythm_status_irregular
    TrainingRhythmStatus.NO_DATA -> null
}

@StringRes
fun repRangeFocusLabelRes(focus: RepRangeFocus): Int? = when (focus) {
    RepRangeFocus.STRENGTH -> R.string.analysis_rep_range_focus_strength
    RepRangeFocus.HYPERTROPHY -> R.string.analysis_rep_range_focus_hypertrophy
    RepRangeFocus.ENDURANCE -> R.string.analysis_rep_range_focus_endurance
    RepRangeFocus.BALANCED -> R.string.analysis_rep_range_focus_balanced
    RepRangeFocus.NONE -> null
}

fun formatTonnageDeltaPill(deltaPercent: Double): String {
    val pct = String.format(Locale.US, "%.1f", abs(deltaPercent))
    return when {
        deltaPercent > 0.0 -> "↑ $pct%"
        deltaPercent < 0.0 -> "↓ $pct%"
        else -> "→ 0.0%"
    }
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
    is MuscleFilter.Specific -> stringResource(categoryLabelRes(AnalysisMuscleCategory.fromMuscleGroup(filter.muscle)))
    MuscleFilter.Other -> stringResource(R.string.analysis_library_filter_other)
}

@Composable
fun formatMuscleDisplayName(muscle: MuscleGroup?): String =
    stringResource(categoryLabelRes(AnalysisMuscleCategory.fromMuscleGroup(muscle)))
