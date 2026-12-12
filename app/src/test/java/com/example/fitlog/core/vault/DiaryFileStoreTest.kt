package com.example.fitlog.core.vault

import com.example.fitlog.core.model.DiaryDate
import com.example.fitlog.core.model.DiaryDraft
import com.example.fitlog.core.model.ExerciseEntry
import com.example.fitlog.core.model.ExerciseId
import com.example.fitlog.core.model.Load
import com.example.fitlog.core.model.RepsSpec
import com.example.fitlog.core.model.SetGroup
import com.example.fitlog.core.model.TrainingFocus
import com.example.fitlog.core.model.Vault
import com.example.fitlog.core.model.VaultId
import java.io.File
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class DiaryFileStoreTest {
    @get:Rule
    val tempFolder = TemporaryFolder()

    private val store = DiaryFileStore()

    private fun testVault(): Vault = Vault(
        id = VaultId("test-vault"),
        rootPath = tempFolder.root.absolutePath,
    )

    @Test
    fun listDiaries_sortsDescendingAndIgnoresNonDateFilesAndSubdirs() = runTest {
        val vault = testVault()
        File(tempFolder.root, "2026-03-01.md").writeText("旧记录")
        File(tempFolder.root, "2026-04-10.md").writeText("最新记录")
        File(tempFolder.root, "2026-03-15.md").writeText("中间记录")
        File(tempFolder.root, "README.md").writeText("说明")
        File(tempFolder.root, "2026-02-30.md").writeText("非法日期")
        File(tempFolder.root, "2026-4-1.md").writeText("非两位月日")
        File(tempFolder.root, "2026-04-11.txt").writeText("非markdown")

        val nestedDir = File(tempFolder.root, "2026-04").apply { mkdirs() }
        File(nestedDir, "2026-04-12.md").writeText("子目录文件应忽略")
        File(tempFolder.root, "2026-04-13.md").mkdirs()

        val entries = store.listDiaries(vault)

        assertEquals(
            listOf(
                DiaryDate("2026-04-10"),
                DiaryDate("2026-03-15"),
                DiaryDate("2026-03-01"),
            ),
            entries.map { it.date },
        )
        assertEquals("2026-04-10.md", entries.first().fileName)
        assertEquals(File(tempFolder.root, "2026-04-10.md").absolutePath, entries.first().absolutePath)
        assertTrue(entries.first().sizeBytes > 0L)
    }

    @Test
    fun listDiaries_skipsFrontmatterStripsMarkdownPrefixesAndTruncatesPreview() = runTest {
        val vault = testVault()
        File(tempFolder.root, "2026-04-01.md").writeText(
            """
            ---
            tags: [chest, triceps]
            date: 2026-04-01
            ---

            ## 胸背训练

            - 哑铃平板卧推 20kg x 10
            * 高位下拉 50kg x 12
            """.trimIndent(),
        )
        val longLine = "A".repeat(150)
        File(tempFolder.root, "2026-04-02.md").writeText("* $longLine")

        val entries = store.listDiaries(vault)

        assertEquals(2, entries.size)
        val longEntry = entries[0]
        assertEquals(DiaryDate("2026-04-02"), longEntry.date)
        assertTrue(longEntry.preview.length <= 120)
        assertTrue(longEntry.preview.endsWith("…"))

        val frontmatterEntry = entries[1]
        assertEquals(DiaryDate("2026-04-01"), frontmatterEntry.date)
        assertEquals("胸背训练 哑铃平板卧推 20kg x 10", frontmatterEntry.preview)
        assertFalse(frontmatterEntry.preview.contains("tags:"))
    }

    @Test
    fun writeAtomicAndReadRaw_roundTripAndOverwriteCleanly() = runTest {
        val vault = testVault()
        val date = DiaryDate("2026-04-05")

        assertNull(store.readRaw(vault, date))

        val initial = "# 2026-04-05\n- 哑铃平板卧推 15kg 4x12\n"
        val written = store.writeAtomic(vault, date, initial)
        assertTrue(written.isFile)
        assertEquals(initial, store.readRaw(vault, date))

        val updated = "# 2026-04-05\n- 哑铃平板卧推 17.5kg 4x10\n- 面拉 25kg 3x15\n"
        store.writeAtomic(vault, date, updated)
        assertEquals(updated, store.readRaw(vault, date))

        val leftoverTmp = tempFolder.root.listFiles().orEmpty().filter { it.name.endsWith(".tmp") }
        assertTrue(leftoverTmp.isEmpty())
    }

    @Test
    fun diaryDate_rejectsInvalidFormatsAndDates() {
        assertThrows(IllegalArgumentException::class.java) { DiaryDate("2026-4-1") }
        assertThrows(IllegalArgumentException::class.java) { DiaryDate("2026-02-30") }
        assertThrows(IllegalArgumentException::class.java) { DiaryDate("not-a-date") }
        assertEquals("2026-04-01", DiaryDate("2026-04-01").iso)
    }

    @Test
    fun saveDraft_createsFreshDiaryFileAtomically() = runTest {
        val vault = testVault()
        val date = DiaryDate("2026-04-12")
        val draft = DiaryDraft(
            date = date,
            focus = TrainingFocus.CHEST_TRICEPS,
            note = "状态良好",
            exercises = listOf(
                ExerciseEntry(
                    localId = "e1",
                    exerciseId = ExerciseId("bench_press"),
                    canonicalName = "杠铃卧推",
                    groups = listOf(SetGroup(Load.Weighted(45.0), 4, RepsSpec.Uniform(8))),
                ),
            ),
        )

        val file = store.saveDraft(vault, draft, overwriteIfOwned = false)

        assertTrue(file.isFile)
        assertEquals(
            """
            ---
            tags:
              - 胸肌与三头
            ---

            - 状态良好
            <!-- fitlog:workout:start -->
            - **杠铃卧推**：45kg 4×8
            <!-- fitlog:workout:end -->
            """.trimIndent() + "\n",
            store.readRaw(vault, date),
        )
    }

    @Test
    fun saveDraft_whenFileExistsAndNotOwned_mergesWithoutOverwritingExternalProse() = runTest {
        val vault = testVault()
        val date = DiaryDate("2026-04-13")
        val externalContent = """
            ---
            tags:
              - custom
            ---

            外部手写正文，必须保留。
            - **杠铃卧推**：45kg 4×8
        """.trimIndent() + "\n"
        store.writeAtomic(vault, date, externalContent)

        val draft = DiaryDraft(
            date = date,
            focus = TrainingFocus.CHEST_TRICEPS,
            note = "补记备注",
            exercises = listOf(
                ExerciseEntry(
                    localId = "e1",
                    exerciseId = ExerciseId("bench_press"),
                    canonicalName = "杠铃卧推",
                    groups = listOf(SetGroup(Load.Weighted(45.0), 4, RepsSpec.Uniform(8))),
                ),
                ExerciseEntry(
                    localId = "e2",
                    exerciseId = ExerciseId("dips"),
                    canonicalName = "双杠臂屈伸",
                    groups = listOf(SetGroup(Load.Bodyweight, 3, RepsSpec.Uniform(8))),
                ),
            ),
        )

        store.saveDraft(vault, draft, overwriteIfOwned = false)

        assertEquals(
            externalContent + "- 补记备注\n- **双杠臂屈伸**：自重 3×8\n",
            store.readRaw(vault, date),
        )
    }

    @Test
    fun saveDraft_whenFileExistsAndOwned_overwritesWithFormattedDraft() = runTest {
        val vault = testVault()
        val date = DiaryDate("2026-04-14")
        store.writeAtomic(vault, date, "- 旧草稿\n")

        val updatedDraft = DiaryDraft(
            date = date,
            focus = TrainingFocus.BACK_BICEPS,
            exercises = listOf(
                ExerciseEntry(
                    localId = "e1",
                    exerciseId = ExerciseId("pull_up"),
                    canonicalName = "引体向上",
                    groups = listOf(SetGroup(Load.Bodyweight, 4, RepsSpec.Uniform(6))),
                ),
            ),
        )

        store.saveDraft(vault, updatedDraft, overwriteIfOwned = true)

        assertEquals(
            """
            ---
            tags:
              - 背部与二头
            ---

            <!-- fitlog:workout:start -->
            - **引体向上**：自重 4×6
            <!-- fitlog:workout:end -->
            """.trimIndent() + "\n",
            store.readRaw(vault, date),
        )
    }

    @Test
    fun appendReview_appendsDatedReflectionWithoutAlteringExistingContent() = runTest {
        val vault = testVault()
        val targetDate = DiaryDate("2026-04-10")
        val reviewDate = DiaryDate("2026-04-18")
        val original = "# 2026-04-10\n- **深蹲**：80kg 4×6"
        store.writeAtomic(vault, targetDate, original)

        store.appendReview(vault, targetDate, reviewDate, "核心更稳了")

        assertEquals(
            "$original\n- 回顾（2026-04-18）：核心更稳了\n",
            store.readRaw(vault, targetDate),
        )

        val missingDate = DiaryDate("2026-04-11")
        store.appendReview(vault, missingDate, reviewDate, "补记当天感受")
        assertEquals(
            "- 回顾（2026-04-18）：补记当天感受\n",
            store.readRaw(vault, missingDate),
        )
    }

    @Test
    fun saveDraft_rejectsEmptyDraftAndDoesNotCreateZeroByteFile() = runTest {
        val vault = testVault()
        val date = DiaryDate("2026-04-15")
        val emptyNoteOnly = DiaryDraft(date = date, focus = null)

        val thrown = try {
            store.saveDraft(vault, emptyNoteOnly, overwriteIfOwned = false)
            false
        } catch (_: IllegalArgumentException) {
            true
        }

        assertTrue(thrown)
        assertFalse(File(tempFolder.root, "2026-04-15.md").exists())
    }

    @Test
    fun listDiaries_ignoresZeroByteAndWhitespaceOnlyFiles() = runTest {
        val vault = testVault()
        File(tempFolder.root, "2026-04-15.md").writeText("")
        File(tempFolder.root, "2026-04-16.md").writeText("   \n\t\n")
        File(tempFolder.root, "2026-04-17.md").writeText("---\ntags:\n  - 休息日\n---\n")

        val entries = store.listDiaries(vault)

        assertEquals(listOf(DiaryDate("2026-04-17")), entries.map { it.date })
    }
}
