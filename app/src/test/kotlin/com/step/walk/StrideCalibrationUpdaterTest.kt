package com.step.walk

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.step.data.ProfileRepository
import com.step.data.StepDatabase
import com.step.data.WalkRepository
import com.step.data.WalkSessionEntity
import com.step.data.inMemoryDb
import com.step.data.memoryProfileRepository
import com.step.domain.Calibration
import com.step.domain.CalibrationInfo
import com.step.domain.Confidence
import com.step.domain.Profile
import com.step.domain.StrideCalibrator
import com.step.domain.StrideModel
import com.step.domain.WalkSample
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class StrideCalibrationUpdaterTest {
    private lateinit var db: StepDatabase
    private lateinit var profiles: ProfileRepository
    private lateinit var walks: WalkRepository
    private lateinit var updater: StrideCalibrationUpdater
    private val profile = Profile(heightCm = 180f)

    private fun sample(ratio: Double, distance: Double = 2000.0): WalkSample {
        val stride = StrideModel.priorStrideMeters(profile, 100.0) * ratio
        val steps = (distance / stride).toInt()
        return WalkSample(steps, (steps * 600L), steps * stride)
    }

    private suspend fun save(sample: WalkSample, start: Long) = walks.save(
        WalkSessionEntity(startMillis = start, endMillis = start + sample.movingMillis, distanceMeters = sample.distanceMeters,
            steps = sample.steps, movingMillis = sample.movingMillis, calibratedTo = null),
        emptyList(),
    )

    @Before
    fun setUp() = runTest {
        db = inMemoryDb(ApplicationProvider.getApplicationContext())
        profiles = memoryProfileRepository()
        profiles.save(profile)
        walks = WalkRepository(db.walkDao())
        updater = StrideCalibrationUpdater(walks, profiles)
    }

    @After
    fun tearDown() = db.close()

    @Test
    fun noWalksMeansNeutral() = runTest {
        profiles.setCalibration(Calibration(1.2f, 0.003f))
        assertEquals(Calibration.NEUTRAL, updater.apply())
        assertEquals(1f, profiles.current().strideCalibration, 0f)
        assertEquals(0f, profiles.current().strideSlope, 0f)
    }

    @Test
    fun newWalkIsStoredInTheProfile() = runTest {
        val result = updater.apply(sample(1.10))
        assertEquals(1.057f, result.factor, 0.005f)
        assertEquals(result.factor, profiles.current().strideCalibration, 0f)
    }

    @Test
    fun savedWalksAreIncludedAndMatchADirectFit() = runTest {
        val samples = listOf(sample(1.06), sample(1.08), sample(1.10))
        samples.forEachIndexed { i, s -> save(s, 1_000L * (i + 1)) }
        val result = updater.apply()
        assertEquals(StrideCalibrator.fit(profile, samples.reversed())!!, result)
    }

    @Test
    fun deletingAWalkRemovesItsInfluence() = runTest {
        val good = List(3) { sample(1.05) }
        good.forEachIndexed { i, s -> save(s, 1_000L * (i + 1)) }
        val outlier = save(sample(1.30), 10_000)
        val withOutlier = updater.apply().factor
        walks.remove(outlier)
        val without = updater.apply().factor
        assertTrue(without < withOutlier)
        assertEquals(StrideCalibrator.fit(profile, good.reversed())!!.factor, without, 1e-6f)
    }

    @Test
    fun walksBeforeAResetAreIgnored() = runTest {
        List(3) { sample(1.20) }.forEachIndexed { i, s -> save(s, 1_000L * (i + 1)) }
        profiles.resetCalibration(50_000)
        assertEquals(Calibration.NEUTRAL, updater.apply())
        save(sample(1.10), 60_000)
        assertEquals(1.057f, updater.apply().factor, 0.005f)
    }

    @Test
    fun manualStrideLeavesCalibrationAlone() = runTest {
        profiles.save(profile.copy(manualStrideCm = 80f, strideCalibration = 1.07f, strideSlope = 0.002f))
        val result = updater.apply(sample(1.2))
        assertEquals(Calibration(1.07f, 0.002f), result)
        assertEquals(1.07f, profiles.current().strideCalibration, 0f)
    }

    @Test
    fun onlyTheTwentyNewestWalksCount() = runTest {
        repeat(25) { save(sample(if (it < 5) 1.30 else 1.00), 1_000L * (it + 1)) }
        val result = updater.apply()
        val newest20 = List(20) { sample(1.00) }
        assertEquals(StrideCalibrator.fit(profile, newest20)!!.factor, result.factor, 1e-6f)
    }

    @Test
    fun infoReflectsSavedWalks() = runTest {
        assertEquals(CalibrationInfo.NONE, updater.observeInfo().first())
        save(sample(1.05), 1_000)
        save(sample(1.07), 2_000)
        val info = updater.observeInfo().first()
        assertEquals(2, info.walks)
        assertEquals(Confidence.LOW, info.confidence)
    }

    @Test
    fun infoIgnoresWalksBeforeAResetAndManualStride() = runTest {
        List(3) { save(sample(1.05), 1_000L * (it + 1)) }
        assertEquals(3, updater.observeInfo().first().walks)
        profiles.resetCalibration(50_000)
        assertEquals(CalibrationInfo.NONE, updater.observeInfo().first())
        save(sample(1.05), 60_000)
        assertEquals(1, updater.observeInfo().first().walks)
        profiles.save(profile.copy(manualStrideCm = 80f))
        assertEquals(CalibrationInfo.NONE, updater.observeInfo().first())
    }

    @Test
    fun anUnusualWalkChangesNothing() = runTest {
        repeat(6) { save(sample(1.05), 1_000L * (it + 1)) }
        val before = updater.apply()
        assertEquals(null, updater.learnFrom(sample(0.70)))
        assertEquals(before, Calibration(profiles.current().strideCalibration, profiles.current().strideSlope))
        val learned = updater.learnFrom(sample(1.10))
        assertEquals(profiles.current().strideCalibration, learned)
        assertTrue(learned!! > before.factor)
    }
}
