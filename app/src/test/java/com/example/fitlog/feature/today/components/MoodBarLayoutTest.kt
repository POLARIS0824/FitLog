package com.example.fitlog.feature.today.components

import com.example.fitlog.core.vault.TodayPreferencesStore
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test

class MoodBarLayoutTest {

    @Test
    fun allocateSingleRowWidths_keepsNaturalWidthsWhenFittingWithinBudget() {
        val allocated = allocateSingleRowWidths(intArrayOf(80, 72, 90), budget = 260)
        assertArrayEquals(intArrayOf(80, 72, 90), allocated)
    }

    @Test
    fun allocateSingleRowWidths_preservesShortChipsAndShrinksSingleOversizedChip() {
        val allocated = allocateSingleRowWidths(intArrayOf(200, 60, 65), budget = 250)
        assertArrayEquals(intArrayOf(125, 60, 65), allocated)
        assertEquals(250, allocated.sum())
    }

    @Test
    fun allocateSingleRowWidths_distributesEvenlyWhenAllChipsExceedBudget() {
        val allocated = allocateSingleRowWidths(intArrayOf(180, 170, 160), budget = 250)
        assertArrayEquals(intArrayOf(84, 83, 83), allocated)
        assertEquals(250, allocated.sum())
    }

    @Test
    fun sanitizeMoodLabel_collapsesWhitespaceAndCapsLength() {
        assertEquals(
            "Feeling great",
            TodayPreferencesStore.sanitizeMoodLabel("  Feeling \n great  "),
        )
        assertEquals(
            "一二三四五六七八九十一二三四五六",
            TodayPreferencesStore.sanitizeMoodLabel("一二三四五六七八九十一二三四五六七八九十"),
        )
    }
}
