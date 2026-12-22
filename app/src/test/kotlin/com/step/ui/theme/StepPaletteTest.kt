package com.step.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.step.domain.Accent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StepPaletteTest {
    private fun contrast(a: Color, b: Color): Double {
        val l1 = a.luminance().toDouble()
        val l2 = b.luminance().toDouble()
        return (maxOf(l1, l2) + 0.05) / (minOf(l1, l2) + 0.05)
    }

    @Test
    fun oliveLightMatchesThePrototype() {
        val s = StepPalettes.scheme(Accent.OLIVE, dark = false)
        assertEquals(Color(0xFF476200), s.primary)
        assertEquals(Color(0xFFC3F26C), s.primaryContainer)
        assertEquals(Color(0xFF19636A), s.tertiary)
        assertEquals(Color(0xFFF7FDF0), s.background)
        assertEquals(Color(0xFFECF1E5), s.card)
        assertEquals(Color(0xFFE2E7DB), s.surfaceContainerHigh)
        assertEquals(Color(0xFF8DB92B), StepPalettes.extras(Accent.OLIVE, false).accentMid)
    }

    @Test
    fun oliveDarkMatchesThePrototype() {
        val s = StepPalettes.scheme(Accent.OLIVE, dark = true)
        assertEquals(Color(0xFFADDB54), s.primary)
        assertEquals(Color(0xFF374E00), s.primaryContainer)
        assertEquals(Color(0xFF92D7DF), s.tertiary)
        assertEquals(Color(0xFF11140C), s.background)
        assertEquals(Color(0xFF1F231A), s.card)
        assertEquals(Color(0xFF577700), StepPalettes.extras(Accent.OLIVE, true).accentMid)
    }

    @Test
    fun eachAccentChangesThePrimaryInBothThemes() {
        for (dark in listOf(false, true)) {
            val primaries = Accent.entries.map { StepPalettes.scheme(it, dark).primary }
            assertEquals(4, primaries.toSet().size)
        }
    }

    @Test
    fun textStaysReadableOnEveryAccentAndTheme() {
        for (accent in Accent.entries) for (dark in listOf(false, true)) {
            val s = StepPalettes.scheme(accent, dark)
            val label = "$accent dark=$dark"
            assertTrue("$label onPrimary", contrast(s.onPrimary, s.primary) >= 4.5)
            assertTrue("$label onPrimaryContainer", contrast(s.onPrimaryContainer, s.primaryContainer) >= 4.5)
            assertTrue("$label onTertiary", contrast(s.onTertiary, s.tertiary) >= 4.5)
            assertTrue("$label onTertiaryContainer", contrast(s.onTertiaryContainer, s.tertiaryContainer) >= 4.5)
            assertTrue("$label onSurface", contrast(s.onSurface, s.background) >= 7.0)
            assertTrue("$label onSurfaceVariant", contrast(s.onSurfaceVariant, s.card) >= 4.5)
            assertTrue("$label primary on card", contrast(s.primary, s.card) >= 4.5)
            assertTrue("$label tertiary on card", contrast(s.tertiary, s.card) >= 4.5)
        }
    }

    @Test
    fun containersStepAwayFromTheBackground() {
        for (accent in Accent.entries) for (dark in listOf(false, true)) {
            val s = StepPalettes.scheme(accent, dark)
            val ladder = listOf(s.background, s.surfaceContainerLow, s.card, s.surfaceContainerHigh, s.surfaceContainerHighest).map { it.luminance() }
            assertEquals("$accent dark=$dark", if (dark) ladder.sorted() else ladder.sortedDescending(), ladder)
        }
    }

    @Test
    fun extrasFollowTheAccentAndTheme() {
        val olive = StepPalettes.extras(Accent.OLIVE, false)
        assertNotEquals(olive.accentMid, StepPalettes.extras(Accent.CLAY, false).accentMid)
        assertNotEquals(olive.accentMid, StepPalettes.extras(Accent.OLIVE, true).accentMid)
    }
}
