package com.step.tracking

import android.Manifest
import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.work.Configuration
import androidx.work.WorkManager
import androidx.work.Worker
import androidx.work.WorkerFactory
import androidx.work.WorkerParameters
import androidx.work.testing.WorkManagerTestInitHelper
import com.step.StepApp
import com.step.data.StepDatabase
import com.step.data.inMemoryDb
import com.step.data.tempProfileRepository
import com.step.service.StepTrackingService
import com.step.testContainer
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf

@RunWith(AndroidJUnit4::class)
class TrackingStarterTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val app = ApplicationProvider.getApplicationContext<Application>() as StepApp
    private lateinit var db: StepDatabase
    private val profiles by lazy { tempProfileRepository(folder.root) }

    @Before
    fun setUp() {
        WorkManagerTestInitHelper.initializeTestWorkManager(app, Configuration.Builder().setWorkerFactory(IdleWorkers).build())
        db = inMemoryDb(app)
        app.container = testContainer(db, profiles)
        shadowOf(app).grantPermissions(Manifest.permission.ACTIVITY_RECOGNITION)
    }

    @After
    fun tearDown() = db.close()

    private fun watchdogScheduled() =
        WorkManager.getInstance(app).getWorkInfosForUniqueWork("step-watchdog").get().isNotEmpty()

    @Test
    fun startsTheServiceWhenTheNotificationIsOn() = runBlocking {
        TrackingStarter.startIfEnabled(app)
        val started = shadowOf(app).nextStartedService
        assertNotNull(started)
        assertEquals(StepTrackingService::class.java.name, started.component?.className)
        assertTrue(watchdogScheduled())
    }

    @Test
    fun keepsTheServiceOffButStillSchedulesTheWatchdogWhenTheNotificationIsOff() = runBlocking {
        profiles.setStepNotification(false)
        TrackingStarter.startIfEnabled(app)
        assertNull(shadowOf(app).nextStartedService)
        assertTrue(watchdogScheduled())
    }

    @Test
    fun doesNothingWithoutPermission() = runBlocking {
        shadowOf(app).denyPermissions(Manifest.permission.ACTIVITY_RECOGNITION)
        TrackingStarter.startIfEnabled(app)
        assertNull(shadowOf(app).nextStartedService)
    }

    @Test
    fun stopStopsTheService() {
        TrackingStarter.stop(app)
        val stopped = shadowOf(app).nextStoppedService
        assertNotNull(stopped)
        assertEquals(StepTrackingService::class.java.name, stopped.component?.className)
    }

    // The real watchdog would start the service itself and leak into the next test.
    private object IdleWorkers : WorkerFactory() {
        override fun createWorker(appContext: Context, workerClassName: String, workerParameters: WorkerParameters) =
            object : Worker(appContext, workerParameters) {
                override fun doWork() = Result.success()
            }
    }
}
