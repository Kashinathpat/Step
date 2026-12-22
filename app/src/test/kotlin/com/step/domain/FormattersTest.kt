package com.step.domain

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Locale

class FormattersTest {
    @Test
    fun stepsUseGrouping() {
        assertEquals("12,345", Formatters.steps(12345, Locale.US))
    }

    @Test
    fun kilometersHaveTwoDecimals() {
        assertEquals("0.85", Formatters.kilometers(850.4, Locale.US))
        assertEquals("1.23", Formatters.kilometers(1234.0, Locale.US))
    }

    @Test
    fun goalShortUsesKForRoundThousands() {
        assertEquals("10k", Formatters.goalShort(10_000))
        assertEquals("8k", Formatters.goalShort(8_000))
        assertEquals("8,500", Formatters.goalShort(8_500))
    }

    @Test
    fun durationFormats() {
        assertEquals("0m", Formatters.duration(59_000))
        assertEquals("42m", Formatters.duration(42 * 60_000L))
        assertEquals("1h 05m", Formatters.duration(65 * 60_000L))
    }

    @Test
    fun clockFormats() {
        assertEquals("05:07", Formatters.clock(307_000))
        assertEquals("1:00:05", Formatters.clock(3_605_000))
    }

    @Test
    fun paceRoundsToSecond() {
        assertEquals("9:45", Formatters.pace(585_000))
        assertEquals("10:00", Formatters.pace(599_600))
        assertEquals("--:--", Formatters.pace(0))
    }

    @Test
    fun longDistancesDropToOneDecimalAndGroup() {
        assertEquals("99.99", Formatters.kilometers(99_990.0, java.util.Locale.US))
        assertEquals("131.4", Formatters.kilometers(131_400.0, java.util.Locale.US))
        assertEquals("1,204.5", Formatters.kilometers(1_204_500.0, java.util.Locale.US))
    }
}
