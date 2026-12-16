package com.example.fitlog.core.vault

import com.example.fitlog.core.model.ExerciseId
import com.example.fitlog.core.model.NameValidationError
import com.example.fitlog.core.model.TemplateNameConstraints
import com.example.fitlog.core.model.TrainingFocusPreset
import com.example.fitlog.core.model.TrainingTemplate
import com.example.fitlog.core.model.TrainingTemplateId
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

    @Test
    fun createTemplate_enforcesMaxLimitValidationAndNormalizedPersistence() = runBlocking {
        val catalog = catalogStore.ensureInitialized(vault)

        val (created, _) = templateStore.createTemplate(vault, "  Upper   Body  ", catalog)
        assertEquals("Upper Body", created.name)
        assertEquals("Upper Body", templateStore.load(vault).first { it.id == created.id }.name)

        val blankErr = assertThrows(InvalidTemplateNameException::class.java) {
            runBlocking { templateStore.createTemplate(vault, "   ", catalog) }
        }
        assertEquals(NameValidationError.Blank, blankErr.error)

        val tooLongErr = assertThrows(InvalidTemplateNameException::class.java) {
            runBlocking { templateStore.createTemplate(vault, "一二三四五六七八九十一二三四五六七", catalog) }
        }
        assertEquals(NameValidationError.TooLong(TemplateNameConstraints.MAX_LENGTH), tooLongErr.error)

        val invalidCharErr = assertThrows(InvalidTemplateNameException::class.java) {
            runBlocking { templateStore.createTemplate(vault, "胸:三头", catalog) }
        }
        assertEquals(NameValidationError.InvalidCharacters, invalidCharErr.error)

        val reservedErr = assertThrows(InvalidTemplateNameException::class.java) {
            runBlocking { templateStore.createTemplate(vault, TrainingFocusPreset.REST.tag, catalog) }
        }
        assertEquals(NameValidationError.ReservedName, reservedErr.error)

        val legacyReservedErr = assertThrows(InvalidTemplateNameException::class.java) {
            runBlocking { templateStore.createTemplate(vault, "胸➕三头", catalog) }
        }
        assertEquals(NameValidationError.ReservedName, legacyReservedErr.error)

        val twentyTemplates = (1..TemplateNameConstraints.MAX_TEMPLATES).map { index ->
            TrainingTemplate(
                id = TrainingTemplateId("t_$index"),
                name = "模板$index",
            )
        }
        templateStore.save(vault, twentyTemplates)

        val limitErr = assertThrows(TemplateLimitExceededException::class.java) {
            runBlocking { templateStore.createTemplate(vault, "第21个模板", catalog) }
        }
        assertEquals(TemplateNameConstraints.MAX_TEMPLATES, limitErr.maxCount)
    }

    @Test
    fun renameTemplate_archivesOldNameIntoAliasesAndDeduplicates() = runBlocking {
        val catalog = catalogStore.ensureInitialized(vault)
        val (created, _) = templateStore.createTemplate(vault, "胸三头", catalog)

        val afterFirst = templateStore.renameTemplate(vault, created.id, "推力日", catalog)
        val firstRenamed = afterFirst.first { it.id == created.id }
        assertEquals("推力日", firstRenamed.name)
        assertEquals(listOf("胸三头"), firstRenamed.aliases)

        val afterSecond = templateStore.renameTemplate(vault, created.id, "上肢推", catalog)
        val secondRenamed = afterSecond.first { it.id == created.id }
        assertEquals("上肢推", secondRenamed.name)
        assertEquals(listOf("胸三头", "推力日"), secondRenamed.aliases)

        val afterRenameBack = templateStore.renameTemplate(vault, created.id, "胸三头", catalog)
        val backRenamed = afterRenameBack.first { it.id == created.id }
        assertEquals("胸三头", backRenamed.name)
        assertEquals(listOf("推力日", "上肢推"), backRenamed.aliases)

        val reloaded = templateStore.load(vault).first { it.id == created.id }
        assertEquals("胸三头", reloaded.name)
        assertEquals(listOf("推力日", "上肢推"), reloaded.aliases)
    }

    @Test
    fun deleteTemplate_rejectsDeletingLastRemainingTemplate() = runBlocking {
        val catalog = catalogStore.ensureInitialized(vault)
        val onlyTemplate = TrainingTemplate(
            id = TrainingTemplateId("only_one"),
            name = "唯一模板",
        )
        templateStore.save(vault, listOf(onlyTemplate))

        assertThrows(LastTemplateDeletionException::class.java) {
            runBlocking { templateStore.deleteTemplate(vault, onlyTemplate.id, catalog) }
        }
        assertEquals(1, templateStore.load(vault).size)
    }

    @Test
    fun addExercise_enforces30DistinctLimitAndAllowsIdempotentExisting() = runBlocking {
        val catalog = catalogStore.ensureInitialized(vault)
        val thirtyIds = (1..TemplateNameConstraints.MAX_EXERCISES_PER_TEMPLATE).map {
            ExerciseId("ex_$it")
        }
        val fullTemplate = TrainingTemplate(
            id = TrainingTemplateId("full_template"),
            name = "满动作模板",
            exerciseIds = thirtyIds,
        )
        templateStore.save(vault, listOf(fullTemplate))

        val idempotent = templateStore.addExercise(vault, fullTemplate.id, thirtyIds.first(), catalog)
        assertEquals(
            TemplateNameConstraints.MAX_EXERCISES_PER_TEMPLATE,
            idempotent.first { it.id == fullTemplate.id }.exerciseIds.size,
        )

        val limitErr = assertThrows(TemplateExerciseLimitExceededException::class.java) {
            runBlocking {
                templateStore.addExercise(vault, fullTemplate.id, ExerciseId("ex_31"), catalog)
            }
        }
        assertEquals(TemplateNameConstraints.MAX_EXERCISES_PER_TEMPLATE, limitErr.maxCount)
    }

    @Test
    fun addAliasAndRemoveAlias_handleIdempotencyValidationConflictsAndNormalizedKeys() = runBlocking {
        val catalog = catalogStore.ensureInitialized(vault)
        val first = TrainingTemplate(
            id = TrainingTemplateId("t_push"),
            name = "推力日 (上肢)",
            aliases = listOf("Push Day"),
        )
        val second = TrainingTemplate(
            id = TrainingTemplateId("t_pull"),
            name = "拉力日",
            aliases = listOf("Pull Day"),
        )
        templateStore.save(vault, listOf(first, second))

        val blankErr = assertThrows(InvalidTemplateNameException::class.java) {
            runBlocking { templateStore.addAlias(vault, first.id, "   ", catalog) }
        }
        assertEquals(NameValidationError.Blank, blankErr.error)

        val tooLongErr = assertThrows(InvalidTemplateNameException::class.java) {
            runBlocking { templateStore.addAlias(vault, first.id, "一二三四五六七八九十一二三四五六七", catalog) }
        }
        assertEquals(NameValidationError.TooLong(TemplateNameConstraints.MAX_LENGTH), tooLongErr.error)

        val invalidCharErr = assertThrows(InvalidTemplateNameException::class.java) {
            runBlocking { templateStore.addAlias(vault, first.id, "胸#三头", catalog) }
        }
        assertEquals(NameValidationError.InvalidCharacters, invalidCharErr.error)

        val reservedErr = assertThrows(InvalidTemplateNameException::class.java) {
            runBlocking { templateStore.addAlias(vault, first.id, TrainingFocusPreset.REST.tag, catalog) }
        }
        assertEquals(NameValidationError.ReservedName, reservedErr.error)

        val legacyReservedErr = assertThrows(InvalidTemplateNameException::class.java) {
            runBlocking { templateStore.addAlias(vault, first.id, "胸➕三头", catalog) }
        }
        assertEquals(NameValidationError.ReservedName, legacyReservedErr.error)

        val conflictName = assertThrows(DuplicateTemplateNameException::class.java) {
            runBlocking { templateStore.addAlias(vault, first.id, "  拉力日  ", catalog) }
        }
        assertEquals("拉力日", conflictName.templateName)

        val conflictAlias = assertThrows(DuplicateTemplateNameException::class.java) {
            runBlocking { templateStore.addAlias(vault, first.id, "  pull   day ", catalog) }
        }
        assertEquals("pull day", conflictAlias.templateName)

        val emissions = CopyOnWriteArrayList<String>()
        val collector = launch(Dispatchers.Unconfined) {
            templateStore.changes.collect { emissions.add(it) }
        }
        try {
            val idempotentName = templateStore.addAlias(vault, first.id, "  推力日   （上肢） ", catalog)
            assertEquals(listOf("Push Day"), idempotentName.first { it.id == first.id }.aliases)

            val idempotentAlias = templateStore.addAlias(vault, first.id, "  push   day ", catalog)
            assertEquals(listOf("Push Day"), idempotentAlias.first { it.id == first.id }.aliases)
            assertTrue(emissions.isEmpty())

            val afterAdd = templateStore.addAlias(vault, first.id, "  胸肩三头  (常规) ", catalog)
            assertEquals(
                listOf("Push Day", "胸肩三头 (常规)"),
                afterAdd.first { it.id == first.id }.aliases,
            )
            assertEquals(1, emissions.size)

            val afterRemove = templateStore.removeAlias(vault, first.id, "  胸肩三头   （常规） ", catalog)
            assertEquals(listOf("Push Day"), afterRemove.first { it.id == first.id }.aliases)
            assertEquals(2, emissions.size)

            val persisted = templateStore.load(vault).first { it.id == first.id }
            assertEquals(listOf("Push Day"), persisted.aliases)
        } finally {
            collector.cancel()
        }
    }

    @Test
    fun replaceExerciseId_replacesAcrossTemplatesAndDeduplicatesExistingTarget() = runBlocking {
        val catalog = catalogStore.ensureInitialized(vault)
        val fromId = ExerciseId("custom_old")
        val toId = ExerciseId("custom_new")
        val otherId = ExerciseId("custom_other")
        val t1 = TrainingTemplate(
            id = TrainingTemplateId("t_replace_only"),
            name = "模板甲",
            exerciseIds = listOf(otherId, fromId),
        )
        val t2 = TrainingTemplate(
            id = TrainingTemplateId("t_dedup"),
            name = "模板乙",
            exerciseIds = listOf(toId, otherId, fromId),
        )
        val t3 = TrainingTemplate(
            id = TrainingTemplateId("t_untouched"),
            name = "模板丙",
            exerciseIds = listOf(otherId),
        )
        templateStore.save(vault, listOf(t1, t2, t3))

        val updated = templateStore.replaceExerciseId(vault, fromId, toId, catalog)
        assertEquals(listOf(otherId, toId), updated.first { it.id == t1.id }.exerciseIds)
        assertEquals(listOf(toId, otherId), updated.first { it.id == t2.id }.exerciseIds)
        assertEquals(listOf(otherId), updated.first { it.id == t3.id }.exerciseIds)

        val persisted = templateStore.load(vault)
        assertEquals(updated, persisted)
    }
}
