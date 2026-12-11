package com.step.domain

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.TextStyle
import java.time.temporal.TemporalAdjusters
import java.util.Locale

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
)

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

    // Averages start at the first day with data, so days before the app had any steps do not drag them down.
    fun summarize(days: List<DayTotal>, goal: Int, today: LocalDate): HistorySummary {
        val elapsed = days.filter { !it.date.isAfter(today) }
        val first = elapsed.firstOrNull { it.stats.steps > 0 }?.date
        val counted = if (first == null) emptyList() else elapsed.filter { !it.date.isBefore(first) }
        val n = counted.size.coerceAtLeast(1)
        val steps = counted.sumOf { it.stats.steps }
        val distance = counted.sumOf { it.stats.distanceMeters }
        val kcal = counted.sumOf { it.stats.activeKcal }
        val active = counted.sumOf { it.stats.activeMillis }
        return HistorySummary(
            totalSteps = steps,
            averageSteps = steps / n,
            totalDistanceMeters = distance,
            averageDistanceMeters = distance / n,
            totalKcal = kcal,
            averageKcal = kcal / n,
            totalActiveMillis = active,
            averageActiveMillis = active / n,
            bestDay = counted.filter { it.stats.steps > 0 }.maxByOrNull { it.stats.steps },
            goalDays = counted.count { it.stats.steps >= goal },
            countedDays = counted.size,
        )
    }
}

object MonthGrid {
    private const val BASE_ALPHA = 0.18f
    private const val ALPHA_RANGE = 0.55f

    fun leadingBlanks(firstOfMonth: LocalDate, firstDayOfWeek: DayOfWeek): Int =
        (firstOfMonth.dayOfWeek.value - firstDayOfWeek.value + 7) % 7

    fun weekdayInitials(firstDayOfWeek: DayOfWeek, locale: Locale): List<String> =
        (0 until 7).map { firstDayOfWeek.plus(it.toLong()).getDisplayName(TextStyle.NARROW, locale) }

    // null means no steps, 1 means the goal was met, anything between tints the cell by progress.
    fun heatAlpha(steps: Int, goal: Int): Float? = when {
        steps <= 0 -> null
        goal <= 0 || steps >= goal -> 1f
        else -> BASE_ALPHA + steps.toFloat() / goal * ALPHA_RANGE
    }
}
