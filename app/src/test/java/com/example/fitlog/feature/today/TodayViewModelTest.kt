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
import com.example.fitlog.core.vault.DiaryFileStore
import com.example.fitlog.core.vault.ExerciseCatalogStore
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

        assertEquals(DayBodyMode.EmptyWorkout, vm.uiState.value.dayBodyMode)

        vm.selectFocusPreset(TrainingFocusPreset.CHEST_TRICEPS)
        assertEquals(TrainingFocus.CHEST_TRICEPS, vm.uiState.value.draft.focus)

        vm.addExercise()
        assertEquals(1, vm.uiState.value.draft.exercises.size)
        assertTrue(vm.uiState.value.isKeyboardVisible)

        // Switch to bodyweight + add extra weight 10kg
        vm.setActiveLoadMode(LoadMode.BODYWEIGHT)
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

        // Toggle mood and write note
        vm.toggleMood("状态很好")
        vm.updateNote("今天推得很稳")
        vm.dismissKeyboard()
        assertFalse(vm.uiState.value.isKeyboardVisible)

        val vault = vaults.requireCurrentVault()
        waitUntil {
            val raw = runBlocking { diaryFiles.readRaw(vault, today) }.orEmpty()
            raw.contains("mood: 状态很好") && raw.contains("今天推得很稳") && raw.contains("自重+10kg")
        }

        // Fresh ViewModel hydrates from disk
        val reloaded = TodayViewModel(vaults, diaryFiles, exerciseCatalog)
        waitUntil { !reloaded.uiState.value.isLoading && reloaded.uiState.value.draft.exercises.isNotEmpty() }
        assertEquals(TrainingFocus.CHEST_TRICEPS, reloaded.uiState.value.draft.focus)
        assertEquals("状态很好", reloaded.uiState.value.draft.mood)
        assertEquals("今天推得很稳", reloaded.uiState.value.draft.note)
        assertEquals(1, reloaded.uiState.value.draft.exercises.size)
    }

    @Test
    fun restDay_customExercise_andMoodPreferences() = runBlocking {
        val vm = TodayViewModel(vaults, diaryFiles, exerciseCatalog)
        waitUntil { !vm.uiState.value.isLoading && vm.uiState.value.catalog.isNotEmpty() }

        vm.setRestDay()
        assertTrue(vm.uiState.value.draft.isRestDay)
        assertFalse(vm.uiState.value.isKeyboardVisible)

        vm.switchFromRestToTraining()
        assertFalse(vm.uiState.value.draft.isRestDay)
        assertEquals(TodayOverlay.FocusPicker, vm.uiState.value.overlay)

        vm.selectCustomFocus("核心冲刺")
        assertEquals(TrainingFocus.Custom("核心冲刺"), vm.uiState.value.draft.focus)
        assertEquals(TodayOverlay.None, vm.uiState.value.overlay)

        vm.createCustomExercise("悬垂举腿", WeightBasis.BODYWEIGHT)
        waitUntil { vm.uiState.value.catalog.any { it.canonicalName == "悬垂举腿" } }
        val customDef = vm.uiState.value.catalog.first { it.canonicalName == "悬垂举腿" }
        assertEquals(WeightBasis.BODYWEIGHT, customDef.defaultBasis)

        vm.setMoodBarEnabled(false)
        assertFalse(vm.uiState.value.isMoodBarEnabled)
        vm.saveCustomMoodLabels(listOf("极佳", "正常", "累了"))
        assertEquals(listOf("极佳", "正常", "累了"), vm.uiState.value.persistentMoodLabels)

        vm.saveCustomMoodLabels(listOf("  超开心\n的一天  ", "12345678901234567890", "累"))
        assertEquals(
            listOf("超开心 的一天", "1234567890123456", "累"),
            vm.uiState.value.persistentMoodLabels,
        )
    }

    @Test
    fun stateMachines_overlayMutualExclusion_andBackspaceClampsRepsSets() = runBlocking {
        val vm = TodayViewModel(vaults, diaryFiles, exerciseCatalog)
        waitUntil { !vm.uiState.value.isLoading && vm.uiState.value.catalog.isNotEmpty() }

        vm.addExercise()
        assertTrue(vm.uiState.value.quickEditor is QuickEditorState.Active)
        assertTrue(vm.uiState.value.isKeyboardVisible)

        // Backspace on single-digit SETS keeps buffer in sync with persisted model (1)
        vm.focusField(EntryField.SETS)
        vm.backspace()
        assertEquals("1", vm.uiState.value.activeEditor?.input?.text)
        assertEquals(1, vm.uiState.value.activeGroup?.sets)

        // Opening CustomExercise hides QuickKeyboard while keeping active exercise for replacement
        vm.openCustomExerciseDialog()
        assertEquals(TodayOverlay.CustomExercise, vm.uiState.value.overlay)
        assertFalse(vm.uiState.value.isKeyboardVisible)
        assertNotNull(vm.uiState.value.activeEditor)

        // Closing overlay restores QuickKeyboard
        vm.closeOverlay()
        assertEquals(TodayOverlay.None, vm.uiState.value.overlay)
        assertTrue(vm.uiState.value.isKeyboardVisible)

        // Opening FocusPicker or CustomMood dismisses QuickKeyboard cleanly
        vm.openFocusPicker()
        assertEquals(TodayOverlay.FocusPicker, vm.uiState.value.overlay)
        assertEquals(QuickEditorState.Hidden, vm.uiState.value.quickEditor)

        vm.addExercise()
        vm.openCustomMoodDialog()
        assertEquals(TodayOverlay.CustomMood, vm.uiState.value.overlay)
        assertEquals(QuickEditorState.Hidden, vm.uiState.value.quickEditor)
    }

    @Test
    fun selectExercise_tappingActiveRowDismissesKeyboard_andTappingOtherRowSwitches() = runBlocking {
        val vm = TodayViewModel(vaults, diaryFiles, exerciseCatalog)
        waitUntil { !vm.uiState.value.isLoading && vm.uiState.value.catalog.isNotEmpty() }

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
        waitUntil { !vm.uiState.value.isLoading && vm.uiState.value.catalog.isNotEmpty() }

        vm.addExercise()
        vm.addSetGroup()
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
    fun addExercise_selectsNewlyAppendedLastExerciseAndOpensKeyboard() = runBlocking {
        val vm = TodayViewModel(vaults, diaryFiles, exerciseCatalog)
        waitUntil { !vm.uiState.value.isLoading && vm.uiState.value.catalog.isNotEmpty() }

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
    fun replaceActiveExercise_andCreateCustomExercise_clearStaleSourceNameAlias() = runBlocking {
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

        // 1) Replace first aliased exercise via picker
        val benchPressDef = vm.uiState.value.catalog.first { it.canonicalName == "杠铃卧推" }
        vm.selectExercise(firstEntry.localId)
        vm.replaceActiveExercise(benchPressDef)
        assertNull(vm.uiState.value.draft.exercises[0].sourceName)
        assertEquals("杠铃卧推", vm.uiState.value.draft.exercises[0].displayName)

        waitUntil {
            val raw = runBlocking { diaryFiles.readRaw(vault, today) }.orEmpty()
            raw.contains("- **杠铃卧推**：22.5kg 4×8")
        }

        // 2) Replace second aliased exercise via createCustomExercise
        vm.selectExercise(secondEntry.localId)
        vm.createCustomExercise("自定义推举", WeightBasis.TOTAL)
        waitUntil {
            val second = vm.uiState.value.draft.exercises.getOrNull(1)
            second?.canonicalName == "自定义推举" && second.sourceName == null
        }

        waitUntil {
            val raw = runBlocking { diaryFiles.readRaw(vault, today) }.orEmpty()
            raw.contains("- **自定义推举**：20kg 3×10") && !raw.contains("平板哑铃卧推")
        }
        val finalRaw = diaryFiles.readRaw(vault, today).orEmpty()
        assertTrue(finalRaw.contains("- **杠铃卧推**：22.5kg 4×8"))
        assertTrue(finalRaw.contains("- **自定义推举**：20kg 3×10"))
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
        val inclineIdx = finalRaw.indexOf("- **哑铃上斜卧推**：20kg 4×8")
        assertTrue("External heading must remain at top", titleIdx >= 0)
        assertTrue("Modified bench press must remain first exercise", benchIdx > titleIdx)
        assertTrue("Second exercise must remain in place after bench press", inclineIdx > benchIdx)
        assertFalse("Old bench press weight must be replaced", finalRaw.contains("60kg 3×8"))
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
