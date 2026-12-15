package com.step.widget

import androidx.compose.ui.unit.DpSize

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
