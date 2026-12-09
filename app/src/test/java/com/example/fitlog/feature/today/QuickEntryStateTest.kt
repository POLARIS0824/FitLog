package com.example.fitlog.feature.today

import com.example.fitlog.core.model.ExerciseDefinition
import com.example.fitlog.core.model.ExerciseId
import com.example.fitlog.core.model.Load
import com.example.fitlog.core.model.RepsSpec
import com.example.fitlog.core.model.SetGroup
import com.example.fitlog.core.model.WeightBasis
import com.example.fitlog.core.model.WeightUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class QuickEntryStateTest {
    private val rowDef = ExerciseDefinition(
        id = ExerciseId("machine_row"),
        canonicalName = "器械划船",
        defaultBasis = WeightBasis.TOTAL,
        defaultUnit = WeightUnit.KG,
    )

    private val pullUpDef = ExerciseDefinition(
        id = ExerciseId("pull_up"),
        canonicalName = "自重引体向上",
        defaultBasis = WeightBasis.BODYWEIGHT,
        defaultUnit = WeightUnit.KG,
    )

    private val curlDef = ExerciseDefinition(
        id = ExerciseId("alt_curl"),
        canonicalName = "哑铃交替弯举",
        defaultBasis = WeightBasis.PER_SIDE,
        defaultUnit = WeightUnit.KG,
    )

    @Test
    fun selectAllOverwritesOnFirstDigitWithoutBackspace() {
        val state = QuickEntryState.forNew(rowDef, lastEntry = null)
        assertTrue(state.selectAllOnNextInput)
        assertEquals(EntryField.WEIGHT, state.focusedField)

        val typed = state.inputDigit('4').inputDigit('5')
        assertEquals("45", typed.weightText)
        assertFalse(typed.selectAllOnNextInput)
    }

    @Test
    fun bodyweightExerciseFocusesSetsAndSupportsMultiGroupCompound() {
        val state = QuickEntryState.forNew(pullUpDef, lastEntry = null)
        assertEquals(EntryField.SETS, state.focusedField)
        assertEquals(WeightBasis.BODYWEIGHT, state.basis)

        val composed = state
            .inputDigit('4')
            .focus(EntryField.REPS)
            .inputDigit('6')
            .addGroup() // locks 4×6, prefills 2×5

        assertEquals("4×6 + 2×5", composed.previewSummary())
        val entry = composed.toExerciseEntry()
        assertNotNull(entry)
        assertEquals(2, entry!!.groups.size)
        assertEquals(SetGroup(Load.Bodyweight, 4, RepsSpec.Uniform(6)), entry.groups[0])
        assertEquals(SetGroup(Load.Bodyweight, 2, RepsSpec.Uniform(5)), entry.groups[1])
    }

    @Test
    fun perSideDecimalWeightAndContextStepWork() {
        val state = QuickEntryState.forNew(curlDef, lastEntry = null)
            .inputDigit('1')
            .inputDigit('2')
            .inputDecimal()
            .inputDigit('5')
            .inputDecimal() // duplicate decimal ignored
            .focus(EntryField.SETS)
            .inputDigit('3')
            .focus(EntryField.REPS)
            .inputDigit('6')

        assertEquals("单边 12.5kg 3×6", state.previewSummary())

        val bumped = state.focus(EntryField.WEIGHT).step(1)
        assertEquals("15", bumped.weightText)
        val steppedReps = bumped.focus(EntryField.REPS).step(-1)
        assertEquals("5", steppedReps.repsText)
    }

    @Test
    fun forEditRoundTripsMultiGroupEntry() {
        val original = QuickEntryState.forNew(pullUpDef, lastEntry = null)
            .inputDigit('4')
            .focus(EntryField.REPS)
            .inputDigit('6')
            .addGroup()
            .toExerciseEntry()!!

        val editing = QuickEntryState.forEdit(original, pullUpDef)
        assertTrue(editing.isEditingExisting)
        assertEquals(1, editing.extraGroups.size)
        assertEquals("2", editing.setsText)
        assertEquals("5", editing.repsText)
        assertEquals("4×6 + 2×5", editing.previewSummary())
    }
}
