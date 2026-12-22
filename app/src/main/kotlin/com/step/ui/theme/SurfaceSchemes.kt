package com.step.ui.theme

import android.content.Context
import android.content.res.Configuration
import androidx.compose.material3.ColorScheme
import com.step.domain.Appearance
import com.step.domain.ThemeMode

// Colors for what is drawn outside the app window, where there is no StepTheme to ask.
object SurfaceSchemes {
    fun widget(context: Context, appearance: Appearance): ColorScheme =
        StepPalettes.scheme(appearance.accent, appearance.theme.isDark(isSystemNight(context)))

    // The notification shade always follows the system theme, not the app's.
    fun notification(context: Context, appearance: Appearance): ColorScheme =
        widget(context, appearance.copy(theme = ThemeMode.SYSTEM))

    private fun isSystemNight(context: Context): Boolean =
        context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
}
