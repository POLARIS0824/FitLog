package com.example.fitlog.feature.template

import android.Manifest
import android.app.Application
import android.os.Environment
import com.example.fitlog.core.model.ExerciseDefinition
import com.example.fitlog.core.model.ExerciseId
import com.example.fitlog.core.model.ExerciseNameConstraints
import com.example.fitlog.core.model.MuscleGroup
import com.example.fitlog.core.model.TemplateNameConstraints
import com.example.fitlog.core.model.TrainingFocusPreset
import com.example.fitlog.core.model.TrainingTemplate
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
    fun renameTemplate_toDuplicateName_keepsOverlayOpenWithInlineError() = runBlocking {
        val vault = vaults.requireCurrentVault()
        val catalog = catalogStore.ensureInitialized(vault)
        val (first, _) = templateStore.createTemplate(vault, "Push Day", catalog)
        val (second, _) = templateStore.createTemplate(vault, "Pull Day", catalog)

        val vm = TemplateEditViewModel(second.id, vaults, templateStore, catalogStore)
        waitUntil { !vm.uiState.value.isLoading && vm.uiState.value.template?.id == second.id }

        vm.onAction(TemplateEditAction.OpenRenameSheet)
        vm.onAction(TemplateEditAction.RenameTemplate("  push day  "))
        waitUntil { (vm.uiState.value.overlay as? TemplateEditOverlay.RenameTemplate)?.error is TemplateError.DuplicateName }

        assertEquals(
            TemplateEditOverlay.RenameTemplate(
                isSubmitting = false,
                error = TemplateError.DuplicateName("push day"),
            ),
            vm.uiState.value.overlay,
        )
        assertNull(vm.uiState.value.error)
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
    fun deleteTemplate_requiresConfirmationAndDeletesOnConfirm() = runBlocking {
        val vault = vaults.requireCurrentVault()
        val catalog = catalogStore.ensureInitialized(vault)
        val (created, _) = templateStore.createTemplate(vault, "Temp Template", catalog)
        templateStore.addExercise(vault, created.id, catalog.first().id, catalog)

        val vm = TemplateEditViewModel(created.id, vaults, templateStore, catalogStore)
        waitUntil {
            !vm.uiState.value.isLoading &&
                vm.uiState.value.template?.id == created.id &&
                vm.uiState.value.exercises.size == 1
        }

        vm.onAction(TemplateEditAction.RequestDeleteTemplate)
        waitUntil { vm.uiState.value.overlay is TemplateEditOverlay.ConfirmDeleteTemplate }

        assertEquals(
            TemplateEditOverlay.ConfirmDeleteTemplate(
                exerciseCount = 1,
            ),
            vm.uiState.value.overlay,
        )
        assertFalse(vm.uiState.value.isDeleted)
        assertTrue(templateStore.load(vault).any { it.id == created.id })

        vm.onAction(TemplateEditAction.ConfirmDeleteTemplate)
        waitUntil { vm.uiState.value.isDeleted }

        assertTrue(vm.uiState.value.isDeleted)
        assertEquals(TemplateEditOverlay.None, vm.uiState.value.overlay)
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
        assertEquals(TemplateEditOverlay.AddExercise(), vm.uiState.value.overlay)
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
        assertEquals(TemplateEditOverlay.RenameTemplate(), vm.uiState.value.overlay)
        assertEquals("", vm.uiState.value.searchQuery)
        assertEquals(vm.uiState.value.availableExercises.size, vm.uiState.value.filteredExercises.size)
    }

    @Test
    fun renameTemplate_validationFailureKeepsOverlayOpenWithInlineError() = runBlocking {
        val vault = vaults.requireCurrentVault()
        val catalog = catalogStore.ensureInitialized(vault)
        val templates = templateStore.ensureInitialized(vault, catalog)
        val target = templates.first()

        val vm = TemplateEditViewModel(target.id, vaults, templateStore, catalogStore)
        waitUntil { !vm.uiState.value.isLoading && vm.uiState.value.template?.id == target.id }

        vm.onAction(TemplateEditAction.OpenRenameSheet)

        vm.onAction(TemplateEditAction.RenameTemplate("   "))
        assertEquals(
            TemplateEditOverlay.RenameTemplate(isSubmitting = false, error = TemplateError.BlankName),
            vm.uiState.value.overlay,
        )

        vm.onAction(TemplateEditAction.RenameTemplate("一二三四五六七八九十一二三四五六七"))
        assertEquals(
            TemplateEditOverlay.RenameTemplate(
                isSubmitting = false,
                error = TemplateError.NameTooLong(TemplateNameConstraints.MAX_LENGTH),
            ),
            vm.uiState.value.overlay,
        )

        vm.onAction(TemplateEditAction.RenameTemplate("推举:胸"))
        assertEquals(
            TemplateEditOverlay.RenameTemplate(isSubmitting = false, error = TemplateError.InvalidCharacters),
            vm.uiState.value.overlay,
        )

        vm.onAction(TemplateEditAction.RenameTemplate(TrainingFocusPreset.REST.tag))
        assertEquals(
            TemplateEditOverlay.RenameTemplate(isSubmitting = false, error = TemplateError.ReservedName),
            vm.uiState.value.overlay,
        )
    }

    @Test
    fun requestDeleteTemplate_opensConfirmationAndBlocksLastTemplate() = runBlocking {
        val vault = vaults.requireCurrentVault()
        val catalog = catalogStore.ensureInitialized(vault)
        val (first, _) = templateStore.createTemplate(vault, "手臂专练", catalog)

        val vm = TemplateEditViewModel(first.id, vaults, templateStore, catalogStore)
        waitUntil { !vm.uiState.value.isLoading && vm.uiState.value.template?.id == first.id }

        vm.onAction(TemplateEditAction.RequestDeleteTemplate)
        waitUntil { vm.uiState.value.overlay is TemplateEditOverlay.ConfirmDeleteTemplate }
        assertEquals(
            TemplateEditOverlay.ConfirmDeleteTemplate(
                exerciseCount = 0,
            ),
            vm.uiState.value.overlay,
        )

        val onlyOne = TrainingTemplate(
            id = TrainingTemplateId("only_template"),
            name = "唯一模板",
        )
        templateStore.save(vault, listOf(onlyOne))

        val lastVm = TemplateEditViewModel(onlyOne.id, vaults, templateStore, catalogStore)
        waitUntil { !lastVm.uiState.value.isLoading && lastVm.uiState.value.template?.id == onlyOne.id }

        assertFalse(lastVm.uiState.value.canDeleteTemplate)
        lastVm.onAction(TemplateEditAction.RequestDeleteTemplate)
        assertEquals(
            TemplateEditOverlay.RenameTemplate(
                isSubmitting = false,
                error = TemplateError.CannotDeleteLastTemplate,
            ),
            lastVm.uiState.value.overlay,
        )
        assertFalse(lastVm.uiState.value.isDeleted)
    }

    @Test
    fun addExercise_blocksAt30ExercisesAndShowsInlineErrorForInvalidCustomName() = runBlocking {
        val vault = vaults.requireCurrentVault()
        val thirtyExercises = (1..TemplateNameConstraints.MAX_EXERCISES_PER_TEMPLATE).map { index ->
            ExerciseDefinition(
                id = ExerciseId("ex_$index"),
                canonicalName = "动作$index",
            )
        }
        val extraExercise = ExerciseDefinition(
            id = ExerciseId("ex_31"),
            canonicalName = "动作31",
        )
        catalogStore.save(vault, thirtyExercises + extraExercise)

        val fullTemplate = TrainingTemplate(
            id = TrainingTemplateId("full_tpl"),
            name = "满动作",
            exerciseIds = thirtyExercises.map { it.id },
        )
        val openTemplate = TrainingTemplate(
            id = TrainingTemplateId("open_tpl"),
            name = "普通模板",
            exerciseIds = emptyList(),
        )
        templateStore.save(vault, listOf(fullTemplate, openTemplate))

        val fullVm = TemplateEditViewModel(fullTemplate.id, vaults, templateStore, catalogStore)
        waitUntil {
            !fullVm.uiState.value.isLoading &&
                fullVm.uiState.value.exercises.size == TemplateNameConstraints.MAX_EXERCISES_PER_TEMPLATE
        }

        assertFalse(fullVm.uiState.value.canAddExercise)
        fullVm.onAction(TemplateEditAction.OpenAddExerciseSheet)
        assertEquals(TemplateEditOverlay.None, fullVm.uiState.value.overlay)
        assertEquals(
            TemplateError.ExerciseLimitReached(TemplateNameConstraints.MAX_EXERCISES_PER_TEMPLATE),
            fullVm.uiState.value.error,
        )

        val openVm = TemplateEditViewModel(openTemplate.id, vaults, templateStore, catalogStore)
        waitUntil { !openVm.uiState.value.isLoading && openVm.uiState.value.template?.id == openTemplate.id }

        openVm.onAction(TemplateEditAction.OpenAddExerciseSheet)
        openVm.onAction(TemplateEditAction.CreateAndAddExercise("杠铃*卧推"))
        assertEquals(
            TemplateEditOverlay.AddExercise(isSubmitting = false, error = TemplateError.InvalidCharacters),
            openVm.uiState.value.overlay,
        )

        openVm.onAction(TemplateEditAction.CreateAndAddExercise("1234567890123456789012345"))
        assertEquals(
            TemplateEditOverlay.AddExercise(
                isSubmitting = false,
                error = TemplateError.NameTooLong(ExerciseNameConstraints.MAX_LENGTH),
            ),
            openVm.uiState.value.overlay,
        )
    }

    @Test
    fun removeExercise_setsPendingDeletionAndRestoresAtOriginalIndexOnUndo() = runBlocking {
        val vault = vaults.requireCurrentVault()
        val ex1 = ExerciseDefinition(id = ExerciseId("ex_1"), canonicalName = "动作一")
        val ex2 = ExerciseDefinition(id = ExerciseId("ex_2"), canonicalName = "动作二")
        val ex3 = ExerciseDefinition(id = ExerciseId("ex_3"), canonicalName = "动作三")
        catalogStore.save(vault, listOf(ex1, ex2, ex3))
        val tpl = TrainingTemplate(
            id = TrainingTemplateId("tpl_undo"),
            name = "撤销测试",
            exerciseIds = listOf(ex1.id, ex2.id, ex3.id),
        )
        templateStore.save(vault, listOf(tpl))

        val vm = TemplateEditViewModel(tpl.id, vaults, templateStore, catalogStore)
        waitUntil { !vm.uiState.value.isLoading && vm.uiState.value.exercises.size == 3 }

        vm.onAction(TemplateEditAction.RemoveExercise(ex2.id))
        waitUntil { vm.uiState.value.exercises.map { it.id } == listOf(ex1.id, ex3.id) }
        assertEquals(
            PendingTemplateExerciseDeletion(exercise = ex2, originalIndex = 1),
            vm.uiState.value.pendingDeletion,
        )

        vm.onAction(TemplateEditAction.UndoRemoveExercise)
        waitUntil { vm.uiState.value.exercises.map { it.id } == listOf(ex1.id, ex2.id, ex3.id) }
        assertEquals(null, vm.uiState.value.pendingDeletion)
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
