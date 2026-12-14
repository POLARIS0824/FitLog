package com.example.fitlog.core.vault

import com.example.fitlog.core.model.ExerciseDefinition
import com.example.fitlog.core.model.ExerciseId
import com.example.fitlog.core.model.Vault
import com.example.fitlog.core.model.WeightBasis
import com.example.fitlog.core.model.WeightUnit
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

class ExerciseCatalogStore {
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
    }

    private val listSerializer = ListSerializer(ExerciseDefinition.serializer())
    private val cache = ConcurrentHashMap<String, List<ExerciseDefinition>>()
    private val _changes = MutableSharedFlow<String>(extraBufferCapacity = 64)
    val changes: SharedFlow<String> = _changes.asSharedFlow()

    fun observe(vault: Vault): Flow<List<ExerciseDefinition>> {
        val key = canonicalVaultKey(vault)
        return flow {
            emit(ensureInitialized(vault))
            changes.filter { it == key }.collect {
                emit(cache[key] ?: load(vault))
            }
        }
    }

    suspend fun load(vault: Vault): List<ExerciseDefinition> = withContext(Dispatchers.IO) {
        val key = canonicalVaultKey(vault)
        val decoded = decodeOrNull(catalogFile(vault))
        if (decoded != null) {
            cache[key] = decoded
        } else {
            cache.remove(key)
        }
        decoded.orEmpty()
    }

    suspend fun ensureInitialized(vault: Vault): List<ExerciseDefinition> {
        val key = canonicalVaultKey(vault)
        cache[key]?.let { return it }
        var seeded = false
        val result = VaultWriteCoordinator.write(vault) {
            cache[key]?.let { return@write it }
            val file = catalogFile(vault)
            val loaded = decodeOrNull(file) ?: run {
                writeTextAtomically(file, json.encodeToString(listSerializer, DEFAULT_EXERCISES))
                seeded = true
                DEFAULT_EXERCISES
            }
            cache[key] = loaded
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
            writeTextAtomically(catalogFile(vault), json.encodeToString(listSerializer, exercises))
            cache[key] = exercises
        }
        _changes.tryEmit(key)
    }

    suspend fun addCustomIfAbsent(
        vault: Vault,
        rawName: String,
        defaultBasis: WeightBasis = WeightBasis.TOTAL,
        defaultUnit: WeightUnit = WeightUnit.KG,
    ): Pair<ExerciseDefinition, List<ExerciseDefinition>> {
        val trimmed = rawName.trim()
        require(trimmed.isNotEmpty()) { "Exercise name must not be blank" }
        val key = canonicalVaultKey(vault)
        var created = false
        lateinit var outcome: Pair<ExerciseDefinition, List<ExerciseDefinition>>
        VaultWriteCoordinator.write(vault) {
            val file = catalogFile(vault)
            val current = cache[key] ?: decodeOrNull(file) ?: DEFAULT_EXERCISES.also {
                writeTextAtomically(file, json.encodeToString(listSerializer, it))
            }
            val existing = current.firstOrNull { def ->
                def.canonicalName.equals(trimmed, ignoreCase = true) ||
                    def.aliases.any { it.equals(trimmed, ignoreCase = true) }
            }
            if (existing != null) {
                cache[key] = current
                outcome = existing to current
            } else {
                val existingIds = current.mapTo(HashSet()) { it.id.value }
                var candidate: String
                do {
                    candidate = "custom_${UUID.randomUUID().toString().replace("-", "").take(12)}"
                } while (candidate in existingIds)
                val definition = ExerciseDefinition(
                    id = ExerciseId(candidate),
                    canonicalName = trimmed,
                    aliases = emptyList(),
                    defaultBasis = defaultBasis,
                    defaultUnit = defaultUnit,
                )
                val updated = current + definition
                writeTextAtomically(file, json.encodeToString(listSerializer, updated))
                cache[key] = updated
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
    ): List<ExerciseDefinition> {
        val key = canonicalVaultKey(vault)
        var changed = false
        val result = VaultWriteCoordinator.write(vault) {
            val file = catalogFile(vault)
            val current = cache[key] ?: decodeOrNull(file) ?: DEFAULT_EXERCISES.also {
                writeTextAtomically(file, json.encodeToString(listSerializer, it))
            }
            val updated = current.map { def ->
                if (def.id == exerciseId && def.defaultBasis != defaultBasis) {
                    changed = true
                    def.copy(defaultBasis = defaultBasis)
                } else {
                    def
                }
            }
            if (changed) {
                writeTextAtomically(file, json.encodeToString(listSerializer, updated))
            }
            cache[key] = updated
            updated
        }
        if (changed) {
            _changes.tryEmit(key)
        }
        return result
    }

    private fun decodeOrNull(file: File): List<ExerciseDefinition>? {
        if (!file.isFile) return null
        val raw = file.readText(Charsets.UTF_8)
        if (raw.isBlank()) return null
        return json.decodeFromString(listSerializer, raw)
    }

    private fun catalogFile(vault: Vault): File =
        File(File(vault.rootPath, METADATA_DIR), EXERCISES_FILE_NAME)

    companion object {
        private const val METADATA_DIR = ".fitlog"
        private const val EXERCISES_FILE_NAME = "exercises.json"

        val DEFAULT_EXERCISES: List<ExerciseDefinition>
            get() = PresetCatalogLoader.exercises
    }
}
