package com.example.fitlog.core.vault

import com.example.fitlog.core.model.DiaryDate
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
}
