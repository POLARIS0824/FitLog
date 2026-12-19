package com.example.fitlog.core.markdown

import com.example.fitlog.core.model.DiaryDate
import com.example.fitlog.core.model.DiaryDraft
import com.example.fitlog.core.model.ExerciseEntry
import com.example.fitlog.core.model.ExerciseId
import com.example.fitlog.core.model.Load
import com.example.fitlog.core.model.RepsSpec
import com.example.fitlog.core.model.SetGroup
import com.example.fitlog.core.model.TrainingFocus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DiaryMarkdownBugsTest {
    private val date = DiaryDate("2026-06-01")

    @Test
    fun patchIntoExisting_preservesReorderedExercises() {
        val originalDraft = DiaryDraft(
            date = date,
            focus = TrainingFocus.CHEST_TRICEPS,
            exercises = listOf(
                ExerciseEntry(
                    localId = "e1",
                    exerciseId = ExerciseId("a"),
                    canonicalName = "杠铃卧推",
                    groups = listOf(SetGroup(load = Load.Weighted(80.0), sets = 3, reps = RepsSpec.Uniform(8))),
                ),
                ExerciseEntry(
                    localId = "e2",
                    exerciseId = ExerciseId("b"),
                    canonicalName = "上斜哑铃卧推",
                    groups = listOf(SetGroup(load = Load.Weighted(24.0), sets = 3, reps = RepsSpec.Uniform(10))),
                ),
            ),
        )
        val initialRaw = DiaryMarkdownFormatter.formatDraft(originalDraft)
        val parsed = DiaryMarkdownParser.parse(date, initialRaw)
        val reordered = parsed.copy(exercises = parsed.exercises.reversed())

        val patched = DiaryMarkdownFormatter.patchIntoExisting(initialRaw, reordered)
        val reparsed = DiaryMarkdownParser.parse(date, patched)

        assertEquals(listOf("上斜哑铃卧推", "杠铃卧推"), reparsed.exercises.map { it.displayName })
    }

    @Test
    fun mergeIntoExisting_withSentinelBlock_insertsInsideSentinelSoMergedExerciseIsParsedBack() {
        val existingDraft = DiaryDraft(
            date = date,
            focus = TrainingFocus.CHEST_TRICEPS,
            exercises = listOf(
                ExerciseEntry(
                    localId = "e1",
                    exerciseId = ExerciseId("a"),
                    canonicalName = "杠铃卧推",
                    groups = listOf(SetGroup(load = Load.Weighted(80.0), sets = 3, reps = RepsSpec.Uniform(8))),
                ),
            ),
        )
        val existingRaw = DiaryMarkdownFormatter.formatDraft(existingDraft)
        val incomingDraft = DiaryDraft(
            date = date,
            exercises = listOf(
                ExerciseEntry(
                    localId = "e2",
                    exerciseId = ExerciseId("b"),
                    canonicalName = "绳索夹胸",
                    groups = listOf(SetGroup(load = Load.Weighted(15.0), sets = 3, reps = RepsSpec.Uniform(12))),
                ),
            ),
        )

        val merged = DiaryMarkdownFormatter.mergeIntoExisting(existingRaw, incomingDraft)
        val reparsed = DiaryMarkdownParser.parse(date, merged)

        assertEquals(listOf("杠铃卧推", "绳索夹胸"), reparsed.exercises.map { it.displayName })
    }

    @Test
    fun roundTrip_singleElementPerSetReps_doesNotDropExercise() {
        val draft = DiaryDraft(
            date = date,
            focus = TrainingFocus.LEGS_CORE,
            exercises = listOf(
                ExerciseEntry(
                    localId = "e1",
                    exerciseId = ExerciseId("squat"),
                    canonicalName = "深蹲",
                    groups = listOf(SetGroup(load = Load.Weighted(100.0), sets = 1, reps = RepsSpec.PerSet(listOf(10)))),
                ),
            ),
        )

        val markdown = DiaryMarkdownFormatter.formatDraft(draft)
        val reparsed = DiaryMarkdownParser.parse(date, markdown)

        assertEquals(1, reparsed.exercises.size)
        assertEquals("深蹲", reparsed.exercises.single().displayName)
    }

    @Test
    fun roundTrip_noteLineLookingLikeTaskOrExercise_preservesAsNote() {
        val draft = DiaryDraft(
            date = date,
            focus = TrainingFocus.CHEST_TRICEPS,
            note = "[ ] 买蛋白粉\n**卧推**：60kg 3×10",
        )

        val markdown = DiaryMarkdownFormatter.formatDraft(draft)
        val reparsed = DiaryMarkdownParser.parse(date, markdown)

        assertTrue(reparsed.exercises.isEmpty())
        assertEquals(draft.note, reparsed.note)
    }
}
