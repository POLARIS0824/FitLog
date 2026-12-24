package com.example.fitlog.feature.template

import android.Manifest
import android.app.Application
import android.os.Environment
import com.example.fitlog.core.model.DiaryDate
import com.example.fitlog.core.model.DiaryDraft
import com.example.fitlog.core.model.ExerciseEntry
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
import com.example.fitlog.core.vault.VaultUnmatchedCache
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
class TemplateBugsTest {
    private lateinit var app: Application
    private lateinit var scope: CoroutineScope
    private lateinit var vaultDir: File
    private lateinit var storage: VaultStorageAccess
    private lateinit var vaults: VaultRepository
    private lateinit var diaryFiles: DiaryFileStore
    private lateinit var templateStore: TrainingTemplateStore
    private lateinit var catalogStore: ExerciseCatalogStore
    private lateinit var unmatchedCache: VaultUnmatchedCache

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
        vaultDir = File(extRoot, "fitlog_template_bugs_${UUID.randomUUID()}").apply { mkdirs() }
        storage = VaultStorageAccess(app)
        vaults = VaultRepository(app, storage, scope)
        diaryFiles = DiaryFileStore()
        templateStore = TrainingTemplateStore()
        catalogStore = ExerciseCatalogStore()
        unmatchedCache = VaultUnmatchedCache(diaryFiles, scope, catalogStore, templateStore)
        runBlocking {
            assertEquals(null, vaults.connect(vaultDir))
            waitUntil { vaults.status.value is VaultStatus.Ready }
        }
    }

    @After
    fun tearDown() {
        scope.cancel()
        vaultDir.deleteRecursively()
    }

    @Test
    fun templateList_openCreateSheetWhileReordering_commitsPendingReorder() = runBlocking {
        val vault = vaults.requireCurrentVault()
        val vm = TemplateListViewModel(vaults, templateStore, catalogStore)
        waitUntil { !vm.uiState.value.isLoading && vm.uiState.value.templates.size >= 3 }

        val originalIds = vm.uiState.value.templates.map { it.id }
        val expectedIds = originalIds.toMutableList().apply {
            val moved = removeAt(0)
            add(2, moved)
        }

        vm.onAction(TemplateListAction.ToggleReordering)
        vm.onAction(TemplateListAction.MoveTemplate(0, 2))
        vm.onAction(TemplateListAction.OpenCreateSheet)

        delay(200.milliseconds)
        ShadowLooper.idleMainLooper()
        assertEquals(expectedIds, templateStore.load(vault).map { it.id })
    }

    @Test
    fun templateEdit_openRenameSheetWhileReordering_commitsPendingReorder() = runBlocking {
        val vault = vaults.requireCurrentVault()
        val templates = templateStore.ensureInitialized(vault)
        val target = templates.first { it.exerciseIds.size >= 3 }
        val vm = TemplateEditViewModel(target.id, vaults, templateStore, catalogStore)
        waitUntil { !vm.uiState.value.isLoading && vm.uiState.value.exercises.size >= 3 }

        val expectedIds = vm.uiState.value.exercises.map { it.id }.toMutableList().apply {
            val moved = removeAt(0)
            add(2, moved)
        }

        vm.onAction(TemplateEditAction.ToggleReordering)
        vm.onAction(TemplateEditAction.MoveExercise(0, 2))
        vm.onAction(TemplateEditAction.OpenRenameSheet)

        delay(200.milliseconds)
        ShadowLooper.idleMainLooper()
        val reloaded = templateStore.load(vault).first { it.id == target.id }
        assertEquals(expectedIds, reloaded.exerciseIds)
    }

    @Test
    fun templateList_invalidationBeforeInitialLoad_doesNotPolluteUnmatchedCacheWithKnownExercises() = runBlocking {
        val vault = vaults.requireCurrentVault()
        val catalog = catalogStore.ensureInitialized(vault)
        val knownExercise = catalog.first()
        diaryFiles.saveOrClearDraftChecked(
            vault = vault,
            draft = DiaryDraft(
                date = DiaryDate("2026-06-15"),
                focus = TrainingFocus.CHEST_TRICEPS,
                exercises = listOf(
                    ExerciseEntry(
                        localId = "e1",
                        exerciseId = knownExercise.id,
                        canonicalName = knownExercise.canonicalName,
                        groups = listOf(SetGroup(load = Load.Weighted(50.0), sets = 3, reps = RepsSpec.Uniform(10))),
                    ),
                ),
            ),
            expectedExistingContent = null,
        )

        val vm = TemplateListViewModel(
            vaults = vaults,
            templateStore = templateStore,
            catalogStore = catalogStore,
            diaryFileStore = diaryFiles,
            unmatchedCache = unmatchedCache,
        )
        unmatchedCache.invalidate(vault)
        waitUntil { !vm.uiState.value.isLoading && !vm.uiState.value.isScanningUnmatched }

        val cached = unmatchedCache.get(vault)
        assertTrue(cached == null || cached.unmatchedExercises.none { it.rawName == knownExercise.canonicalName })
    }

    @Test
    fun back_withDirtyReorder_commitsTemplateOrder() = runBlocking {
        val vault = vaults.requireCurrentVault()
        val vm = TemplateListViewModel(vaults, templateStore, catalogStore)
        waitUntil { !vm.uiState.value.isLoading && vm.uiState.value.templates.size >= 2 }

        val originalIds = vm.uiState.value.templates.map { it.id }
        val expectedIds = originalIds.toMutableList().apply {
            val moved = removeAt(0)
            add(1, moved)
        }

        vm.onAction(TemplateListAction.ToggleReordering)
        vm.onAction(TemplateListAction.MoveTemplate(0, 1))
        vm.onAction(TemplateListAction.Back)

        delay(200.milliseconds)
        ShadowLooper.idleMainLooper()
        assertEquals(expectedIds, templateStore.load(vault).map { it.id })
    }

    @Test
    fun back_withDirtyReorder_commitsExerciseOrder() = runBlocking {
        val vault = vaults.requireCurrentVault()
        val templates = templateStore.ensureInitialized(vault)
        val target = templates.first { it.exerciseIds.size >= 2 }
        val vm = TemplateEditViewModel(target.id, vaults, templateStore, catalogStore)
        waitUntil { !vm.uiState.value.isLoading && vm.uiState.value.exercises.size >= 2 }

        val expectedIds = vm.uiState.value.exercises.map { it.id }.toMutableList().apply {
            val moved = removeAt(0)
            add(1, moved)
        }

        vm.onAction(TemplateEditAction.ToggleReordering)
        vm.onAction(TemplateEditAction.MoveExercise(0, 1))
        vm.onAction(TemplateEditAction.Back)

        delay(200.milliseconds)
        ShadowLooper.idleMainLooper()
        val reloaded = templateStore.load(vault).first { it.id == target.id }
        assertEquals(expectedIds, reloaded.exerciseIds)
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
