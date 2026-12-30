package com.step.domain

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class ProfileHistoryTest {
    private val day = LocalDate.of(2026, 12, 28)
    private val first = Profile(strideCalibration = 1.0f)
    private val second = Profile(strideCalibration = 1.1f)
    private val current = Profile(strideCalibration = 1.2f)

    @Test
    fun everyDayUsesTheProfileItEndedWith() {
        val history = ProfileHistory(current, mapOf(day to second, day.minusDays(5) to first))
        assertEquals(first, history.on(day.minusYears(1)))
        assertEquals(first, history.on(day.minusDays(6)))
        assertEquals(second, history.on(day.minusDays(5)))
        assertEquals(second, history.on(day.minusDays(1)))
        assertEquals(current, history.on(day))
    }

    @Test
    fun withoutChangesEveryDayUsesTheCurrentProfile() {
        assertEquals(current, ProfileHistory(current).on(day.minusDays(100)))
    }
}
