package com.step.ui.settings

import android.app.Application
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.provider.Settings
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf

@RunWith(AndroidJUnit4::class)
class SystemSettingsTest {
    private val app = ApplicationProvider.getApplicationContext<Application>()

    @Test
    fun appDetailsPointsAtThisApp() {
        val intent = SystemSettings.appDetails(app)
        assertEquals(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, intent.action)
        assertEquals("package:${app.packageName}", intent.data.toString())
    }

    @Test
    fun locationSourceOpensTheLocationScreen() {
        assertEquals(Settings.ACTION_LOCATION_SOURCE_SETTINGS, SystemSettings.locationSource().action)
    }

    @Test
    fun openStartsTheIntentInANewTask() {
        SystemSettings.open(app, SystemSettings.locationSource())
        val started = shadowOf(app).nextStartedActivity
        assertEquals(Settings.ACTION_LOCATION_SOURCE_SETTINGS, started.action)
        assertTrue(started.flags and Intent.FLAG_ACTIVITY_NEW_TASK != 0)
    }

    @Test
    fun openFallsBackToAppDetailsWhenTheScreenIsMissing() {
        val started = mutableListOf<String?>()
        val context = object : ContextWrapper(app) {
            override fun startActivity(intent: Intent) {
                started += intent.action
                if (intent.action == Settings.ACTION_LOCATION_SOURCE_SETTINGS) throw ActivityNotFoundException()
            }
        }
        SystemSettings.open(context as Context, SystemSettings.locationSource())
        assertEquals(listOf(Settings.ACTION_LOCATION_SOURCE_SETTINGS, Settings.ACTION_APPLICATION_DETAILS_SETTINGS), started)
    }
}
