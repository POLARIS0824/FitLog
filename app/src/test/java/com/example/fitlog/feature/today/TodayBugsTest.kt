package com.example.fitlog.feature.today

import android.Manifest
import android.app.Application
import android.os.Environment
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import com.example.fitlog.core.model.DiaryDate
import com.example.fitlog.core.model.DiaryDraft
import com.example.fitlog.core.model.ExerciseEntry
import com.example.fitlog.core.model.ExerciseId
import com.example.fitlog.core.model.Load
import com.example.fitlog.core.model.RepsSpec
import com.example.fitlog.core.model.SetGroup
import com.example.fitlog.core.model.TrainingFocus
import com.example.fitlog.core.vault.DiaryFileStore
import com.example.fitlog.core.vault.ExerciseCatalogStore
import com.example.fitlog.core.vault.TrainingTemplateStore
import com.example.fitlog.core.vault.VaultRepository
import com.example.fitlog.core.vault.VaultStatus
import com.example.fitlog.core.vault.VaultStorageAccess
import java.io.File
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [29])
class TodayBugsTest {
    private lateinit var app: Application
    private lateinit var scope: CoroutineScope
    private lateinit var vaultDir: File
    private lateinit var storage: VaultStorageAccess
    private lateinit var vaults: VaultRepository
    private lateinit var diaryFiles: DiaryFileStore
    private lateinit var catalogStore: ExerciseCatalogStore
    private lateinit var templateStore: TrainingTemplateStore
    private lateinit var viewModelStore: ViewModelStore

    @Before
    fun setUp() {
        app = RuntimeEnvironment.getApplication()
        shadowOf(app).grantPermissions(
            Manifest.permission.READ_EXTERNAL_STORAGE,
            Manifest.permission.WRITE_EXTERNAL_STORAGE,
        )
        scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val extRoot = Environment.getExternalStorageDirectory()
        extRoot.mkdirs()
        vaultDir = File(extRoot, "fitlog_today_bugs_${UUID.randomUUID()}").apply { mkdirs() }
        storage = VaultStorageAccess(app)
        vaults = VaultRepository(app, storage, scope)
        diaryFiles = DiaryFileStore()
        catalogStore = ExerciseCatalogStore()
        templateStore = TrainingTemplateStore()
        viewModelStore = ViewModelStore()
        runBlocking {
            assertEquals(null, vaults.connect(vaultDir))
            waitUntil { vaults.status.value is VaultStatus.Ready }
        }
    }

    @After
    fun tearDown() {
        viewModelStore.clear()
        scope.cancel()
        vaultDir.deleteRecursively()
    }

    private fun createViewModel(date: DiaryDate): TodayViewModel {
        val factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return TodayViewModel(
                    vaults = vaults,
                    diaryFileStore = diaryFiles,
                    exerciseCatalogStore = catalogStore,
                    trainingTemplateStore = templateStore,
                    targetDate = date,
                ) as T
            }
        }
        return ViewModelProvider(viewModelStore, factory)[TodayViewModel::class.java]
    }

    @Test
    fun debouncedNoteEdit_clearedBeforeDebounceWindowExpires_stillPersistsToDisk() = runBlocking {
        val date = DiaryDate("2026-06-10")
        val vm = createViewModel(date)
        waitUntil { !vm.uiState.value.isLoading }

        vm.updateNote("退出前刚刚输入的随记")
        viewModelStore.clear()

        delay(500.milliseconds)
        val vault = vaults.requireCurrentVault()
        val diskRaw = diaryFiles.readRaw(vault, date)
        assertNotNull(diskRaw)
        assertTrue(diskRaw!!.contains("退出前刚刚输入的随记"))
    }

    @Test
    fun realignExternalChange_whenTodayFileDeletedExternally_returnsEmptyDraft() = runBlocking {
        val vault = vaults.requireCurrentVault()
        val date = DiaryDate("2026-06-11")
        val coordinator = TodayDraftSyncCoordinator(diaryFiles, scope)
        val saved = diaryFiles.saveOrClearDraftChecked(
            vault = vault,
            draft = DiaryDraft(date = date, focus = TrainingFocus.CHEST_TRICEPS, note = "待删日记"),
            expectedExistingContent = null,
        )
        coordinator.markLoaded(saved.content)

        diaryFiles.deleteDiary(vault, date)
        val realigned = coordinator.realignExternalChange(vault, date, emptyList())

        assertNotNull(realigned)
        assertTrue(realigned!!.isEffectivelyEmpty)
    }

    @Test
    fun applyHydratedDraft_onExternalMerge_keepsActiveQuickEditorOpen() = runBlocking {
        val date = DiaryDate("2026-06-12")
        val vault = vaults.requireCurrentVault()
        val saved = diaryFiles.saveOrClearDraftChecked(
            vault = vault,
            draft = DiaryDraft(
                date = date,
                focus = TrainingFocus.CHEST_TRICEPS,
                exercises = listOf(
                    ExerciseEntry(
                        localId = "e1",
                        exerciseId = ExerciseId("barbell_bench_press"),
                        canonicalName = "杠铃卧推",
                        groups = listOf(SetGroup(load = Load.Weighted(60.0), sets = 3, reps = RepsSpec.Uniform(10))),
                    ),
                ),
            ),
            expectedExistingContent = null,
        )
        val vm = createViewModel(date)
        waitUntil { !vm.uiState.value.isLoading && vm.uiState.value.draft.exercises.size == 1 }

        val targetEntry = vm.uiState.value.draft.exercises.single()
        vm.onAction(TodayAction.SelectGroup(targetEntry.localId, 0))
        assertTrue(vm.uiState.value.quickEditor is QuickEditorState.Active)

        File(vault.rootPath, "${date.iso}.md").writeText(
            saved.content + "\n- 回顾（2026-06-12）：外部无冲突补充行",
            Charsets.UTF_8,
        )
        vm.refreshFromDiskIfChanged()

        waitUntil {
            vm.uiState.value.draft.preservedExternalLines.any { it.contains("外部无冲突补充行") }
        }
        assertTrue(vm.uiState.value.quickEditor is QuickEditorState.Active)
    }

    @Test
    fun syncCoordinator_resetDuringInFlightSave_ignoresStaleOnMergedCallback() = runBlocking {
        val vault = vaults.requireCurrentVault()
        val date = DiaryDate("2026-06-13")
        val initial = diaryFiles.saveOrClearDraftChecked(
            vault = vault,
            draft = DiaryDraft(date = date, focus = TrainingFocus.CHEST_TRICEPS, note = "初始"),
            expectedExistingContent = null,
        )
        val coordinator = TodayDraftSyncCoordinator(diaryFiles, scope)
        coordinator.markLoaded(initial.content)
        File(vault.rootPath, "${date.iso}.md").writeText(
            initial.content + "\n- 回顾（2026-06-13）：外部行",
            Charsets.UTF_8,
        )

        val enteredResolve = CompletableDeferred<Unit>()
        val allowFinish = CompletableDeferred<Unit>()
        val staleMergedCalled = AtomicBoolean(false)
        coordinator.scheduleSave(
            vault = vault,
            draft = DiaryDraft(date = date, focus = TrainingFocus.CHEST_TRICEPS, note = "旧Vault编辑"),
            debounceMs = 0L,
            resolveCatalog = {
                enteredResolve.complete(Unit)
                allowFinish.await()
                emptyList()
            },
            onMerged = { staleMergedCalled.set(true) },
            onError = {},
        )
        enteredResolve.await()
        coordinator.reset()
        allowFinish.complete(Unit)
        delay(100.milliseconds)

        assertFalse(staleMergedCalled.get())
    }

    private suspend fun waitUntil(timeoutMs: Long = 3_000L, predicate: () -> Boolean) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            ShadowLooper.idleMainLooper()
            if (predicate()) return
            delay(20.milliseconds)
        }
        ShadowLooper.idleMainLooper()
        assertTrue("Timed out after ${timeoutMs}ms waiting for condition", predicate())
    }
}
