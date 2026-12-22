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
    fun summaryCountsDownToTheGoalWithAWalkEstimate() {
        assertEquals("780 to go \u00B7 8 min", p(9_220).summary(us))
        assertEquals("1 to go \u00B7 1 min", p(9_999).summary(us))
        assertFalse(p(9_999).reached)
    }

    @Test
    fun aNewDayInvitesTheFirstStep() {
        assertEquals("Take your first step", p(0).summary(us))
    }

    @Test
    fun summaryAfterTheGoal() {
        assertTrue(p(10_000).reached)
        assertEquals("Goal reached", p(10_000).summary(us))
        assertEquals("3,500 over goal", p(13_500).summary(us))
        assertEquals("9,999 over goal", p(19_999).summary(us))
    }

    @Test
    fun fromTwiceTheGoalItIsAMultipleRoundedDown() {
        assertEquals("2.0\u00D7 your goal", p(20_000).summary(us))
        assertEquals("2.6\u00D7 your goal", p(26_990).summary(us))
        assertEquals("12.8\u00D7 your goal", p(102_480, 8_000).summary(us))
    }

    @Test
    fun aMissingGoalNeverCrashes() {
        val none = GoalProgress(500, 0)
        assertEquals(0.0, none.ratio, 0.0)
        assertFalse(none.reached)
        assertEquals("0 to go \u00B7 1 min", none.summary(us))
    }

    @Test
    fun dayBadgeDescribesTheOutcome() {
        assertEquals("Goal met", p(10_000).dayBadge())
        assertEquals("1,200 over goal", p(11_200).dayBadge())
        assertEquals("73% of goal", p(7_300).dayBadge())
        assertEquals("0% of goal", p(0).dayBadge())
        assertEquals("99% of goal", p(9_999).dayBadge())
    }

    @Test
    fun statusHasAShortFormForSmallSpaces() {
        assertEquals("780 to go", p(9_220).status(us, short = true))
        assertEquals("Goal reached", p(10_000).status(us, short = true))
        assertEquals("3,500 over", p(13_500).status(us, short = true))
        assertEquals("3,500 over goal", p(13_500).status(us))
    }
}
