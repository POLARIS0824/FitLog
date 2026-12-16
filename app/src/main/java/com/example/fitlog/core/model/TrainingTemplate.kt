package com.example.fitlog.core.model

import kotlinx.serialization.Serializable

@Serializable
@JvmInline
value class TrainingTemplateId(val value: String)

@Serializable
data class TrainingTemplate(
    val id: TrainingTemplateId,
    val name: String,
    val muscleGroups: List<MuscleGroup> = emptyList(),
    val keywords: List<String> = emptyList(),
    val exerciseIds: List<ExerciseId> = emptyList(),
    val aliases: List<String> = emptyList(),
)

fun List<TrainingTemplate>.findByTag(tag: String): TrainingTemplate? {
    val key = normalizeLookupKey(tag)
    if (key.isEmpty()) return null
    return firstOrNull { normalizeLookupKey(it.name) == key }
        ?: firstOrNull { template ->
            template.aliases.any { normalizeLookupKey(it) == key }
        }
}
