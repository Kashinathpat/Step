package com.step.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CalorieModelTest {
    @Test
    fun normalWalkingMatchesThePublishedEquation() {
        // 1.811 + 0.02014 * 100 + 7.427e-4 * 100^2 = 11.252 mL/kg/min, minus 3.5 at rest.
        assertEquals(2.7132, CalorieModel.walkingNetKcal(100.0, 60_000, 70f), 1e-3)
    }

    @Test
    fun scalesWithWeightAndTime() {
        val base = CalorieModel.walkingNetKcal(110.0, 60_000, 60f)
        assertEquals(base * 2, CalorieModel.walkingNetKcal(110.0, 60_000, 120f), 1e-9)
        assertEquals(base / 2, CalorieModel.walkingNetKcal(110.0, 30_000, 60f), 1e-9)
        assertEquals(base * 10, CalorieModel.walkingNetKcal(110.0, 600_000, 60f), 1e-9)
    }

    @Test
    fun fasterSteppingBurnsMore() {
        var last = 0.0
        for (cadence in 60..140 step 10) {
            val kcal = CalorieModel.walkingNetKcal(cadence.toDouble(), 60_000, 70f)
            assertTrue("cadence $cadence", kcal > last)
            last = kcal
        }
    }

    @Test
    fun neverNegativeAtVeryLowCadenceOrNoTime() {
        assertEquals(0.0, CalorieModel.walkingNetKcal(20.0, 60_000, 70f), 0.0)
        assertEquals(0.0, CalorieModel.walkingNetKcal(0.0, 60_000, 70f), 0.0)
        assertEquals(0.0, CalorieModel.walkingNetKcal(100.0, 0, 70f), 0.0)
    }

    @Test
    fun runningCostsOneKcalPerKgPerKm() {
        assertEquals(70.0, CalorieModel.runningNetKcal(1000.0, 70f), 1e-9)
        assertEquals(0.0, CalorieModel.runningNetKcal(0.0, 90f), 1e-9)
    }
}
