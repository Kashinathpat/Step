package com.step.ui.components

import com.step.ui.components.charts.BarChartMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BarChartMathTest {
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
