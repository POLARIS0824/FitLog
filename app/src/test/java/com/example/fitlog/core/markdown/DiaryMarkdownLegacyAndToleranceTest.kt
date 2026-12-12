package com.example.fitlog.core.markdown

import com.example.fitlog.core.model.DiaryDate
import com.example.fitlog.core.model.ExerciseEntry
import com.example.fitlog.core.model.ExerciseId
import com.example.fitlog.core.model.Load
import com.example.fitlog.core.model.RepsSpec
import com.example.fitlog.core.model.SetGroup
import com.example.fitlog.core.model.WeightBasis
import com.example.fitlog.core.model.WeightUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DiaryMarkdownLegacyAndToleranceTest {

    private val testDate = DiaryDate("2026-12-11")

    private val legacyDocument = """
        # 胸日记录

        今天状态不错，先热身 10 分钟。

        - **杠铃卧推**：60kg 3×8

        组间稍微多歇了一会儿。

        - **哑铃上斜卧推**：20kg 4×8

        ## 总结

        - 回顾（2026-12-12）：恢复得很好
    """.trimIndent() + "\n"

    @Test
    fun legacyInPlacePatch_modifyingExerciseReplacesOnlyThatLineAndPreservesOrderWithoutSentinels() {
        val parsed = DiaryMarkdownParser.parse(testDate, legacyDocument)
        assertEquals(2, parsed.exercises.size)

        val updatedExercises = parsed.exercises.mapIndexed { index, entry ->
            if (index == 0) {
                entry.copy(
                    groups = listOf(
                        SetGroup(
                            load = Load.Weighted(65.0, WeightUnit.KG, WeightBasis.TOTAL),
                            sets = 4,
                            reps = RepsSpec.Uniform(6),
                        ),
                    ),
                )
            } else {
                entry
            }
        }
        val formatted = DiaryMarkdownFormatter.formatDraft(parsed.copy(exercises = updatedExercises))

        assertFalse(formatted.contains(DiaryMarkdownFormatter.WORKOUT_START_MARKER))
        assertFalse(formatted.contains(DiaryMarkdownFormatter.WORKOUT_END_MARKER))
        assertFalse(formatted.contains("60kg 3×8"))

        val expectedOrder = listOf(
            "# 胸日记录",
            "今天状态不错，先热身 10 分钟。",
            "- **杠铃卧推**：65kg 4×6",
            "组间稍微多歇了一会儿。",
            "- **哑铃上斜卧推**：20kg 4×8",
            "## 总结",
            "- 回顾（2026-12-12）：恢复得很好",
        )
        assertContainsInOrder(formatted, expectedOrder)
    }

    @Test
    fun legacyInPlacePatch_addingExerciseInsertsAfterLastExerciseBeforeTrailingSectionsWithoutSentinels() {
        val parsed = DiaryMarkdownParser.parse(testDate, legacyDocument)
        val added = ExerciseEntry(
            localId = "added-1",
            exerciseId = ExerciseId("cable_pushdown"),
            canonicalName = "绳索下拉",
            groups = listOf(
                SetGroup(
                    load = Load.Weighted(30.0, WeightUnit.KG, WeightBasis.TOTAL),
                    sets = 3,
                    reps = RepsSpec.Uniform(12),
                ),
            ),
        )

        val formatted = DiaryMarkdownFormatter.formatDraft(
            parsed.copy(exercises = parsed.exercises + added),
        )

        assertFalse(formatted.contains(DiaryMarkdownFormatter.WORKOUT_START_MARKER))
        assertFalse(formatted.contains(DiaryMarkdownFormatter.WORKOUT_END_MARKER))

        val expectedOrder = listOf(
            "# 胸日记录",
            "今天状态不错，先热身 10 分钟。",
            "- **杠铃卧推**：60kg 3×8",
            "组间稍微多歇了一会儿。",
            "- **哑铃上斜卧推**：20kg 4×8",
            "- **绳索下拉**：30kg 3×12",
            "## 总结",
            "- 回顾（2026-12-12）：恢复得很好",
        )
        assertContainsInOrder(formatted, expectedOrder)

        val nonBlankLines = formatted.lines().map { it.trim() }.filter { it.isNotEmpty() }
        val lastExistingIdx = nonBlankLines.indexOf("- **哑铃上斜卧推**：20kg 4×8")
        val addedIdx = nonBlankLines.indexOf("- **绳索下拉**：30kg 3×12")
        assertEquals(lastExistingIdx + 1, addedIdx)
    }

    @Test
    fun legacyInPlacePatch_deletingExerciseRemovesOnlyThatLineAndKeepsOthersInPlace() {
        val parsed = DiaryMarkdownParser.parse(testDate, legacyDocument)
        val remaining = parsed.exercises.drop(1)

        val formatted = DiaryMarkdownFormatter.formatDraft(parsed.copy(exercises = remaining))

        assertFalse(formatted.contains(DiaryMarkdownFormatter.WORKOUT_START_MARKER))
        assertFalse(formatted.contains(DiaryMarkdownFormatter.WORKOUT_END_MARKER))
        assertFalse(formatted.contains("杠铃卧推"))

        val expectedOrder = listOf(
            "# 胸日记录",
            "今天状态不错，先热身 10 分钟。",
            "组间稍微多歇了一会儿。",
            "- **哑铃上斜卧推**：20kg 4×8",
            "## 总结",
            "- 回顾（2026-12-12）：恢复得很好",
        )
        assertContainsInOrder(formatted, expectedOrder)
    }

    @Test
    fun failSafeParse_partiallyInvalidExerciseLineIsNotPartiallyParsedAndPreservedWithWarning() {
        val badLine = "- **杠铃卧推**：60kg 3×8 + 未知格式段"
        val raw = """
            # 训练记录

            $badLine
            - **哑铃上斜卧推**：20kg 4×8
        """.trimIndent() + "\n"

        val parsed = DiaryMarkdownParser.parse(testDate, raw)

        assertEquals(1, parsed.exercises.size)
        assertEquals("哑铃上斜卧推", parsed.exercises.single().canonicalName)
        assertTrue(parsed.parseWarnings.any { it.rawLine.contains("杠铃卧推") })

        val roundTripped = DiaryMarkdownFormatter.formatDraft(parsed)
        assertTrue(roundTripped.contains(badLine))
        assertTrue(roundTripped.contains("- **哑铃上斜卧推**：20kg 4×8"))
    }

    @Test
    fun failSafeParse_completelyMalformedExerciseLineIsPreservedVerbatimOnRoundTrip() {
        val malformedLine = "- **面拉**：今天状态不行没计数"
        val raw = """
            # 肩部恢复

            $malformedLine
        """.trimIndent() + "\n"

        val parsed = DiaryMarkdownParser.parse(testDate, raw)

        assertTrue(parsed.exercises.isEmpty())
        assertTrue(parsed.parseWarnings.any { it.rawLine.contains("面拉") })

        val roundTripped = DiaryMarkdownFormatter.formatDraft(parsed)
        assertTrue(roundTripped.contains(malformedLine))
    }

    @Test
    fun tolerance_parsesEmojiAndUnicodeMultiplicationSigns() {
        val raw = """
            - **面拉**：18kg 3✖️12
            - **面拉**：18kg 3✖12
            - **面拉**：18kg 3✕12
        """.trimIndent() + "\n"

        val parsed = DiaryMarkdownParser.parse(testDate, raw)

        assertEquals(3, parsed.exercises.size)
        assertTrue(parsed.parseWarnings.isEmpty())
        val expectedGroup = SetGroup(
            load = Load.Weighted(18.0, WeightUnit.KG, WeightBasis.TOTAL),
            sets = 3,
            reps = RepsSpec.Uniform(12),
        )
        parsed.exercises.forEach { entry ->
            assertEquals("面拉", entry.canonicalName)
            assertEquals(listOf(expectedGroup), entry.groups)
        }
    }

    @Test
    fun tolerance_parsesSpaceVariationsAndPreservesBodyweightAddedPlus() {
        val raw = """
            - **哑铃卧推**：22.5 kg 4×8
            - **哑铃飞鸟**：22.5kg4×8
            - **杠铃卧推**：60kg 3×8+70kg 2×5
            - **引体向上**：自重+10kg 3×8 + 自重+15kg 2×5
        """.trimIndent() + "\n"

        val parsed = DiaryMarkdownParser.parse(testDate, raw)

        assertEquals(4, parsed.exercises.size)
        assertTrue(parsed.parseWarnings.isEmpty())

        assertEquals(
            listOf(SetGroup(Load.Weighted(22.5, WeightUnit.KG, WeightBasis.TOTAL), 4, RepsSpec.Uniform(8))),
            parsed.exercises[0].groups,
        )
        assertEquals(
            listOf(SetGroup(Load.Weighted(22.5, WeightUnit.KG, WeightBasis.TOTAL), 4, RepsSpec.Uniform(8))),
            parsed.exercises[1].groups,
        )
        assertEquals(
            listOf(
                SetGroup(Load.Weighted(60.0, WeightUnit.KG, WeightBasis.TOTAL), 3, RepsSpec.Uniform(8)),
                SetGroup(Load.Weighted(70.0, WeightUnit.KG, WeightBasis.TOTAL), 2, RepsSpec.Uniform(5)),
            ),
            parsed.exercises[2].groups,
        )
        assertEquals(
            listOf(
                SetGroup(Load.Weighted(10.0, WeightUnit.KG, WeightBasis.ADDED), 3, RepsSpec.Uniform(8)),
                SetGroup(Load.Weighted(15.0, WeightUnit.KG, WeightBasis.ADDED), 2, RepsSpec.Uniform(5)),
            ),
            parsed.exercises[3].groups,
        )
    }

    @Test
    fun tolerance_parsesAlternativeBulletAndColonVariations() {
        val raw = """
            * **杠铃深蹲**: 80kg 4×6
            + **传统硬拉**：100kg 3×5
        """.trimIndent() + "\n"

        val parsed = DiaryMarkdownParser.parse(testDate, raw)

        assertEquals(2, parsed.exercises.size)
        assertTrue(parsed.parseWarnings.isEmpty())

        assertEquals("杠铃深蹲", parsed.exercises[0].canonicalName)
        assertEquals(
            listOf(SetGroup(Load.Weighted(80.0, WeightUnit.KG, WeightBasis.TOTAL), 4, RepsSpec.Uniform(6))),
            parsed.exercises[0].groups,
        )

        assertEquals("传统硬拉", parsed.exercises[1].canonicalName)
        assertEquals(
            listOf(SetGroup(Load.Weighted(100.0, WeightUnit.KG, WeightBasis.TOTAL), 3, RepsSpec.Uniform(5))),
            parsed.exercises[1].groups,
        )
    }

    @Test
    fun tolerance_parsesLoadPrefixSynonyms() {
        val raw = """
            - **哑铃划船**：每边 15kg 3×10
            - **单臂推举**：单手 15kg 3×10
            - **俯卧撑**：徒手 4×10
            - **器械引体**：减重 20kg 3×8
        """.trimIndent() + "\n"

        val parsed = DiaryMarkdownParser.parse(testDate, raw)

        assertEquals(4, parsed.exercises.size)
        assertTrue(parsed.parseWarnings.isEmpty())

        assertEquals(
            listOf(SetGroup(Load.Weighted(15.0, WeightUnit.KG, WeightBasis.PER_SIDE), 3, RepsSpec.Uniform(10))),
            parsed.exercises[0].groups,
        )
        assertEquals(
            listOf(SetGroup(Load.Weighted(15.0, WeightUnit.KG, WeightBasis.PER_SIDE), 3, RepsSpec.Uniform(10))),
            parsed.exercises[1].groups,
        )
        assertEquals(
            listOf(SetGroup(Load.Bodyweight, 4, RepsSpec.Uniform(10))),
            parsed.exercises[2].groups,
        )
        assertEquals(
            listOf(SetGroup(Load.Weighted(20.0, WeightUnit.KG, WeightBasis.ASSISTED), 3, RepsSpec.Uniform(8))),
            parsed.exercises[3].groups,
        )
    }

    @Test
    fun goldenFixture_diaryExampleExtractsAllFourExercisesAndPreservesOtherLines() {
        val raw = """
            - 文件名为 YYYY-MM-DD
            - **面拉**：18kg 3✖️12
            - **哑铃平板卧推**：22.5kg 4✖️8
            - **哑铃上斜卧推**：17.5kg 4✖️8
            - **绳索下拉**：30kg 3✖️12
            - Something else
        """.trimIndent()

        val parsed = DiaryMarkdownParser.parse(testDate, raw)

        assertTrue(parsed.parseWarnings.isEmpty())
        assertEquals(4, parsed.exercises.size)

        assertEquals("面拉", parsed.exercises[0].canonicalName)
        assertEquals(
            listOf(SetGroup(Load.Weighted(18.0, WeightUnit.KG, WeightBasis.TOTAL), 3, RepsSpec.Uniform(12))),
            parsed.exercises[0].groups,
        )

        assertEquals("哑铃平板卧推", parsed.exercises[1].canonicalName)
        assertEquals(
            listOf(SetGroup(Load.Weighted(22.5, WeightUnit.KG, WeightBasis.TOTAL), 4, RepsSpec.Uniform(8))),
            parsed.exercises[1].groups,
        )

        assertEquals("哑铃上斜卧推", parsed.exercises[2].canonicalName)
        assertEquals(
            listOf(SetGroup(Load.Weighted(17.5, WeightUnit.KG, WeightBasis.TOTAL), 4, RepsSpec.Uniform(8))),
            parsed.exercises[2].groups,
        )

        assertEquals("绳索下拉", parsed.exercises[3].canonicalName)
        assertEquals(
            listOf(SetGroup(Load.Weighted(30.0, WeightUnit.KG, WeightBasis.TOTAL), 3, RepsSpec.Uniform(12))),
            parsed.exercises[3].groups,
        )

        val formatted = DiaryMarkdownFormatter.formatDraft(parsed)
        assertTrue(formatted.contains("- Something else"))
        assertTrue(formatted.contains("- 文件名为 YYYY-MM-DD"))
    }

    @Test
    fun externalBulletLists_indentedSubItemsTasksAndHeadingBulletsAreNotAbsorbedIntoNote() {
        val raw = """
            ---
            tags:
              - 胸肌与三头
            ---

            - 赛前肩袖热身
              - 缩进子项不应进入备注
            - [ ] 练后拉伸
            - [x] 补充蛋白质
            - [X] 喝够水

            <!-- fitlog:workout:start -->
            - **杠铃卧推**：60kg 3×8
            <!-- fitlog:workout:end -->

            ## 复盘
            - 标题下的普通列表项不应进入备注
              - 标题下的缩进子项
            - [ ] 明天继续加油
        """.trimIndent() + "\n"

        val parsed = DiaryMarkdownParser.parse(testDate, raw)
        assertEquals("赛前肩袖热身", parsed.note)
        assertEquals(1, parsed.exercises.size)

        // Clearing note must only remove the managed top-level note, preserving all external lists verbatim
        val clearedNoteMarkdown = DiaryMarkdownFormatter.formatDraft(parsed.copy(note = ""))
        assertFalse(clearedNoteMarkdown.contains("- 赛前肩袖热身"))
        assertTrue(clearedNoteMarkdown.contains("  - 缩进子项不应进入备注"))
        assertTrue(clearedNoteMarkdown.contains("- [ ] 练后拉伸"))
        assertTrue(clearedNoteMarkdown.contains("- [x] 补充蛋白质"))
        assertTrue(clearedNoteMarkdown.contains("- [X] 喝够水"))
        assertTrue(clearedNoteMarkdown.contains("## 复盘"))
        assertTrue(clearedNoteMarkdown.contains("- 标题下的普通列表项不应进入备注"))
        assertTrue(clearedNoteMarkdown.contains("  - 标题下的缩进子项"))
        assertTrue(clearedNoteMarkdown.contains("- [ ] 明天继续加油"))

        // Updating note must not move or duplicate external lists
        val editedNoteMarkdown = DiaryMarkdownFormatter.formatDraft(parsed.copy(note = "改为动态热身"))
        val expectedOrder = listOf(
            "- 改为动态热身",
            "  - 缩进子项不应进入备注",
            "- [ ] 练后拉伸",
            "- [x] 补充蛋白质",
            "- [X] 喝够水",
            "<!-- fitlog:workout:start -->",
            "- **杠铃卧推**：60kg 3×8",
            "<!-- fitlog:workout:end -->",
            "## 复盘",
            "- 标题下的普通列表项不应进入备注",
            "  - 标题下的缩进子项",
            "- [ ] 明天继续加油",
        )
        assertContainsInOrder(editedNoteMarkdown, expectedOrder)
    }

    private fun assertContainsInOrder(text: String, expectedSubstrings: List<String>) {
        var cursor = 0
        for (expected in expectedSubstrings) {
            val found = text.indexOf(expected, startIndex = cursor)
            assertTrue(
                "Expected '$expected' after index $cursor in:\n$text",
                found >= 0,
            )
            cursor = found + expected.length
        }
    }
}
