package com.step.ui.components

import com.step.ui.components.charts.SpeedChartMath
import com.step.ui.components.charts.SpeedChart
import androidx.compose.ui.test.swipe
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.click
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.step.ui.theme.StepTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ComponentsTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun speedChartReportsTheNearestPointForTapsAndDrags() {
        val picks = mutableListOf<Int>()
        rule.setContent { StepTheme { Box(Modifier.width(300.dp)) { SpeedChart(listOf(1f, 3f, 2f, 5f, 4f), 4, { picks += it }) } } }
        val chart = rule.onNodeWithContentDescription("Speed along the walk")
        chart.performTouchInput { click(Offset(width * 0.52f, 20f)) }
        chart.performTouchInput { click(Offset(width * 0.99f, 20f)) }
        assertEquals(listOf(2, 4), picks)
        chart.performTouchInput { swipe(Offset(width * 0.95f, 20f), Offset(width * 0.05f, 20f)) }
        assertEquals(0, picks.last())
    }

    @Test
    fun speedChartHandlesEmptyAndSinglePoint() {
        rule.setContent { StepTheme { Column { SpeedChart(emptyList(), -1, {}); SpeedChart(listOf(2f), 0, {}) } } }
        rule.onAllNodesWithContentDescription("Speed along the walk").assertCountEquals(2)
    }

    @Test
    fun speedChartMathPicksTheNearestPointAndLeavesHeadroom() {
        assertEquals(0, SpeedChartMath.nearestIndex(0f, 100f, 5))
        assertEquals(1, SpeedChartMath.nearestIndex(30f, 100f, 5))
        assertEquals(4, SpeedChartMath.nearestIndex(100f, 100f, 5))
        assertEquals(0, SpeedChartMath.nearestIndex(50f, 100f, 1))
        assertEquals(null, SpeedChartMath.nearestIndex(-1f, 100f, 5))
        assertEquals(null, SpeedChartMath.nearestIndex(50f, 100f, 0))
        assertEquals(8f, SpeedChartMath.top(listOf(5f)), 0f)
        assertEquals(12f, SpeedChartMath.top(listOf(10f)), 0f)
    }
}
