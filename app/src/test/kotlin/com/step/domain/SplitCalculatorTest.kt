package com.step.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SplitCalculatorTest {
    @Test
    fun emptyInputHasNoSplits() {
        assertTrue(SplitCalculator.splits(emptySequence()).isEmpty())
    }

    @Test
    fun interpolatesBoundaryInsideSegment() {
        val splits = SplitCalculator.splits(sequenceOf(Segment(800.0, 480_000), Segment(400.0, 240_000)))
        assertEquals(2, splits.size)
        assertEquals(600_000, splits[0].durationMillis)
        assertTrue(splits[0].complete)
        assertEquals(200.0, splits[1].distanceMeters, 1e-9)
        assertEquals(120_000, splits[1].durationMillis)
        assertFalse(splits[1].complete)
    }

    @Test
    fun oneSegmentSpanningSeveralKilometers() {
        val splits = SplitCalculator.splits(sequenceOf(Segment(3000.0, 900_000)))
        assertEquals(listOf(300_000L, 300_000L, 300_000L), splits.map { it.durationMillis })
        assertTrue(splits.all { it.complete })
    }

    @Test
    fun idleTimeBeforeMovingIsIgnored() {
        val splits = SplitCalculator.splits(sequenceOf(Segment(0.0, 600_000), Segment(1000.0, 360_000)))
        assertEquals(360_000, splits.single().durationMillis)
    }

    @Test
    fun pauseInsideSplitCounts() {
        val splits = SplitCalculator.splits(sequenceOf(Segment(500.0, 180_000), Segment(0.0, 60_000), Segment(500.0, 180_000)))
        assertEquals(420_000, splits.single().durationMillis)
    }

    @Test
    fun paceNormalizesToKilometer() {
        assertEquals(600_000, Split(1, 500.0, 300_000, false).paceMillisPerKm)
        assertEquals(0, Split(1, 0.0, 300_000, false).paceMillisPerKm)
    }

    @Test
    fun customSplitLength() {
        val splits = SplitCalculator.splits(sequenceOf(Segment(1609.344 * 2, 1_200_000)), 1609.344)
        assertEquals(2, splits.size)
        assertEquals(600_000, splits[0].durationMillis)
    }
}
