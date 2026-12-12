package com.step.ui.components

import com.step.ui.components.charts.ChartAxisMath
import com.step.ui.components.charts.YAxis
import org.junit.Assert.assertEquals
import org.junit.Test

class ChartAxesTest {
    @Test
    fun emptyDataStillGetsAnAxis() {
        assertEquals(YAxis(1f, listOf(0f, 1f)), ChartAxisMath.axis(0f))
        assertEquals(YAxis(1f, listOf(0f, 1f)), ChartAxisMath.axis(-5f))
    }

    @Test
    fun ticksUseRoundSteps() {
        assertEquals(YAxis(1_500f, listOf(0f, 500f, 1_000f, 1_500f)), ChartAxisMath.axis(1_400f))
        assertEquals(YAxis(3_000f, listOf(0f, 1_000f, 2_000f, 3_000f)), ChartAxisMath.axis(2_347f))
        assertEquals(YAxis(15_000f, listOf(0f, 5_000f, 10_000f, 15_000f)), ChartAxisMath.axis(12_000f))
    }

    @Test
    fun theTopAlwaysCoversTheData() {
        listOf(0.4f, 1f, 3.7f, 7f, 99f, 870f, 10_000f, 12_345f, 41_000f).forEach { max ->
            val axis = ChartAxisMath.axis(max)
            assertEquals("top for $max", true, axis.top >= max)
            assertEquals(axis.top, axis.ticks.last(), 1e-3f)
            assertEquals(0f, axis.ticks.first(), 0f)
        }
    }

    @Test
    fun smallValuesGetShortAxes() {
        assertEquals(YAxis(10f, listOf(0f, 5f, 10f)), ChartAxisMath.axis(7f))
        assertEquals(YAxis(4f, listOf(0f, 2f, 4f)), ChartAxisMath.axis(3.7f))
        assertEquals(YAxis(1f, listOf(0f, 0.5f, 1f)), ChartAxisMath.axis(0.9f))
    }

    @Test
    fun labelsAreCompact() {
        assertEquals("0", ChartAxisMath.label(0f))
        assertEquals("500", ChartAxisMath.label(500f))
        assertEquals("1k", ChartAxisMath.label(1_000f))
        assertEquals("1.5k", ChartAxisMath.label(1_500f))
        assertEquals("2.5k", ChartAxisMath.label(2_500f))
        assertEquals("12k", ChartAxisMath.label(12_000f))
        assertEquals("2.5", ChartAxisMath.label(2.5f))
        assertEquals("6", ChartAxisMath.label(6f))
    }
}
