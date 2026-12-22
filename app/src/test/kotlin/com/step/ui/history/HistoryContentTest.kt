package com.step.ui.history

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasText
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
        metric("Steps", "18,000", "7,000 a day")
        metric("Distance", "13.50 km", "5.25 km a day")
        metric("Calories", "720 kcal", "280 a day")
        metric("Active time", "3h 00m", "1h 10m a day")
    }

    private fun metric(vararg texts: String) = rule.onNode(texts.map { hasText(it) }.reduce { a, b -> a and b }).assertIsDisplayed()

    @Test
    fun theAverageLeadsWithItsTrend() {
        show(weekState().copy(previousAverage = 5_000))
        rule.onNodeWithText("7,000").assertIsDisplayed()
        rule.onNodeWithText("average a day, without today").assertIsDisplayed()
        rule.onNodeWithText("+40% on week before").assertIsDisplayed()
    }

    @Test
    fun aPeriodWithOnlyTodayHasNoTrendYet() {
        val days = listOf(DayTotal(today, DayStats(300, 0.0, 0.0, 0, emptyList())))
        show(weekState().copy(days = days, summary = HistoryPeriods.summarize(days, 8_000, today), previousAverage = 5_000))
        rule.onNodeWithText("average a day").assertIsDisplayed()
        rule.onNodeWithText("on week before", substring = true).assertDoesNotExist()
    }

    @Test
    fun highlightsShowTheBestDayGoalDaysAndStreak() {
        show(weekState())
        rule.onNodeWithContentDescription("goal days 1 of 3").assertIsDisplayed()
        rule.onNodeWithContentDescription("best streak 1 day").assertIsDisplayed()
        rule.onNodeWithContentDescription("best, Tue 9,000").performClick()
        assertEquals(LocalDate.of(2026, 3, 10), opened)
    }

    @Test
    fun todayIsSelectedFirstAndDetailsOpensIt() {
        show(weekState())
        rule.onNodeWithText("Wednesday, 11 March").assertIsDisplayed()
        rule.onNodeWithText("4,000 steps").assertIsDisplayed()
        rule.onNodeWithText("3.00 km \u00B7 160 kcal").assertIsDisplayed()
        rule.onNodeWithText("Details").performClick()
        assertEquals(today, opened)
    }

    @Test
    fun tappingABarSelectsThatDay() {
        show(weekState())
        rule.onNodeWithContentDescription("Tuesday, 10 March, 9,000 steps").performClick()
        rule.onNodeWithText("9,000 steps").assertIsDisplayed()
        rule.onNodeWithText("Details").performClick()
        assertEquals(LocalDate.of(2026, 3, 10), opened)
    }

    @Test
    fun daysThatHaveNotHappenedCannotBePicked() {
        show(weekState())
        rule.onNodeWithContentDescription("Thursday, 12 March, no data yet").assertIsNotEnabled()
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
    fun theCalendarIsOnlyOfferedForMonths() {
        show(weekState())
        rule.onNodeWithText("Calendar").assertDoesNotExist()
    }

    @Test
    fun aMonthSwitchesBetweenBarsAndCalendarKeepingThePickedDay() {
        show(monthState())
        rule.onNodeWithText("Goal met").assertDoesNotExist()
        rule.onNodeWithText("Calendar").performClick()
        rule.onNodeWithText("Goal met").assertIsDisplayed()
        rule.onNodeWithContentDescription("Monday, 9 March, 5,000 steps").performClick()
        rule.onNodeWithText("Monday, 9 March").assertIsDisplayed()
        rule.onNodeWithText("Bars").performClick()
        rule.onNodeWithContentDescription("Monday, 9 March, 5,000 steps").assertIsSelected()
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
        rule.onNodeWithContentDescription("best day \u2013").assertIsDisplayed()
        rule.onNodeWithContentDescription("goal days 0 of 0").assertIsDisplayed()
        rule.onNodeWithContentDescription("best streak 0 days").assertIsDisplayed()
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

    private val march = HistoryState(
        period = Period.MONTH,
        range = DateRange(LocalDate.of(2026, 3, 1), LocalDate.of(2026, 3, 31)),
        today = LocalDate.of(2026, 3, 31),
        days = List(31) { DayTotal(LocalDate.of(2026, 3, 1).plusDays(it.toLong()), DayStats.EMPTY) },
    )

    @Test
    fun rangeLabels() {
        assertEquals("9 \u2013 15 Mar", rangeLabel(state(Period.WEEK, 7, start.plusDays(6)), Locale.US))
        assertEquals("9 Mar \u2013 3 Apr", rangeLabel(state(Period.WEEK, 7, LocalDate.of(2026, 4, 3)), Locale.US))
        assertEquals("March 2026", rangeLabel(march, Locale.US))
    }

    @Test
    fun offsetLabels() {
        assertEquals("This month", offsetLabel(march))
        assertEquals("Last month", offsetLabel(march.copy(offset = 1)))
        assertEquals("3 weeks ago", offsetLabel(march.copy(period = Period.WEEK, offset = 3)))
    }

    @Test
    fun trendLabelsNameTheEarlierPeriod() {
        val summary = HistoryPeriods.summarize(listOf(DayTotal(start, DayStats(7_500, 0.0, 0.0, 0, emptyList()))), 8_000, march.today)
        assertEquals("\u221225% on February", trendLabel(march.copy(summary = summary, previousAverage = 10_000), Locale.US))
        assertEquals("+0% on week before", trendLabel(march.copy(period = Period.WEEK, summary = summary, previousAverage = 7_500), Locale.US))
        assertEquals(null, trendLabel(march.copy(summary = summary), Locale.US))
    }

    @Test
    fun weekLabelsAreWeekdayNames() {
        assertEquals(listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun"), dayBars(state(Period.WEEK, 7, start.plusDays(6)), 0, Locale.US).map { it.label })
    }

    @Test
    fun monthLabelsMarkEveryFifthDayAndMakeRoomForTheSelectedOne() {
        fun labels(selected: Int) = dayBars(march, selected, Locale.US).map { it.label }.filter { it.isNotEmpty() }
        assertEquals(listOf("1", "5", "10", "15", "20", "22", "25", "30"), labels(21))
        assertEquals(listOf("1", "5", "10", "15", "21", "25", "30"), labels(20))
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

    private fun show(steps: Int, isToday: Boolean = false, onBack: () -> Unit = {}) {
        val stats = DayStats(steps, 6_000.0, 200.0, 4_000_000, listOf(Split(1, 1000.0, 600_000, true)))
        rule.setContent {
            StepTheme {
                DayDetailContent(
                    date = LocalDate.of(2026, 3, 10),
                    isToday = isToday,
                    state = TodayState(stats, List(24) { if (it == 9) 700 else 0 }, 8_000),
                    onBack = onBack,
                    contentPadding = PaddingValues(),
                )
            }
        }
    }

    @Test
    fun showsTheDayItsProgressAndSections() {
        show(8_321)
        rule.onNodeWithText("Tuesday").assertIsDisplayed()
        rule.onNodeWithText("10 March 2026").assertIsDisplayed()
        rule.onNodeWithContentDescription("8,321 of 8,000 steps. 321 over goal").assertIsDisplayed()
        rule.onNodeWithText("6.00 km").assertIsDisplayed()
        rule.onNodeWithText("200 kcal").assertIsDisplayed()
        rule.onNodeWithText("1h 06m").assertIsDisplayed()
        rule.onNodeWithText("average pace").assertIsDisplayed()
        rule.onNodeWithText("09:00\u201310:00 \u00B7 700").assertIsDisplayed()
        rule.onNodeWithText("Km 1").assertIsDisplayed()
    }

    @Test
    fun theBadgeFollowsTheOutcome() {
        show(5_900, isToday = true)
        rule.onNodeWithText("Today").assertIsDisplayed()
        rule.onNodeWithContentDescription("5,900 of 8,000 steps. 73% of goal").assertIsDisplayed()
    }

    @Test
    fun backButtonGoesBack() {
        var backs = 0
        show(1_000) { backs++ }
        rule.onNodeWithContentDescription("Back").performClick()
        assertEquals(1, backs)
    }
}
