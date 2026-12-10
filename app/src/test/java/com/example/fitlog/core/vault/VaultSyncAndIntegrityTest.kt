package com.example.fitlog.core.vault

import android.Manifest
import android.app.Application
import android.os.Environment
import com.example.fitlog.core.model.DiaryDate
import com.example.fitlog.core.model.DiaryDraft
import com.example.fitlog.core.model.TrainingFocus
import com.example.fitlog.feature.catalog.CatalogViewModel
import com.example.fitlog.feature.home.CalendarViewModel
import com.example.fitlog.feature.home.HistoryDayViewModel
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
        runBlocking {
            val problem = vaults.connect(vaultDir)
            assertEquals(null, problem)
            waitUntil { vaults.status.value is VaultStatus.Ready }
        }
    }

    @After
    fun tearDown() {
        scope.cancel()
        vaultDir.deleteRecursively()
    }

    @Test
    fun catalogViewModel_save_propagatesToTodayViewModel() = runBlocking {
        val catalogVm = CatalogViewModel(vaults, exerciseCatalog)
        val todayVm = TodayViewModel(vaults, diaryFiles, exerciseCatalog)

        waitUntil { !catalogVm.uiState.value.isLoading && !todayVm.uiState.value.isLoading }

        catalogVm.openNewEditor()
        catalogVm.onEditorNameChange("传统硬拉")
        catalogVm.saveEditor()
        waitUntil { !catalogVm.uiState.value.isSaving && catalogVm.uiState.value.editor == null }

        waitUntil { todayVm.uiState.value.catalog.any { it.canonicalName == "传统硬拉" } }
        assertTrue(todayVm.uiState.value.catalog.any { it.canonicalName == "传统硬拉" })
    }

    @Test
    fun diaryWrites_propagateToCalendarViewModel_andHistoryDayViewModel() = runBlocking {
        val todayIso = LocalDate.now().toString()
        val todayDate = DiaryDate(todayIso)
        val calendarVm = CalendarViewModel(vaults, diaryFiles)
        val historyVm = HistoryDayViewModel(todayIso, vaults, diaryFiles)

        waitUntil { !calendarVm.uiState.value.isLoading && !historyVm.uiState.value.isLoading }
        assertEquals(0, calendarVm.uiState.value.totalRecordedDays)

        var reviewSaved = false
        historyVm.appendReview("回顾测试") { reviewSaved = true }
        waitUntil { reviewSaved && !historyVm.uiState.value.isAppendingReview }

        waitUntil { calendarVm.uiState.value.totalRecordedDays == 1 }
        assertEquals(1, calendarVm.uiState.value.totalRecordedDays)

        val vault = vaults.requireCurrentVault()
        diaryFiles.saveDraft(
            vault = vault,
            draft = DiaryDraft(
                date = todayDate,
                focus = TrainingFocus.CHEST_TRICEPS,
                note = "卧推状态不错",
            ),
            overwriteIfOwned = false,
            expectedOwnedContent = null,
        )

        waitUntil { historyVm.uiState.value.content.contains("卧推状态不错") }
        assertTrue(historyVm.uiState.value.content.contains("回顾测试"))
    }

    private suspend fun waitUntil(timeoutMs: Long = 3_000L, predicate: () -> Boolean) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            ShadowLooper.idleMainLooper()
            if (predicate()) return
            delay(20.milliseconds)
        }
        ShadowLooper.idleMainLooper()
    }
}
