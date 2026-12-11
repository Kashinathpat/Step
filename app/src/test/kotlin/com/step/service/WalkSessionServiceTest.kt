package com.step.service

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.step.AppContainer
import com.step.StepApp
import com.step.data.StepDatabase
import com.step.data.StepRepository
import com.step.data.WalkRepository
import com.step.data.inMemoryDb
import com.step.data.tempProfileRepository
import com.step.healthconnect.FakeHealthDataSource
import com.step.healthconnect.HealthConnectSync
import com.step.miui.FakeMiuiStepSource
import com.step.miui.MiuiStepSync
import com.step.tracking.FakeStepSensorSource
import com.step.tracking.TrackingController
import com.step.walk.FakeLocationSource
import com.step.walk.StrideCalibrationUpdater
import com.step.walk.WalkRecorder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowLooper

@RunWith(AndroidJUnit4::class)
class WalkSessionServiceTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val app = ApplicationProvider.getApplicationContext<Application>() as StepApp
    private lateinit var db: StepDatabase
    private lateinit var scope: CoroutineScope
    private lateinit var recorder: WalkRecorder

    @Before
    fun setUp() {
        db = inMemoryDb(app)
        scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val profiles = tempProfileRepository(folder.root)
        val sensor = FakeStepSensorSource()
        val steps = StepRepository(db.stepDao(), db.healthDao(), db.miuiDao(), profiles)
        val walks = WalkRepository(db.walkDao())
        recorder = WalkRecorder(FakeLocationSource(), sensor, walks, profiles, StrideCalibrationUpdater(walks, profiles), scope)
        app.container = AppContainer(
            profiles, steps, sensor, TrackingController(sensor, steps),
            HealthConnectSync(FakeHealthDataSource(), db.healthDao(), profiles), walks, recorder,
            StrideCalibrationUpdater(walks, profiles), MiuiStepSync(FakeMiuiStepSource(), db.miuiDao(), profiles),
        )
    }

    @After
    fun tearDown() {
        scope.cancel()
        db.close()
    }

    private fun waitUntil(condition: () -> Boolean) {
        val deadline = System.currentTimeMillis() + 5_000
        while (!condition() && System.currentTimeMillis() < deadline) {
            ShadowLooper.idleMainLooper()
            Thread.sleep(10)
        }
        assertTrue(condition())
    }

    @Test
    fun showsForegroundNotificationWhileWalking() {
        recorder.start()
        val service = Robolectric.buildService(WalkSessionService::class.java).create().get()
        val notification = shadowOf(service).lastForegroundNotification
        assertNotNull(notification)
        assertFalse(shadowOf(service).isStoppedBySelf)
    }

    @Test
    fun stopsItselfWhenWalkEnds() {
        recorder.start()
        val service = Robolectric.buildService(WalkSessionService::class.java).create().get()
        waitUntil { recorder.state.value is com.step.walk.WalkState.Active }
        runBlocking { recorder.stop() }
        waitUntil { shadowOf(service).isStoppedBySelf }
    }

    @Test
    fun staysUpBrieflyWhileWaitingForWalkToStart() {
        val service = Robolectric.buildService(WalkSessionService::class.java).create().get()
        assertFalse(shadowOf(service).isStoppedBySelf)
    }
}
