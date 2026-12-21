package com.example.fitlog.feature.today

import com.example.fitlog.core.markdown.DiaryMarkdownParser
import com.example.fitlog.core.model.DiaryDate
import com.example.fitlog.core.model.DiaryDraft
import com.example.fitlog.core.model.ExerciseDefinition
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

internal class TodayDraftSyncCoordinator(
    private val diaryFileStore: DiaryFileStore,
    private val scope: CoroutineScope,
) {
    private var saveJob: Job? = null
    private var refreshJob: Job? = null
    private val writeMutex = Mutex()
    private val sessionToken = AtomicLong(0L)
    private val draftVersion = AtomicLong(0L)
    @Volatile
    private var lastSavedMarkdown: String? = null
    @Volatile
    private var hasUnsavedDraft: Boolean = false

    fun reset() {
        sessionToken.incrementAndGet()
        draftVersion.incrementAndGet()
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
        draftVersion.incrementAndGet()
        lastSavedMarkdown = raw
        hasUnsavedDraft = false
    }

    fun hasPendingSave(): Boolean = saveJob?.isActive == true

    fun hasUnsavedChanges(): Boolean = hasUnsavedDraft || hasPendingSave()

    suspend fun awaitPendingSave() {
        saveJob?.join()
    }

    fun flushDetachedIfPending(
        vault: Vault,
        draft: DiaryDraft,
    ) {
        if (!hasUnsavedDraft && !hasPendingSave()) return
        val token = sessionToken.get()
        val expectedVersion = draftVersion.get()
        hasUnsavedDraft = false
        saveJob?.cancel()
        detachedFlushScope.launch {
            writeMutex.withLock {
                if (token != sessionToken.get()) return@withLock
                withContext(NonCancellable) {
                    runCatching {
                        diaryFileStore.saveOrClearDraftChecked(
                            vault = vault,
                            draft = draft,
                            expectedExistingContent = lastSavedMarkdown,
                            forceOverwrite = false,
                            onBeforeEmit = { saved ->
                                if (token == sessionToken.get() && saved.conflictExternalContent == null) {
                                    lastSavedMarkdown = saved.content
                                    if (expectedVersion == draftVersion.get()) {
                                        hasUnsavedDraft = false
                                    }
                                }
                            },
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
        val expectedVersion = draftVersion.incrementAndGet()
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
                        val isLatest = token == sessionToken.get() && expectedVersion == draftVersion.get()
                        if (isLatest && result.conflictExternalContent == null) {
                            hasUnsavedDraft = false
                        }
                        if (token != sessionToken.get()) return@withContext
                        if (result.conflictExternalContent != null) {
                            if (expectedVersion == draftVersion.get()) {
                                onConflict()
                            }
                        } else if (result.mergedExternalChange && result.content != null && expectedVersion == draftVersion.get()) {
                            val catalog = resolveCatalog()
                            if (token != sessionToken.get() || expectedVersion != draftVersion.get()) {
                                return@withContext
                            }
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
                        if (token == sessionToken.get() && expectedVersion == draftVersion.get()) {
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
        hasExternalConflict: Boolean = false,
        resolveCatalog: suspend () -> List<ExerciseDefinition>,
        onHydrated: (DiaryDraft) -> Unit,
    ) {
        if (isBusy || hasExternalConflict || hasUnsavedChanges()) return
        val token = sessionToken.get()
        val version = draftVersion.get()
        refreshJob?.cancel()
        refreshJob = scope.launch {
            writeMutex.withLock {
                if (token != sessionToken.get() || version != draftVersion.get() || hasUnsavedChanges()) {
                    return@withLock
                }
                val readResult = runCatching { diaryFileStore.readRaw(vault, date) }
                val failure = readResult.exceptionOrNull()
                if (failure != null) {
                    if (failure is CancellationException) throw failure
                    return@withLock
                }
                val diskRaw = readResult.getOrNull()
                if (token != sessionToken.get() || version != draftVersion.get() || hasUnsavedChanges()) {
                    return@withLock
                }
                if (diskRaw.orEmpty() == lastSavedMarkdown.orEmpty()) return@withLock
                lastSavedMarkdown = diskRaw
                val catalog = resolveCatalog()
                if (token != sessionToken.get() || version != draftVersion.get() || hasUnsavedChanges()) {
                    return@withLock
                }
                val hydrated = if (diskRaw != null) {
                    DiaryMarkdownParser.parse(date, diskRaw, catalog)
                } else {
                    DiaryDraft(date = date)
                }
                onHydrated(hydrated)
            }
        }
    }

    suspend fun realignExternalChange(
        vault: Vault,
        date: DiaryDate,
        catalog: List<ExerciseDefinition>,
        hasExternalConflict: Boolean = false,
    ): DiaryDraft? {
        if (hasExternalConflict || hasUnsavedChanges()) return null
        val token = sessionToken.get()
        val version = draftVersion.get()
        return writeMutex.withLock {
            if (token != sessionToken.get() || version != draftVersion.get() || hasUnsavedChanges()) {
                return@withLock null
            }
            val readResult = runCatching { diaryFileStore.readRaw(vault, date) }
            val failure = readResult.exceptionOrNull()
            if (failure != null) {
                if (failure is CancellationException) throw failure
                return@withLock null
            }
            val diskRaw = readResult.getOrNull()
            if (diskRaw.orEmpty() == lastSavedMarkdown.orEmpty()) return@withLock null
            lastSavedMarkdown = diskRaw
            if (diskRaw != null) {
                DiaryMarkdownParser.parse(date, diskRaw, catalog)
            } else {
                DiaryDraft(date = date)
            }
        }
    }

    companion object {
        private val detachedFlushScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    }
}
