package com.step.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.step.domain.Split
import com.step.domain.peakIndex
import com.step.ui.theme.StepTheme
import com.step.ui.today.GoalHero
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

class HourlyMathTest {
    @Test
    fun theBusiestHourFillsTheChart() {
        assertEquals(1f, HourlyMath.heightFraction(900, 900), 0f)
        assertEquals(0.5f, HourlyMath.heightFraction(450, 900), 0f)
        assertEquals(0f, HourlyMath.heightFraction(0, 0), 0f)
    }

    @Test
    fun peakIsTheLargestPositiveHour() {
        assertNull(List(24) { 0 }.peakIndex())
        assertEquals(18, List(24) { if (it == 18) 1_390 else 100 }.peakIndex())
    }

    @Test
    fun neighboursBulgeOnlyWhileDragging() {
        assertEquals(1.28f, HourlyMath.magnet(10, 10, dragging = true), 1e-6f)
        assertEquals(1.08f, HourlyMath.magnet(8, 10, dragging = true), 1e-6f)
        assertEquals(1f, HourlyMath.magnet(7, 10, dragging = true), 0f)
        assertEquals(1f, HourlyMath.magnet(10, 10, dragging = false), 0f)
        assertEquals(1f, HourlyMath.magnet(10, null, dragging = true), 0f)
    }

    @Test
    fun calloutFormatsHourAndSteps() {
        assertEquals("07:00\u201308:00 \u00B7 1,234", HourlyMath.callout(7, 1_234))
        assertEquals("23:00\u201300:00 \u00B7 5", HourlyMath.callout(23, 5))
    }
}

class SplitMathTest {
    private fun split(i: Int, seconds: Int, meters: Double = 1000.0) = Split(i, meters, seconds * 1000L, meters >= 1000.0)

    @Test
    fun theSlowestSplitIsTheLongestBar() {
        assertEquals(0.92f, SplitMath.fraction(split(1, 720), 720_000), 1e-6f)
        assertEquals(0.46f, SplitMath.fraction(split(1, 360), 720_000), 1e-6f)
        assertEquals(0f, SplitMath.fraction(split(1, 0), 0), 0f)
    }

    @Test
    fun fastestNeedsAtLeastTwoCompleteKilometers() {
        assertNull(SplitMath.fastest(listOf(split(1, 600))))
        assertNull(SplitMath.fastest(listOf(split(1, 600), split(2, 300, 300.0))))
        assertEquals(2, SplitMath.fastest(listOf(split(1, 700), split(2, 600), split(3, 650)))?.index)
    }

    @Test
    fun averageCountsThePartialKilometer() {
        assertEquals(600_000L, SplitMath.averageMillisPerKm(listOf(split(1, 600), split(2, 300, 500.0))))
        assertEquals(0L, SplitMath.averageMillisPerKm(emptyList()))
    }

    @Test
    fun oneExtraRowIsShownInsteadOfAButton() {
        assertEquals(false, SplitMath.collapsible(6))
        assertEquals(true, SplitMath.collapsible(7))
    }
}

@RunWith(AndroidJUnit4::class)
class TodayWidgetsTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun hourlyBarsReportsTappedHours() {
        val picks = mutableListOf<Int>()
        rule.setContent {
            StepTheme { Box(Modifier.width(300.dp)) { HourlyBars(List(24) { 100 }, 0, { picks += it }, Modifier.fillMaxWidth()) } }
        }
        rule.onNodeWithContentDescription("Hourly steps chart, 2,400 steps in total").performTouchInput {
            click(Offset((width * (5.5f / 24f)), height * 0.7f))
            click(Offset((width * (20.5f / 24f)), height * 0.7f))
        }
        assertEquals(listOf(5, 20), picks)
    }

    @Test
    fun aScreenReaderCanStepThroughTheHours() {
        var selected by mutableIntStateOf(7)
        rule.setContent { StepTheme { HourlyBars(List(24) { it * 10 }, selected, { selected = it }) } }
        val chart = rule.onNodeWithContentDescription("Hourly steps chart, 2,760 steps in total")
        chart.assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "07:00\u201308:00 \u00B7 70"))
        chart.performSemanticsAction(SemanticsActions.SetProgress) { it(8f) }
        chart.assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "08:00\u201309:00 \u00B7 80"))
    }

    @Test
    fun hourlyBarsFollowsADragAcrossBars() {
        val picks = mutableListOf<Int>()
        rule.setContent {
            StepTheme { Box(Modifier.width(300.dp)) { HourlyBars(List(24) { 100 }, 0, { picks += it }, Modifier.fillMaxWidth()) } }
        }
        rule.onNodeWithContentDescription("Hourly steps chart, 2,400 steps in total").performTouchInput {
            swipe(Offset((width * (2.5f / 24f)), height * 0.7f), Offset((width * (9.5f / 24f)), height * 0.7f))
        }
        assertTrue("$picks", picks.first() in 2..4)
        assertEquals(9, picks.last())
        assertTrue(picks.toSet().size >= 5)
    }

    @Test
    fun scrollingThePageOverTheBarsKeepsTheSelectedHour() {
        val picks = mutableListOf<Int>()
        rule.setContent {
            StepTheme {
                Column(Modifier.height(300.dp).verticalScroll(rememberScrollState())) {
                    HourlyBars(List(24) { 100 }, 0, { picks += it })
                    Spacer(Modifier.height(900.dp))
                }
            }
        }
        rule.onNodeWithContentDescription("Hourly steps chart, 2,400 steps in total").performTouchInput {
            swipe(Offset(width / 2f, height * 0.9f), Offset(width / 2f, height * 0.1f))
        }
        rule.waitForIdle()
        assertEquals(emptyList<Int>(), picks)
    }

    private fun hero(steps: Int, goal: Int = 10_000, loaded: Boolean = true) = rule.setContent { StepTheme { GoalHero(steps, goal, loaded) } }

    @Test
    fun heroReadsAsOneSentence() {
        hero(9_220)
        rule.onNodeWithContentDescription("9,220 of 10,000 steps. 780 to go \u00B7 8 min").assertIsDisplayed()
    }

    @Test
    fun heroCountsUpFromZeroOnceDataArrives() {
        val haptics = mutableListOf<HapticFeedbackType>()
        var steps by mutableIntStateOf(0)
        var loaded by mutableStateOf(false)
        showWithHaptics(haptics) { GoalHero(steps, 10_000, loaded) }
        steps = 12_000
        loaded = true
        rule.waitForIdle()
        rule.onNodeWithContentDescription("12,000 of 10,000 steps. 2,000 over goal").assertIsDisplayed()
        assertEquals("a goal met before opening is not celebrated again", 0, haptics.size)
    }

    @Test
    fun crossingTheGoalWhileWatchingCelebratesOnce() {
        val haptics = mutableListOf<HapticFeedbackType>()
        var steps by mutableIntStateOf(9_990)
        showWithHaptics(haptics) { GoalHero(steps, 10_000, true) }
        steps = 10_040
        rule.waitForIdle()
        steps = 10_050
        rule.waitForIdle()
        assertEquals(1, haptics.size)
    }

    @Test
    fun tappingTheHeroReplaysAndEndsOnTheSameCount() {
        hero(9_220)
        rule.onNodeWithContentDescription("9,220 of", substring = true).performClick()
        rule.waitForIdle()
        rule.onNodeWithContentDescription("9,220 of 10,000 steps", substring = true).assertIsDisplayed()
    }

    @Test
    fun heroSurvivesAZeroGoal() {
        hero(500, goal = 0)
        rule.onNodeWithContentDescription("500 of 0 steps", substring = true).assertIsDisplayed()
    }

    private fun showWithHaptics(log: MutableList<HapticFeedbackType>, content: @Composable () -> Unit) {
        val recorder = object : HapticFeedback {
            override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) { log += hapticFeedbackType }
        }
        rule.setContent { CompositionLocalProvider(LocalHapticFeedback provides recorder) { StepTheme { content() } } }
    }

    @Test
    @Config(qualifiers = "h1000dp")
    fun longWalksCollapseTheirSplits() {
        rule.setContent { StepTheme { Column { SplitsCard((1..9).map { Split(it, 1000.0, 600_000L + it * 1000, true) }) } } }
        rule.onNodeWithText("Km 5").assertExists()
        rule.onNodeWithText("Km 6").assertDoesNotExist()
        rule.onNodeWithText("Show all 9").performClick()
        rule.onNodeWithText("Km 9").assertExists()
        rule.onNodeWithText("Show fewer").performClick()
        rule.onNodeWithText("Km 9").assertDoesNotExist()
    }
}
