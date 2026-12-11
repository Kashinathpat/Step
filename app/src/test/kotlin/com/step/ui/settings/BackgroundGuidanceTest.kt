package com.step.ui.settings

import android.app.Application
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.ResolveInfo
import android.net.Uri
import android.provider.Settings
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf

class BackgroundGuidanceLogicTest {
    @Test
    fun recognizesXiaomiFamilyCaseInsensitively() {
        assertTrue(BackgroundGuidance.isXiaomi("Xiaomi"))
        assertTrue(BackgroundGuidance.isXiaomi("REDMI"))
        assertTrue(BackgroundGuidance.isXiaomi("poco"))
        assertFalse(BackgroundGuidance.isXiaomi("samsung"))
        assertFalse(BackgroundGuidance.isXiaomi(""))
    }

    @Test
    fun otherBrandsGetBatteryOnly() {
        assertEquals(listOf(GuidanceAction.BATTERY), BackgroundGuidance.steps("Google").map { it.action })
    }

    @Test
    fun xiaomiGetsBatteryAutostartAndAppInfo() {
        assertEquals(
            listOf(GuidanceAction.BATTERY, GuidanceAction.AUTOSTART, GuidanceAction.APP_DETAILS),
            BackgroundGuidance.steps("Xiaomi").map { it.action },
        )
    }
}

@RunWith(AndroidJUnit4::class)
class BackgroundSettingsLauncherTest {
    private val app = ApplicationProvider.getApplicationContext<Application>()

    @Test
    fun batteryOpensOptimizationList() {
        BackgroundSettingsLauncher.open(app, GuidanceAction.BATTERY)
        assertEquals(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS, shadowOf(app).nextStartedActivity.action)
    }

    @Test
    fun appDetailsTargetsThisPackage() {
        BackgroundSettingsLauncher.open(app, GuidanceAction.APP_DETAILS)
        val intent: Intent = shadowOf(app).nextStartedActivity
        assertEquals(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, intent.action)
        assertEquals("package:${app.packageName}", intent.data.toString())
    }

    @Test
    fun autostartOpensMiuiScreen() {
        BackgroundSettingsLauncher.open(app, GuidanceAction.AUTOSTART)
        assertEquals("com.miui.securitycenter", shadowOf(app).nextStartedActivity.component?.packageName)
    }

    @Test
    fun missingScreenFallsBackToAppDetails() {
        shadowOf(app).checkActivities(true)
        val details = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${app.packageName}"))
        shadowOf(app.packageManager).addResolveInfoForIntent(details, ResolveInfo().apply {
            activityInfo = ActivityInfo().apply {
                packageName = "com.android.settings"
                name = "InstalledAppDetails"
            }
        })
        BackgroundSettingsLauncher.open(app, GuidanceAction.AUTOSTART)
        assertEquals(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, shadowOf(app).nextStartedActivity.action)
    }
}
