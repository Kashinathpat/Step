package com.step.walk

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.step.data.ProfileRepository
import com.step.data.StepDatabase
import com.step.data.WalkRepository
import com.step.data.inMemoryDb
import com.step.data.tempProfileRepository
import com.step.domain.CounterReading
import com.step.domain.GpsFix
import com.step.domain.Profile
import com.step.tracking.FakeStepSensorSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import kotlin.random.Random

@RunWith(AndroidJUnit4::class)
class WalkRecorderTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val base = 1_800_000_000_000L
    private var now = base
    private lateinit var db: StepDatabase
    private lateinit var profiles: ProfileRepository
    private lateinit var walks: WalkRepository
    private lateinit var location: FakeLocationSource
    private lateinit var sensor: FakeStepSensorSource
    private lateinit var scope: CoroutineScope
    private lateinit var recorder: WalkRecorder

    @Before
    fun setUp() {
        db = inMemoryDb(ApplicationProvider.getApplicationContext())
        profiles = tempProfileRepository(folder.root)
        walks = WalkRepository(db.walkDao())
        location = FakeLocationSource()
        sensor = FakeStepSensorSource()
        scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        recorder = WalkRecorder(location, sensor, walks, profiles, StrideCalibrationUpdater(walks, profiles), scope) { now }
    }

    @After
    fun tearDown() {
        scope.cancel()
        db.close()
    }

    private suspend fun awaitSubscribers() = withContext(Dispatchers.Default) {
        withTimeout(5_000) {
            while (location.events.subscriptionCount.value == 0 || sensor.events.subscriptionCount.value == 0) delay(5)
        }
    }

    private suspend fun awaitActive(predicate: (WalkState.Active) -> Boolean): WalkState.Active =
        withContext(Dispatchers.Default) {
            withTimeout(10_000) { recorder.state.first { it is WalkState.Active && predicate(it) } as WalkState.Active }
        }

    private fun fix(seconds: Int, north: Double, accuracy: Float = 5f) =
        GpsFix(base + seconds * 1000L, 12.0 + north / 111_195.0, 77.0, accuracy)

    private suspend fun walkStraight(seconds: Int, speed: Double = 1.4, noise: Double = 0.0) {
        val random = Random(5)
        for (s in 0..seconds) {
            location.events.emit(fix(s, speed * s + if (noise > 0) random.nextDouble(-noise, noise) else 0.0))
        }
    }

    private fun reading(counter: Long, boot: Int = 1) = CounterReading(counter, boot, base, 1_000)

    @Test
    fun startsOnceAndPublishesActiveState() = runTest {
        assertEquals(WalkState.Idle, recorder.state.value)
        assertTrue(recorder.start())
        assertFalse(recorder.start())
        val state = awaitActive { true }
        assertFalse(state.hasFix)
        assertEquals(0, state.steps)
        assertEquals(base, state.startMillis)
    }

    @Test
    fun fixesBuildDistanceAndSplits() = runTest {
        recorder.start()
        awaitSubscribers()
        walkStraight(800)
        now = base + 800_000
        val state = awaitActive { it.snapshot.distanceMeters > 1_100.0 }
        assertTrue(state.hasFix)
        assertEquals(1_120.0, state.snapshot.distanceMeters, 30.0)
        assertEquals(1, state.snapshot.splits.count { it.complete })
        assertEquals(800_000, state.snapshot.elapsedMillis)
    }

    @Test
    fun stepsAreCountedFromFirstReading() = runTest {
        recorder.start()
        awaitSubscribers()
        sensor.events.emit(reading(5_000))
        sensor.events.emit(reading(5_120))
        assertEquals(120, awaitActive { it.steps == 120 }.steps)
        sensor.events.emit(reading(100, boot = 2))
        sensor.events.emit(reading(5_150))
        assertEquals(150, awaitActive { it.steps == 150 }.steps)
    }

    @Test
    fun stopSavesWalkAndCalibratesStride() = runTest {
        profiles.save(Profile(heightCm = 180f))
        recorder.start()
        awaitSubscribers()
        sensor.events.emit(reading(1_000))
        walkStraight(700, noise = 3.0)
        sensor.events.emit(reading(2_300))
        awaitActive { it.steps == 1_300 && it.snapshot.distanceMeters > 950.0 }
        now = base + 700_000

        val id = recorder.stop()
        assertNotNull(id)
        assertEquals(WalkState.Idle, recorder.state.value)
        val session = walks.session(id!!)!!
        assertEquals(980.0, session.distanceMeters, 30.0)
        assertEquals(1_300, session.steps)
        assertEquals(base, session.startMillis)
        assertEquals(base + 700_000, session.endMillis)
        assertTrue(walks.points(id).size > 50)
        val calibration = profiles.current().strideCalibration
        assertEquals(session.calibratedTo!!, calibration, 1e-6f)
        assertTrue(calibration in 0.9f..0.999f)
    }

    @Test
    fun manualStrideIsNeverCalibrated() = runTest {
        profiles.save(Profile(manualStrideCm = 75f))
        recorder.start()
        awaitSubscribers()
        sensor.events.emit(reading(0))
        walkStraight(700)
        sensor.events.emit(reading(1_300))
        awaitActive { it.steps == 1_300 && it.snapshot.distanceMeters > 950.0 }
        val id = recorder.stop()
        assertNull(walks.session(id!!)!!.calibratedTo)
        assertEquals(1f, profiles.current().strideCalibration, 0f)
    }

    @Test
    fun veryShortWalksAreDiscarded() = runTest {
        recorder.start()
        awaitSubscribers()
        for (s in 0..5) location.events.emit(fix(s, 1.0 * s))
        awaitActive { it.hasFix }
        assertNull(recorder.stop())
        assertEquals(0, walks.observeSessions().first().size)
        assertEquals(WalkState.Idle, recorder.state.value)
    }

    @Test
    fun stopWithoutStartDoesNothing() = runTest {
        assertNull(recorder.stop())
    }

    @Test
    fun canStartAgainAfterStopping() = runTest {
        recorder.start()
        recorder.stop()
        assertTrue(recorder.start())
        awaitActive { true }
    }

    @Test
    fun badFixesAreIgnoredWhileRecording() = runTest {
        recorder.start()
        awaitSubscribers()
        for (s in 0..30) location.events.emit(fix(s, 1.4 * s))
        location.events.emit(fix(31, 5_000.0))
        for (s in 32..120) location.events.emit(fix(s, 1.4 * s, accuracy = if (s % 2 == 0) 60f else 5f))
        val state = awaitActive { it.snapshot.distanceMeters > 150.0 }
        assertEquals(168.0, state.snapshot.distanceMeters, 20.0)
    }
}
