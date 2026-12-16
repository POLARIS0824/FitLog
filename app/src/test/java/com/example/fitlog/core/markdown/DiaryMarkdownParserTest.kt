package com.example.fitlog.core.markdown

import com.example.fitlog.core.model.DiaryDate
import com.example.fitlog.core.model.DiaryDraft
import com.example.fitlog.core.model.ExerciseDefinition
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
import org.junit.Assert.assertTrue
import org.junit.Test

class DiaryMarkdownParserTest {

    @Test
    fun roundTrip_preservesFocusMoodExercisesNotesExtraFrontmatterAndReview() {
        val date = DiaryDate("2026-12-10")
        val original = DiaryDraft(
            date = date,
            focus = TrainingFocus.CHEST_TRICEPS,
            mood = "状态很好",
            note = "肩关节热身充分\n组间休息 90 秒",
            exercises = listOf(
                ExerciseEntry(
                    localId = "1",
                    exerciseId = ExerciseId("barbell_bench_press"),
                    canonicalName = "杠铃卧推",
                    groups = listOf(
                        SetGroup(Load.Weighted(60.0), sets = 3, reps = RepsSpec.Uniform(8)),
                        SetGroup(Load.Weighted(70.0), sets = 2, reps = RepsSpec.Uniform(5)),
                    ),
                ),
                ExerciseEntry(
                    localId = "2",
                    exerciseId = ExerciseId("dumbbell_incline_bench_press"),
                    canonicalName = "哑铃上斜卧推",
                    groups = listOf(
                        SetGroup(Load.Weighted(22.5, WeightUnit.KG, WeightBasis.PER_SIDE), sets = 3, reps = RepsSpec.Uniform(10)),
                    ),
                ),
                ExerciseEntry(
                    localId = "3",
                    exerciseId = ExerciseId("parallel_bar_dips"),
                    canonicalName = "双杠臂屈伸",
                    groups = listOf(
                        SetGroup(Load.Bodyweight, sets = 2, reps = RepsSpec.Uniform(12)),
                        SetGroup(Load.Weighted(10.0, WeightUnit.KG, WeightBasis.ADDED), sets = 3, reps = RepsSpec.Uniform(8)),
                    ),
                ),
            ),
            extraFrontmatterLines = listOf("cssclasses: wide"),
            preservedExternalLines = listOf("- 回顾（2026-12-12）：恢复得很好"),
        )

        val markdown = DiaryMarkdownFormatter.formatDraft(original)
        val parsed = DiaryMarkdownParser.parse(date, markdown, ExerciseCatalogStore.DEFAULT_EXERCISES)

        assertEquals(original.focus, parsed.focus)
        assertEquals(original.mood, parsed.mood)
        assertEquals(original.note, parsed.note)
        assertEquals(original.extraFrontmatterLines, parsed.extraFrontmatterLines)
        assertEquals(original.preservedExternalLines, parsed.preservedExternalLines)
        assertEquals(original.exercises.size, parsed.exercises.size)
        for (i in original.exercises.indices) {
            assertEquals(original.exercises[i].exerciseId, parsed.exercises[i].exerciseId)
            assertEquals(original.exercises[i].canonicalName, parsed.exercises[i].canonicalName)
            assertEquals(original.exercises[i].groups, parsed.exercises[i].groups)
        }
        assertEquals(markdown, DiaryMarkdownFormatter.formatDraft(parsed))
    }

    @Test
    fun parse_supportsLegacyTagsAndLegacyBodyweightAndAddedFormats() {
        val raw = """
            ---
            tags:
              - 胸➕三头
            ---

            - **引体向上**：4×6 + 负重 10kg 3×8
        """.trimIndent()

        val parsed = DiaryMarkdownParser.parse(
            date = DiaryDate("2026-04-12"),
            raw = raw,
            catalog = ExerciseCatalogStore.DEFAULT_EXERCISES,
        )

        assertEquals(TrainingFocus.CHEST_TRICEPS, parsed.focus)
        assertEquals(1, parsed.exercises.size)
        val entry = parsed.exercises.single()
        assertEquals("自重引体向上", entry.canonicalName)
        assertEquals(
            listOf(
                SetGroup(Load.Bodyweight, sets = 4, reps = RepsSpec.Uniform(6)),
                SetGroup(Load.Weighted(10.0, WeightUnit.KG, WeightBasis.ADDED), sets = 3, reps = RepsSpec.Uniform(8)),
            ),
            entry.groups,
        )
    }

    @Test
    fun parse_supportsRestDayLegacyTagAndCustomFocus() {
        val rest = DiaryMarkdownParser.parse(
            date = DiaryDate("2026-04-13"),
            raw = "---\ntags:\n  - 休息日\nmood: 平平淡淡\n---\n\n- 拉伸 20 分钟\n",
        )
        assertEquals(TrainingFocus.REST, rest.focus)
        assertTrue(rest.isRestDay)
        assertEquals("平平淡淡", rest.mood)
        assertEquals("拉伸 20 分钟", rest.note)

        val custom = DiaryMarkdownParser.parse(
            date = DiaryDate("2026-04-14"),
            raw = "---\ntags: [核心冲刺]\n---\n",
        )
        assertEquals(TrainingFocus.Custom("核心冲刺"), custom.focus)
    }

    @Test
    fun parse_matchesExerciseByNormalizedWhitespaceAndParenthesesAndPreservesSourceName() {
        val catalog = listOf(
            ExerciseDefinition(
                id = ExerciseId("cable_fly_seated"),
                canonicalName = "绳索夹胸 (坐姿)",
                aliases = listOf("Cable Fly (Seated)"),
                defaultBasis = WeightBasis.PER_SIDE,
                defaultUnit = WeightUnit.KG,
            ),
        )
        val raw = """
            ---
            tags:
              - 胸肌与三头
            ---

            - **绳索夹胸   （坐姿）**：15kg 3×12
            - **cable   fly （seated）**：12.5kg 2×15
        """.trimIndent()

        val parsed = DiaryMarkdownParser.parse(
            date = DiaryDate("2026-04-15"),
            raw = raw,
            catalog = catalog,
        )

        assertEquals(2, parsed.exercises.size)
        assertEquals(ExerciseId("cable_fly_seated"), parsed.exercises[0].exerciseId)
        assertEquals("绳索夹胸 (坐姿)", parsed.exercises[0].canonicalName)
        assertEquals("绳索夹胸   （坐姿）", parsed.exercises[0].sourceName)

        assertEquals(ExerciseId("cable_fly_seated"), parsed.exercises[1].exerciseId)
        assertEquals("绳索夹胸 (坐姿)", parsed.exercises[1].canonicalName)
        assertEquals("cable   fly （seated）", parsed.exercises[1].sourceName)
    }
}
