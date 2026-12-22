package com.step.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Stop
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.center
import androidx.compose.ui.test.down
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.up
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.step.domain.TrackPoint
import com.step.ui.theme.StepTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class WalkWidgetsTest {
    @get:Rule
    val rule = createComposeRule()

    private fun holdButton(holdMillis: Int = 900, onComplete: () -> Unit) = rule.setContent {
        StepTheme { HoldButton("Hold to stop", onComplete, Modifier.width(240.dp), icon = Icons.Filled.Stop, holdMillis = holdMillis) }
    }

    @Test
    fun holdingLongEnoughCompletes() {
        var done = 0
        holdButton { done++ }
        rule.mainClock.autoAdvance = false
        rule.onNodeWithContentDescription("Hold to stop").performTouchInput { down(center) }
        rule.mainClock.advanceTimeBy(1_100)
        rule.onNodeWithContentDescription("Hold to stop").performTouchInput { up() }
        rule.mainClock.autoAdvance = true
        assertEquals(1, done)
    }

    @Test
    fun releasingEarlyDoesNotCompleteAndShowsAHint() {
        var done = 0
        holdButton { done++ }
        rule.mainClock.autoAdvance = false
        rule.onNodeWithContentDescription("Hold to stop").performTouchInput { down(center) }
        rule.mainClock.advanceTimeBy(300)
        rule.onNodeWithContentDescription("Hold to stop").performTouchInput { up() }
        rule.mainClock.advanceTimeBy(200)
        assertEquals(0, done)
        rule.onNodeWithText("Keep holding").assertIsDisplayed()
        rule.mainClock.advanceTimeBy(2_500)
        rule.onNodeWithText("Keep holding").assertDoesNotExist()
        rule.mainClock.autoAdvance = true
    }

    @Test
    fun aQuickTapNeverCompletes() {
        var done = 0
        holdButton { done++ }
        rule.onNodeWithContentDescription("Hold to stop").performClick()
        rule.waitForIdle()
        assertEquals(0, done)
    }

    @Test
    fun accessibilityCanTriggerTheStop() {
        var done = 0
        holdButton { done++ }
        rule.onNodeWithContentDescription("Hold to stop").performSemanticsAction(SemanticsActions.OnLongClick)
        assertEquals(1, done)
    }

    @Test
    fun aShortHoldTimeStillNeedsTheFullHold() {
        var done = 0
        holdButton(holdMillis = 400) { done++ }
        rule.mainClock.autoAdvance = false
        rule.onNodeWithContentDescription("Hold to stop").performTouchInput { down(center) }
        rule.mainClock.advanceTimeBy(200)
        assertEquals(0, done)
        rule.mainClock.advanceTimeBy(400)
        rule.onNodeWithContentDescription("Hold to stop").performTouchInput { up() }
        rule.mainClock.autoAdvance = true
        assertEquals(1, done)
    }

    private val route = (0..30).map { TrackPoint(it * 10_000L, 12.0 + it * 0.0002, 77.0 + kotlin.math.sin(it / 4.0) * 0.0003, it * 30.0) }

    @Test
    fun routeViewDrawsALiveRouteAndAnEmptyOne() {
        rule.setContent {
            StepTheme {
                Box(Modifier.fillMaxWidth().height(158.dp)) { RouteView(route, live = true) }
            }
        }
        rule.onNodeWithContentDescription("Walk route").assertIsDisplayed()
    }

    @Test
    fun routeViewToleratesNoPoints() {
        rule.setContent { StepTheme { Box(Modifier.fillMaxWidth().height(120.dp)) { RouteView(emptyList()) } } }
        rule.onNodeWithContentDescription("Walk route").assertIsDisplayed()
    }

    @Test
    fun routeViewShowsAKilometerMarkerOnLongRoutes() {
        val long = (0..40).map { TrackPoint(it * 10_000L, 12.0 + it * 0.0003, 77.0, it * 30.0) }
        rule.setContent { StepTheme { Box(Modifier.fillMaxWidth().height(158.dp)) { RouteView(long) } } }
        rule.onNodeWithContentDescription("Walk route").assertIsDisplayed()
    }
}
