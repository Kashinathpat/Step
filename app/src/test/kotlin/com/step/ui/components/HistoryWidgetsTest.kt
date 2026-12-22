package com.step.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.step.domain.DayStats
import com.step.domain.DayTotal
import com.step.ui.theme.StepTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.DayOfWeek
import java.time.LocalDate
import java.util.Locale

class DailyBarsMathTest {
    @Test
    fun theScaleAlwaysFitsTheGoalAndTheBestDay() {
        assertEquals(8_000 * 1.12f * 1.04f, DailyBarsMath.scaleMax(listOf(3_000), 8_000), 1e-2f)
        assertEquals(20_000 * 1.04f, DailyBarsMath.scaleMax(listOf(20_000), 8_000), 1e-2f)
        assertEquals(1f, DailyBarsMath.scaleMax(emptyList(), 0), 0f)
    }
}

@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h900dp")
class HistoryWidgetsTest {
    @get:Rule
    val rule = createComposeRule()

    private fun bars(vararg steps: Int) = steps.mapIndexed { i, s -> DayBar(s, "D$i", "Day $i, $s steps", enabled = s >= 0) }

    @Test
    fun dailyBarsReportTappedDaysAndIgnoreFutureOnes() {
        val picks = mutableListOf<Int>()
        rule.setContent { StepTheme { DailyBars(bars(5_000, 9_000, 0, -1), 8_000, 0, { picks += it }, wide = true) } }
        rule.onNodeWithContentDescription("Day 0, 5000 steps").assertIsSelected()
        rule.onNodeWithContentDescription("Day 1, 9000 steps").performClick()
        rule.onNodeWithContentDescription("Day 2, 0 steps").performClick()
        rule.onNodeWithContentDescription("Day 3, -1 steps").assertIsNotEnabled()
        assertEquals(listOf(1, 2), picks)
        rule.onNodeWithText("Goal 8,000").assertIsDisplayed()
    }

    @Test
    fun aMonthOfBarsIsTappableDayByDay() {
        val picks = mutableListOf<Int>()
        rule.setContent { StepTheme { DailyBars(bars(*IntArray(31) { it * 300 }), 8_000, 0, { picks += it }, wide = false) } }
        rule.onNodeWithContentDescription("Day 30, 9000 steps").performClick()
        assertEquals(listOf(30), picks)
    }

    @Test
    fun dailyBarsToleratesNoData() {
        rule.setContent { StepTheme { DailyBars(emptyList(), 8_000, -1, {}, wide = true) } }
        rule.onNodeWithText("Goal 8,000").assertIsDisplayed()
    }

    @Test
    fun segmentedControlShowsSelectionAndReportsTaps() {
        val taps = mutableListOf<Int>()
        rule.setContent { StepTheme { SegmentedButtons(listOf("Week", "Month"), 0, { taps += it }) } }
        rule.onNodeWithText("Week").assertIsSelected()
        rule.onNodeWithText("Month").performClick()
        assertEquals(listOf(1), taps)
    }

    @Test
    fun segmentedControlMovesItsSelection() {
        var selected by mutableIntStateOf(0)
        rule.setContent { StepTheme { SegmentedButtons(listOf("System", "Light", "Dark"), selected, { selected = it }) } }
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

    private val march = (1..31).map { day(LocalDate.of(2026, 3, it), if (it == 5) 9_000 else if (it == 6) 5_000 else 0) }

    private fun showCalendar(picks: MutableList<Int> = mutableListOf()) = rule.setContent {
        val cells = march.mapIndexed { i, d -> DayBar(d.stats.steps, "", "March ${i + 1}", enabled = i < 20) }
        StepTheme { Column { MonthCalendar(march, cells, 8_000, 4, { picks += it }, DayOfWeek.MONDAY, Locale.US) } }
    }

    @Test
    fun calendarReportsTheTappedDayAndLocksTheFuture() {
        val picks = mutableListOf<Int>()
        showCalendar(picks)
        rule.onNodeWithContentDescription("March 5").assertIsSelected()
        rule.onNodeWithContentDescription("March 6").performClick()
        rule.onNodeWithContentDescription("March 21").assertIsNotEnabled()
        assertEquals(listOf(5), picks)
    }

    @Test
    fun calendarStartsOnTheRightWeekday() {
        showCalendar()
        val sunday = rule.onNodeWithContentDescription("March 1").fetchSemanticsNode().boundsInRoot
        val monday = rule.onNodeWithContentDescription("March 2").fetchSemanticsNode().boundsInRoot
        assertTrue("Sunday the 1st sits in the last column", sunday.left > monday.left)
        assertTrue("The 2nd starts the next row", monday.top > sunday.top)
    }

    @Test
    fun calendarExplainsItsColors() {
        showCalendar()
        listOf("Goal met", "Over half", "Under half").forEach { rule.onNodeWithText(it).assertIsDisplayed() }
    }

    @Test
    fun metricsReadTogether() {
        rule.setContent { StepTheme { MetricGrid(listOf(Metric("66,003", "9,429 a day", "Steps"), Metric("49.44 km", "7.06 km a day", "Distance"), Metric("5", "odd one"))) } }
        rule.onNode(hasText("Steps") and hasText("66,003") and hasText("9,429 a day")).assertIsDisplayed()
        rule.onNodeWithText("odd one").assertIsDisplayed()
    }
}
