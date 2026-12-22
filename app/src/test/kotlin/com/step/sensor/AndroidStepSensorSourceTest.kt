package com.step.sensor

import android.app.Application
import android.hardware.Sensor
import android.hardware.SensorManager
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowSensor

@RunWith(AndroidJUnit4::class)
class AndroidStepSensorSourceTest {
    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val manager = shadowOf(app.getSystemService(SensorManager::class.java))
    private val scope = CoroutineScope(Dispatchers.Default)

    @After
    fun tearDown() = runBlocking { scope.coroutineContext.job.cancelAndJoin() }

    private suspend fun await(condition: () -> Boolean) = withTimeout(5_000) { while (!condition()) delay(5) }

    @Test
    fun aSensorThatWillNotStartIsReportedAndRetried() = runBlocking {
        manager.addSensor(ShadowSensor.newInstance(Sensor.TYPE_STEP_COUNTER))
        manager.setForceListenersToFail(true)
        val source = AndroidStepSensorSource(app, retryMillis = 20)
        scope.launch { source.readings().collect { } }
        await { source.stalled.value }
        assertTrue(manager.listeners.isEmpty())
        manager.setForceListenersToFail(false)
        await { !source.stalled.value }
        await { manager.listeners.size == 1 }
    }

    @Test
    fun aPhoneWithoutTheSensorReadsNothingAndDoesNotCrash() = runBlocking {
        val source = AndroidStepSensorSource(app)
        assertFalse(source.available)
        assertNull(source.readOnce())
        assertFalse(source.stalled.value)
    }

    @Test
    fun stoppingWhileRetryingEndsTheRetries() = runBlocking {
        manager.addSensor(ShadowSensor.newInstance(Sensor.TYPE_STEP_COUNTER))
        manager.setForceListenersToFail(true)
        val source = AndroidStepSensorSource(app, retryMillis = 20)
        val job = scope.launch { source.readings().collect { } }
        await { source.stalled.value }
        job.cancelAndJoin()
        manager.setForceListenersToFail(false)
        delay(100)
        assertTrue(manager.listeners.isEmpty())
    }
}
