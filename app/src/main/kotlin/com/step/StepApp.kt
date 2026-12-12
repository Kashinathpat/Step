package com.step

import android.app.Application
import com.step.widget.WidgetRefresher
import com.step.widget.WidgetUpdater
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.map

class StepApp : Application() {
    lateinit var container: AppContainer

    override fun onCreate() {
        super.onCreate()
        container = AppContainer.create(this)
        val profiles = container.profiles
        val goal = profiles.profile.map { it.dailyGoal }
        WidgetRefresher(profiles.appearance, goal, CoroutineScope(SupervisorJob() + Dispatchers.Default)) {
            WidgetUpdater.forceUpdate(this)
        }.start()
    }
}
