package com.example.fitlog.feature.today

import com.example.fitlog.core.markdown.DiaryMarkdownFormatter
import com.example.fitlog.core.model.DiaryDate
import com.example.fitlog.core.model.DiaryDraft
import com.example.fitlog.core.model.ExerciseDefinition
import com.example.fitlog.core.model.ExerciseEntry
import com.example.fitlog.core.model.ExerciseId
import com.example.fitlog.core.model.Load
import com.example.fitlog.core.model.RepsSpec
import com.example.fitlog.core.model.SetGroup
import com.example.fitlog.core.model.TrainingFocus
import com.example.fitlog.core.model.Vault
import com.example.fitlog.core.model.VaultId
import com.example.fitlog.core.model.WeightBasis
import com.example.fitlog.core.model.WeightUnit
import com.example.fitlog.core.vault.DiaryFileStore
import java.io.File
import java.nio.file.Files
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class TodayDraftSyncCoordinatorTest {
    private lateinit var tempDir: File
    private lateinit var vault: Vault
    private lateinit var diaryFileStore: DiaryFileStore
    private val date = DiaryDate("2026-04-12")
    private val benchId = ExerciseId("bench_press")
    private val squatId = ExerciseId("barbell_squat")
    private val rowId = ExerciseId("barbell_row")

    private val catalog = listOf(
        ExerciseDefinition(
            id = benchId,
            canonicalName = "杠铃卧推",
            aliases = listOf("Bench Press"),
            defaultBasis = WeightBasis.TOTAL,
            defaultUnit = WeightUnit.KG,
        ),
        ExerciseDefinition(
            id = squatId,
            canonicalName = "杠铃深蹲",
            aliases = listOf("Squat"),
            defaultBasis = WeightBasis.TOTAL,
            defaultUnit = WeightUnit.KG,
        ),
    )

    @Before
    fun setUp() {
        tempDir = Files.createTempDirectory("fitlog_today_sync_test_").toFile()
        vault = Vault(id = VaultId("test_vault"), rootPath = tempDir.absolutePath)
        diaryFileStore = DiaryFileStore()
    }

    @After
    fun tearDown() {
        tempDir.deleteRecursively()
    }

    @Test
    fun realignExerciseSourceLines_exactMatchTakesPriorityOverIdOnlyFallbackForDuplicates() {
        val groupA = listOf(SetGroup(load = Load.Weighted(60.0), sets = 3, reps = RepsSpec.Uniform(10)))
        val groupB = listOf(SetGroup(load = Load.Weighted(80.0), sets = 4, reps = RepsSpec.Uniform(6)))
        val groupEdited = listOf(SetGroup(load = Load.Weighted(65.0), sets = 3, reps = RepsSpec.Uniform(10)))

        val hydrated = listOf(
            ExerciseEntry(
                localId = "h1",
                exerciseId = benchId,
                canonicalName = "杠铃卧推",
                groups = groupB,
                sourceLineIndex = 10,
            ),
            ExerciseEntry(
                localId = "h2",
                exerciseId = benchId,
                canonicalName = "杠铃卧推",
                groups = groupA,
                sourceLineIndex = 20,
            ),
        )
        val current = listOf(
            ExerciseEntry(
                localId = "c1",
                exerciseId = benchId,
                canonicalName = "杠铃卧推",
                groups = groupEdited,
                sourceLineIndex = null,
            ),
            ExerciseEntry(
                localId = "c2",
                exerciseId = benchId,
                canonicalName = "杠铃卧推",
                groups = groupB,
                sourceLineIndex = null,
            ),
        )

        val realigned = realignExerciseSourceLines(current, hydrated)

        assertEquals(listOf(20, 10), realigned.map { it.sourceLineIndex })
        assertEquals(listOf("c1", "c2"), realigned.map { it.localId })
    }

    @Test
    fun realignExerciseSourceLines_fallsBackToExerciseIdWhenGroupsEditedAndNullForUnmatched() {
        val originalGroups = listOf(SetGroup(load = Load.Weighted(100.0), sets = 3, reps = RepsSpec.Uniform(5)))
        val editedGroups = listOf(SetGroup(load = Load.Weighted(105.0), sets = 4, reps = RepsSpec.Uniform(5)))

        val hydrated = listOf(
            ExerciseEntry(
                localId = "h1",
                exerciseId = squatId,
                canonicalName = "杠铃深蹲",
                groups = originalGroups,
                sourceLineIndex = 7,
            ),
        )
        val current = listOf(
            ExerciseEntry(
                localId = "c1",
                exerciseId = squatId,
                canonicalName = "杠铃深蹲",
                groups = editedGroups,
                sourceLineIndex = 99,
            ),
            ExerciseEntry(
                localId = "c2",
                exerciseId = rowId,
                canonicalName = "杠铃划船",
                groups = originalGroups,
                sourceLineIndex = 42,
            ),
        )

        val realigned = realignExerciseSourceLines(current, hydrated)

        assertEquals(7, realigned[0].sourceLineIndex)
        assertNull(realigned[1].sourceLineIndex)
    }

    @Test
    fun scheduleSave_debouncesCancelsSupersededWritesAndPersistsLatestDraft() = runTest {
        val coordinator = TodayDraftSyncCoordinator(diaryFileStore, this)
        val firstDraft = DiaryDraft(
            date = date,
            focus = TrainingFocus.CHEST_TRICEPS,
            note = "first draft",
        )
        val secondDraft = DiaryDraft(
            date = date,
            focus = TrainingFocus.CHEST_TRICEPS,
            note = "latest draft",
        )
        val errors = mutableListOf<Throwable>()

        coordinator.scheduleSave(vault, firstDraft, debounceMs = 300L, onError = errors::add)
        advanceTimeBy(150L)
        runCurrent()
        assertTrue(coordinator.hasPendingSave())
        assertNull(diaryFileStore.readRaw(vault, date))

        coordinator.scheduleSave(vault, secondDraft, debounceMs = 300L, onError = errors::add)
        advanceTimeBy(299L)
        runCurrent()
        assertTrue(coordinator.hasPendingSave())
        assertNull(diaryFileStore.readRaw(vault, date))

        advanceTimeBy(1L)
        runCurrent()
        coordinator.awaitPendingSave()

        assertTrue(errors.isEmpty())
        assertFalse(coordinator.hasPendingSave())
        assertEquals(
            DiaryMarkdownFormatter.formatDraft(secondDraft),
            diaryFileStore.readRaw(vault, date),
        )
    }

    @Test
    fun flushIfPending_doesNothingWhenIdleAndPersistsImmediatelyWhenPending() = runTest {
        val coordinator = TodayDraftSyncCoordinator(diaryFileStore, this)
        val pendingDraft = DiaryDraft(
            date = date,
            focus = TrainingFocus.LEGS_CORE,
            note = "queued",
        )
        val flushedDraft = DiaryDraft(
            date = date,
            focus = TrainingFocus.LEGS_CORE,
            note = "flushed immediately",
        )
        val errors = mutableListOf<Throwable>()

        coordinator.flushIfPending(vault, flushedDraft, onError = errors::add)
        runCurrent()
        assertFalse(coordinator.hasPendingSave())
        assertNull(diaryFileStore.readRaw(vault, date))

        coordinator.scheduleSave(vault, pendingDraft, debounceMs = 300L, onError = errors::add)
        assertTrue(coordinator.hasPendingSave())

        coordinator.flushIfPending(vault, flushedDraft, onError = errors::add)
        runCurrent()
        coordinator.awaitPendingSave()

        assertTrue(errors.isEmpty())
        assertFalse(coordinator.hasPendingSave())
        assertEquals(
            DiaryMarkdownFormatter.formatDraft(flushedDraft),
            diaryFileStore.readRaw(vault, date),
        )
    }

    @Test
    fun refreshFromDiskIfChanged_skipsWhenBusyOrUnchangedAndHydratesWhenChanged() = runTest {
        val job = SupervisorJob()
        val coordScope = CoroutineScope(job + Dispatchers.Default)
        try {
            val coordinator = TodayDraftSyncCoordinator(diaryFileStore, coordScope)
            val initialDraft = DiaryDraft(
                date = date,
                focus = TrainingFocus.CHEST_TRICEPS,
                note = "initial note",
            )
            val initialMarkdown = DiaryMarkdownFormatter.formatDraft(initialDraft)
            diaryFileStore.writeAtomic(vault, date, initialMarkdown)
            coordinator.markLoaded(initialMarkdown)

            val hydratedResults = mutableListOf<DiaryDraft>()
            var resolveCatalogCalls = 0

            coordinator.refreshFromDiskIfChanged(
                vault = vault,
                date = date,
                isBusy = true,
                resolveCatalog = {
                    resolveCatalogCalls++
                    catalog
                },
                onHydrated = hydratedResults::add,
            )
            job.children.toList().forEach { it.join() }
            assertEquals(0, resolveCatalogCalls)
            assertTrue(hydratedResults.isEmpty())

            coordinator.refreshFromDiskIfChanged(
                vault = vault,
                date = date,
                isBusy = false,
                resolveCatalog = {
                    resolveCatalogCalls++
                    catalog
                },
                onHydrated = hydratedResults::add,
            )
            job.children.toList().forEach { it.join() }
            assertEquals(0, resolveCatalogCalls)
            assertTrue(hydratedResults.isEmpty())

            val externalMarkdown = """
                ---
                tags:
                  - 胸肌与三头
                ---
                - 外部编辑随记
                <!-- fitlog:workout:start -->
                - **杠铃卧推**：70kg 3×8
                <!-- fitlog:workout:end -->
            """.trimIndent() + "\n"
            diaryFileStore.writeAtomic(vault, date, externalMarkdown)

            coordinator.refreshFromDiskIfChanged(
                vault = vault,
                date = date,
                isBusy = false,
                resolveCatalog = {
                    resolveCatalogCalls++
                    catalog
                },
                onHydrated = hydratedResults::add,
            )
            job.children.toList().forEach { it.join() }

            assertEquals(1, resolveCatalogCalls)
            assertEquals(1, hydratedResults.size)
            assertEquals(TrainingFocus.CHEST_TRICEPS, hydratedResults[0].focus)
            assertEquals(1, hydratedResults[0].exercises.size)
            assertEquals(benchId, hydratedResults[0].exercises[0].exerciseId)
            assertEquals("外部编辑随记", hydratedResults[0].note)
        } finally {
            coordScope.cancel()
        }
    }

    @Test
    fun realignExternalChange_returnsNullWhenUnchangedAndHydratedDraftWhenDiskEdited() = runTest {
        val coordinator = TodayDraftSyncCoordinator(diaryFileStore, this)
        val initialDraft = DiaryDraft(
            date = date,
            focus = TrainingFocus.BACK_BICEPS,
            note = "saved by app",
        )
        val initialMarkdown = DiaryMarkdownFormatter.formatDraft(initialDraft)
        diaryFileStore.writeAtomic(vault, date, initialMarkdown)
        coordinator.markLoaded(initialMarkdown)

        assertNull(coordinator.realignExternalChange(vault, date, catalog))

        val externalMarkdown = """
            ---
            tags:
              - 腿部与核心
            ---
            <!-- fitlog:workout:start -->
            - **杠铃深蹲**：100kg 4×5
            <!-- fitlog:workout:end -->
        """.trimIndent() + "\n"
        diaryFileStore.writeAtomic(vault, date, externalMarkdown)

        val hydrated = coordinator.realignExternalChange(vault, date, catalog)
        assertNotNull(hydrated)
        assertEquals(TrainingFocus.LEGS_CORE, hydrated!!.focus)
        assertEquals(1, hydrated.exercises.size)
        assertEquals(squatId, hydrated.exercises[0].exerciseId)

        assertNull(coordinator.realignExternalChange(vault, date, catalog))
    }

    @Test
    fun todayUiStateLoadState_mapsLoadingAndReadyWithDraftAndDayBodyMode() {
        val loadingState = TodayUiState(isLoading = true)
        assertEquals(TodayLoadState.Loading, loadingState.loadState)

        val pickFocusDraft = DiaryDraft(date = date)
        val pickFocusState = TodayUiState(isLoading = false, draft = pickFocusDraft)
        assertEquals(
            TodayLoadState.Ready(draft = pickFocusDraft, dayBodyMode = DayBodyMode.PickFocus),
            pickFocusState.loadState,
        )

        val restDraft = DiaryDraft(date = date, focus = TrainingFocus.REST)
        val restState = TodayUiState(isLoading = false, draft = restDraft)
        assertEquals(
            TodayLoadState.Ready(draft = restDraft, dayBodyMode = DayBodyMode.RestDay),
            restState.loadState,
        )

        val emptyWorkoutDraft = DiaryDraft(date = date, focus = TrainingFocus.CHEST_TRICEPS)
        val emptyWorkoutState = TodayUiState(isLoading = false, draft = emptyWorkoutDraft)
        assertEquals(
            TodayLoadState.Ready(draft = emptyWorkoutDraft, dayBodyMode = DayBodyMode.EmptyWorkout),
            emptyWorkoutState.loadState,
        )

        val exercisesDraft = DiaryDraft(
            date = date,
            focus = TrainingFocus.CHEST_TRICEPS,
            exercises = listOf(
                ExerciseEntry(
                    localId = "e1",
                    exerciseId = benchId,
                    canonicalName = "杠铃卧推",
                    groups = listOf(SetGroup(load = Load.Weighted(60.0), sets = 3, reps = RepsSpec.Uniform(10))),
                ),
            ),
        )
        val exercisesState = TodayUiState(isLoading = false, draft = exercisesDraft)
        assertEquals(
            TodayLoadState.Ready(draft = exercisesDraft, dayBodyMode = DayBodyMode.Exercises),
            exercisesState.loadState,
        )
    }
}
