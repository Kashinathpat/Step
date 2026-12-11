package com.step.domain

import java.time.Instant
import java.time.ZoneId

data class StepInterval(val start: Long, val end: Long, val steps: Int)

object IntervalHours {
    // Steps of an interval that crosses an hour boundary are shared by overlap so totals stay exact.
    fun toHours(intervals: List<StepInterval>, zone: ZoneId): Map<Long, Int> {
        val result = HashMap<Long, Int>()
        intervals.distinct().forEach { interval ->
            if (interval.steps <= 0 || interval.end < interval.start) return@forEach
            allocate(interval, zone).forEach { (hour, steps) -> result.merge(hour, steps, Int::plus) }
        }
        return result
    }

    private fun allocate(interval: StepInterval, zone: ZoneId): Map<Long, Int> {
        val firstHour = HistoryMerger.hourKey(interval.start, zone)
        if (interval.end == interval.start || HistoryMerger.hourKey(interval.end - 1, zone) == firstHour) {
            return mapOf(firstHour to interval.steps)
        }
        val hours = generateSequence(firstHour) { nextHour(it, zone) }.takeWhile { it < interval.end }.toList()
        val span = (interval.end - interval.start).toDouble()
        val weights = hours.map { hour ->
            (minOf(interval.end, nextHour(hour, zone)) - maxOf(interval.start, hour)) / span
        }
        val shares = StepDeltaEngine.distribute(interval.steps.toLong(), weights)
        return hours.indices.associate { hours[it] to shares[it].toInt() }
    }

    private fun nextHour(hour: Long, zone: ZoneId): Long =
        Instant.ofEpochMilli(hour).atZone(zone).plusHours(1).toInstant().toEpochMilli()
}
