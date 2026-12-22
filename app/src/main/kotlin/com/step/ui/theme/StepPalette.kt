package com.step.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import com.step.domain.Accent

data class StepExtraColors(
    val accentMid: Color,
    val primarySoft: Color,
    val glass: Color,
    val waveBase1: Color,
    val waveBase2: Color,
    val waveOverflow1: Color,
    val waveOverflow2: Color,
)

private class Tokens(
    val background: Long,
    val containerLow: Long,
    val container: Long,
    val containerHigh: Long,
    val containerHighest: Long,
    val primary: Long,
    val onPrimary: Long,
    val primaryContainer: Long,
    val onPrimaryContainer: Long,
    val secondaryContainer: Long,
    val onSecondaryContainer: Long,
    val tertiary: Long,
    val onTertiary: Long,
    val tertiaryContainer: Long,
    val onTertiaryContainer: Long,
    val onSurface: Long,
    val onSurfaceVariant: Long,
    val outline: Long,
    val outlineVariant: Long,
    val error: Long,
    val onError: Long,
    val errorContainer: Long,
    val onErrorContainer: Long,
    val inverseSurface: Long,
    val inverseOnSurface: Long,
    val inversePrimary: Long,
    val accentMid: Long,
)

object StepPalettes {
    fun scheme(accent: Accent, dark: Boolean): ColorScheme {
        val t = tokens(accent, dark)
        val base = if (dark) darkColorScheme() else lightColorScheme()
        return base.copy(
            primary = Color(t.primary), onPrimary = Color(t.onPrimary),
            primaryContainer = Color(t.primaryContainer), onPrimaryContainer = Color(t.onPrimaryContainer),
            secondary = Color(t.onSurfaceVariant), onSecondary = Color(t.background),
            secondaryContainer = Color(t.secondaryContainer), onSecondaryContainer = Color(t.onSecondaryContainer),
            tertiary = Color(t.tertiary), onTertiary = Color(t.onTertiary),
            tertiaryContainer = Color(t.tertiaryContainer), onTertiaryContainer = Color(t.onTertiaryContainer),
            error = Color(t.error), onError = Color(t.onError),
            errorContainer = Color(t.errorContainer), onErrorContainer = Color(t.onErrorContainer),
            background = Color(t.background), onBackground = Color(t.onSurface),
            surface = Color(t.background), onSurface = Color(t.onSurface),
            surfaceVariant = Color(t.containerHigh), onSurfaceVariant = Color(t.onSurfaceVariant),
            surfaceTint = Color(t.primary),
            inverseSurface = Color(t.inverseSurface), inverseOnSurface = Color(t.inverseOnSurface),
            inversePrimary = Color(t.inversePrimary),
            outline = Color(t.outline), outlineVariant = Color(t.outlineVariant),
            surfaceBright = Color(if (dark) t.containerHighest else t.background),
            surfaceDim = Color(if (dark) t.background else t.containerHighest),
            surfaceContainerLowest = Color(t.background), surfaceContainerLow = Color(t.containerLow),
            surfaceContainer = Color(t.container), surfaceContainerHigh = Color(t.containerHigh),
            surfaceContainerHighest = Color(t.containerHighest),
        )
    }

    fun extras(accent: Accent, dark: Boolean): StepExtraColors {
        val t = tokens(accent, dark)
        val primary = Color(t.primary)
        val tertiary = Color(t.tertiary)
        return StepExtraColors(
            accentMid = Color(t.accentMid),
            primarySoft = primary.copy(alpha = if (dark) 0.14f else 0.12f),
            glass = Color(t.background).copy(alpha = 0.86f),
            waveBase1 = primary.copy(alpha = if (dark) 0.22f else 0.32f),
            waveBase2 = primary.copy(alpha = if (dark) 0.26f else 0.22f),
            waveOverflow1 = tertiary.copy(alpha = if (dark) 0.28f else 0.32f),
            waveOverflow2 = tertiary.copy(alpha = if (dark) 0.20f else 0.22f),
        )
    }

    private fun tokens(accent: Accent, dark: Boolean): Tokens = when (accent) {
        Accent.OLIVE -> if (dark) OliveDark else OliveLight
        Accent.FOREST -> if (dark) ForestDark else ForestLight
        Accent.OCEAN -> if (dark) OceanDark else OceanLight
        Accent.CLAY -> if (dark) ClayDark else ClayLight
    }

    private val OliveLight = Tokens(
        0xFFF7FDF0, 0xFFF2F7EB, 0xFFECF1E5, 0xFFE2E7DB, 0xFFD7DCD0, 0xFF476200, 0xFFFFFFFF,
        0xFFC3F26C, 0xFF162400, 0xFFDAE7C7, 0xFF192309, 0xFF19636A, 0xFFFFFFFF, 0xFFA8EEF6,
        0xFF002429, 0xFF191D14, 0xFF484D40, 0xFF6E7466, 0xFFC2C9BA, 0xFFB12C28, 0xFFFFFFFF,
        0xFFFFDAD5, 0xFF4C0000, 0xFF2A2D24, 0xFFEDF3E6, 0xFFADDB54, 0xFF8DB92B,
    )

    private val OliveDark = Tokens(
        0xFF11140C, 0xFF191D14, 0xFF1F231A, 0xFF2A2D24, 0xFF373B31, 0xFFADDB54, 0xFF213100,
        0xFF374E00, 0xFFC8F872, 0xFF404A30, 0xFFDAE7C7, 0xFF92D7DF, 0xFF003237, 0xFF014F56,
        0xFFAEF4FC, 0xFFE2E7DB, 0xFFC2C9BA, 0xFF8D9384, 0xFF484D40, 0xFFFDB5AB, 0xFF6A0003,
        0xFF93000C, 0xFFFFDAD5, 0xFFDFE4D8, 0xFF252920, 0xFF476200, 0xFF577700,
    )

    private val ForestLight = Tokens(
        0xFFF2FEF5, 0xFFECF8EF, 0xFFE7F2E9, 0xFFDDE8DF, 0xFFD2DDD4, 0xFF026833, 0xFFFFFFFF,
        0xFF8AF9AB, 0xFF00260B, 0xFFCCEAD2, 0xFF0B2413, 0xFF206173, 0xFFFFFFFF, 0xFFB3EBFE,
        0xFF00242F, 0xFF151D17, 0xFF424E45, 0xFF68756B, 0xFFBCCABF, 0xFFB12C28, 0xFFFFFFFF,
        0xFFFFDAD5, 0xFF4C0000, 0xFF252E27, 0xFFE8F4EB, 0xFF72E295, 0xFF4FC076,
    )

    private val ForestDark = Tokens(
        0xFF0D150F, 0xFF151D17, 0xFF1B241D, 0xFF252E27, 0xFF323B34, 0xFF72E295, 0xFF003415,
        0xFF005226, 0xFF93FFB2, 0xFF334C39, 0xFFCCEAD2, 0xFF96D6EA, 0xFF00313D, 0xFF034E5F,
        0xFFC3EFFE, 0xFFDDE8DF, 0xFFBCCABF, 0xFF879489, 0xFF424E45, 0xFFFDB5AB, 0xFF6A0003,
        0xFF93000C, 0xFFFFDAD5, 0xFFDAE5DC, 0xFF212A23, 0xFF026833, 0xFF007E3E,
    )

    private val OceanLight = Tokens(
        0xFFF7FBFD, 0xFFEAF7FE, 0xFFE4F1F8, 0xFFDAE7EE, 0xFFCFDCE3, 0xFF00617F, 0xFFFFFFFF,
        0xFFBDE9FE, 0xFF002333, 0xFFC3E8F9, 0xFF012330, 0xFF735500, 0xFFFFFFFF, 0xFFFFDF9B,
        0xFF2D1D00, 0xFF131D22, 0xFF3F4E54, 0xFF65747C, 0xFFB8C9D1, 0xFFB12C28, 0xFFFFFFFF,
        0xFFFFDAD5, 0xFF4C0000, 0xFF232E33, 0xFFE5F3F9, 0xFF7DD7FE, 0xFF32B8E9,
    )

    private val OceanDark = Tokens(
        0xFF0B1519, 0xFF131D22, 0xFF192328, 0xFF232E33, 0xFF303B40, 0xFF7DD7FE, 0xFF003042,
        0xFF004D66, 0xFFCBEDFE, 0xFF2A4B59, 0xFFC3E8F9, 0xFFEAC87F, 0xFF3B2900, 0xFF5C4300,
        0xFFFFE5B2, 0xFFDAE7EE, 0xFFB8C9D1, 0xFF83939B, 0xFF3F4E54, 0xFFFDB5AB, 0xFF6A0003,
        0xFF93000C, 0xFFFFDAD5, 0xFFD7E5EB, 0xFF1F292E, 0xFF00617F, 0xFF047699,
    )

    private val ClayLight = Tokens(
        0xFFFEFAF8, 0xFFFEF3EE, 0xFFFAEDE7, 0xFFF0E3DD, 0xFFE5D7D1, 0xFF9A3C00, 0xFFFFFFFF,
        0xFFFEDBCC, 0xFF400F00, 0xFFFFDBCC, 0xFF32190D, 0xFF615B12, 0xFFFFFFFF, 0xFFEAE69F,
        0xFF242000, 0xFF231915, 0xFF574842, 0xFF7E6F68, 0xFFD4C3BC, 0xFFB12C28, 0xFFFFFFFF,
        0xFFFFDAD5, 0xFF4C0000, 0xFF342A26, 0xFFFCEEE8, 0xFFFEBEA1, 0xFFFD8D58,
    )

    private val ClayDark = Tokens(
        0xFF1A110D, 0xFF231915, 0xFF29201B, 0xFF342A26, 0xFF413732, 0xFFFEBEA1, 0xFF531900,
        0xFF7C2E00, 0xFFFFE2D6, 0xFF5D4033, 0xFFFFDBCC, 0xFFD3CF89, 0xFF312D00, 0xFF4D4800,
        0xFFF0EBA5, 0xFFF0E3DD, 0xFFD4C3BC, 0xFF9E8D86, 0xFF574842, 0xFFFDB5AB, 0xFF6A0003,
        0xFF93000C, 0xFFFFDAD5, 0xFFEDE0DA, 0xFF302621, 0xFF9A3C00, 0xFFBA4A00,
    )
}

val ColorScheme.card: Color get() = surfaceContainer
