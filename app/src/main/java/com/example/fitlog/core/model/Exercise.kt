package com.example.fitlog.core.model

import kotlinx.serialization.Serializable

@Serializable
@JvmInline
value class ExerciseId(val value: String)

@Serializable
enum class WeightUnit {
    KG,
    LB,
}

@Serializable
enum class WeightBasis {
    TOTAL,
    PER_SIDE,
    BODYWEIGHT,
    ADDED,
    ASSISTED,
}

@Serializable
data class ExerciseDefinition(
    val id: ExerciseId,
    val canonicalName: String,
    val aliases: List<String> = emptyList(),
    val defaultBasis: WeightBasis = WeightBasis.TOTAL,
    val defaultUnit: WeightUnit = WeightUnit.KG,
    val focusTags: List<String> = emptyList(),
)
