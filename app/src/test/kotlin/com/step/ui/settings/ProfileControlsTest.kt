package com.step.ui.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.center
import androidx.compose.ui.test.down
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.up
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.step.domain.Profile
import com.step.domain.Sex
import com.step.ui.components.StepperTiming
import com.step.ui.theme.StepTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

class ParsingTest {
    @Test
    fun parsesWithinRangeOnly() {
        assertEquals(172.5f, parseInRange("172.5", ProfileLimits.height))
        assertEquals(172.5f, parseInRange(" 172,5 ", ProfileLimits.height))
        assertNull(parseInRange("50", ProfileLimits.height))
        assertNull(parseInRange("abc", ProfileLimits.height))
        assertNull(parseInRange("", ProfileLimits.height))
    }

    @Test
    fun aGoalIsExplainedInDistanceAndTime() {
        assertEquals("About 5.64 km, or 1h 20m of walking a day", goalInWords(8_000, Profile(heightCm = 170f), java.util.Locale.US))
    }

    @Test
    fun formatsWholeNumbersWithoutDecimals() {
        assertEquals("170", formatNumber(170f))
        assertEquals("70.5", formatNumber(70.5f))
    }
}

@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h2000dp")
class ProfileControlsTest {
    @get:Rule
    val rule = createComposeRule()

    private val changes = mutableListOf<Profile>()

    private fun show(profile: Profile = Profile()) = rule.setContent {
        StepTheme {
            Column {
                BodyStats(profile, { changes += it })
                SexSelector(profile.sex, { changes += profile.copy(sex = it) })
                GoalControl(profile) { changes += profile.copy(dailyGoal = it) }
            }
        }
    }

    @Test
    fun valuesAreShown() {
        show(Profile(heightCm = 176f, weightKg = 72.5f))
        rule.onNodeWithText("176").assertIsDisplayed()
        rule.onNodeWithText("72.5").assertIsDisplayed()
        rule.onNodeWithText("Height, cm").assertIsDisplayed()
    }

    @Test
    fun tappingPlusAndMinusStepsByOne() {
        show(Profile(heightCm = 170f, weightKg = 70f))
        rule.onNodeWithContentDescription("Increase Height, cm").performClick()
        assertEquals(171f, changes.last().heightCm)
        rule.onNodeWithContentDescription("Decrease Height, cm").performClick()
        assertEquals(170f, changes.last().heightCm)
        rule.onNodeWithContentDescription("Increase Weight, kg").performClick()
        assertEquals(71f, changes.last().weightKg)
        assertEquals(170f, changes.last().heightCm)
    }

    @Test
    fun valueStopsAtTheLimits() {
        show(Profile(heightCm = ProfileLimits.height.endInclusive, weightKg = ProfileLimits.weight.start))
        rule.onNodeWithContentDescription("Increase Height, cm").assertIsNotEnabled()
        rule.onNodeWithContentDescription("Decrease Height, cm").assertIsEnabled()
        rule.onNodeWithContentDescription("Decrease Weight, kg").assertIsNotEnabled()
    }

    @Test
    fun holdingKeepsStepping() {
        show(Profile(heightCm = 170f))
        rule.mainClock.autoAdvance = false
        rule.onNodeWithContentDescription("Increase Height, cm").performTouchInput { down(center) }
        rule.mainClock.advanceTimeBy(StepperTiming.HOLD_DELAY_MILLIS + StepperTiming.REPEAT_MILLIS * 5 + 20)
        rule.onNodeWithContentDescription("Increase Height, cm").performTouchInput { up() }
        rule.mainClock.autoAdvance = true
        assertTrue("held steps: ${changes.size}", changes.size >= 5)
        assertEquals(170f + changes.size, changes.last().heightCm)
    }

    @Test
    fun aQuickTapStepsOnce() {
        show(Profile(heightCm = 170f))
        rule.onNodeWithContentDescription("Increase Height, cm").performClick()
        rule.waitForIdle()
        assertEquals(1, changes.size)
    }

    @Test
    fun accessibilityClickSteps() {
        show(Profile(heightCm = 170f))
        rule.onNodeWithContentDescription("Increase Height, cm").performSemanticsAction(SemanticsActions.OnClick)
        assertEquals(171f, changes.last().heightCm)
    }

    @Test
    fun sexSelectionIsReported() {
        show()
        rule.onNodeWithText("Female").performClick()
        assertEquals(Sex.FEMALE, changes.last().sex)
    }

    @Test
    fun goalIsShownAndSnapsToFiveHundred() {
        show(Profile(dailyGoal = 10_000))
        rule.onNodeWithText("10,000").assertIsDisplayed()
        rule.onNodeWithContentDescription("Daily goal").performSemanticsAction(SemanticsActions.SetProgress) { it(8_260f) }
        assertEquals(8_500, changes.last().dailyGoal)
        rule.onNodeWithText("8,500").assertIsDisplayed()
        assertEquals(1, changes.size)
    }
}
