package com.step.service

import android.Manifest
import android.app.Application
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.work.ListenableWorker
import androidx.work.testing.TestListenableWorkerBuilder
import androidx.work.testing.WorkManagerTestInitHelper
import com.step.AppContainer
import com.step.StepApp
import com.step.data.StepDatabase
import com.step.data.StepRepository
import com.step.data.WalkRepository
import com.step.data.inMemoryDb
import com.step.data.tempProfileRepository
import com.step.domain.CounterReading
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
class WatchdogWorkerTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val app: StepApp = ApplicationProvider.getApplicationContext<Application>() as StepApp
    private lateinit var db: StepDatabase
    private lateinit var source: FakeStepSensorSource
    private lateinit var steps: StepRepository
    private lateinit var healthSync: HealthConnectSync
    private val health = FakeHealthDataSource()

    @Before
    fun setUp() {
        WorkManagerTestInitHelper.initializeTestWorkManager(app)
        db = inMemoryDb(app)
        val profiles = tempProfileRepository(folder.root)
        steps = StepRepository(db.stepDao(), db.healthDao(), db.miuiDao(), profiles)
        source = FakeStepSensorSource()
        healthSync = HealthConnectSync(health, db.healthDao(), profiles)
        val walks = WalkRepository(db.walkDao())
        val recorder = WalkRecorder(FakeLocationSource(), source, walks, profiles, StrideCalibrationUpdater(walks, profiles), CoroutineScope(Dispatchers.Default))
        app.container = AppContainer(profiles, steps, source, TrackingController(source, steps), healthSync, walks, recorder, StrideCalibrationUpdater(walks, profiles), MiuiStepSync(FakeMiuiStepSource(), db.miuiDao(), profiles))
    }

    @After
    fun tearDown() = db.close()

    private fun run(): ListenableWorker.Result =
        runBlocking { TestListenableWorkerBuilder<WatchdogWorker>(app).build().doWork() }

    @Test
    fun doesNothingWithoutPermission() {
        source.current = CounterReading(100, 1, System.currentTimeMillis(), 1_000)
        assertEquals(ListenableWorker.Result.success(), run())
        assertNull(runBlocking { steps.lastReading() })
        assertNull(shadowOf(app).nextStartedService)
    }

    @Test
    fun syncsHealthConnectWhenPermitted() {
        shadowOf(app).grantPermissions(Manifest.permission.ACTIVITY_RECOGNITION)
        source.current = CounterReading(100, 1, System.currentTimeMillis(), 1_000)
        run()
        assertTrue(health.reads.isNotEmpty())
    }

    @Test
    fun healthFailureDoesNotFailTheWorker() {
        shadowOf(app).grantPermissions(Manifest.permission.ACTIVITY_RECOGNITION)
        health.failReads = true
        assertEquals(ListenableWorker.Result.success(), run())
    }

    @Test
    fun syncsCounterAndRestartsServiceWhenPermitted() {
        shadowOf(app).grantPermissions(Manifest.permission.ACTIVITY_RECOGNITION)
        source.current = CounterReading(100, 1, System.currentTimeMillis(), 1_000)
        assertEquals(ListenableWorker.Result.success(), run())
        assertEquals(100L, runBlocking { steps.lastReading()?.counter })
        val started = shadowOf(app).nextStartedService
        assertNotNull(started)
        assertEquals(StepTrackingService::class.java.name, started.component?.className)
    }
}
