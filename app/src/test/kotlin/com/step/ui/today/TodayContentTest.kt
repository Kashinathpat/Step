package com.step.ui.today

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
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
        StepTheme(dynamicColor = false) {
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
        rule.onNodeWithText("of 8,000 steps").assertIsDisplayed()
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
        rule.onNodeWithText("14:00 - 1,234 steps").assertIsDisplayed()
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
}
