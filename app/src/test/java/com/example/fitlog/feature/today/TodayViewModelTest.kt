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

        assertTrue(vm.uiState.value.isEmptyWorkoutDay)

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
        val entryId = vm.uiState.value.activeExerciseId!!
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
        assertTrue(vm.uiState.value.isFocusPickerOpen)

        vm.selectCustomFocus("核心冲刺")
        assertEquals(TrainingFocus.Custom("核心冲刺"), vm.uiState.value.draft.focus)

        vm.createCustomExercise("悬垂举腿", WeightBasis.BODYWEIGHT)
        waitUntil { vm.uiState.value.catalog.any { it.canonicalName == "悬垂举腿" } }
        val customDef = vm.uiState.value.catalog.first { it.canonicalName == "悬垂举腿" }
        assertEquals(WeightBasis.BODYWEIGHT, customDef.defaultBasis)

        vm.setMoodBarEnabled(false)
        assertFalse(vm.uiState.value.isMoodBarEnabled)
        vm.saveCustomMoodLabels(listOf("极佳", "正常", "累了"))
        assertEquals(listOf("极佳", "正常", "累了"), vm.uiState.value.persistentMoodLabels)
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
