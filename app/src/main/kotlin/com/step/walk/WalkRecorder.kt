package com.step.walk

import android.database.sqlite.SQLiteException
import com.step.data.ProfileRepository
import com.step.data.WalkDraft
import com.step.data.WalkRepository
import com.step.data.WalkSessionEntity
import com.step.domain.CounterReading
import com.step.domain.GpsTrackFilter
import com.step.domain.StrideCalibrator
import com.step.domain.WalkSample
import com.step.domain.WalkMath
import com.step.domain.WalkSnapshot
import com.step.domain.WalkTarget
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
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

sealed interface WalkState {
    data object Idle : WalkState

    data class Active(
        val snapshot: WalkSnapshot,
        val steps: Int,
        val hasFix: Boolean,
        val startMillis: Long,
        val locationOn: Boolean = true,
        val target: WalkTarget = WalkTarget.NONE,
        val autoPaused: Boolean = false,
    ) : WalkState
}

class WalkRecorder(
    private val location: LocationSource,
    private val sensor: StepSensorSource,
    private val walks: WalkRepository,
    private val profiles: ProfileRepository,
    private val calibration: StrideCalibrationUpdater,
    private val scope: CoroutineScope,
    private val draftMillis: Long = DRAFT_MILLIS,
    private val nowMillis: () -> Long = System::currentTimeMillis,
) {
    private val lock = Any()
    private val mutableState = MutableStateFlow<WalkState>(WalkState.Idle)
    val state: StateFlow<WalkState> = mutableState.asStateFlow()

    private val draftMutex = Mutex()
    private var checkedForLost = false
    private val mutableRecovered = MutableStateFlow<Long?>(null)

    // The walk saved after a cut, until the user has been told about it.
    val recoveredWalk: StateFlow<Long?> = mutableRecovered.asStateFlow()

    private var tracker: WalkTracker? = null
    private var jobs: List<Job> = emptyList()
    private var baseline: CounterReading? = null
    private var latest: CounterReading? = null
    private var hasFix = false
    private var gpsOn = true
    private var pauseCounter: Long? = null
    private var pausedSteps = 0L
    private var target = WalkTarget.NONE
    private var autoPauseOn = false
    private var autoPaused = false
    private var lastMovedMillis = 0L

    fun start(target: WalkTarget = WalkTarget.NONE): Boolean = synchronized(lock) {
        if (tracker != null) return false
        val walk = WalkTracker(nowMillis())
        tracker = walk
        baseline = null
        latest = null
        hasFix = false
        gpsOn = true
        pauseCounter = null
        pausedSteps = 0
        this.target = target
        autoPaused = false
        lastMovedMillis = nowMillis()
        publish()
        jobs = listOf(
            scope.launch { keepDraft(walk) },
            scope.launch {
                location.fixes().catch { }.collect { fix ->
                    synchronized(lock) {
                        if (tracker?.onFix(fix) == true) lastMovedMillis = nowMillis()
                        if (fix.accuracyMeters <= GpsTrackFilter.MAX_ACCURACY_METERS) hasFix = true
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
                        onReading(reading)
                        publish()
                    }
                }
            },
            scope.launch {
                profiles.autoPause.catch { }.collect { on -> synchronized(lock) { autoPauseOn = on } }
            },
            scope.launch {
                while (true) {
                    delay(TICK_MILLIS)
                    synchronized(lock) {
                        autoPauseIfStill()
                        publish()
                    }
                }
            },
        )
        true
    }

    fun pause(): Boolean = synchronized(lock) {
        val current = tracker ?: return false
        if (current.paused) return false
        freeze(current)
        publish()
        true
    }

    fun resume(): Boolean = synchronized(lock) {
        val current = tracker ?: return false
        if (!current.paused) return false
        val frozenAt = pauseCounter
        val now = latest
        if (!autoPaused && frozenAt != null && now != null) pausedSteps += (now.counter - frozenAt).coerceAtLeast(0)
        unfreeze(current)
        publish()
        true
    }

    private fun freeze(current: WalkTracker) {
        current.pause(nowMillis())
        pauseCounter = (latest ?: baseline)?.counter
    }

    private fun unfreeze(current: WalkTracker) {
        current.resume(nowMillis())
        pauseCounter = null
        autoPaused = false
        lastMovedMillis = nowMillis()
    }

    private fun onReading(reading: CounterReading) {
        val first = baseline
        val current = tracker
        if (first == null) {
            baseline = reading
            if (current?.paused == true) pauseCounter = reading.counter
            return
        }
        if (reading.bootCount != first.bootCount || reading.counter < first.counter) return
        if (reading.counter > (latest ?: first).counter) lastMovedMillis = nowMillis()
        latest = reading
        val frozenAt = pauseCounter
        // The steps that end an automatic pause belong to the walk, so they are not subtracted.
        if (autoPaused && current != null && frozenAt != null && reading.counter - frozenAt >= AUTO_RESUME_STEPS) unfreeze(current)
    }

    private fun autoPauseIfStill() {
        val current = tracker ?: return
        if (!autoPauseOn || current.paused || !hasFix || baseline == null) return
        if (nowMillis() - lastMovedMillis < AUTO_PAUSE_MILLIS) return
        freeze(current)
        autoPaused = true
    }

    suspend fun stop(): Long? {
        val finished: WalkDraft
        synchronized(lock) {
            val current = tracker ?: return null
            jobs.forEach { it.cancel() }
            jobs = emptyList()
            tracker = null
            finished = WalkDraft(current.startMillis, endMillis(current), stepsNow(), current.track)
            mutableState.value = WalkState.Idle
        }
        return withContext(NonCancellable) {
            recoverLostWalk()
            draftMutex.withLock { finish(finished) }
        }
    }

    // A draft found when the process starts belongs to a walk that Android cut short.
    suspend fun recoverLostWalk() = draftMutex.withLock {
        if (checkedForLost) return@withLock
        walks.draft()?.let { mutableRecovered.value = finish(it) }
        checkedForLost = true
    }

    fun recoveredWalkShown() {
        mutableRecovered.value = null
    }

    private suspend fun keepDraft(walk: WalkTracker) {
        var savedPoints = 0
        var savedEnd = 0L
        while (true) {
            delay(draftMillis)
            try {
                recoverLostWalk()
                draftMutex.withLock {
                    val draft = synchronized(lock) {
                        if (tracker !== walk) return
                        WalkDraft(walk.startMillis, endMillis(walk), stepsNow(), walk.track.drop(savedPoints))
                    }
                    if (draft.endMillis != savedEnd || draft.points.isNotEmpty()) {
                        walks.saveDraft(draft.startMillis, draft.endMillis, draft.steps, draft.points)
                        savedPoints += draft.points.size
                        savedEnd = draft.endMillis
                    }
                }
            } catch (_: SQLiteException) {
                // A full disk must not end the walk; the next round tries again.
            }
        }
    }

    private suspend fun finish(walk: WalkDraft): Long? {
        val distance = walk.points.lastOrNull()?.distanceMeters ?: 0.0
        if (distance < MIN_SAVED_METERS) {
            walks.clearDraft()
            return null
        }
        val moving = WalkMath.movingMillis(walk.points)
        val sample = WalkSample(walk.steps, moving, distance)
        val usable = StrideCalibrator.isValid(profiles.current(), sample)
        val updated = calibration.apply(sample)
        return walks.finishDraft(
            WalkSessionEntity(
                startMillis = walk.startMillis,
                endMillis = walk.endMillis,
                distanceMeters = distance,
                steps = walk.steps,
                movingMillis = moving,
                calibratedTo = if (usable) updated.factor else null,
            ),
            walk.points,
        )
    }

    private fun endMillis(walk: WalkTracker) = walk.startMillis + walk.activeMillis(nowMillis())

    private fun stepsNow(): Int {
        val first = baseline ?: return 0
        val last = latest ?: return 0
        val end = pauseCounter ?: last.counter
        return (end - first.counter - pausedSteps).toInt().coerceAtLeast(0)
    }

    private fun publish() {
        val current = tracker ?: return
        mutableState.value = WalkState.Active(current.snapshot(nowMillis()), stepsNow(), hasFix, current.startMillis, gpsOn, target, autoPaused)
    }

    private companion object {
        const val TICK_MILLIS = 1_000L
        const val DRAFT_MILLIS = 10_000L
        const val MIN_SAVED_METERS = 20.0
        const val AUTO_PAUSE_MILLIS = 20_000L
        const val AUTO_RESUME_STEPS = 2
    }
}
