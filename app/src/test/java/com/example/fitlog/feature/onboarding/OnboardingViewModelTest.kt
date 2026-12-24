package com.example.fitlog.feature.onboarding

import android.Manifest
import android.app.Application
import android.os.Environment
import com.example.fitlog.core.vault.ExerciseCatalogStore
import com.example.fitlog.core.vault.PresetCatalogLoader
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
import kotlinx.coroutines.runBlocking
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
class OnboardingViewModelTest {
    private lateinit var app: Application
    private lateinit var scope: CoroutineScope
    private lateinit var vaultDir: File
    private lateinit var vaults: VaultRepository
    private lateinit var catalogStore: ExerciseCatalogStore
    private lateinit var templateStore: TrainingTemplateStore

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
        vaultDir = File(extRoot, "fitlog_onboarding_vm_test_${UUID.randomUUID()}").apply { mkdirs() }
        vaults = VaultRepository(app, VaultStorageAccess(app), scope)
        catalogStore = ExerciseCatalogStore()
        templateStore = TrainingTemplateStore()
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
    fun initialState_loadsAllPresetsAndPreselectsDefaultStarters() {
        val vm = OnboardingViewModel(vaults, catalogStore, templateStore)
        val state = vm.uiState.value

        assertEquals(TrainingTemplateStore.PRESET_TEMPLATES, state.presets)
        assertEquals(10, state.presets.size)
        assertEquals(
            PresetCatalogLoader.defaultStarterTemplates.map { it.id }.toSet(),
            state.selectedIds,
        )
        assertEquals(5, state.selectedIds.size)
        assertTrue(state.canConfirm)
        assertFalse(state.isSaving)
        assertFalse(state.error)
        assertFalse(state.completed)
    }

    @Test
    fun togglePreset_addsAndRemovesSelectionAndGuardsEmptySelection() {
        val vm = OnboardingViewModel(vaults, catalogStore, templateStore)
        val extraPreset = TrainingTemplateStore.PRESET_TEMPLATES.first { preset ->
            preset.id !in vm.uiState.value.selectedIds
        }

        vm.togglePreset(extraPreset.id)
        assertTrue(extraPreset.id in vm.uiState.value.selectedIds)
        assertEquals(6, vm.uiState.value.selectedIds.size)

        vm.uiState.value.selectedIds.toList().forEach { id ->
            vm.togglePreset(id)
        }

        assertTrue(vm.uiState.value.selectedIds.isEmpty())
        assertFalse(vm.uiState.value.canConfirm)

        vm.confirm()
        assertFalse(vm.uiState.value.isSaving)
        assertFalse(vm.uiState.value.completed)
        assertFalse(File(File(vaultDir, ".fitlog"), "templates.json").exists())
    }

    @Test
    fun confirm_persistsExercisesAndSelectedTemplatesInPresetOrder() = runBlocking {
        val vault = vaults.requireCurrentVault()
        assertFalse(templateStore.hasSavedTemplates(vault))

        val vm = OnboardingViewModel(vaults, catalogStore, templateStore)
        val presets = TrainingTemplateStore.PRESET_TEMPLATES
        val keepFirst = presets[0]
        val addLater = presets[6]

        vm.uiState.value.selectedIds.toList().forEach { id ->
            if (id != keepFirst.id) {
                vm.togglePreset(id)
            }
        }
        vm.togglePreset(addLater.id)

        vm.confirm()
        waitUntil { vm.uiState.value.completed }

        assertTrue(vm.uiState.value.completed)
        assertFalse(vm.uiState.value.isSaving)
        assertFalse(vm.uiState.value.error)

        val exercisesFile = File(File(vaultDir, ".fitlog"), "exercises.json")
        val templatesFile = File(File(vaultDir, ".fitlog"), "templates.json")
        assertTrue(exercisesFile.isFile)
        assertTrue(templatesFile.isFile)
        assertTrue(templateStore.hasSavedTemplates(vault))

        val savedCatalog = catalogStore.load(vault)
        assertEquals(ExerciseCatalogStore.DEFAULT_EXERCISES, savedCatalog)

        val savedTemplates = templateStore.load(vault)
        assertEquals(listOf(keepFirst.id, addLater.id), savedTemplates.map { it.id })
    }

    @Test
    fun startedWithReadyVault_atSelectTemplates_canGoBackToVaultConnect() {
        val vm = OnboardingViewModel(vaults, catalogStore, templateStore)
        assertEquals(OnboardingStep.SelectTemplates, vm.uiState.value.step)
        assertTrue(vm.uiState.value.startedWithReadyVault)
        assertTrue(vm.uiState.value.canGoBack)

        vm.previousStep()
        assertEquals(OnboardingStep.VaultConnect, vm.uiState.value.step)
    }

    @Test
    fun onFolderPicked_withDifferentFolderWhenConnected_resetsIsVaultConnected() {
        val otherDir = File(
            Environment.getExternalStorageDirectory(),
            "fitlog_onboarding_other_${UUID.randomUUID()}",
        ).apply { mkdirs() }
        try {
            val vm = OnboardingViewModel(
                vaults = vaults,
                catalogStore = catalogStore,
                templateStore = templateStore,
                storage = VaultStorageAccess(app),
            )
            assertTrue(vm.uiState.value.isVaultConnected)

            vm.onFolderPicked(otherDir)

            assertFalse(vm.uiState.value.isVaultConnected)
        } finally {
            otherDir.deleteRecursively()
        }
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
