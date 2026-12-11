package com.step.domain

object StrideModel {
    const val RUNNING_CADENCE = 140.0
    const val DEFAULT_CADENCE = 100.0
    private const val MIN_CORRECTION = 0.6
    private const val MAX_CORRECTION = 1.5

    // Relative stride length by cadence (steps/min); normal walking at 100 spm is 1.0.
    private val cadenceTable = listOf(
        0.0 to 0.75,
        60.0 to 0.80,
        100.0 to 1.0,
        120.0 to 1.08,
        140.0 to 1.15,
        150.0 to 1.23,
        165.0 to 1.40,
        180.0 to 1.55,
    )

    private fun heightStrideMeters(profile: Profile): Double {
        val ratio = if (profile.sex == Sex.MALE) 0.415 else 0.413
        return profile.heightCm / 100.0 * ratio
    }

    fun baseStrideMeters(profile: Profile): Double =
        profile.manualStrideCm?.let { it / 100.0 } ?: heightStrideMeters(profile)

    fun cadenceFactor(cadence: Double): Double {
        if (cadence <= cadenceTable.first().first) return cadenceTable.first().second
        if (cadence >= cadenceTable.last().first) return cadenceTable.last().second
        val upper = cadenceTable.indexOfFirst { it.first >= cadence }
        val (c0, f0) = cadenceTable[upper - 1]
        val (c1, f1) = cadenceTable[upper]
        return f0 + (f1 - f0) * (cadence - c0) / (c1 - c0)
    }

    // The stride before any personal calibration, which is what GPS walks are compared against.
    fun priorStrideMeters(profile: Profile, cadence: Double): Double =
        heightStrideMeters(profile) * cadenceFactor(cadence)

    fun correction(profile: Profile, cadence: Double): Double {
        if (profile.manualStrideCm != null) return 1.0
        val atCadence = profile.strideCalibration + profile.strideSlope * (cadence.coerceIn(60.0, 180.0) - DEFAULT_CADENCE)
        return atCadence.coerceIn(MIN_CORRECTION, MAX_CORRECTION)
    }

    fun strideMeters(profile: Profile, cadence: Double): Double =
        baseStrideMeters(profile) * cadenceFactor(cadence) * correction(profile, cadence)

    fun distanceMeters(profile: Profile, steps: Int, cadence: Double): Double =
        steps * strideMeters(profile, cadence)

    fun cadence(steps: Int, activeMillis: Long): Double {
        if (steps <= 0) return 0.0
        if (activeMillis < 10_000) return DEFAULT_CADENCE
        return (steps * 60_000.0 / activeMillis).coerceAtMost(220.0)
    }
}
