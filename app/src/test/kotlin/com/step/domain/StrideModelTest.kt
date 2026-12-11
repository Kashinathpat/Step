package com.step.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StrideModelTest {
    private val male = Profile(heightCm = 180f, sex = Sex.MALE)

    @Test
    fun baseStrideUsesSexRatio() {
        assertEquals(0.747, StrideModel.baseStrideMeters(male), 1e-3)
        assertEquals(0.7434, StrideModel.baseStrideMeters(male.copy(sex = Sex.FEMALE)), 1e-3)
    }

    @Test
    fun calibrationScalesBaseStride() {
        assertEquals(0.747 * 1.1, StrideModel.baseStrideMeters(male.copy(strideCalibration = 1.1f)), 1e-3)
    }

    @Test
    fun manualStrideOverridesHeightAndCalibration() {
        val p = male.copy(manualStrideCm = 80f, strideCalibration = 1.3f)
        assertEquals(0.80, StrideModel.baseStrideMeters(p), 1e-9)
    }

    @Test
    fun cadenceFactorIsOneAtNormalWalking() {
        assertEquals(1.0, StrideModel.cadenceFactor(100.0), 1e-9)
    }

    @Test
    fun cadenceFactorInterpolatesAndClamps() {
        assertEquals(0.9, StrideModel.cadenceFactor(80.0), 1e-9)
        assertEquals(0.75, StrideModel.cadenceFactor(-5.0), 1e-9)
        assertEquals(1.55, StrideModel.cadenceFactor(250.0), 1e-9)
    }

    @Test
    fun cadenceFactorIsMonotonic() {
        var last = 0.0
        for (c in 0..220) {
            val f = StrideModel.cadenceFactor(c.toDouble())
            assertTrue("cadence $c", f >= last)
            last = f
        }
    }

    @Test
    fun distanceIsStepsTimesStride() {
        assertEquals(747.0, StrideModel.distanceMeters(male, 1000, 100.0), 0.5)
    }

    @Test
    fun cadenceFromActiveTime() {
        assertEquals(120.0, StrideModel.cadence(60, 30_000), 1e-9)
        assertEquals(0.0, StrideModel.cadence(0, 30_000), 1e-9)
        assertEquals(StrideModel.DEFAULT_CADENCE, StrideModel.cadence(5, 2_000), 1e-9)
        assertEquals(220.0, StrideModel.cadence(1000, 60_000), 1e-9)
    }
}
