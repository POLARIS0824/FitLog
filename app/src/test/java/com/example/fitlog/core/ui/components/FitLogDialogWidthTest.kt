package com.example.fitlog.core.ui.components

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Test

class FitLogDialogWidthTest {
    @Test
    fun resolveFitLogDialogWidth_adaptsAcrossFormFactors() {
        assertEquals(208.dp, resolveFitLogDialogWidth(240.dp))
        assertEquals(248.dp, resolveFitLogDialogWidth(320.dp))
        assertEquals(280.dp, resolveFitLogDialogWidth(360.dp))
        assertEquals(296.dp, resolveFitLogDialogWidth(390.dp))
        assertEquals(296.dp, resolveFitLogDialogWidth(412.dp))
        assertEquals(320.dp, resolveFitLogDialogWidth(600.dp))
        assertEquals(320.dp, resolveFitLogDialogWidth(840.dp))
    }
}
