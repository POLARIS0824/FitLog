package com.example.fitlog.core.vault

import android.Manifest
import android.app.Application
import android.os.Environment
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import com.example.fitlog.core.model.DiaryDate
import com.example.fitlog.core.model.DiaryDraft
import com.example.fitlog.core.model.TrainingFocus
import com.example.fitlog.feature.today.TodayViewModel
import java.io.File
import java.time.LocalDate
import java.util.UUID
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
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
class VaultSyncAndIntegrityTest {
    private lateinit var app: Application
    private lateinit var scope: CoroutineScope
    private lateinit var vaultDir: File
    private lateinit var storage: VaultStorageAccess
    private lateinit var vaults: VaultRepository
    private lateinit var diaryFiles: DiaryFileStore
    private lateinit var exerciseCatalog: ExerciseCatalogStore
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
        vaultDir = File(extRoot, "fitlog_sync_test_${UUID.randomUUID()}").apply { mkdirs() }
        storage = VaultStorageAccess(app)
        vaults = VaultRepository(app, storage, scope)
        diaryFiles = DiaryFileStore()
        exerciseCatalog = ExerciseCatalogStore()
        viewModelStore = ViewModelStore()
        runBlocking {
            val problem = vaults.connect(vaultDir)
            assertEquals(null, problem)
            waitUntil { vaults.status.value is VaultStatus.Ready }
        }
    }

    @After
    fun tearDown() {
        viewModelStore.clear()
        scope.cancel()
        vaultDir.deleteRecursively()
    }

    private fun createTodayViewModel(targetDate: DiaryDate? = null): TodayViewModel {
        val factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return TodayViewModel(
                    vaults = vaults,
                    diaryFileStore = diaryFiles,
                    exerciseCatalogStore = exerciseCatalog,
                    targetDate = targetDate ?: DiaryDate(LocalDate.now().toString()),
                ) as T
            }
        }
        return ViewModelProvider(viewModelStore, factory)[TodayViewModel::class.java]
    }

    @Test
    fun catalogUpdates_propagateToTodayViewModel() = runBlocking {
        val todayVm = createTodayViewModel()
        waitUntil { !todayVm.uiState.value.isLoading && todayVm.uiState.value.catalog.isNotEmpty() }

        val vault = vaults.requireCurrentVault()
        exerciseCatalog.addCustomIfAbsent(vault, "保加利亚分腿蹲单手哑铃")

        waitUntil { todayVm.uiState.value.catalog.any { it.canonicalName == "保加利亚分腿蹲单手哑铃" } }
        assertTrue(todayVm.uiState.value.catalog.any { it.canonicalName == "保加利亚分腿蹲单手哑铃" })
    }

    @Test
    fun externalDiaryWrites_preserveExternalLinesInTodayViewModel() = runBlocking {
        val todayDate = DiaryDate(LocalDate.now().toString())
        val todayVm = createTodayViewModel(targetDate = todayDate)
        waitUntil { !todayVm.uiState.value.isLoading }

        val vault = vaults.requireCurrentVault()
        diaryFiles.saveDraft(
            vault = vault,
            draft = DiaryDraft(
                date = todayDate,
                focus = TrainingFocus.CHEST_TRICEPS,
                preservedExternalLines = listOf("- 回顾（2026-04-20）：恢复得很好"),
            ),
            overwriteIfOwned = true,
            expectedOwnedContent = null,
        )

        waitUntil {
            todayVm.uiState.value.draft.preservedExternalLines.any { it.contains("恢复得很好") }
        }
        assertTrue(todayVm.uiState.value.draft.preservedExternalLines.any { it.contains("恢复得很好") })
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
