package com.example.fitlog.core.vault

import com.example.fitlog.core.model.ExerciseDefinition
import com.example.fitlog.core.model.MuscleGroup
import com.example.fitlog.core.model.TrainingTemplate

object CatalogSearchMatcher {
    fun matchesExercise(exercise: ExerciseDefinition, rawQuery: String): Boolean =
        scoreExercise(exercise, normalizeTokens(rawQuery)) != null

    fun searchExercises(
        exercises: List<ExerciseDefinition>,
        rawQuery: String,
    ): List<ExerciseDefinition> {
        val tokens = normalizeTokens(rawQuery)
        if (tokens.isEmpty()) return exercises
        val fullQuery = rawQuery.trim()
        return exercises.mapIndexedNotNull { index, exercise ->
            val score = scoreExercise(exercise, tokens, fullQuery) ?: return@mapIndexedNotNull null
            Triple(score, index, exercise)
        }.sortedWith(compareBy<Triple<Int, Int, ExerciseDefinition>> { it.first }.thenBy { it.second })
            .map { it.third }
    }

    fun matchesTemplate(template: TrainingTemplate, rawQuery: String): Boolean =
        scoreTemplate(template, normalizeTokens(rawQuery)) != null

    fun searchTemplates(
        templates: List<TrainingTemplate>,
        rawQuery: String,
    ): List<TrainingTemplate> {
        val tokens = normalizeTokens(rawQuery)
        if (tokens.isEmpty()) return templates
        val fullQuery = rawQuery.trim()
        return templates.mapIndexedNotNull { index, template ->
            val score = scoreTemplate(template, tokens, fullQuery) ?: return@mapIndexedNotNull null
            Triple(score, index, template)
        }.sortedWith(compareBy<Triple<Int, Int, TrainingTemplate>> { it.first }.thenBy { it.second })
            .map { it.third }
    }

    private fun scoreExercise(
        exercise: ExerciseDefinition,
        tokens: List<String>,
        fullQuery: String = tokens.joinToString(" "),
    ): Int? {
        if (tokens.isEmpty()) return 0
        val searchableFields = buildList {
            add(exercise.canonicalName)
            addAll(exercise.aliases)
            exercise.primaryMuscle?.let { addMuscleTerms(it) }
            exercise.secondaryMuscles.forEach { addMuscleTerms(it) }
            exercise.equipment?.let {
                add(it.displayNameZh)
                addAll(it.searchTerms)
            }
        }
        if (!tokens.all { token -> searchableFields.any { it.contains(token, ignoreCase = true) } }) {
            return null
        }
        return when {
            exercise.canonicalName.equals(fullQuery, ignoreCase = true) -> 0
            exercise.canonicalName.startsWith(fullQuery, ignoreCase = true) -> 1
            exercise.canonicalName.contains(fullQuery, ignoreCase = true) -> 2
            exercise.aliases.any { it.equals(fullQuery, ignoreCase = true) || it.startsWith(fullQuery, ignoreCase = true) } -> 3
            exercise.aliases.any { it.contains(fullQuery, ignoreCase = true) } -> 4
            exercise.primaryMuscle?.matchesToken(fullQuery) == true -> 5
            else -> 6
        }
    }

    private fun scoreTemplate(
        template: TrainingTemplate,
        tokens: List<String>,
        fullQuery: String = tokens.joinToString(" "),
    ): Int? {
        if (tokens.isEmpty()) return 0
        val searchableFields = buildList {
            add(template.name)
            addAll(template.aliases)
            addAll(template.keywords)
            template.muscleGroups.forEach { addMuscleTerms(it) }
        }
        if (!tokens.all { token -> searchableFields.any { it.contains(token, ignoreCase = true) } }) {
            return null
        }
        return when {
            template.name.equals(fullQuery, ignoreCase = true) -> 0
            template.name.startsWith(fullQuery, ignoreCase = true) -> 1
            template.name.contains(fullQuery, ignoreCase = true) -> 2
            template.aliases.any { it.equals(fullQuery, ignoreCase = true) || it.startsWith(fullQuery, ignoreCase = true) } -> 3
            template.aliases.any { it.contains(fullQuery, ignoreCase = true) } -> 4
            template.keywords.any { it.equals(fullQuery, ignoreCase = true) || it.startsWith(fullQuery, ignoreCase = true) } -> 5
            template.keywords.any { it.contains(fullQuery, ignoreCase = true) } -> 6
            else -> 7
        }
    }

    private fun MutableList<String>.addMuscleTerms(muscle: MuscleGroup) {
        add(muscle.displayNameZh)
        addAll(muscle.searchTerms)
    }

    private fun MuscleGroup.matchesToken(token: String): Boolean =
        displayNameZh.contains(token, ignoreCase = true) ||
            searchTerms.any { it.contains(token, ignoreCase = true) }

    private fun normalizeTokens(rawQuery: String): List<String> =
        rawQuery.trim()
            .split(Regex("\\s+"))
            .filter { it.isNotEmpty() }
}
