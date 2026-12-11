package com.step.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

private val LightColors = lightColorScheme(
    primary = Color(0xFF4A6700),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFC6F17A),
    onPrimaryContainer = Color(0xFF131F00),
    secondary = Color(0xFF586249),
    secondaryContainer = Color(0xFFDCE7C8),
    onSecondaryContainer = Color(0xFF151E0B),
    tertiary = Color(0xFF386663),
    tertiaryContainer = Color(0xFFBBECE8),
    onTertiaryContainer = Color(0xFF00201E),
    background = Color(0xFFF9FAEF),
    surface = Color(0xFFF9FAEF),
    surfaceContainer = Color(0xFFEEEFE3),
    surfaceContainerHigh = Color(0xFFE8E9DE),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFABD461),
    onPrimary = Color(0xFF243600),
    primaryContainer = Color(0xFF364E00),
    onPrimaryContainer = Color(0xFFC6F17A),
    secondary = Color(0xFFC0CBAD),
    secondaryContainer = Color(0xFF404A33),
    onSecondaryContainer = Color(0xFFDCE7C8),
    tertiary = Color(0xFFA0D0CC),
    tertiaryContainer = Color(0xFF1F4E4B),
    onTertiaryContainer = Color(0xFFBBECE8),
    background = Color(0xFF12140E),
    surface = Color(0xFF12140E),
    surfaceContainer = Color(0xFF1E201A),
    surfaceContainerHigh = Color(0xFF282B24),
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun StepTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit,
) {
    val colors = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColors
        else -> LightColors
    }
    MaterialExpressiveTheme(
        colorScheme = colors,
        motionScheme = MotionScheme.expressive(),
        content = content,
    )
}
