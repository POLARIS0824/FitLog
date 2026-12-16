package com.example.fitlog.core.vault

import com.example.fitlog.core.model.ExerciseDefinition
import com.example.fitlog.core.model.ExerciseId
import com.example.fitlog.core.model.ExerciseNameConstraints
import com.example.fitlog.core.model.NameValidationError
import com.example.fitlog.core.model.Vault
import com.example.fitlog.core.model.VaultId
import com.example.fitlog.core.model.WeightBasis
import com.example.fitlog.core.model.WeightUnit
import java.io.File
import java.util.concurrent.CopyOnWriteArrayList
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ExerciseCatalogStoreTest {
    @get:Rule
    val tempFolder = TemporaryFolder()

    private val store = ExerciseCatalogStore()

    private fun testVault(): Vault = Vault(
        id = VaultId("catalog-vault"),
        rootPath = tempFolder.root.absolutePath,
    )

    @Test
    fun load_returnsEmptyWhenCatalogMissing() = runTest {
        assertTrue(store.load(testVault()).isEmpty())
    }

    @Test
    fun ensureInitialized_createsDefaultSeedAndPreservesExistingCatalog() = runTest {
        val vault = testVault()

        val initialized = store.ensureInitialized(vault)
        val catalogFile = File(tempFolder.root, ".fitlog/exercises.json")
        assertTrue(catalogFile.isFile)

        val canonicalNames = initialized.map { it.canonicalName }.toSet()
        val expectedNames = setOf(
            "哑铃平板卧推",
            "哑铃上斜卧推",
            "杠铃上斜卧推",
            "自重引体向上",
            "器械划船",
            "高位下拉",
            "哑铃交替弯举",
            "哑铃锤举",
            "坐姿哑铃推肩",
            "侧平举",
            "绳索下拉",
            "面拉",
            "剪刀腿深蹲",
        )
        assertTrue(canonicalNames.containsAll(expectedNames))
        assertTrue(initialized.all { it.aliases.isNotEmpty() })
        assertEquals(initialized, store.load(vault))

        val custom = listOf(
            ExerciseDefinition(
                id = ExerciseId("custom_dip"),
                canonicalName = "双杠臂屈伸",
                aliases = listOf("臂屈伸"),
                defaultBasis = WeightBasis.ADDED,
                defaultUnit = WeightUnit.KG,
            ),
        )
        store.save(vault, custom)

        assertEquals(custom, store.ensureInitialized(vault))
    }

    @Test
    fun saveAndLoad_roundTripAndIgnoresUnknownKeys() = runTest {
        val vault = testVault()
        val exercises = listOf(
            ExerciseDefinition(
                id = ExerciseId("barbell_squat"),
                canonicalName = "杠铃深蹲",
                aliases = listOf("深蹲", "后蹲"),
                defaultBasis = WeightBasis.TOTAL,
                defaultUnit = WeightUnit.KG,
            ),
            ExerciseDefinition(
                id = ExerciseId("assisted_pull_up"),
                canonicalName = "辅助引体向上",
                aliases = listOf("器械引体"),
                defaultBasis = WeightBasis.ASSISTED,
                defaultUnit = WeightUnit.LB,
            ),
        )

        store.save(vault, exercises)
        assertEquals(exercises, store.load(vault))

        val metaDir = File(tempFolder.root, ".fitlog")
        val leftoverTmp = metaDir.listFiles().orEmpty().filter { it.name.endsWith(".tmp") }
        assertTrue(leftoverTmp.isEmpty())

        File(metaDir, "exercises.json").writeText(
            """
            [
              {
                "id": "barbell_squat",
                "canonicalName": "杠铃深蹲",
                "aliases": ["深蹲"],
                "defaultBasis": "TOTAL",
                "defaultUnit": "KG",
                "futureField": "ignored"
              }
            ]
            """.trimIndent(),
        )
        val loaded = store.load(vault)
        assertEquals(1, loaded.size)
        assertEquals(ExerciseId("barbell_squat"), loaded.single().id)
        assertEquals("杠铃深蹲", loaded.single().canonicalName)
    }

    @Test
    fun ensureInitialized_andLoad_handleBlankCatalogFileWithoutCrashing() = runTest {
        val vault = testVault()
        val metaDir = File(tempFolder.root, ".fitlog").apply { mkdirs() }
        File(metaDir, "exercises.json").writeText("")

        assertTrue(store.load(vault).isEmpty())
        val initialized = store.ensureInitialized(vault)
        assertTrue(initialized.isNotEmpty())
        assertEquals(initialized, store.load(vault))
    }

    @Test
    fun addCustomIfAbsent_validatesNormalizesAndMatchesByNormalizedKey() = runTest {
        val vault = testVault()
        val seed = listOf(
            ExerciseDefinition(
                id = ExerciseId("custom_press"),
                canonicalName = "哑铃卧推 (平板)",
                aliases = listOf("DB Press (Flat)"),
                defaultBasis = WeightBasis.PER_SIDE,
                defaultUnit = WeightUnit.KG,
            ),
        )
        store.save(vault, seed)

        val blankErr = assertThrows(InvalidExerciseNameException::class.java) {
            runBlocking { store.addCustomIfAbsent(vault, "   ") }
        }
        assertEquals(NameValidationError.Blank, blankErr.error)

        val tooLongErr = assertThrows(InvalidExerciseNameException::class.java) {
            runBlocking { store.addCustomIfAbsent(vault, "1234567890123456789012345") }
        }
        assertEquals(NameValidationError.TooLong(ExerciseNameConstraints.MAX_LENGTH), tooLongErr.error)

        val invalidCharErr = assertThrows(InvalidExerciseNameException::class.java) {
            runBlocking { store.addCustomIfAbsent(vault, "杠铃*卧推") }
        }
        assertEquals(NameValidationError.InvalidCharacters, invalidCharErr.error)

        val (matchedCanonical, listAfterCanonical) = store.addCustomIfAbsent(vault, "  哑铃卧推   （平板）  ")
        assertEquals(ExerciseId("custom_press"), matchedCanonical.id)
        assertEquals(1, listAfterCanonical.size)

        val (matchedAlias, listAfterAlias) = store.addCustomIfAbsent(vault, "  db   press （flat） ")
        assertEquals(ExerciseId("custom_press"), matchedAlias.id)
        assertEquals(1, listAfterAlias.size)

        val (created, listAfterCreate) = store.addCustomIfAbsent(vault, "  绳索   面拉  ")
        assertEquals("绳索 面拉", created.canonicalName)
        assertEquals(2, listAfterCreate.size)
        assertEquals("绳索 面拉", store.load(vault).first { it.id == created.id }.canonicalName)
    }

    @Test
    fun renameExercise_archivesOldCanonicalNameDeduplicatesAndRejectsInvalidOrConflictingNames() = runTest {
        val vault = testVault()
        val firstId = ExerciseId("custom_first")
        val secondId = ExerciseId("custom_second")
        store.save(
            vault,
            listOf(
                ExerciseDefinition(
                    id = firstId,
                    canonicalName = "哑铃卧推 (平板)",
                    aliases = listOf("平板哑铃卧推", "DB Press"),
                    defaultBasis = WeightBasis.PER_SIDE,
                    defaultUnit = WeightUnit.KG,
                ),
                ExerciseDefinition(
                    id = secondId,
                    canonicalName = "杠铃深蹲",
                    aliases = listOf("后蹲 (标准)"),
                    defaultBasis = WeightBasis.TOTAL,
                    defaultUnit = WeightUnit.KG,
                ),
            ),
        )

        val blankErr = assertThrows(InvalidExerciseNameException::class.java) {
            runBlocking { store.renameExercise(vault, firstId, "   ") }
        }
        assertEquals(NameValidationError.Blank, blankErr.error)

        val tooLongErr = assertThrows(InvalidExerciseNameException::class.java) {
            runBlocking { store.renameExercise(vault, firstId, "1234567890123456789012345") }
        }
        assertEquals(NameValidationError.TooLong(ExerciseNameConstraints.MAX_LENGTH), tooLongErr.error)

        val invalidCharErr = assertThrows(InvalidExerciseNameException::class.java) {
            runBlocking { store.renameExercise(vault, firstId, "哑铃*卧推") }
        }
        assertEquals(NameValidationError.InvalidCharacters, invalidCharErr.error)

        val canonicalConflict = assertThrows(DuplicateExerciseNameException::class.java) {
            runBlocking { store.renameExercise(vault, firstId, "  杠铃深蹲  ") }
        }
        assertEquals("杠铃深蹲", canonicalConflict.exerciseName)

        val aliasConflict = assertThrows(DuplicateExerciseNameException::class.java) {
            runBlocking { store.renameExercise(vault, firstId, "  后蹲   （标准） ") }
        }
        assertEquals("后蹲 （标准）", aliasConflict.exerciseName)

        val afterFirstRename = store.renameExercise(vault, firstId, "  平板   哑铃卧推  ")
        val renamedFirst = afterFirstRename.first { it.id == firstId }
        assertEquals("平板 哑铃卧推", renamedFirst.canonicalName)
        assertEquals(listOf("平板哑铃卧推", "DB Press", "哑铃卧推 (平板)"), renamedFirst.aliases)

        val afterRenameToExistingAlias = store.renameExercise(vault, firstId, "  db   press ")
        val renamedToAlias = afterRenameToExistingAlias.first { it.id == firstId }
        assertEquals("db press", renamedToAlias.canonicalName)
        assertEquals(listOf("平板哑铃卧推", "哑铃卧推 (平板)", "平板 哑铃卧推"), renamedToAlias.aliases)

        val persisted = store.load(vault).first { it.id == firstId }
        assertEquals("db press", persisted.canonicalName)
        assertEquals(listOf("平板哑铃卧推", "哑铃卧推 (平板)", "平板 哑铃卧推"), persisted.aliases)
    }

    @Test
    fun addAliasAndRemoveAlias_handleIdempotencyConflictsAndNormalizedKeys() = runTest {
        val vault = testVault()
        val firstId = ExerciseId("custom_first")
        val secondId = ExerciseId("custom_second")
        store.save(
            vault,
            listOf(
                ExerciseDefinition(
                    id = firstId,
                    canonicalName = "哑铃卧推 (平板)",
                    aliases = listOf("DB Press"),
                    defaultBasis = WeightBasis.PER_SIDE,
                    defaultUnit = WeightUnit.KG,
                ),
                ExerciseDefinition(
                    id = secondId,
                    canonicalName = "高位下拉",
                    aliases = listOf("Lat Pulldown"),
                    defaultBasis = WeightBasis.TOTAL,
                    defaultUnit = WeightUnit.KG,
                ),
            ),
        )

        val invalidErr = assertThrows(InvalidExerciseNameException::class.java) {
            runBlocking { store.addAlias(vault, firstId, "bad*alias") }
        }
        assertEquals(NameValidationError.InvalidCharacters, invalidErr.error)

        val conflictCanonical = assertThrows(DuplicateExerciseNameException::class.java) {
            runBlocking { store.addAlias(vault, firstId, "  高位下拉 ") }
        }
        assertEquals("高位下拉", conflictCanonical.exerciseName)

        val conflictAlias = assertThrows(DuplicateExerciseNameException::class.java) {
            runBlocking { store.addAlias(vault, firstId, "  lat   pulldown  ") }
        }
        assertEquals("lat pulldown", conflictAlias.exerciseName)

        val emissions = CopyOnWriteArrayList<String>()
        val collector = launch(Dispatchers.Unconfined) {
            store.changes.collect { emissions.add(it) }
        }
        try {
            val idempotentCanonical = store.addAlias(vault, firstId, "  哑铃卧推   （平板） ")
            assertEquals(listOf("DB Press"), idempotentCanonical.first { it.id == firstId }.aliases)

            val idempotentAlias = store.addAlias(vault, firstId, "  db   press ")
            assertEquals(listOf("DB Press"), idempotentAlias.first { it.id == firstId }.aliases)
            assertTrue(emissions.isEmpty())

            val afterAdd = store.addAlias(vault, firstId, "  平板推举  (哑铃) ")
            assertEquals(listOf("DB Press", "平板推举 (哑铃)"), afterAdd.first { it.id == firstId }.aliases)
            assertEquals(1, emissions.size)

            val afterRemove = store.removeAlias(vault, firstId, "  平板推举   （哑铃） ")
            assertEquals(listOf("DB Press"), afterRemove.first { it.id == firstId }.aliases)
            assertEquals(2, emissions.size)

            val persisted = store.load(vault).first { it.id == firstId }
            assertEquals(listOf("DB Press"), persisted.aliases)
        } finally {
            collector.cancel()
        }
    }

    @Test
    fun mergeExercises_mergesCanonicalAndAliasesDeduplicatedAndRemovesSource() = runTest {
        val vault = testVault()
        val sourceId = ExerciseId("custom_source")
        val targetId = ExerciseId("custom_target")
        val otherId = ExerciseId("custom_other")
        store.save(
            vault,
            listOf(
                ExerciseDefinition(
                    id = sourceId,
                    canonicalName = "平板哑铃卧推",
                    aliases = listOf("DB Bench", "哑铃卧推 (平板)", "db   bench"),
                    defaultBasis = WeightBasis.PER_SIDE,
                    defaultUnit = WeightUnit.KG,
                ),
                ExerciseDefinition(
                    id = targetId,
                    canonicalName = "哑铃卧推 (平板)",
                    aliases = listOf("DB Bench"),
                    defaultBasis = WeightBasis.PER_SIDE,
                    defaultUnit = WeightUnit.KG,
                ),
                ExerciseDefinition(
                    id = otherId,
                    canonicalName = "杠铃深蹲",
                    aliases = emptyList(),
                    defaultBasis = WeightBasis.TOTAL,
                    defaultUnit = WeightUnit.KG,
                ),
            ),
        )

        val merged = store.mergeExercises(vault, sourceId, targetId)
        assertFalse(merged.any { it.id == sourceId })
        assertEquals(2, merged.size)

        val target = merged.first { it.id == targetId }
        assertEquals("哑铃卧推 (平板)", target.canonicalName)
        assertEquals(listOf("DB Bench", "平板哑铃卧推"), target.aliases)

        val persisted = store.load(vault)
        assertEquals(merged, persisted)
    }

    @Test
    fun deleteExercise_blocksPresetsAndReferencedIds_andDeletesUnreferencedCustom() = runTest {
        val vault = testVault()
        val presetId = ExerciseCatalogStore.presetExerciseIds().first()
        val customInUseId = ExerciseId("custom_in_use")
        val customUnusedId = ExerciseId("custom_unused")
        val seed = store.ensureInitialized(vault) + listOf(
            ExerciseDefinition(
                id = customInUseId,
                canonicalName = "自定义动作甲",
                aliases = emptyList(),
                defaultBasis = WeightBasis.TOTAL,
                defaultUnit = WeightUnit.KG,
            ),
            ExerciseDefinition(
                id = customUnusedId,
                canonicalName = "自定义动作乙",
                aliases = emptyList(),
                defaultBasis = WeightBasis.TOTAL,
                defaultUnit = WeightUnit.KG,
            ),
        )
        store.save(vault, seed)

        val presetErr = assertThrows(PresetExerciseDeletionException::class.java) {
            runBlocking { store.deleteExercise(vault, presetId, emptySet()) }
        }
        assertEquals(presetId, presetErr.exerciseId)

        val inUseErr = assertThrows(ExerciseInUseException::class.java) {
            runBlocking { store.deleteExercise(vault, customInUseId, setOf(customInUseId)) }
        }
        assertEquals(customInUseId, inUseErr.exerciseId)

        val afterDelete = store.deleteExercise(vault, customUnusedId, setOf(customInUseId))
        assertFalse(afterDelete.any { it.id == customUnusedId })
        assertTrue(afterDelete.any { it.id == customInUseId })
        assertTrue(afterDelete.any { it.id == presetId })

        val persisted = store.load(vault)
        assertFalse(persisted.any { it.id == customUnusedId })
    }

    @Test
    fun removeAlias_protectsOriginalPresetNameAfterPromotion() = runTest {
        val vault = testVault()
        val preset = ExerciseCatalogStore.DEFAULT_EXERCISES.first()
        store.ensureInitialized(vault)

        store.addAlias(vault, preset.id, "个人习惯叫法")
        val promoted = store.renameExercise(vault, preset.id, "个人习惯叫法")
            .first { it.id == preset.id }
        assertEquals("个人习惯叫法", promoted.canonicalName)
        assertTrue(promoted.aliases.contains(preset.canonicalName))

        val afterAttemptRemoveProtected = store.removeAlias(vault, preset.id, preset.canonicalName)
            .first { it.id == preset.id }
        assertTrue(afterAttemptRemoveProtected.aliases.contains(preset.canonicalName))

        store.addAlias(vault, preset.id, "临时别名")
        val afterRemoveNormal = store.removeAlias(vault, preset.id, "临时别名")
            .first { it.id == preset.id }
        assertFalse(afterRemoveNormal.aliases.contains("临时别名"))
        assertTrue(afterRemoveNormal.aliases.contains(preset.canonicalName))
    }
}
