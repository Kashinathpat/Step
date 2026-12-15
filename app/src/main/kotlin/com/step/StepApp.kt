package com.step

import android.app.Application
import android.content.res.Configuration
import com.step.widget.WidgetRefresher
import com.step.widget.WidgetUpdater
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class StepApp : Application() {
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    lateinit var container: AppContainer

    override fun onCreate() {
        super.onCreate()
        container = AppContainer.create(this)
        val profiles = container.profiles
        WidgetRefresher(profiles.appearance, profiles.dailyGoal, profiles.widgetOptions, appScope) {
            WidgetUpdater.forceUpdate(this)
        }.start()
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        appScope.launch { runCatching { WidgetUpdater.forceUpdate(this@StepApp) } }
    }
}
