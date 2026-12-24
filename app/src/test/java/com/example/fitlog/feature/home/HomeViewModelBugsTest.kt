package com.example.fitlog.feature.home

import android.Manifest
import android.app.Application
import android.os.Environment
import com.example.fitlog.core.index.VaultWorkoutIndex
import com.example.fitlog.core.model.DiaryDate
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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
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
class HomeViewModelBugsTest {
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
        vaultDir = File(extRoot, "fitlog_home_bugs_${UUID.randomUUID()}").apply { mkdirs() }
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
    fun externalEdit_whileSearchClosed_refreshIfNeededThenOpenSearch_findsNewDiary() = runBlocking {
        File(vaultDir, "2026-06-10.md").writeText(
            """
            #fitness/胸三头

            - **卧推**：60kg 3×10
            """.trimIndent(),
            Charsets.UTF_8,
        )

        val vm = HomeViewModel(
            vaults = vaults,
            diaryFileStore = diaryFiles,
            trainingTemplateStore = templateStore,
            workoutIndex = workoutIndex,
            resources = app.resources,
            todayProvider = { LocalDate.of(2026, 6, 15) },
        )
        waitUntil { vm.uiState.value.loadState is HomeLoadState.Ready }

        vm.onAction(HomeAction.OpenSearch)
        vm.onAction(HomeAction.SearchQueryChanged("卧推"))
        waitUntil {
            vm.uiState.value.searchResults.any { it.record.date == DiaryDate("2026-06-10") }
        }

        vm.onAction(HomeAction.CloseSearch)
        waitUntil { !vm.uiState.value.isSearchExpanded }

        File(vaultDir, "2026-06-11.md").writeText(
            """
            #fitness/腿腹

            - **深蹲**：100kg 4×5
            """.trimIndent(),
            Charsets.UTF_8,
        )

        vm.refreshIfNeeded()
        waitUntil {
            val ready = vm.uiState.value.loadState as? HomeLoadState.Ready
            ready?.sections?.any { section ->
                section.items.any { it.date == DiaryDate("2026-06-11") }
            } == true
        }

        vm.onAction(HomeAction.OpenSearch)
        vm.onAction(HomeAction.SearchQueryChanged("深蹲"))
        waitUntilOrTimeout(600L) {
            vm.uiState.value.searchResults.any { it.record.date == DiaryDate("2026-06-11") }
        }

        assertTrue(
            "Expected externally added 2026-06-11 diary to appear in search results",
            vm.uiState.value.searchResults.any { it.record.date == DiaryDate("2026-06-11") },
        )
    }

    @Test
    fun externalEdit_openSearchWithoutRefreshIfNeeded_findsModifiedExercise() = runBlocking {
        val diaryFile = File(vaultDir, "2026-06-10.md")
        diaryFile.writeText(
            """
            #fitness/胸三头

            - **卧推**：60kg 3×10
            """.trimIndent(),
            Charsets.UTF_8,
        )

        val vm = HomeViewModel(
            vaults = vaults,
            diaryFileStore = diaryFiles,
            trainingTemplateStore = templateStore,
            workoutIndex = workoutIndex,
            resources = app.resources,
            todayProvider = { LocalDate.of(2026, 6, 15) },
        )
        waitUntil { vm.uiState.value.loadState is HomeLoadState.Ready }

        vm.onAction(HomeAction.OpenSearch)
        vm.onAction(HomeAction.SearchQueryChanged("卧推"))
        waitUntil {
            vm.uiState.value.searchResults.any { it.record.date == DiaryDate("2026-06-10") }
        }

        vm.onAction(HomeAction.CloseSearch)
        waitUntil { !vm.uiState.value.isSearchExpanded }

        diaryFile.writeText(
            """
            #fitness/背二头

            - **硬拉**：120kg 3×5
            """.trimIndent(),
            Charsets.UTF_8,
        )
        diaryFile.setLastModified(System.currentTimeMillis() + 2_000L)

        vm.onAction(HomeAction.OpenSearch)
        vm.onAction(HomeAction.SearchQueryChanged("硬拉"))
        waitUntilOrTimeout(600L) {
            vm.uiState.value.searchResults.any { it.record.date == DiaryDate("2026-06-10") }
        }

        assertTrue(
            "Expected externally modified 2026-06-10 diary to appear in search results",
            vm.uiState.value.searchResults.any { it.record.date == DiaryDate("2026-06-10") },
        )
    }

    @Test
    fun staleErrorBanner_clearsAfterSubsequentSuccessfulRefresh() = runBlocking {
        File(vaultDir, "2026-06-10.md").writeText(
            """
            #fitness/胸三头

            - **卧推**：60kg 3×10
            """.trimIndent(),
            Charsets.UTF_8,
        )

        val vm = HomeViewModel(
            vaults = vaults,
            diaryFileStore = diaryFiles,
            trainingTemplateStore = templateStore,
            workoutIndex = workoutIndex,
            resources = app.resources,
            todayProvider = { LocalDate.of(2026, 6, 15) },
        )
        waitUntil { vm.uiState.value.loadState is HomeLoadState.Ready }

        val uiStateField = HomeViewModel::class.java.getDeclaredField("_uiState").apply {
            isAccessible = true
        }
        @Suppress("UNCHECKED_CAST")
        val mutableUiState = uiStateField.get(vm) as MutableStateFlow<HomeUiState>
        mutableUiState.update { it.copy(error = HomeError.Message("transient refresh failure")) }
        assertEquals(HomeError.Message("transient refresh failure"), vm.uiState.value.error)

        File(vaultDir, "2026-06-11.md").writeText(
            """
            #fitness/腿腹

            - **深蹲**：100kg 4×5
            """.trimIndent(),
            Charsets.UTF_8,
        )
        vm.refreshIfNeeded()
        waitUntil {
            val ready = vm.uiState.value.loadState as? HomeLoadState.Ready
            ready?.sections?.any { section ->
                section.items.any { it.date == DiaryDate("2026-06-11") }
            } == true
        }

        assertNull(
            "Expected stale error banner to clear after subsequent SessionUpdate.Ready",
            vm.uiState.value.error,
        )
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

    private suspend fun waitUntilOrTimeout(timeoutMs: Long, predicate: () -> Boolean) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            ShadowLooper.idleMainLooper()
            if (predicate()) return
            delay(20.milliseconds)
        }
        ShadowLooper.idleMainLooper()
    }
}
