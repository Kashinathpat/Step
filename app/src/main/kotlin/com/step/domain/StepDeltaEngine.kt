package com.step.domain

import kotlin.math.max
import kotlin.math.min

data class CounterReading(
    val counter: Long,
    val bootCount: Int,
    val timeMillis: Long,
    val sinceBootMillis: Long,
)

data class MinuteAllocation(val minuteStart: Long, val steps: Int, val activeMillis: Long)

data class DeltaResult(
    val baseline: CounterReading,
    val allocations: List<MinuteAllocation>,
    val rejected: Boolean = false,
) {
    val steps: Int get() = allocations.sumOf { it.steps }
}

object StepDeltaEngine {
    const val MINUTE = 60_000L
    const val ACTIVE_GAP_MILLIS = 10_000L
    private const val MAX_STEPS_PER_SECOND = 5.0
    private const val GLITCH_TOLERANCE = 10
    private const val ASSUMED_CADENCE = 105.0

    fun process(previous: CounterReading?, reading: CounterReading): DeltaResult {
        if (previous == null) return DeltaResult(reading, emptyList())

        val rebooted = reading.bootCount != previous.bootCount || reading.counter < previous.counter
        val delta: Long
        val windowStart: Long
        if (rebooted) {
            delta = reading.counter
            windowStart = max(previous.timeMillis, reading.timeMillis - reading.sinceBootMillis)
        } else {
            delta = reading.counter - previous.counter
            windowStart = previous.timeMillis
        }
        val windowEnd = max(reading.timeMillis, windowStart)
        if (delta <= 0) return DeltaResult(reading, emptyList())

        val windowMillis = windowEnd - windowStart
        if (delta > GLITCH_TOLERANCE + MAX_STEPS_PER_SECOND * windowMillis / 1000.0) {
            return DeltaResult(reading, emptyList(), rejected = true)
        }

        val activeMillis = if (windowMillis <= ACTIVE_GAP_MILLIS) {
            windowMillis
        } else {
            min(windowMillis, (delta * 60_000.0 / ASSUMED_CADENCE).toLong())
        }
        return DeltaResult(reading, allocate(windowEnd - activeMillis, windowEnd, delta.toInt(), activeMillis))
    }

    fun allocate(start: Long, end: Long, steps: Int, activeMillis: Long): List<MinuteAllocation> {
        val firstMinute = floorMinute(if (end > start) start else end)
        if (end <= start || floorMinute(end - 1) == firstMinute) {
            return listOf(MinuteAllocation(firstMinute, steps, activeMillis))
        }
        val span = (end - start).toDouble()
        val minutes = generateSequence(firstMinute) { it + MINUTE }.takeWhile { it < end }.toList()
        val weights = minutes.map { m -> (min(end, m + MINUTE) - max(start, m)) / span }
        val stepShares = distribute(steps.toLong(), weights)
        val activeShares = distribute(activeMillis, weights)
        return minutes.indices
            .map { MinuteAllocation(minutes[it], stepShares[it].toInt(), activeShares[it]) }
            .filter { it.steps > 0 || it.activeMillis > 0 }
    }

    fun floorMinute(timeMillis: Long): Long = Math.floorDiv(timeMillis, MINUTE) * MINUTE

    // Largest remainder method so shares always sum to total.
    private fun distribute(total: Long, weights: List<Double>): List<Long> {
        val exact = weights.map { it * total }
        val shares = exact.map { it.toLong() }.toMutableList()
        var remainder = total - shares.sum()
        val order = exact.indices.sortedByDescending { exact[it] - shares[it] }
        var i = 0
        while (remainder > 0) {
            shares[order[i % order.size]]++
            remainder--
            i++
        }
        return shares
    }
}
