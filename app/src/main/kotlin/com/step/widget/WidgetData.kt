package com.step.widget

import androidx.compose.ui.unit.DpSize
import com.step.domain.DayStats
import com.step.domain.Formatters
import kotlin.math.max

data class WidgetData(
    val steps: Int,
    val goal: Int,
    val distanceMeters: Double,
    val activeKcal: Double,
    val activeMillis: Long = 0,
    val hourly: List<Int> = List(24) { 0 },
) {
    val progress: Float
        get() = if (goal <= 0) 0f else (steps.toFloat() / goal).coerceIn(0f, 1f)

    val overflow: Float
        get() = if (goal <= 0) 0f else (steps.toFloat() / goal - 1f).coerceIn(0f, 1f)

    val overflowSteps: Int
        get() = if (goal <= 0) 0 else max(0, steps - goal)

    val percent: Int
        get() = if (goal <= 0) 0 else (steps * 100L / goal).toInt()

    val reached: Boolean
        get() = goal > 0 && steps >= goal

    val peakHour: Int?
        get() = PulseRenderer.peakIndex(hourly)

    val activeTime: String
        get() = Formatters.duration(activeMillis)

    companion object {
        val EMPTY = WidgetData(0, 8000, 0.0, 0.0)

        fun from(stats: DayStats, goal: Int, hourly: List<Int>) =
            WidgetData(stats.steps, goal, stats.distanceMeters, stats.activeKcal, stats.activeMillis, hourly)
    }
}

enum class WidgetLayout {
    POCKET, PILL, HORIZON, OVERVIEW;

    companion object {
        const val POCKET_MAX_WIDTH_DP = 200
        const val PILL_MAX_HEIGHT_DP = 100
        const val HORIZON_MAX_HEIGHT_DP = 190

        fun forSize(size: DpSize): WidgetLayout = when {
            size.width.value < POCKET_MAX_WIDTH_DP -> POCKET
            size.height.value < PILL_MAX_HEIGHT_DP -> PILL
            size.height.value < HORIZON_MAX_HEIGHT_DP -> HORIZON
            else -> OVERVIEW
        }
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
