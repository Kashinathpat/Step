package com.step.widget

import android.content.Context
import androidx.glance.appwidget.updateAll

object WidgetUpdater {
    private const val MIN_INTERVAL_MILLIS = 30_000L
    private val throttle = UpdateThrottle(MIN_INTERVAL_MILLIS)

    suspend fun update(context: Context) {
        if (throttle.tryAcquire()) StepWidget().updateAll(context)
    }

    suspend fun forceUpdate(context: Context) {
        StepWidget().updateAll(context)
    }
}
