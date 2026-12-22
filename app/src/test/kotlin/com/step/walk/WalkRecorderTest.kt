package com.step.walk

import com.step.domain.WalkTarget
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.step.data.ProfileRepository
import com.step.data.StepDatabase
import com.step.data.WalkDao
import com.step.data.WalkDraft
import com.step.data.WalkRepository
import com.step.data.inMemoryDb
import com.step.data.memoryProfileRepository
import com.step.domain.CounterReading
import com.step.domain.GpsFix
import com.step.domain.Profile
import com.step.tracking.FakeStepSensorSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.job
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
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.random.Random

@RunWith(AndroidJUnit4::class)
class WalkRecorderTest {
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
        profiles = memoryProfileRepository()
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
        val state = awaitActive { it.snapshot.distanceMeters > 1_100.0 && it.snapshot.elapsedMillis == 800_000L }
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

    @Test
    fun pauseFreezesStepsAndResumeSkipsTheStepsTakenWhilePaused() = runTest {
        recorder.start()
        awaitSubscribers()
        sensor.events.emit(reading(1_000))
        sensor.events.emit(reading(1_100))
        awaitActive { it.steps == 100 }
        assertTrue(recorder.pause())
        sensor.events.emit(reading(1_160))
        withContext(Dispatchers.Default) { delay(200) }
        assertEquals(100, (recorder.state.value as WalkState.Active).steps)
        assertTrue(recorder.resume())
        sensor.events.emit(reading(1_200))
        assertEquals(140, awaitActive { it.steps == 140 }.steps)
    }

    @Test
    fun pausingFreezesTheClockAndFlagsTheState() = runTest {
        recorder.start()
        now = base + 100_000
        assertTrue(recorder.pause())
        now = base + 400_000
        val paused = awaitActive { it.snapshot.paused }
        assertEquals(100_000, paused.snapshot.elapsedMillis)
        assertTrue(recorder.resume())
        now = base + 430_000
        val running = awaitActive { !it.snapshot.paused && it.snapshot.elapsedMillis == 130_000L }
        assertEquals(130_000, running.snapshot.elapsedMillis)
    }

    @Test
    fun fixesWhilePausedDoNotMoveTheWalk() = runTest {
        recorder.start()
        awaitSubscribers()
        for (s in 0..60) location.events.emit(fix(s, 1.4 * s))
        val before = awaitActive { it.snapshot.distanceMeters > 70.0 }.snapshot.distanceMeters
        recorder.pause()
        for (s in 61..200) location.events.emit(fix(s, 84.0 + 3.0 * (s - 60)))
        delay(150)
        assertEquals(before, (recorder.state.value as WalkState.Active).snapshot.distanceMeters, 0.001)
    }

    @Test
    fun pauseAndResumeNeedARunningWalk() = runTest {
        assertFalse(recorder.pause())
        assertFalse(recorder.resume())
        recorder.start()
        assertFalse(recorder.resume())
        assertTrue(recorder.pause())
        assertFalse(recorder.pause())
        assertTrue(recorder.resume())
    }

    @Test
    fun savedWalkExcludesPausedTimeAndKeepsPointTimesContinuous() = runTest {
        recorder.start()
        awaitSubscribers()
        sensor.events.emit(reading(0))
        for (s in 0..300) location.events.emit(fix(s, 1.4 * s))
        awaitActive { it.snapshot.distanceMeters > 400.0 }
        now = base + 300_000
        recorder.pause()
        now = base + 900_000
        recorder.resume()
        for (s in 900..1_200) location.events.emit(fix(s, 1_000.0 + 1.4 * (s - 900)))
        sensor.events.emit(reading(1_700))
        awaitActive { it.snapshot.distanceMeters > 800.0 && it.steps == 1_700 }
        now = base + 1_200_000
        val id = recorder.stop()!!
        val session = walks.session(id)!!
        assertEquals(base, session.startMillis)
        assertEquals(base + 600_000, session.endMillis)
        val times = walks.points(id).map { it.timeMillis }
        assertEquals(times.sorted(), times)
        assertTrue(times.last() - times.first() < 620_000)
        assertEquals(840.0, session.distanceMeters, 50.0)
    }

    @Test
    fun stoppingWhilePausedStillSaves() = runTest {
        recorder.start()
        awaitSubscribers()
        for (s in 0..300) location.events.emit(fix(s, 1.4 * s))
        awaitActive { it.snapshot.distanceMeters > 400.0 }
        now = base + 300_000
        recorder.pause()
        now = base + 1_000_000
        val id = recorder.stop()
        assertNotNull(id)
        assertEquals(base + 300_000, walks.session(id!!)!!.endMillis)
    }

    @Test
    fun locationIsOnByDefault() = runTest {
        recorder.start()
        awaitSubscribers()
        assertTrue(awaitActive { true }.locationOn)
    }

    @Test
    fun turningLocationOffAndOnIsReported() = runTest {
        recorder.start()
        awaitSubscribers()
        location.enabled.value = false
        assertFalse(awaitActive { !it.locationOn }.locationOn)
        location.enabled.value = true
        assertTrue(awaitActive { it.locationOn }.locationOn)
    }

    @Test
    fun locationOffSurvivesAPauseAndResume() = runTest {
        recorder.start()
        awaitSubscribers()
        location.enabled.value = false
        awaitActive { !it.locationOn }
        recorder.pause()
        assertFalse(awaitActive { it.snapshot.paused }.locationOn)
        recorder.resume()
        assertFalse(awaitActive { !it.snapshot.paused }.locationOn)
    }

    @Test
    fun aNewWalkStartsWithLocationOnAgain() = runTest {
        location.enabled.value = false
        recorder.start()
        awaitSubscribers()
        awaitActive { !it.locationOn }
        recorder.stop()
        location.enabled.value = true
        recorder.start()
        awaitSubscribers()
        assertTrue(awaitActive { it.locationOn }.locationOn)
    }

    private suspend fun startMoving(target: WalkTarget = WalkTarget.NONE) {
        recorder.start(target)
        awaitSubscribers()
        sensor.events.emit(reading(1_000))
        sensor.events.emit(reading(1_100))
        location.events.emit(fix(0, 0.0))
        awaitActive { it.steps == 100 && it.hasFix }
    }

    @Test
    fun standingStillPausesByItselfAndStepsResumeIt() = runTest {
        startMoving()
        now = base + 21_000
        val still = awaitActive { it.autoPaused }
        assertTrue(still.snapshot.paused)
        assertEquals(100, still.steps)
        now = base + 60_000
        sensor.events.emit(reading(1_103))
        val moving = awaitActive { !it.snapshot.paused }
        assertFalse(moving.autoPaused)
        assertEquals("the steps that ended the pause count", 103, awaitActive { it.steps == 103 }.steps)
        assertTrue("the wait is not walking time", moving.snapshot.elapsedMillis < 22_000)
    }

    @Test
    fun aPauseYouMadeIsNeverResumedByWalking() = runTest {
        startMoving()
        assertTrue(recorder.pause())
        now = base + 60_000
        sensor.events.emit(reading(1_150))
        withContext(Dispatchers.Default) { delay(1_300) }
        val state = recorder.state.value as WalkState.Active
        assertTrue(state.snapshot.paused)
        assertFalse(state.autoPaused)
    }

    @Test
    fun autoPauseCanBeTurnedOff() = runTest {
        profiles.setAutoPause(false)
        startMoving()
        now = base + 90_000
        withContext(Dispatchers.Default) { delay(1_300) }
        assertFalse(awaitActive { it.snapshot.elapsedMillis == 90_000L }.snapshot.paused)
    }

    @Test
    fun waitingForGpsIsNotStandingStill() = runTest {
        recorder.start()
        awaitSubscribers()
        sensor.events.emit(reading(1_000))
        now = base + 90_000
        assertFalse(awaitActive { it.snapshot.elapsedMillis == 90_000L }.snapshot.paused)
    }

    @Test
    fun stepsBeforeTheFirstReadingOfAPausedWalkDoNotCount() = runTest {
        recorder.start()
        awaitSubscribers()
        assertTrue(recorder.pause())
        sensor.events.emit(reading(1_000))
        sensor.events.emit(reading(1_080))
        withContext(Dispatchers.Default) { delay(200) }
        assertEquals(0, (recorder.state.value as WalkState.Active).steps)
        assertTrue(recorder.resume())
        sensor.events.emit(reading(1_090))
        assertEquals(10, awaitActive { it.steps == 10 }.steps)
    }

    @Test
    fun aVagueFixIsNotAGpsSignalYet() = runTest {
        recorder.start()
        awaitSubscribers()
        location.events.emit(fix(0, 0.0, accuracy = 60f))
        assertFalse(awaitActive { it.snapshot.accuracyMeters == 60 }.hasFix)
        location.events.emit(fix(1, 0.0, accuracy = 8f))
        assertTrue(awaitActive { it.hasFix }.hasFix)
    }

    @Test
    fun theTargetTravelsWithTheWalk() = runTest {
        startMoving(WalkTarget.THREE_KM)
        assertEquals(WalkTarget.THREE_KM, awaitActive { true }.target)
    }

    private fun newRecorder(draftMillis: Long = 50) =
        WalkRecorder(location, sensor, walks, profiles, StrideCalibrationUpdater(walks, profiles), scope, draftMillis) { now }

    private suspend fun awaitDraft(predicate: (WalkDraft) -> Boolean) = withContext(Dispatchers.Default) {
        withTimeout(10_000) { while (walks.draft()?.let(predicate) != true) delay(10) }
    }

    private suspend fun walkUntilDrafted() {
        profiles.setAutoPause(false)
        recorder = newRecorder()
        recorder.start()
        awaitSubscribers()
        sensor.events.emit(reading(1_000))
        for (s in 0..150) location.events.emit(fix(s, 1.4 * s))
        awaitDraft { it.points.isNotEmpty() }
        // The last fix has its own accuracy, which shows when all of them have been handled.
        for (s in 151..300) location.events.emit(fix(s, 1.4 * s, accuracy = if (s == 300) 6f else 5f))
        sensor.events.emit(reading(1_500))
        now = base + 300_000
        val live = awaitActive { it.steps == 500 && it.snapshot.accuracyMeters == 6 && it.snapshot.elapsedMillis == 300_000L }
        awaitDraft { it.steps == 500 && it.endMillis == base + 300_000 && it.points.size == live.snapshot.route.size }
    }

    private suspend fun killProcess() {
        scope.coroutineContext.job.cancelAndJoin()
        scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        recorder = newRecorder()
    }

    @Test
    fun aWalkCutShortIsSavedOnTheNextStart() = runTest {
        walkUntilDrafted()
        val route = (recorder.state.value as WalkState.Active).snapshot.route
        killProcess()
        recorder.recoverLostWalk()
        recorder.recoverLostWalk()
        val session = walks.observeSessions().first().single()
        assertEquals(500, session.steps)
        assertEquals(base, session.startMillis)
        assertEquals(base + 300_000, session.endMillis)
        assertEquals(route, walks.points(session.id))
        assertEquals(session.id, recorder.recoveredWalk.value)
        recorder.recoveredWalkShown()
        assertNull(recorder.recoveredWalk.value)
        assertNull(walks.draft())
    }

    @Test
    fun aNewWalkDoesNotReplaceOneCutShort() = runTest {
        walkUntilDrafted()
        killProcess()
        recorder.start()
        assertNull(recorder.stop())
        assertEquals(500, walks.observeSessions().first().single().steps)
    }

    @Test
    fun recoveringNeverEndsTheWalkBeingRecorded() = runTest {
        walkUntilDrafted()
        recorder.recoverLostWalk()
        assertTrue(recorder.state.value is WalkState.Active)
        assertEquals(0, walks.observeSessions().first().size)
    }

    @Test
    fun stoppingSavesTheWalkOnceAndClearsItsDraft() = runTest {
        walkUntilDrafted()
        val id = recorder.stop()!!
        killProcess()
        recorder.recoverLostWalk()
        assertEquals(id, walks.observeSessions().first().single().id)
        assertNull("a walk you stopped is not news", recorder.recoveredWalk.value)
        assertNull(walks.draft())
        assertEquals(0, walks.points(WalkDao.DRAFT_SESSION).size)
    }

    @Test
    fun aCutShortWalkOfAFewMetersIsDiscarded() = runTest {
        walks.saveDraft(base, base + 5_000, 4, emptyList())
        recorder.recoverLostWalk()
        assertEquals(0, walks.observeSessions().first().size)
        assertNull(walks.draft())
    }
}
