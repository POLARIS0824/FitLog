package com.example.fitlog.core.vault

import com.example.fitlog.core.model.ExerciseDefinition
import com.example.fitlog.core.model.ExerciseId
import com.example.fitlog.core.model.Vault
import com.example.fitlog.core.model.VaultId
import com.example.fitlog.core.model.WeightBasis
import com.example.fitlog.core.model.WeightUnit
import java.io.File
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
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
}
