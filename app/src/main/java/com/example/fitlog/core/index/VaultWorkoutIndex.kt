package com.example.fitlog.core.index

import android.content.Context
import com.example.fitlog.core.markdown.DiaryMarkdownParser
import com.example.fitlog.core.model.DiaryDate
import com.example.fitlog.core.model.ParsedDiaryRecord
import com.example.fitlog.core.model.ParsedExerciseRecord
import com.example.fitlog.core.model.Vault
import com.example.fitlog.core.model.VaultId
import com.example.fitlog.core.vault.DiaryFileStore
import com.example.fitlog.core.vault.canonicalVaultKey
import com.example.fitlog.core.vault.writeTextAtomically
import java.io.File
import java.io.FileNotFoundException
import java.nio.file.NoSuchFileException
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

data class VaultWorkoutSnapshot(
    val vaultId: VaultId,
    val records: List<ParsedDiaryRecord>,
)

class VaultWorkoutIndex(
    context: Context,
    private val diaryFiles: DiaryFileStore,
    scope: CoroutineScope,
) {
    @Serializable
    private data class CachedFileRecord(
        val canonicalPath: String,
        val lastModified: Long,
        val sizeBytes: Long,
        val record: ParsedDiaryRecord,
    )

    @Serializable
    private data class DiskWorkoutIndex(
        val version: Int = INDEX_SCHEMA_VERSION,
        val vaultKey: String,
        val entries: List<CachedFileRecord>,
    )

    private class VaultState(
        val vaultKey: String,
        val mutex: Mutex = Mutex(),
        var loaded: Boolean = false,
        var lastVault: Vault? = null,
        val entries: MutableMap<String, CachedFileRecord> = HashMap(),
        val snapshotFlow: MutableStateFlow<VaultWorkoutSnapshot?> = MutableStateFlow(null),
    )

    private val appContext: Context = context.applicationContext ?: context
    private val vaultStates = ConcurrentHashMap<String, VaultState>()
    private val json = Json {
        ignoreUnknownKeys = true
    }

    init {
        scope.launch(Dispatchers.IO) {
            diaryFiles.changes.collect { event ->
                handleSingleDayChange(event.vaultKey, event.date)
            }
        }
    }

    fun observe(vault: Vault): Flow<VaultWorkoutSnapshot> = flow {
        val state = stateFor(vault)
        val initial = getSnapshot(vault)
        var lastEmitted = initial
        emit(initial)
        state.snapshotFlow
            .filterNotNull()
            .collect { snapshot ->
                if (snapshot != lastEmitted) {
                    lastEmitted = snapshot
                    emit(snapshot)
                }
            }
    }

    suspend fun getSnapshot(vault: Vault): VaultWorkoutSnapshot = withContext(Dispatchers.IO) {
        val state = stateFor(vault)
        state.mutex.withLock {
            state.lastVault = vault
            if (state.loaded) {
                val existing = state.snapshotFlow.value
                if (existing != null && existing.vaultId == vault.id) {
                    return@withLock existing
                }
                val rebuilt = buildSnapshot(vault.id, state.entries)
                state.snapshotFlow.value = rebuilt
                return@withLock rebuilt
            }
            syncVaultLocked(vault, state)
        }
    }

    suspend fun refreshIfChanged(vault: Vault): VaultWorkoutSnapshot = withContext(Dispatchers.IO) {
        val state = stateFor(vault)
        state.mutex.withLock {
            state.lastVault = vault
            syncVaultLocked(vault, state)
        }
    }

    private suspend fun handleSingleDayChange(vaultKey: String, date: DiaryDate) {
        val state = vaultStates[vaultKey] ?: return
        state.mutex.withLock {
            if (!state.loaded) return
            val vault = state.lastVault ?: return
            val file = File(vault.rootPath, "${date.iso}$MARKDOWN_SUFFIX")
            val fileKey = canonicalFileKey(file)
            val existing = state.entries[fileKey]
            val changed = if (!file.isFile || file.length() <= 0L) {
                state.entries.values.removeIf { it.canonicalPath == fileKey || it.record.date == date }
            } else {
                val lastModified = file.lastModified()
                val sizeBytes = file.length()
                val raw = readTextOrNull(file)
                if (raw.isNullOrBlank()) {
                    state.entries.values.removeIf { it.canonicalPath == fileKey || it.record.date == date }
                } else {
                    val parsed = parseDiaryRecord(date, raw)
                    val updated = CachedFileRecord(
                        canonicalPath = fileKey,
                        lastModified = lastModified,
                        sizeBytes = sizeBytes,
                        record = parsed,
                    )
                    if (existing == updated) {
                        false
                    } else {
                        state.entries[fileKey] = updated
                        true
                    }
                }
            }
            if (changed) {
                val snapshot = buildSnapshot(vault.id, state.entries)
                persistDiskCache(vault, state)
                state.snapshotFlow.value = snapshot
            }
        }
    }

    private fun syncVaultLocked(
        vault: Vault,
        state: VaultState,
    ): VaultWorkoutSnapshot {
        var diskCacheValid = state.loaded
        if (!state.loaded) {
            val cachedEntries = readDiskCache(vault, state.vaultKey)
            if (cachedEntries != null) {
                state.entries.clear()
                for (entry in cachedEntries) {
                    state.entries[entry.canonicalPath] = entry
                }
                diskCacheValid = true
            }
        }

        val root = File(vault.rootPath)
        if (!root.isDirectory) {
            val hadEntries = state.entries.isNotEmpty()
            state.entries.clear()
            state.loaded = true
            val snapshot = buildSnapshot(vault.id, state.entries)
            if (hadEntries || !diskCacheValid) {
                persistDiskCache(vault, state)
            }
            state.snapshotFlow.value = snapshot
            return snapshot
        }

        val activeKeys = HashSet<String>()
        var changed = false
        for (file in root.listFiles().orEmpty()) {
            if (!file.isFile || file.length() <= 0L) continue
            val date = DiaryDate.fromFileName(file.name) ?: continue
            val fileKey = canonicalFileKey(file)
            val lastModified = file.lastModified()
            val sizeBytes = file.length()
            val cached = state.entries[fileKey]
            if (cached != null && cached.lastModified == lastModified && cached.sizeBytes == sizeBytes) {
                activeKeys.add(fileKey)
                continue
            }
            val raw = readTextOrNull(file) ?: continue
            if (raw.isBlank()) {
                if (state.entries.remove(fileKey) != null) {
                    changed = true
                }
                continue
            }
            val record = parseDiaryRecord(date, raw)
            state.entries[fileKey] = CachedFileRecord(
                canonicalPath = fileKey,
                lastModified = lastModified,
                sizeBytes = sizeBytes,
                record = record,
            )
            activeKeys.add(fileKey)
            changed = true
        }

        if (state.entries.keys.removeIf { it !in activeKeys }) {
            changed = true
        }

        state.loaded = true
        val snapshot = buildSnapshot(vault.id, state.entries)
        if (changed || !diskCacheValid) {
            persistDiskCache(vault, state)
        }
        state.snapshotFlow.value = snapshot
        return snapshot
    }

    private fun stateFor(vault: Vault): VaultState {
        val key = canonicalVaultKey(vault)
        return vaultStates.computeIfAbsent(key) { VaultState(vaultKey = key) }
    }

    private fun readDiskCache(
        vault: Vault,
        expectedVaultKey: String,
    ): List<CachedFileRecord>? {
        val file = cacheFile(vault)
        if (!file.isFile || file.length() <= 0L) return null
        return runCatching {
            val decoded = json.decodeFromString(
                DiskWorkoutIndex.serializer(),
                file.readText(Charsets.UTF_8),
            )
            if (decoded.version == INDEX_SCHEMA_VERSION && decoded.vaultKey == expectedVaultKey) {
                decoded.entries
            } else {
                null
            }
        }.getOrNull()
    }

    private fun persistDiskCache(vault: Vault, state: VaultState) {
        runCatching {
            val payload = DiskWorkoutIndex(
                version = INDEX_SCHEMA_VERSION,
                vaultKey = state.vaultKey,
                entries = state.entries.values.sortedBy { it.record.date.iso },
            )
            val encoded = json.encodeToString(DiskWorkoutIndex.serializer(), payload)
            writeTextAtomically(cacheFile(vault), encoded)
        }
    }

    private fun cacheFile(vault: Vault): File =
        File(appContext.cacheDir, "$CACHE_FILE_PREFIX${vault.id.value}$CACHE_FILE_SUFFIX")

    private fun canonicalFileKey(file: File): String =
        runCatching { file.canonicalPath }.getOrElse { file.absolutePath }

    private fun readTextOrNull(file: File): String? = try {
        file.readText(Charsets.UTF_8)
    } catch (_: FileNotFoundException) {
        null
    } catch (_: NoSuchFileException) {
        null
    }

    private fun parseDiaryRecord(date: DiaryDate, raw: String): ParsedDiaryRecord {
        val draft = DiaryMarkdownParser.parse(date = date, raw = raw)
        return ParsedDiaryRecord(
            date = draft.date,
            focus = draft.focus,
            isRestDay = draft.isRestDay,
            note = draft.note,
            exercises = draft.exercises.map { entry ->
                ParsedExerciseRecord(
                    rawName = entry.displayName,
                    groups = entry.groups,
                )
            },
        )
    }

    private fun buildSnapshot(
        vaultId: VaultId,
        entries: Map<String, CachedFileRecord>,
    ): VaultWorkoutSnapshot = VaultWorkoutSnapshot(
        vaultId = vaultId,
        records = entries.values
            .map { it.record }
            .sortedBy { it.date.iso },
    )

    private companion object {
        const val INDEX_SCHEMA_VERSION = 1
        const val MARKDOWN_SUFFIX = ".md"
        const val CACHE_FILE_PREFIX = "fitlog_workout_index_"
        const val CACHE_FILE_SUFFIX = ".json"
    }
}
