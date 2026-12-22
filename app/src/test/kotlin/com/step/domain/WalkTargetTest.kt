package com.step.domain

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Locale

class WalkTargetTest {
    private val us = Locale.US
    private val short = GoalProgress(6_543, 8_000)
    private val met = GoalProgress(9_606, 8_000)

    private fun progress(target: WalkTarget, goal: GoalProgress = short, millis: Long = 0, meters: Double = 0.0) =
        WalkTargets.progress(target, goal, millis, meters, us)

    @Test
    fun finishingTheGoalStopsBeingATargetOnceItIsMet() {
        assertEquals(WalkTarget.GOAL, WalkTarget.GOAL.orNoneIfMet(short))
        assertEquals(WalkTarget.NONE, WalkTarget.GOAL.orNoneIfMet(met))
        assertEquals(WalkTarget.THREE_KM, WalkTarget.THREE_KM.orNoneIfMet(met))
    }

    @Test
    fun goalAndOpenWalksFollowTodaysSteps() {
        assertEquals(TargetProgress(0.817875f, "6,543 steps today", "1,457 to go"), progress(WalkTarget.GOAL))
        assertEquals("1,606 over goal", progress(WalkTarget.NONE, met).status)
        assertEquals("Goal reached", progress(WalkTarget.GOAL, GoalProgress(8_000, 8_000)).status)
    }

    @Test
    fun timeTargetCountsDownInWholeMinutes() {
        assertEquals("30 min left", progress(WalkTarget.HALF_HOUR).status)
        assertEquals("4 min left", progress(WalkTarget.HALF_HOUR, millis = 1_612_000).status)
        assertEquals("1 min left", progress(WalkTarget.HALF_HOUR, millis = 1_799_000).status)
        assertEquals(TargetProgress(1f, "30 minute walk", "Target reached"), progress(WalkTarget.HALF_HOUR, millis = 1_800_000))
    }

    @Test
    fun distanceTargetShowsWhatIsLeft() {
        assertEquals("0.63 km left", progress(WalkTarget.THREE_KM, meters = 2_370.0).status)
        assertEquals("Target reached", progress(WalkTarget.THREE_KM, meters = 3_000.0).status)
        assertEquals(1.5f, progress(WalkTarget.THREE_KM, meters = 4_500.0).fraction, 0f)
    }

    @Test
    fun estimatesUseYourUsualPace() {
        assertEquals("about 2.6 km", WalkTargets.estimate(WalkTarget.HALF_HOUR, short, 690_000, us))
        assertEquals("about 35 min", WalkTargets.estimate(WalkTarget.THREE_KM, short, 690_000, us))
        assertEquals("1,457 steps, 15 min", WalkTargets.estimate(WalkTarget.GOAL, short, 690_000, us))
    }

    @Test
    fun usualPaceIsTheAverageOfTheLastFiveMeasuredWalks() {
        assertEquals(690_000, WalkTargets.usualPace(emptyList()))
        assertEquals(690_000, WalkTargets.usualPace(listOf(0)))
        assertEquals(650_000, WalkTargets.usualPace(listOf(600_000, 0, 700_000)))
        assertEquals(600_000, WalkTargets.usualPace(List(5) { 600_000L } + 9_000_000L))
    }
}
