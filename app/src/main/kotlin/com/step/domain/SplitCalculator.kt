package com.step.domain

data class Segment(val distanceMeters: Double, val durationMillis: Long)

data class Split(
    val index: Int,
    val distanceMeters: Double,
    val durationMillis: Long,
    val complete: Boolean,
) {
    val paceMillisPerKm: Long
        get() = if (distanceMeters <= 0.0) 0 else (durationMillis * 1000.0 / distanceMeters).toLong()
}

object SplitCalculator {
    fun splits(segments: Sequence<Segment>, splitMeters: Double = 1000.0): List<Split> {
        val result = mutableListOf<Split>()
        var distInSplit = 0.0
        var timeInSplit = 0.0
        for (segment in segments) {
            var remainingDist = segment.distanceMeters
            var remainingTime = segment.durationMillis.toDouble()
            if (remainingDist <= 0.0) {
                if (distInSplit > 0.0) timeInSplit += remainingTime
                continue
            }
            while (distInSplit + remainingDist >= splitMeters) {
                val needed = splitMeters - distInSplit
                val fraction = needed / remainingDist
                val time = remainingTime * fraction
                result += Split(result.size + 1, splitMeters, Math.round(timeInSplit + time), complete = true)
                remainingDist -= needed
                remainingTime -= time
                distInSplit = 0.0
                timeInSplit = 0.0
            }
            distInSplit += remainingDist
            timeInSplit += remainingTime
        }
        if (distInSplit > 0.5) {
            result += Split(result.size + 1, distInSplit, Math.round(timeInSplit), complete = false)
        }
        return result
    }
}
