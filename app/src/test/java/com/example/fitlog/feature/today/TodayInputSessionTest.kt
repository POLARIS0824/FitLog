package com.example.fitlog.feature.today

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.dp
import com.example.fitlog.core.model.ExerciseEntry
import com.example.fitlog.core.model.ExerciseId
import com.example.fitlog.core.model.Load
import com.example.fitlog.core.model.RepsSpec
import com.example.fitlog.core.model.SetGroup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TodayInputSessionTest {

    @Test
    fun resolveInputSource_systemImeTakesPrecedenceWhenNoteFocusedOrImeVisible() {
        assertEquals(
            TodayInputSource.SystemIme,
            resolveInputSource(isNoteFocused = true, isImeVisible = false, isKeyboardVisible = false),
        )
        assertEquals(
            TodayInputSource.SystemIme,
            resolveInputSource(isNoteFocused = false, isImeVisible = true, isKeyboardVisible = false),
        )
        assertEquals(
            TodayInputSource.SystemIme,
            resolveInputSource(isNoteFocused = true, isImeVisible = true, isKeyboardVisible = false),
        )
        // Mutual exclusion: SystemIme wins over QuickKeyboard when both signals are active
        assertEquals(
            TodayInputSource.SystemIme,
            resolveInputSource(isNoteFocused = true, isImeVisible = false, isKeyboardVisible = true),
        )
        assertEquals(
            TodayInputSource.SystemIme,
            resolveInputSource(isNoteFocused = false, isImeVisible = true, isKeyboardVisible = true),
        )
        assertEquals(
            TodayInputSource.SystemIme,
            resolveInputSource(isNoteFocused = true, isImeVisible = true, isKeyboardVisible = true),
        )
    }

    @Test
    fun resolveInputSource_returnsQuickKeyboardOrNoneWhenImeInactive() {
        assertEquals(
            TodayInputSource.QuickKeyboard,
            resolveInputSource(isNoteFocused = false, isImeVisible = false, isKeyboardVisible = true),
        )
        assertEquals(
            TodayInputSource.None,
            resolveInputSource(isNoteFocused = false, isImeVisible = false, isKeyboardVisible = false),
        )
    }

    @Test
    fun resolveScrollIntoViewTarget_noneAndSystemIme() {
        val exercises = listOf(entry("e1"), entry("e2"))

        assertEquals(
            ScrollIntoViewTarget.None,
            resolveScrollIntoViewTarget(
                inputSource = TodayInputSource.None,
                exercises = exercises,
                activeExerciseId = "e1",
            ),
        )
        assertEquals(
            ScrollIntoViewTarget.DailyNoteCard,
            resolveScrollIntoViewTarget(
                inputSource = TodayInputSource.SystemIme,
                exercises = exercises,
                activeExerciseId = "e1",
            ),
        )
        assertEquals(
            ScrollIntoViewTarget.DailyNoteCard,
            resolveScrollIntoViewTarget(
                inputSource = TodayInputSource.SystemIme,
                exercises = emptyList(),
                activeExerciseId = null,
            ),
        )
    }

    @Test
    fun resolveScrollIntoViewTarget_quickKeyboardSelectsActiveExerciseOrAddButton() {
        val three = listOf(entry("e1"), entry("e2"), entry("e3"))

        // Non-last active exercises scroll the active exercise row into view
        assertEquals(
            ScrollIntoViewTarget.ActiveExercise,
            resolveScrollIntoViewTarget(
                inputSource = TodayInputSource.QuickKeyboard,
                exercises = three,
                activeExerciseId = "e1",
            ),
        )
        assertEquals(
            ScrollIntoViewTarget.ActiveExercise,
            resolveScrollIntoViewTarget(
                inputSource = TodayInputSource.QuickKeyboard,
                exercises = three,
                activeExerciseId = "e2",
            ),
        )

        // Last active exercise scrolls the add-exercise button into view so it stays reachable
        assertEquals(
            ScrollIntoViewTarget.AddExerciseButton,
            resolveScrollIntoViewTarget(
                inputSource = TodayInputSource.QuickKeyboard,
                exercises = three,
                activeExerciseId = "e3",
            ),
        )
        assertEquals(
            ScrollIntoViewTarget.AddExerciseButton,
            resolveScrollIntoViewTarget(
                inputSource = TodayInputSource.QuickKeyboard,
                exercises = listOf(entry("only")),
                activeExerciseId = "only",
            ),
        )
    }

    @Test
    fun resolveScrollIntoViewTarget_quickKeyboardReturnsNoneForMissingOrUnknownExercise() {
        val exercises = listOf(entry("e1"), entry("e2"))

        assertEquals(
            ScrollIntoViewTarget.None,
            resolveScrollIntoViewTarget(
                inputSource = TodayInputSource.QuickKeyboard,
                exercises = exercises,
                activeExerciseId = null,
            ),
        )
        assertEquals(
            ScrollIntoViewTarget.None,
            resolveScrollIntoViewTarget(
                inputSource = TodayInputSource.QuickKeyboard,
                exercises = exercises,
                activeExerciseId = "unknown",
            ),
        )
        assertEquals(
            ScrollIntoViewTarget.None,
            resolveScrollIntoViewTarget(
                inputSource = TodayInputSource.QuickKeyboard,
                exercises = emptyList(),
                activeExerciseId = "e1",
            ),
        )
    }

    @Test
    fun computeBringIntoViewRect_returnsNullForZeroDimensionsAndExtendsBottomForPositive() {
        assertNull(computeBringIntoViewRect(widthPx = 0, heightPx = 120, extraBottomPx = 24f))
        assertNull(computeBringIntoViewRect(widthPx = 360, heightPx = 0, extraBottomPx = 24f))
        assertNull(computeBringIntoViewRect(widthPx = 0, heightPx = 0, extraBottomPx = 24f))

        assertEquals(
            Rect(0f, 0f, 360f, 144f),
            computeBringIntoViewRect(widthPx = 360, heightPx = 120, extraBottomPx = 24f),
        )
        assertEquals(
            Rect(0f, 0f, 360f, 120f),
            computeBringIntoViewRect(widthPx = 360, heightPx = 120, extraBottomPx = 0f),
        )
    }

    @Test
    fun keyboardClearanceDp_promisesTwelveDpBreathingRoomBelowActiveTarget() {
        assertEquals(12.dp, KeyboardClearanceDp)
    }

    private fun entry(localId: String): ExerciseEntry = ExerciseEntry(
        localId = localId,
        exerciseId = ExerciseId("bench_press"),
        canonicalName = "杠铃卧推",
        groups = listOf(
            SetGroup(
                load = Load.Weighted(60.0),
                sets = 3,
                reps = RepsSpec.Uniform(10),
            ),
        ),
    )
}
