package com.example.fitlog.core.vault

import com.example.fitlog.core.model.ExerciseId
import com.example.fitlog.core.model.Vault
import com.example.fitlog.core.model.VaultId
import com.example.fitlog.core.model.WeightBasis
import java.io.File
import java.nio.file.Files
import java.util.concurrent.CopyOnWriteArrayList
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class TrainingTemplateStoreTest {
    private lateinit var tempDir: File
    private lateinit var vault: Vault
    private lateinit var templateStore: TrainingTemplateStore
    private lateinit var catalogStore: ExerciseCatalogStore

    @Before
    fun setUp() {
        tempDir = Files.createTempDirectory("fitlog_template_store_test").toFile()
        vault = Vault(id = VaultId("test"), rootPath = tempDir.absolutePath)
        templateStore = TrainingTemplateStore()
        catalogStore = ExerciseCatalogStore()
    }

    @After
    fun tearDown() {
        tempDir.deleteRecursively()
    }

    @Test
    fun seedsDefaultTemplates_andSupportsCrudAndReordering() = runBlocking {
        val catalog = catalogStore.ensureInitialized(vault)
        val initial = templateStore.ensureInitialized(vault, catalog)
        assertEquals(5, initial.size)
        assertEquals("胸肌与三头", initial.first().name)
        assertTrue(initial.first().exerciseIds.isNotEmpty())

        val (created, afterCreate) = templateStore.createTemplate(vault, "手臂专练", catalog)
        assertEquals(6, afterCreate.size)
        assertEquals("手臂专练", created.name)
        assertTrue(created.exerciseIds.isEmpty())

        val afterRename = templateStore.renameTemplate(vault, created.id, "手臂与小臂", catalog)
        assertEquals("手臂与小臂", afterRename.first { it.id == created.id }.name)

        val reversedIds = afterRename.map { it.id }.reversed()
        val afterReorder = templateStore.reorderTemplates(vault, reversedIds, catalog)
        assertEquals(reversedIds, afterReorder.map { it.id })

        val benchId = ExerciseId("barbell_bench_press")
        val dipsId = ExerciseId("parallel_bar_dips")
        templateStore.addExercise(vault, created.id, benchId, catalog)
        val afterAddSecond = templateStore.addExercise(vault, created.id, dipsId, catalog)
        assertEquals(
            listOf(benchId, dipsId),
            afterAddSecond.first { it.id == created.id }.exerciseIds,
        )

        val afterReorderExercises = templateStore.reorderExercises(
            vault,
            created.id,
            listOf(dipsId, benchId),
            catalog,
        )
        assertEquals(
            listOf(dipsId, benchId),
            afterReorderExercises.first { it.id == created.id }.exerciseIds,
        )

        val afterRemoveExercise = templateStore.removeExercise(vault, created.id, dipsId, catalog)
        assertEquals(
            listOf(benchId),
            afterRemoveExercise.first { it.id == created.id }.exerciseIds,
        )

        val afterDelete = templateStore.deleteTemplate(vault, created.id, catalog)
        assertFalse(afterDelete.any { it.id == created.id })
    }

    @Test
    fun updateDefaultBasis_persistsAcrossReload() = runBlocking {
        catalogStore.ensureInitialized(vault)
        val benchId = ExerciseId("barbell_bench_press")
        val updated = catalogStore.updateDefaultBasis(vault, benchId, WeightBasis.PER_SIDE)
        assertEquals(WeightBasis.PER_SIDE, updated.first { it.id == benchId }.defaultBasis)

        val reloaded = catalogStore.load(vault)
        assertEquals(WeightBasis.PER_SIDE, reloaded.first { it.id == benchId }.defaultBasis)
    }

    @Test
    fun createAndRenameTemplate_rejectDuplicateTrimmedNamesCaseInsensitively() = runBlocking {
        val catalog = catalogStore.ensureInitialized(vault)
        val (push, _) = templateStore.createTemplate(vault, "Push Day", catalog)
        val (pull, _) = templateStore.createTemplate(vault, "Pull Day", catalog)

        val createError = assertThrows(DuplicateTemplateNameException::class.java) {
            runBlocking {
                templateStore.createTemplate(vault, "  push day  ", catalog)
            }
        }
        assertEquals("push day", createError.templateName)

        val renameError = assertThrows(DuplicateTemplateNameException::class.java) {
            runBlocking {
                templateStore.renameTemplate(vault, pull.id, "  PUSH DAY ", catalog)
            }
        }
        assertEquals("PUSH DAY", renameError.templateName)

        val loaded = templateStore.load(vault)
        assertEquals("Push Day", loaded.first { it.id == push.id }.name)
        assertEquals("Pull Day", loaded.first { it.id == pull.id }.name)
    }

    @Test
    fun renameTemplate_sameExactNameIsNoOp_andCaseOnlyChangeOnSelfIsAllowed() = runBlocking {
        val catalog = catalogStore.ensureInitialized(vault)
        val (push, beforeRename) = templateStore.createTemplate(vault, "Push Day", catalog)

        val emissions = CopyOnWriteArrayList<String>()
        val collector = launch(Dispatchers.Unconfined) {
            templateStore.changes.collect { emissions.add(it) }
        }
        try {
            val noOpResult = templateStore.renameTemplate(vault, push.id, "  Push Day  ", catalog)
            assertEquals(beforeRename, noOpResult)
            assertTrue(emissions.isEmpty())

            val caseChanged = templateStore.renameTemplate(vault, push.id, "push day", catalog)
            assertEquals("push day", caseChanged.first { it.id == push.id }.name)
            assertEquals(1, emissions.size)

            val reloaded = templateStore.load(vault)
            assertEquals("push day", reloaded.first { it.id == push.id }.name)
        } finally {
            collector.cancel()
        }
    }
}
