package com.example.fitlog.core.vault

import com.example.fitlog.core.model.ExerciseDefinition
import com.example.fitlog.core.model.ExerciseId
import com.example.fitlog.core.model.MuscleGroup
import com.example.fitlog.core.model.NameValidationError
import com.example.fitlog.core.model.NameValidationResult
import com.example.fitlog.core.model.Vault
import com.example.fitlog.core.model.WeightBasis
import com.example.fitlog.core.model.WeightUnit
import com.example.fitlog.core.model.normalizeLookupKey
import com.example.fitlog.core.model.validateExerciseName
import java.io.File
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.flow
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

class InvalidExerciseNameException(
    val error: NameValidationError,
) : IllegalArgumentException("Invalid exercise name: $error")

class DuplicateExerciseNameException(
    val exerciseName: String,
) : IllegalArgumentException("Exercise name already exists: $exerciseName")

class ExerciseInUseException(
    val exerciseId: ExerciseId,
) : IllegalStateException("Exercise is in use: ${exerciseId.value}")

class PresetExerciseDeletionException(
    val exerciseId: ExerciseId,
) : IllegalStateException("Cannot delete preset exercise: ${exerciseId.value}")

class ExerciseCatalogStore {
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
    }

    private data class CacheEntry<T>(
        val items: List<T>,
        val lastModified: Long,
        val sizeBytes: Long,
    )

    private val listSerializer = ListSerializer(ExerciseDefinition.serializer())
    private val cache = ConcurrentHashMap<String, CacheEntry<ExerciseDefinition>>()
    private val _changes = MutableSharedFlow<String>(extraBufferCapacity = 64)
    val changes: SharedFlow<String> = _changes.asSharedFlow()

    fun observe(vault: Vault): Flow<List<ExerciseDefinition>> {
        val key = canonicalVaultKey(vault)
        return flow {
            emit(ensureInitialized(vault))
            changes.filter { it == key }.collect {
                emit(cachedIfFresh(key, catalogFile(vault)) ?: load(vault))
            }
        }
    }

    suspend fun load(vault: Vault): List<ExerciseDefinition> = VaultWriteCoordinator.write(vault) {
        val key = canonicalVaultKey(vault)
        val file = catalogFile(vault)
        cachedIfFresh(key, file)?.let { return@write it }
        val decoded = decodeOrNull(file)
        if (decoded != null) {
            putCache(key, file, decoded)
        } else {
            cache.remove(key)
        }
        decoded.orEmpty()
    }

    suspend fun ensureInitialized(vault: Vault): List<ExerciseDefinition> {
        val key = canonicalVaultKey(vault)
        val file = catalogFile(vault)
        cachedIfFresh(key, file)?.let { return it }
        var seeded = false
        val result = VaultWriteCoordinator.write(vault) {
            cachedIfFresh(key, file)?.let { return@write it }
            val loaded = decodeOrNull(file) ?: run {
                if (file.isFile) {
                    preserveCorruptFile(file)
                }
                val encoded = json.encodeToString(listSerializer, DEFAULT_EXERCISES)
                writeTextAtomically(file, encoded)
                if (!backupFile(file).isFile) {
                    writeBackupQuietly(file, encoded)
                }
                seeded = true
                DEFAULT_EXERCISES
            }
            putCache(key, file, loaded)
            loaded
        }
        if (seeded) {
            _changes.tryEmit(key)
        }
        return result
    }

    suspend fun save(vault: Vault, exercises: List<ExerciseDefinition>) {
        val key = canonicalVaultKey(vault)
        VaultWriteCoordinator.write(vault) {
            val file = catalogFile(vault)
            val encoded = json.encodeToString(listSerializer, exercises)
            writeTextAtomically(file, encoded)
            writeBackupQuietly(file, encoded)
            putCache(key, file, exercises)
        }
        _changes.tryEmit(key)
    }

    suspend fun addCustomIfAbsent(
        vault: Vault,
        rawName: String,
        defaultBasis: WeightBasis = WeightBasis.TOTAL,
        defaultUnit: WeightUnit = WeightUnit.KG,
    ): Pair<ExerciseDefinition, List<ExerciseDefinition>> {
        val normalized = when (val validation = validateExerciseName(rawName)) {
            is NameValidationResult.Valid -> validation.normalized
            is NameValidationResult.Invalid -> throw InvalidExerciseNameException(validation.error)
        }
        val lookupKey = normalizeLookupKey(normalized)
        val key = canonicalVaultKey(vault)
        var created = false
        lateinit var outcome: Pair<ExerciseDefinition, List<ExerciseDefinition>>
        VaultWriteCoordinator.write(vault) {
            val file = catalogFile(vault)
            val current = cachedIfFresh(key, file) ?: decodeOrNull(file) ?: DEFAULT_EXERCISES.also {
                writeTextAtomically(file, json.encodeToString(listSerializer, it))
            }
            val existing = current.firstOrNull { def ->
                normalizeLookupKey(def.canonicalName) == lookupKey ||
                    def.aliases.any { normalizeLookupKey(it) == lookupKey }
            }
            if (existing != null) {
                putCache(key, file, current)
                outcome = existing to current
            } else {
                val existingIds = current.mapTo(HashSet()) { it.id.value }
                var candidate: String
                do {
                    candidate = "custom_${UUID.randomUUID().toString().replace("-", "").take(12)}"
                } while (candidate in existingIds)
                val definition = ExerciseDefinition(
                    id = ExerciseId(candidate),
                    canonicalName = normalized,
                    aliases = emptyList(),
                    defaultBasis = defaultBasis,
                    defaultUnit = defaultUnit,
                )
                val updated = current + definition
                val encoded = json.encodeToString(listSerializer, updated)
                writeTextAtomically(file, encoded)
                writeBackupQuietly(file, encoded)
                putCache(key, file, updated)
                created = true
                outcome = definition to updated
            }
        }
        if (created) {
            _changes.tryEmit(key)
        }
        return outcome
    }

    suspend fun updateDefaultBasis(
        vault: Vault,
        exerciseId: ExerciseId,
        defaultBasis: WeightBasis,
    ): List<ExerciseDefinition> = mutateCatalog(vault) { current ->
        current.map { def ->
            if (def.id == exerciseId && def.defaultBasis != defaultBasis) {
                def.copy(defaultBasis = defaultBasis)
            } else {
                def
            }
        }
    }

    suspend fun updatePrimaryMuscle(
        vault: Vault,
        exerciseId: ExerciseId,
        primaryMuscle: MuscleGroup?,
    ): List<ExerciseDefinition> = mutateCatalog(vault) { current ->
        current.map { def ->
            if (def.id == exerciseId && def.primaryMuscle != primaryMuscle) {
                def.copy(primaryMuscle = primaryMuscle)
            } else {
                def
            }
        }
    }

    suspend fun renameExercise(
        vault: Vault,
        exerciseId: ExerciseId,
        rawName: String,
    ): List<ExerciseDefinition> {
        val normalized = when (val validation = validateExerciseName(rawName)) {
            is NameValidationResult.Valid -> validation.normalized
            is NameValidationResult.Invalid -> throw InvalidExerciseNameException(validation.error)
        }
        val newKey = normalizeLookupKey(normalized)
        return mutateCatalog(vault) { current ->
            val target = current.firstOrNull { it.id == exerciseId } ?: return@mutateCatalog current
            val hasConflict = current.any { def ->
                def.id != exerciseId && (
                    normalizeLookupKey(def.canonicalName) == newKey ||
                        def.aliases.any { normalizeLookupKey(it) == newKey }
                    )
            }
            if (hasConflict) {
                throw DuplicateExerciseNameException(normalized)
            }
            if (target.canonicalName == normalized) {
                return@mutateCatalog current
            }
            val oldKey = normalizeLookupKey(target.canonicalName)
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
                    add(target.canonicalName)
                }
            }
            current.map { def ->
                if (def.id == exerciseId) {
                    def.copy(
                        canonicalName = normalized,
                        aliases = updatedAliases,
                    )
                } else {
                    def
                }
            }
        }
    }

    suspend fun addAlias(
        vault: Vault,
        exerciseId: ExerciseId,
        rawAlias: String,
    ): List<ExerciseDefinition> {
        val normalized = when (val validation = validateExerciseName(rawAlias)) {
            is NameValidationResult.Valid -> validation.normalized
            is NameValidationResult.Invalid -> throw InvalidExerciseNameException(validation.error)
        }
        val aliasKey = normalizeLookupKey(normalized)
        return mutateCatalog(vault) { current ->
            val target = current.firstOrNull { it.id == exerciseId } ?: return@mutateCatalog current
            val targetAlreadyHas = normalizeLookupKey(target.canonicalName) == aliasKey ||
                target.aliases.any { normalizeLookupKey(it) == aliasKey }
            if (targetAlreadyHas) {
                return@mutateCatalog current
            }
            val hasConflict = current.any { def ->
                def.id != exerciseId && (
                    normalizeLookupKey(def.canonicalName) == aliasKey ||
                        def.aliases.any { normalizeLookupKey(it) == aliasKey }
                    )
            }
            if (hasConflict) {
                throw DuplicateExerciseNameException(normalized)
            }
            current.map { def ->
                if (def.id == exerciseId) {
                    def.copy(aliases = def.aliases + normalized)
                } else {
                    def
                }
            }
        }
    }

    suspend fun removeAlias(
        vault: Vault,
        exerciseId: ExerciseId,
        alias: String,
    ): List<ExerciseDefinition> {
        val aliasKey = normalizeLookupKey(alias)
        val protectedName = protectedPresetName(exerciseId)
        if (protectedName != null && normalizeLookupKey(protectedName) == aliasKey) {
            return load(vault)
        }
        return mutateCatalog(vault) { current ->
            val target = current.firstOrNull { it.id == exerciseId } ?: return@mutateCatalog current
            val updatedAliases = target.aliases.filterNot { normalizeLookupKey(it) == aliasKey }
            if (updatedAliases.size == target.aliases.size) {
                return@mutateCatalog current
            }
            current.map { def ->
                if (def.id == exerciseId) {
                    def.copy(aliases = updatedAliases)
                } else {
                    def
                }
            }
        }
    }

    suspend fun mergeExercises(
        vault: Vault,
        sourceId: ExerciseId,
        targetId: ExerciseId,
    ): List<ExerciseDefinition> {
        if (PresetCatalogLoader.exercises.any { it.id == sourceId }) {
            throw PresetExerciseDeletionException(sourceId)
        }
        return mutateCatalog(vault) { current ->
            if (sourceId == targetId) {
                return@mutateCatalog current
            }
            val source = current.firstOrNull { it.id == sourceId } ?: return@mutateCatalog current
            val target = current.firstOrNull { it.id == targetId } ?: return@mutateCatalog current
            val mergedAliases = buildList {
                val seenKeys = HashSet<String>()
                val targetKey = normalizeLookupKey(target.canonicalName)
                if (targetKey.isNotEmpty()) {
                    seenKeys.add(targetKey)
                }
                for (alias in target.aliases) {
                    val aliasKey = normalizeLookupKey(alias)
                    if (aliasKey.isNotEmpty() && seenKeys.add(aliasKey)) {
                        add(alias)
                    }
                }
                val sourceNameKey = normalizeLookupKey(source.canonicalName)
                if (sourceNameKey.isNotEmpty() && seenKeys.add(sourceNameKey)) {
                    add(source.canonicalName)
                }
                for (alias in source.aliases) {
                    val aliasKey = normalizeLookupKey(alias)
                    if (aliasKey.isNotEmpty() && seenKeys.add(aliasKey)) {
                        add(alias)
                    }
                }
            }
            current.mapNotNull { def ->
                when (def.id) {
                    sourceId -> null
                    targetId -> def.copy(aliases = mergedAliases)
                    else -> def
                }
            }
        }
    }

    suspend fun deleteExercise(
        vault: Vault,
        exerciseId: ExerciseId,
        referencedIds: Set<ExerciseId>,
    ): List<ExerciseDefinition> {
        if (PresetCatalogLoader.exercises.any { it.id == exerciseId }) {
            throw PresetExerciseDeletionException(exerciseId)
        }
        if (exerciseId in referencedIds) {
            throw ExerciseInUseException(exerciseId)
        }
        return mutateCatalog(vault) { current ->
            current.filterNot { it.id == exerciseId }
        }
    }

    private suspend fun mutateCatalog(
        vault: Vault,
        transform: (List<ExerciseDefinition>) -> List<ExerciseDefinition>,
    ): List<ExerciseDefinition> {
        val key = canonicalVaultKey(vault)
        var changed = false
        val result = VaultWriteCoordinator.write(vault) {
            val file = catalogFile(vault)
            val current = readOrSeedLocked(vault, key)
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
    ): List<ExerciseDefinition> {
        val file = catalogFile(vault)
        cachedIfFresh(key, file)?.let { return it }
        val loaded = decodeOrNull(file) ?: DEFAULT_EXERCISES.also {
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

    private fun cachedIfFresh(key: String, file: File): List<ExerciseDefinition>? {
        val entry = cache[key] ?: return null
        return if (file.isFile && entry.lastModified == file.lastModified() && entry.sizeBytes == file.length()) {
            entry.items
        } else {
            null
        }
    }

    private fun putCache(key: String, file: File, items: List<ExerciseDefinition>) {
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

    private fun decodeOrNull(file: File): List<ExerciseDefinition>? {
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

    private fun catalogFile(vault: Vault): File =
        File(File(vault.rootPath, METADATA_DIR), EXERCISES_FILE_NAME)

    companion object {
        private const val METADATA_DIR = ".fitlog"
        private const val EXERCISES_FILE_NAME = "exercises.json"

        val DEFAULT_EXERCISES: List<ExerciseDefinition>
            get() = PresetCatalogLoader.exercises

        fun presetExerciseIds(): Set<ExerciseId> =
            PresetCatalogLoader.exercises.mapTo(HashSet()) { it.id }

        fun protectedPresetName(id: ExerciseId): String? =
            PresetCatalogLoader.exercises.firstOrNull { it.id == id }?.canonicalName

        fun protectedPresetNames(): Map<ExerciseId, String> =
            PresetCatalogLoader.exercises.associate { it.id to it.canonicalName }
    }
}
