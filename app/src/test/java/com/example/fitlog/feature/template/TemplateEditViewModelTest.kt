package com.example.fitlog.feature.template

import android.Manifest
import android.app.Application
import android.os.Environment
import com.example.fitlog.core.model.ExerciseId
import com.example.fitlog.core.model.MuscleGroup
import com.example.fitlog.core.model.TrainingTemplateId
import com.example.fitlog.core.model.WeightBasis
import com.example.fitlog.core.model.WeightMode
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
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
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
class TemplateEditViewModelTest {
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
        vaultDir = File(extRoot, "fitlog_template_edit_vm_test_${UUID.randomUUID()}").apply { mkdirs() }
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
    fun initialLoad_resolvesTemplateExercisesAndAvailableExercises() = runBlocking {
        val vault = vaults.requireCurrentVault()
        val catalog = catalogStore.ensureInitialized(vault)
        val templates = templateStore.ensureInitialized(vault, catalog)
        val target = templates.first()

        val vm = TemplateEditViewModel(target.id, vaults, templateStore, catalogStore)
        waitUntil { !vm.uiState.value.isLoading && vm.uiState.value.template != null }

        val state = vm.uiState.value
        assertFalse(state.isLoading)
        assertNotNull(state.template)
        assertEquals(target.id, state.template!!.id)
        assertEquals(target.exerciseIds, state.exercises.map { it.id })
        val includedIds = state.exercises.mapTo(HashSet()) { it.id }
        val availableIds = state.availableExercises.mapTo(HashSet()) { it.id }
        assertTrue(includedIds.intersect(availableIds).isEmpty())
        assertEquals(catalog.size, state.exercises.size + state.availableExercises.size)
    }

    @Test
    fun renameTemplate_toDuplicateName_setsDuplicateNameError() = runBlocking {
        val vault = vaults.requireCurrentVault()
        val catalog = catalogStore.ensureInitialized(vault)
        val (first, _) = templateStore.createTemplate(vault, "Push Day", catalog)
        val (second, _) = templateStore.createTemplate(vault, "Pull Day", catalog)

        val vm = TemplateEditViewModel(second.id, vaults, templateStore, catalogStore)
        waitUntil { !vm.uiState.value.isLoading && vm.uiState.value.template?.id == second.id }

        vm.onAction(TemplateEditAction.RenameTemplate("  push day  "))
        waitUntil { vm.uiState.value.error is TemplateError.DuplicateName }

        assertEquals(TemplateError.DuplicateName("push day"), vm.uiState.value.error)
        assertEquals("Pull Day", vm.uiState.value.template?.name)
        assertEquals("Push Day", templateStore.load(vault).first { it.id == first.id }.name)
    }

    @Test
    fun changeExerciseBasis_updatesCatalogDefaultBasis() = runBlocking {
        val vault = vaults.requireCurrentVault()
        val catalog = catalogStore.ensureInitialized(vault)
        val templates = templateStore.ensureInitialized(vault, catalog)
        val target = templates.first()
        val exerciseId = target.exerciseIds.first()

        val vm = TemplateEditViewModel(target.id, vaults, templateStore, catalogStore)
        waitUntil { !vm.uiState.value.isLoading && vm.uiState.value.exercises.isNotEmpty() }

        vm.onAction(TemplateEditAction.ChangeExerciseBasis(exerciseId, WeightMode.PER_SIDE))
        waitUntil {
            vm.uiState.value.exercises.firstOrNull { it.id == exerciseId }?.defaultBasis == WeightBasis.PER_SIDE
        }

        assertEquals(
            WeightBasis.PER_SIDE,
            vm.uiState.value.exercises.first { it.id == exerciseId }.defaultBasis,
        )
        val persisted = catalogStore.load(vault).first { it.id == exerciseId }
        assertEquals(WeightBasis.PER_SIDE, persisted.defaultBasis)
    }

    @Test
    fun deleteTemplate_setsIsDeletedTrueAndRemovesFromStore() = runBlocking {
        val vault = vaults.requireCurrentVault()
        val catalog = catalogStore.ensureInitialized(vault)
        val (created, _) = templateStore.createTemplate(vault, "Temp Template", catalog)

        val vm = TemplateEditViewModel(created.id, vaults, templateStore, catalogStore)
        waitUntil { !vm.uiState.value.isLoading && vm.uiState.value.template?.id == created.id }

        vm.onAction(TemplateEditAction.DeleteTemplate)
        waitUntil { vm.uiState.value.isDeleted }

        assertTrue(vm.uiState.value.isDeleted)
        assertFalse(templateStore.load(vault).any { it.id == created.id })
    }

    @Test
    fun updateSearchQuery_matchesAndRanksByNameAliasMuscleGroupAndEquipment() = runBlocking {
        val vault = vaults.requireCurrentVault()
        val catalog = catalogStore.ensureInitialized(vault)
        templateStore.ensureInitialized(vault, catalog)
        val backTemplateId = TrainingTemplateId("preset_back_biceps")

        val vm = TemplateEditViewModel(backTemplateId, vaults, templateStore, catalogStore)
        waitUntil { !vm.uiState.value.isLoading && vm.uiState.value.template?.id == backTemplateId }

        vm.onAction(TemplateEditAction.UpdateSearchQuery("rdl"))
        assertEquals("rdl", vm.uiState.value.searchQuery)
        assertEquals(
            ExerciseId("romanian_deadlift"),
            vm.uiState.value.filteredExercises.firstOrNull()?.id,
        )

        vm.onAction(TemplateEditAction.UpdateSearchQuery("胸"))
        val chestIds = vm.uiState.value.filteredExercises.map { it.id }
        assertTrue(chestIds.contains(ExerciseId("machine_chest_press")))
        assertTrue(chestIds.contains(ExerciseId("barbell_bench_press")))
        assertTrue(
            chestIds.indexOf(ExerciseId("machine_chest_press")) <
                chestIds.indexOf(ExerciseId("barbell_bench_press")),
        )

        vm.onAction(TemplateEditAction.UpdateSearchQuery("哑铃 胸"))
        val dumbbellChestIds = vm.uiState.value.filteredExercises.map { it.id }
        assertTrue(dumbbellChestIds.contains(ExerciseId("dumbbell_flat_bench_press")))
        assertTrue(dumbbellChestIds.contains(ExerciseId("dumbbell_incline_bench_press")))
        assertFalse(dumbbellChestIds.contains(ExerciseId("barbell_bench_press")))
        assertFalse(dumbbellChestIds.contains(ExerciseId("single_arm_dumbbell_row")))

        vm.onAction(TemplateEditAction.UpdateSearchQuery("   "))
        val defaultBrowsable = vm.uiState.value.filteredExercises
        assertEquals(vm.uiState.value.availableExercises.size, defaultBrowsable.size)
        assertTrue(
            defaultBrowsable.first().primaryMuscle == MuscleGroup.BACK ||
                defaultBrowsable.first().primaryMuscle == MuscleGroup.BICEPS,
        )

        vm.onAction(TemplateEditAction.UpdateSearchQuery("不存在的动作xyz"))
        assertTrue(vm.uiState.value.filteredExercises.isEmpty())
    }

    @Test
    fun openAndDismissOverlay_resetsSearchQueryAndFilteredExercises() = runBlocking {
        val vault = vaults.requireCurrentVault()
        val catalog = catalogStore.ensureInitialized(vault)
        templateStore.ensureInitialized(vault, catalog)
        val backTemplateId = TrainingTemplateId("preset_back_biceps")

        val vm = TemplateEditViewModel(backTemplateId, vaults, templateStore, catalogStore)
        waitUntil { !vm.uiState.value.isLoading && vm.uiState.value.template?.id == backTemplateId }

        vm.onAction(TemplateEditAction.UpdateSearchQuery("rdl"))
        assertEquals(1, vm.uiState.value.filteredExercises.size)

        vm.onAction(TemplateEditAction.OpenAddExerciseSheet)
        assertEquals(TemplateEditOverlay.AddExercise, vm.uiState.value.overlay)
        assertEquals("", vm.uiState.value.searchQuery)
        assertEquals(vm.uiState.value.availableExercises.size, vm.uiState.value.filteredExercises.size)

        vm.onAction(TemplateEditAction.UpdateSearchQuery("胸"))
        assertTrue(vm.uiState.value.filteredExercises.size < vm.uiState.value.availableExercises.size)

        vm.onAction(TemplateEditAction.DismissOverlay)
        assertEquals(TemplateEditOverlay.None, vm.uiState.value.overlay)
        assertEquals("", vm.uiState.value.searchQuery)
        assertEquals(vm.uiState.value.availableExercises.size, vm.uiState.value.filteredExercises.size)

        vm.onAction(TemplateEditAction.UpdateSearchQuery("rdl"))
        assertEquals(1, vm.uiState.value.filteredExercises.size)

        vm.onAction(TemplateEditAction.OpenRenameSheet)
        assertEquals(TemplateEditOverlay.RenameTemplate, vm.uiState.value.overlay)
        assertEquals("", vm.uiState.value.searchQuery)
        assertEquals(vm.uiState.value.availableExercises.size, vm.uiState.value.filteredExercises.size)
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
