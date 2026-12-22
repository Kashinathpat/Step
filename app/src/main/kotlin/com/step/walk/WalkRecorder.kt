package com.step.walk

import com.step.data.ProfileRepository
import com.step.data.WalkRepository
import com.step.data.WalkSessionEntity
import com.step.domain.CounterReading
import com.step.domain.StrideCalibrator
import com.step.domain.WalkSample
import com.step.domain.WalkMath
import com.step.domain.WalkSnapshot
import com.step.domain.WalkTracker
import com.step.sensor.StepSensorSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface WalkState {
    data object Idle : WalkState

    data class Active(
        val snapshot: WalkSnapshot,
        val steps: Int,
        val hasFix: Boolean,
        val startMillis: Long,
        val locationOn: Boolean = true,
    ) : WalkState
}

class WalkRecorder(
    private val location: LocationSource,
    private val sensor: StepSensorSource,
    private val walks: WalkRepository,
    private val profiles: ProfileRepository,
    private val calibration: StrideCalibrationUpdater,
    private val scope: CoroutineScope,
    private val nowMillis: () -> Long = System::currentTimeMillis,
) {
    private val lock = Any()
    private val mutableState = MutableStateFlow<WalkState>(WalkState.Idle)
    val state: StateFlow<WalkState> = mutableState.asStateFlow()

    private var tracker: WalkTracker? = null
    private var jobs: List<Job> = emptyList()
    private var baseline: CounterReading? = null
    private var latest: CounterReading? = null
    private var hasFix = false
    private var gpsOn = true
    private var pauseCounter: Long? = null
    private var pausedSteps = 0L

    fun start(): Boolean = synchronized(lock) {
        if (tracker != null) return false
        tracker = WalkTracker(nowMillis())
        baseline = null
        latest = null
        hasFix = false
        gpsOn = true
        pauseCounter = null
        pausedSteps = 0
        publish()
        jobs = listOf(
            scope.launch {
                location.fixes().catch { }.collect { fix ->
                    synchronized(lock) {
                        tracker?.onFix(fix)
                        hasFix = true
                        publish()
                    }
                }
            },
            scope.launch {
                location.gpsEnabled.catch { }.collect { on ->
                    synchronized(lock) {
                        gpsOn = on
                        publish()
                    }
                }
            },
            scope.launch {
                sensor.readings().catch { }.collect { reading ->
                    synchronized(lock) {
                        val first = baseline
                        if (first == null) baseline = reading
                        else if (reading.bootCount == first.bootCount && reading.counter >= first.counter) latest = reading
                        publish()
                    }
                }
            },
            scope.launch {
                while (true) {
                    delay(TICK_MILLIS)
                    synchronized(lock) { publish() }
                }
            },
        )
        true
    }

    fun pause(): Boolean = synchronized(lock) {
        val current = tracker ?: return false
        if (current.paused) return false
        current.pause(nowMillis())
        pauseCounter = (latest ?: baseline)?.counter
        publish()
        true
    }

    fun resume(): Boolean = synchronized(lock) {
        val current = tracker ?: return false
        if (!current.paused) return false
        current.resume(nowMillis())
        val frozenAt = pauseCounter
        val now = latest
        if (frozenAt != null && now != null) pausedSteps += (now.counter - frozenAt).coerceAtLeast(0)
        pauseCounter = null
        publish()
        true
    }

    suspend fun stop(): Long? {
        val finished: Triple<WalkTracker, Int, Long>
        synchronized(lock) {
            val current = tracker ?: return null
            jobs.forEach { it.cancel() }
            jobs = emptyList()
            tracker = null
            finished = Triple(current, stepsNow(), current.startMillis + current.activeMillis(nowMillis()))
            mutableState.value = WalkState.Idle
        }
        val (walk, steps, endMillis) = finished
        val track = walk.track
        val distance = track.lastOrNull()?.distanceMeters ?: 0.0
        if (distance < MIN_SAVED_METERS) return null

        return withContext(NonCancellable) {
            val moving = WalkMath.movingMillis(track)
            val sample = WalkSample(steps, moving, distance)
            val usable = StrideCalibrator.isValid(profiles.current(), sample)
            val updated = calibration.apply(sample)
            val calibrated = if (usable) updated.factor else null
            walks.save(
                WalkSessionEntity(
                    startMillis = walk.startMillis,
                    endMillis = endMillis,
                    distanceMeters = distance,
                    steps = steps,
                    movingMillis = moving,
                    calibratedTo = calibrated,
                ),
                track,
            )
        }
    }

    private fun stepsNow(): Int {
        val first = baseline ?: return 0
        val last = latest ?: return 0
        val end = pauseCounter ?: last.counter
        return (end - first.counter - pausedSteps).toInt().coerceAtLeast(0)
    }

    private fun publish() {
        val current = tracker ?: return
        mutableState.value = WalkState.Active(current.snapshot(nowMillis()), stepsNow(), hasFix, current.startMillis, gpsOn)
    }

    private companion object {
        const val TICK_MILLIS = 1_000L
        const val MIN_SAVED_METERS = 20.0
    }
}
