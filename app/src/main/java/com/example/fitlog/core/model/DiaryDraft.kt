package com.example.fitlog.core.model

import kotlinx.serialization.Serializable

@Serializable
enum class TrainingFocus(val tag: String) {
    CHEST_TRICEPS("胸➕三头"),
    BACK_BICEPS("背➕二头"),
    LEGS_SHOULDERS("腿➕肩"),
    FULL_BODY("全身训练"),
    CARDIO("有氧恢复"),
    REST("休息日"),
    NOTE_ONLY(""),
}

@Serializable
sealed interface Load {
    @Serializable
    data object Bodyweight : Load

    @Serializable
    data class Weighted(
        val amount: Double,
        val unit: WeightUnit = WeightUnit.KG,
        val basis: WeightBasis = WeightBasis.TOTAL,
    ) : Load
}

@Serializable
sealed interface RepsSpec {
    @Serializable
    data class Uniform(val reps: Int) : RepsSpec

    @Serializable
    data class PerSet(val counts: List<Int>) : RepsSpec
}

@Serializable
data class SetGroup(
    val load: Load,
    val sets: Int,
    val reps: RepsSpec,
)

@Serializable
data class ExerciseEntry(
    val localId: String,
    val exerciseId: ExerciseId,
    val canonicalName: String,
    val groups: List<SetGroup>,
    val completed: Boolean = false,
)

@Serializable
data class DiaryDraft(
    val date: DiaryDate,
    val focus: TrainingFocus? = null,
    val exercises: List<ExerciseEntry> = emptyList(),
    val notes: List<String> = emptyList(),
)
