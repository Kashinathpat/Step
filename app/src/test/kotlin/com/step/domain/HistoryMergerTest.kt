package com.step.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class HistoryMergerTest {
    private val utc = ZoneId.of("UTC")
    private val ist = ZoneId.of("Asia/Kolkata")
    private val day = LocalDate.of(2026, 3, 10)

    private fun at(zone: ZoneId, hour: Int, minute: Int = 0) =
        day.atTime(hour, minute).atZone(zone).toInstant().toEpochMilli()

    private fun sample(zone: ZoneId, hour: Int, minute: Int, steps: Int) = MinuteSample(at(zone, hour, minute), steps, 30_000)

    @Test
    fun hourKeyAlignsToLocalHour() {
        assertEquals(at(ist, 10), HistoryMerger.hourKey(at(ist, 10, 45), ist))
        assertEquals(at(utc, 10), HistoryMerger.hourKey(at(utc, 10, 5), utc))
    }

    @Test
    fun ownByHourSumsMinutes() {
        val own = listOf(sample(utc, 9, 5, 10), sample(utc, 9, 50, 20), sample(utc, 10, 0, 7))
        assertEquals(mapOf(at(utc, 9) to 30, at(utc, 10) to 7), HistoryMerger.ownByHour(own, utc))
    }

    @Test
    fun largerHealthHourAddsOnlyTheDifference() {
        val own = listOf(sample(utc, 9, 5, 100))
        val merged = HistoryMerger.merge(own, mapOf(at(utc, 9) to 350), 0, utc)
        assertEquals(2, merged.minutes.size)
        assertEquals(350, merged.minutes.sumOf { it.steps })
    }

    @Test
    fun smallerHealthHourIsIgnored() {
        val own = listOf(sample(utc, 9, 5, 100))
        val merged = HistoryMerger.merge(own, mapOf(at(utc, 9) to 40), 0, utc)
        assertEquals(own, merged.minutes)
    }

    @Test
    fun healthOnlyHourBecomesWalkingSample() {
        val merged = HistoryMerger.merge(emptyList(), mapOf(at(utc, 7) to 1050), 0, utc)
        val sample = merged.minutes.single()
        assertEquals(at(utc, 7), sample.minuteStart)
        assertEquals(1050, sample.steps)
        assertEquals(600_000, sample.activeMillis)
        assertEquals(105.0, StrideModel.cadence(sample.steps, sample.activeMillis), 0.01)
    }

    @Test
    fun offsetShrinksByImportedStepsAndNeverGoesNegative() {
        val hc = mapOf(at(utc, 7) to 400)
        assertEquals(600, HistoryMerger.merge(emptyList(), hc, 1000, utc).offsetSteps)
        assertEquals(0, HistoryMerger.merge(emptyList(), hc, 300, utc).offsetSteps)
        assertEquals(1000, HistoryMerger.merge(emptyList(), emptyMap(), 1000, utc).offsetSteps)
    }

    @Test
    fun hourlyStepsTakeMaximumPerHour() {
        val own = listOf(sample(utc, 9, 5, 100), sample(utc, 10, 5, 500))
        val hourly = HistoryMerger.hourlySteps(own, mapOf(at(utc, 9) to 250, at(utc, 10) to 100, at(utc, 15) to 40), utc)
        assertEquals(24, hourly.size)
        assertEquals(250, hourly[9])
        assertEquals(500, hourly[10])
        assertEquals(40, hourly[15])
        assertEquals(790, hourly.sum())
    }

    @Test
    fun hourlyStepsUseLocalHourIndexInOffsetZone() {
        val hourly = HistoryMerger.hourlySteps(emptyList(), mapOf(at(ist, 6) to 300), ist)
        assertEquals(300, hourly[6])
        assertTrue(hourly.filterIndexed { i, _ -> i != 6 }.all { it == 0 })
    }
}
