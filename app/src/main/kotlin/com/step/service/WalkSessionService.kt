package com.step.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder
import com.step.MainActivity
import com.step.R
import com.step.StepApp
import com.step.domain.Formatters
import com.step.walk.WalkState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

class WalkSessionService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private lateinit var notifications: NotificationManager

    override fun onCreate() {
        super.onCreate()
        notifications = getSystemService(NotificationManager::class.java)
        notifications.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, getString(R.string.channel_walk), NotificationManager.IMPORTANCE_LOW)
        )
        startForeground(NOTIFICATION_ID, build(null), ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION)

        val recorder = (application as StepApp).container.walkRecorder
        scope.launch {
            val started = withTimeoutOrNull(START_GRACE_MILLIS) { recorder.state.first { it is WalkState.Active } }
            if (started == null) {
                stopSelf()
                return@launch
            }
            recorder.state.collect { state ->
                when (state) {
                    is WalkState.Active -> notifications.notify(NOTIFICATION_ID, build(state))
                    WalkState.Idle -> stopSelf()
                }
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_NOT_STICKY

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    private fun build(state: WalkState.Active?): Notification {
        val open = PendingIntent.getActivity(
            this, 1, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val builder = Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_step)
            .setContentIntent(open)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setCategory(Notification.CATEGORY_STATUS)
        if (state == null || !state.hasFix) {
            builder.setContentTitle(getString(R.string.walk_waiting))
        } else if (state.snapshot.paused) {
            builder.setContentTitle(getString(R.string.walk_paused_title, Formatters.kilometers(state.snapshot.distanceMeters)))
                .setContentText(getString(R.string.walk_paused_text, Formatters.clock(state.snapshot.elapsedMillis)))
        } else {
            val snapshot = state.snapshot
            builder.setContentTitle(getString(R.string.walk_title, Formatters.kilometers(snapshot.distanceMeters)))
                .setContentText(getString(R.string.walk_text, Formatters.clock(snapshot.elapsedMillis), Formatters.pace(snapshot.averagePaceMillisPerKm)))
        }
        return builder.build()
    }

    private companion object {
        const val CHANNEL_ID = "walk"
        const val NOTIFICATION_ID = 2
        const val START_GRACE_MILLIS = 5_000L
    }
}
