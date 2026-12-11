package com.step.ui.components

import com.step.ui.components.charts.BarChartMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BarChartMathTest {
    @Test
    fun niceMaxRoundsUpToRoundNumbers() {
        assertEquals(1f, BarChartMath.niceMax(0f), 0f)
        assertEquals(1f, BarChartMath.niceMax(-4f), 0f)
        assertEquals(1f, BarChartMath.niceMax(0.8f), 0f)
        assertEquals(2f, BarChartMath.niceMax(1.4f), 0f)
        assertEquals(5f, BarChartMath.niceMax(3.2f), 0f)
        assertEquals(10f, BarChartMath.niceMax(7f), 0f)
        assertEquals(1000f, BarChartMath.niceMax(870f), 0f)
        assertEquals(10_000f, BarChartMath.niceMax(8_000f), 0f)
        assertEquals(20_000f, BarChartMath.niceMax(12_345f), 0f)
        assertEquals(10_000f, BarChartMath.niceMax(10_000f), 0f)
    }

    @Test
    fun indexAtMapsXToSlot() {
        assertEquals(0, BarChartMath.indexAt(0f, 240f, 24))
        assertEquals(0, BarChartMath.indexAt(9.9f, 240f, 24))
        assertEquals(1, BarChartMath.indexAt(10f, 240f, 24))
        assertEquals(23, BarChartMath.indexAt(240f, 240f, 24))
    }

    @Test
    fun indexAtRejectsOutsideAndEmpty() {
        assertNull(BarChartMath.indexAt(-1f, 240f, 24))
        assertNull(BarChartMath.indexAt(241f, 240f, 24))
        assertNull(BarChartMath.indexAt(10f, 240f, 0))
        assertNull(BarChartMath.indexAt(10f, 0f, 24))
    }
}
