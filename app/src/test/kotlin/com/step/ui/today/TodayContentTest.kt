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

    private fun show(
        state: TodayState,
        permission: Boolean = true,
        sensor: Boolean = true,
        onGrant: () -> Unit = {},
    ) = rule.setContent {
        StepTheme() {
            TodayContent(
                state = state,
                date = LocalDate.of(2026, 3, 10),
                nowHour = 14,
                permissionGranted = permission,
                sensorAvailable = sensor,
                onGrantPermission = onGrant,
                contentPadding = PaddingValues(),
            )
        }
    }

    @Test
    fun showsLiveCountGoalAndStats() {
        show(TodayState(stats, List(24) { if (it == 14) 500 else 0 }, 8000))
        rule.onNodeWithContentDescription("6,543").assertIsDisplayed()
        rule.onNodeWithText("of 8,000 daily steps").assertIsDisplayed()
        rule.onNodeWithText("81.8%").assertIsDisplayed()
        rule.onNodeWithText("Tuesday, Mar 10").assertIsDisplayed()
        rule.onNodeWithContentDescription("Distance 4.20 km").assertIsDisplayed()
        rule.onNodeWithContentDescription("Active calories 151 kcal").assertIsDisplayed()
        rule.onNodeWithContentDescription("Active time 50m").assertIsDisplayed()
        rule.onNodeWithContentDescription("Avg pace 11:54 /km").assertIsDisplayed()
    }

    @Test
    fun listsEachKilometerSplit() {
        show(TodayState(stats, List(24) { 0 }, 8000))
        rule.onNodeWithText("Km 1").assertIsDisplayed()
        rule.onNodeWithText("10:00").assertIsDisplayed()
        rule.onNodeWithText("09:00").assertIsDisplayed()
        rule.onNodeWithText("Km 3").assertIsDisplayed()
        rule.onNodeWithText("0.20 km").assertIsDisplayed()
    }

    @Test
    fun showsEmptyStateWithoutSplits() {
        show(TodayState())
        rule.onNodeWithText("Walk a full kilometer to see your split times.").assertIsDisplayed()
    }

    @Test
    fun hourlyReadoutDefaultsToCurrentHour() {
        show(TodayState(stats, List(24) { if (it == 14) 1234 else 0 }, 8000))
        rule.onNodeWithText("14:00 \u00B7 1,234 steps").assertIsDisplayed()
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

    private fun stateWithSteps(steps: Int, goal: Int = 8000) = TodayState(stats.copy(steps = steps), List(24) { if (it == 18) 900 else 0 }, goal)

    @Test
    fun tappingTheHeroTogglesTheHint() {
        show(TodayState(stats, List(24) { 0 }, 8000))
        rule.onNodeWithText("1,457 left \u00B7 ~15 min walk").assertDoesNotExist()
        rule.onNodeWithText("Tuesday, Mar 10").performClick()
        rule.onNodeWithText("1,457 left \u00B7 ~15 min walk").assertIsDisplayed()
        rule.onNodeWithText("Tuesday, Mar 10").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("1,457 left \u00B7 ~15 min walk").assertDoesNotExist()
    }

    @Test
    fun goingOverTheGoalShowsLapAndTheOverflowPill() {
        show(stateWithSteps(13_500, 10_000))
        rule.onNodeWithText("Lap 2 \u00B7 135%").assertIsDisplayed()
        rule.onNodeWithText("+3,500 over goal").assertIsDisplayed()
    }

    @Test
    fun belowTheGoalThereIsNoOverflowPill() {
        show(stateWithSteps(2_000, 10_000))
        rule.onNodeWithText("20.0%").assertIsDisplayed()
        rule.onNodeWithText("+0 over goal").assertDoesNotExist()
    }

    @Test
    fun tappingATileOpensItsInsightAndTappingAgainCloses() {
        show(TodayState(stats, List(24) { 0 }, 8000, heightCm = 176f, weightKg = 72f))
        rule.onNodeWithContentDescription("Distance 4.20 km").performClick()
        rule.onNodeWithText("Stride calibration x1.00").assertIsDisplayed()
        rule.onNodeWithContentDescription("Distance 4.20 km").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("Stride calibration x1.00").assertDoesNotExist()
    }

    @Test
    fun switchingTilesChangesTheInsight() {
        show(TodayState(stats, List(24) { if (it == 14) 900 else 0 }, 8000, heightCm = 176f, weightKg = 72f))
        rule.onNodeWithContentDescription("Distance 4.20 km").performClick()
        rule.onNodeWithContentDescription("Active time 50m").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("Movement cadence").assertIsDisplayed()
        rule.onNodeWithText("Stride calibration x1.00").assertDoesNotExist()
    }

    @Test
    fun theCloseButtonDismissesTheInsight() {
        show(TodayState(stats, List(24) { 0 }, 8000))
        rule.onNodeWithContentDescription("Avg pace 11:54 /km").performClick()
        rule.onNodeWithText("Fastest split: Km 2 \u00B7 09:00").assertIsDisplayed()
        rule.onNodeWithContentDescription("Close insight").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("Fastest split: Km 2 \u00B7 09:00").assertDoesNotExist()
    }

    @Test
    fun tappingAnHourBarSelectsThatHour() {
        val hourly = List(24) { if (it == 19) 640 else 0 }
        show(TodayState(stats, hourly, 8000))
        rule.onNodeWithContentDescription("Hourly steps chart, 640 steps in total")
            .performTouchInput { click(Offset(width * (19.5f / 24f), height * 0.6f)) }
        rule.onNodeWithText("19:00 \u00B7 640 steps").assertIsDisplayed()
    }

    @Test
    fun draggingAcrossTheChartScrubsThroughHours() {
        val hourly = List(24) { it * 10 }
        show(TodayState(stats, hourly, 8000))
        rule.onNodeWithContentDescription("Hourly steps chart, 2,760 steps in total")
            .performTouchInput { swipe(Offset(width * (3.5f / 24f), height * 0.6f), Offset(width * (10.5f / 24f), height * 0.6f)) }
        rule.onNodeWithText("10:00 \u00B7 100 steps").assertIsDisplayed()
    }

    @Test
    fun theFastestSplitGetsABoltAndATrendLineAppears() {
        show(TodayState(stats, List(24) { 0 }, 8000))
        rule.onNodeWithContentDescription("Fastest").assertIsDisplayed()
        rule.onNodeWithContentDescription("Split time trend").assertIsDisplayed()
    }

    @Test
    fun tappingASplitRowKeepsTheListIntact() {
        show(TodayState(stats, List(24) { 0 }, 8000))
        rule.onNodeWithText("Km 1").performClick()
        rule.onNodeWithText("Km 3").assertIsDisplayed()
        rule.onNodeWithText("0.20 km").assertIsDisplayed()
    }
}
