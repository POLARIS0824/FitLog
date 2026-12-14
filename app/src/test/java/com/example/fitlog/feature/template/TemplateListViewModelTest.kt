package com.example.fitlog.feature.template

import android.Manifest
import android.app.Application
import android.os.Environment
import com.example.fitlog.core.model.TrainingTemplateId
import com.example.fitlog.core.vault.ExerciseCatalogStore
import com.example.fitlog.core.vault.TrainingTemplateStore
import com.example.fitlog.core.vault.VaultRepository
import com.example.fitlog.core.vault.VaultStatus
import com.example.fitlog.core.vault.VaultStorageAccess
import java.io.File
import java.util.UUID
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
class TemplateListViewModelTest {
    private lateinit var app: Application
    private lateinit var scope: CoroutineScope
    private lateinit var vaultDir: File
    private lateinit var vaults: VaultRepository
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
        vaultDir = File(extRoot, "fitlog_template_list_vm_test_${UUID.randomUUID()}").apply { mkdirs() }
        vaults = VaultRepository(app, VaultStorageAccess(app), scope)
        templateStore = TrainingTemplateStore()
        catalogStore = ExerciseCatalogStore()
        runBlocking {
            assertNull(vaults.connect(vaultDir))
            waitUntil { vaults.status.value is VaultStatus.Ready }
        }
    }

    @After
    fun tearDown() {
        scope.cancel()
        vaultDir.deleteRecursively()
    }

    @Test
    fun initialLoad_populatesTemplatesAndClearsIsLoading() = runBlocking {
        val vm = TemplateListViewModel(vaults, templateStore, catalogStore)
        waitUntil { !vm.uiState.value.isLoading && vm.uiState.value.templates.isNotEmpty() }

        assertFalse(vm.uiState.value.isLoading)
        assertEquals(5, vm.uiState.value.templates.size)
        assertNull(vm.uiState.value.error)
    }

    @Test
    fun createTemplate_withDuplicateName_setsDuplicateNameError() = runBlocking {
        val vm = TemplateListViewModel(vaults, templateStore, catalogStore)
        waitUntil { !vm.uiState.value.isLoading && vm.uiState.value.templates.isNotEmpty() }

        vm.onAction(TemplateListAction.CreateTemplate("Push Day"))
        waitUntil { vm.uiState.value.templates.any { it.name == "Push Day" } }

        vm.onAction(TemplateListAction.CreateTemplate("  push day  "))
        waitUntil { vm.uiState.value.error is TemplateError.DuplicateName }

        assertEquals(TemplateError.DuplicateName("push day"), vm.uiState.value.error)
    }

    @Test
    fun reorderTemplates_moveAndCommit_persistsOrder() = runBlocking {
        val vault = vaults.requireCurrentVault()
        val vm = TemplateListViewModel(vaults, templateStore, catalogStore)
        waitUntil { !vm.uiState.value.isLoading && vm.uiState.value.templates.size >= 3 }

        val originalIds = vm.uiState.value.templates.map { it.id }
        val expectedIds = originalIds.toMutableList().apply {
            val moved = removeAt(0)
            add(2, moved)
        }

        vm.onAction(TemplateListAction.ToggleReordering)
        assertTrue(vm.uiState.value.isReordering)
        vm.onAction(TemplateListAction.MoveTemplate(0, 2))
        assertEquals(expectedIds, vm.uiState.value.templates.map { it.id })

        val changeDeferred = launch(Dispatchers.Unconfined) {
            withTimeout(3_000L) {
                templateStore.changes.first()
            }
        }
        vm.onAction(TemplateListAction.CommitReorder)
        waitUntil { changeDeferred.isCompleted }
        changeDeferred.join()

        assertNull(vm.uiState.value.error)
        val persisted = templateStore.load(vault).map { it.id }
        assertEquals(expectedIds, persisted)
    }

    @Test
    fun updateSearchQuery_matchesAndRanksByNameKeywordAndMuscleGroup() = runBlocking {
        val vault = vaults.requireCurrentVault()
        catalogStore.ensureInitialized(vault)
        templateStore.save(vault, TrainingTemplateStore.PRESET_TEMPLATES)

        val vm = TemplateListViewModel(vaults, templateStore, catalogStore)
        waitUntil { !vm.uiState.value.isLoading && vm.uiState.value.templates.size == TrainingTemplateStore.PRESET_TEMPLATES.size }

        vm.onAction(TemplateListAction.UpdateSearchQuery("ppl"))
        assertEquals("ppl", vm.uiState.value.searchQuery)
        assertEquals(
            listOf(TrainingTemplateId("preset_push"), TrainingTemplateId("preset_pull")),
            vm.uiState.value.filteredTemplates.map { it.id },
        )

        vm.onAction(TemplateListAction.UpdateSearchQuery("胸"))
        val chestIds = vm.uiState.value.filteredTemplates.map { it.id }
        assertEquals(TrainingTemplateId("preset_chest_triceps"), chestIds.first())
        assertTrue(chestIds.contains(TrainingTemplateId("preset_push")))
        assertTrue(chestIds.contains(TrainingTemplateId("preset_full_body")))
        assertTrue(
            chestIds.indexOf(TrainingTemplateId("preset_push")) <
                chestIds.indexOf(TrainingTemplateId("preset_full_body")),
        )

        vm.onAction(TemplateListAction.UpdateSearchQuery("   "))
        assertTrue(vm.uiState.value.filteredTemplates.isEmpty())
    }

    @Test
    fun openAndDismissCreateSheet_resetsSearchQueryAndFilteredTemplates() = runBlocking {
        val vm = TemplateListViewModel(vaults, templateStore, catalogStore)
        waitUntil { !vm.uiState.value.isLoading && vm.uiState.value.templates.isNotEmpty() }

        vm.onAction(TemplateListAction.UpdateSearchQuery("胸"))
        assertTrue(vm.uiState.value.filteredTemplates.isNotEmpty())

        vm.onAction(TemplateListAction.OpenCreateSheet)
        assertEquals(TemplateListOverlay.CreateTemplate, vm.uiState.value.overlay)
        assertEquals("", vm.uiState.value.searchQuery)
        assertTrue(vm.uiState.value.filteredTemplates.isEmpty())

        vm.onAction(TemplateListAction.UpdateSearchQuery("胸"))
        assertTrue(vm.uiState.value.filteredTemplates.isNotEmpty())

        vm.onAction(TemplateListAction.DismissOverlay)
        assertEquals(TemplateListOverlay.None, vm.uiState.value.overlay)
        assertEquals("", vm.uiState.value.searchQuery)
        assertTrue(vm.uiState.value.filteredTemplates.isEmpty())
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
