package com.step.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder
import com.step.R
import com.step.StepApp
import com.step.domain.Appearance
import com.step.notification.WalkNotificationBuilder
import com.step.ui.theme.SurfaceSchemes
import com.step.walk.WalkState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

class WalkSessionService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val builder by lazy { WalkNotificationBuilder(this) }
    private val appearance = MutableStateFlow(Appearance())
    private lateinit var notifications: NotificationManager

    private val recorder get() = (application as StepApp).container.walkRecorder

    override fun onCreate() {
        super.onCreate()
        notifications = getSystemService(NotificationManager::class.java)
        notifications.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, getString(R.string.channel_walk), NotificationManager.IMPORTANCE_LOW)
        )
        startForeground(NOTIFICATION_ID, builder.placeholder(CHANNEL_ID, scheme(Appearance())), ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION)

        val container = (application as StepApp).container
        scope.launch { container.profiles.appearance.collect { appearance.value = it } }
        // Two listeners could deliver readings out of order, which looks like a reboot to the step counter.
        scope.launch { if (!container.profiles.stepNotification.first()) container.tracking.run() }
        scope.launch {
            val started = withTimeoutOrNull(START_GRACE_MILLIS) { recorder.state.first { it is WalkState.Active } }
            if (started == null) {
                stopSelf()
                return@launch
            }
            recorder.state.distinctUntilChangedBy(::visibleParts).collect { state ->
                when (state) {
                    is WalkState.Active -> notifications.notify(NOTIFICATION_ID, builder.build(CHANNEL_ID, state, scheme(appearance.value)))
                    WalkState.Idle -> stopSelf()
                }
            }
        }
    }

    // The clock ticks by itself in the notification, so only changes worth redrawing are posted.
    private fun visibleParts(state: WalkState): Any = when (state) {
        WalkState.Idle -> state
        is WalkState.Active -> listOf(
            state.snapshot.paused, state.autoPaused, state.locationOn, state.hasFix, (state.snapshot.distanceMeters / 10).toInt(), state.steps / STEPS_PER_UPDATE,
        )
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_PAUSE -> recorder.pause()
            ACTION_RESUME -> recorder.resume()
            ACTION_STOP -> scope.launch { recorder.stop() }
        }
        return START_NOT_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    private fun scheme(appearance: Appearance) = SurfaceSchemes.notification(this, appearance)

    companion object {
        const val ACTION_PAUSE = "com.step.action.WALK_PAUSE"
        const val ACTION_RESUME = "com.step.action.WALK_RESUME"
        const val ACTION_STOP = "com.step.action.WALK_STOP"
        private const val CHANNEL_ID = "walk"
        private const val NOTIFICATION_ID = 2
        private const val START_GRACE_MILLIS = 5_000L
        private const val STEPS_PER_UPDATE = 10
    }
}
