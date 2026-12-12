package com.step.widget

import androidx.compose.runtime.Composable
import androidx.glance.GlanceTheme
import androidx.glance.color.ColorProviders
import androidx.glance.material3.ColorProviders
import com.step.domain.Accent
import com.step.domain.Appearance
import com.step.domain.ThemeMode
import com.step.ui.theme.StepPalettes

object WidgetTheme {
    fun colors(appearance: Appearance): ColorProviders? {
        if (appearance.accent == Accent.WALLPAPER) return null
        val light = StepPalettes.scheme(appearance.accent, dark = false)
        val dark = StepPalettes.scheme(appearance.accent, dark = true)
        return when (appearance.theme) {
            ThemeMode.SYSTEM -> ColorProviders(light, dark)
            ThemeMode.LIGHT -> ColorProviders(light, light)
            ThemeMode.DARK -> ColorProviders(dark, dark)
        }
    }
}

@Composable
fun StepWidgetTheme(appearance: Appearance, content: @Composable () -> Unit) {
    GlanceTheme(colors = WidgetTheme.colors(appearance) ?: GlanceTheme.colors, content = content)
}
