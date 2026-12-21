package com.example.fitlog.core.vault

import com.example.fitlog.core.model.ExerciseDefinition
import com.example.fitlog.core.model.ExerciseId
import com.example.fitlog.core.model.NameValidationError
import com.example.fitlog.core.model.NameValidationResult
import com.example.fitlog.core.model.TemplateNameConstraints
import com.example.fitlog.core.model.TrainingTemplate
import com.example.fitlog.core.model.TrainingTemplateId
import com.example.fitlog.core.model.Vault
import com.example.fitlog.core.model.normalizeLookupKey
import com.example.fitlog.core.model.validateTemplateName
import java.io.File
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CancellationException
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

class InvalidTemplateNameException(
    val error: NameValidationError,
) : IllegalArgumentException("Invalid template name: $error")

class TemplateLimitExceededException(
    val maxCount: Int,
) : IllegalStateException("Template limit exceeded: $maxCount")

class TemplateExerciseLimitExceededException(
    val maxCount: Int,
) : IllegalStateException("Template exercise limit exceeded: $maxCount")

class LastTemplateDeletionException :
    IllegalStateException("Cannot delete the last remaining template")

class TrainingTemplateStore {
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
    }

    private data class CacheEntry<T>(
        val items: List<T>,
        val lastModified: Long,
        val sizeBytes: Long,
    )

    private val listSerializer = ListSerializer(TrainingTemplate.serializer())
    private val cache = ConcurrentHashMap<String, CacheEntry<TrainingTemplate>>()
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
                emit(cachedIfFresh(key, templatesFile(vault)) ?: load(vault))
            }
        }
    }

    suspend fun hasSavedTemplates(vault: Vault): Boolean = withContext(Dispatchers.IO) {
        val file = templatesFile(vault)
        if (!file.isFile && !backupFile(file).isFile) return@withContext false
        val decoded = decodeReadOnlyOrNull(file)
        !decoded.isNullOrEmpty()
    }

    suspend fun load(vault: Vault): List<TrainingTemplate> = VaultWriteCoordinator.write(vault) {
        val key = canonicalVaultKey(vault)
        val file = templatesFile(vault)
        cachedIfFresh(key, file)?.let { return@write it }
        val decoded = decodeOrNull(file)
        if (decoded != null) {
            putCache(key, file, decoded)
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
        val file = templatesFile(vault)
        cachedIfFresh(key, file)?.let { return it }
        var seeded = false
        val result = VaultWriteCoordinator.write(vault) {
            cachedIfFresh(key, file)?.let { return@write it }
            val loaded = decodeOrNull(file) ?: run {
                if (file.isFile) {
                    preserveCorruptFile(file)
                }
                val initial = defaultTemplates(seedCatalog)
                val encoded = json.encodeToString(listSerializer, initial)
                writeTextAtomically(file, encoded)
                if (!backupFile(file).isFile) {
                    writeBackupQuietly(file, encoded)
                }
                seeded = true
                initial
            }
            putCache(key, file, loaded)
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
            val file = templatesFile(vault)
            val encoded = json.encodeToString(listSerializer, templates)
            writeTextAtomically(file, encoded)
            writeBackupQuietly(file, encoded)
            putCache(key, file, templates)
        }
        _changes.tryEmit(key)
    }

    suspend fun createTemplate(
        vault: Vault,
        rawName: String,
        seedCatalog: List<ExerciseDefinition> = ExerciseCatalogStore.DEFAULT_EXERCISES,
    ): Pair<TrainingTemplate, List<TrainingTemplate>> {
        val key = canonicalVaultKey(vault)
        lateinit var outcome: Pair<TrainingTemplate, List<TrainingTemplate>>
        VaultWriteCoordinator.write(vault) {
            val current = readOrSeedLocked(vault, key, seedCatalog)
            if (current.size >= TemplateNameConstraints.MAX_TEMPLATES) {
                throw TemplateLimitExceededException(TemplateNameConstraints.MAX_TEMPLATES)
            }
            val normalized = when (val validation = validateTemplateName(rawName, current)) {
                is NameValidationResult.Valid -> validation.normalized
                is NameValidationResult.Invalid -> when (val error = validation.error) {
                    is NameValidationError.Duplicate -> throw DuplicateTemplateNameException(error.name)
                    else -> throw InvalidTemplateNameException(error)
                }
            }
            val existingIds = current.mapTo(HashSet()) { it.id.value }
            var candidate: String
            do {
                candidate = "template_${UUID.randomUUID().toString().replace("-", "").take(12)}"
            } while (candidate in existingIds)
            val created = TrainingTemplate(
                id = TrainingTemplateId(candidate),
                name = normalized,
                exerciseIds = emptyList(),
            )
            val updated = current + created
            val file = templatesFile(vault)
            val encoded = json.encodeToString(listSerializer, updated)
            writeTextAtomically(file, encoded)
            writeBackupQuietly(file, encoded)
            putCache(key, file, updated)
            outcome = created to updated
        }
        _changes.tryEmit(key)
        return outcome
    }

    suspend fun importPresetTemplate(
        vault: Vault,
        preset: TrainingTemplate,
        seedCatalog: List<ExerciseDefinition> = ExerciseCatalogStore.DEFAULT_EXERCISES,
    ): Pair<TrainingTemplate, List<TrainingTemplate>> {
        val key = canonicalVaultKey(vault)
        lateinit var outcome: Pair<TrainingTemplate, List<TrainingTemplate>>
        var changed = false
        VaultWriteCoordinator.write(vault) {
            val current = readOrSeedLocked(vault, key, seedCatalog)
            val existing = current.firstOrNull { it.id == preset.id }
            if (existing != null) {
                outcome = existing to current
                return@write
            }
            if (current.size >= TemplateNameConstraints.MAX_TEMPLATES) {
                throw TemplateLimitExceededException(TemplateNameConstraints.MAX_TEMPLATES)
            }
            val presetKey = normalizeLookupKey(preset.name)
            val hasNameConflict = current.any { template ->
                normalizeLookupKey(template.name) == presetKey ||
                    template.aliases.any { normalizeLookupKey(it) == presetKey }
            }
            if (hasNameConflict) {
                throw DuplicateTemplateNameException(preset.name)
            }
            val validIds = seedCatalog.mapTo(HashSet()) { it.id }
            val filteredPreset = preset.copy(
                exerciseIds = preset.exerciseIds.filter { it in validIds },
            )
            val updated = current + filteredPreset
            val file = templatesFile(vault)
            val encoded = json.encodeToString(listSerializer, updated)
            writeTextAtomically(file, encoded)
            writeBackupQuietly(file, encoded)
            putCache(key, file, updated)
            changed = true
            outcome = filteredPreset to updated
        }
        if (changed) {
            _changes.tryEmit(key)
        }
        return outcome
    }

    suspend fun renameTemplate(
        vault: Vault,
        id: TrainingTemplateId,
        rawName: String,
        seedCatalog: List<ExerciseDefinition> = ExerciseCatalogStore.DEFAULT_EXERCISES,
    ): List<TrainingTemplate> = mutateTemplates(vault, seedCatalog) { current ->
        val target = current.firstOrNull { it.id == id } ?: return@mutateTemplates current
        val normalized = when (val validation = validateTemplateName(rawName, current, excludeId = id)) {
            is NameValidationResult.Valid -> validation.normalized
            is NameValidationResult.Invalid -> when (val error = validation.error) {
                is NameValidationError.Duplicate -> throw DuplicateTemplateNameException(error.name)
                else -> throw InvalidTemplateNameException(error)
            }
        }
        val oldKey = normalizeLookupKey(target.name)
        val newKey = normalizeLookupKey(normalized)
        if (oldKey == newKey && target.name == normalized) {
            return@mutateTemplates current
        }
        val updatedAliases = buildList {
            val seenKeys = HashSet<String>()
            seenKeys.add(newKey)
            for (alias in target.aliases) {
                val aliasKey = normalizeLookupKey(alias)
                if (aliasKey.isNotEmpty() && seenKeys.add(aliasKey)) {
                    add(alias)
                }
            }
            if (oldKey.isNotEmpty() && seenKeys.add(oldKey)) {
                add(target.name)
            }
        }
        current.map { template ->
            if (template.id == id) {
                template.copy(
                    name = normalized,
                    aliases = updatedAliases,
                )
            } else {
                template
            }
        }
    }

    suspend fun deleteTemplate(
        vault: Vault,
        id: TrainingTemplateId,
        seedCatalog: List<ExerciseDefinition> = ExerciseCatalogStore.DEFAULT_EXERCISES,
    ): List<TrainingTemplate> = mutateTemplates(vault, seedCatalog) { current ->
        if (current.size <= TemplateNameConstraints.MIN_TEMPLATES && current.any { it.id == id }) {
            throw LastTemplateDeletionException()
        }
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
                if (template.exerciseIds.size >= TemplateNameConstraints.MAX_EXERCISES_PER_TEMPLATE) {
                    throw TemplateExerciseLimitExceededException(TemplateNameConstraints.MAX_EXERCISES_PER_TEMPLATE)
                }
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

    suspend fun insertExerciseAt(
        vault: Vault,
        templateId: TrainingTemplateId,
        exerciseId: ExerciseId,
        index: Int,
        seedCatalog: List<ExerciseDefinition> = ExerciseCatalogStore.DEFAULT_EXERCISES,
    ): List<TrainingTemplate> = mutateTemplates(vault, seedCatalog) { current ->
        current.map { template ->
            if (template.id == templateId && exerciseId !in template.exerciseIds) {
                if (template.exerciseIds.size >= TemplateNameConstraints.MAX_EXERCISES_PER_TEMPLATE) {
                    throw TemplateExerciseLimitExceededException(TemplateNameConstraints.MAX_EXERCISES_PER_TEMPLATE)
                }
                val mutable = template.exerciseIds.toMutableList()
                mutable.add(index.coerceIn(0, mutable.size), exerciseId)
                template.copy(exerciseIds = mutable)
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

    suspend fun addAlias(
        vault: Vault,
        templateId: TrainingTemplateId,
        rawAlias: String,
        seedCatalog: List<ExerciseDefinition> = ExerciseCatalogStore.DEFAULT_EXERCISES,
    ): List<TrainingTemplate> {
        val normalized = when (val validation = validateTemplateName(rawAlias, emptyList())) {
            is NameValidationResult.Valid -> validation.normalized
            is NameValidationResult.Invalid -> throw InvalidTemplateNameException(validation.error)
        }
        val aliasKey = normalizeLookupKey(normalized)
        return mutateTemplates(vault, seedCatalog) { current ->
            val target = current.firstOrNull { it.id == templateId } ?: return@mutateTemplates current
            val targetAlreadyHas = normalizeLookupKey(target.name) == aliasKey ||
                target.aliases.any { normalizeLookupKey(it) == aliasKey }
            if (targetAlreadyHas) {
                return@mutateTemplates current
            }
            val hasConflict = current.any { template ->
                template.id != templateId && (
                    normalizeLookupKey(template.name) == aliasKey ||
                        template.aliases.any { normalizeLookupKey(it) == aliasKey }
                    )
            }
            if (hasConflict) {
                throw DuplicateTemplateNameException(normalized)
            }
            current.map { template ->
                if (template.id == templateId) {
                    template.copy(aliases = template.aliases + normalized)
                } else {
                    template
                }
            }
        }
    }

    suspend fun removeAlias(
        vault: Vault,
        templateId: TrainingTemplateId,
        alias: String,
        seedCatalog: List<ExerciseDefinition> = ExerciseCatalogStore.DEFAULT_EXERCISES,
    ): List<TrainingTemplate> {
        val aliasKey = normalizeLookupKey(alias)
        return mutateTemplates(vault, seedCatalog) { current ->
            val target = current.firstOrNull { it.id == templateId } ?: return@mutateTemplates current
            val updatedAliases = target.aliases.filterNot { normalizeLookupKey(it) == aliasKey }
            if (updatedAliases.size == target.aliases.size) {
                return@mutateTemplates current
            }
            current.map { template ->
                if (template.id == templateId) {
                    template.copy(aliases = updatedAliases)
                } else {
                    template
                }
            }
        }
    }

    suspend fun replaceExerciseId(
        vault: Vault,
        fromId: ExerciseId,
        toId: ExerciseId,
        seedCatalog: List<ExerciseDefinition> = ExerciseCatalogStore.DEFAULT_EXERCISES,
    ): List<TrainingTemplate> = mutateTemplates(vault, seedCatalog) { current ->
        if (fromId == toId) {
            return@mutateTemplates current
        }
        current.map { template ->
            if (fromId !in template.exerciseIds) {
                template
            } else {
                template.copy(
                    exerciseIds = template.exerciseIds
                        .map { if (it == fromId) toId else it }
                        .distinct(),
                )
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
            val file = templatesFile(vault)
            val current = readOrSeedLocked(vault, key, seedCatalog)
            val updated = transform(current)
            if (updated != current) {
                val encoded = json.encodeToString(listSerializer, updated)
                writeTextAtomically(file, encoded)
                writeBackupQuietly(file, encoded)
                putCache(key, file, updated)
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
        val file = templatesFile(vault)
        cachedIfFresh(key, file)?.let { return it }
        val loaded = decodeOrNull(file) ?: defaultTemplates(seedCatalog).also {
            if (file.isFile) {
                preserveCorruptFile(file)
            }
            val encoded = json.encodeToString(listSerializer, it)
            writeTextAtomically(file, encoded)
            if (!backupFile(file).isFile) {
                writeBackupQuietly(file, encoded)
            }
        }
        putCache(key, file, loaded)
        return loaded
    }

    private fun cachedIfFresh(key: String, file: File): List<TrainingTemplate>? {
        val entry = cache[key] ?: return null
        return if (file.isFile && entry.lastModified == file.lastModified() && entry.sizeBytes == file.length()) {
            entry.items
        } else {
            null
        }
    }

    private fun putCache(key: String, file: File, items: List<TrainingTemplate>) {
        cache[key] = CacheEntry(
            items = items,
            lastModified = file.lastModified(),
            sizeBytes = file.length(),
        )
    }

    private fun writeBackupQuietly(file: File, encoded: String) {
        runCatching {
            writeTextAtomically(backupFile(file), encoded)
        }
    }

    private fun preserveCorruptFile(file: File) {
        runCatching {
            val raw = file.readText(Charsets.UTF_8)
            if (raw.isNotBlank()) {
                val corrupt = File(file.parentFile, "${file.name}.corrupt")
                writeTextAtomically(corrupt, raw)
            }
        }
    }

    private fun decodeReadOnlyOrNull(file: File): List<TrainingTemplate>? {
        if (file.isFile) {
            val decoded = runCatching {
                val raw = file.readText(Charsets.UTF_8)
                if (raw.isBlank()) null else json.decodeFromString(listSerializer, raw)
            }.getOrNull()
            if (decoded != null) return decoded
        }
        val backup = backupFile(file)
        if (!backup.isFile) return null
        return runCatching {
            val raw = backup.readText(Charsets.UTF_8)
            if (raw.isBlank()) null else json.decodeFromString(listSerializer, raw)
        }.getOrNull()
    }

    private fun decodeOrNull(file: File): List<TrainingTemplate>? {
        if (!file.isFile) return null
        val decoded = runCatching {
            val raw = file.readText(Charsets.UTF_8)
            if (raw.isBlank()) null else json.decodeFromString(listSerializer, raw)
        }.getOrNull()
        if (decoded != null) return decoded
        val backup = backupFile(file)
        if (!backup.isFile) return null
        val recovered = runCatching {
            val raw = backup.readText(Charsets.UTF_8)
            if (raw.isBlank()) null else json.decodeFromString(listSerializer, raw)
        }.getOrNull() ?: return null
        runCatching {
            writeTextAtomically(file, json.encodeToString(listSerializer, recovered))
        }
        return recovered
    }

    private fun backupFile(file: File): File =
        File(file.parentFile, "${file.name}.bak")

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
