package com.example.fitlog.core.vault

import com.example.fitlog.core.model.ExerciseDefinition
import com.example.fitlog.core.model.TrainingTemplate
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

object PresetCatalogLoader {
    private const val EXERCISES_RESOURCE = "/presets/exercises.json"
    private const val TEMPLATES_RESOURCE = "/presets/templates.json"

    private val DEFAULT_STARTER_TEMPLATE_IDS = setOf(
        "preset_chest_triceps",
        "preset_back_biceps",
        "preset_legs_core",
        "preset_shoulders",
        "preset_full_body",
    )

    private val json = Json {
        ignoreUnknownKeys = true
    }

    val exercises: List<ExerciseDefinition> by lazy {
        val raw = readResourceText(EXERCISES_RESOURCE)
        json.decodeFromString(ListSerializer(ExerciseDefinition.serializer()), raw)
    }

    val templates: List<TrainingTemplate> by lazy {
        val raw = readResourceText(TEMPLATES_RESOURCE)
        json.decodeFromString(ListSerializer(TrainingTemplate.serializer()), raw)
    }

    val defaultStarterTemplates: List<TrainingTemplate> by lazy {
        templates.filter { it.id.value in DEFAULT_STARTER_TEMPLATE_IDS }
    }

    private fun readResourceText(path: String): String {
        val stream = PresetCatalogLoader::class.java.getResourceAsStream(path)
            ?: error("Missing preset resource: $path")
        return stream.bufferedReader(Charsets.UTF_8).use { it.readText() }
    }
}
