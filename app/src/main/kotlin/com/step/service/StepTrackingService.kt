package com.step.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import com.step.R
import com.step.StepApp
import com.step.domain.throttleLatest
import com.step.notification.StepNotificationBuilder
import com.step.widget.WidgetUpdater
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

class StepTrackingService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private lateinit var notifications: NotificationManager
    private val builder by lazy { StepNotificationBuilder(this) }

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
        val placeholder = builder.placeholder(CHANNEL_ID)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(NOTIFICATION_ID, placeholder, ServiceInfo.FOREGROUND_SERVICE_TYPE_HEALTH)
        } else {
            startForeground(NOTIFICATION_ID, placeholder)
        }
        registerReceiver(shutdownReceiver, IntentFilter(Intent.ACTION_SHUTDOWN))

        val container = container()
        if (!container.tracking.available) {
            stopSelf()
            return
        }
        scope.launch { container.tracking.run() }
        scope.launch {
            combine(container.todaySummary().throttleLatest(NOTIFICATION_INTERVAL_MILLIS), container.profiles.appearance) { data, appearance -> data to appearance }
                .collect { (data, appearance) ->
                    notifications.notify(NOTIFICATION_ID, builder.build(CHANNEL_ID, data, appearance))
                    runCatching { WidgetUpdater.update(applicationContext) }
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

    private companion object {
        const val CHANNEL_ID = "tracking"
        const val NOTIFICATION_ID = 1
        const val NOTIFICATION_INTERVAL_MILLIS = 15_000L
    }
}
