package com.example.fitlog.core.vault

import com.example.fitlog.core.model.ExerciseDefinition
import com.example.fitlog.core.model.ExerciseId
import com.example.fitlog.core.model.TrainingTemplate
import com.example.fitlog.core.model.TrainingTemplateId
import com.example.fitlog.core.model.Vault
import java.io.File
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withContext
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

class DuplicateTemplateNameException(
    val templateName: String,
) : IllegalArgumentException("Template already exists: $templateName")

class TrainingTemplateStore {
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
    }

    private val listSerializer = ListSerializer(TrainingTemplate.serializer())
    private val cache = ConcurrentHashMap<String, List<TrainingTemplate>>()
    private val _changes = MutableSharedFlow<String>(extraBufferCapacity = 64)
    val changes: SharedFlow<String> = _changes.asSharedFlow()

    fun observe(
        vault: Vault,
        seedCatalog: List<ExerciseDefinition> = ExerciseCatalogStore.DEFAULT_EXERCISES,
    ): Flow<List<TrainingTemplate>> {
        val key = canonicalVaultKey(vault)
        return flow {
            emit(ensureInitialized(vault, seedCatalog))
            changes.filter { it == key }.collect {
                emit(cache[key] ?: load(vault))
            }
        }
    }

    suspend fun hasSavedTemplates(vault: Vault): Boolean = withContext(Dispatchers.IO) {
        val decoded = runCatching { decodeOrNull(templatesFile(vault)) }.getOrNull()
        !decoded.isNullOrEmpty()
    }

    suspend fun load(vault: Vault): List<TrainingTemplate> = withContext(Dispatchers.IO) {
        val key = canonicalVaultKey(vault)
        val decoded = decodeOrNull(templatesFile(vault))
        if (decoded != null) {
            cache[key] = decoded
        } else {
            cache.remove(key)
        }
        decoded.orEmpty()
    }

    suspend fun ensureInitialized(
        vault: Vault,
        seedCatalog: List<ExerciseDefinition> = ExerciseCatalogStore.DEFAULT_EXERCISES,
    ): List<TrainingTemplate> {
        val key = canonicalVaultKey(vault)
        cache[key]?.let { return it }
        var seeded = false
        val result = VaultWriteCoordinator.write(vault) {
            cache[key]?.let { return@write it }
            val file = templatesFile(vault)
            val loaded = decodeOrNull(file) ?: run {
                val initial = defaultTemplates(seedCatalog)
                writeTextAtomically(file, json.encodeToString(listSerializer, initial))
                seeded = true
                initial
            }
            cache[key] = loaded
            loaded
        }
        if (seeded) {
            _changes.tryEmit(key)
        }
        return result
    }

    suspend fun save(vault: Vault, templates: List<TrainingTemplate>) {
        val key = canonicalVaultKey(vault)
        VaultWriteCoordinator.write(vault) {
            writeTextAtomically(templatesFile(vault), json.encodeToString(listSerializer, templates))
            cache[key] = templates
        }
        _changes.tryEmit(key)
    }

    suspend fun createTemplate(
        vault: Vault,
        rawName: String,
        seedCatalog: List<ExerciseDefinition> = ExerciseCatalogStore.DEFAULT_EXERCISES,
    ): Pair<TrainingTemplate, List<TrainingTemplate>> {
        val trimmed = rawName.trim()
        require(trimmed.isNotEmpty()) { "Template name must not be blank" }
        val key = canonicalVaultKey(vault)
        lateinit var outcome: Pair<TrainingTemplate, List<TrainingTemplate>>
        VaultWriteCoordinator.write(vault) {
            val current = readOrSeedLocked(vault, key, seedCatalog)
            if (current.any { it.name.trim().equals(trimmed, ignoreCase = true) }) {
                throw DuplicateTemplateNameException(trimmed)
            }
            val existingIds = current.mapTo(HashSet()) { it.id.value }
            var candidate: String
            do {
                candidate = "template_${UUID.randomUUID().toString().replace("-", "").take(12)}"
            } while (candidate in existingIds)
            val created = TrainingTemplate(
                id = TrainingTemplateId(candidate),
                name = trimmed,
                exerciseIds = emptyList(),
            )
            val updated = current + created
            writeTextAtomically(templatesFile(vault), json.encodeToString(listSerializer, updated))
            cache[key] = updated
            outcome = created to updated
        }
        _changes.tryEmit(key)
        return outcome
    }

    suspend fun renameTemplate(
        vault: Vault,
        id: TrainingTemplateId,
        rawName: String,
        seedCatalog: List<ExerciseDefinition> = ExerciseCatalogStore.DEFAULT_EXERCISES,
    ): List<TrainingTemplate> {
        val trimmed = rawName.trim()
        require(trimmed.isNotEmpty()) { "Template name must not be blank" }
        return mutateTemplates(vault, seedCatalog) { current ->
            val target = current.firstOrNull { it.id == id } ?: return@mutateTemplates current
            if (target.name.trim().equals(trimmed, ignoreCase = true) && target.name == trimmed) {
                return@mutateTemplates current
            }
            if (current.any { it.id != id && it.name.trim().equals(trimmed, ignoreCase = true) }) {
                throw DuplicateTemplateNameException(trimmed)
            }
            current.map { template ->
                if (template.id == id) template.copy(name = trimmed) else template
            }
        }
    }

    suspend fun deleteTemplate(
        vault: Vault,
        id: TrainingTemplateId,
        seedCatalog: List<ExerciseDefinition> = ExerciseCatalogStore.DEFAULT_EXERCISES,
    ): List<TrainingTemplate> = mutateTemplates(vault, seedCatalog) { current ->
        current.filterNot { it.id == id }
    }

    suspend fun reorderTemplates(
        vault: Vault,
        orderedIds: List<TrainingTemplateId>,
        seedCatalog: List<ExerciseDefinition> = ExerciseCatalogStore.DEFAULT_EXERCISES,
    ): List<TrainingTemplate> = mutateTemplates(vault, seedCatalog) { current ->
        val byId = current.associateBy { it.id }
        val reordered = orderedIds.mapNotNull { byId[it] }
        val seen = reordered.mapTo(HashSet()) { it.id }
        reordered + current.filterNot { it.id in seen }
    }

    suspend fun addExercise(
        vault: Vault,
        templateId: TrainingTemplateId,
        exerciseId: ExerciseId,
        seedCatalog: List<ExerciseDefinition> = ExerciseCatalogStore.DEFAULT_EXERCISES,
    ): List<TrainingTemplate> = mutateTemplates(vault, seedCatalog) { current ->
        current.map { template ->
            if (template.id == templateId && exerciseId !in template.exerciseIds) {
                template.copy(exerciseIds = template.exerciseIds + exerciseId)
            } else {
                template
            }
        }
    }

    suspend fun removeExercise(
        vault: Vault,
        templateId: TrainingTemplateId,
        exerciseId: ExerciseId,
        seedCatalog: List<ExerciseDefinition> = ExerciseCatalogStore.DEFAULT_EXERCISES,
    ): List<TrainingTemplate> = mutateTemplates(vault, seedCatalog) { current ->
        current.map { template ->
            if (template.id == templateId) {
                template.copy(exerciseIds = template.exerciseIds.filterNot { it == exerciseId })
            } else {
                template
            }
        }
    }

    suspend fun reorderExercises(
        vault: Vault,
        templateId: TrainingTemplateId,
        orderedExerciseIds: List<ExerciseId>,
        seedCatalog: List<ExerciseDefinition> = ExerciseCatalogStore.DEFAULT_EXERCISES,
    ): List<TrainingTemplate> = mutateTemplates(vault, seedCatalog) { current ->
        current.map { template ->
            if (template.id != templateId) {
                template
            } else {
                val existing = template.exerciseIds.toSet()
                val reordered = orderedExerciseIds.filter { it in existing }.distinct()
                val seen = reordered.toSet()
                template.copy(exerciseIds = reordered + template.exerciseIds.filterNot { it in seen })
            }
        }
    }

    private suspend fun mutateTemplates(
        vault: Vault,
        seedCatalog: List<ExerciseDefinition>,
        transform: (List<TrainingTemplate>) -> List<TrainingTemplate>,
    ): List<TrainingTemplate> {
        val key = canonicalVaultKey(vault)
        var changed = false
        val result = VaultWriteCoordinator.write(vault) {
            val current = readOrSeedLocked(vault, key, seedCatalog)
            val updated = transform(current)
            if (updated != current) {
                writeTextAtomically(templatesFile(vault), json.encodeToString(listSerializer, updated))
                cache[key] = updated
                changed = true
            }
            updated
        }
        if (changed) {
            _changes.tryEmit(key)
        }
        return result
    }

    private fun readOrSeedLocked(
        vault: Vault,
        key: String,
        seedCatalog: List<ExerciseDefinition>,
    ): List<TrainingTemplate> {
        cache[key]?.let { return it }
        val file = templatesFile(vault)
        val loaded = decodeOrNull(file) ?: defaultTemplates(seedCatalog).also {
            writeTextAtomically(file, json.encodeToString(listSerializer, it))
        }
        cache[key] = loaded
        return loaded
    }

    private fun decodeOrNull(file: File): List<TrainingTemplate>? {
        if (!file.isFile) return null
        val raw = file.readText(Charsets.UTF_8)
        if (raw.isBlank()) return null
        return json.decodeFromString(listSerializer, raw)
    }

    private fun templatesFile(vault: Vault): File =
        File(File(vault.rootPath, METADATA_DIR), TEMPLATES_FILE_NAME)

    companion object {
        private const val METADATA_DIR = ".fitlog"
        private const val TEMPLATES_FILE_NAME = "templates.json"

        val PRESET_TEMPLATES: List<TrainingTemplate>
            get() = PresetCatalogLoader.templates

        fun defaultTemplates(
            catalog: List<ExerciseDefinition> = ExerciseCatalogStore.DEFAULT_EXERCISES,
        ): List<TrainingTemplate> {
            val availableIds = catalog.mapTo(HashSet()) { it.id }
            return PresetCatalogLoader.defaultStarterTemplates.map { preset ->
                preset.copy(
                    exerciseIds = preset.exerciseIds.filter { it in availableIds },
                )
            }
        }
    }
}
