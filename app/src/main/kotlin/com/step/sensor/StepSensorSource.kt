package com.step.sensor

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.SystemClock
import android.provider.Settings
import com.step.domain.CounterReading
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.withTimeoutOrNull

interface StepSensorSource {
    val available: Boolean

    // True while the phone has the sensor but refuses to start it.
    val stalled: StateFlow<Boolean>
    fun readings(): Flow<CounterReading>
    suspend fun readOnce(): CounterReading?
}

class AndroidStepSensorSource(context: Context, private val retryMillis: Long = RETRY_MILLIS) : StepSensorSource {
    private val resolver = context.contentResolver
    private val manager = context.getSystemService(SensorManager::class.java)
    private val sensor: Sensor? = manager?.getDefaultSensor(Sensor.TYPE_STEP_COUNTER)

    private val mutableStalled = MutableStateFlow(false)

    override val available: Boolean get() = sensor != null
    override val stalled: StateFlow<Boolean> = mutableStalled.asStateFlow()

    override fun readings(): Flow<CounterReading> = callbackFlow {
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                trySend(toReading(event))
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        if (manager == null || sensor == null) {
            close()
        } else {
            while (!manager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_NORMAL, 0)) {
                mutableStalled.value = true
                delay(retryMillis)
            }
            mutableStalled.value = false
        }
        awaitClose { manager?.unregisterListener(listener) }
    }

    override suspend fun readOnce(): CounterReading? = withTimeoutOrNull(READ_TIMEOUT_MILLIS) { readings().firstOrNull() }

    private fun toReading(event: SensorEvent): CounterReading {
        val elapsedNow = SystemClock.elapsedRealtime()
        val ageMillis = (elapsedNow - event.timestamp / 1_000_000L).coerceIn(0L, MAX_EVENT_AGE_MILLIS)
        return CounterReading(
            counter = event.values[0].toLong(),
            bootCount = Settings.Global.getInt(resolver, Settings.Global.BOOT_COUNT, -1),
            timeMillis = System.currentTimeMillis() - ageMillis,
            sinceBootMillis = elapsedNow - ageMillis,
        )
    }

    private companion object {
        const val RETRY_MILLIS = 30_000L
        const val READ_TIMEOUT_MILLIS = 3_000L
        const val MAX_EVENT_AGE_MILLIS = 10 * 60_000L
    }
}
