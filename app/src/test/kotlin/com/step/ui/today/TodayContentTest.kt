package com.step.ui.today

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.click
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.geometry.Offset
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.step.domain.DayStats
import com.step.domain.DayTotal
import com.step.domain.Split
import com.step.ui.theme.StepTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h3000dp")
class TodayContentTest {
    @get:Rule
    val rule = createComposeRule()

    private val stats = DayStats(
        steps = 6543,
        distanceMeters = 4200.0,
        activeKcal = 151.7,
        activeMillis = 3_000_000,
        splits = listOf(
            Split(1, 1000.0, 600_000, true),
            Split(2, 1000.0, 540_000, true),
            Split(3, 1000.0, 580_000, true),
            Split(4, 200.0, 120_000, false),
        ),
    )

    private val today = LocalDate.of(2026, 3, 10)
    private val week = (6L downTo 0L).map { DayTotal(today.minusDays(it), stats.copy(steps = if (it == 0L) 6_543 else 7_000 + it.toInt() * 400)) }
    private val loaded = TodayState(stats, List(24) { if (it == 14) 1_234 else if (it == 19) 640 else 0 }, 8000, week, loaded = true)
    private var openedDay: LocalDate? = null
    private var walks = 0

    private fun show(
        state: TodayState,
        permission: Boolean = true,
        sensor: Boolean = true,
        walking: Boolean = false,
        stalled: Boolean = false,
        onGrant: () -> Unit = {},
    ) = rule.setContent {
        StepTheme {
            TodayContent(
                state = state,
                permissionGranted = permission,
                sensorAvailable = sensor,
                sensorStalled = stalled,
                onGrantPermission = onGrant,
                onOpenDay = { openedDay = it },
                onStartWalk = if (walking) null else ({ walks++ }),
                contentPadding = PaddingValues(),
            )
        }
    }

    @Test
    fun showsTheCountGoalAndTiles() {
        show(loaded)
        rule.onNodeWithContentDescription("6,543 of 8,000 steps. 1,457 to go \u00B7 15 min").assertIsDisplayed()
        rule.onNodeWithContentDescription("distance 4.20 km").assertIsDisplayed()
        rule.onNodeWithContentDescription("calories 151").assertIsDisplayed()
        rule.onNodeWithContentDescription("active 50m").assertIsDisplayed()
    }

    @Test
    fun theWeekShowsWhichDaysMetTheGoalAndOpensThem() {
        show(loaded)
        rule.onNodeWithText("4 of 7 at goal").assertIsDisplayed()
        rule.onNodeWithContentDescription("Today, 6,543 steps").assertIsDisplayed()
        rule.onNodeWithContentDescription("Wednesday, 9,400 steps, goal reached").performClick()
        assertEquals(LocalDate.of(2026, 3, 4), openedDay)
    }

    @Test
    fun listsEachKilometerSplitWithTheAverage() {
        show(loaded)
        rule.onNodeWithText("Km 1").assertIsDisplayed()
        rule.onNodeWithText("09:00").assertIsDisplayed()
        rule.onNodeWithText("0.20 km").assertIsDisplayed()
        rule.onNodeWithText("9:35 /km average").assertIsDisplayed()
        rule.onNodeWithContentDescription("Fastest").assertIsDisplayed()
    }

    @Test
    fun splitsStayHiddenBeforeTheFirstKilometer() {
        show(loaded.copy(stats = stats.copy(splits = listOf(Split(1, 400.0, 240_000, false)))))
        rule.onNodeWithText("Time per km").assertDoesNotExist()
    }

    @Test
    fun aNewDayStartsEmpty() {
        show(TodayState(loaded = true))
        rule.onNodeWithContentDescription("0 of 8,000 steps. Take your first step").assertIsDisplayed()
        rule.onNodeWithText("No steps yet").assertIsDisplayed()
    }

    @Test
    fun hourlyReadoutDefaultsToTheBusiestHour() {
        show(loaded)
        rule.onNodeWithText("14:00\u201315:00 \u00B7 1,234").assertIsDisplayed()
    }

    @Test
    fun tappingAnHourBarSelectsThatHour() {
        show(loaded)
        rule.onNodeWithContentDescription("Hourly steps chart, 1,874 steps in total")
            .performTouchInput { click(Offset(width * (19.5f / 24f), height * 0.6f)) }
        rule.onNodeWithText("19:00\u201320:00 \u00B7 640").assertIsDisplayed()
    }

    @Test
    fun draggingAcrossTheChartScrubsThroughHours() {
        show(loaded.copy(hourly = List(24) { it * 10 }))
        rule.onNodeWithContentDescription("Hourly steps chart, 2,760 steps in total")
            .performTouchInput { swipe(Offset(width * (3.5f / 24f), height * 0.6f), Offset(width * (10.5f / 24f), height * 0.6f)) }
        rule.onNodeWithText("10:00\u201311:00 \u00B7 100").assertIsDisplayed()
    }

    @Test
    fun startWalkIsOfferedUnlessAWalkIsRunning() {
        show(loaded)
        rule.onNodeWithContentDescription("Start walk").performClick()
        assertEquals(1, walks)
    }

    @Test
    fun startWalkIsHiddenDuringAWalk() {
        show(loaded, walking = true)
        rule.onNodeWithContentDescription("Start walk").assertDoesNotExist()
    }

    @Test
    fun permissionNoticeInvokesCallback() {
        var granted = 0
        show(TodayState(), permission = false, onGrant = { granted++ })
        rule.onNodeWithText("Allow physical activity access to count your steps.").assertIsDisplayed()
        rule.onNodeWithText("Allow").performClick()
        assertEquals(1, granted)
    }

    @Test
    fun missingSensorIsExplained() {
        show(TodayState(), sensor = false)
        rule.onNodeWithText("This phone has no step counter sensor, so steps cannot be tracked.").assertIsDisplayed()
    }

    @Test
    fun aSensorThatDoesNotRespondIsExplained() {
        show(loaded, stalled = true)
        rule.onNodeWithText("The step sensor is not responding", substring = true).assertExists()
    }
}
