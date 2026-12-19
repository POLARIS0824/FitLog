package com.example.fitlog.feature.today

import com.example.fitlog.core.markdown.DiaryMarkdownParser
import com.example.fitlog.core.model.DiaryDate
import com.example.fitlog.core.model.DiaryDraft
import com.example.fitlog.core.model.ExerciseDefinition
import com.example.fitlog.core.model.ExerciseEntry
import com.example.fitlog.core.model.Vault
import com.example.fitlog.core.vault.DiaryFileStore
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

internal fun realignExerciseSourceLines(
    current: List<ExerciseEntry>,
    hydrated: List<ExerciseEntry>,
): List<ExerciseEntry> {
    val usedHydratedIndices = mutableSetOf<Int>()
    val matchedLineIndices = arrayOfNulls<Int>(current.size)

    for (i in current.indices) {
        val entry = current[i]
        val exactIdx = hydrated.indices.firstOrNull { j ->
            j !in usedHydratedIndices &&
                hydrated[j].exerciseId == entry.exerciseId &&
                hydrated[j].groups == entry.groups
        }
        if (exactIdx != null) {
            usedHydratedIndices += exactIdx
            matchedLineIndices[i] = hydrated[exactIdx].sourceLineIndex
        }
    }

    for (i in current.indices) {
        if (matchedLineIndices[i] != null) continue
        val entry = current[i]
        val idIdx = hydrated.indices.firstOrNull { j ->
            j !in usedHydratedIndices &&
                hydrated[j].exerciseId == entry.exerciseId
        }
        if (idIdx != null) {
            usedHydratedIndices += idIdx
            matchedLineIndices[i] = hydrated[idIdx].sourceLineIndex
        }
    }

    return current.mapIndexed { index, entry ->
        entry.copy(sourceLineIndex = matchedLineIndices[index])
    }
}

internal class TodayDraftSyncCoordinator(
    private val diaryFileStore: DiaryFileStore,
    private val scope: CoroutineScope,
) {
    private var saveJob: Job? = null
    private var refreshJob: Job? = null
    private val writeMutex = Mutex()
    private val sessionToken = AtomicLong(0L)
    @Volatile
    private var lastSavedMarkdown: String? = null
    @Volatile
    private var hasUnsavedDraft: Boolean = false

    fun reset() {
        sessionToken.incrementAndGet()
        refreshJob?.cancel()
        saveJob?.cancel()
        lastSavedMarkdown = null
        hasUnsavedDraft = false
    }

    fun cancelRefresh() {
        refreshJob?.cancel()
    }

    fun markLoaded(raw: String?) {
        sessionToken.incrementAndGet()
        lastSavedMarkdown = raw
        hasUnsavedDraft = false
    }

    fun hasPendingSave(): Boolean = saveJob?.isActive == true

    suspend fun awaitPendingSave() {
        saveJob?.join()
    }

    fun flushDetachedIfPending(
        vault: Vault,
        draft: DiaryDraft,
    ) {
        if (!hasUnsavedDraft && !hasPendingSave()) return
        hasUnsavedDraft = false
        saveJob?.cancel()
        val expected = lastSavedMarkdown
        detachedFlushScope.launch {
            writeMutex.withLock {
                withContext(NonCancellable) {
                    runCatching {
                        diaryFileStore.saveOrClearDraftChecked(
                            vault = vault,
                            draft = draft,
                            expectedExistingContent = expected,
                            forceOverwrite = false,
                        )
                    }
                }
            }
        }
    }

    fun scheduleSave(
        vault: Vault,
        draft: DiaryDraft,
        debounceMs: Long,
        forceOverwrite: Boolean = false,
        resolveCatalog: suspend () -> List<ExerciseDefinition> = { emptyList() },
        onMerged: (DiaryDraft) -> Unit = {},
        onConflict: () -> Unit = {},
        onError: (Throwable) -> Unit,
    ) {
        val token = sessionToken.get()
        hasUnsavedDraft = true
        saveJob?.cancel()
        saveJob = scope.launch {
            if (debounceMs > 0L) delay(debounceMs)
            writeMutex.withLock {
                if (token != sessionToken.get()) return@withLock
                withContext(NonCancellable) {
                    try {
                        val result = diaryFileStore.saveOrClearDraftChecked(
                            vault = vault,
                            draft = draft,
                            expectedExistingContent = lastSavedMarkdown,
                            forceOverwrite = forceOverwrite,
                            onBeforeEmit = { saved ->
                                if (token == sessionToken.get() && saved.conflictExternalContent == null) {
                                    lastSavedMarkdown = saved.content
                                }
                            },
                        )
                        if (token == sessionToken.get()) {
                            hasUnsavedDraft = false
                        }
                        if (token != sessionToken.get()) return@withContext
                        if (result.conflictExternalContent != null) {
                            onConflict()
                        } else if (result.mergedExternalChange && result.content != null) {
                            val catalog = resolveCatalog()
                            if (token != sessionToken.get()) return@withContext
                            val hydrated = DiaryMarkdownParser.parse(
                                draft.date,
                                result.content,
                                catalog,
                            )
                            onMerged(hydrated)
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        if (token == sessionToken.get()) {
                            onError(e)
                        }
                    }
                }
            }
        }
    }

    fun flushIfPending(
        vault: Vault,
        draft: DiaryDraft,
        forceOverwrite: Boolean = false,
        resolveCatalog: suspend () -> List<ExerciseDefinition> = { emptyList() },
        onMerged: (DiaryDraft) -> Unit = {},
        onConflict: () -> Unit = {},
        onError: (Throwable) -> Unit,
    ) {
        if (hasPendingSave()) {
            scheduleSave(
                vault = vault,
                draft = draft,
                debounceMs = 0L,
                forceOverwrite = forceOverwrite,
                resolveCatalog = resolveCatalog,
                onMerged = onMerged,
                onConflict = onConflict,
                onError = onError,
            )
        }
    }

    fun refreshFromDiskIfChanged(
        vault: Vault,
        date: DiaryDate,
        isBusy: Boolean,
        resolveCatalog: suspend () -> List<ExerciseDefinition>,
        onHydrated: (DiaryDraft) -> Unit,
    ) {
        if (isBusy || hasPendingSave()) return
        refreshJob?.cancel()
        refreshJob = scope.launch {
            if (hasPendingSave()) return@launch
            val diskRaw = runCatching { diaryFileStore.readRaw(vault, date) }
                .onFailure { if (it is CancellationException) throw it }
                .getOrNull()
            if (hasPendingSave()) return@launch
            if (diskRaw.orEmpty() == lastSavedMarkdown.orEmpty()) return@launch
            lastSavedMarkdown = diskRaw
            val catalog = resolveCatalog()
            val hydrated = if (diskRaw != null) {
                DiaryMarkdownParser.parse(date, diskRaw, catalog)
            } else {
                DiaryDraft(date = date)
            }
            onHydrated(hydrated)
        }
    }

    suspend fun realignExternalChange(
        vault: Vault,
        date: DiaryDate,
        catalog: List<ExerciseDefinition>,
    ): DiaryDraft? {
        val diskRaw = runCatching { diaryFileStore.readRaw(vault, date) }
            .onFailure { if (it is CancellationException) throw it }
            .getOrNull()
        if (diskRaw.orEmpty() == lastSavedMarkdown.orEmpty()) return null
        lastSavedMarkdown = diskRaw
        return if (diskRaw != null) {
            DiaryMarkdownParser.parse(date, diskRaw, catalog)
        } else {
            DiaryDraft(date = date)
        }
    }

    companion object {
        private val detachedFlushScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    }
}
