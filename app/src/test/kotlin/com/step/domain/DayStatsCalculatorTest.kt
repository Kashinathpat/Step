package com.step.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DayStatsCalculatorTest {
    private val profile = Profile(heightCm = 180f, weightKg = 70f, sex = Sex.MALE)

    @Test
    fun emptyDay() {
        val stats = DayStatsCalculator.calculate(emptyList(), profile)
        assertEquals(0, stats.steps)
        assertEquals(0.0, stats.distanceMeters, 1e-9)
        assertTrue(stats.splits.isEmpty())
        assertEquals(0, stats.paceMillisPerKm)
    }

    @Test
    fun walkingDayTotals() {
        val minutes = (0 until 20).map { MinuteSample(it * 60_000L, 100, 60_000) }
        val stats = DayStatsCalculator.calculate(minutes, profile)
        assertEquals(2000, stats.steps)
        assertEquals(1494.0, stats.distanceMeters, 1.0)
        assertEquals(CalorieModel.netKcal(stats.distanceMeters, 70f, false), stats.activeKcal, 1e-6)
        assertEquals(1_200_000, stats.activeMillis)
        assertEquals(1, stats.splits.count { it.complete })
        assertEquals(803_213.0, stats.splits.first().durationMillis.toDouble(), 1000.0)
    }

    @Test
    fun runningMinutesUseRunningCost() {
        val minutes = listOf(MinuteSample(0, 160, 60_000))
        val stats = DayStatsCalculator.calculate(minutes, profile)
        assertEquals(CalorieModel.netKcal(stats.distanceMeters, 70f, true), stats.activeKcal, 1e-6)
    }

    @Test
    fun extraStepsAreIncluded() {
        val stats = DayStatsCalculator.calculate(emptyList(), profile, extraSteps = 1000)
        assertEquals(1000, stats.steps)
        assertEquals(747.0, stats.distanceMeters, 0.5)
        assertEquals(600_000, stats.activeMillis)
    }

    @Test
    fun unsortedInputGivesSameSplits() {
        val minutes = (0 until 30).map { MinuteSample(it * 60_000L, 90 + it, 60_000) }
        val a = DayStatsCalculator.calculate(minutes, profile)
        val b = DayStatsCalculator.calculate(minutes.reversed(), profile)
        assertEquals(a.splits, b.splits)
    }
}
