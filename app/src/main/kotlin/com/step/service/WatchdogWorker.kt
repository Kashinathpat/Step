package com.step.service

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.step.StepApp
import com.step.tracking.TrackingStarter
import com.step.widget.WidgetUpdater

class WatchdogWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        if (!TrackingStarter.hasPermission(applicationContext)) return Result.success()
        val container = (applicationContext as StepApp).container
        container.tracking.sync()
        runCatching { container.miuiSync.sync() }
        runCatching { container.healthSync.sync(inBackground = true) }
        runCatching { WidgetUpdater.update(applicationContext) }
        TrackingStarter.startIfEnabled(applicationContext)
        return Result.success()
    }
}
