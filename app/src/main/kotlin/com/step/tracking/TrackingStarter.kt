package com.step.tracking

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.step.StepApp
import com.step.service.StepTrackingService
import com.step.service.WalkSessionService
import com.step.service.WatchdogWorker
import kotlinx.coroutines.flow.first
import java.util.concurrent.TimeUnit

object TrackingStarter {
    private const val WATCHDOG_NAME = "step-watchdog"

    fun hasPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACTIVITY_RECOGNITION) == PackageManager.PERMISSION_GRANTED

    fun start(context: Context) {
        if (!hasPermission(context)) return
        try {
            ContextCompat.startForegroundService(context, Intent(context, StepTrackingService::class.java))
        } catch (_: IllegalStateException) {
            // Background start was refused; the watchdog still records steps from the hardware counter.
        }
        scheduleWatchdog(context)
    }

    suspend fun startIfEnabled(context: Context) {
        if (!hasPermission(context)) return
        val enabled = (context.applicationContext as StepApp).container.profiles.stepNotification.first()
        if (enabled) start(context) else scheduleWatchdog(context)
    }

    fun stop(context: Context) {
        context.stopService(Intent(context, StepTrackingService::class.java))
    }

    fun hasLocationPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED

    fun startWalkService(context: Context) {
        ContextCompat.startForegroundService(context, Intent(context, WalkSessionService::class.java))
    }

    fun scheduleWatchdog(context: Context) {
        val request = PeriodicWorkRequestBuilder<WatchdogWorker>(15, TimeUnit.MINUTES).build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(WATCHDOG_NAME, ExistingPeriodicWorkPolicy.KEEP, request)
    }
}
