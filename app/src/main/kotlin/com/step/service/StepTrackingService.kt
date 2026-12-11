package com.step.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import com.step.MainActivity
import com.step.R
import com.step.StepApp
import com.step.domain.DayStats
import com.step.domain.Formatters
import com.step.widget.WidgetUpdater
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class StepTrackingService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private lateinit var notifications: NotificationManager

    private val shutdownReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            scope.launch { container().tracking.sync() }
        }
    }

    override fun onCreate() {
        super.onCreate()
        notifications = getSystemService(NotificationManager::class.java)
        notifications.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, getString(R.string.channel_tracking), NotificationManager.IMPORTANCE_LOW)
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(NOTIFICATION_ID, build(null), ServiceInfo.FOREGROUND_SERVICE_TYPE_HEALTH)
        } else {
            startForeground(NOTIFICATION_ID, build(null))
        }
        registerReceiver(shutdownReceiver, IntentFilter(Intent.ACTION_SHUTDOWN))

        val container = container()
        if (!container.tracking.available) {
            stopSelf()
            return
        }
        scope.launch { container.tracking.run() }
        scope.launch {
            container.steps.observeToday().collect {
                notifications.notify(NOTIFICATION_ID, build(it))
                runCatching { WidgetUpdater.update(applicationContext) }
                delay(NOTIFICATION_INTERVAL_MILLIS)
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_STICKY

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        unregisterReceiver(shutdownReceiver)
        scope.cancel()
        super.onDestroy()
    }

    private fun container() = (application as StepApp).container

    private fun build(stats: DayStats?): Notification {
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val builder = Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_step)
            .setContentIntent(open)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setCategory(Notification.CATEGORY_STATUS)
        if (stats == null) {
            builder.setContentTitle(getString(R.string.notification_waiting))
        } else {
            builder.setContentTitle(getString(R.string.notification_title, Formatters.steps(stats.steps)))
                .setContentText(
                    getString(R.string.notification_text, Formatters.kilometers(stats.distanceMeters), stats.activeKcal.toInt().toString())
                )
        }
        return builder.build()
    }

    private companion object {
        const val CHANNEL_ID = "tracking"
        const val NOTIFICATION_ID = 1
        const val NOTIFICATION_INTERVAL_MILLIS = 2_000L
    }
}
