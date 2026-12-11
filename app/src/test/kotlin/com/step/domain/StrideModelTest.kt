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
    fun calibrationScalesStrideAtNormalCadence() {
        assertEquals(0.747 * 1.1, StrideModel.strideMeters(male.copy(strideCalibration = 1.1f), 100.0), 1e-3)
    }

    @Test
    fun slopeChangesCorrectionWithCadence() {
        val p = male.copy(strideCalibration = 1.0f, strideSlope = 0.004f)
        assertEquals(1.0, StrideModel.correction(p, 100.0), 1e-6)
        assertEquals(1.04, StrideModel.correction(p, 110.0), 1e-6)
        assertEquals(0.96, StrideModel.correction(p, 90.0), 1e-6)
    }

    @Test
    fun correctionIsBoundedAndCadenceIsClamped() {
        val steep = male.copy(strideCalibration = 1.4f, strideSlope = 0.02f)
        assertEquals(1.4, StrideModel.correction(steep, 100.0), 1e-6)
        assertEquals(1.5, StrideModel.correction(steep, 200.0), 1e-9)
        assertEquals(0.6, StrideModel.correction(male.copy(strideCalibration = 0.7f, strideSlope = 0.02f), 10.0), 1e-9)
    }

    @Test
    fun manualStrideOverridesHeightAndCalibration() {
        val p = male.copy(manualStrideCm = 80f, strideCalibration = 1.3f, strideSlope = 0.01f)
        assertEquals(0.80, StrideModel.baseStrideMeters(p), 1e-9)
        assertEquals(1.0, StrideModel.correction(p, 130.0), 1e-9)
        assertEquals(0.80, StrideModel.strideMeters(p, 100.0), 1e-9)
    }

    @Test
    fun priorStrideIgnoresCalibrationAndManualStride() {
        val p = male.copy(strideCalibration = 1.2f, strideSlope = 0.005f, manualStrideCm = 90f)
        assertEquals(0.747, StrideModel.priorStrideMeters(p, 100.0), 1e-3)
        assertEquals(0.747 * 1.15, StrideModel.priorStrideMeters(p, 140.0), 1e-3)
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
