package com.step.widget

import androidx.compose.ui.unit.DpSize
import kotlin.math.min

enum class WidgetLayout(private val designWidth: Float, private val designHeight: Float) {
    TALL(390f, 276f),
    WIDE(390f, 164f),
    SLIM(390f, 80f),
    SHORT(188f, 80f),
    LOBED(188f, 188f);

    fun scale(size: DpSize): Float {
        val fit = min(size.width.value / designWidth, size.height.value / designHeight)
        return if (this == LOBED) fit else fit.coerceIn(MIN_SCALE, MAX_SCALE)
    }

    companion object {
        private const val NARROW_BELOW_DP = 200
        private const val ONE_ROW_BELOW_DP = 100
        private const val TALL_FROM_DP = 200
        private const val MIN_SCALE = 0.8f
        private const val MAX_SCALE = 1.25f

        fun forSize(size: DpSize): WidgetLayout {
            val narrow = size.width.value < NARROW_BELOW_DP
            val height = size.height.value
            return when {
                height < ONE_ROW_BELOW_DP -> if (narrow) SHORT else SLIM
                narrow -> LOBED
                height < TALL_FROM_DP -> WIDE
                else -> TALL
            }
        }
    }
}
