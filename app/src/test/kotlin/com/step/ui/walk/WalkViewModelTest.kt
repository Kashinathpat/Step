package com.step.ui.walk

import androidx.lifecycle.viewModelScope
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.step.data.ProfileRepository
import com.step.data.StepDatabase
import com.step.data.WalkRepository
import com.step.data.WalkSessionEntity
import com.step.data.inMemoryDb
import com.step.data.tempProfileRepository
import com.step.domain.Profile
import com.step.domain.TrackPoint
import com.step.tracking.FakeStepSensorSource
import com.step.walk.FakeLocationSource
import com.step.walk.StrideCalibrationUpdater
import com.step.walk.WalkRecorder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.Job
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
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

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class WalkViewModelTest {
    @get:Rule
    val folder = TemporaryFolder()

    private lateinit var db: StepDatabase
    private lateinit var profiles: ProfileRepository
    private lateinit var walks: WalkRepository
    private lateinit var recorderScope: CoroutineScope
    private lateinit var recorder: WalkRecorder
    private lateinit var viewModel: WalkViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        db = inMemoryDb(ApplicationProvider.getApplicationContext())
        profiles = tempProfileRepository(folder.root)
        walks = WalkRepository(db.walkDao())
        recorderScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        recorder = WalkRecorder(FakeLocationSource(), FakeStepSensorSource(), walks, profiles, StrideCalibrationUpdater(walks, profiles), recorderScope)
        viewModel = WalkViewModel(recorder, walks, profiles, StrideCalibrationUpdater(walks, profiles))
    }

    @After
    fun tearDown() {
        runBlocking { viewModel.viewModelScope.coroutineContext[Job]?.cancelAndJoin() }
        recorderScope.cancel()
        db.close()
        Dispatchers.resetMain()
    }

    private suspend fun awaitState(predicate: (WalkUiState) -> Boolean): WalkUiState =
        withContext(Dispatchers.Default) { withTimeout(5_000) { viewModel.state.first(predicate) } }

    @Test
    fun startsIdleAndEmpty() = runTest {
        val state = awaitState { true }
        assertNull(state.active)
        assertTrue(state.recent.isEmpty())
        assertEquals(1f, state.calibration, 0f)
    }

    @Test
    fun startPublishesActiveWalk() = runTest {
        assertTrue(viewModel.start())
        assertFalse(viewModel.start())
        assertNotNull(awaitState { it.active != null }.active)
    }

    @Test
    fun pauseAndResumeReachTheRecorder() = runTest {
        assertFalse(viewModel.pause())
        viewModel.start()
        assertTrue(viewModel.pause())
        assertTrue(awaitState { it.active?.snapshot?.paused == true }.active!!.snapshot.paused)
        assertTrue(viewModel.resume())
        assertFalse(awaitState { it.active?.snapshot?.paused == false }.active!!.snapshot.paused)
    }

    @Test
    fun savedWalksAppearNewestFirst() = runTest {
        walks.save(WalkSessionEntity(startMillis = 1_000, endMillis = 601_000, distanceMeters = 800.0, steps = 1_100, movingMillis = 590_000, calibratedTo = null), emptyList())
        val newest = walks.save(WalkSessionEntity(startMillis = 9_000, endMillis = 609_000, distanceMeters = 1_500.0, steps = 2_000, movingMillis = 580_000, calibratedTo = null), emptyList())
        val state = awaitState { it.recent.size == 2 }
        assertEquals(newest, state.recent.first().id)
        assertEquals(600_000, state.recent.first().durationMillis)
    }

    @Test
    fun calibrationInfoCountsUsableWalksOnly() = runTest {
        profiles.save(Profile(heightCm = 180f))
        walks.save(WalkSessionEntity(startMillis = 1_000, endMillis = 800_000, distanceMeters = 1_000.0, steps = 1_217, movingMillis = 730_200, calibratedTo = 1.04f), emptyList())
        walks.save(WalkSessionEntity(startMillis = 2_000, endMillis = 3_000, distanceMeters = 50.0, steps = 60, movingMillis = 40_000, calibratedTo = null), emptyList())
        val info = awaitState { it.calibrationInfo.walks == 1 }.calibrationInfo
        assertEquals(com.step.domain.Confidence.LOW, info.confidence)
    }

    @Test
    fun calibrationAndManualStrideComeFromProfile() = runTest {
        profiles.save(Profile(strideCalibration = 1.07f, manualStrideCm = 78f))
        val state = awaitState { it.manualStride }
        assertEquals(1.07f, state.calibration, 0.0001f)
    }

    @Test
    fun stopReportsNothingForTooShortWalk() = runTest {
        viewModel.start()
        var result: Long? = -1
        viewModel.stop { result = it }
        withContext(Dispatchers.Default) { withTimeout(5_000) { while (result == -1L) delay(10) } }
        assertNull(result)
        assertNull(awaitState { true }.active)
    }

    @Test
    fun detailLoadsSplitsAndSpeed() = runTest {
        val points = (0..2200 step 10).map { TrackPoint(it * 1000L, 12.0, 77.0, 1.4 * it) }
        val id = walks.save(WalkSessionEntity(startMillis = 0, endMillis = 2_200_000, distanceMeters = 3_080.0, steps = 4_000, movingMillis = 2_200_000, calibratedTo = null), points)
        val detail = WalkDetailViewModel(id, walks, StrideCalibrationUpdater(walks, profiles))
        val state = withContext(Dispatchers.Default) { withTimeout(5_000) { detail.state.first { !it.loading } } }
        assertEquals(3, state.splits.count { it.complete })
        assertEquals(714_000.0, state.splits.first().durationMillis.toDouble(), 15_000.0)
        assertTrue(state.speed.isNotEmpty())
        assertEquals(5.04, state.speed.first().speedKmh, 0.1)
        detail.viewModelScope.coroutineContext[Job]?.cancelAndJoin()
    }

    @Test
    fun detailOfMissingWalkHasNoSession() = runTest {
        val detail = WalkDetailViewModel(999, walks, StrideCalibrationUpdater(walks, profiles))
        val state = withContext(Dispatchers.Default) { withTimeout(5_000) { detail.state.first { !it.loading } } }
        assertNull(state.session)
        detail.viewModelScope.coroutineContext[Job]?.cancelAndJoin()
    }

    @Test
    fun deleteRemovesWalkAndCallsBack() = runTest {
        val id = walks.save(WalkSessionEntity(startMillis = 1, endMillis = 2, distanceMeters = 100.0, steps = 10, movingMillis = 1, calibratedTo = null), emptyList())
        val detail = WalkDetailViewModel(id, walks, StrideCalibrationUpdater(walks, profiles))
        var done = false
        detail.delete { done = true }
        withContext(Dispatchers.Default) { withTimeout(5_000) { while (!done) delay(10) } }
        assertNull(walks.session(id))
        detail.viewModelScope.coroutineContext[Job]?.cancelAndJoin()
    }

    @Test
    fun deletingTheOnlyCalibratingWalkRestoresNeutralCalibration() = runTest {
        profiles.save(Profile(heightCm = 180f))
        val id = walks.save(WalkSessionEntity(startMillis = 1, endMillis = 800_000, distanceMeters = 1_000.0, steps = 1_217, movingMillis = 730_200, calibratedTo = null), emptyList())
        val updater = StrideCalibrationUpdater(walks, profiles)
        assertTrue(updater.apply().factor > 1.01f)
        val detail = WalkDetailViewModel(id, walks, updater)
        var done = false
        detail.delete { done = true }
        withContext(Dispatchers.Default) { withTimeout(5_000) { while (!done) delay(10) } }
        assertEquals(1f, profiles.current().strideCalibration, 0f)
        detail.viewModelScope.coroutineContext[Job]?.cancelAndJoin()
    }
}
