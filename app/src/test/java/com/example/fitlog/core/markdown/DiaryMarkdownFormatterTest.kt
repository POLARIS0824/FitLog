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
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DiaryMarkdownFormatterTest {

    @Test
    fun formatNumber_stripsTrailingZerosAndHandlesDecimals() {
        assertEquals("20", DiaryMarkdownFormatter.formatNumber(20.0))
        assertEquals("100", DiaryMarkdownFormatter.formatNumber(100.0))
        assertEquals("17.5", DiaryMarkdownFormatter.formatNumber(17.5))
        assertEquals("12.5", DiaryMarkdownFormatter.formatNumber(12.50))
        assertEquals("2.25", DiaryMarkdownFormatter.formatNumber(2.25))
        assertEquals("0", DiaryMarkdownFormatter.formatNumber(0.0))
        assertEquals("0", DiaryMarkdownFormatter.formatNumber(-0.0))
    }

    @Test
    fun formatSetGroup_coversBodyweightAllWeightBasesUnitsAndRepsSpecs() {
        assertEquals(
            "4×6",
            DiaryMarkdownFormatter.formatSetGroup(
                SetGroup(Load.Bodyweight, sets = 4, reps = RepsSpec.Uniform(6)),
            ),
        )
        assertEquals(
            "10/9/8",
            DiaryMarkdownFormatter.formatSetGroup(
                SetGroup(Load.Bodyweight, sets = 3, reps = RepsSpec.PerSet(listOf(10, 9, 8))),
            ),
        )
        assertEquals(
            "45kg 4×8",
            DiaryMarkdownFormatter.formatSetGroup(
                SetGroup(
                    Load.Weighted(45.0, WeightUnit.KG, WeightBasis.TOTAL),
                    sets = 4,
                    reps = RepsSpec.Uniform(8),
                ),
            ),
        )
        assertEquals(
            "单边 12.5kg 3×6",
            DiaryMarkdownFormatter.formatSetGroup(
                SetGroup(
                    Load.Weighted(12.5, WeightUnit.KG, WeightBasis.PER_SIDE),
                    sets = 3,
                    reps = RepsSpec.Uniform(6),
                ),
            ),
        )
        assertEquals(
            "负重 10kg 3×8",
            DiaryMarkdownFormatter.formatSetGroup(
                SetGroup(
                    Load.Weighted(10.0, WeightUnit.KG, WeightBasis.ADDED),
                    sets = 3,
                    reps = RepsSpec.Uniform(8),
                ),
            ),
        )
        assertEquals(
            "辅助 15kg 3×8",
            DiaryMarkdownFormatter.formatSetGroup(
                SetGroup(
                    Load.Weighted(15.0, WeightUnit.KG, WeightBasis.ASSISTED),
                    sets = 3,
                    reps = RepsSpec.Uniform(8),
                ),
            ),
        )
        assertEquals(
            "22.5kg 8/7/8/8",
            DiaryMarkdownFormatter.formatSetGroup(
                SetGroup(
                    Load.Weighted(22.5, WeightUnit.KG, WeightBasis.TOTAL),
                    sets = 4,
                    reps = RepsSpec.PerSet(listOf(8, 7, 8, 8)),
                ),
            ),
        )
        assertEquals(
            "100lb 5×5",
            DiaryMarkdownFormatter.formatSetGroup(
                SetGroup(
                    Load.Weighted(100.0, WeightUnit.LB, WeightBasis.TOTAL),
                    sets = 5,
                    reps = RepsSpec.Uniform(5),
                ),
            ),
        )
    }

    @Test
    fun formatExerciseSummaryAndLine_joinsMultipleGroupsCleanly() {
        val bodyweightEntry = ExerciseEntry(
            localId = "1",
            exerciseId = ExerciseId("pull_up"),
            canonicalName = "引体向上",
            groups = listOf(
                SetGroup(Load.Bodyweight, sets = 4, reps = RepsSpec.Uniform(6)),
                SetGroup(Load.Bodyweight, sets = 2, reps = RepsSpec.Uniform(5)),
            ),
        )
        assertEquals("4×6 + 2×5", DiaryMarkdownFormatter.formatExerciseSummary(bodyweightEntry))
        assertEquals("- **引体向上**：4×6 + 2×5", DiaryMarkdownFormatter.formatExerciseLine(bodyweightEntry))

        val weightedEntry = ExerciseEntry(
            localId = "2",
            exerciseId = ExerciseId("bench_press"),
            canonicalName = "杠铃卧推",
            groups = listOf(
                SetGroup(Load.Weighted(60.0), sets = 3, reps = RepsSpec.Uniform(8)),
                SetGroup(Load.Weighted(50.0), sets = 2, reps = RepsSpec.PerSet(listOf(10, 9))),
            ),
        )
        assertEquals(
            "- **杠铃卧推**：60kg 3×8 + 50kg 10/9",
            DiaryMarkdownFormatter.formatExerciseLine(weightedEntry),
        )
    }

    @Test
    fun formatDraft_emitsFrontmatterNotesThenExercisesWithSingleTrailingNewline() {
        val draft = DiaryDraft(
            date = DiaryDate("2026-04-12"),
            focus = TrainingFocus.CHEST_TRICEPS,
            notes = listOf("  热身充分，左肩无不适  ", "   ", "组间休息 90 秒"),
            exercises = listOf(
                ExerciseEntry(
                    localId = "e1",
                    exerciseId = ExerciseId("bench_press"),
                    canonicalName = "杠铃卧推",
                    groups = listOf(SetGroup(Load.Weighted(45.0), 4, RepsSpec.Uniform(8))),
                ),
                ExerciseEntry(
                    localId = "e2",
                    exerciseId = ExerciseId("dumbbell_incline"),
                    canonicalName = "上斜哑铃卧推",
                    groups = listOf(
                        SetGroup(
                            Load.Weighted(12.5, WeightUnit.KG, WeightBasis.PER_SIDE),
                            3,
                            RepsSpec.Uniform(10),
                        ),
                    ),
                ),
            ),
        )

        val expected = """
            ---
            tags:
              - 胸➕三头
            ---

            - 热身充分，左肩无不适
            - 组间休息 90 秒
            - **杠铃卧推**：45kg 4×8
            - **上斜哑铃卧推**：单边 12.5kg 3×10
        """.trimIndent() + "\n"

        val actual = DiaryMarkdownFormatter.formatDraft(draft)
        assertEquals(expected, actual)
        assertTrue(actual.endsWith("\n"))
        assertFalse(actual.endsWith("\n\n"))
    }

    @Test
    fun formatDraft_omitsFrontmatterForNoteOnlyOrNullFocusAndSupportsFrontmatterOnly() {
        val noteOnly = DiaryDraft(
            date = DiaryDate("2026-04-12"),
            focus = TrainingFocus.NOTE_ONLY,
            notes = listOf("散步 40 分钟"),
        )
        assertEquals("- 散步 40 分钟\n", DiaryMarkdownFormatter.formatDraft(noteOnly))

        val nullFocus = DiaryDraft(
            date = DiaryDate("2026-04-12"),
            focus = null,
            notes = listOf("拉伸"),
        )
        assertEquals("- 拉伸\n", DiaryMarkdownFormatter.formatDraft(nullFocus))

        val restOnly = DiaryDraft(
            date = DiaryDate("2026-04-12"),
            focus = TrainingFocus.REST,
        )
        assertEquals("---\ntags:\n  - 休息日\n---\n", DiaryMarkdownFormatter.formatDraft(restOnly))

        val empty = DiaryDraft(date = DiaryDate("2026-04-12"))
        assertEquals("", DiaryMarkdownFormatter.formatDraft(empty))
    }

    @Test
    fun mergeIntoExisting_preservesExistingContentVerbatimAndAppendsOnlyNewLines() {
        val existing = """
            ---
            tags:
              - 胸➕三头
            mood: good
            ---

            今天在 Obsidian 里写的前言，不能丢失。

            - 热身 10 分钟
            - **杠铃卧推**：45kg 4×8
        """.trimIndent() + "\n"

        val draft = DiaryDraft(
            date = DiaryDate("2026-04-12"),
            focus = TrainingFocus.BACK_BICEPS,
            notes = listOf("热身 10 分钟", "收尾拉伸"),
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
                    groups = listOf(SetGroup(Load.Bodyweight, 3, RepsSpec.Uniform(10))),
                ),
            ),
        )

        val merged = DiaryMarkdownFormatter.mergeIntoExisting(existing, draft)

        assertTrue(merged.startsWith(existing))
        assertEquals(
            existing + "- 收尾拉伸\n- **双杠臂屈伸**：3×10\n",
            merged,
        )
    }

    @Test
    fun mergeIntoExisting_handlesMissingTrailingNewlineAndNoOpWhenAllPresent() {
        val existingNoNewline = "手写记录\n- 已有备注"
        val draftWithNew = DiaryDraft(
            date = DiaryDate("2026-04-12"),
            notes = listOf("已有备注", "新增备注"),
        )
        assertEquals(
            "手写记录\n- 已有备注\n- 新增备注\n",
            DiaryMarkdownFormatter.mergeIntoExisting(existingNoNewline, draftWithNew),
        )

        val draftAllPresent = DiaryDraft(
            date = DiaryDate("2026-04-12"),
            notes = listOf("已有备注"),
        )
        assertEquals(
            existingNoNewline,
            DiaryMarkdownFormatter.mergeIntoExisting(existingNoNewline, draftAllPresent),
        )
    }

    @Test
    fun appendReview_appendsDatedLineWithoutModifyingExistingContent() {
        val existing = "- **深蹲**：80kg 4×6\n"
        val reviewDate = DiaryDate("2026-04-20")

        val updated = DiaryMarkdownFormatter.appendReview(existing, reviewDate, "  膝盖反馈不错，下次加到 82.5kg  ")
        assertEquals(
            "- **深蹲**：80kg 4×6\n- 回顾（2026-04-20）：膝盖反馈不错，下次加到 82.5kg\n",
            updated,
        )

        val noTrailingNewline = "- **深蹲**：80kg 4×6"
        assertEquals(
            "- **深蹲**：80kg 4×6\n- 回顾（2026-04-20）：稳步推进\n",
            DiaryMarkdownFormatter.appendReview(noTrailingNewline, reviewDate, "稳步推进"),
        )

        assertEquals(existing, DiaryMarkdownFormatter.appendReview(existing, reviewDate, "   "))
        assertEquals(
            "- 回顾（2026-04-20）：补记\n",
            DiaryMarkdownFormatter.appendReview("", reviewDate, "补记"),
        )
    }
}
