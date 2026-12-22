package com.step.widget

import android.content.Context
import android.content.res.Configuration
import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.toArgb
import com.step.domain.Appearance
import com.step.domain.ThemeMode
import com.step.ui.theme.StepExtraColors
import com.step.ui.theme.StepPalettes

class WidgetPalette(
    val surface: Int,
    val elevated: Int,
    val primary: Int,
    val primaryContainer: Int,
    val onPrimaryContainer: Int,
    val secondary: Int,
    val secondaryContainer: Int,
    val onSecondaryContainer: Int,
    val textPrimary: Int,
    val textSecondary: Int,
    val outline: Int,
    val hairline: Int,
    val waveBase1: Int,
    val waveBase2: Int,
    val waveCrest: Int,
    val waveOver1: Int,
    val waveOver2: Int,
    val waveOverCrest: Int,
    val pillGlass: Int,
) {
    fun progressContainer(overGoal: Boolean) = if (overGoal) secondaryContainer else primaryContainer

    fun onProgressContainer(overGoal: Boolean) = if (overGoal) onSecondaryContainer else onPrimaryContainer
}

object WidgetPalettes {
    fun forNotification(context: Context, appearance: Appearance): WidgetPalette =
        resolve(appearance.copy(theme = ThemeMode.SYSTEM), isSystemNight(context))

    fun isSystemNight(context: Context): Boolean =
        context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES

    fun resolve(appearance: Appearance, systemNight: Boolean): WidgetPalette {
        val dark = appearance.theme.isDark(systemNight)
        return fromScheme(StepPalettes.scheme(appearance.accent, dark), StepPalettes.extras(appearance.accent, dark))
    }

    private fun fromScheme(scheme: ColorScheme, extras: StepExtraColors): WidgetPalette = WidgetPalette(
        surface = scheme.surfaceContainerLowest.toArgb(),
        elevated = scheme.surfaceContainer.toArgb(),
        primary = scheme.primary.toArgb(),
        primaryContainer = scheme.primaryContainer.toArgb(),
        onPrimaryContainer = scheme.onPrimaryContainer.toArgb(),
        secondary = scheme.tertiary.toArgb(),
        secondaryContainer = scheme.tertiaryContainer.toArgb(),
        onSecondaryContainer = scheme.onTertiaryContainer.toArgb(),
        textPrimary = scheme.onSurface.toArgb(),
        textSecondary = scheme.onSurfaceVariant.toArgb(),
        outline = scheme.surfaceContainerHighest.toArgb(),
        hairline = scheme.onSurface.copy(alpha = 0.08f).toArgb(),
        waveBase1 = extras.waveBase1.toArgb(),
        waveBase2 = extras.waveBase2.toArgb(),
        waveCrest = scheme.primary.copy(alpha = 0.45f).toArgb(),
        waveOver1 = extras.waveOverflow1.toArgb(),
        waveOver2 = extras.waveOverflow2.toArgb(),
        waveOverCrest = scheme.tertiary.copy(alpha = 0.6f).toArgb(),
        pillGlass = scheme.surfaceContainerLowest.copy(alpha = 0.66f).toArgb(),
    )
}
