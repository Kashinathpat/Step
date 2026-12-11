package com.step.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class CalorieModelTest {
    @Test
    fun walkingCostsHalfKcalPerKgPerKm() {
        assertEquals(35.0, CalorieModel.netKcal(1000.0, 70f, running = false), 1e-9)
    }

    @Test
    fun runningCostsOneKcalPerKgPerKm() {
        assertEquals(70.0, CalorieModel.netKcal(1000.0, 70f, running = true), 1e-9)
    }

    @Test
    fun zeroDistanceBurnsNothing() {
        assertEquals(0.0, CalorieModel.netKcal(0.0, 90f, running = false), 1e-9)
    }
}
