package com.step.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.step.domain.DayStats
import com.step.domain.DayTotal
import com.step.ui.theme.StepTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.DayOfWeek
import java.time.LocalDate
import java.util.Locale

class DailyBarsMathTest {
    @Test
    fun scaleIsAtLeastTwelveThousandAndFitsTheGoalAndBestDay() {
        assertEquals(12_000f, DailyBarsMath.scaleMax(listOf(3_000), 8_000), 1e-3f)
        assertEquals(18_000f, DailyBarsMath.scaleMax(listOf(3_000), 15_000), 1e-3f)
        assertEquals(22_400f, DailyBarsMath.scaleMax(listOf(20_000), 8_000), 1e-3f)
    }

    @Test
    fun goalLineIsCappedBelowTheTop() {
        assertEquals(0.8f, DailyBarsMath.goalPosition(9_600, 12_000f), 1e-6f)
        assertEquals(0.92f, DailyBarsMath.goalPosition(30_000, 12_000f), 1e-6f)
    }

    @Test
    fun emptyDaysStillShowAStub() {
        assertEquals(0.03f, DailyBarsMath.heightFraction(0, 12_000f), 0f)
        assertEquals(0.06f, DailyBarsMath.heightFraction(100, 12_000f), 0f)
        assertEquals(0.5f, DailyBarsMath.heightFraction(6_000, 12_000f), 1e-6f)
    }
}

@RunWith(AndroidJUnit4::class)
class HistoryWidgetsTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun dailyBarsReportTappedDays() {
        val picks = mutableListOf<Int>()
        rule.setContent {
            StepTheme {
                Box(Modifier.width(320.dp)) {
                    DailyBars(listOf(5_000, 9_000, 0, 4_000), listOf("A", "B", "C", "D"), 8_000, 0, { picks += it }, "bars", Modifier.fillMaxWidth())
                }
            }
        }
        rule.onNodeWithContentDescription("bars").performTouchInput {
            click(Offset(width * 0.375f, height * 0.5f))
            click(Offset(width * 0.875f, height * 0.5f))
        }
        assertEquals(listOf(1, 3), picks)
    }

    @Test
    fun dailyBarsToleratesNoData() {
        rule.setContent { StepTheme { DailyBars(emptyList(), emptyList(), 8_000, 0, {}, "empty bars") } }
        rule.onNodeWithContentDescription("empty bars").assertIsDisplayed()
    }

    @Test
    fun segmentedControlShowsSelectionAndReportsTaps() {
        val taps = mutableListOf<Int>()
        rule.setContent { StepTheme { SlidingSegmented(listOf("Week", "Month"), 0, { taps += it }) } }
        rule.onNodeWithText("Week").assertIsSelected()
        rule.onNodeWithText("Month").performClick()
        assertEquals(listOf(1), taps)
    }

    @Test
    fun segmentedControlMovesItsSelection() {
        var selected by mutableIntStateOf(0)
        rule.setContent { StepTheme { SlidingSegmented(listOf("System", "Light", "Dark"), selected, { selected = it }) } }
        rule.onNodeWithText("Dark").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("Dark").assertIsSelected()
    }

    @Test
    fun roundIconButtonClicksAndDisables() {
        var clicks = 0
        var enabled by mutableStateOf(true)
        rule.setContent { StepTheme { RoundIconButton(Icons.Filled.Check, "Confirm", { clicks++ }, enabled = enabled) } }
        rule.onNodeWithContentDescription("Confirm").assertIsEnabled().performClick()
        assertEquals(1, clicks)
        enabled = false
        rule.waitForIdle()
        rule.onNodeWithContentDescription("Confirm").assertIsNotEnabled()
    }

    private fun day(date: LocalDate, steps: Int) = DayTotal(date, DayStats(steps, 0.0, 0.0, 0, emptyList()))

    @Test
    fun heatmapShowsEveryDayAndReportsTheTappedOne() {
        val first = LocalDate.of(2026, 3, 1)
        val days = (0 until 31).map { day(first.plusDays(it.toLong()), if (it == 4) 9_000 else if (it == 5) 3_000 else 0) }
        val picks = mutableListOf<Int>()
        rule.setContent { StepTheme { MonthHeatmap(days, 8_000, 0, { picks += it }, DayOfWeek.MONDAY, Locale.US) } }
        rule.onNodeWithContentDescription("Mar 1, 0 steps").assertIsDisplayed()
        rule.onNodeWithContentDescription("Mar 31, 0 steps").assertIsDisplayed()
        rule.onNodeWithContentDescription("Mar 5, 9,000 steps").performClick()
        rule.onNodeWithContentDescription("Mar 6, 3,000 steps").performClick()
        assertEquals(listOf(4, 5), picks)
    }

    @Test
    fun heatmapStartsOnTheRightWeekday() {
        val first = LocalDate.of(2026, 3, 1)
        val days = (0 until 31).map { day(first.plusDays(it.toLong()), 0) }
        rule.setContent { StepTheme { Box(Modifier.width(350.dp)) { MonthHeatmap(days, 8_000, 0, {}, DayOfWeek.MONDAY, Locale.US) } } }
        val sunday = rule.onNodeWithContentDescription("Mar 1, 0 steps").fetchSemanticsNode().boundsInRoot
        val monday = rule.onNodeWithContentDescription("Mar 2, 0 steps").fetchSemanticsNode().boundsInRoot
        assertTrue("Sunday the 1st sits in the last column", sunday.left > monday.left)
        assertTrue("The 2nd starts the next row", monday.top > sunday.top)
    }

    @Test
    fun heatmapShowsWeekdayHeadings() {
        val first = LocalDate.of(2026, 3, 1)
        rule.setContent { StepTheme { MonthHeatmap(listOf(day(first, 0)), 8_000, 0, {}, DayOfWeek.MONDAY, Locale.US) } }
        rule.onNodeWithText("M").assertIsDisplayed()
    }
}
