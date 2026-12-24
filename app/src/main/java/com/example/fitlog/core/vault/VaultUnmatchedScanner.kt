package com.example.fitlog.core.vault

import com.example.fitlog.core.markdown.DiaryMarkdownParser
import com.example.fitlog.core.model.DiaryDate
import com.example.fitlog.core.model.ExerciseDefinition
import com.example.fitlog.core.model.TrainingTemplate
import com.example.fitlog.core.model.Vault
import com.example.fitlog.core.model.normalizeLookupKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class UnmatchedVaultItem(
    val rawName: String,
    val normalizedKey: String,
    val occurrenceCount: Int,
    val latestDate: DiaryDate,
)

data class VaultUnmatchedReport(
    val unmatchedExercises: List<UnmatchedVaultItem> = emptyList(),
    val unmatchedFocusTags: List<UnmatchedVaultItem> = emptyList(),
    val scannedDiaryCount: Int = 0,
)

class VaultUnmatchedScanner(
    private val diaryFileStore: DiaryFileStore,
) {
    private data class MutableAccumulator(
        var rawName: String,
        var occurrenceCount: Int,
        var latestDate: DiaryDate,
    )

    suspend fun scan(
        vault: Vault,
        catalog: List<ExerciseDefinition>,
        templates: List<TrainingTemplate>,
    ): VaultUnmatchedReport = withContext(Dispatchers.IO) {
        val entries = diaryFileStore.listDiaries(vault)
        val knownTemplateKeys = buildSet {
            for (template in templates) {
                val nameKey = normalizeLookupKey(template.name)
                if (nameKey.isNotEmpty()) {
                    add(nameKey)
                }
                for (alias in template.aliases) {
                    val aliasKey = normalizeLookupKey(alias)
                    if (aliasKey.isNotEmpty()) {
                        add(aliasKey)
                    }
                }
            }
        }

        val exerciseAcc = LinkedHashMap<String, MutableAccumulator>()
        val focusAcc = LinkedHashMap<String, MutableAccumulator>()
        var scannedCount = 0

        for (entry in entries) {
            val raw = diaryFileStore.readRaw(vault, entry.date) ?: continue
            scannedCount += 1
            val draft = DiaryMarkdownParser.parse(entry.date, raw, catalog)

            val focus = draft.focus
            if (focus != null && !draft.isRestDay) {
                val rawTag = focus.tag.trim()
                val focusKey = normalizeLookupKey(rawTag)
                if (
                    focusKey.isNotEmpty() &&
                    focusKey !in knownTemplateKeys &&
                    com.example.fitlog.core.model.validateTemplateName(rawTag, templates) is com.example.fitlog.core.model.NameValidationResult.Valid
                ) {
                    recordOccurrence(focusAcc, focusKey, rawTag, entry.date)
                }
            }

            for (exercise in draft.exercises) {
                if (!exercise.exerciseId.value.startsWith(PARSED_EXERCISE_ID_PREFIX)) continue
                val rawName = exercise.displayName.trim()
                val exerciseKey = normalizeLookupKey(rawName)
                if (
                    exerciseKey.isNotEmpty() &&
                    com.example.fitlog.core.model.validateExerciseName(rawName) is com.example.fitlog.core.model.NameValidationResult.Valid
                ) {
                    recordOccurrence(exerciseAcc, exerciseKey, rawName, entry.date)
                }
            }
        }

        VaultUnmatchedReport(
            unmatchedExercises = exerciseAcc.toSortedItems(),
            unmatchedFocusTags = focusAcc.toSortedItems(),
            scannedDiaryCount = scannedCount,
        )
    }

    private fun recordOccurrence(
        map: MutableMap<String, MutableAccumulator>,
        key: String,
        rawName: String,
        date: DiaryDate,
    ) {
        val existing = map[key]
        if (existing == null) {
            map[key] = MutableAccumulator(
                rawName = rawName,
                occurrenceCount = 1,
                latestDate = date,
            )
        } else {
            existing.occurrenceCount += 1
            if (date > existing.latestDate) {
                existing.latestDate = date
                existing.rawName = rawName
            }
        }
    }

    private fun Map<String, MutableAccumulator>.toSortedItems(): List<UnmatchedVaultItem> =
        entries
            .map { (key, acc) ->
                UnmatchedVaultItem(
                    rawName = acc.rawName,
                    normalizedKey = key,
                    occurrenceCount = acc.occurrenceCount,
                    latestDate = acc.latestDate,
                )
            }
            .sortedWith(
                compareByDescending<UnmatchedVaultItem> { it.occurrenceCount }
                    .thenByDescending { it.latestDate.iso }
                    .thenBy { it.rawName },
            )

    private companion object {
        const val PARSED_EXERCISE_ID_PREFIX = "parsed_"
    }
}
