package com.step.ui.settings

import android.app.AppOpsManager
import android.app.Application
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.ResolveInfo
import android.net.Uri
import android.os.PowerManager
import android.os.Process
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
        assertEquals(listOf(GuidanceAction.BATTERY), BackgroundGuidance.steps("Google", setOf(GuidanceAction.BATTERY)).map { it.action })
    }

    @Test
    fun xiaomiGetsBatteryAutostartAndAppInfo() {
        assertEquals(
            listOf(GuidanceAction.BATTERY, GuidanceAction.AUTOSTART, GuidanceAction.APP_DETAILS),
            BackgroundGuidance.steps("Xiaomi", setOf(GuidanceAction.BATTERY)).map { it.action },
        )
    }

    @Test
    fun realmeGetsBatteryAndAutoLaunch() {
        val steps = BackgroundGuidance.steps("realme", setOf(GuidanceAction.BATTERY))
        assertEquals(listOf("Unrestricted battery use", "Allow auto launch"), steps.map { it.title })
        assertEquals(listOf(GuidanceAction.BATTERY, GuidanceAction.AUTOSTART), steps.map { it.action })
    }

    @Test
    fun aReportedBatterySaverReplacesTheAndroidBatteryRow() {
        assertEquals(
            listOf(GuidanceAction.AUTOSTART, GuidanceAction.APP_DETAILS),
            BackgroundGuidance.steps("Xiaomi", GuidanceAction.entries.toSet()).map { it.action },
        )
    }
}

@RunWith(AndroidJUnit4::class)
class BackgroundSettingsLauncherTest {
    private val app = ApplicationProvider.getApplicationContext<Application>()

    @Test
    fun batteryAsksAndroidToAllowThisApp() {
        BackgroundSettingsLauncher.open(app, GuidanceAction.BATTERY)
        val intent = shadowOf(app).nextStartedActivity
        assertEquals(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, intent.action)
        assertEquals("package:${app.packageName}", intent.data.toString())
    }

    @Test
    fun batteryOpensTheListOnceAllowed() {
        shadowOf(app.getSystemService(PowerManager::class.java)).setIgnoringBatteryOptimizations(app.packageName, true)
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

@RunWith(AndroidJUnit4::class)
class BackgroundGuidanceDetectTest {
    private val app = ApplicationProvider.getApplicationContext<Application>()

    private fun autostart(mode: Int): Boolean? {
        shadowOf(app.getSystemService(AppOpsManager::class.java)).setMode(10008, Process.myUid(), app.packageName, mode)
        return BackgroundGuidance.detect(app, "Xiaomi")[GuidanceAction.AUTOSTART]
    }

    @Test
    fun autostartFollowsTheXiaomiSetting() {
        assertEquals(true, autostart(AppOpsManager.MODE_ALLOWED))
        assertEquals(false, autostart(AppOpsManager.MODE_IGNORED))
    }

    @Test
    fun anUnclearAnswerLeavesAutostartToBeTickedByHand() {
        assertEquals(null, autostart(AppOpsManager.MODE_DEFAULT))
    }

    private fun batterySaver(unrestrictedApps: String?): Boolean? {
        Settings.System.putString(app.contentResolver, "MILLET_NO_RESTRICT_APP", unrestrictedApps)
        return BackgroundGuidance.detect(app, "Xiaomi")[GuidanceAction.APP_DETAILS]
    }

    @Test
    fun batterySaverFollowsXiaomisListOfUnrestrictedApps() {
        assertEquals(true, batterySaver("com.whatsapp, ${app.packageName}"))
        assertEquals(false, batterySaver("com.whatsapp"))
        assertEquals("a longer name is another app", false, batterySaver("${app.packageName}.other"))
    }

    @Test
    fun withoutXiaomisListBatterySaverIsTickedByHand() {
        assertEquals(null, batterySaver(null))
    }

    @Test
    fun otherPhonesOnlyReportTheBatterySetting() {
        assertEquals(mapOf(GuidanceAction.BATTERY to false), BackgroundGuidance.detect(app, "Google"))
        shadowOf(app.getSystemService(PowerManager::class.java)).setIgnoringBatteryOptimizations(app.packageName, true)
        assertEquals(mapOf(GuidanceAction.BATTERY to true), BackgroundGuidance.detect(app, "Google"))
    }
}
