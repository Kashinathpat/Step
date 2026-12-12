package com.step.ui.components.charts


object BarChartMath {
    fun indexAt(x: Float, width: Float, count: Int): Int? {
        if (count <= 0 || width <= 0f || x < 0f || x > width) return null
        return (x / (width / count)).toInt().coerceIn(0, count - 1)
    }
}
