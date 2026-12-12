package com.step.ui.history

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.step.domain.DateRange
import com.step.domain.DayStats
import com.step.domain.DayTotal
import com.step.domain.HistoryPeriods
import com.step.domain.Period
import com.step.domain.Split
import com.step.ui.components.charts.ChartGutter
import com.step.ui.theme.StepTheme
import com.step.ui.today.TodayState
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.DayOfWeek
import java.time.LocalDate
import java.util.Locale

@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h3000dp")
class HistoryContentTest {
    @get:Rule
    val rule = createComposeRule()

    private val start = LocalDate.of(2026, 3, 9)
    private val today = LocalDate.of(2026, 3, 11)
    private val stepsByDay = listOf(5_000, 9_000, 4_000, 0, 0, 0, 0)

    private fun day(date: LocalDate, steps: Int) =
        DayTotal(date, DayStats(steps, steps * 0.75, steps * 0.04, steps * 600L, emptyList()))

    private fun weekState(canGoNext: Boolean = false): HistoryState {
        val days = stepsByDay.mapIndexed { i, s -> day(start.plusDays(i.toLong()), s) }
        return HistoryState(
            period = Period.WEEK, range = DateRange(start, start.plusDays(6)), today = today, days = days,
            goal = 8_000, summary = HistoryPeriods.summarize(days, 8_000, today), canGoNext = canGoNext,
        )
    }

    private fun monthState(): HistoryState {
        val first = LocalDate.of(2026, 3, 1)
        val days = (0 until 31).map { day(first.plusDays(it.toLong()), if (it in 8..10) listOf(5_000, 9_000, 4_000)[it - 8] else 0) }
        return HistoryState(
            period = Period.MONTH, range = DateRange(first, first.plusDays(30)), today = today, days = days,
            goal = 8_000, summary = HistoryPeriods.summarize(days, 8_000, today),
        )
    }

    private var period: Period? = null
    private var previous = 0
    private var next = 0
    private var opened: LocalDate? = null

    private fun show(state: HistoryState) = rule.setContent {
        StepTheme {
            HistoryContent(state, { period = it }, { previous++ }, { next++ }, { opened = it }, PaddingValues())
        }
    }

    @Test
    fun showsTotalsAndAveragesForEveryMetric() {
        show(weekState())
        rule.onNodeWithContentDescription("Steps 18,000").assertIsDisplayed()
        rule.onNodeWithText("Avg 6,000 /d").assertIsDisplayed()
        rule.onNodeWithContentDescription("Distance 13.5 km").assertIsDisplayed()
        rule.onNodeWithText("Avg 4.5 km /d").assertIsDisplayed()
        rule.onNodeWithContentDescription("Calories 720 kcal").assertIsDisplayed()
        rule.onNodeWithText("Avg 240 /d").assertIsDisplayed()
        rule.onNodeWithContentDescription("Time 3h 00m").assertIsDisplayed()
        rule.onNodeWithText("Avg 1h 00m /d").assertIsDisplayed()
    }

    @Test
    fun highlightPillsShowTheBestDayAndGoalDays() {
        show(weekState())
        rule.onNodeWithText("Best day \u00B7 Tue").assertIsDisplayed()
        rule.onNodeWithText("9,000").assertIsDisplayed()
        rule.onNodeWithText("Goal reached").assertIsDisplayed()
        rule.onNodeWithText("1/3 days").assertIsDisplayed()
    }

    @Test
    fun tappingTheBestDayPillOpensThatDay() {
        show(weekState())
        rule.onNodeWithText("Best day \u00B7 Tue").performClick()
        assertEquals(LocalDate.of(2026, 3, 10), opened)
    }

    @Test
    fun readoutDefaultsToTodayAndDetailsOpensIt() {
        show(weekState())
        rule.onNodeWithText("Wed, 11 Mar").assertIsDisplayed()
        rule.onNodeWithText("4,000 steps \u00B7 3.00 km").assertIsDisplayed()
        rule.onNodeWithText("Details").performClick()
        assertEquals(today, opened)
    }

    @Test
    fun tappingABarSelectsThatDay() {
        show(weekState())
        rule.onNodeWithContentDescription("Daily steps chart, 18,000 steps in this period")
            .performTouchInput { click(Offset(ChartGutter.toPx() + (width - ChartGutter.toPx()) * (1.5f / 7f), height * 0.8f)) }
        rule.onNodeWithText("Tue, 10 Mar").assertIsDisplayed()
        rule.onNodeWithText("9,000 steps \u00B7 6.75 km").assertIsDisplayed()
        rule.onNodeWithText("Details").performClick()
        assertEquals(LocalDate.of(2026, 3, 10), opened)
    }

    @Test
    fun periodSwitchShowsTheCurrentChoiceAndReportsChanges() {
        show(weekState())
        rule.onNodeWithText("Week").assertIsSelected()
        rule.onNodeWithText("Month").performClick()
        assertEquals(Period.MONTH, period)
    }

    @Test
    fun nextIsDisabledOnTheCurrentPeriod() {
        show(weekState(canGoNext = false))
        rule.onNodeWithContentDescription("Next").assertIsNotEnabled()
        rule.onNodeWithContentDescription("Previous").assertIsEnabled().performClick()
        assertEquals(1, previous)
    }

    @Test
    fun swipingMovesBetweenPeriods() {
        show(weekState(canGoNext = true))
        rule.onNodeWithTag(HISTORY_CONTENT_TAG).performTouchInput { swipeRight() }
        assertEquals(1, previous)
        rule.onNodeWithTag(HISTORY_CONTENT_TAG).performTouchInput { swipeLeft() }
        assertEquals(1, next)
    }

    @Test
    fun swipingForwardIsIgnoredOnCurrentPeriod() {
        show(weekState(canGoNext = false))
        rule.onNodeWithTag(HISTORY_CONTENT_TAG).performTouchInput { swipeLeft() }
        assertEquals(0, next)
    }

    @Test
    fun heatmapToggleOnlyExistsForMonths() {
        show(weekState())
        rule.onNodeWithText("Heatmap").assertDoesNotExist()
    }

    @Test
    fun monthCanSwitchBetweenBarsAndHeatmap() {
        show(monthState())
        rule.onNodeWithText("Month").assertIsSelected()
        rule.onNodeWithText("Heatmap").performClick()
        rule.onNodeWithContentDescription("Mar 10, 9,000 steps").assertIsDisplayed()
        rule.onNodeWithText("Bars").performClick()
        rule.onNodeWithContentDescription("Mar 10, 9,000 steps").assertDoesNotExist()
        rule.onNodeWithText("Heatmap").assertIsDisplayed()
    }

    @Test
    fun tappingAHeatmapCellSelectsThatDay() {
        show(monthState())
        rule.onNodeWithText("Heatmap").performClick()
        rule.onNodeWithContentDescription("Mar 9, 5,000 steps").performClick()
        rule.onNodeWithText("Mon, 9 Mar").assertIsDisplayed()
        rule.onNodeWithText("5,000 steps \u00B7 3.75 km").assertIsDisplayed()
    }

    @Test
    fun anEmptyPeriodSaysSo() {
        show(weekState().copy(days = emptyList(), summary = null))
        rule.onNodeWithText("No data for this period.").assertIsDisplayed()
    }

    @Test
    fun weekWithoutAnyDataShowsZeros() {
        val days = (0 until 7).map { day(start.plusDays(it.toLong()), 0) }
        show(weekState().copy(days = days, summary = HistoryPeriods.summarize(days, 8_000, today)))
        rule.onNodeWithContentDescription("Steps 0").assertIsDisplayed()
        rule.onNodeWithText("Best day").assertIsDisplayed()
        rule.onNodeWithText("0/0 days").assertIsDisplayed()
    }
}

class HistoryFormattingTest {
    private val start = LocalDate.of(2026, 3, 9)

    private fun state(period: Period, days: Int, rangeEnd: LocalDate) = HistoryState(
        period = period,
        range = DateRange(start, rangeEnd),
        today = start,
        days = List(days) { DayTotal(start.plusDays(it.toLong()), DayStats.EMPTY) },
    )

    @Test
    fun rangeLabels() {
        assertEquals("9 Mar - 15 Mar", rangeLabel(state(Period.WEEK, 7, start.plusDays(6)), Locale.US))
        val month = HistoryState(
            period = Period.MONTH,
            range = DateRange(LocalDate.of(2026, 3, 1), LocalDate.of(2026, 3, 31)),
            today = start,
        )
        assertEquals("March 2026", rangeLabel(month, Locale.US))
    }

    @Test
    fun weekLabelsAreWeekdayNames() {
        assertEquals(listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun"), chartLabels(state(Period.WEEK, 7, start.plusDays(6)), Locale.US))
    }

    @Test
    fun monthLabelsMarkEveryFifthDay() {
        val first = LocalDate.of(2026, 3, 1)
        val month = HistoryState(
            period = Period.MONTH,
            range = DateRange(first, LocalDate.of(2026, 3, 31)),
            today = first,
            days = List(31) { DayTotal(first.plusDays(it.toLong()), DayStats.EMPTY) },
        )
        val labels = chartLabels(month, Locale.US)
        assertEquals(listOf("1", "5", "10", "15", "20", "25", "30"), labels.filter { it.isNotEmpty() })
    }

    @Test
    fun dayLabelIsShort() {
        assertEquals("Wed, 11 Mar", dayLabel(LocalDate.of(2026, 3, 11), Locale.US))
    }

    @Test
    fun stateRemembersTheFirstDayOfTheWeek() {
        assertEquals(DayOfWeek.MONDAY, state(Period.WEEK, 7, start.plusDays(6)).firstDayOfWeek)
    }
}

@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h3000dp")
class DayDetailContentTest {
    @get:Rule
    val rule = createComposeRule()

    private fun show(steps: Int, onBack: () -> Unit = {}) {
        val stats = DayStats(steps, 6_000.0, 200.0, 4_000_000, listOf(Split(1, 1000.0, 600_000, true)))
        rule.setContent {
            StepTheme {
                DayDetailContent(
                    date = LocalDate.of(2026, 3, 10),
                    state = TodayState(stats, List(24) { if (it == 9) 700 else 0 }, 8_000),
                    onBack = onBack,
                    contentPadding = PaddingValues(),
                )
            }
        }
    }

    @Test
    fun showsDayTotalsTilesAndSections() {
        show(8_321)
        rule.onNodeWithText("8,321 steps").assertIsDisplayed()
        rule.onNodeWithText("Tuesday, March 10, 2026").assertIsDisplayed()
        rule.onNodeWithContentDescription("Distance 6.00 km").assertIsDisplayed()
        rule.onNodeWithContentDescription("Calories 200 kcal").assertIsDisplayed()
        rule.onNodeWithContentDescription("Active time 1h 06m").assertIsDisplayed()
        rule.onNodeWithText("09:00 - 10:00 \u00B7 700 steps").assertIsDisplayed()
        rule.onNodeWithText("Km 1").assertIsDisplayed()
    }

    @Test
    fun badgeShowsOverflowWhenTheGoalWasExceeded() {
        show(8_321)
        rule.onNodeWithText("Overflow +321").assertIsDisplayed()
    }

    @Test
    fun badgeShowsGoalMetExactly() {
        show(8_000)
        rule.onNodeWithText("Goal Met").assertIsDisplayed()
    }

    @Test
    fun badgeShowsPercentWhenBelowTheGoal() {
        show(5_900)
        rule.onNodeWithText("73% of goal").assertIsDisplayed()
    }

    @Test
    fun backButtonGoesBack() {
        var backs = 0
        show(1_000) { backs++ }
        rule.onNodeWithContentDescription("Back").performClick()
        assertEquals(1, backs)
    }
}
