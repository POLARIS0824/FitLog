package com.example.fitlog.feature.settings

import android.Manifest
import android.app.Application
import android.os.Environment
import com.example.fitlog.core.model.DiaryDate
import com.example.fitlog.core.vault.AnalysisPreferencesStore
import com.example.fitlog.core.vault.AppPreferencesStore
import com.example.fitlog.core.vault.DiaryFileStore
import com.example.fitlog.core.vault.ExerciseCatalogStore
import com.example.fitlog.core.vault.TrainingTemplateStore
import com.example.fitlog.core.vault.UnmatchedVaultItem
import com.example.fitlog.core.vault.VaultRepository
import com.example.fitlog.core.vault.VaultStatus
import com.example.fitlog.core.vault.VaultStorageAccess
import com.example.fitlog.core.vault.VaultUnmatchedCache
import com.example.fitlog.core.vault.VaultUnmatchedReport
import java.io.File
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
class SettingsViewModelBugsTest {
    private lateinit var app: Application
    private lateinit var scope: CoroutineScope
    private lateinit var vaultDir: File
    private lateinit var vaults: VaultRepository
    private lateinit var diaryFiles: DiaryFileStore
    private lateinit var templateStore: TrainingTemplateStore
    private lateinit var catalogStore: ExerciseCatalogStore
    private lateinit var unmatchedCache: VaultUnmatchedCache
    private lateinit var appPreferences: AppPreferencesStore
    private lateinit var analysisPreferences: AnalysisPreferencesStore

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
        vaultDir = File(extRoot, "fitlog_settings_vm_test_${UUID.randomUUID()}").apply { mkdirs() }
        vaults = VaultRepository(app, VaultStorageAccess(app), scope)
        diaryFiles = DiaryFileStore()
        templateStore = TrainingTemplateStore()
        catalogStore = ExerciseCatalogStore()
        appPreferences = AppPreferencesStore(app)
        analysisPreferences = AnalysisPreferencesStore(app)
        runBlocking {
            assertNull(vaults.connect(vaultDir))
            waitUntil { vaults.status.value is VaultStatus.Ready }
            val vault = vaults.requireCurrentVault()
            catalogStore.ensureInitialized(vault)
            templateStore.ensureInitialized(vault)
        }
        unmatchedCache = VaultUnmatchedCache(
            diaryFiles = diaryFiles,
            scope = scope,
            catalogStore = catalogStore,
            templateStore = templateStore,
        )
    }

    @After
    fun tearDown() {
        scope.cancel()
        vaultDir.deleteRecursively()
    }

    @Test
    fun unmatchedCount_updatesWhenReportIsPutIntoCache() = runBlocking {
        val vault = vaults.requireCurrentVault()
        val vm = SettingsViewModel(
            vaults = vaults,
            templateStore = templateStore,
            catalogStore = catalogStore,
            unmatchedCache = unmatchedCache,
            appPreferences = appPreferences,
            analysisPreferences = analysisPreferences,
        )
        waitUntil { vm.uiState.value.vaultName == vault.name }
        assertEquals(0, vm.uiState.value.unmatchedCount)

        val report = VaultUnmatchedReport(
            unmatchedExercises = listOf(
                UnmatchedVaultItem("Unknown Press", "unknown press", 2, DiaryDate("2026-04-01")),
                UnmatchedVaultItem("Unknown Row", "unknown row", 1, DiaryDate("2026-04-02")),
            ),
            scannedDiaryCount = 2,
        )
        unmatchedCache.put(vault, report)

        waitUntilOrTimeout(500L) { vm.uiState.value.unmatchedCount == 2 }
        assertEquals(2, vm.uiState.value.unmatchedCount)
    }

    @Test
    fun unmatchedCount_updatesWhenCachedReportIsReplacedAfterPartialResolution() = runBlocking {
        val vault = vaults.requireCurrentVault()
        val initialReport = VaultUnmatchedReport(
            unmatchedExercises = listOf(
                UnmatchedVaultItem("Unknown Press", "unknown press", 2, DiaryDate("2026-04-01")),
                UnmatchedVaultItem("Unknown Row", "unknown row", 1, DiaryDate("2026-04-02")),
            ),
            scannedDiaryCount = 2,
        )
        unmatchedCache.put(vault, initialReport)

        val vm = SettingsViewModel(
            vaults = vaults,
            templateStore = templateStore,
            catalogStore = catalogStore,
            unmatchedCache = unmatchedCache,
            appPreferences = appPreferences,
            analysisPreferences = analysisPreferences,
        )
        waitUntil { vm.uiState.value.vaultName == vault.name }
        assertEquals(2, vm.uiState.value.unmatchedCount)

        val updatedReport = VaultUnmatchedReport(
            unmatchedExercises = listOf(
                UnmatchedVaultItem("Unknown Row", "unknown row", 1, DiaryDate("2026-04-02")),
            ),
            scannedDiaryCount = 2,
        )
        unmatchedCache.put(vault, updatedReport)

        waitUntilOrTimeout(500L) { vm.uiState.value.unmatchedCount == 1 }
        assertEquals(1, vm.uiState.value.unmatchedCount)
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
