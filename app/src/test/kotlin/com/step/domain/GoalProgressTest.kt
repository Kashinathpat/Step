package com.step.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

class GoalProgressTest {
    private fun p(steps: Int, goal: Int = 10_000) = GoalProgress(steps, goal)
    private val us = Locale.US

    @Test
    fun belowGoalShowsOneDecimalPercent() {
        assertEquals("92.2%", p(9_220).badge(us))
        assertEquals("0.0%", p(0).badge(us))
        assertEquals("50.0%", p(5_000).badge(us))
        assertEquals("99.9%", p(9_990).badge(us))
        assertFalse(p(9_999).reached)
    }

    @Test
    fun reachingTheGoalStartsLapTwo() {
        val atGoal = p(10_000)
        assertTrue(atGoal.reached)
        assertEquals(2, atGoal.lap)
        assertEquals("Lap 2 · 100%", atGoal.badge(us))
        assertEquals("+0 over goal", atGoal.overGoalText(us))
        assertEquals("Goal met · 10,000 to 2×", atGoal.hint(us))
    }

    @Test
    fun overflowTracksTheFractionOfTheCurrentLap() {
        val over = p(13_500)
        assertEquals(1f, over.baseLevel, 0f)
        assertEquals(0.35f, over.overflowLevel, 1e-6f)
        assertEquals("Lap 2 · 135%", over.badge(us))
        assertEquals("+3,500 over goal", over.overGoalText(us))
        assertEquals("Goal met · 6,500 to 2×", over.hint(us))
    }

    @Test
    fun laterLapsKeepCounting() {
        val third = p(21_500)
        assertEquals(3, third.lap)
        assertEquals("Lap 3 · 215%", third.badge(us))
        assertEquals(0.15f, third.overflowLevel, 1e-5f)
        assertEquals("Goal met · 8,500 to 3×", third.hint(us))
    }

    @Test
    fun wholeLapsFillTheOverflowLayer() {
        assertEquals(1f, p(20_000).overflowLevel, 0f)
        assertEquals(0f, p(10_000).overflowLevel, 0f)
        assertEquals(0f, p(4_000).overflowLevel, 0f)
    }

    @Test
    fun remainingStepsHintEstimatesAWalk() {
        assertEquals("780 left · ~8 min walk", p(9_220).hint(us))
        assertEquals("10,000 left · ~100 min walk", p(0).hint(us))
        assertEquals("1 left · ~1 min walk", p(9_999).hint(us))
        assertEquals("30 left · ~1 min walk", p(9_970).hint(us))
    }

    @Test
    fun aMissingGoalNeverCrashes() {
        val none = GoalProgress(500, 0)
        assertEquals(0.0, none.ratio, 0.0)
        assertFalse(none.reached)
        assertEquals(0f, none.baseLevel, 0f)
        assertEquals("0.0%", none.badge(us))
    }

    @Test
    fun levelsAreBoundedForTheCanvas() {
        for (steps in listOf(0, 1, 5_000, 10_000, 10_001, 25_000, 100_000)) {
            val g = p(steps)
            assertTrue(g.baseLevel in 0f..1f)
            assertTrue(g.overflowLevel in 0f..1f)
        }
    }

    @Test
    fun dayBadgeDescribesTheOutcome() {
        assertEquals("Goal Met", p(10_000).dayBadge())
        assertEquals("Overflow +1,200", p(11_200).dayBadge())
        assertEquals("73% of goal", p(7_300).dayBadge())
        assertEquals("0% of goal", p(0).dayBadge())
        assertEquals("99% of goal", p(9_999).dayBadge())
    }
}
