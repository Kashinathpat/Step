package com.step.ui.settings

import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.core.net.toUri

enum class GuidanceAction { BATTERY, AUTOSTART, APP_DETAILS }

data class GuidanceStep(val title: String, val body: String, val action: GuidanceAction, val button: String)

object BackgroundGuidance {
    private val XIAOMI_BRANDS = setOf("xiaomi", "redmi", "poco")

    fun isXiaomi(manufacturer: String) = manufacturer.lowercase() in XIAOMI_BRANDS

    fun steps(manufacturer: String): List<GuidanceStep> = buildList {
        add(
            GuidanceStep(
                "Allow unrestricted battery use",
                "Find Step in the list and choose Don't optimize, so the live count is not paused.",
                GuidanceAction.BATTERY,
                "Open battery settings",
            )
        )
        if (isXiaomi(manufacturer)) {
            add(
                GuidanceStep(
                    "Turn on autostart",
                    "MIUI stops apps in the background unless autostart is on for them.",
                    GuidanceAction.AUTOSTART,
                    "Open autostart",
                )
            )
            add(
                GuidanceStep(
                    "Set battery saver to No restrictions",
                    "Open App info, then Battery saver, and pick No restrictions.",
                    GuidanceAction.APP_DETAILS,
                    "Open app info",
                )
            )
        }
    }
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
            GuidanceAction.APP_DETAILS -> appDetails(context)
        }
        try {
            context.startActivity(primary.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (_: ActivityNotFoundException) {
            context.startActivity(appDetails(context).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (_: SecurityException) {
            context.startActivity(appDetails(context).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    private fun appDetails(context: Context) =
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, "package:${context.packageName}".toUri())
}
