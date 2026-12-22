package com.step.ui.settings

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.PowerManager
import android.provider.Settings

enum class GuidanceAction { BATTERY, AUTOSTART, APP_DETAILS }

data class GuidanceStep(val title: String, val body: String, val action: GuidanceAction)

object BackgroundGuidance {
    private val XIAOMI_BRANDS = setOf("xiaomi", "redmi", "poco")

    fun isXiaomi(manufacturer: String) = manufacturer.lowercase() in XIAOMI_BRANDS

    fun steps(manufacturer: String): List<GuidanceStep> = buildList {
        add(GuidanceStep("Unrestricted battery use", "Find Step and choose Don't optimize.", GuidanceAction.BATTERY))
        if (isXiaomi(manufacturer)) {
            add(GuidanceStep("Autostart", "MIUI stops background apps without it.", GuidanceAction.AUTOSTART))
            add(GuidanceStep("Battery saver: No restrictions", "App info, then Battery saver.", GuidanceAction.APP_DETAILS))
        }
    }

    fun batteryUnrestricted(context: Context): Boolean =
        context.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(context.packageName)
}

object BackgroundSettingsLauncher {
    private val MIUI_AUTOSTART = ComponentName(
        "com.miui.securitycenter",
        "com.miui.permcenter.autostart.AutoStartManagementActivity",
    )

    fun open(context: Context, action: GuidanceAction) {
        val primary = when (action) {
            GuidanceAction.BATTERY -> Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
            GuidanceAction.AUTOSTART -> Intent().setComponent(MIUI_AUTOSTART)
            GuidanceAction.APP_DETAILS -> SystemSettings.appDetails(context)
        }
        SystemSettings.open(context, primary)
    }
}
