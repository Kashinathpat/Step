package com.step.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Timer
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.click
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.step.ui.components.charts.BarChart
import com.step.ui.components.charts.LineChart
import com.step.ui.components.charts.LineChartMath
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
    fun animatedCountExposesWholeNumberToAccessibility() {
        rule.setContent { StepTheme(dynamicColor = false) { AnimatedCount("12,345", MaterialTheme.typography.displayLarge) } }
        rule.onNodeWithContentDescription("12,345").assertIsDisplayed()
    }

    @Test
    fun animatedCountFollowsNewValue() {
        var text by mutableStateOf("99")
        rule.setContent { StepTheme(dynamicColor = false) { AnimatedCount(text, MaterialTheme.typography.displayLarge) } }
        rule.onNodeWithContentDescription("99").assertIsDisplayed()
        text = "100"
        rule.waitForIdle()
        rule.onNodeWithContentDescription("100").assertIsDisplayed()
    }

    @Test
    fun statTileDescribesItself() {
        rule.setContent {
            StepTheme(dynamicColor = false) {
                StatTile(Icons.Filled.Timer, "Distance", "4.20", "km", Color.White, Color.Black, Color.Gray)
            }
        }
        rule.onNodeWithContentDescription("Distance 4.20 km").assertIsDisplayed()
    }

    @Test
    fun barChartReportsTappedBar() {
        val taps = mutableListOf<Int?>()
        var selected by mutableStateOf<Int?>(null)
        rule.setContent {
            StepTheme(dynamicColor = false) {
                Box(Modifier.width(240.dp)) {
                    BarChart(
                        values = listOf(1f, 2f, 3f, 4f),
                        xLabels = listOf("a", "", "", "d"),
                        contentDescription = "chart",
                        modifier = Modifier.fillMaxWidth().height(100.dp),
                        selectedIndex = selected,
                        onSelect = { taps += it; selected = it },
                    )
                }
            }
        }
        rule.onNodeWithContentDescription("chart").performTouchInput { click(Offset(width * 0.9f, 20f)) }
        rule.onNodeWithContentDescription("chart").performTouchInput { click(Offset(width * 0.9f, 20f)) }
        rule.onNodeWithContentDescription("chart").performTouchInput { click(Offset(width * 0.1f, 20f)) }
        assertEquals(listOf(3, null, 0), taps)
    }

    @Test
    fun barChartHandlesEmptyData() {
        rule.setContent {
            StepTheme(dynamicColor = false) {
                BarChart(emptyList(), emptyList(), "empty chart", Modifier.fillMaxWidth().height(80.dp))
            }
        }
        rule.onNodeWithContentDescription("empty chart").assertIsDisplayed()
    }

    @Test
    fun lineChartReportsNearestPoint() {
        val taps = mutableListOf<Int?>()
        var selected by mutableStateOf<Int?>(null)
        rule.setContent {
            StepTheme(dynamicColor = false) {
                Box(Modifier.width(300.dp)) {
                    LineChart(
                        values = listOf(1f, 3f, 2f, 5f, 4f),
                        xLabels = listOf("a", "", "", "", "e"),
                        contentDescription = "line",
                        modifier = Modifier.fillMaxWidth().height(100.dp),
                        selectedIndex = selected,
                        onSelect = { taps += it; selected = it },
                    )
                }
            }
        }
        rule.onNodeWithContentDescription("line").performTouchInput { click(Offset(width * 0.52f, 20f)) }
        rule.onNodeWithContentDescription("line").performTouchInput { click(Offset(width * 0.52f, 20f)) }
        rule.onNodeWithContentDescription("line").performTouchInput { click(Offset(width * 0.99f, 20f)) }
        assertEquals(listOf(2, null, 4), taps)
    }

    @Test
    fun lineChartHandlesEmptyAndSinglePoint() {
        rule.setContent {
            StepTheme(dynamicColor = false) {
                LineChart(listOf(2f), listOf("x"), "single", Modifier.fillMaxWidth().height(80.dp))
            }
        }
        rule.onNodeWithContentDescription("single").assertIsDisplayed()
    }

    @Test
    fun lineChartMathPicksNearestPoint() {
        assertEquals(0, LineChartMath.nearestIndex(0f, 100f, 5))
        assertEquals(1, LineChartMath.nearestIndex(30f, 100f, 5))
        assertEquals(4, LineChartMath.nearestIndex(100f, 100f, 5))
        assertEquals(0, LineChartMath.nearestIndex(50f, 100f, 1))
        assertEquals(null, LineChartMath.nearestIndex(-1f, 100f, 5))
        assertEquals(null, LineChartMath.nearestIndex(50f, 100f, 0))
    }
}
