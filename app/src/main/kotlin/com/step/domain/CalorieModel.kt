package com.step.domain

// ACSM metabolic equations, net of resting VO2; time cancels so net kcal depends on distance only.
object CalorieModel {
    private const val KCAL_PER_LITER_O2 = 5.0

    fun netKcal(distanceMeters: Double, weightKg: Float, running: Boolean): Double {
        val horizontalCost = if (running) 0.2 else 0.1
        return horizontalCost * distanceMeters * weightKg / 1000.0 * KCAL_PER_LITER_O2
    }
}
