package com.step.ui.history

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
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

    private fun days() = stepsByDay.mapIndexed { i, steps ->
        DayTotal(start.plusDays(i.toLong()), DayStats(steps, steps * 0.75, 0.0, 0, emptyList()))
    }

    private fun state(canGoNext: Boolean = false, period: Period = Period.WEEK): HistoryState {
        val days = days()
        return HistoryState(
            period = period,
            range = DateRange(start, start.plusDays(6)),
            today = today,
            days = days,
            goal = 8_000,
            summary = HistoryPeriods.summarize(days, 8_000, today),
            canGoNext = canGoNext,
        )
    }

    private var period: Period? = null
    private var previous = 0
    private var next = 0
    private var opened: LocalDate? = null

    private fun show(state: HistoryState) = rule.setContent {
        StepTheme(dynamicColor = false) {
            HistoryContent(
                state = state,
                onPeriodChange = { period = it },
                onPrevious = { previous++ },
                onNext = { next++ },
                onOpenDay = { opened = it },
                contentPadding = PaddingValues(),
            )
        }
    }

    @Test
    fun showsSummaryTiles() {
        show(state())
        rule.onNodeWithContentDescription("Total steps 18,000").assertIsDisplayed()
        rule.onNodeWithContentDescription("Daily average 6,000").assertIsDisplayed()
        rule.onNodeWithContentDescription("Best day 9,000").assertIsDisplayed()
        rule.onNodeWithContentDescription("Goal reached 1/3 days").assertIsDisplayed()
    }

    @Test
    fun readoutDefaultsToToday() {
        show(state())
        rule.onNodeWithText("Wed, 11 Mar").assertIsDisplayed()
        rule.onNodeWithText("4,000 steps - 3.00 km").assertIsDisplayed()
    }

    @Test
    fun detailsButtonOpensSelectedDay() {
        show(state())
        rule.onNodeWithText("Details").performClick()
        assertEquals(today, opened)
    }

    @Test
    fun periodSelectorReportsChoice() {
        show(state())
        rule.onNodeWithText("Month").performClick()
        assertEquals(Period.MONTH, period)
    }

    @Test
    fun nextIsDisabledOnCurrentPeriod() {
        show(state(canGoNext = false))
        rule.onNodeWithContentDescription("Next").assertIsNotEnabled()
        rule.onNodeWithContentDescription("Previous").assertIsEnabled().performClick()
        assertEquals(1, previous)
    }

    @Test
    fun swipingMovesBetweenPeriods() {
        show(state(canGoNext = true))
        rule.onNodeWithTag(HISTORY_CONTENT_TAG).performTouchInput { swipeRight() }
        assertEquals(1, previous)
        rule.onNodeWithTag(HISTORY_CONTENT_TAG).performTouchInput { swipeLeft() }
        assertEquals(1, next)
    }

    @Test
    fun swipingForwardIsIgnoredOnCurrentPeriod() {
        show(state(canGoNext = false))
        rule.onNodeWithTag(HISTORY_CONTENT_TAG).performTouchInput { swipeLeft() }
        assertEquals(0, next)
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
}

@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h3000dp")
class DayDetailContentTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun showsDayTotalsAndBack() {
        var backs = 0
        val stats = DayStats(
            steps = 8_321,
            distanceMeters = 6_000.0,
            activeKcal = 200.0,
            activeMillis = 4_000_000,
            splits = listOf(Split(1, 1000.0, 600_000, true)),
        )
        rule.setContent {
            StepTheme(dynamicColor = false) {
                DayDetailContent(
                    date = LocalDate.of(2026, 3, 10),
                    state = TodayState(stats, List(24) { if (it == 9) 700 else 0 }, 8_000),
                    onBack = { backs++ },
                    contentPadding = PaddingValues(),
                )
            }
        }
        rule.onNodeWithText("8,321 steps").assertIsDisplayed()
        rule.onNodeWithContentDescription("Distance 6.00 km").assertIsDisplayed()
        rule.onNodeWithText("09:00 - 700 steps").assertIsDisplayed()
        rule.onNodeWithText("Km 1").assertIsDisplayed()
        rule.onNodeWithContentDescription("Back").performClick()
        assertEquals(1, backs)
    }
}
