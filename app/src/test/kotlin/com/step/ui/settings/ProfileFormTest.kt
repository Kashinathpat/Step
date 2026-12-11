package com.step.ui.settings

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.step.domain.Profile
import com.step.domain.Sex
import com.step.ui.theme.StepTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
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
    fun formatsWholeNumbersWithoutDecimals() {
        assertEquals("170", formatNumber(170f))
        assertEquals("70.5", formatNumber(70.5f))
    }
}

@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h2000dp")
class ProfileFormTest {
    @get:Rule
    val rule = createComposeRule()

    private val changes = mutableListOf<Profile>()

    private fun show(profile: Profile = Profile()) = rule.setContent {
        StepTheme(dynamicColor = false) { ProfileForm(profile, { changes += it }) }
    }

    @Test
    fun validHeightIsReported() {
        show()
        rule.onNodeWithText("Height (cm)").performTextClearance()
        rule.onNodeWithText("Height (cm)").performTextInput("181")
        assertEquals(181f, changes.last().heightCm)
    }

    @Test
    fun invalidWeightIsNotReported() {
        show()
        rule.onNodeWithText("Weight (kg)").performTextClearance()
        rule.onNodeWithText("Weight (kg)").performTextInput("5")
        assertEquals(emptyList<Profile>(), changes.filter { it.weightKg == 5f })
    }

    @Test
    fun sexSelectionIsReported() {
        show()
        rule.onNodeWithText("Female").performClick()
        assertEquals(Sex.FEMALE, changes.last().sex)
    }
}
