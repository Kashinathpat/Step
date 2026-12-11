package com.step.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.step.domain.Split
import com.step.ui.theme.StepTheme
import com.step.ui.today.LiquidHero
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

class EqualizerMathTest {
    @Test
    fun scaleNeverDropsBelowTheMinimum() {
        assertEquals(1_400, EqualizerMath.scaleMax(List(24) { 0 }))
        assertEquals(1_400, EqualizerMath.scaleMax(listOf(300, 900)))
        assertEquals(2_500, EqualizerMath.scaleMax(listOf(300, 2_500)))
    }

    @Test
    fun barHeightsAreProportionalWithAFloor() {
        assertEquals(0.05f, EqualizerMath.heightFraction(0, 1_400), 0f)
        assertEquals(0.08f, EqualizerMath.heightFraction(10, 1_400), 0f)
        assertEquals(0.5f, EqualizerMath.heightFraction(700, 1_400), 1e-6f)
        assertEquals(1f, EqualizerMath.heightFraction(5_000, 1_400), 0f)
    }

    @Test
    fun peakIsTheLargestPositiveHour() {
        assertNull(EqualizerMath.peakIndex(List(24) { 0 }))
        assertEquals(18, EqualizerMath.peakIndex(List(24) { if (it == 18) 1_390 else 100 }))
    }

    @Test
    fun neighboursBulgeOnlyWhileDragging() {
        assertEquals(1.28f, EqualizerMath.magnet(10, 10, dragging = true), 1e-6f)
        assertEquals(1.18f, EqualizerMath.magnet(11, 10, dragging = true), 1e-6f)
        assertEquals(1.08f, EqualizerMath.magnet(8, 10, dragging = true), 1e-6f)
        assertEquals(1f, EqualizerMath.magnet(7, 10, dragging = true), 0f)
        assertEquals(1f, EqualizerMath.magnet(10, 10, dragging = false), 0f)
    }

    @Test
    fun theValuePillStaysInsideTheCard() {
        assertEquals(-0.76f, EqualizerMath.pillBias(0, 24), 1e-5f)
        assertEquals(0.76f, EqualizerMath.pillBias(23, 24), 1e-5f)
        assertEquals(0f, EqualizerMath.pillBias(11, 24) + EqualizerMath.pillBias(12, 24), 1e-5f)
    }

    @Test
    fun calloutFormatsHourAndSteps() {
        assertEquals("07:00 \u00B7 1,234 steps", EqualizerMath.callout(7, 1_234))
    }
}

class LadderMathTest {
    private fun split(i: Int, seconds: Int, complete: Boolean = true) = Split(i, if (complete) 1000.0 else 300.0, seconds * 1000L, complete)

    @Test
    fun scaleUsesAtLeastTwelveMinutes() {
        assertEquals(720_000L, LadderMath.scaleMillis(listOf(split(1, 600))))
        assertEquals(900_000L, LadderMath.scaleMillis(listOf(split(1, 600), split(2, 900))))
        assertEquals(720_000L, LadderMath.scaleMillis(emptyList()))
    }

    @Test
    fun barWidthsFollowTimeWithBounds() {
        val scale = 720_000L
        assertEquals(0.38f, LadderMath.fraction(split(1, 100), scale), 0f)
        assertEquals(0.98f, LadderMath.fraction(split(1, 720), scale), 1e-6f)
        assertEquals(0.98f, LadderMath.fraction(split(1, 2_000), scale), 1e-6f)
        assertEquals(LadderMath.PARTIAL_FRACTION, LadderMath.fraction(split(3, 100, complete = false), scale), 0f)
    }

    @Test
    fun fastestNeedsAtLeastTwoCompleteKilometers() {
        assertNull(LadderMath.fastest(listOf(split(1, 600))))
        assertNull(LadderMath.fastest(listOf(split(1, 600), split(2, 300, complete = false))))
        assertEquals(2, LadderMath.fastest(listOf(split(1, 700), split(2, 600), split(3, 650)))?.index)
    }

    @Test
    fun trendIsNormalizedAndNeedsTwoPoints() {
        assertTrue(LadderMath.trend(listOf(split(1, 600))).isEmpty())
        assertEquals(listOf(0f, 1f, 0.5f), LadderMath.trend(listOf(split(1, 600), split(2, 700), split(3, 650))))
        assertEquals(listOf(0f, 0f), LadderMath.trend(listOf(split(1, 600), split(2, 600))))
    }
}

@RunWith(AndroidJUnit4::class)
class TodayWidgetsTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun equalizerReportsTappedHours() {
        val picks = mutableListOf<Int>()
        rule.setContent {
            StepTheme { Box(Modifier.width(300.dp)) { HourlyEqualizer(List(24) { 100 }, 0, { picks += it }, Modifier.fillMaxWidth()) } }
        }
        rule.onNodeWithContentDescription("Hourly steps chart, 2,400 steps in total").performTouchInput {
            click(Offset(width * (5.5f / 24f), height * 0.7f))
            click(Offset(width * (20.5f / 24f), height * 0.7f))
        }
        assertEquals(listOf(5, 20), picks)
    }

    @Test
    fun equalizerFollowsADragAcrossBars() {
        val picks = mutableListOf<Int>()
        rule.setContent {
            StepTheme { Box(Modifier.width(300.dp)) { HourlyEqualizer(List(24) { 100 }, 0, { picks += it }, Modifier.fillMaxWidth()) } }
        }
        rule.onNodeWithContentDescription("Hourly steps chart, 2,400 steps in total").performTouchInput {
            swipe(Offset(width * (2.5f / 24f), height * 0.7f), Offset(width * (9.5f / 24f), height * 0.7f))
        }
        assertEquals(2, picks.first())
        assertEquals(9, picks.last())
        assertTrue(picks.toSet().size >= 5)
    }

    @Test
    fun morphCardForwardsClicks() {
        var clicks = 0
        rule.setContent { StepTheme { MorphCard(onClick = { clicks++ }) { Text("tile") } } }
        rule.onNodeWithText("tile").performClick()
        assertEquals(1, clicks)
    }

    @Test
    fun morphCardWithoutAClickHandlerStillRenders() {
        rule.setContent { StepTheme { MorphCard(selected = true) { Text("static tile") } } }
        rule.onNodeWithText("static tile").assertIsDisplayed()
    }

    private fun hero(steps: Int, goal: Int = 10_000, onToggle: () -> Unit = {}, hint: Boolean = false) = rule.setContent {
        StepTheme { LiquidHero(steps, goal, LocalDate.of(2026, 12, 11), hint, onToggle) }
    }

    @Test
    fun heroShowsCountGoalDateAndPercent() {
        hero(9_220)
        rule.onNodeWithContentDescription("9,220").assertIsDisplayed()
        rule.onNodeWithText("of 10,000 daily steps").assertIsDisplayed()
        rule.onNodeWithText("Friday, Dec 11").assertIsDisplayed()
        rule.onNodeWithText("92.2%").assertIsDisplayed()
    }

    @Test
    fun heroReportsTaps() {
        var taps = 0
        hero(5_000, onToggle = { taps++ })
        rule.onNodeWithText("Friday, Dec 11").performClick()
        assertEquals(1, taps)
    }

    @Test
    fun heroHintFollowsTheFlag() {
        hero(9_220, hint = true)
        rule.onNodeWithText("780 left \u00B7 ~8 min walk").assertIsDisplayed()
    }

    @Test
    fun crossingTheGoalSwitchesToLapMode() {
        var steps by mutableIntStateOf(9_990)
        rule.setContent { StepTheme { LiquidHero(steps, 10_000, LocalDate.of(2026, 12, 11), false, {}) } }
        rule.onNodeWithText("99.9%").assertIsDisplayed()
        steps = 10_040
        rule.waitForIdle()
        rule.onNodeWithText("Lap 2 \u00B7 100%").assertIsDisplayed()
        rule.onNodeWithText("+40 over goal").assertIsDisplayed()
    }

    @Test
    fun heroSurvivesAZeroGoal() {
        hero(500, goal = 0)
        rule.onNodeWithText("0.0%").assertIsDisplayed()
    }

    @Test
    fun hintAppearsWhenToggledFromOutside() {
        var hint by mutableStateOf(false)
        rule.setContent { StepTheme { LiquidHero(1_000, 10_000, LocalDate.of(2026, 12, 11), hint, {}) } }
        rule.onNodeWithText("9,000 left \u00B7 ~90 min walk").assertDoesNotExist()
        hint = true
        rule.waitForIdle()
        rule.onNodeWithText("9,000 left \u00B7 ~90 min walk").assertIsDisplayed()
    }
}
