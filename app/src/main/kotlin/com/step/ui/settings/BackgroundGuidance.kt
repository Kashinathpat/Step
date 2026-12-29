package com.step.ui.settings

import android.annotation.SuppressLint
import android.app.AppOpsManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.PowerManager
import android.os.Process
import android.provider.Settings
import androidx.core.net.toUri

enum class GuidanceAction { BATTERY, AUTOSTART, APP_DETAILS }

data class GuidanceStep(val title: String, val body: String, val action: GuidanceAction)

object BackgroundGuidance {
    private const val MIUI_OP_AUTOSTART = 10008
    private const val MIUI_UNRESTRICTED_APPS = "MILLET_NO_RESTRICT_APP"
    private val XIAOMI_BRANDS = setOf("xiaomi", "redmi", "poco")

    fun isXiaomi(manufacturer: String) = manufacturer.lowercase() in XIAOMI_BRANDS

    // Where Xiaomi reports its battery saver, that setting also controls Android's own, so one row covers both.
    fun steps(manufacturer: String, detected: Set<GuidanceAction>): List<GuidanceStep> = buildList {
        if (GuidanceAction.APP_DETAILS !in detected) add(GuidanceStep("Unrestricted battery use", "Let Step keep running in the background.", GuidanceAction.BATTERY))
        if (isXiaomi(manufacturer)) {
            add(GuidanceStep("Autostart", "MIUI stops background apps without it.", GuidanceAction.AUTOSTART))
            add(GuidanceStep("Battery saver: No restrictions", "App info, then Battery saver.", GuidanceAction.APP_DETAILS))
        }
        if (manufacturer.equals("realme", ignoreCase = true)) {
            add(GuidanceStep("Allow auto launch", "App info, then Battery usage.", GuidanceAction.AUTOSTART))
        }
    }

    fun batteryUnrestricted(context: Context): Boolean =
        context.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(context.packageName)

    // What the phone can tell by itself. A setting missing here has to be ticked by hand.
    fun detect(context: Context, manufacturer: String): Map<GuidanceAction, Boolean> = buildMap {
        put(GuidanceAction.BATTERY, batteryUnrestricted(context))
        if (isXiaomi(manufacturer)) {
            autostartAllowed(context)?.let { put(GuidanceAction.AUTOSTART, it) }
            batterySaverOff(context)?.let { put(GuidanceAction.APP_DETAILS, it) }
        }
    }

    // Xiaomi keeps autostart as a private app-op that has a number but no public name.
    private fun autostartAllowed(context: Context): Boolean? = runCatching {
        val mode = AppOpsManager::class.java
            .getMethod("checkOpNoThrow", Int::class.javaPrimitiveType, Int::class.javaPrimitiveType, String::class.java)
            .invoke(context.getSystemService(AppOpsManager::class.java), MIUI_OP_AUTOSTART, Process.myUid(), context.packageName)
        when (mode) {
            AppOpsManager.MODE_ALLOWED -> true
            AppOpsManager.MODE_IGNORED -> false
            else -> null
        }
    }.getOrNull()

    // Xiaomi lists the apps set to "No restrictions" here, separated by commas.
    private fun batterySaverOff(context: Context): Boolean? = runCatching {
        Settings.System.getString(context.contentResolver, MIUI_UNRESTRICTED_APPS)?.split(',')?.any { it.trim() == context.packageName }
    }.getOrNull()
}

object BackgroundSettingsLauncher {
    private val MIUI_AUTOSTART = ComponentName(
        "com.miui.securitycenter",
        "com.miui.permcenter.autostart.AutoStartManagementActivity",
    )

    fun open(context: Context, action: GuidanceAction) {
        val primary = when (action) {
            GuidanceAction.BATTERY -> battery(context)
            GuidanceAction.AUTOSTART -> Intent().setComponent(MIUI_AUTOSTART)
            GuidanceAction.APP_DETAILS -> SystemSettings.appDetails(context)
        }
        SystemSettings.open(context, primary)
    }

    // Android shows nothing when asked again after it was allowed, so the full list opens instead.
    @SuppressLint("BatteryLife")
    private fun battery(context: Context) =
        if (BackgroundGuidance.batteryUnrestricted(context)) Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
        else Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, "package:${context.packageName}".toUri())
}
