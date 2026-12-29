package com.step.service

import org.junit.Assert.assertSame
import android.app.NotificationManager
import android.app.Application
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.step.AppContainer
import com.step.StepApp
import com.step.data.StepDatabase
import com.step.data.StepRepository
import com.step.data.WalkRepository
import com.step.data.inMemoryDb
import com.step.data.memoryProfileRepository
import com.step.domain.GpsFix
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
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowLooper

@RunWith(AndroidJUnit4::class)
class WalkSessionServiceTest {
    private companion object {
        const val SERVICE_GRACE_MILLIS = 5_000L
    }

    private val app = ApplicationProvider.getApplicationContext<Application>() as StepApp
    private lateinit var db: StepDatabase
    private lateinit var scope: CoroutineScope
    private lateinit var recorder: WalkRecorder
    private lateinit var walks: WalkRepository
    private val location = FakeLocationSource()

    @Before
    fun setUp() {
        db = inMemoryDb(app)
        scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val profiles = memoryProfileRepository()
        val sensor = FakeStepSensorSource()
        val steps = StepRepository(db.stepDao(), db.healthDao(), db.miuiDao(), profiles)
        walks = WalkRepository(db.walkDao())
        recorder = WalkRecorder(location, sensor, walks, profiles, StrideCalibrationUpdater(walks, profiles), scope)
        app.container = AppContainer(
            profiles, steps, sensor, TrackingController(sensor, steps),
            HealthConnectSync(FakeHealthDataSource(), db.healthDao(), profiles), walks, recorder,
            StrideCalibrationUpdater(walks, profiles), MiuiStepSync(FakeMiuiStepSource(), db.miuiDao(), profiles), { null },
        )
    }

    @After
    fun tearDown() {
        scope.cancel()
        db.close()
    }

    private fun waitUntil(timeoutMillis: Long = 5_000, condition: () -> Boolean) {
        val deadline = System.currentTimeMillis() + timeoutMillis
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

    private fun startWithAction(action: String) {
        recorder.start()
        Robolectric.buildService(WalkSessionService::class.java, android.content.Intent(app, WalkSessionService::class.java).setAction(action))
            .create().startCommand(0, 1)
    }

    private fun paused() = (recorder.state.value as com.step.walk.WalkState.Active).snapshot.paused

    @Test
    fun pauseActionPausesTheWalk() {
        startWithAction(WalkSessionService.ACTION_PAUSE)
        waitUntil { recorder.state.value is com.step.walk.WalkState.Active && paused() }
    }

    @Test
    fun resumeActionResumesAPausedWalk() {
        recorder.start()
        recorder.pause()
        startWithAction(WalkSessionService.ACTION_RESUME)
        waitUntil { recorder.state.value is com.step.walk.WalkState.Active && !paused() }
    }

    @Test
    fun stopActionSavesTheWalkAndEndsTheService() {
        recorder.start()
        waitUntil { location.events.subscriptionCount.value > 0 }
        for (s in 0..60) location.events.tryEmit(GpsFix(1_800_000_000_000 + s * 1000L, 12.0 + 1.4 * s / 111_195.0, 77.0, 5f))
        waitUntil { (recorder.state.value as com.step.walk.WalkState.Active).snapshot.distanceMeters > 50 }
        val controller = Robolectric.buildService(
            WalkSessionService::class.java,
            android.content.Intent(app, WalkSessionService::class.java).setAction(WalkSessionService.ACTION_STOP),
        ).create()
        controller.startCommand(0, 1)
        waitUntil { recorder.state.value == com.step.walk.WalkState.Idle }
        waitUntil { runBlocking { walks.observeSessions().first() }.size == 1 }
        waitUntil(timeoutMillis = SERVICE_GRACE_MILLIS * 2) { shadowOf(controller.get()).isStoppedBySelf }
    }

    @Test
    fun anUnknownActionChangesNothing() {
        startWithAction("com.step.action.UNKNOWN")
        waitUntil { recorder.state.value is com.step.walk.WalkState.Active }
        assertFalse(paused())
    }

    @Test
    fun aQuietWalkDoesNotKeepRepostingItsNotification() {
        recorder.start()
        val manager = shadowOf(app.getSystemService(NotificationManager::class.java))
        Robolectric.buildService(WalkSessionService::class.java).create()
        waitUntil { manager.allNotifications.isNotEmpty() }
        Thread.sleep(500)
        val posted = manager.allNotifications.single()
        Thread.sleep(2_500)
        assertSame(posted, manager.allNotifications.single())
        recorder.pause()
        waitUntil { manager.allNotifications.single() !== posted }
    }
}
