package com.example.fitlog.feature.analysis

import android.Manifest
import android.app.Application
import android.os.Environment
import com.example.fitlog.core.analysis.ExerciseHistoryRange
import com.example.fitlog.core.index.VaultWorkoutIndex
import com.example.fitlog.core.vault.DiaryFileStore
import com.example.fitlog.core.vault.ExerciseCatalogStore
import com.example.fitlog.core.vault.TrainingTemplateStore
import com.example.fitlog.core.vault.VaultRepository
import com.example.fitlog.core.vault.VaultStatus
import com.example.fitlog.core.vault.VaultStorageAccess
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
class ExerciseHistoryViewModelBugsTest {
    private lateinit var app: Application
    private lateinit var scope: CoroutineScope
    private lateinit var vaultDir: File
    private lateinit var vaults: VaultRepository
    private lateinit var diaryFiles: DiaryFileStore
    private lateinit var templateStore: TrainingTemplateStore
    private lateinit var catalogStore: ExerciseCatalogStore
    private lateinit var workoutIndex: VaultWorkoutIndex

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
        vaultDir = File(extRoot, "fitlog_exercise_history_bugs_${UUID.randomUUID()}").apply { mkdirs() }
        vaults = VaultRepository(app, VaultStorageAccess(app), scope)
        diaryFiles = DiaryFileStore()
        templateStore = TrainingTemplateStore()
        catalogStore = ExerciseCatalogStore()
        workoutIndex = VaultWorkoutIndex(app, diaryFiles, scope)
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
    fun initialState_defaultsToAllRange_soOlderExercisesShowTrendAndRecords() = runBlocking {
        val vault = vaults.requireCurrentVault()
        val catalog = catalogStore.load(vault)
        val bench = catalog.first { it.id.value == "barbell_bench_press" }
        val today = LocalDate.of(2026, 6, 25)
        val workoutDate = today.minusDays(20)

        File(vaultDir, "$workoutDate.md").writeText(
            """
            #fitness/胸三头

            - **${bench.canonicalName}**：80kg 3×8
            """.trimIndent(),
            Charsets.UTF_8,
        )

        val vm = ExerciseHistoryViewModel(
            exerciseKey = bench.id.value,
            vaults = vaults,
            workoutIndex = workoutIndex,
            exerciseCatalog = catalogStore,
            trainingTemplates = templateStore,
            todayProvider = { today },
        )
        waitUntil { vm.uiState.value.loadState is ExerciseHistoryLoadState.Ready }

        assertEquals(ExerciseHistoryRange.ALL, vm.uiState.value.selectedRange)
        val ready = vm.uiState.value.loadState as ExerciseHistoryLoadState.Ready
        assertTrue(ready.stats.points.isNotEmpty())
        assertTrue(ready.stats.records.isNotEmpty())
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
