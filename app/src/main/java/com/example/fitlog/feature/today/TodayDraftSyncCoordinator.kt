package com.example.fitlog.feature.today

import com.example.fitlog.core.markdown.DiaryMarkdownParser
import com.example.fitlog.core.model.DiaryDate
import com.example.fitlog.core.model.DiaryDraft
import com.example.fitlog.core.model.ExerciseDefinition
import com.example.fitlog.core.model.ExerciseEntry
import com.example.fitlog.core.model.Vault
import com.example.fitlog.core.vault.DiaryFileStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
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
    @Volatile
    private var lastSavedMarkdown: String? = null

    fun reset() {
        refreshJob?.cancel()
        saveJob?.cancel()
        lastSavedMarkdown = null
    }

    fun cancelRefresh() {
        refreshJob?.cancel()
    }

    fun markLoaded(raw: String?) {
        lastSavedMarkdown = raw
    }

    fun hasPendingSave(): Boolean = saveJob?.isActive == true

    suspend fun awaitPendingSave() {
        saveJob?.join()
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
        saveJob?.cancel()
        saveJob = scope.launch {
            if (debounceMs > 0L) delay(debounceMs)
            writeMutex.withLock {
                withContext(NonCancellable) {
                    try {
                        val result = diaryFileStore.saveOrClearDraftChecked(
                            vault = vault,
                            draft = draft,
                            expectedExistingContent = lastSavedMarkdown,
                            forceOverwrite = forceOverwrite,
                            onBeforeEmit = { saved ->
                                if (saved.conflictExternalContent == null) {
                                    lastSavedMarkdown = saved.content
                                }
                            },
                        )
                        if (result.conflictExternalContent != null) {
                            onConflict()
                        } else if (result.mergedExternalChange && result.content != null) {
                            val hydrated = DiaryMarkdownParser.parse(
                                draft.date,
                                result.content,
                                resolveCatalog(),
                            )
                            onMerged(hydrated)
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        onError(e)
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
        if (diskRaw == null || diskRaw == lastSavedMarkdown) return null
        val hydrated = DiaryMarkdownParser.parse(date, diskRaw, catalog)
        lastSavedMarkdown = diskRaw
        return hydrated
    }
}
