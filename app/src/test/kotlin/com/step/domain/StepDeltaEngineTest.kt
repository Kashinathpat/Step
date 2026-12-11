package com.step.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StepDeltaEngineTest {
    private val t0 = 1_700_000_000_000L - 1_700_000_000_000L % 60_000

    private fun reading(counter: Long, time: Long, boot: Int = 1, sinceBoot: Long = 3_600_000) =
        CounterReading(counter, boot, time, sinceBoot)

    @Test
    fun firstReadingIsBaselineOnly() {
        val r = StepDeltaEngine.process(null, reading(5000, t0))
        assertEquals(0, r.steps)
        assertEquals(5000, r.baseline.counter)
    }

    @Test
    fun shortGapCountsAsActiveTime() {
        val r = StepDeltaEngine.process(reading(100, t0), reading(108, t0 + 4_000))
        assertEquals(listOf(MinuteAllocation(t0, 8, 4_000)), r.allocations)
    }

    @Test
    fun noStepsProducesNoAllocation() {
        val r = StepDeltaEngine.process(reading(100, t0), reading(100, t0 + 60_000))
        assertTrue(r.allocations.isEmpty())
        assertEquals(t0 + 60_000, r.baseline.timeMillis)
    }

    @Test
    fun longGapEstimatesActiveTimeFromCadence() {
        val r = StepDeltaEngine.process(reading(0, t0), reading(105, t0 + 30 * 60_000))
        assertEquals(105, r.steps)
        assertEquals(60_000, r.allocations.sumOf { it.activeMillis })
    }

    @Test
    fun spreadsAcrossMinutesProportionally() {
        val r = StepDeltaEngine.process(reading(0, t0 + 30_000), reading(160, t0 + 120_000))
        assertEquals(listOf(t0, t0 + 60_000), r.allocations.map { it.minuteStart })
        assertEquals(listOf(53, 107), r.allocations.map { it.steps })
    }

    @Test
    fun fewStepsAfterLongIdleLandAtTheEndOfTheWindow() {
        val r = StepDeltaEngine.process(reading(0, t0), reading(3, t0 + 2 * 3_600_000))
        assertEquals(listOf(t0 + 2 * 3_600_000 - 60_000), r.allocations.map { it.minuteStart })
        assertEquals(3, r.steps)
        assertEquals(1_714, r.allocations.single().activeMillis)
    }

    @Test
    fun allocationSumsAreExact() {
        val r = StepDeltaEngine.process(reading(0, t0 + 7_000), reading(1001, t0 + 7 * 60_000 + 3_000))
        assertEquals(1001, r.steps)
        assertEquals(416_000, r.allocations.sumOf { it.activeMillis })
    }

    @Test
    fun splitsAcrossMidnight() {
        val midnight = t0 - t0 % 86_400_000 + 86_400_000
        val r = StepDeltaEngine.process(reading(0, midnight - 3_000), reading(6, midnight + 3_000))
        assertEquals(listOf(midnight - 60_000, midnight), r.allocations.map { it.minuteStart })
        assertEquals(listOf(3, 3), r.allocations.map { it.steps })
    }

    @Test
    fun rebootDetectedByLowerCounterCountsStepsSinceBoot() {
        val prev = reading(50_000, t0, boot = 1)
        val now = reading(40, t0 + 600_000, boot = 1, sinceBoot = 120_000)
        val r = StepDeltaEngine.process(prev, now)
        assertEquals(40, r.steps)
        assertTrue(r.allocations.all { it.minuteStart >= t0 + 480_000 - 60_000 })
    }

    @Test
    fun rebootDetectedByBootCountEvenWhenCounterHigher() {
        val r = StepDeltaEngine.process(reading(10, t0, boot = 1), reading(30, t0 + 600_000, boot = 2, sinceBoot = 300_000))
        assertEquals(30, r.steps)
    }

    @Test
    fun rebootWindowNeverStartsBeforePreviousReading() {
        val r = StepDeltaEngine.process(reading(10, t0, boot = 1), reading(30, t0 + 60_000, boot = 2, sinceBoot = 3_600_000))
        assertEquals(t0, r.allocations.first().minuteStart)
    }

    @Test
    fun rejectsImpossibleJump() {
        val r = StepDeltaEngine.process(reading(0, t0), reading(5_000, t0 + 10_000))
        assertTrue(r.rejected)
        assertEquals(0, r.steps)
        assertEquals(5_000, r.baseline.counter)
    }

    @Test
    fun acceptsFastRunning() {
        val r = StepDeltaEngine.process(reading(0, t0), reading(60, t0 + 20_000))
        assertFalse(r.rejected)
        assertEquals(60, r.steps)
    }

    @Test
    fun clockGoingBackwardsStillCounts() {
        val r = StepDeltaEngine.process(reading(0, t0 + 60_000), reading(5, t0 + 30_000))
        assertEquals(5, r.steps)
    }

    @Test
    fun floorMinuteHandlesNegativeTime() {
        assertEquals(-60_000, StepDeltaEngine.floorMinute(-1))
        assertEquals(t0, StepDeltaEngine.floorMinute(t0 + 59_999))
    }
}
