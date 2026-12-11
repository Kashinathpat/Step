package com.step.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.step.domain.Accent
import com.step.domain.Appearance
import com.step.domain.MotionMode
import com.step.domain.ThemeMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class StepThemeTest {
    @get:Rule
    val rule = createComposeRule()

    private fun primaryFor(appearance: Appearance, systemDark: Boolean = false): Color {
        var primary = Color.Unspecified
        rule.setContent {
            StepTheme(appearance, systemDark) { primary = MaterialTheme.colorScheme.primary }
        }
        rule.waitForIdle()
        return primary
    }

    @Test
    fun defaultIsOliveLight() {
        assertEquals(Color(0xFF4A6800), primaryFor(Appearance()))
    }

    @Test
    fun systemModeFollowsTheSystem() {
        assertEquals(Color(0xFFB5DF52), primaryFor(Appearance(), systemDark = true))
    }

    @Test
    fun explicitModesIgnoreTheSystem() {
        assertEquals(Color(0xFF4A6800), primaryFor(Appearance(theme = ThemeMode.LIGHT), systemDark = true))
    }

    @Test
    fun darkModeIgnoresALightSystem() {
        assertEquals(Color(0xFFB5DF52), primaryFor(Appearance(theme = ThemeMode.DARK), systemDark = false))
    }

    @Test
    fun accentSelectsThePalette() {
        assertEquals(Color(0xFF006878), primaryFor(Appearance(accent = Accent.TEAL)))
    }

    @Test
    fun terracottaAccentSelectsItsPalette() {
        assertEquals(Color(0xFFA6411C), primaryFor(Appearance(accent = Accent.TERRACOTTA)))
    }

    @Test
    fun wallpaperAccentStillResolvesToAColor() {
        assertNotEquals(Color.Unspecified, primaryFor(Appearance(accent = Accent.WALLPAPER)))
    }

    @Test
    fun extraColorsAreProvided() {
        var glassAlpha = 0f
        rule.setContent { StepTheme { glassAlpha = LocalStepColors.current.glass.alpha } }
        rule.waitForIdle()
        assertEquals(0.86f, glassAlpha, 0.01f)
    }

    @Test
    fun themeChangesApplyLive() {
        var appearance by mutableStateOf(Appearance())
        var primary = Color.Unspecified
        rule.setContent { StepTheme(appearance, systemDark = false) { primary = MaterialTheme.colorScheme.primary } }
        rule.waitForIdle()
        assertEquals(Color(0xFF4A6800), primary)
        appearance = Appearance(theme = ThemeMode.DARK, accent = Accent.SAGE)
        rule.waitForIdle()
        assertEquals(Color(0xFF8DD7A6), primary)
    }

    @Test
    fun motionModeSwitchesTheMotionScheme() {
        var appearance by mutableStateOf(Appearance(motion = MotionMode.EXPRESSIVE))
        var spec: Any? = null
        rule.setContent { StepTheme(appearance) { spec = MaterialTheme.motionScheme.defaultSpatialSpec<Float>() } }
        rule.waitForIdle()
        val expressive = spec
        appearance = Appearance(motion = MotionMode.STANDARD)
        rule.waitForIdle()
        assertNotEquals(expressive, spec)
    }

    @Test
    fun shapesAreLargeAndRounded() {
        assertNotEquals(StepShapes.large, StepShapes.small)
    }
}
