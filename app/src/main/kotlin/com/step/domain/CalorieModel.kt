package com.step.domain

import kotlin.math.max

// Walking uses the Moore et al. 2021 cadence equation, fitted on treadmill walking up to about 120 steps/min.
object CalorieModel {
    private const val KCAL_PER_LITER_O2 = 5.0
    private const val RESTING_VO2 = 3.5
    private const val RUNNING_COST = 0.2

    fun netKcal(cadence: Double, activeMillis: Long, distanceMeters: Double, weightKg: Float): Double =
        if (cadence >= StrideModel.RUNNING_CADENCE) runningNetKcal(distanceMeters, weightKg) else walkingNetKcal(cadence, activeMillis, weightKg)

    fun walkingNetKcal(cadence: Double, activeMillis: Long, weightKg: Float): Double {
        val vo2 = 1.811 + 0.02014 * cadence + 7.427e-4 * cadence * cadence
        val netVo2 = max(0.0, vo2 - RESTING_VO2)
        return netVo2 * weightKg * (activeMillis / 60_000.0) / 1000.0 * KCAL_PER_LITER_O2
    }

    fun runningNetKcal(distanceMeters: Double, weightKg: Float): Double =
        RUNNING_COST * distanceMeters * weightKg / 1000.0 * KCAL_PER_LITER_O2
}
