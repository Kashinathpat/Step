package com.step.domain

import java.time.Instant
import java.time.ZoneId
import java.time.temporal.ChronoUnit

data class MergedDay(val minutes: List<MinuteSample>, val offsetSteps: Int)

object HistoryMerger {
    private const val ASSUMED_CADENCE = 105L

    fun hourKey(timeMillis: Long, zone: ZoneId): Long =
        Instant.ofEpochMilli(timeMillis).atZone(zone).truncatedTo(ChronoUnit.HOURS).toInstant().toEpochMilli()

    fun largestPerHour(a: Map<Long, Int>, b: Map<Long, Int>): Map<Long, Int> =
        (a.keys + b.keys).associateWith { maxOf(a[it] ?: 0, b[it] ?: 0) }

    fun ownByHour(own: List<MinuteSample>, zone: ZoneId): Map<Long, Int> =
        own.groupingBy { hourKey(it.minuteStart, zone) }.fold(0) { acc, m -> acc + m.steps }

    // Per hour the larger of the two sources wins so the same walk is never counted twice.
    fun merge(own: List<MinuteSample>, hc: Map<Long, Int>, offsetSteps: Int, zone: ZoneId): MergedDay {
        val ownHours = ownByHour(own, zone)
        val extras = hc.mapNotNull { (hour, steps) ->
            val extra = steps - (ownHours[hour] ?: 0)
            if (extra > 0) MinuteSample(hour, extra, extra * 60_000L / ASSUMED_CADENCE) else null
        }
        val extraTotal = extras.sumOf { it.steps }
        return MergedDay(own + extras, (offsetSteps - extraTotal).coerceAtLeast(0))
    }

    fun hourlySteps(own: List<MinuteSample>, hc: Map<Long, Int>, zone: ZoneId): List<Int> {
        val result = IntArray(24)
        val ownHours = ownByHour(own, zone)
        (ownHours.keys + hc.keys).forEach { hour ->
            val steps = maxOf(ownHours[hour] ?: 0, hc[hour] ?: 0)
            result[Instant.ofEpochMilli(hour).atZone(zone).hour] += steps
        }
        return result.toList()
    }
}
