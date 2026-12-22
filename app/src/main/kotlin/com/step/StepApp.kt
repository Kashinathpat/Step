package com.step

import android.app.Application
import android.content.res.Configuration
import com.step.tracking.TrackingStarter
import com.step.widget.WidgetRefresher
import com.step.widget.WidgetUpdater
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch

class StepApp : Application() {
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    lateinit var container: AppContainer

    override fun onCreate() {
        super.onCreate()
        container = AppContainer.create(this)
        val profiles = container.profiles
        appScope.launch {
            profiles.stepNotification.distinctUntilChanged().drop(1).collect { enabled ->
                if (enabled) TrackingStarter.start(this@StepApp) else TrackingStarter.stop(this@StepApp)
            }
        }
        val recorder = container.walkRecorder
        appScope.launch { runCatching { recorder.recoverLostWalk() } }
        WidgetRefresher(profiles.appearance, profiles.dailyGoal, profiles.widgetOptions, appScope) {
            WidgetUpdater.update(this)
        }.start()
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        appScope.launch { runCatching { WidgetUpdater.update(this@StepApp) } }
    }
}
