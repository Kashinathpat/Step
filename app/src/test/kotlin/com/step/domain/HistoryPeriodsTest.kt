package com.step.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.ChronoUnit

class HistoryPeriodsTest {
    private val wednesday = LocalDate.of(2026, 3, 11)

    private fun daysIn(range: DateRange) = ChronoUnit.DAYS.between(range.start, range.end).toInt() + 1

    private fun total(date: LocalDate, steps: Int, distance: Double = steps * 0.75) =
        DayTotal(date, DayStats(steps, distance, 0.0, 0, emptyList()))

    @Test
    fun weekStartsOnConfiguredFirstDay() {
        val monday = HistoryPeriods.range(Period.WEEK, 0, wednesday, DayOfWeek.MONDAY)
        assertEquals(LocalDate.of(2026, 3, 9), monday.start)
        assertEquals(LocalDate.of(2026, 3, 15), monday.end)
        val sunday = HistoryPeriods.range(Period.WEEK, 0, wednesday, DayOfWeek.SUNDAY)
        assertEquals(LocalDate.of(2026, 3, 8), sunday.start)
        assertEquals(LocalDate.of(2026, 3, 14), sunday.end)
    }

    @Test
    fun weekOnFirstDayStartsToday() {
        val range = HistoryPeriods.range(Period.WEEK, 0, LocalDate.of(2026, 3, 9), DayOfWeek.MONDAY)
        assertEquals(LocalDate.of(2026, 3, 9), range.start)
        assertEquals(7, daysIn(range))
    }

    @Test
    fun offsetsStepBackByWholePeriods() {
        val range = HistoryPeriods.range(Period.WEEK, 2, wednesday, DayOfWeek.MONDAY)
        assertEquals(LocalDate.of(2026, 2, 23), range.start)
        assertEquals(LocalDate.of(2026, 3, 1), range.end)
    }

    @Test
    fun monthCoversWholeCalendarMonth() {
        val range = HistoryPeriods.range(Period.MONTH, 0, wednesday, DayOfWeek.MONDAY)
        assertEquals(LocalDate.of(2026, 3, 1), range.start)
        assertEquals(LocalDate.of(2026, 3, 31), range.end)
        assertEquals(31, daysIn(range))
    }

    @Test
    fun monthOffsetCrossesYearAndLeapFebruary() {
        val january = HistoryPeriods.range(Period.MONTH, 2, wednesday, DayOfWeek.MONDAY)
        assertEquals(LocalDate.of(2026, 1, 1), january.start)
        val december = HistoryPeriods.range(Period.MONTH, 3, wednesday, DayOfWeek.MONDAY)
        assertEquals(LocalDate.of(2025, 12, 1), december.start)
        assertEquals(LocalDate.of(2025, 12, 31), december.end)
        val leap = HistoryPeriods.range(Period.MONTH, 0, LocalDate.of(2028, 2, 10), DayOfWeek.MONDAY)
        assertEquals(29, daysIn(leap))
    }

    @Test
    fun summaryIgnoresFutureDays() {
        val days = listOf(
            total(wednesday.minusDays(2), 10_000),
            total(wednesday.minusDays(1), 4_000),
            total(wednesday, 6_000),
            total(wednesday.plusDays(1), 0),
        )
        val summary = HistoryPeriods.summarize(days, 8_000, wednesday)
        assertEquals(20_000, summary.totalSteps)
        assertEquals(6_666, summary.averageSteps)
        assertEquals(3, summary.countedDays)
        assertEquals(1, summary.goalDays)
        assertEquals(wednesday.minusDays(2), summary.bestDay?.date)
        assertEquals(15_000.0, summary.totalDistanceMeters, 1e-9)
    }

    @Test
    fun summaryOfEmptyPeriodIsZero() {
        val days = listOf(total(wednesday, 0))
        val summary = HistoryPeriods.summarize(days, 8_000, wednesday)
        assertEquals(0, summary.averageSteps)
        assertNull(summary.bestDay)
        assertEquals(0, summary.goalDays)
        assertEquals(0, HistoryPeriods.summarize(emptyList(), 8_000, wednesday).averageSteps)
    }

    @Test
    fun goalExactlyMetCounts() {
        val summary = HistoryPeriods.summarize(listOf(total(wednesday, 8_000)), 8_000, wednesday)
        assertEquals(1, summary.goalDays)
    }

    @Test
    fun daysBeforeTheFirstDataAreNotCounted() {
        val days = listOf(
            total(wednesday.minusDays(4), 0),
            total(wednesday.minusDays(3), 0),
            total(wednesday.minusDays(2), 6_000),
            total(wednesday.minusDays(1), 0),
            total(wednesday, 3_000),
        )
        val summary = HistoryPeriods.summarize(days, 8_000, wednesday)
        assertEquals(3, summary.countedDays)
        assertEquals(3_000, summary.averageSteps)
        assertEquals(9_000, summary.totalSteps)
    }

    @Test
    fun totalsAndAveragesCoverDistanceCaloriesAndTime() {
        fun day(offset: Long, steps: Int, km: Double, kcal: Double, minutes: Long) =
            DayTotal(wednesday.minusDays(offset), DayStats(steps, km * 1000, kcal, minutes * 60_000, emptyList()))
        val summary = HistoryPeriods.summarize(listOf(day(1, 5_000, 4.0, 150.0, 60), day(0, 7_000, 6.0, 250.0, 100)), 8_000, wednesday)
        assertEquals(10.0, summary.totalDistanceMeters / 1000, 1e-9)
        assertEquals(5.0, summary.averageDistanceMeters / 1000, 1e-9)
        assertEquals(400.0, summary.totalKcal, 1e-9)
        assertEquals(200.0, summary.averageKcal, 1e-9)
        assertEquals(160 * 60_000L, summary.totalActiveMillis)
        assertEquals(80 * 60_000L, summary.averageActiveMillis)
    }
}

class MonthGridTest {
    @Test
    fun leadingBlanksFollowTheFirstDayOfTheWeek() {
        val march2026 = LocalDate.of(2026, 3, 1)
        assertEquals(6, MonthGrid.leadingBlanks(march2026, DayOfWeek.MONDAY))
        assertEquals(0, MonthGrid.leadingBlanks(march2026, DayOfWeek.SUNDAY))
        assertEquals(1, MonthGrid.leadingBlanks(march2026, DayOfWeek.SATURDAY))
        assertEquals(0, MonthGrid.leadingBlanks(LocalDate.of(2026, 6, 1), DayOfWeek.MONDAY))
    }

    @Test
    fun weekdayInitialsStartOnTheConfiguredDay() {
        assertEquals(listOf("M", "T", "W", "T", "F", "S", "S"), MonthGrid.weekdayInitials(DayOfWeek.MONDAY, java.util.Locale.US))
        assertEquals(listOf("S", "M", "T", "W", "T", "F", "S"), MonthGrid.weekdayInitials(DayOfWeek.SUNDAY, java.util.Locale.US))
    }

    @Test
    fun heatTintGrowsWithProgress() {
        assertNull(MonthGrid.heatAlpha(0, 8_000))
        assertEquals(1f, MonthGrid.heatAlpha(8_000, 8_000)!!, 0f)
        assertEquals(1f, MonthGrid.heatAlpha(12_000, 8_000)!!, 0f)
        assertEquals(0.18f + 0.275f, MonthGrid.heatAlpha(4_000, 8_000)!!, 1e-6f)
        assertTrue(MonthGrid.heatAlpha(7_000, 8_000)!! > MonthGrid.heatAlpha(2_000, 8_000)!!)
        assertEquals(1f, MonthGrid.heatAlpha(10, 0)!!, 0f)
    }
}
