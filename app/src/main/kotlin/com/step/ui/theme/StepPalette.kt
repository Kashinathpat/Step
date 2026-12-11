package com.step.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import com.step.domain.Accent

data class StepExtraColors(
    val primarySoft: Color,
    val tertiarySoft: Color,
    val glass: Color,
    val waveBase1: Color,
    val waveBase2: Color,
    val waveOverflow1: Color,
    val waveOverflow2: Color,
)

private data class AccentSpec(
    val primary: Color,
    val onPrimary: Color,
    val primaryContainer: Color,
    val onPrimaryContainer: Color,
    val tertiary: Color? = null,
    val tertiaryContainer: Color? = null,
    val onTertiaryContainer: Color? = null,
    val waveBase1: Color,
    val waveBase2: Color,
    val waveOverflow1: Color? = null,
    val waveOverflow2: Color? = null,
)

private fun rgba(r: Int, g: Int, b: Int, a: Float) = Color(r / 255f, g / 255f, b / 255f, a)

object StepPalettes {
    private val LightBackground = Color(0xFFF6F5EE)
    private val LightCard = Color(0xFFFFFFFF)
    private val LightContainer = Color(0xFFECEBE0)
    private val LightContainerHigh = Color(0xFFE3E2D5)
    private val LightContainerHighest = Color(0xFFDAD9CA)
    private val LightOnSurface = Color(0xFF161813)
    private val LightOnSurfaceVariant = Color(0xFF5C6255)

    private val DarkBackground = Color(0xFF10120E)
    private val DarkCard = Color(0xFF191C16)
    private val DarkContainer = Color(0xFF22261E)
    private val DarkContainerHigh = Color(0xFF2B3026)
    private val DarkContainerHighest = Color(0xFF353B2E)
    private val DarkOnSurface = Color(0xFFF0F2E9)
    private val DarkOnSurfaceVariant = Color(0xFF9BA392)

    private val lightOverflow1 = rgba(0, 168, 168, 0.34f)
    private val lightOverflow2 = rgba(0, 128, 128, 0.24f)
    private val darkOverflow1 = rgba(82, 220, 217, 0.28f)
    private val darkOverflow2 = rgba(45, 212, 191, 0.20f)

    private fun light(accent: Accent) = when (accent) {
        Accent.SAGE -> AccentSpec(
            Color(0xFF286B43), Color(0xFFFFFFFF), Color(0xFFACEFC2), Color(0xFF00210E),
            waveBase1 = rgba(74, 184, 118, 0.30f), waveBase2 = rgba(40, 107, 67, 0.22f),
        )
        Accent.TEAL -> AccentSpec(
            Color(0xFF006878), Color(0xFFFFFFFF), Color(0xFFA4EEFF), Color(0xFF001F25),
            tertiary = Color(0xFF5B5799), tertiaryContainer = Color(0xFFE3DFFF), onTertiaryContainer = Color(0xFF171252),
            waveBase1 = rgba(20, 168, 192, 0.28f), waveBase2 = rgba(0, 104, 120, 0.22f),
            waveOverflow1 = rgba(124, 114, 218, 0.30f), waveOverflow2 = rgba(91, 87, 153, 0.22f),
        )
        Accent.TERRACOTTA -> AccentSpec(
            Color(0xFFA6411C), Color(0xFFFFFFFF), Color(0xFFFFDBD0), Color(0xFF3A0B00),
            waveBase1 = rgba(235, 118, 72, 0.30f), waveBase2 = rgba(166, 65, 28, 0.22f),
        )
        else -> AccentSpec(
            Color(0xFF4A6800), Color(0xFFFFFFFF), Color(0xFFCBEB7B), Color(0xFF141F00),
            waveBase1 = rgba(154, 205, 50, 0.34f), waveBase2 = rgba(74, 104, 0, 0.24f),
        )
    }

    private fun dark(accent: Accent) = when (accent) {
        Accent.SAGE -> AccentSpec(
            Color(0xFF8DD7A6), Color(0xFF00391B), Color(0xFF06522C), Color(0xFFACEFC2),
            waveBase1 = rgba(141, 215, 166, 0.22f), waveBase2 = rgba(56, 152, 95, 0.24f),
        )
        Accent.TEAL -> AccentSpec(
            Color(0xFF5CD5EB), Color(0xFF00363F), Color(0xFF004E5B), Color(0xFFA4EEFF),
            tertiary = Color(0xFFC4C0FF), tertiaryContainer = Color(0xFF433F7F), onTertiaryContainer = Color(0xFFE3DFFF),
            waveBase1 = rgba(92, 213, 235, 0.22f), waveBase2 = rgba(0, 134, 156, 0.24f),
            waveOverflow1 = rgba(196, 192, 255, 0.26f), waveOverflow2 = rgba(130, 124, 214, 0.22f),
        )
        Accent.TERRACOTTA -> AccentSpec(
            Color(0xFFFFB59C), Color(0xFF5D1900), Color(0xFF852C09), Color(0xFFFFDBD0),
            waveBase1 = rgba(255, 181, 156, 0.22f), waveBase2 = rgba(194, 82, 42, 0.24f),
        )
        else -> AccentSpec(
            Color(0xFFB5DF52), Color(0xFF253600), Color(0xFF374E00), Color(0xFFD1F280),
            waveBase1 = rgba(181, 223, 82, 0.22f), waveBase2 = rgba(130, 178, 30, 0.26f),
        )
    }

    fun scheme(accent: Accent, dark: Boolean): ColorScheme {
        val a = if (dark) dark(accent) else light(accent)
        return if (dark) {
            darkColorScheme(
                primary = a.primary, onPrimary = a.onPrimary,
                primaryContainer = a.primaryContainer, onPrimaryContainer = a.onPrimaryContainer,
                secondary = Color(0xFFC0CBAC), onSecondary = Color(0xFF2A3320),
                secondaryContainer = Color(0xFF414A33), onSecondaryContainer = Color(0xFFDCE7C7),
                tertiary = a.tertiary ?: Color(0xFF52DCD9), onTertiary = Color(0xFF003737),
                tertiaryContainer = a.tertiaryContainer ?: Color(0xFF004F4F),
                onTertiaryContainer = a.onTertiaryContainer ?: Color(0xFFA4F0EE),
                error = Color(0xFFFFB4AB), onError = Color(0xFF690005),
                errorContainer = Color(0xFF93000A), onErrorContainer = Color(0xFFFFDAD6),
                background = DarkBackground, onBackground = DarkOnSurface,
                surface = DarkBackground, onSurface = DarkOnSurface,
                surfaceVariant = DarkContainer, onSurfaceVariant = DarkOnSurfaceVariant,
                surfaceTint = a.primary,
                inverseSurface = DarkOnSurface, inverseOnSurface = DarkBackground, inversePrimary = a.primaryContainer,
                outline = DarkOnSurface.copy(alpha = 0.18f), outlineVariant = DarkOnSurface.copy(alpha = 0.09f),
                surfaceBright = DarkContainerHigh, surfaceDim = DarkBackground,
                surfaceContainerLowest = DarkCard, surfaceContainerLow = DarkCard,
                surfaceContainer = DarkContainer, surfaceContainerHigh = DarkContainerHigh,
                surfaceContainerHighest = DarkContainerHighest,
            )
        } else {
            lightColorScheme(
                primary = a.primary, onPrimary = a.onPrimary,
                primaryContainer = a.primaryContainer, onPrimaryContainer = a.onPrimaryContainer,
                secondary = Color(0xFF586249), onSecondary = Color(0xFFFFFFFF),
                secondaryContainer = Color(0xFFDCE7C7), onSecondaryContainer = Color(0xFF161E0B),
                tertiary = a.tertiary ?: Color(0xFF006A6A), onTertiary = Color(0xFFFFFFFF),
                tertiaryContainer = a.tertiaryContainer ?: Color(0xFFA4F0EE),
                onTertiaryContainer = a.onTertiaryContainer ?: Color(0xFF002020),
                error = Color(0xFFBA1A1A), onError = Color(0xFFFFFFFF),
                errorContainer = Color(0xFFFFDAD6), onErrorContainer = Color(0xFF410002),
                background = LightBackground, onBackground = LightOnSurface,
                surface = LightBackground, onSurface = LightOnSurface,
                surfaceVariant = LightContainer, onSurfaceVariant = LightOnSurfaceVariant,
                surfaceTint = a.primary,
                inverseSurface = LightOnSurface, inverseOnSurface = LightBackground, inversePrimary = a.primaryContainer,
                outline = LightOnSurface.copy(alpha = 0.18f), outlineVariant = LightOnSurface.copy(alpha = 0.10f),
                surfaceBright = LightCard, surfaceDim = LightContainerHigh,
                surfaceContainerLowest = LightCard, surfaceContainerLow = LightCard,
                surfaceContainer = LightContainer, surfaceContainerHigh = LightContainerHigh,
                surfaceContainerHighest = LightContainerHighest,
            )
        }
    }

    fun extras(accent: Accent, dark: Boolean): StepExtraColors {
        val a = if (dark) dark(accent) else light(accent)
        val scheme = scheme(accent, dark)
        return StepExtraColors(
            primarySoft = a.primary.copy(alpha = if (dark) 0.14f else 0.12f),
            tertiarySoft = scheme.tertiary.copy(alpha = if (dark) 0.15f else 0.13f),
            glass = scheme.surfaceContainerLowest.copy(alpha = 0.86f),
            waveBase1 = a.waveBase1,
            waveBase2 = a.waveBase2,
            waveOverflow1 = a.waveOverflow1 ?: if (dark) darkOverflow1 else lightOverflow1,
            waveOverflow2 = a.waveOverflow2 ?: if (dark) darkOverflow2 else lightOverflow2,
        )
    }

    fun extrasFrom(scheme: ColorScheme, dark: Boolean): StepExtraColors = StepExtraColors(
        primarySoft = scheme.primary.copy(alpha = if (dark) 0.14f else 0.12f),
        tertiarySoft = scheme.tertiary.copy(alpha = if (dark) 0.15f else 0.13f),
        glass = scheme.surfaceContainerLowest.copy(alpha = 0.86f),
        waveBase1 = scheme.primary.copy(alpha = if (dark) 0.22f else 0.32f),
        waveBase2 = scheme.primary.copy(alpha = if (dark) 0.26f else 0.22f),
        waveOverflow1 = scheme.tertiary.copy(alpha = if (dark) 0.28f else 0.32f),
        waveOverflow2 = scheme.tertiary.copy(alpha = if (dark) 0.20f else 0.22f),
    )
}

val ColorScheme.card: Color get() = surfaceContainerLowest
