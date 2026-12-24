package com.example.fitlog.core.vault

import com.example.fitlog.core.model.DiaryDate
import com.example.fitlog.core.model.ExerciseDefinition
import com.example.fitlog.core.model.ExerciseId
import com.example.fitlog.core.model.TrainingFocusPreset
import com.example.fitlog.core.model.TrainingTemplate
import com.example.fitlog.core.model.TrainingTemplateId
import com.example.fitlog.core.model.Vault
import com.example.fitlog.core.model.VaultId
import com.example.fitlog.core.model.WeightBasis
import com.example.fitlog.core.model.WeightUnit
import com.example.fitlog.core.model.normalizeLookupKey
import java.io.File
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class VaultUnmatchedScannerTest {
    @get:Rule
    val tempFolder = TemporaryFolder()

    private val diaryFileStore = DiaryFileStore()
    private val scanner = VaultUnmatchedScanner(diaryFileStore)

    private fun testVault(): Vault = Vault(
        id = VaultId("scanner-vault"),
        rootPath = tempFolder.root.absolutePath,
    )

    @Test
    fun scan_aggregatesSortsUnmatchedItemsAndLeavesVaultFilesByteForByteUnchanged() = runTest {
        val vault = testVault()
        val catalog = listOf(
            ExerciseDefinition(
                id = ExerciseId("bench_press"),
                canonicalName = "杠铃卧推",
                aliases = listOf("平板杠铃卧推", "Barbell Bench (Flat)"),
                defaultBasis = WeightBasis.TOTAL,
                defaultUnit = WeightUnit.KG,
            ),
            ExerciseDefinition(
                id = ExerciseId("pull_up"),
                canonicalName = "引体向上",
                aliases = listOf("自重引体"),
                defaultBasis = WeightBasis.BODYWEIGHT,
                defaultUnit = WeightUnit.KG,
            ),
        )
        val templates = listOf(
            TrainingTemplate(
                id = TrainingTemplateId("t_chest"),
                name = "胸肌与三头",
                aliases = listOf("胸三头 (旧)"),
                exerciseIds = listOf(ExerciseId("bench_press")),
            ),
            TrainingTemplate(
                id = TrainingTemplateId("t_back"),
                name = "背部与二头",
                aliases = listOf("拉背日"),
                exerciseIds = listOf(ExerciseId("pull_up")),
            ),
        )

        val filesContent = linkedMapOf(
            "2026-04-01.md" to """
                ---
                tags:
                  - 胸肌与三头
                ---
                <!-- fitlog:workout:start -->
                - **杠铃卧推**：60kg 3×10
                - **Barbell   Bench （Flat）**：65kg 2×8
                - **史密斯卧推 (上斜)**：40kg 3×10
                - **旧动作甲**：20kg 3×12
                <!-- fitlog:workout:end -->
            """.trimIndent() + "\n",
            "2026-04-02.md" to """
                ---
                tags:
                  - 胸三头  （旧）
                ---
                <!-- fitlog:workout:start -->
                - **平板杠铃卧推**：70kg 3×8
                - **史密斯卧推   （上斜）**：45kg 3×10
                - **旧动作乙**：15kg 3×15
                <!-- fitlog:workout:end -->
            """.trimIndent() + "\n",
            "2026-04-03.md" to """
                ---
                tags:
                  - ${TrainingFocusPreset.REST.tag}
                ---
                - 今天彻底休息
            """.trimIndent() + "\n",
            "2026-04-04.md" to """
                ---
                tags:
                  - 历史部位 (A)
                ---
                <!-- fitlog:workout:start -->
                - **自重引体**：自重 3×8
                - **史密斯卧推  (上斜)**：50kg 3×8
                <!-- fitlog:workout:end -->
            """.trimIndent() + "\n",
            "2026-04-05.md" to """
                ---
                tags:
                  - 历史部位  （a）
                ---
                <!-- fitlog:workout:start -->
                - **旧动作丙**：30kg 3×10
                <!-- fitlog:workout:end -->
            """.trimIndent() + "\n",
            "2026-04-06.md" to """
                ---
                tags:
                  - 临时加练
                ---
                <!-- fitlog:workout:start -->
                - **旧动作甲**：25kg 3×10
                <!-- fitlog:workout:end -->
            """.trimIndent() + "\n",
            "2026-04-07.md" to """
                ---
                tags:
                  - 零星标签
                ---
                <!-- fitlog:workout:start -->
                - **引体向上**：自重 4×8
                <!-- fitlog:workout:end -->
            """.trimIndent() + "\n",
        )

        val beforeBytes = LinkedHashMap<String, ByteArray>()
        for ((fileName, content) in filesContent) {
            val file = File(tempFolder.root, fileName)
            file.writeText(content, Charsets.UTF_8)
            beforeBytes[fileName] = file.readBytes()
        }
        val beforeFileNames = tempFolder.root.listFiles().orEmpty().map { it.name }.sorted()

        val report = scanner.scan(vault, catalog, templates)

        assertEquals(filesContent.size, report.scannedDiaryCount)

        assertEquals(
            listOf(
                UnmatchedVaultItem(
                    rawName = "史密斯卧推  (上斜)",
                    normalizedKey = normalizeLookupKey("史密斯卧推 (上斜)"),
                    occurrenceCount = 3,
                    latestDate = DiaryDate("2026-04-04"),
                ),
                UnmatchedVaultItem(
                    rawName = "旧动作甲",
                    normalizedKey = normalizeLookupKey("旧动作甲"),
                    occurrenceCount = 2,
                    latestDate = DiaryDate("2026-04-06"),
                ),
                UnmatchedVaultItem(
                    rawName = "旧动作丙",
                    normalizedKey = normalizeLookupKey("旧动作丙"),
                    occurrenceCount = 1,
                    latestDate = DiaryDate("2026-04-05"),
                ),
                UnmatchedVaultItem(
                    rawName = "旧动作乙",
                    normalizedKey = normalizeLookupKey("旧动作乙"),
                    occurrenceCount = 1,
                    latestDate = DiaryDate("2026-04-02"),
                ),
            ),
            report.unmatchedExercises,
        )

        assertEquals(
            listOf(
                UnmatchedVaultItem(
                    rawName = "历史部位  （a）",
                    normalizedKey = normalizeLookupKey("历史部位 (A)"),
                    occurrenceCount = 2,
                    latestDate = DiaryDate("2026-04-05"),
                ),
                UnmatchedVaultItem(
                    rawName = "零星标签",
                    normalizedKey = normalizeLookupKey("零星标签"),
                    occurrenceCount = 1,
                    latestDate = DiaryDate("2026-04-07"),
                ),
                UnmatchedVaultItem(
                    rawName = "临时加练",
                    normalizedKey = normalizeLookupKey("临时加练"),
                    occurrenceCount = 1,
                    latestDate = DiaryDate("2026-04-06"),
                ),
            ),
            report.unmatchedFocusTags,
        )

        val afterFileNames = tempFolder.root.listFiles().orEmpty().map { it.name }.sorted()
        assertEquals(beforeFileNames, afterFileNames)
        for ((fileName, expectedBytes) in beforeBytes) {
            val actualBytes = File(tempFolder.root, fileName).readBytes()
            assertArrayEquals("File $fileName was modified by scan()", expectedBytes, actualBytes)
        }
    }

    @Test
    fun scan_skipsUnresolvableInvalidExerciseAndFocusNames() = runTest {
        val vault = testVault()
        val invalidFocusTag = "这是一个超过十六个字符限制的非法训练标签名称"
        val invalidExerciseName = "这是一个非常非常非常非常非常超过二十四个字符的动作名称"
        val diaryContent = """
            ---
            tags:
              - $invalidFocusTag
            ---
            <!-- fitlog:workout:start -->
            - **$invalidExerciseName**：60kg 3×10
            <!-- fitlog:workout:end -->
        """.trimIndent() + "\n"
        File(tempFolder.root, "2026-04-10.md").writeText(diaryContent, Charsets.UTF_8)

        val report = scanner.scan(vault, emptyList(), emptyList())

        assertTrue(report.unmatchedFocusTags.isEmpty())
        assertTrue(report.unmatchedExercises.isEmpty())
    }
}
