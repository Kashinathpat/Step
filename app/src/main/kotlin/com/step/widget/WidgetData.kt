package com.step.widget

import com.step.domain.DayStats
import kotlin.math.max

data class WidgetData(
    val steps: Int,
    val goal: Int,
    val distanceMeters: Double,
    val activeKcal: Double,
) {
    val progress: Float
        get() = if (goal <= 0) 0f else (steps.toFloat() / goal).coerceIn(0f, 1f)

    val overflow: Float
        get() = if (goal <= 0) 0f else (steps.toFloat() / goal - 1f).coerceIn(0f, 1f)

    val percent: Int
        get() = if (goal <= 0) 0 else (steps * 100L / goal).toInt()

    val reached: Boolean
        get() = goal > 0 && steps >= goal

    companion object {
        val EMPTY = WidgetData(0, 8000, 0.0, 0.0)

        fun from(stats: DayStats, goal: Int) = WidgetData(stats.steps, goal, stats.distanceMeters, stats.activeKcal)
    }
}

object WidgetRing {
    private const val MIN_VISIBLE_SWEEP = 8f

    fun sweepDegrees(progress: Float): Float {
        if (progress <= 0f) return 0f
        return max(progress.coerceAtMost(1f) * 360f, MIN_VISIBLE_SWEEP)
    }
}

class UpdateThrottle(
    private val minIntervalMillis: Long,
    private val nowMillis: () -> Long = System::currentTimeMillis,
) {
    private var last = Long.MIN_VALUE

    @Synchronized
    fun tryAcquire(): Boolean {
        val now = nowMillis()
        if (last != Long.MIN_VALUE && now - last < minIntervalMillis) return false
        last = now
        return true
    }
}
