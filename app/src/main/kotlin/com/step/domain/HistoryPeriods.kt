package com.step.domain

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.TextStyle
import java.time.temporal.TemporalAdjusters
import java.util.Locale
import kotlin.math.roundToInt

enum class Period { WEEK, MONTH }

data class DateRange(val start: LocalDate, val end: LocalDate)

data class HistorySummary(
    val totalSteps: Int,
    val averageSteps: Int,
    val totalDistanceMeters: Double,
    val averageDistanceMeters: Double,
    val totalKcal: Double,
    val averageKcal: Double,
    val totalActiveMillis: Long,
    val averageActiveMillis: Long,
    val bestDay: DayTotal?,
    val goalDays: Int,
    val countedDays: Int,
    val finishedDays: Int,
    val bestStreak: Int,
) {
    val todayLeftOut: Boolean get() = finishedDays in 1 until countedDays
}

object HistoryPeriods {
    // offset 0 is the period containing today; each step back is one earlier period.
    fun range(period: Period, offset: Int, today: LocalDate, firstDayOfWeek: DayOfWeek): DateRange =
        when (period) {
            Period.WEEK -> {
                val start = today.with(TemporalAdjusters.previousOrSame(firstDayOfWeek)).minusWeeks(offset.toLong())
                DateRange(start, start.plusDays(6))
            }
            Period.MONTH -> {
                val start = today.withDayOfMonth(1).minusMonths(offset.toLong())
                DateRange(start, start.with(TemporalAdjusters.lastDayOfMonth()))
            }
        }

    // Days before the first steps do not count. Today is left out of averages until it is over, unless it is the only day.
    fun summarize(days: List<DayTotal>, goal: Int, today: LocalDate): HistorySummary {
        val elapsed = days.filter { !it.date.isAfter(today) }
        val first = elapsed.firstOrNull { it.stats.steps > 0 }?.date
        val counted = if (first == null) emptyList() else elapsed.filter { !it.date.isBefore(first) }
        val finished = counted.filter { it.date.isBefore(today) }
        val averaged = finished.ifEmpty { counted }
        val n = averaged.size.coerceAtLeast(1)
        return HistorySummary(
            totalSteps = counted.sumOf { it.stats.steps },
            averageSteps = averaged.sumOf { it.stats.steps } / n,
            totalDistanceMeters = counted.sumOf { it.stats.distanceMeters },
            averageDistanceMeters = averaged.sumOf { it.stats.distanceMeters } / n,
            totalKcal = counted.sumOf { it.stats.activeKcal },
            averageKcal = averaged.sumOf { it.stats.activeKcal } / n,
            totalActiveMillis = counted.sumOf { it.stats.activeMillis },
            averageActiveMillis = averaged.sumOf { it.stats.activeMillis } / n,
            bestDay = counted.filter { it.stats.steps > 0 }.maxByOrNull { it.stats.steps },
            goalDays = counted.count { GoalProgress(it.stats.steps, goal).reached },
            countedDays = counted.size,
            finishedDays = finished.size,
            bestStreak = bestStreak(counted, goal),
        )
    }

    fun trendPercent(average: Int, previousAverage: Int): Int? =
        if (previousAverage <= 0) null else ((average.toDouble() / previousAverage - 1) * 100).roundToInt()

    private fun bestStreak(days: List<DayTotal>, goal: Int): Int {
        var best = 0
        var run = 0
        for (day in days) {
            run = if (GoalProgress(day.stats.steps, goal).reached) run + 1 else 0
            best = maxOf(best, run)
        }
        return best
    }
}

enum class DayLevel { MET, OVER_HALF, UNDER_HALF }

object MonthGrid {
    fun leadingBlanks(firstOfMonth: LocalDate, firstDayOfWeek: DayOfWeek): Int =
        (firstOfMonth.dayOfWeek.value - firstDayOfWeek.value + 7) % 7

    fun weekdayInitials(firstDayOfWeek: DayOfWeek, locale: Locale): List<String> =
        (0 until 7).map { firstDayOfWeek.plus(it.toLong()).getDisplayName(TextStyle.NARROW, locale) }

    fun level(steps: Int, goal: Int): DayLevel = when {
        GoalProgress(steps, goal).reached -> DayLevel.MET
        goal > 0 && steps * 2 >= goal -> DayLevel.OVER_HALF
        else -> DayLevel.UNDER_HALF
    }
}
