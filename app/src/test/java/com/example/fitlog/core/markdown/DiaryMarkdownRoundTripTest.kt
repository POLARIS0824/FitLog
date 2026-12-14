package com.example.fitlog.core.markdown

import com.example.fitlog.core.model.DiaryDate
import com.example.fitlog.core.model.DiaryDraft
import com.example.fitlog.core.model.ExerciseEntry
import com.example.fitlog.core.model.ExerciseId
import com.example.fitlog.core.model.Load
import com.example.fitlog.core.model.RepsSpec
import com.example.fitlog.core.model.SetGroup
import com.example.fitlog.core.model.TrainingFocus
import com.example.fitlog.core.model.WeightBasis
import com.example.fitlog.core.model.WeightUnit
import com.example.fitlog.core.vault.ExerciseCatalogStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DiaryMarkdownRoundTripTest {

    private val catalog = ExerciseCatalogStore.DEFAULT_EXERCISES

    @Test
    fun freshDraftWithExercises_wrapsExercisesInSentinelMarkersAndRoundTripsIdempotently() {
        val date = DiaryDate("2026-12-11")
        val original = DiaryDraft(
            date = date,
            focus = TrainingFocus.CHEST_TRICEPS,
            mood = "状态不错",
            note = "肩袖热身 10 分钟\n组间控制 90 秒",
            exercises = listOf(
                ExerciseEntry(
                    localId = "ex-1",
                    exerciseId = ExerciseId("barbell_bench_press"),
                    canonicalName = "杠铃卧推",
                    groups = listOf(
                        SetGroup(Load.Weighted(60.0), sets = 3, reps = RepsSpec.Uniform(8)),
                        SetGroup(Load.Weighted(70.0), sets = 2, reps = RepsSpec.Uniform(5)),
                    ),
                ),
            ),
            extraTags = listOf("健身日记", "冬季增肌"),
            extraFrontmatterLines = listOf("cssclasses: wide"),
            preservedExternalLines = listOf("- 回顾（2026-12-12）：胸肌泵感很好"),
        )

        val markdown = DiaryMarkdownFormatter.formatDraft(original)
        val lines = markdown.lines()
        val startIndex = lines.indexOf(DiaryMarkdownFormatter.WORKOUT_START_MARKER)
        val endIndex = lines.indexOf(DiaryMarkdownFormatter.WORKOUT_END_MARKER)
        val exerciseLineIndex = lines.indexOfFirst { it.startsWith("- **杠铃卧推**：") }
        val noteLineIndex = lines.indexOfFirst { it.contains("肩袖热身 10 分钟") }

        assertTrue("Expected workout start sentinel marker", startIndex >= 0)
        assertTrue("Expected workout end sentinel marker after start", endIndex > startIndex)
        assertTrue(
            "Expected exercise line inside sentinel block",
            exerciseLineIndex in (startIndex + 1) until endIndex,
        )
        assertTrue(
            "Expected note line outside sentinel block",
            noteLineIndex >= 0 && (noteLineIndex < startIndex || noteLineIndex > endIndex),
        )

        val parsed = DiaryMarkdownParser.parse(date, markdown, catalog)
        assertEquals(original.focus, parsed.focus)
        assertEquals(original.mood, parsed.mood)
        assertEquals(original.note, parsed.note)
        assertEquals(original.extraTags, parsed.extraTags)
        assertEquals(original.extraFrontmatterLines, parsed.extraFrontmatterLines)
        assertEquals(original.preservedExternalLines, parsed.preservedExternalLines)
        assertEquals(original.exercises.size, parsed.exercises.size)
        assertEquals(original.exercises[0].exerciseId, parsed.exercises[0].exerciseId)
        assertEquals(original.exercises[0].canonicalName, parsed.exercises[0].canonicalName)
        assertEquals(original.exercises[0].groups, parsed.exercises[0].groups)

        assertEquals(markdown, DiaryMarkdownFormatter.formatDraft(parsed))
    }

    @Test
    fun freshDraftWithoutExercises_emitsNoSentinelMarkers() {
        val date = DiaryDate("2026-12-11")
        val restDraft = DiaryDraft(
            date = date,
            focus = TrainingFocus.REST,
            mood = "轻松恢复",
            note = "拉伸与泡沫轴放松",
            exercises = emptyList(),
        )

        val markdown = DiaryMarkdownFormatter.formatDraft(restDraft)

        assertFalse(markdown.contains(DiaryMarkdownFormatter.WORKOUT_START_MARKER))
        assertFalse(markdown.contains(DiaryMarkdownFormatter.WORKOUT_END_MARKER))

        val parsed = DiaryMarkdownParser.parse(date, markdown, catalog)
        assertEquals(restDraft.focus, parsed.focus)
        assertEquals(restDraft.mood, parsed.mood)
        assertEquals(restDraft.note, parsed.note)
        assertTrue(parsed.exercises.isEmpty())
        assertEquals(markdown, DiaryMarkdownFormatter.formatDraft(parsed))
    }

    @Test
    fun fullLoadUnitBasisRepsMatrix_roundTripsLosslessly() {
        val date = DiaryDate("2026-12-11")
        val original = DiaryDraft(
            date = date,
            focus = TrainingFocus.FULL_BODY,
            exercises = listOf(
                ExerciseEntry(
                    localId = "1",
                    exerciseId = ExerciseId("bodyweight_pull_up"),
                    canonicalName = "自重引体向上",
                    groups = listOf(
                        SetGroup(Load.Bodyweight, sets = 3, reps = RepsSpec.Uniform(10)),
                        SetGroup(
                            Load.Weighted(12.5, WeightUnit.KG, WeightBasis.ADDED),
                            sets = 3,
                            reps = RepsSpec.PerSet(listOf(8, 7, 6)),
                        ),
                        SetGroup(
                            Load.Weighted(20.0, WeightUnit.LB, WeightBasis.ASSISTED),
                            sets = 2,
                            reps = RepsSpec.Uniform(12),
                        ),
                    ),
                ),
                ExerciseEntry(
                    localId = "2",
                    exerciseId = ExerciseId("dumbbell_flat_bench_press"),
                    canonicalName = "哑铃平板卧推",
                    groups = listOf(
                        SetGroup(
                            Load.Weighted(22.5, WeightUnit.KG, WeightBasis.PER_SIDE),
                            sets = 4,
                            reps = RepsSpec.Uniform(8),
                        ),
                        SetGroup(
                            Load.Weighted(55.0, WeightUnit.LB, WeightBasis.PER_SIDE),
                            sets = 3,
                            reps = RepsSpec.PerSet(listOf(10, 9, 8)),
                        ),
                    ),
                ),
                ExerciseEntry(
                    localId = "3",
                    exerciseId = ExerciseId("barbell_bench_press"),
                    canonicalName = "杠铃卧推",
                    groups = listOf(
                        SetGroup(
                            Load.Weighted(2.25, WeightUnit.KG, WeightBasis.TOTAL),
                            sets = 2,
                            reps = RepsSpec.Uniform(15),
                        ),
                        SetGroup(
                            Load.Weighted(135.5, WeightUnit.LB, WeightBasis.TOTAL),
                            sets = 3,
                            reps = RepsSpec.Uniform(5),
                        ),
                        SetGroup(
                            Load.Weighted(2.25, WeightUnit.LB, WeightBasis.ADDED),
                            sets = 2,
                            reps = RepsSpec.PerSet(listOf(6, 5)),
                        ),
                        SetGroup(
                            Load.Weighted(15.5, WeightUnit.KG, WeightBasis.ASSISTED),
                            sets = 2,
                            reps = RepsSpec.Uniform(10),
                        ),
                    ),
                ),
            ),
        )

        val markdown = DiaryMarkdownFormatter.formatDraft(original)
        val parsed = DiaryMarkdownParser.parse(date, markdown, catalog)

        assertEquals(original.exercises.size, parsed.exercises.size)
        for (i in original.exercises.indices) {
            assertEquals(original.exercises[i].exerciseId, parsed.exercises[i].exerciseId)
            assertEquals(original.exercises[i].canonicalName, parsed.exercises[i].canonicalName)
            assertEquals(original.exercises[i].groups, parsed.exercises[i].groups)
        }
        assertEquals(markdown, DiaryMarkdownFormatter.formatDraft(parsed))
    }

    @Test
    fun frontmatterBlockListMultiTags_preservesExtraTagsAndValidYaml() {
        val date = DiaryDate("2026-12-11")
        val raw = """
            ---
            tags:
              - 胸肌与三头
              - 健身日记
              - 2026
            mood: 精力充沛
            cssclasses: wide
            ---

            - 今天状态很好
        """.trimIndent()

        val parsed = DiaryMarkdownParser.parse(date, raw, catalog)

        assertEquals(TrainingFocus.CHEST_TRICEPS, parsed.focus)
        assertEquals(listOf("健身日记", "2026"), parsed.extraTags)
        assertEquals("精力充沛", parsed.mood)
        assertEquals(listOf("cssclasses: wide"), parsed.extraFrontmatterLines)

        val formatted = DiaryMarkdownFormatter.formatDraft(parsed)
        val fmLines = extractFrontmatterLines(formatted)
        val tagsIdx = fmLines.indexOf("tags:")
        val moodIdx = fmLines.indexOfFirst { it.startsWith("mood:") }

        assertTrue("Expected tags: key in frontmatter", tagsIdx >= 0)
        assertTrue("Expected mood: key in frontmatter", moodIdx > tagsIdx)
        val linesAfterMood = fmLines.drop(moodIdx + 1)
        assertFalse(
            "Extra tags must not leak as orphaned list items after mood:",
            linesAfterMood.any { it.trim().startsWith("- ") },
        )

        val reparsed = DiaryMarkdownParser.parse(date, formatted, catalog)
        assertEquals(TrainingFocus.CHEST_TRICEPS, reparsed.focus)
        assertEquals(listOf("健身日记", "2026"), reparsed.extraTags)
        assertEquals("精力充沛", reparsed.mood)
        assertEquals(formatted, DiaryMarkdownFormatter.formatDraft(reparsed))
    }

    @Test
    fun frontmatterInlineMultiTags_preservesExtraTags() {
        val date = DiaryDate("2026-12-11")
        val raw = """
            ---
            tags: [胸肌与三头, 健身日记]
            mood: 稳步推进
            ---
        """.trimIndent()

        val parsed = DiaryMarkdownParser.parse(date, raw, catalog)

        assertEquals(TrainingFocus.CHEST_TRICEPS, parsed.focus)
        assertEquals(listOf("健身日记"), parsed.extraTags)
        assertEquals("稳步推进", parsed.mood)

        val formatted = DiaryMarkdownFormatter.formatDraft(parsed)
        val reparsed = DiaryMarkdownParser.parse(date, formatted, catalog)
        assertEquals(TrainingFocus.CHEST_TRICEPS, reparsed.focus)
        assertEquals(listOf("健身日记"), reparsed.extraTags)
        assertEquals("稳步推进", reparsed.mood)
    }

    @Test
    fun frontmatterSpecialCharactersInMoodAndCustomFocus_roundTripLosslessly() {
        val date = DiaryDate("2026-12-11")
        val original = DiaryDraft(
            date = date,
            focus = TrainingFocus.Custom("专项: 上肢 #A \"强项\""),
            mood = "状态: 很好 #满血 \"冲刺\"",
            extraTags = listOf("标签: 带冒号 #井号"),
        )

        val formatted = DiaryMarkdownFormatter.formatDraft(original)
        val parsed = DiaryMarkdownParser.parse(date, formatted, catalog)

        assertEquals(original.focus, parsed.focus)
        assertEquals(original.mood, parsed.mood)
        assertEquals(original.extraTags, parsed.extraTags)
        assertEquals(formatted, DiaryMarkdownFormatter.formatDraft(parsed))
    }

    @Test
    fun sentinelManagedFile_updatesWorkoutBlockInPlaceWhilePreservingExternalContent() {
        val date = DiaryDate("2026-12-11")
        val raw = """
            ---
            tags:
              - 胸肌与三头
            mood: 专注
            ---

            # 2026-12-11 今日记录

            这是一段自由撰写的开场说明，必须保持在训练区块之前。

            <!-- fitlog:workout:start -->
            - **杠铃卧推**：60kg 3×8
            - **双杠臂屈伸**：自重 3×12
            <!-- fitlog:workout:end -->

            ## 复盘

            - 回顾（2026-12-12）：第二天胸肌酸痛明显，恢复良好
        """.trimIndent() + "\n"

        val parsed = DiaryMarkdownParser.parse(date, raw, catalog)
        assertEquals(2, parsed.exercises.size)

        // Modify first exercise, delete second, and add a new third exercise
        val updated = parsed.copy(
            exercises = listOf(
                parsed.exercises[0].copy(
                    groups = listOf(
                        SetGroup(Load.Weighted(65.0), sets = 4, reps = RepsSpec.Uniform(6)),
                    ),
                ),
                ExerciseEntry(
                    localId = "added-1",
                    exerciseId = ExerciseId("cable_triceps_pushdown"),
                    canonicalName = "绳索下拉",
                    groups = listOf(
                        SetGroup(Load.Weighted(25.0), sets = 3, reps = RepsSpec.Uniform(12)),
                    ),
                ),
            ),
        )

        val formatted = DiaryMarkdownFormatter.formatDraft(updated)

        val headingIdx = formatted.indexOf("# 2026-12-11 今日记录")
        val introIdx = formatted.indexOf("这是一段自由撰写的开场说明，必须保持在训练区块之前。")
        val startIdx = formatted.indexOf(DiaryMarkdownFormatter.WORKOUT_START_MARKER)
        val updatedBenchIdx = formatted.indexOf("- **杠铃卧推**：65kg 4×6")
        val addedTricepsIdx = formatted.indexOf("- **绳索下拉**：25kg 3×12")
        val endIdx = formatted.indexOf(DiaryMarkdownFormatter.WORKOUT_END_MARKER)
        val reviewHeadingIdx = formatted.indexOf("## 复盘")
        val reviewLineIdx = formatted.indexOf("- 回顾（2026-12-12）：第二天胸肌酸痛明显，恢复良好")

        assertTrue("Top heading should be preserved", headingIdx >= 0)
        assertTrue("Intro paragraph should follow heading", introIdx > headingIdx)
        assertTrue("Workout start marker should follow intro", startIdx > introIdx)
        assertTrue("Updated bench press should be inside sentinel block", updatedBenchIdx in (startIdx + 1) until endIdx)
        assertTrue("Added triceps pushdown should be inside sentinel block", addedTricepsIdx in (startIdx + 1) until endIdx)
        assertFalse("Deleted exercise should be removed", formatted.contains("双杠臂屈伸"))
        assertTrue("Bottom section heading should follow workout end marker", reviewHeadingIdx > endIdx)
        assertTrue("Review line should follow bottom section heading", reviewLineIdx > reviewHeadingIdx)
    }

    @Test
    fun sentinelManagedFile_deletingAllExercisesRemovesSentinelBlockWithoutTouchingExternalContent() {
        val date = DiaryDate("2026-12-11")
        val raw = """
            ---
            tags:
              - 胸肌与三头
            ---

            # 2026-12-11 今日记录

            开场段落保留。

            <!-- fitlog:workout:start -->
            - **杠铃卧推**：60kg 3×8
            <!-- fitlog:workout:end -->

            ## 复盘

            - 回顾（2026-12-12）：改为休息日
        """.trimIndent() + "\n"

        val parsed = DiaryMarkdownParser.parse(date, raw, catalog)
        val cleared = parsed.copy(exercises = emptyList())
        val formatted = DiaryMarkdownFormatter.formatDraft(cleared)

        assertFalse(formatted.contains(DiaryMarkdownFormatter.WORKOUT_START_MARKER))
        assertFalse(formatted.contains(DiaryMarkdownFormatter.WORKOUT_END_MARKER))
        assertFalse(formatted.contains("杠铃卧推"))

        val headingIdx = formatted.indexOf("# 2026-12-11 今日记录")
        val introIdx = formatted.indexOf("开场段落保留。")
        val reviewHeadingIdx = formatted.indexOf("## 复盘")
        val reviewLineIdx = formatted.indexOf("- 回顾（2026-12-12）：改为休息日")

        assertTrue(headingIdx >= 0)
        assertTrue(introIdx > headingIdx)
        assertTrue(reviewHeadingIdx > introIdx)
        assertTrue(reviewLineIdx > reviewHeadingIdx)
    }

    @Test
    fun sentinelManagedFile_externalBoldLinesAreNotMisparsedAsExercises() {
        val date = DiaryDate("2026-12-11")
        val raw = """
            ---
            tags:
              - 胸肌与三头
            ---

            - **早餐**：2个鸡蛋
            - **深蹲**：100kg 5×5

            <!-- fitlog:workout:start -->
            - **杠铃卧推**：60kg 3×8
            <!-- fitlog:workout:end -->
        """.trimIndent() + "\n"

        val parsed = DiaryMarkdownParser.parse(date, raw, catalog)

        assertEquals(1, parsed.exercises.size)
        assertEquals("杠铃卧推", parsed.exercises.single().canonicalName)

        val formatted = DiaryMarkdownFormatter.formatDraft(parsed)
        val startIdx = formatted.indexOf(DiaryMarkdownFormatter.WORKOUT_START_MARKER)
        val endIdx = formatted.indexOf(DiaryMarkdownFormatter.WORKOUT_END_MARKER)
        val breakfastIdx = formatted.indexOf("- **早餐**：2个鸡蛋")
        val squatIdx = formatted.indexOf("- **深蹲**：100kg 5×5")

        assertTrue("Breakfast line must be preserved outside sentinel block", breakfastIdx in 0 until startIdx || breakfastIdx > endIdx)
        assertTrue("External squat-like note must be preserved outside sentinel block", squatIdx in 0 until startIdx || squatIdx > endIdx)
    }

    @Test
    fun noteStartingWithBulletPrefix_doesNotDoubleDashAcrossRoundTrips() {
        val date = DiaryDate("2026-12-11")
        val original = DiaryDraft(
            date = date,
            focus = TrainingFocus.REST,
            note = "- 已经带横线的备注\n普通备注",
        )

        val firstMarkdown = DiaryMarkdownFormatter.formatDraft(original)
        assertFalse("First format must not produce '- - '", firstMarkdown.contains("- - "))

        val parsed = DiaryMarkdownParser.parse(date, firstMarkdown, catalog)
        val secondMarkdown = DiaryMarkdownFormatter.formatDraft(parsed)

        assertFalse("Second format must not produce '- - '", secondMarkdown.contains("- - "))
        assertEquals(firstMarkdown, secondMarkdown)
    }

    @Test
    fun aliasExerciseName_resolvesCanonicalIdAndPreservesSourceAliasOnReformat() {
        val date = DiaryDate("2026-12-11")
        val raw = """
            ---
            tags:
              - 胸肌与三头
            ---

            <!-- fitlog:workout:start -->
            - **平板哑铃卧推**：22.5kg 4×8
            <!-- fitlog:workout:end -->
        """.trimIndent() + "\n"

        val parsed = DiaryMarkdownParser.parse(date, raw, catalog)

        assertEquals(1, parsed.exercises.size)
        val entry = parsed.exercises.single()
        assertEquals(ExerciseId("dumbbell_flat_bench_press"), entry.exerciseId)
        assertEquals("哑铃平板卧推", entry.canonicalName)
        assertEquals("平板哑铃卧推", entry.sourceName)
        assertEquals(
            listOf(SetGroup(Load.Weighted(22.5, WeightUnit.KG, WeightBasis.TOTAL), sets = 4, reps = RepsSpec.Uniform(8))),
            entry.groups,
        )

        val formatted = DiaryMarkdownFormatter.formatDraft(parsed)
        assertTrue(
            "Re-formatting without renaming must preserve the user's alias",
            formatted.contains("- **平板哑铃卧推**：22.5kg 4×8"),
        )
        assertFalse(
            "Re-formatting must not silently overwrite the alias with canonical name",
            formatted.contains("- **哑铃平板卧推**："),
        )
    }

    @Test
    fun sentinelManagedFile_preservesUnparseableAndCommentLinesWhenPatchingExercises() {
        val date = DiaryDate("2026-12-11")
        val commentLine = "<!-- 手动备注：今天肩膀略紧 -->"
        val malformedLine = "- **面拉**：今天状态不行没计数"
        val raw = """
            ---
            tags:
              - 胸肌与三头
            ---

            <!-- fitlog:workout:start -->
            $commentLine
            - **杠铃卧推**：60kg 3×8
            $malformedLine
            <!-- fitlog:workout:end -->
        """.trimIndent() + "\n"

        val parsed = DiaryMarkdownParser.parse(date, raw, catalog)
        assertEquals(1, parsed.exercises.size)
        assertTrue(parsed.parseWarnings.any { it.rawLine == commentLine })
        assertTrue(parsed.parseWarnings.any { it.rawLine == malformedLine })

        val updated = parsed.copy(
            exercises = listOf(
                parsed.exercises.single().copy(
                    groups = listOf(
                        SetGroup(Load.Weighted(65.0), sets = 4, reps = RepsSpec.Uniform(6)),
                    ),
                ),
                ExerciseEntry(
                    localId = "added-triceps",
                    exerciseId = ExerciseId("cable_triceps_pushdown"),
                    canonicalName = "绳索下拉",
                    groups = listOf(
                        SetGroup(Load.Weighted(25.0), sets = 3, reps = RepsSpec.Uniform(12)),
                    ),
                ),
            ),
        )

        val formatted = DiaryMarkdownFormatter.formatDraft(updated)
        val startIdx = formatted.indexOf(DiaryMarkdownFormatter.WORKOUT_START_MARKER)
        val commentIdx = formatted.indexOf(commentLine)
        val benchIdx = formatted.indexOf("- **杠铃卧推**：65kg 4×6")
        val addedIdx = formatted.indexOf("- **绳索下拉**：25kg 3×12")
        val malformedIdx = formatted.indexOf(malformedLine)
        val endIdx = formatted.indexOf(DiaryMarkdownFormatter.WORKOUT_END_MARKER)

        assertTrue("Comment line must be preserved inside sentinel", commentIdx in (startIdx + 1) until endIdx)
        assertTrue("Updated bench press must follow comment", benchIdx > commentIdx && benchIdx < endIdx)
        assertTrue("Added exercise must be inside sentinel", addedIdx in (benchIdx + 1) until endIdx)
        assertTrue("Malformed line must be preserved verbatim inside sentinel", malformedIdx in (startIdx + 1) until endIdx)
    }

    @Test
    fun sentinelManagedFile_deletingAllExercisesKeepsSentinelBlockWhenUnparseableLinesRemain() {
        val date = DiaryDate("2026-12-11")
        val unparseableLine = "- **面拉**：今天状态不行没计数"
        val raw = """
            ---
            tags:
              - 胸肌与三头
            ---

            <!-- fitlog:workout:start -->
            - **杠铃卧推**：60kg 3×8
            $unparseableLine
            <!-- fitlog:workout:end -->
        """.trimIndent() + "\n"

        val parsed = DiaryMarkdownParser.parse(date, raw, catalog)
        assertEquals(1, parsed.exercises.size)

        val formatted = DiaryMarkdownFormatter.formatDraft(parsed.copy(exercises = emptyList()))
        assertFalse(formatted.contains("杠铃卧推"))
        assertTrue("Sentinel start marker must remain when unparseable lines remain", formatted.contains(DiaryMarkdownFormatter.WORKOUT_START_MARKER))
        assertTrue("Sentinel end marker must remain when unparseable lines remain", formatted.contains(DiaryMarkdownFormatter.WORKOUT_END_MARKER))
        assertTrue("Unparseable line must remain verbatim", formatted.contains(unparseableLine))
    }

    @Test
    fun frontmatterTagsBlockList_commentInsideListDoesNotTerminateTagParsing() {
        val date = DiaryDate("2026-12-11")
        val raw = """
            ---
            tags:
              - 胸肌与三头
              # 以下是额外标签
              - 健身日记
              - 2026
            mood: 精力充沛
            ---

            - 状态不错
        """.trimIndent()

        val parsed = DiaryMarkdownParser.parse(date, raw, catalog)
        assertEquals(TrainingFocus.CHEST_TRICEPS, parsed.focus)
        assertEquals(listOf("健身日记", "2026"), parsed.extraTags)
        assertEquals("精力充沛", parsed.mood)

        val formatted = DiaryMarkdownFormatter.formatDraft(parsed)
        val reparsed = DiaryMarkdownParser.parse(date, formatted, catalog)
        assertEquals(TrainingFocus.CHEST_TRICEPS, reparsed.focus)
        assertEquals(listOf("健身日记", "2026"), reparsed.extraTags)
        assertEquals("精力充沛", reparsed.mood)
    }

    @Test
    fun frontmatterYamlScalar_quotesLeadingIndicatorsAndYamlLiterals() {
        val leadingIndicatorValues = listOf(
            "-leading-dash",
            "*alias",
            "&anchor",
            "!tag",
            "?key",
            "|block",
            ">folded",
            "%directive",
            "@reserved",
            "`backtick",
            ",comma",
        )
        val yamlLiteralValues = listOf("true", "FALSE", "Null", "~")

        for (value in leadingIndicatorValues + yamlLiteralValues) {
            val formattedScalar = DiaryMarkdownFormatter.formatYamlScalar(value)
            assertTrue(
                "Expected '$value' to be quoted, got: $formattedScalar",
                formattedScalar.startsWith('"') && formattedScalar.endsWith('"'),
            )
            assertEquals(value, DiaryMarkdownParser.unescapeYamlScalar(formattedScalar))
        }

        val date = DiaryDate("2026-12-11")
        val original = DiaryDraft(
            date = date,
            focus = TrainingFocus.Custom("!高强度"),
            mood = "true",
            extraTags = listOf("-冬季", "*重点", "null", "~"),
        )
        val markdown = DiaryMarkdownFormatter.formatDraft(original)
        val parsed = DiaryMarkdownParser.parse(date, markdown, catalog)
        assertEquals(original.focus, parsed.focus)
        assertEquals(original.mood, parsed.mood)
        assertEquals(original.extraTags, parsed.extraTags)
        assertEquals(markdown, DiaryMarkdownFormatter.formatDraft(parsed))
    }

    @Test
    fun existingFileWithoutExercises_addingFirstExerciseWrapsInSentinelMarkers() {
        val date = DiaryDate("2026-12-11")
        val raw = """
            ---
            tags:
              - 胸肌与三头
            ---

            - 今天状态不错
        """.trimIndent() + "\n"

        val parsed = DiaryMarkdownParser.parse(date, raw, catalog)
        assertTrue(parsed.exercises.isEmpty())

        val added = ExerciseEntry(
            localId = "ex-1",
            exerciseId = ExerciseId("bench_press"),
            canonicalName = "杠铃卧推",
            groups = listOf(
                SetGroup(
                    load = Load.Weighted(60.0, WeightUnit.KG, WeightBasis.TOTAL),
                    sets = 4,
                    reps = RepsSpec.Uniform(8),
                ),
            ),
        )
        val formatted = DiaryMarkdownFormatter.formatDraft(parsed.copy(exercises = listOf(added)))
        val startIdx = formatted.indexOf(DiaryMarkdownFormatter.WORKOUT_START_MARKER)
        val exerciseIdx = formatted.indexOf("- **杠铃卧推**：60kg 4×8")
        val endIdx = formatted.indexOf(DiaryMarkdownFormatter.WORKOUT_END_MARKER)

        assertTrue(startIdx >= 0)
        assertTrue(exerciseIdx > startIdx)
        assertTrue(endIdx > exerciseIdx)
    }

    private fun extractFrontmatterLines(markdown: String): List<String> {
        val lines = markdown.lines()
        assertEquals("---", lines.firstOrNull())
        val endIdx = (1 until lines.size).first { lines[it] == "---" }
        return lines.subList(1, endIdx)
    }
}
