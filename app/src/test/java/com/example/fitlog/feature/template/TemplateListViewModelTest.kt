package com.example.fitlog.feature.template

import android.Manifest
import android.app.Application
import android.os.Environment
import com.example.fitlog.core.model.ExerciseDefinition
import com.example.fitlog.core.model.ExerciseId
import com.example.fitlog.core.model.ExerciseNameConstraints
import com.example.fitlog.core.model.TemplateNameConstraints
import com.example.fitlog.core.model.TrainingFocusPreset
import com.example.fitlog.core.model.TrainingTemplate
import com.example.fitlog.core.model.TrainingTemplateId
import com.example.fitlog.core.model.WeightBasis
import com.example.fitlog.core.model.WeightMode
import com.example.fitlog.core.model.WeightUnit
import com.example.fitlog.core.vault.DiaryFileStore
import com.example.fitlog.core.vault.ExerciseCatalogStore
import com.example.fitlog.core.vault.TrainingTemplateStore
import com.example.fitlog.core.vault.VaultRepository
import com.example.fitlog.core.vault.VaultStatus
import com.example.fitlog.core.vault.VaultStorageAccess
import java.io.File
import java.util.UUID
import java.util.concurrent.CopyOnWriteArrayList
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
    fun createTemplate_withDuplicateName_setsInlineErrorAndKeepsOverlayOpen() = runBlocking {
        val vm = TemplateListViewModel(vaults, templateStore, catalogStore)
        waitUntil { !vm.uiState.value.isLoading && vm.uiState.value.templates.isNotEmpty() }

        vm.onAction(TemplateListAction.OpenCreateSheet)
        vm.onAction(TemplateListAction.CreateTemplate("Push Day"))
        waitUntil { vm.uiState.value.templates.any { it.name == "Push Day" } && vm.uiState.value.overlay == TemplateListOverlay.None }

        vm.onAction(TemplateListAction.OpenCreateSheet)
        vm.onAction(TemplateListAction.CreateTemplate("  push day  "))
        waitUntil { (vm.uiState.value.overlay as? TemplateListOverlay.CreateTemplate)?.error is TemplateError.DuplicateName }

        assertEquals(
            TemplateListOverlay.CreateTemplate(
                isSubmitting = false,
                error = TemplateError.DuplicateName("push day"),
            ),
            vm.uiState.value.overlay,
        )
        assertNull(vm.uiState.value.error)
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

        val changeReceived = kotlinx.coroutines.CompletableDeferred<Unit>()
        val changeJob = launch(Dispatchers.Unconfined) {
            templateStore.changes.first()
            changeReceived.complete(Unit)
        }
        try {
            vm.onAction(TemplateListAction.CommitReorder)
            waitUntil { changeReceived.isCompleted }
        } finally {
            changeJob.cancel()
        }

        assertNull(vm.uiState.value.error)
        val persisted = templateStore.load(vault).map { it.id }
        assertEquals(expectedIds, persisted)
    }

    @Test
    fun updateSearchQuery_matchesAndRanksUnaddedPresetsByNameKeywordAndMuscleGroup() = runBlocking {
        val vault = vaults.requireCurrentVault()
        catalogStore.ensureInitialized(vault)
        templateStore.save(
            vault,
            listOf(TrainingTemplate(id = TrainingTemplateId("custom_only"), name = "自定义专项")),
        )

        val vm = TemplateListViewModel(vaults, templateStore, catalogStore)
        waitUntil { !vm.uiState.value.isLoading && vm.uiState.value.templates.size == 1 }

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
        assertEquals(
            TrainingTemplateStore.PRESET_TEMPLATES.map { it.id },
            vm.uiState.value.filteredTemplates.map { it.id },
        )
    }

    @Test
    fun openAndDismissCreateSheet_resetsSearchQueryAndFilteredTemplates() = runBlocking {
        val vm = TemplateListViewModel(vaults, templateStore, catalogStore)
        waitUntil { !vm.uiState.value.isLoading && vm.uiState.value.templates.isNotEmpty() }

        vm.onAction(TemplateListAction.UpdateSearchQuery("ppl"))
        assertTrue(vm.uiState.value.filteredTemplates.isNotEmpty())

        vm.onAction(TemplateListAction.OpenCreateSheet)
        assertEquals(TemplateListOverlay.CreateTemplate(), vm.uiState.value.overlay)
        assertEquals("", vm.uiState.value.searchQuery)
        assertTrue(vm.uiState.value.filteredTemplates.isNotEmpty())

        vm.onAction(TemplateListAction.UpdateSearchQuery("ppl"))
        assertTrue(vm.uiState.value.filteredTemplates.isNotEmpty())

        vm.onAction(TemplateListAction.DismissOverlay)
        assertEquals(TemplateListOverlay.None, vm.uiState.value.overlay)
        assertEquals("", vm.uiState.value.searchQuery)
        assertTrue(vm.uiState.value.filteredTemplates.isEmpty())
    }

    @Test
    fun createTemplate_validationFailureKeepsOverlayOpenWithInlineError() = runBlocking {
        val vm = TemplateListViewModel(vaults, templateStore, catalogStore)
        waitUntil { !vm.uiState.value.isLoading && vm.uiState.value.templates.isNotEmpty() }

        vm.onAction(TemplateListAction.OpenCreateSheet)

        vm.onAction(TemplateListAction.CreateTemplate("   "))
        assertEquals(
            TemplateListOverlay.CreateTemplate(isSubmitting = false, error = TemplateError.BlankName),
            vm.uiState.value.overlay,
        )

        vm.onAction(TemplateListAction.CreateTemplate("一二三四五六七八九十一二三四五六七"))
        assertEquals(
            TemplateListOverlay.CreateTemplate(
                isSubmitting = false,
                error = TemplateError.NameTooLong(TemplateNameConstraints.MAX_LENGTH),
            ),
            vm.uiState.value.overlay,
        )

        vm.onAction(TemplateListAction.CreateTemplate("胸#三头"))
        assertEquals(
            TemplateListOverlay.CreateTemplate(isSubmitting = false, error = TemplateError.InvalidCharacters),
            vm.uiState.value.overlay,
        )

        vm.onAction(TemplateListAction.CreateTemplate(TrainingFocusPreset.REST.tag))
        assertEquals(
            TemplateListOverlay.CreateTemplate(isSubmitting = false, error = TemplateError.ReservedName),
            vm.uiState.value.overlay,
        )
        assertNull(vm.uiState.value.error)
    }

    @Test
    fun createTemplate_successClosesOverlayAndEmitsOpenTemplateNavEventOnce() = runBlocking {
        val vm = TemplateListViewModel(vaults, templateStore, catalogStore)
        waitUntil { !vm.uiState.value.isLoading && vm.uiState.value.templates.isNotEmpty() }

        val events = CopyOnWriteArrayList<TemplateListNavEvent>()
        val collector = launch(Dispatchers.Unconfined) {
            vm.navEvents.collect { events.add(it) }
        }
        try {
            vm.onAction(TemplateListAction.OpenCreateSheet)
            vm.onAction(TemplateListAction.CreateTemplate("  手臂   专练  "))
            waitUntil {
                vm.uiState.value.overlay == TemplateListOverlay.None &&
                    vm.uiState.value.templates.any { it.name == "手臂 专练" } &&
                    events.isNotEmpty()
            }

            val created = vm.uiState.value.templates.first { it.name == "手臂 专练" }
            assertEquals(TemplateListOverlay.None, vm.uiState.value.overlay)
            assertEquals(listOf(TemplateListNavEvent.OpenTemplate(created.id)), events)
        } finally {
            collector.cancel()
        }
    }

    @Test
    fun openCreateSheet_atMaxTemplates_blocksSheetAndSetsLimitError() = runBlocking {
        val vault = vaults.requireCurrentVault()
        catalogStore.ensureInitialized(vault)
        val twentyTemplates = (1..TemplateNameConstraints.MAX_TEMPLATES).map { index ->
            TrainingTemplate(
                id = TrainingTemplateId("t_$index"),
                name = "模板$index",
            )
        }
        templateStore.save(vault, twentyTemplates)

        val vm = TemplateListViewModel(vaults, templateStore, catalogStore)
        waitUntil { !vm.uiState.value.isLoading && vm.uiState.value.templates.size == TemplateNameConstraints.MAX_TEMPLATES }

        assertFalse(vm.uiState.value.canCreateTemplate)
        vm.onAction(TemplateListAction.OpenCreateSheet)

        assertEquals(TemplateListOverlay.None, vm.uiState.value.overlay)
        assertEquals(
            TemplateError.TemplateLimitReached(TemplateNameConstraints.MAX_TEMPLATES),
            vm.uiState.value.error,
        )
    }

    @Test
    fun selectTabExercises_exitsReorderingAndCommitsPendingReorder() = runBlocking {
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

        val changeReceived = kotlinx.coroutines.CompletableDeferred<Unit>()
        val changeJob = launch(Dispatchers.Unconfined) {
            templateStore.changes.first()
            changeReceived.complete(Unit)
        }
        try {
            vm.onAction(TemplateListAction.SelectTab(TemplateManagementTab.EXERCISES))
            assertEquals(TemplateManagementTab.EXERCISES, vm.uiState.value.activeTab)
            assertFalse(vm.uiState.value.isReordering)

            waitUntil { changeReceived.isCompleted }
        } finally {
            changeJob.cancel()
        }

        assertEquals(expectedIds, templateStore.load(vault).map { it.id })
    }

    @Test
    fun createExercise_handlesValidationDuplicateAndSuccess() = runBlocking {
        val vm = TemplateListViewModel(vaults, templateStore, catalogStore)
        waitUntil { !vm.uiState.value.isLoading && vm.uiState.value.exercises.isNotEmpty() }

        vm.onAction(TemplateListAction.OpenCreateExerciseSheet)
        assertEquals(TemplateListOverlay.CreateExercise(), vm.uiState.value.overlay)

        vm.onAction(TemplateListAction.CreateExercise("   "))
        assertEquals(
            TemplateListOverlay.CreateExercise(isSubmitting = false, error = TemplateError.BlankName),
            vm.uiState.value.overlay,
        )

        vm.onAction(TemplateListAction.CreateExercise("1234567890123456789012345"))
        assertEquals(
            TemplateListOverlay.CreateExercise(
                isSubmitting = false,
                error = TemplateError.NameTooLong(ExerciseNameConstraints.MAX_LENGTH),
            ),
            vm.uiState.value.overlay,
        )

        vm.onAction(TemplateListAction.CreateExercise("哑铃*卧推"))
        assertEquals(
            TemplateListOverlay.CreateExercise(isSubmitting = false, error = TemplateError.InvalidCharacters),
            vm.uiState.value.overlay,
        )

        val existingName = vm.uiState.value.exercises.first().canonicalName
        vm.onAction(TemplateListAction.CreateExercise("  $existingName  "))
        assertEquals(
            TemplateListOverlay.CreateExercise(
                isSubmitting = false,
                error = TemplateError.DuplicateExerciseName(existingName),
            ),
            vm.uiState.value.overlay,
        )

        vm.onAction(TemplateListAction.CreateExercise("  哈克深蹲   (窄距) "))
        waitUntil {
            vm.uiState.value.overlay == TemplateListOverlay.None &&
                vm.uiState.value.exercises.any { it.canonicalName == "哈克深蹲 (窄距)" }
        }

        assertEquals(TemplateListOverlay.None, vm.uiState.value.overlay)
        assertTrue(vm.uiState.value.exercises.any { it.canonicalName == "哈克深蹲 (窄距)" })
        assertTrue(vm.uiState.value.filteredLibraryExercises.any { it.canonicalName == "哈克深蹲 (窄距)" })
    }

    @Test
    fun exerciseDetailActions_renameBasisAliasAddRemoveAndErrorHandling() = runBlocking {
        val vault = vaults.requireCurrentVault()
        val firstId = ExerciseId("custom_press")
        val secondId = ExerciseId("custom_row")
        catalogStore.save(
            vault,
            listOf(
                ExerciseDefinition(
                    id = firstId,
                    canonicalName = "哑铃卧推",
                    aliases = listOf("DB Press"),
                    defaultBasis = WeightBasis.TOTAL,
                    defaultUnit = WeightUnit.KG,
                ),
                ExerciseDefinition(
                    id = secondId,
                    canonicalName = "杠铃划船",
                    aliases = listOf("Barbell Row"),
                    defaultBasis = WeightBasis.TOTAL,
                    defaultUnit = WeightUnit.KG,
                ),
            ),
        )
        templateStore.ensureInitialized(vault, catalogStore.load(vault))

        val vm = TemplateListViewModel(vaults, templateStore, catalogStore)
        waitUntil { !vm.uiState.value.isLoading && vm.uiState.value.exercises.size == 2 }

        vm.onAction(TemplateListAction.OpenExerciseDetail(firstId))
        assertEquals(TemplateListOverlay.ExerciseDetail(exerciseId = firstId), vm.uiState.value.overlay)

        vm.onAction(TemplateListAction.RenameExercise(firstId, "   "))
        assertEquals(
            TemplateListOverlay.ExerciseDetail(
                exerciseId = firstId,
                isSubmitting = false,
                error = TemplateError.BlankName,
            ),
            vm.uiState.value.overlay,
        )

        vm.onAction(TemplateListAction.ClearOverlayError)
        assertEquals(
            TemplateListOverlay.ExerciseDetail(exerciseId = firstId, isSubmitting = false, error = null),
            vm.uiState.value.overlay,
        )

        vm.onAction(TemplateListAction.RenameExercise(firstId, "杠铃划船"))
        waitUntil {
            (vm.uiState.value.overlay as? TemplateListOverlay.ExerciseDetail)?.error is TemplateError.DuplicateExerciseName
        }
        assertEquals(
            TemplateListOverlay.ExerciseDetail(
                exerciseId = firstId,
                isSubmitting = false,
                error = TemplateError.DuplicateExerciseName("杠铃划船"),
            ),
            vm.uiState.value.overlay,
        )

        vm.onAction(TemplateListAction.RenameExercise(firstId, "平板哑铃卧推"))
        waitUntil {
            vm.uiState.value.exercises.first { it.id == firstId }.canonicalName == "平板哑铃卧推" &&
                vm.uiState.value.overlay == TemplateListOverlay.ExerciseDetail(exerciseId = firstId)
        }
        assertEquals(
            listOf("DB Press", "哑铃卧推"),
            vm.uiState.value.exercises.first { it.id == firstId }.aliases,
        )

        vm.onAction(TemplateListAction.ChangeExerciseBasis(firstId, WeightMode.PER_SIDE))
        waitUntil {
            vm.uiState.value.exercises.first { it.id == firstId }.defaultBasis == WeightBasis.PER_SIDE &&
                vm.uiState.value.overlay == TemplateListOverlay.ExerciseDetail(exerciseId = firstId)
        }

        vm.onAction(TemplateListAction.AddExerciseAlias(firstId, "Barbell Row"))
        waitUntil {
            (vm.uiState.value.overlay as? TemplateListOverlay.ExerciseDetail)?.error is TemplateError.DuplicateExerciseName
        }

        vm.onAction(TemplateListAction.AddExerciseAlias(firstId, "平推"))
        waitUntil {
            "平推" in vm.uiState.value.exercises.first { it.id == firstId }.aliases &&
                vm.uiState.value.overlay == TemplateListOverlay.ExerciseDetail(exerciseId = firstId)
        }

        vm.onAction(TemplateListAction.RemoveExerciseAlias(firstId, "db   press"))
        waitUntil {
            "DB Press" !in vm.uiState.value.exercises.first { it.id == firstId }.aliases &&
                vm.uiState.value.overlay == TemplateListOverlay.ExerciseDetail(exerciseId = firstId)
        }
        assertEquals(
            listOf("哑铃卧推", "平推"),
            vm.uiState.value.exercises.first { it.id == firstId }.aliases,
        )
    }

    @Test
    fun mergeExercise_mergesCatalogAndReplacesSourceIdInTemplates() = runBlocking {
        val vault = vaults.requireCurrentVault()
        val sourceId = ExerciseId("custom_source")
        val targetId = ExerciseId("custom_target")
        val otherId = ExerciseId("custom_other")
        catalogStore.save(
            vault,
            listOf(
                ExerciseDefinition(
                    id = sourceId,
                    canonicalName = "平板哑铃卧推",
                    aliases = listOf("旧平板推"),
                    defaultBasis = WeightBasis.PER_SIDE,
                    defaultUnit = WeightUnit.KG,
                ),
                ExerciseDefinition(
                    id = targetId,
                    canonicalName = "哑铃平板卧推",
                    aliases = listOf("DB Flat Press"),
                    defaultBasis = WeightBasis.PER_SIDE,
                    defaultUnit = WeightUnit.KG,
                ),
                ExerciseDefinition(
                    id = otherId,
                    canonicalName = "绳索下拉",
                    aliases = emptyList(),
                    defaultBasis = WeightBasis.TOTAL,
                    defaultUnit = WeightUnit.KG,
                ),
            ),
        )
        val t1Id = TrainingTemplateId("t_source_only")
        val t2Id = TrainingTemplateId("t_both")
        templateStore.save(
            vault,
            listOf(
                TrainingTemplate(id = t1Id, name = "胸日甲", exerciseIds = listOf(sourceId, otherId)),
                TrainingTemplate(id = t2Id, name = "胸日乙", exerciseIds = listOf(targetId, sourceId)),
            ),
        )

        val vm = TemplateListViewModel(vaults, templateStore, catalogStore)
        waitUntil { !vm.uiState.value.isLoading && vm.uiState.value.exercises.size == 3 }

        vm.onAction(TemplateListAction.OpenExerciseDetail(sourceId))
        vm.onAction(TemplateListAction.RequestMergeExercise(sourceId, targetId))
        assertEquals(
            TemplateListOverlay.ConfirmMergeExercise(
                sourceId = sourceId,
                sourceName = "平板哑铃卧推",
                targetId = targetId,
                targetName = "哑铃平板卧推",
            ),
            vm.uiState.value.overlay,
        )
        vm.onAction(TemplateListAction.ConfirmMergeExercise)

        waitUntil {
            vm.uiState.value.overlay == TemplateListOverlay.ExerciseDetail(exerciseId = targetId) &&
                vm.uiState.value.exercises.none { it.id == sourceId } &&
                vm.uiState.value.templates.first { it.id == t1Id }.exerciseIds == listOf(targetId, otherId)
        }

        val target = vm.uiState.value.exercises.first { it.id == targetId }
        assertEquals(listOf("DB Flat Press", "平板哑铃卧推", "旧平板推"), target.aliases)
        assertEquals(listOf(targetId, otherId), templateStore.load(vault).first { it.id == t1Id }.exerciseIds)
        assertEquals(listOf(targetId), templateStore.load(vault).first { it.id == t2Id }.exerciseIds)
    }

    @Test
    fun requestDeleteExercise_blocksPresetAndReferenced_andConfirmsUnreferencedCustomDeletion() = runBlocking {
        val vault = vaults.requireCurrentVault()
        val presetId = ExerciseCatalogStore.presetExerciseIds().first()
        val customInUseId = ExerciseId("custom_in_use")
        val customUnusedId = ExerciseId("custom_unused")
        val seedCatalog = catalogStore.ensureInitialized(vault) + listOf(
            ExerciseDefinition(
                id = customInUseId,
                canonicalName = "引用中的自定义动作",
                aliases = emptyList(),
                defaultBasis = WeightBasis.TOTAL,
                defaultUnit = WeightUnit.KG,
            ),
            ExerciseDefinition(
                id = customUnusedId,
                canonicalName = "未引用的自定义动作",
                aliases = emptyList(),
                defaultBasis = WeightBasis.TOTAL,
                defaultUnit = WeightUnit.KG,
            ),
        )
        catalogStore.save(vault, seedCatalog)
        templateStore.save(
            vault,
            listOf(
                TrainingTemplate(
                    id = TrainingTemplateId("t_ref"),
                    name = "测试模板",
                    exerciseIds = listOf(customInUseId),
                ),
            ),
        )

        val vm = TemplateListViewModel(vaults, templateStore, catalogStore)
        waitUntil {
            !vm.uiState.value.isLoading &&
                customInUseId in vm.uiState.value.referencedExerciseIds &&
                vm.uiState.value.exercises.any { it.id == customUnusedId }
        }

        vm.onAction(TemplateListAction.RequestDeleteExercise(presetId))
        assertEquals(
            TemplateListOverlay.ExerciseDetail(
                exerciseId = presetId,
                isSubmitting = false,
                error = TemplateError.PresetExerciseCannotDelete,
            ),
            vm.uiState.value.overlay,
        )

        vm.onAction(TemplateListAction.RequestDeleteExercise(customInUseId))
        assertEquals(
            TemplateListOverlay.ExerciseDetail(
                exerciseId = customInUseId,
                isSubmitting = false,
                error = TemplateError.ExerciseInUse,
            ),
            vm.uiState.value.overlay,
        )

        vm.onAction(TemplateListAction.RequestDeleteExercise(customUnusedId))
        assertEquals(
            TemplateListOverlay.ConfirmDeleteExercise(
                exerciseId = customUnusedId,
                exerciseName = "未引用的自定义动作",
            ),
            vm.uiState.value.overlay,
        )

        vm.onAction(TemplateListAction.ConfirmDeleteExercise)
        waitUntil {
            vm.uiState.value.overlay == TemplateListOverlay.None &&
                vm.uiState.value.exercises.none { it.id == customUnusedId }
        }

        assertEquals(TemplateListOverlay.None, vm.uiState.value.overlay)
        assertFalse(catalogStore.load(vault).any { it.id == customUnusedId })
    }

    @Test
    fun scanUnmatchedAndBindAliases_populatesInboxAndAutoRefreshesReport() = runBlocking {
        val vault = vaults.requireCurrentVault()
        val targetExerciseId = ExerciseId("custom_bench")
        val targetTemplateId = TrainingTemplateId("t_chest")
        catalogStore.save(
            vault,
            listOf(
                ExerciseDefinition(
                    id = targetExerciseId,
                    canonicalName = "杠铃卧推",
                    aliases = emptyList(),
                    defaultBasis = WeightBasis.TOTAL,
                    defaultUnit = WeightUnit.KG,
                ),
            ),
        )
        templateStore.save(
            vault,
            listOf(
                TrainingTemplate(
                    id = targetTemplateId,
                    name = "胸肌与三头",
                    aliases = emptyList(),
                    exerciseIds = listOf(targetExerciseId),
                ),
            ),
        )
        File(vaultDir, "2026-04-10.md").writeText(
            """
            ---
            tags:
              - 历史胸日
            ---
            <!-- fitlog:workout:start -->
            - **历史平板卧推**：60kg 3×10
            <!-- fitlog:workout:end -->
            """.trimIndent() + "\n",
            Charsets.UTF_8,
        )

        val vm = TemplateListViewModel(vaults, templateStore, catalogStore, DiaryFileStore())
        waitUntil { !vm.uiState.value.isLoading && vm.uiState.value.exercises.size == 1 && vm.uiState.value.templates.size == 1 }

        vm.onAction(TemplateListAction.ScanUnmatchedVaultItems)
        waitUntil {
            !vm.uiState.value.isScanningUnmatched &&
                vm.uiState.value.overlay == TemplateListOverlay.UnmatchedInbox() &&
                vm.uiState.value.unmatchedReport != null
        }

        val initialReport = vm.uiState.value.unmatchedReport!!
        assertEquals(1, initialReport.scannedDiaryCount)
        assertEquals(listOf("历史平板卧推"), initialReport.unmatchedExercises.map { it.rawName })
        assertEquals(listOf("历史胸日"), initialReport.unmatchedFocusTags.map { it.rawName })

        vm.onAction(TemplateListAction.BindUnmatchedExerciseAsAlias("历史平板卧推", targetExerciseId))
        waitUntil {
            val report = vm.uiState.value.unmatchedReport
            val overlay = vm.uiState.value.overlay as? TemplateListOverlay.UnmatchedInbox
            overlay != null && !overlay.isSubmitting && report != null && report.unmatchedExercises.isEmpty()
        }

        assertTrue("历史平板卧推" in catalogStore.load(vault).first { it.id == targetExerciseId }.aliases)
        assertEquals(listOf("历史胸日"), vm.uiState.value.unmatchedReport!!.unmatchedFocusTags.map { it.rawName })

        vm.onAction(TemplateListAction.BindUnmatchedTagAsTemplateAlias("历史胸日", targetTemplateId))
        waitUntil {
            val report = vm.uiState.value.unmatchedReport
            val overlay = vm.uiState.value.overlay as? TemplateListOverlay.UnmatchedInbox
            overlay != null && !overlay.isSubmitting && report != null && report.unmatchedFocusTags.isEmpty()
        }

        assertTrue("历史胸日" in templateStore.load(vault).first { it.id == targetTemplateId }.aliases)
        assertTrue(vm.uiState.value.unmatchedReport!!.unmatchedExercises.isEmpty())
        assertTrue(vm.uiState.value.unmatchedReport!!.unmatchedFocusTags.isEmpty())
    }

    @Test
    fun templateListUiStateLoadState_mapsLoadingAndReadyAccurately() {
        val sampleTemplates = listOf(
            TrainingTemplate(
                id = TrainingTemplateId("t_push"),
                name = "推日",
                exerciseIds = listOf(ExerciseId("bench_press")),
            ),
        )
        val sampleExercises = listOf(
            ExerciseDefinition(
                id = ExerciseId("bench_press"),
                canonicalName = "杠铃卧推",
                aliases = emptyList(),
                defaultBasis = WeightBasis.TOTAL,
                defaultUnit = WeightUnit.KG,
            ),
        )

        val loadingState = TemplateListUiState(
            isLoading = true,
            templates = sampleTemplates,
            exercises = sampleExercises,
        )
        assertEquals(TemplateListLoadState.Loading, loadingState.loadState)

        val readyState = TemplateListUiState(
            isLoading = false,
            templates = sampleTemplates,
            exercises = sampleExercises,
        )
        assertEquals(
            TemplateListLoadState.Ready(
                templates = sampleTemplates,
                exercises = sampleExercises,
            ),
            readyState.loadState,
        )
    }

    @Test
    fun templateEditUiStateLoadState_mapsLoadingAndReadyAccurately() {
        val sampleTemplate = TrainingTemplate(
            id = TrainingTemplateId("t_legs"),
            name = "腿日",
            exerciseIds = listOf(ExerciseId("barbell_squat")),
        )
        val sampleExercises = listOf(
            ExerciseDefinition(
                id = ExerciseId("barbell_squat"),
                canonicalName = "杠铃深蹲",
                aliases = emptyList(),
                defaultBasis = WeightBasis.TOTAL,
                defaultUnit = WeightUnit.KG,
            ),
        )

        val loadingState = TemplateEditUiState(
            isLoading = true,
            template = sampleTemplate,
            exercises = sampleExercises,
        )
        assertEquals(TemplateEditLoadState.Loading, loadingState.loadState)

        val readyState = TemplateEditUiState(
            isLoading = false,
            template = sampleTemplate,
            exercises = sampleExercises,
        )
        assertEquals(
            TemplateEditLoadState.Ready(
                template = sampleTemplate,
                exercises = sampleExercises,
            ),
            readyState.loadState,
        )

        val readyNullTemplateState = TemplateEditUiState(
            isLoading = false,
            template = null,
            exercises = emptyList(),
        )
        assertEquals(
            TemplateEditLoadState.Ready(
                template = null,
                exercises = emptyList(),
            ),
            readyNullTemplateState.loadState,
        )
    }

    @Test
    fun openCreateSheet_listsUnaddedPresetsAndImportNavigatesToEdit() = runBlocking {
        val vault = vaults.requireCurrentVault()
        val allPresets = com.example.fitlog.core.vault.PresetCatalogLoader.templates
        val existingPreset = allPresets.first()
        val unaddedPreset = allPresets.first { it.id != existingPreset.id }
        templateStore.save(vault, listOf(existingPreset))

        val vm = TemplateListViewModel(vaults, templateStore, catalogStore)
        waitUntil { !vm.uiState.value.isLoading && vm.uiState.value.templates.size == 1 }

        vm.onAction(TemplateListAction.OpenCreateSheet)
        assertTrue(vm.uiState.value.filteredTemplates.none { it.id == existingPreset.id })
        assertTrue(vm.uiState.value.filteredTemplates.any { it.id == unaddedPreset.id })

        val navEvents = mutableListOf<TemplateListNavEvent>()
        val collector = launch { vm.navEvents.collect { navEvents += it } }
        try {
            vm.onAction(TemplateListAction.ImportPresetTemplate(unaddedPreset.id))

            waitUntil {
                vm.uiState.value.overlay == TemplateListOverlay.None &&
                    vm.uiState.value.templates.any { it.id == unaddedPreset.id } &&
                    navEvents.isNotEmpty()
            }
        } finally {
            collector.cancel()
        }

        assertEquals(
            listOf(TemplateListNavEvent.OpenTemplate(unaddedPreset.id)),
            navEvents,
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
}
