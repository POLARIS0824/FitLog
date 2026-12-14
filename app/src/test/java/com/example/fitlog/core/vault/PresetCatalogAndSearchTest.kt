package com.example.fitlog.core.vault

import com.example.fitlog.core.model.ExerciseId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PresetCatalogAndSearchTest {
    @Test
    fun presetJsonFiles_haveConsistentIdsAndCompactMetadata() {
        val exercises = PresetCatalogLoader.exercises
        val templates = PresetCatalogLoader.templates
        val starterTemplates = PresetCatalogLoader.defaultStarterTemplates

        assertTrue(exercises.size in 35..50)
        assertTrue(templates.size >= 8)
        assertEquals(5, starterTemplates.size)

        val exerciseIds = exercises.map { it.id }
        assertEquals(exerciseIds.size, exerciseIds.toSet().size)
        val canonicalNames = exercises.map { it.canonicalName.trim().lowercase() }
        assertEquals(canonicalNames.size, canonicalNames.toSet().size)

        exercises.forEach { def ->
            assertTrue("Missing aliases for ${def.id.value}", def.aliases.isNotEmpty())
            assertTrue("Missing primaryMuscle for ${def.id.value}", def.primaryMuscle != null)
            assertTrue("Missing equipment for ${def.id.value}", def.equipment != null)
        }

        val exerciseIdSet = exerciseIds.toSet()
        val templateIds = templates.map { it.id }
        assertEquals(templateIds.size, templateIds.toSet().size)
        val templateNames = templates.map { it.name.trim().lowercase() }
        assertEquals(templateNames.size, templateNames.toSet().size)

        templates.forEach { template ->
            assertTrue("Template name too long: ${template.name}", template.name.length <= 8)
            assertTrue("Missing muscleGroups for ${template.id.value}", template.muscleGroups.isNotEmpty())
            assertTrue("Missing keywords for ${template.id.value}", template.keywords.isNotEmpty())
            assertTrue("Empty exerciseIds for ${template.id.value}", template.exerciseIds.isNotEmpty())
            template.exerciseIds.forEach { exerciseId ->
                assertTrue(
                    "Template ${template.id.value} references unknown exercise ${exerciseId.value}",
                    exerciseId in exerciseIdSet,
                )
            }
        }
    }

    @Test
    fun searchExercises_matchesNameAliasMuscleEquipmentAndMultiToken() {
        val exercises = PresetCatalogLoader.exercises

        val benchResults = CatalogSearchMatcher.searchExercises(exercises, "卧推")
        assertTrue(benchResults.isNotEmpty())
        assertTrue(benchResults.any { it.id == ExerciseId("barbell_bench_press") })

        val rdlResults = CatalogSearchMatcher.searchExercises(exercises, "rdl")
        assertEquals(ExerciseId("romanian_deadlift"), rdlResults.first().id)

        val dumbbellChest = CatalogSearchMatcher.searchExercises(exercises, "哑铃 胸")
        assertTrue(dumbbellChest.isNotEmpty())
        assertTrue(dumbbellChest.any { it.id == ExerciseId("dumbbell_flat_bench_press") })
        assertFalse(dumbbellChest.any { it.id == ExerciseId("barbell_bench_press") })

        val cardioResults = CatalogSearchMatcher.searchExercises(exercises, "有氧")
        assertTrue(cardioResults.any { it.id == ExerciseId("treadmill_run") })
    }

    @Test
    fun searchTemplates_matchesNameKeywordsAndMuscleGroups() {
        val templates = PresetCatalogLoader.templates

        val pplResults = CatalogSearchMatcher.searchTemplates(templates, "ppl")
        assertEquals(
            setOf("推日", "拉日"),
            pplResults.map { it.name }.toSet(),
        )

        val gluteResults = CatalogSearchMatcher.searchTemplates(templates, "臀")
        assertTrue(gluteResults.any { it.name == "腿部与核心" })
        assertTrue(gluteResults.any { it.name == "下肢" })

        val chestResults = CatalogSearchMatcher.searchTemplates(templates, "胸")
        assertTrue(chestResults.any { it.name == "胸肌与三头" })
        assertTrue(chestResults.any { it.name == "推日" })
    }
}
