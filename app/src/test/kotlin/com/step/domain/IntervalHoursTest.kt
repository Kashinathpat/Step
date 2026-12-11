package com.step.domain

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class IntervalHoursTest {
    private val utc = ZoneId.of("UTC")
    private val ist = ZoneId.of("Asia/Kolkata")
    private val day = LocalDate.of(2026, 3, 10)

    private fun at(zone: ZoneId, hour: Int, minute: Int = 0) = day.atTime(hour, minute).atZone(zone).toInstant().toEpochMilli()

    @Test
    fun intervalInsideOneHourStaysThere() {
        val hours = IntervalHours.toHours(listOf(StepInterval(at(utc, 9, 5), at(utc, 9, 20), 120)), utc)
        assertEquals(mapOf(at(utc, 9) to 120), hours)
    }

    @Test
    fun intervalsInTheSameHourAdd() {
        val hours = IntervalHours.toHours(
            listOf(StepInterval(at(utc, 9, 0), at(utc, 9, 10), 50), StepInterval(at(utc, 9, 30), at(utc, 9, 40), 70)),
            utc,
        )
        assertEquals(mapOf(at(utc, 9) to 120), hours)
    }

    @Test
    fun intervalAcrossBoundaryIsSharedByOverlap() {
        val hours = IntervalHours.toHours(listOf(StepInterval(at(utc, 9, 50), at(utc, 10, 20), 300)), utc)
        assertEquals(mapOf(at(utc, 9) to 100, at(utc, 10) to 200), hours)
    }

    @Test
    fun longIntervalSpansSeveralHoursAndKeepsTheTotal() {
        val hours = IntervalHours.toHours(listOf(StepInterval(at(utc, 8, 30), at(utc, 12, 15), 1001)), utc)
        assertEquals(5, hours.size)
        assertEquals(1001, hours.values.sum())
        assertEquals(at(utc, 8), hours.keys.min())
        assertEquals(at(utc, 12), hours.keys.max())
    }

    @Test
    fun intervalEndingExactlyOnTheHourDoesNotLeak() {
        val hours = IntervalHours.toHours(listOf(StepInterval(at(utc, 9, 30), at(utc, 10, 0), 80)), utc)
        assertEquals(mapOf(at(utc, 9) to 80), hours)
    }

    @Test
    fun zeroLengthIntervalGoesToItsHour() {
        val hours = IntervalHours.toHours(listOf(StepInterval(at(utc, 9, 30), at(utc, 9, 30), 12)), utc)
        assertEquals(mapOf(at(utc, 9) to 12), hours)
    }

    @Test
    fun invalidAndDuplicateIntervalsAreIgnored() {
        val good = StepInterval(at(utc, 9, 0), at(utc, 9, 10), 40)
        val hours = IntervalHours.toHours(
            listOf(good, good, StepInterval(at(utc, 9, 20), at(utc, 9, 10), 99), StepInterval(at(utc, 9, 0), at(utc, 9, 10), 0), StepInterval(at(utc, 9, 0), at(utc, 9, 10), -5)),
            utc,
        )
        assertEquals(mapOf(at(utc, 9) to 40), hours)
    }

    @Test
    fun hoursAlignToLocalTimeInHalfHourZones() {
        val hours = IntervalHours.toHours(listOf(StepInterval(at(ist, 9, 50), at(ist, 10, 20), 300)), ist)
        assertEquals(mapOf(at(ist, 9) to 100, at(ist, 10) to 200), hours)
    }

    @Test
    fun largestPerHourTakesMaximum() {
        assertEquals(
            mapOf(1L to 5, 2L to 9, 3L to 4),
            HistoryMerger.largestPerHour(mapOf(1L to 5, 2L to 3), mapOf(2L to 9, 3L to 4)),
        )
    }
}
