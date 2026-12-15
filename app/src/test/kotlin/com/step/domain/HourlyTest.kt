package com.step.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HourlyTest {
    @Test
    fun peakIsTheLargestPositiveEntry() {
        assertEquals(3, listOf(0, 4, 2, 9, 1).peakIndex())
        assertEquals(0, listOf(5).peakIndex())
    }

    @Test
    fun firstOfEqualPeaksWins() {
        assertEquals(1, listOf(0, 7, 7, 3).peakIndex())
    }

    @Test
    fun nothingPositiveHasNoPeak() {
        assertNull(List(24) { 0 }.peakIndex())
        assertNull(emptyList<Int>().peakIndex())
    }
}
