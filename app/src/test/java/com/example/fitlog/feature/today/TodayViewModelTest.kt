package com.example.fitlog.feature.today

import android.Manifest
import android.app.Application
import android.os.Environment
import com.example.fitlog.core.markdown.DiaryMarkdownFormatter
import com.example.fitlog.core.model.DiaryDate
import com.example.fitlog.core.model.Load
import com.example.fitlog.core.model.TrainingFocus
import com.example.fitlog.core.model.TrainingFocusPreset
import com.example.fitlog.core.model.WeightBasis
import com.example.fitlog.core.model.WeightMode
import com.example.fitlog.core.vault.DiaryFileStore
import com.example.fitlog.core.vault.ExerciseCatalogStore
import com.example.fitlog.core.vault.TrainingTemplateStore
import com.example.fitlog.core.vault.VaultRepository
import com.example.fitlog.core.vault.VaultStatus
import com.example.fitlog.core.vault.VaultStorageAccess
import java.io.File
import java.time.LocalDate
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
class TodayViewModelTest {
    private lateinit var app: Application
    private lateinit var scope: CoroutineScope
    private lateinit var vaultDir: File
    private lateinit var vaults: VaultRepository
    private lateinit var diaryFiles: DiaryFileStore
    private lateinit var exerciseCatalog: ExerciseCatalogStore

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
        vaultDir = File(extRoot, "fitlog_today_vm_test_${UUID.randomUUID()}").apply { mkdirs() }
        vaults = VaultRepository(app, VaultStorageAccess(app), scope)
        diaryFiles = DiaryFileStore()
        exerciseCatalog = ExerciseCatalogStore()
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
    fun workoutFlow_bodyweightAddedWeight_swipeDeleteUndo_andHydrationRoundTrip() = runBlocking {
        val today = DiaryDate(LocalDate.now().toString())
        val vm = TodayViewModel(vaults, diaryFiles, exerciseCatalog)
        waitUntil { !vm.uiState.value.isLoading && vm.uiState.value.catalog.isNotEmpty() }

        assertEquals(DayBodyMode.PickFocus, vm.uiState.value.dayBodyMode)

        vm.selectFocusPreset(TrainingFocusPreset.CHEST_TRICEPS)
        assertEquals(TrainingFocus.CHEST_TRICEPS, vm.uiState.value.draft.focus)
        assertEquals(DayBodyMode.EmptyWorkout, vm.uiState.value.dayBodyMode)

        vm.addExercise()
        assertEquals(1, vm.uiState.value.draft.exercises.size)
        assertTrue(vm.uiState.value.isKeyboardVisible)

        vm.setActiveLoadMode(WeightMode.BODYWEIGHT)
        assertEquals(Load.Bodyweight, vm.uiState.value.activeGroup?.load)

        vm.inputDigit('1')
        vm.inputDigit('0')
        val addedGroup = vm.uiState.value.activeGroup!!
        assertEquals("自重+10kg / 10次 3组", DiaryMarkdownFormatter.formatSetGroupCapsule(addedGroup))

        // Add second group and remove first
        vm.addSetGroup()
        assertEquals(2, vm.uiState.value.activeExercise?.groups?.size)
        val entryId = vm.uiState.value.activeEditor!!.exerciseId
        vm.removeSetGroup(entryId, 0)
        assertEquals(1, vm.uiState.value.activeExercise?.groups?.size)

        // Delete exercise and undo
        vm.deleteExercise(entryId)
        assertTrue(vm.uiState.value.draft.exercises.isEmpty())
        assertNotNull(vm.uiState.value.pendingDeletion)

        vm.undoDeleteExercise()
        assertEquals(1, vm.uiState.value.draft.exercises.size)
        assertNull(vm.uiState.value.pendingDeletion)

        // Write note and dismiss keyboard
        vm.updateNote("今天推得很稳")
        vm.dismissKeyboard()
        assertFalse(vm.uiState.value.isKeyboardVisible)

        val vault = vaults.requireCurrentVault()
        waitUntil {
            val raw = runBlocking { diaryFiles.readRaw(vault, today) }.orEmpty()
            raw.contains("今天推得很稳") && raw.contains("自重+10kg")
        }

        // Fresh ViewModel hydrates from disk
        val reloaded = TodayViewModel(vaults, diaryFiles, exerciseCatalog)
        waitUntil { !reloaded.uiState.value.isLoading && reloaded.uiState.value.draft.exercises.isNotEmpty() }
        assertEquals(TrainingFocus.CHEST_TRICEPS, reloaded.uiState.value.draft.focus)
        assertEquals("今天推得很稳", reloaded.uiState.value.draft.note)
        assertEquals(1, reloaded.uiState.value.draft.exercises.size)
    }

    @Test
    fun restDay_switchFlow_requiresConfirmationWhenExercisesExistAndClearsOnConfirm() = runBlocking {
        val today = DiaryDate(LocalDate.now().toString())
        val vault = vaults.requireCurrentVault()
        val vm = TodayViewModel(vaults, diaryFiles, exerciseCatalog)
        waitUntil { !vm.uiState.value.isLoading && vm.uiState.value.templates.isNotEmpty() }

        vm.setRestDay()
        assertTrue(vm.uiState.value.draft.isRestDay)
        assertFalse(vm.uiState.value.isKeyboardVisible)

        vm.switchFromRestToTraining()
        assertTrue(vm.uiState.value.draft.isRestDay)
        assertEquals(TodayOverlay.FocusPicker, vm.uiState.value.overlay)

        vm.applyFocus(TrainingFocus.CHEST_TRICEPS, importExercises = true)
        assertTrue(vm.uiState.value.draft.exercises.isNotEmpty())
        val countBefore = vm.uiState.value.draft.exercises.size

        vm.setRestDay()
        assertEquals(TodayOverlay.ConfirmSwitchToRestDay(countBefore), vm.uiState.value.overlay)
        assertFalse(vm.uiState.value.draft.isRestDay)
        assertEquals(countBefore, vm.uiState.value.draft.exercises.size)

        vm.closeOverlay()
        assertEquals(TodayOverlay.None, vm.uiState.value.overlay)
        assertEquals(countBefore, vm.uiState.value.draft.exercises.size)

        vm.setRestDay()
        vm.onAction(TodayAction.ConfirmOverlayAction)
        assertEquals(TodayOverlay.None, vm.uiState.value.overlay)
        assertTrue(vm.uiState.value.draft.isRestDay)
        assertTrue(vm.uiState.value.draft.exercises.isEmpty())
        waitUntil {
            val raw = runBlocking { diaryFiles.readRaw(vault, today) }.orEmpty()
            raw.contains("休息与恢复") && !raw.contains("fitlog:workout:start")
        }
    }

    @Test
    fun stateMachines_addExerciseWithoutFocusOpensPicker_andBackspaceClampsRepsSets() = runBlocking {
        val vm = TodayViewModel(vaults, diaryFiles, exerciseCatalog)
        waitUntil { !vm.uiState.value.isLoading && vm.uiState.value.templates.isNotEmpty() }

        vm.addExercise()
        assertEquals(TodayOverlay.FocusPicker, vm.uiState.value.overlay)
        assertTrue(vm.uiState.value.draft.exercises.isEmpty())

        vm.selectFocusPreset(TrainingFocusPreset.CHEST_TRICEPS)
        vm.addExercise()
        assertTrue(vm.uiState.value.quickEditor is QuickEditorState.Active)
        assertTrue(vm.uiState.value.isKeyboardVisible)

        vm.focusField(EntryField.SETS)
        vm.backspace()
        assertEquals("1", vm.uiState.value.activeEditor?.input?.text)
        assertEquals(1, vm.uiState.value.activeGroup?.sets)

        vm.openFocusPicker()
        assertEquals(TodayOverlay.FocusPicker, vm.uiState.value.overlay)
        assertEquals(QuickEditorState.Hidden, vm.uiState.value.quickEditor)
    }

    @Test
    fun completeEditing_dismissesQuickEditorAndFlushesPendingSave() = runBlocking {
        val today = DiaryDate(LocalDate.now().toString())
        val vault = vaults.requireCurrentVault()
        val vm = TodayViewModel(vaults, diaryFiles, exerciseCatalog)
        waitUntil { !vm.uiState.value.isLoading && vm.uiState.value.templates.isNotEmpty() }

        vm.selectFocusPreset(TrainingFocusPreset.CHEST_TRICEPS)
        vm.onAction(TodayAction.AddExercise)
        assertTrue(vm.uiState.value.quickEditor is QuickEditorState.Active)
        assertTrue(vm.uiState.value.isKeyboardVisible)

        vm.onAction(TodayAction.UpdateNote("训练完成，立即落盘"))
        vm.onAction(TodayAction.CompleteEditing)

        assertEquals(QuickEditorState.Hidden, vm.uiState.value.quickEditor)
        assertFalse(vm.uiState.value.isKeyboardVisible)

        waitUntil {
            val raw = runBlocking { diaryFiles.readRaw(vault, today) }.orEmpty()
            raw.contains("训练完成，立即落盘")
        }
        val persisted = diaryFiles.readRaw(vault, today).orEmpty()
        assertTrue(persisted.contains("训练完成，立即落盘"))
    }

    @Test
    fun selectExercise_tappingActiveRowDismissesKeyboard_andTappingOtherRowSwitches() = runBlocking {
        val vm = TodayViewModel(vaults, diaryFiles, exerciseCatalog)
        waitUntil { !vm.uiState.value.isLoading && vm.uiState.value.templates.isNotEmpty() }

        vm.selectFocusPreset(TrainingFocusPreset.CHEST_TRICEPS)
        vm.addExercise()
        val firstId = vm.uiState.value.draft.exercises.first().localId
        vm.addExercise()
        val secondId = vm.uiState.value.draft.exercises.last().localId
        assertEquals(secondId, vm.uiState.value.activeEditor?.exerciseId)
        assertTrue(vm.uiState.value.isKeyboardVisible)

        // Tapping the already-active exercise row dismisses QuickKeyboard
        vm.selectExercise(secondId)
        assertEquals(QuickEditorState.Hidden, vm.uiState.value.quickEditor)
        assertFalse(vm.uiState.value.isKeyboardVisible)

        // Tapping another exercise row opens QuickKeyboard for that row
        vm.selectExercise(firstId)
        assertEquals(firstId, vm.uiState.value.activeEditor?.exerciseId)
        assertTrue(vm.uiState.value.isKeyboardVisible)

        // Tapping a different row while QuickKeyboard is open switches active exercise and stays open
        vm.selectExercise(secondId)
        assertEquals(secondId, vm.uiState.value.activeEditor?.exerciseId)
        assertTrue(vm.uiState.value.isKeyboardVisible)
    }

    @Test
    fun selectExercise_groupCapsuleSwitchesGroups_andRetappingActiveGroupDismissesKeyboard() = runBlocking {
        val vm = TodayViewModel(vaults, diaryFiles, exerciseCatalog)
        waitUntil { !vm.uiState.value.isLoading && vm.uiState.value.templates.isNotEmpty() }

        vm.selectFocusPreset(TrainingFocusPreset.CHEST_TRICEPS)
        vm.addExercise()
        vm.addSetGroup()
        vm.stepActiveField(1)
        val entryId = vm.uiState.value.activeEditor!!.exerciseId
        assertEquals(2, vm.uiState.value.activeExercise?.groups?.size)
        assertEquals(1, vm.uiState.value.activeEditor?.groupIndex)
        assertTrue(vm.uiState.value.isKeyboardVisible)

        // Tapping a different group capsule switches groupIndex and keeps QuickKeyboard open
        vm.selectExercise(entryId, 0)
        assertEquals(entryId, vm.uiState.value.activeEditor?.exerciseId)
        assertEquals(0, vm.uiState.value.activeEditor?.groupIndex)
        assertTrue(vm.uiState.value.isKeyboardVisible)

        // Tapping the already-active group capsule dismisses QuickKeyboard
        vm.selectExercise(entryId, 0)
        assertEquals(QuickEditorState.Hidden, vm.uiState.value.quickEditor)
        assertFalse(vm.uiState.value.isKeyboardVisible)

        // Re-selecting a group capsule while hidden opens QuickKeyboard at that group
        vm.selectExercise(entryId, 1)
        assertEquals(entryId, vm.uiState.value.activeEditor?.exerciseId)
        assertEquals(1, vm.uiState.value.activeEditor?.groupIndex)
        assertTrue(vm.uiState.value.isKeyboardVisible)

        // Tapping the active group capsule (index 1) again dismisses QuickKeyboard
        vm.selectExercise(entryId, 1)
        assertEquals(QuickEditorState.Hidden, vm.uiState.value.quickEditor)
        assertFalse(vm.uiState.value.isKeyboardVisible)
    }

    @Test
    fun autoMerge_sameLoadSameReps_mergesOnDismissAndSwitch_whileDifferentLoadsStaySeparate() = runBlocking {
        val vm = TodayViewModel(vaults, diaryFiles, exerciseCatalog)
        waitUntil { !vm.uiState.value.isLoading && vm.uiState.value.templates.isNotEmpty() }

        vm.selectFocusPreset(TrainingFocusPreset.CHEST_TRICEPS)
        vm.addExercise()
        val entryId = vm.uiState.value.activeEditor!!.exerciseId
        val initialSets = vm.uiState.value.activeGroup!!.sets

        // Adding a new group copies the same load and reps; it stays editable until leaving the group.
        vm.addSetGroup()
        assertEquals(2, vm.uiState.value.activeExercise?.groups?.size)

        // Dismissing keyboard auto-merges the two identical load+reps groups into one.
        vm.dismissKeyboard()
        val mergedGroups = vm.uiState.value.draft.exercises.single().groups
        assertEquals(1, mergedGroups.size)
        assertEquals(initialSets + 1, mergedGroups.single().sets)

        // Adding another group with a different weight keeps both groups separate.
        vm.selectExercise(entryId)
        vm.addSetGroup()
        vm.stepActiveField(1)
        vm.dismissKeyboard()
        val twoWeightGroups = vm.uiState.value.draft.exercises.single().groups
        assertEquals(2, twoWeightGroups.size)

        // Editing the second group back to the same load and switching to group 0 merges them.
        vm.selectExercise(entryId, 1)
        vm.stepActiveField(-1)
        vm.selectExercise(entryId, 0)
        val mergedOnSwitch = vm.uiState.value.draft.exercises.single().groups
        assertEquals(1, mergedOnSwitch.size)
        assertEquals(initialSets + 2, mergedOnSwitch.single().sets)
        assertEquals(0, vm.uiState.value.activeEditor?.groupIndex)
    }

    @Test
    fun aggregateDisplayCapsules_groupsSameLoadAndKeepsDifferentLoadsSeparate() {
        val load20 = Load.Weighted(20.0, basis = WeightBasis.PER_SIDE)
        val load22 = Load.Weighted(22.5, basis = WeightBasis.PER_SIDE)
        val load25 = Load.Weighted(25.0, basis = WeightBasis.PER_SIDE)

        val capsules = com.example.fitlog.core.ui.format.aggregateDisplayCapsules(
            listOf(
                com.example.fitlog.core.model.SetGroup(load = load22, sets = 2, reps = com.example.fitlog.core.model.RepsSpec.Uniform(8)),
                com.example.fitlog.core.model.SetGroup(load = load22, sets = 1, reps = com.example.fitlog.core.model.RepsSpec.Uniform(8)),
                com.example.fitlog.core.model.SetGroup(load = load22, sets = 2, reps = com.example.fitlog.core.model.RepsSpec.Uniform(7)),
                com.example.fitlog.core.model.SetGroup(load = load20, sets = 2, reps = com.example.fitlog.core.model.RepsSpec.Uniform(10)),
                com.example.fitlog.core.model.SetGroup(load = load25, sets = 1, reps = com.example.fitlog.core.model.RepsSpec.Uniform(6)),
            ),
        )

        assertEquals(3, capsules.size)
        // First capsule merges 2x8 + 1x8 into 3x8 and keeps 2x7 in the same load display capsule.
        assertEquals(2, capsules[0].size)
        assertEquals(3, capsules[0][0].sets)
        assertEquals(com.example.fitlog.core.model.RepsSpec.Uniform(8), capsules[0][0].reps)
        assertEquals(2, capsules[0][1].sets)
        assertEquals(com.example.fitlog.core.model.RepsSpec.Uniform(7), capsules[0][1].reps)
        // Different loads remain distinct capsules (giving +2 overflow badge).
        assertEquals(load20, capsules[1].single().load)
        assertEquals(load25, capsules[2].single().load)
    }

    @Test
    fun addExercise_selectsNewlyAppendedLastExerciseAndOpensKeyboard() = runBlocking {
        val vm = TodayViewModel(vaults, diaryFiles, exerciseCatalog)
        waitUntil { !vm.uiState.value.isLoading && vm.uiState.value.templates.isNotEmpty() }

        vm.selectFocusPreset(TrainingFocusPreset.CHEST_TRICEPS)
        vm.addExercise()
        val first = vm.uiState.value.draft.exercises.single()
        assertEquals(first.localId, vm.uiState.value.activeEditor?.exerciseId)
        assertEquals(0, vm.uiState.value.activeEditor?.groupIndex)
        assertTrue(vm.uiState.value.isKeyboardVisible)

        vm.dismissKeyboard()
        assertFalse(vm.uiState.value.isKeyboardVisible)

        vm.addExercise()
        val exercises = vm.uiState.value.draft.exercises
        assertEquals(2, exercises.size)
        val appended = exercises.last()
        assertTrue(appended.localId != first.localId)
        assertEquals(appended.localId, vm.uiState.value.activeEditor?.exerciseId)
        assertEquals(0, vm.uiState.value.activeEditor?.groupIndex)
        assertTrue(vm.uiState.value.isKeyboardVisible)
    }

    @Test
    fun replaceActiveExercise_clearsStaleSourceNameAlias_andSyncsDefaultBasis() = runBlocking {
        val today = DiaryDate(LocalDate.now().toString())
        val vault = vaults.requireCurrentVault()
        val initialMarkdown = """
            ---
            tags:
              - 胸肌与三头
            ---

            <!-- fitlog:workout:start -->
            - **平板哑铃卧推**：22.5kg 4×8
            - **平板哑铃卧推**：20kg 3×10
            <!-- fitlog:workout:end -->
        """.trimIndent() + "\n"
        diaryFiles.writeAtomic(vault, today, initialMarkdown)

        val vm = TodayViewModel(vaults, diaryFiles, exerciseCatalog)
        waitUntil { !vm.uiState.value.isLoading && vm.uiState.value.draft.exercises.size == 2 }

        val firstEntry = vm.uiState.value.draft.exercises[0]
        val secondEntry = vm.uiState.value.draft.exercises[1]
        assertEquals("平板哑铃卧推", firstEntry.sourceName)
        assertEquals("平板哑铃卧推", secondEntry.sourceName)

        val benchPressDef = vm.uiState.value.catalog.first { it.canonicalName == "杠铃卧推" }
        vm.selectExercise(firstEntry.localId)
        vm.replaceActiveExercise(benchPressDef)
        assertNull(vm.uiState.value.draft.exercises[0].sourceName)
        assertEquals("杠铃卧推", vm.uiState.value.draft.exercises[0].displayName)

        val dipsDef = vm.uiState.value.catalog.first { it.canonicalName == "双杠臂屈伸" }
        vm.selectExercise(secondEntry.localId)
        vm.replaceActiveExercise(dipsDef)
        assertNull(vm.uiState.value.draft.exercises[1].sourceName)
        assertEquals(WeightMode.BODYWEIGHT, vm.uiState.value.activeLoadMode)

        waitUntil {
            val raw = runBlocking { diaryFiles.readRaw(vault, today) }.orEmpty()
            raw.contains("- **杠铃卧推**：22.5kg 4×8") && raw.contains("- **双杠臂屈伸**：")
        }
        val finalRaw = diaryFiles.readRaw(vault, today).orEmpty()
        assertTrue(finalRaw.contains("- **杠铃卧推**：22.5kg 4×8"))
        assertFalse(finalRaw.contains("平板哑铃卧推"))
    }

    @Test
    fun diaryObserverJob_realignsExerciseSourceLineIndexAfterExternalLinesInserted() = runBlocking {
        val today = DiaryDate(LocalDate.now().toString())
        val vault = vaults.requireCurrentVault()
        val initialLegacy = """
            - **杠铃卧推**：60kg 3×8
            - **哑铃上斜卧推**：20kg 4×8
        """.trimIndent() + "\n"
        diaryFiles.writeAtomic(vault, today, initialLegacy)

        val vm = TodayViewModel(vaults, diaryFiles, exerciseCatalog)
        waitUntil { !vm.uiState.value.isLoading && vm.uiState.value.draft.exercises.size == 2 }
        assertEquals(0, vm.uiState.value.draft.exercises[0].sourceLineIndex)
        assertEquals(1, vm.uiState.value.draft.exercises[1].sourceLineIndex)

        // Simulate external edit inserting 1 line above exercises (which would shift line 0 -> 1, line 1 -> 2)
        val externallyEdited = """
            # 外部插入的标题
            - **杠铃卧推**：60kg 3×8
            - **哑铃上斜卧推**：20kg 4×8
        """.trimIndent() + "\n"
        diaryFiles.writeAtomic(vault, today, externallyEdited)

        waitUntil {
            vm.uiState.value.draft.sourceMarkdown?.contains("# 外部插入的标题") == true &&
                vm.uiState.value.draft.exercises[0].sourceLineIndex == 1 &&
                vm.uiState.value.draft.exercises[1].sourceLineIndex == 2
        }
        assertEquals(1, vm.uiState.value.draft.exercises[0].sourceLineIndex)
        assertEquals(2, vm.uiState.value.draft.exercises[1].sourceLineIndex)

        // Now modify the first exercise in UI and verify legacy in-place save preserves order without swapping/corrupting
        val firstId = vm.uiState.value.draft.exercises[0].localId
        vm.selectExercise(firstId)
        vm.stepActiveField(1)

        waitUntil {
            val raw = runBlocking { diaryFiles.readRaw(vault, today) }.orEmpty()
            raw.contains("# 外部插入的标题") && raw.contains("- **杠铃卧推**：62.5kg 3×8")
        }
        val finalRaw = diaryFiles.readRaw(vault, today).orEmpty()
        val titleIdx = finalRaw.indexOf("# 外部插入的标题")
        val benchIdx = finalRaw.indexOf("- **杠铃卧推**：62.5kg 3×8")
        val inclineIdx = finalRaw.indexOf("- **哑铃上斜卧推**：单边 20kg 4×8")
        assertTrue("External heading must remain at top", titleIdx >= 0)
        assertTrue("Modified bench press must remain first exercise", benchIdx > titleIdx)
        assertTrue("Second exercise must remain in place after bench press", inclineIdx > benchIdx)
        assertFalse("Old bench press weight must be replaced", finalRaw.contains("60kg 3×8"))
    }

    @Test
    fun applyFocusWithImport_confirmsBeforeReplacingExisting_andSuggestedUsesAllTemplateExercises() = runBlocking {
        val vm = TodayViewModel(vaults, diaryFiles, exerciseCatalog)
        waitUntil { !vm.uiState.value.isLoading && vm.uiState.value.templates.isNotEmpty() }

        vm.openFocusPicker()
        assertEquals(TodayOverlay.FocusPicker, vm.uiState.value.overlay)

        vm.onAction(TodayAction.ApplyFocusWithImport(TrainingFocus.CHEST_TRICEPS))
        assertEquals(TodayOverlay.None, vm.uiState.value.overlay)
        assertEquals(TrainingFocus.CHEST_TRICEPS, vm.uiState.value.draft.focus)
        val expectedChestCount = vm.uiState.value.exercisesForFocus(TrainingFocus.CHEST_TRICEPS).size
        assertEquals(6, expectedChestCount)
        assertEquals(expectedChestCount, vm.uiState.value.draft.exercises.size)
        assertEquals(expectedChestCount, vm.uiState.value.suggestedExercises.size)

        val chestExercises = vm.uiState.value.draft.exercises
        val expectedBackCount = vm.uiState.value.exercisesForFocus(TrainingFocus.BACK_BICEPS).size
        vm.openFocusPicker()
        vm.onAction(TodayAction.ApplyFocusWithImport(TrainingFocus.BACK_BICEPS))
        assertEquals(
            TodayOverlay.ConfirmReplaceExercises(
                targetFocus = TrainingFocus.BACK_BICEPS,
                currentCount = expectedChestCount,
                importCount = expectedBackCount,
            ),
            vm.uiState.value.overlay,
        )
        assertEquals(TrainingFocus.CHEST_TRICEPS, vm.uiState.value.draft.focus)
        assertEquals(chestExercises, vm.uiState.value.draft.exercises)

        vm.onAction(TodayAction.ConfirmOverlayAction)
        assertEquals(TodayOverlay.None, vm.uiState.value.overlay)
        assertEquals(TrainingFocus.BACK_BICEPS, vm.uiState.value.draft.focus)
        assertEquals(expectedBackCount, vm.uiState.value.draft.exercises.size)

        val backExercises = vm.uiState.value.draft.exercises
        vm.openFocusPicker()
        vm.onAction(TodayAction.ApplyFocusOnly(TrainingFocus.SHOULDERS))
        assertEquals(TodayOverlay.None, vm.uiState.value.overlay)
        assertEquals(TrainingFocus.SHOULDERS, vm.uiState.value.draft.focus)
        assertEquals(backExercises, vm.uiState.value.draft.exercises)
    }

    @Test
    fun deleteLastExercise_preservesFocusAndRestoresOnUndo() = runBlocking {
        val vm = TodayViewModel(vaults, diaryFiles, exerciseCatalog)
        waitUntil { !vm.uiState.value.isLoading && vm.uiState.value.templates.isNotEmpty() }

        vm.selectFocusPreset(TrainingFocusPreset.CHEST_TRICEPS)
        vm.addExercise()
        vm.addExercise()
        assertEquals(2, vm.uiState.value.draft.exercises.size)
        assertEquals(TrainingFocus.CHEST_TRICEPS, vm.uiState.value.draft.focus)

        val firstId = vm.uiState.value.draft.exercises.first().localId
        val lastId = vm.uiState.value.draft.exercises.last().localId

        vm.deleteExercise(firstId)
        assertEquals(1, vm.uiState.value.draft.exercises.size)
        assertEquals(TrainingFocus.CHEST_TRICEPS, vm.uiState.value.draft.focus)

        vm.deleteExercise(lastId)
        assertTrue(vm.uiState.value.draft.exercises.isEmpty())
        assertEquals(TrainingFocus.CHEST_TRICEPS, vm.uiState.value.draft.focus)
        assertEquals(DayBodyMode.EmptyWorkout, vm.uiState.value.dayBodyMode)

        vm.undoDeleteExercise()
        assertEquals(1, vm.uiState.value.draft.exercises.size)
        assertEquals(TrainingFocus.CHEST_TRICEPS, vm.uiState.value.draft.focus)
        assertEquals(DayBodyMode.Exercises, vm.uiState.value.dayBodyMode)
    }

    @Test
    fun requestDeleteTodayRecord_confirmsAndClearsDraftAndDiskFile() = runBlocking {
        val vault = vaults.requireCurrentVault()
        val vm = TodayViewModel(vaults, diaryFiles, exerciseCatalog)
        waitUntil { !vm.uiState.value.isLoading && vm.uiState.value.templates.isNotEmpty() }

        vm.onAction(TodayAction.RequestDeleteTodayRecord)
        assertEquals(TodayOverlay.None, vm.uiState.value.overlay)

        vm.onAction(TodayAction.ApplyFocusWithImport(TrainingFocus.CHEST_TRICEPS))
        vm.onAction(TodayAction.UpdateNote("今天状态不错"))
        vm.onAction(TodayAction.NoteFocusLost)
        val today = vm.uiState.value.draft.date
        waitUntil { runBlocking { diaryFiles.readRaw(vault, today) != null } }

        vm.onAction(TodayAction.RequestDeleteTodayRecord)
        assertEquals(
            TodayOverlay.ConfirmDeleteTodayRecord(
                exerciseCount = vm.uiState.value.draft.exercises.size,
                hasNote = true,
            ),
            vm.uiState.value.overlay,
        )

        vm.onAction(TodayAction.ConfirmOverlayAction)
        assertEquals(TodayOverlay.None, vm.uiState.value.overlay)
        assertEquals(null, vm.uiState.value.draft.focus)
        assertTrue(vm.uiState.value.draft.exercises.isEmpty())
        assertEquals("", vm.uiState.value.draft.note)
        assertEquals(DayBodyMode.PickFocus, vm.uiState.value.dayBodyMode)
        waitUntil { runBlocking { diaryFiles.readRaw(vault, today) == null } }
    }

    @Test
    fun firstLoad_populatesCatalogTemplatesAndDraftAtomicallyBeforeClearingIsLoading() = runBlocking {
        val today = DiaryDate(LocalDate.now().toString())
        val vault = vaults.requireCurrentVault()
        val initialMarkdown = """
            ---
            tags:
              - 胸肌与三头
            ---

            <!-- fitlog:workout:start -->
            - **杠铃卧推**：80kg 4×8
            <!-- fitlog:workout:end -->

            - 状态不错
        """.trimIndent() + "\n"
        diaryFiles.writeAtomic(vault, today, initialMarkdown)

        val observed = CopyOnWriteArrayList<TodayUiState>()
        val vm = TodayViewModel(vaults, diaryFiles, exerciseCatalog, TrainingTemplateStore())
        val collector = launch(Dispatchers.Unconfined) {
            vm.uiState.collect { observed.add(it) }
        }
        try {
            waitUntil { !vm.uiState.value.isLoading }

            assertTrue(observed.any { it.isLoading })
            val firstLoaded = observed.firstOrNull { !it.isLoading }
            assertNotNull(firstLoaded)
            assertTrue(firstLoaded!!.catalog.isNotEmpty())
            assertTrue(firstLoaded.templates.isNotEmpty())
            assertEquals(TrainingFocus.CHEST_TRICEPS, firstLoaded.draft.focus)
            assertEquals(1, firstLoaded.draft.exercises.size)
            assertEquals("状态不错", firstLoaded.draft.note)
            assertTrue(observed.none { !it.isLoading && (it.catalog.isEmpty() || it.templates.isEmpty()) })
        } finally {
            collector.cancel()
        }
    }

    @Test
    fun refreshFromDiskIfChanged_updatesOnExternalEdit_noOpsWhenUnchanged_andClearsOnExternalDelete() = runBlocking {
        val today = DiaryDate(LocalDate.now().toString())
        val vault = vaults.requireCurrentVault()
        val diaryFile = File(vault.rootPath, "${today.iso}.md")
        val initialMarkdown = """
            ---
            tags:
              - 胸肌与三头
            ---

            <!-- fitlog:workout:start -->
            - **杠铃卧推**：60kg 3×8
            <!-- fitlog:workout:end -->

            - 初始备注
        """.trimIndent() + "\n"
        diaryFile.writeText(initialMarkdown, Charsets.UTF_8)

        val vm = TodayViewModel(vaults, diaryFiles, exerciseCatalog, TrainingTemplateStore())
        waitUntil { !vm.uiState.value.isLoading && vm.uiState.value.draft.exercises.size == 1 }

        val originalDraft = vm.uiState.value.draft
        val originalLocalId = originalDraft.exercises.single().localId

        vm.refreshFromDiskIfChanged()
        delay(100.milliseconds)
        ShadowLooper.idleMainLooper()
        assertEquals(originalDraft, vm.uiState.value.draft)
        assertEquals(originalLocalId, vm.uiState.value.draft.exercises.single().localId)

        val updatedMarkdown = """
            ---
            tags:
              - 背部与二头
            ---

            <!-- fitlog:workout:start -->
            - **高位下拉**：55kg 4×10
            - **器械划船**：45kg 3×12
            <!-- fitlog:workout:end -->

            - 外部同步更新
        """.trimIndent() + "\n"
        diaryFile.writeText(updatedMarkdown, Charsets.UTF_8)

        vm.refreshFromDiskIfChanged()
        waitUntil {
            vm.uiState.value.draft.focus == TrainingFocus.BACK_BICEPS &&
                vm.uiState.value.draft.exercises.size == 2 &&
                vm.uiState.value.draft.note == "外部同步更新"
        }
        assertEquals(TrainingFocus.BACK_BICEPS, vm.uiState.value.draft.focus)
        assertEquals(2, vm.uiState.value.draft.exercises.size)
        assertEquals("外部同步更新", vm.uiState.value.draft.note)

        vm.selectExercise(vm.uiState.value.draft.exercises.first().localId)
        assertTrue(vm.uiState.value.isKeyboardVisible)

        assertTrue(diaryFile.delete())
        vm.refreshFromDiskIfChanged()
        waitUntil {
            vm.uiState.value.draft.exercises.isEmpty() &&
                vm.uiState.value.draft.focus == null &&
                vm.uiState.value.draft.note.isEmpty()
        }
        assertNull(vm.uiState.value.draft.focus)
        assertTrue(vm.uiState.value.draft.exercises.isEmpty())
        assertEquals("", vm.uiState.value.draft.note)
        assertEquals(QuickEditorState.Hidden, vm.uiState.value.quickEditor)
    }

    @Test
    fun addExercise_onEmptyTemplate_emitsOpenTemplateEditNavEvent() = runBlocking {
        val vault = vaults.requireCurrentVault()
        val templateStore = TrainingTemplateStore()
        val catalog = exerciseCatalog.ensureInitialized(vault)
        val (emptyTemplate, _) = templateStore.createTemplate(vault, "空模板", catalog)

        val vm = TodayViewModel(vaults, diaryFiles, exerciseCatalog, templateStore)
        waitUntil { !vm.uiState.value.isLoading && vm.uiState.value.templates.any { it.id == emptyTemplate.id } }

        vm.selectCustomFocus("空模板")
        assertEquals(emptyTemplate.id, vm.uiState.value.activeTemplate?.id)
        assertTrue(vm.uiState.value.suggestedExercises.isEmpty())

        vm.onAction(TodayAction.AddExercise)
        val event = withTimeout(2_000L) { vm.navEvents.first() }
        assertEquals(TodayNavEvent.OpenTemplateEdit(emptyTemplate.id), event)
        assertTrue(vm.uiState.value.draft.exercises.isEmpty())
        assertEquals(QuickEditorState.Hidden, vm.uiState.value.quickEditor)
    }

    @Test
    fun openCurrentTemplateEdit_closesEditorAndOverlay_andEmitsExpectedNavEvent() = runBlocking {
        val templateStore = TrainingTemplateStore()
        val vm = TodayViewModel(vaults, diaryFiles, exerciseCatalog, templateStore)
        waitUntil { !vm.uiState.value.isLoading && vm.uiState.value.templates.isNotEmpty() }

        vm.selectFocusPreset(TrainingFocusPreset.CHEST_TRICEPS)
        vm.addExercise()
        assertTrue(vm.uiState.value.isKeyboardVisible)
        val expectedTemplateId = vm.uiState.value.activeTemplate!!.id

        vm.onAction(TodayAction.OpenCurrentTemplateEdit)
        assertEquals(QuickEditorState.Hidden, vm.uiState.value.quickEditor)
        assertEquals(TodayOverlay.None, vm.uiState.value.overlay)
        val editEvent = withTimeout(2_000L) { vm.navEvents.first() }
        assertEquals(TodayNavEvent.OpenTemplateEdit(expectedTemplateId), editEvent)

        vm.selectCustomFocus("未建模板部位")
        assertNull(vm.uiState.value.activeTemplate)
        vm.openFocusPicker()
        assertEquals(TodayOverlay.FocusPicker, vm.uiState.value.overlay)

        vm.onAction(TodayAction.OpenCurrentTemplateEdit)
        assertEquals(QuickEditorState.Hidden, vm.uiState.value.quickEditor)
        assertEquals(TodayOverlay.None, vm.uiState.value.overlay)
        val managementEvent = withTimeout(2_000L) { vm.navEvents.first() }
        assertEquals(TodayNavEvent.OpenTemplateManagement, managementEvent)
    }

    @Test
    fun activeTemplateAndExercisesForFocus_matchViaAliasesAndNormalizedLookupKey() = runBlocking {
        val vault = vaults.requireCurrentVault()
        val templateStore = TrainingTemplateStore()
        val catalog = exerciseCatalog.ensureInitialized(vault)
        val templates = templateStore.ensureInitialized(vault, catalog)
        val chestTemplate = templates.first()
        val originalName = chestTemplate.name
        templateStore.renameTemplate(vault, chestTemplate.id, "推力日 (胸)", catalog)

        val vm = TodayViewModel(vaults, diaryFiles, exerciseCatalog, templateStore)
        waitUntil {
            !vm.uiState.value.isLoading &&
                vm.uiState.value.templates.any { it.id == chestTemplate.id && it.name == "推力日 (胸)" }
        }

        vm.selectCustomFocus(originalName)
        assertEquals(chestTemplate.id, vm.uiState.value.activeTemplate?.id)
        assertEquals(
            chestTemplate.exerciseIds,
            vm.uiState.value.exercisesForFocus(TrainingFocus.Custom(originalName)).map { it.id },
        )

        val variantFocus = TrainingFocus.Custom("  推力日   （胸） ")
        vm.selectCustomFocus(variantFocus.tag)
        assertEquals(chestTemplate.id, vm.uiState.value.activeTemplate?.id)
        assertEquals(
            chestTemplate.exerciseIds,
            vm.uiState.value.exercisesForFocus(variantFocus).map { it.id },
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
