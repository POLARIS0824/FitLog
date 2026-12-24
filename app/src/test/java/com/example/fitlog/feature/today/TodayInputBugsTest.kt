package com.example.fitlog.feature.today

import android.Manifest
import android.app.Application
import android.os.Environment
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import com.example.fitlog.core.model.DiaryDate
import com.example.fitlog.core.model.DiaryDraft
import com.example.fitlog.core.model.ExerciseDefinition
import com.example.fitlog.core.model.ExerciseEntry
import com.example.fitlog.core.model.ExerciseId
import com.example.fitlog.core.model.Load
import com.example.fitlog.core.model.RepsSpec
import com.example.fitlog.core.model.SetGroup
import com.example.fitlog.core.model.TrainingFocus
import com.example.fitlog.core.model.WeightBasis
import com.example.fitlog.core.model.WeightUnit
import com.example.fitlog.core.vault.DiaryFileStore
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
class TodayInputBugsTest {
    private lateinit var app: Application
    private lateinit var scope: CoroutineScope
    private lateinit var vaultDir: File
    private lateinit var storage: VaultStorageAccess
    private lateinit var vaults: VaultRepository
    private lateinit var diaryFiles: DiaryFileStore
    private lateinit var catalogStore: ExerciseCatalogStore
    private lateinit var templateStore: TrainingTemplateStore
    private lateinit var viewModelStore: ViewModelStore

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
        vaultDir = File(extRoot, "fitlog_today_input_bugs_${UUID.randomUUID()}").apply { mkdirs() }
        storage = VaultStorageAccess(app)
        vaults = VaultRepository(app, storage, scope)
        diaryFiles = DiaryFileStore()
        catalogStore = ExerciseCatalogStore()
        templateStore = TrainingTemplateStore()
        viewModelStore = ViewModelStore()
        runBlocking {
            assertEquals(null, vaults.connect(vaultDir))
            waitUntil { vaults.status.value is VaultStatus.Ready }
        }
    }

    @After
    fun tearDown() {
        viewModelStore.clear()
        scope.cancel()
        vaultDir.deleteRecursively()
    }

    private fun createViewModel(date: DiaryDate): TodayViewModel {
        val factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return TodayViewModel(
                    vaults = vaults,
                    diaryFileStore = diaryFiles,
                    exerciseCatalogStore = catalogStore,
                    trainingTemplateStore = templateStore,
                    targetDate = date,
                ) as T
            }
        }
        return ViewModelProvider(viewModelStore, factory)[TodayViewModel::class.java]
    }

    @Test
    fun replaceActiveExercise_withAssistedDefinition_preservesAssistedWeightBasis() = runBlocking {
        val date = DiaryDate("2026-07-01")
        val vault = vaults.requireCurrentVault()
        diaryFiles.saveOrClearDraftChecked(
            vault = vault,
            draft = DiaryDraft(
                date = date,
                focus = TrainingFocus.BACK_BICEPS,
                exercises = listOf(
                    ExerciseEntry(
                        localId = "e1",
                        exerciseId = ExerciseId("lat_pulldown"),
                        canonicalName = "高位下拉",
                        groups = listOf(SetGroup(load = Load.Weighted(40.0, WeightUnit.KG, WeightBasis.TOTAL), sets = 3, reps = RepsSpec.Uniform(10))),
                    ),
                ),
            ),
            expectedExistingContent = null,
        )
        val vm = createViewModel(date)
        waitUntil { !vm.uiState.value.isLoading && vm.uiState.value.draft.exercises.size == 1 }

        val entry = vm.uiState.value.draft.exercises.single()
        vm.selectExercise(entry.localId, 0)

        val assistedDef = ExerciseDefinition(
            id = ExerciseId("assisted_pull_up"),
            canonicalName = "助力引体向上",
            defaultBasis = WeightBasis.ASSISTED,
            defaultUnit = WeightUnit.KG,
        )
        vm.replaceActiveExercise(assistedDef)

        val updatedGroup = vm.uiState.value.draft.exercises.single().groups.first()
        assertEquals(WeightBasis.ASSISTED, (updatedGroup.load as? Load.Weighted)?.basis)
    }

    @Test
    fun steppedSetsPlusOne_onPerSetReps_appendsLastRepCount() {
        val group = SetGroup(
            load = Load.Weighted(60.0, WeightUnit.KG, WeightBasis.TOTAL),
            sets = 3,
            reps = RepsSpec.PerSet(listOf(12, 10, 8)),
        )

        val updated = group.stepped(EntryField.SETS, +1)

        assertEquals(4, updated.sets)
        assertEquals(listOf(12, 10, 8, 8), (updated.reps as RepsSpec.PerSet).counts)
    }

    @Test
    fun steppedSetsMinusOne_onPerSetReps_dropsLastRepCount() {
        val group = SetGroup(
            load = Load.Weighted(60.0, WeightUnit.KG, WeightBasis.TOTAL),
            sets = 3,
            reps = RepsSpec.PerSet(listOf(12, 10, 8)),
        )

        val updated = group.stepped(EntryField.SETS, -1)

        assertEquals(2, updated.sets)
        assertEquals(listOf(12, 10), (updated.reps as RepsSpec.PerSet).counts)
    }

    @Test
    fun withFieldBufferSets_onPerSetReps_syncsPerSetCountsSize() {
        val group = SetGroup(
            load = Load.Weighted(60.0, WeightUnit.KG, WeightBasis.TOTAL),
            sets = 3,
            reps = RepsSpec.PerSet(listOf(12, 10, 8)),
        )

        val updated = group.withFieldBuffer(EntryField.SETS, "4")

        assertEquals(4, updated.sets)
        assertEquals(listOf(12, 10, 8, 8), (updated.reps as RepsSpec.PerSet).counts)
    }

    @Test
    fun inputDigit_forSetsExceeding99_keepsInputBufferSyncedWithClampedSets() = runBlocking {
        val date = DiaryDate("2026-07-02")
        val vault = vaults.requireCurrentVault()
        diaryFiles.saveOrClearDraftChecked(
            vault = vault,
            draft = DiaryDraft(
                date = date,
                focus = TrainingFocus.CHEST_TRICEPS,
                exercises = listOf(
                    ExerciseEntry(
                        localId = "e1",
                        exerciseId = ExerciseId("barbell_bench_press"),
                        canonicalName = "杠铃卧推",
                        groups = listOf(SetGroup(load = Load.Weighted(60.0), sets = 3, reps = RepsSpec.Uniform(10))),
                    ),
                ),
            ),
            expectedExistingContent = null,
        )
        val vm = createViewModel(date)
        waitUntil { !vm.uiState.value.isLoading && vm.uiState.value.draft.exercises.size == 1 }

        val entry = vm.uiState.value.draft.exercises.single()
        vm.selectExercise(entry.localId, 0)
        vm.focusField(EntryField.SETS)
        vm.inputDigit('1')
        vm.inputDigit('0')
        vm.inputDigit('0')

        assertEquals(99, vm.uiState.value.activeGroup?.sets)
        assertEquals(
            vm.uiState.value.activeGroup?.sets,
            vm.uiState.value.activeEditor?.input?.text?.toIntOrNull(),
        )
    }

    @Test
    fun addExercise_withUnmatchedCustomFocus_fallsBackToCatalogAndActivatesEditor() = runBlocking {
        val date = DiaryDate("2026-07-03")
        val vault = vaults.requireCurrentVault()
        diaryFiles.saveOrClearDraftChecked(
            vault = vault,
            draft = DiaryDraft(
                date = date,
                focus = TrainingFocus.Custom("自由训练"),
            ),
            expectedExistingContent = null,
        )
        val vm = createViewModel(date)
        waitUntil { !vm.uiState.value.isLoading && vm.uiState.value.catalog.isNotEmpty() }

        vm.addExercise()

        assertTrue(vm.uiState.value.draft.exercises.isNotEmpty())
        assertTrue(vm.uiState.value.quickEditor is QuickEditorState.Active)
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
