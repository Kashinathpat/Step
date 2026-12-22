package com.step.ui.walk

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.step.data.ProfileRepository
import com.step.data.StepRepository
import com.step.data.WalkRepository
import com.step.data.WalkSessionEntity
import com.step.domain.CalibrationInfo
import com.step.domain.CalorieModel
import com.step.domain.GoalProgress
import com.step.domain.Split
import com.step.domain.SpeedPoint
import com.step.domain.StrideModel
import com.step.domain.TrackPoint
import com.step.domain.WalkMath
import com.step.domain.WalkTarget
import com.step.domain.WalkTargets
import com.step.walk.StrideCalibrationUpdater
import com.step.walk.WalkRecorder
import com.step.walk.WalkState
import kotlinx.coroutines.flow.Flow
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
    val calibrationInfo: CalibrationInfo = CalibrationInfo.NONE,
    val manualStride: Boolean = false,
    val strideCm: Double = 0.0,
    val goal: GoalProgress = GoalProgress(0, 8_000),
    val target: WalkTarget = WalkTarget.GOAL,
) {
    val usualPace: Long get() = WalkTargets.usualPace(recent.map { it.paceMillisPerKm })
}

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
    private val walks: WalkRepository,
    profiles: ProfileRepository,
    calibration: StrideCalibrationUpdater,
    steps: StepRepository,
) : ViewModel() {
    private val target = MutableStateFlow(WalkTarget.GOAL)
    private val routes = mutableMapOf<Long, List<TrackPoint>>()

    private val idle: Flow<WalkUiState> = combine(
        walks.observeSessions(),
        profiles.profile,
        calibration.observeInfo(),
        steps.observeToday(),
        target,
    ) { sessions, profile, info, today, target ->
        val goal = GoalProgress(today.steps, profile.dailyGoal)
        WalkUiState(
            recent = sessions.map { it.toSummary() },
            calibrationInfo = info,
            manualStride = profile.manualStrideCm != null,
            strideCm = StrideModel.strideMeters(profile, StrideModel.DEFAULT_CADENCE) * 100,
            goal = goal,
            target = target.orNoneIfMet(goal),
        )
    }

    val state: StateFlow<WalkUiState> = combine(recorder.state, idle) { walk, idle -> idle.copy(active = walk as? WalkState.Active) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), WalkUiState())

    fun setTarget(value: WalkTarget) {
        target.value = value
    }

    suspend fun route(id: Long): List<TrackPoint> = routes.getOrPut(id) { walks.points(id) }

    fun start(): Boolean = recorder.start(state.value.target)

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
    val kcal: Double = 0.0,
)

class WalkDetailViewModel(id: Long, walks: WalkRepository, profiles: ProfileRepository) : ViewModel() {
    private val mutable = MutableStateFlow(WalkDetailState())
    val state: StateFlow<WalkDetailState> = mutable

    init {
        viewModelScope.launch {
            val session = walks.session(id)
            val points = if (session == null) emptyList() else walks.points(id)
            val weight = profiles.current().weightKg
            mutable.value = WalkDetailState(
                loading = false,
                session = session,
                splits = WalkMath.splits(points),
                speed = WalkMath.speedProfile(points),
                route = points,
                kcal = session?.let {
                    CalorieModel.netKcal(StrideModel.cadence(it.steps, it.movingMillis), it.movingMillis, it.distanceMeters, weight)
                } ?: 0.0,
            )
        }
    }
}
