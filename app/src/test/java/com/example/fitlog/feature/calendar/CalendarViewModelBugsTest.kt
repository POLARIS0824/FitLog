package com.example.fitlog.feature.calendar

import android.Manifest
import android.app.Application
import android.os.Environment
import com.example.fitlog.core.model.DiaryDate
import com.example.fitlog.core.vault.DiaryFileStore
import com.example.fitlog.core.vault.ExerciseCatalogStore
import com.example.fitlog.core.vault.TrainingTemplateStore
import com.example.fitlog.core.vault.VaultRepository
import com.example.fitlog.core.vault.VaultStatus
import com.example.fitlog.core.vault.VaultStorageAccess
import java.io.File
import java.time.LocalDate
import java.time.YearMonth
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
import org.junit.Assert.assertNull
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
class CalendarViewModelBugsTest {
    private lateinit var app: Application
    private lateinit var scope: CoroutineScope
    private lateinit var vaultDir: File
    private lateinit var vaults: VaultRepository
    private lateinit var diaryFiles: DiaryFileStore
    private lateinit var templateStore: TrainingTemplateStore
    private lateinit var catalogStore: ExerciseCatalogStore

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
        vaultDir = File(extRoot, "fitlog_calendar_bugs_${UUID.randomUUID()}").apply { mkdirs() }
        vaults = VaultRepository(app, VaultStorageAccess(app), scope)
        diaryFiles = DiaryFileStore()
        templateStore = TrainingTemplateStore()
        catalogStore = ExerciseCatalogStore()
        runBlocking {
            assertNull(vaults.connect(vaultDir))
            waitUntil { vaults.status.value is VaultStatus.Ready }
            val vault = vaults.requireCurrentVault()
            catalogStore.ensureInitialized(vault)
            templateStore.ensureInitialized(vault)
        }
    }

    @After
    fun tearDown() {
        scope.cancel()
        vaultDir.deleteRecursively()
    }

    @Test
    fun retryLoad_preservesCurrentViewedMonthAndSelectedDay() = runBlocking {
        File(vaultDir, "2026-05-10.md").writeText(
            """
            #fitness/胸三头

            - **卧推**：60kg 3×10
            """.trimIndent(),
            Charsets.UTF_8,
        )
        File(vaultDir, "2026-06-10.md").writeText(
            """
            #fitness/腿腹

            - **深蹲**：100kg 4×5
            """.trimIndent(),
            Charsets.UTF_8,
        )

        val vm = CalendarViewModel(
            vaults = vaults,
            diaryFileStore = diaryFiles,
            trainingTemplateStore = templateStore,
            exerciseCatalogStore = catalogStore,
            todayProvider = { LocalDate.of(2026, 6, 15) },
        )
        waitUntil {
            val ready = vm.uiState.value.loadState as? CalendarLoadState.Ready
            ready?.month?.yearMonth == YearMonth.of(2026, 6)
        }

        vm.onAction(CalendarAction.GoToMonth(YearMonth.of(2026, 5)))
        waitUntil {
            val ready = vm.uiState.value.loadState as? CalendarLoadState.Ready
            ready?.month?.yearMonth == YearMonth.of(2026, 5) &&
                ready.month.selectedDay?.date == DiaryDate("2026-05-10")
        }

        File(vaultDir, "2026-05-12.md").writeText(
            """
            #fitness/背二头

            - **引体向上**：自重 3×8
            """.trimIndent(),
            Charsets.UTF_8,
        )

        vm.onAction(CalendarAction.RetryLoad)
        waitUntil {
            val ready = vm.uiState.value.loadState as? CalendarLoadState.Ready
            ready?.pages?.summaries?.any { it.date == DiaryDate("2026-05-12") } == true
        }

        val reloaded = vm.uiState.value.loadState as CalendarLoadState.Ready
        assertEquals(YearMonth.of(2026, 5), reloaded.month.yearMonth)
        assertEquals(DiaryDate("2026-05-10"), reloaded.month.selectedDay?.date)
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
