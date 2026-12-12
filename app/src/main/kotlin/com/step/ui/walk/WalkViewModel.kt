package com.step.ui.walk

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.step.data.ProfileRepository
import com.step.data.WalkRepository
import com.step.data.WalkSessionEntity
import com.step.domain.CalibrationInfo
import com.step.domain.Split
import com.step.domain.SpeedPoint
import com.step.domain.TrackPoint
import com.step.domain.WalkMath
import com.step.walk.StrideCalibrationUpdater
import com.step.walk.WalkRecorder
import com.step.walk.WalkState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class WalkSummary(
    val id: Long,
    val startMillis: Long,
    val distanceMeters: Double,
    val durationMillis: Long,
    val steps: Int,
    val paceMillisPerKm: Long,
)

data class WalkUiState(
    val active: WalkState.Active? = null,
    val recent: List<WalkSummary> = emptyList(),
    val calibration: Float = 1f,
    val calibrationInfo: CalibrationInfo = CalibrationInfo.NONE,
    val manualStride: Boolean = false,
)

fun WalkSessionEntity.toSummary() = WalkSummary(
    id = id,
    startMillis = startMillis,
    distanceMeters = distanceMeters,
    durationMillis = endMillis - startMillis,
    steps = steps,
    paceMillisPerKm = if (distanceMeters < 10.0 || movingMillis <= 0) 0 else (movingMillis * 1000.0 / distanceMeters).toLong(),
)

class WalkViewModel(
    private val recorder: WalkRecorder,
    walks: WalkRepository,
    profiles: ProfileRepository,
    calibration: StrideCalibrationUpdater,
) : ViewModel() {
    val state: StateFlow<WalkUiState> = combine(
        recorder.state,
        walks.observeSessions(),
        profiles.profile,
        calibration.observeInfo(),
    ) { walk, sessions, profile, info ->
        WalkUiState(
            active = walk as? WalkState.Active,
            recent = sessions.map { it.toSummary() },
            calibration = profile.strideCalibration,
            calibrationInfo = info,
            manualStride = profile.manualStrideCm != null,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), WalkUiState())

    fun start(): Boolean = recorder.start()

    fun pause(): Boolean = recorder.pause()

    fun resume(): Boolean = recorder.resume()

    fun stop(onSaved: (Long?) -> Unit) {
        viewModelScope.launch { onSaved(recorder.stop()) }
    }
}

data class WalkDetailState(
    val loading: Boolean = true,
    val session: WalkSessionEntity? = null,
    val splits: List<Split> = emptyList(),
    val speed: List<SpeedPoint> = emptyList(),
    val route: List<TrackPoint> = emptyList(),
)

class WalkDetailViewModel(
    private val id: Long,
    private val walks: WalkRepository,
    private val calibration: StrideCalibrationUpdater,
) : ViewModel() {
    private val mutable = MutableStateFlow(WalkDetailState())
    val state: StateFlow<WalkDetailState> = mutable

    init {
        viewModelScope.launch {
            val session = walks.session(id)
            val points = if (session == null) emptyList() else walks.points(id)
            mutable.value = WalkDetailState(
                loading = false,
                session = session,
                splits = WalkMath.splits(points),
                speed = WalkMath.speedProfile(points),
                route = points,
            )
        }
    }

    fun delete(onDone: () -> Unit) {
        viewModelScope.launch {
            walks.delete(id)
            calibration.apply()
            onDone()
        }
    }
}
