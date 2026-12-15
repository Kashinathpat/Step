package com.step.widget

import android.content.Context
import android.content.res.Configuration
import android.os.Build
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.step.domain.Accent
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
        resolve(context, appearance.copy(theme = ThemeMode.SYSTEM), isSystemNight(context))

    fun isSystemNight(context: Context): Boolean =
        context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES

    fun resolve(context: Context, appearance: Appearance, systemNight: Boolean): WidgetPalette {
        val dark = appearance.theme.isDark(systemNight)
        return when (appearance.accent) {
            Accent.OLIVE -> if (dark) OLIVE_DARK else OLIVE_LIGHT
            Accent.SAGE -> if (dark) SAGE_DARK else SAGE_LIGHT
            Accent.TEAL -> if (dark) TEAL_DARK else TEAL_LIGHT
            Accent.TERRACOTTA -> fromScheme(StepPalettes.scheme(Accent.TERRACOTTA, dark), StepPalettes.extras(Accent.TERRACOTTA, dark))
            Accent.WALLPAPER ->
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    val scheme = if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
                    fromScheme(scheme, StepPalettes.extrasFrom(scheme, dark))
                } else {
                    if (dark) OLIVE_DARK else OLIVE_LIGHT
                }
        }
    }

    fun fromScheme(scheme: ColorScheme, extras: StepExtraColors): WidgetPalette = WidgetPalette(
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

    private fun hex(value: Long) = Color(value or 0xFF000000).toArgb()

    private fun rgba(r: Int, g: Int, b: Int, a: Float) = Color(r / 255f, g / 255f, b / 255f, a).toArgb()

    private val OLIVE_DARK = WidgetPalette(
        hex(0x151811), hex(0x1E2218), hex(0xC3E86C), hex(0x374C06), hex(0xD8F786),
        hex(0x8BD4CC), hex(0x164642), hex(0xC4F2EC), hex(0xF1F3EA), hex(0xA3AB98), hex(0x2C3125),
        rgba(255, 255, 255, 0.06f),
        rgba(195, 232, 108, 0.22f), rgba(134, 178, 34, 0.24f), rgba(216, 247, 134, 0.45f),
        rgba(139, 212, 204, 0.30f), rgba(65, 175, 166, 0.24f), rgba(196, 242, 236, 0.65f),
        rgba(21, 24, 17, 0.62f),
    )
    private val OLIVE_LIGHT = WidgetPalette(
        hex(0xF3F4EA), hex(0xE8EAE0), hex(0x4A6708), hex(0xD4F37B), hex(0x162100),
        hex(0x1F6863), hex(0xBCECE7), hex(0x00201E), hex(0x181C13), hex(0x585F50), hex(0xD4D8CA),
        rgba(24, 28, 19, 0.08f),
        rgba(160, 208, 52, 0.28f), rgba(74, 103, 8, 0.16f), rgba(74, 103, 8, 0.38f),
        rgba(31, 168, 158, 0.28f), rgba(31, 104, 99, 0.20f), rgba(31, 104, 99, 0.55f),
        rgba(243, 244, 234, 0.72f),
    )
    private val SAGE_DARK = WidgetPalette(
        hex(0x121814), hex(0x1B231D), hex(0x8DE2A8), hex(0x134427), hex(0xB8F1C9),
        hex(0x8ECFE8), hex(0x133F4F), hex(0xC4ECFA), hex(0xEEF4F0), hex(0x98A89E), hex(0x27322A),
        rgba(255, 255, 255, 0.06f),
        rgba(141, 226, 168, 0.22f), rgba(46, 158, 92, 0.24f), rgba(184, 241, 201, 0.48f),
        rgba(142, 207, 232, 0.30f), rgba(62, 160, 198, 0.24f), rgba(196, 236, 250, 0.65f),
        rgba(18, 24, 20, 0.64f),
    )
    private val SAGE_LIGHT = WidgetPalette(
        hex(0xEFF5F0), hex(0xE2ECE4), hex(0x1E6B3A), hex(0xB8F1C9), hex(0x00210E),
        hex(0x1B6680), hex(0xBCE8FA), hex(0x001F2A), hex(0x131D16), hex(0x516156), hex(0xCDD9D0),
        rgba(19, 29, 22, 0.08f),
        rgba(72, 186, 114, 0.26f), rgba(30, 107, 58, 0.16f), rgba(30, 107, 58, 0.40f),
        rgba(48, 158, 198, 0.28f), rgba(27, 102, 128, 0.20f), rgba(27, 102, 128, 0.55f),
        rgba(239, 245, 240, 0.72f),
    )
    private val TEAL_DARK = WidgetPalette(
        hex(0x111718), hex(0x192224), hex(0x7BE0D6), hex(0x0B4A45), hex(0xADEFE8),
        hex(0xB5E87D), hex(0x2E4710), hex(0xD5F7AE), hex(0xEEF5F5), hex(0x96A8A8), hex(0x253234),
        rgba(255, 255, 255, 0.06f),
        rgba(123, 224, 214, 0.22f), rgba(24, 150, 140, 0.24f), rgba(173, 239, 232, 0.48f),
        rgba(181, 232, 125, 0.28f), rgba(118, 178, 52, 0.22f), rgba(213, 247, 174, 0.62f),
        rgba(17, 23, 24, 0.64f),
    )
    private val TEAL_LIGHT = WidgetPalette(
        hex(0xEDF5F5), hex(0xE0ECEC), hex(0x0F6B64), hex(0xADEFE8), hex(0x00201E),
        hex(0x466816), hex(0xCBEF95), hex(0x111F00), hex(0x111B1B), hex(0x4E6060), hex(0xCBD9D9),
        rgba(17, 27, 27, 0.08f),
        rgba(42, 178, 168, 0.26f), rgba(15, 107, 100, 0.16f), rgba(15, 107, 100, 0.40f),
        rgba(130, 192, 54, 0.26f), rgba(70, 104, 22, 0.18f), rgba(70, 104, 22, 0.55f),
        rgba(237, 245, 245, 0.72f),
    )
}
