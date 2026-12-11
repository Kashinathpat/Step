package com.step.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.step.domain.Accent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StepPaletteTest {
    private val fixedAccents = listOf(Accent.OLIVE, Accent.SAGE, Accent.TEAL, Accent.TERRACOTTA)

    private fun contrast(a: Color, b: Color): Double {
        val l1 = a.luminance().toDouble()
        val l2 = b.luminance().toDouble()
        return (maxOf(l1, l2) + 0.05) / (minOf(l1, l2) + 0.05)
    }

    @Test
    fun oliveLightMatchesThePrototype() {
        val s = StepPalettes.scheme(Accent.OLIVE, dark = false)
        assertEquals(Color(0xFF4A6800), s.primary)
        assertEquals(Color(0xFFCBEB7B), s.primaryContainer)
        assertEquals(Color(0xFF006A6A), s.tertiary)
        assertEquals(Color(0xFFF6F5EE), s.background)
        assertEquals(Color(0xFFFFFFFF), s.card)
        assertEquals(Color(0xFFECEBE0), s.surfaceContainer)
    }

    @Test
    fun oliveDarkMatchesThePrototype() {
        val s = StepPalettes.scheme(Accent.OLIVE, dark = true)
        assertEquals(Color(0xFFB5DF52), s.primary)
        assertEquals(Color(0xFF374E00), s.primaryContainer)
        assertEquals(Color(0xFF52DCD9), s.tertiary)
        assertEquals(Color(0xFF10120E), s.background)
        assertEquals(Color(0xFF191C16), s.card)
    }

    @Test
    fun eachAccentChangesThePrimaryInBothThemes() {
        for (dark in listOf(false, true)) {
            val primaries = fixedAccents.map { StepPalettes.scheme(it, dark).primary }
            assertEquals(4, primaries.toSet().size)
        }
    }

    @Test
    fun tealAccentSwapsTheTertiaryToViolet() {
        assertEquals(Color(0xFF5B5799), StepPalettes.scheme(Accent.TEAL, dark = false).tertiary)
        assertEquals(Color(0xFFC4C0FF), StepPalettes.scheme(Accent.TEAL, dark = true).tertiary)
        assertEquals(StepPalettes.scheme(Accent.OLIVE, false).tertiary, StepPalettes.scheme(Accent.SAGE, false).tertiary)
    }

    @Test
    fun textStaysReadableOnEveryAccentAndTheme() {
        for (accent in fixedAccents) for (dark in listOf(false, true)) {
            val s = StepPalettes.scheme(accent, dark)
            val label = "$accent dark=$dark"
            assertTrue("$label onPrimary", contrast(s.onPrimary, s.primary) >= 4.5)
            assertTrue("$label onPrimaryContainer", contrast(s.onPrimaryContainer, s.primaryContainer) >= 4.5)
            assertTrue("$label onTertiaryContainer", contrast(s.onTertiaryContainer, s.tertiaryContainer) >= 4.5)
            assertTrue("$label onSurface", contrast(s.onSurface, s.background) >= 7.0)
            assertTrue("$label onSurfaceVariant", contrast(s.onSurfaceVariant, s.card) >= 4.5)
            assertTrue("$label primary on card", contrast(s.primary, s.card) >= 3.0)
        }
    }

    @Test
    fun cardsAreLighterThanTheBackgroundInLightAndDarkerInDark() {
        val light = StepPalettes.scheme(Accent.OLIVE, false)
        val dark = StepPalettes.scheme(Accent.OLIVE, true)
        assertTrue(light.card.luminance() > light.background.luminance())
        assertTrue(dark.card.luminance() > dark.background.luminance())
        assertTrue(light.surfaceContainerHigh.luminance() < light.surfaceContainer.luminance())
        assertTrue(dark.surfaceContainerHigh.luminance() > dark.surfaceContainer.luminance())
    }

    @Test
    fun extrasFollowTheAccent() {
        val olive = StepPalettes.extras(Accent.OLIVE, false)
        val terracotta = StepPalettes.extras(Accent.TERRACOTTA, false)
        assertNotEquals(olive.waveBase1, terracotta.waveBase1)
        assertEquals(olive.waveOverflow1, terracotta.waveOverflow1)
        assertNotEquals(olive.waveOverflow1, StepPalettes.extras(Accent.TEAL, false).waveOverflow1)
        assertEquals(StepPalettes.scheme(Accent.OLIVE, false).primary.copy(alpha = 0.12f), olive.primarySoft)
        assertEquals(0.86f, olive.glass.alpha, 0.01f)
    }

    @Test
    fun extrasDifferBetweenLightAndDark() {
        assertNotEquals(StepPalettes.extras(Accent.OLIVE, false).waveBase1, StepPalettes.extras(Accent.OLIVE, true).waveBase1)
        assertNotEquals(StepPalettes.extras(Accent.OLIVE, false).glass, StepPalettes.extras(Accent.OLIVE, true).glass)
    }

    @Test
    fun wallpaperExtrasAreDerivedFromTheScheme() {
        val scheme = StepPalettes.scheme(Accent.SAGE, false)
        val extras = StepPalettes.extrasFrom(scheme, dark = false)
        assertEquals(scheme.primary.copy(alpha = 0.12f), extras.primarySoft)
        assertEquals(scheme.tertiary.copy(alpha = 0.32f), extras.waveOverflow1)
    }
}
