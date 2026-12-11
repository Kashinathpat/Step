package com.step.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.step.domain.Accent
import com.step.domain.Appearance
import com.step.domain.MotionMode

val LocalStepColors = staticCompositionLocalOf { StepPalettes.extras(Accent.OLIVE, dark = false) }

val StepShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(26.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

val StepTypography: Typography = Typography().let { base ->
    base.copy(
        displayLarge = base.displayLarge.copy(fontSize = 58.sp, lineHeight = 60.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-2).sp),
        displaySmall = base.displaySmall.copy(fontSize = 28.sp, lineHeight = 31.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.7).sp),
        headlineMedium = base.headlineMedium.copy(fontSize = 22.sp, lineHeight = 26.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.4).sp),
        headlineSmall = base.headlineSmall.copy(fontSize = 19.sp, lineHeight = 24.sp, fontWeight = FontWeight.ExtraBold),
        titleLarge = base.titleLarge.copy(fontSize = 20.sp, lineHeight = 26.sp, fontWeight = FontWeight.Bold),
        titleMedium = base.titleMedium.copy(fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.Bold),
        titleSmall = base.titleSmall.copy(fontWeight = FontWeight.Bold),
        labelLarge = base.labelLarge.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
        labelMedium = base.labelMedium.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
        labelSmall = base.labelSmall.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
    )
}

fun wallpaperColorsAvailable(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun StepTheme(
    appearance: Appearance = Appearance(),
    systemDark: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val dark = appearance.theme.isDark(systemDark)
    val wallpaper = appearance.accent == Accent.WALLPAPER && wallpaperColorsAvailable()
    val context = LocalContext.current
    val scheme = remember(appearance.accent, dark, wallpaper) {
        if (wallpaper) {
            if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        } else {
            StepPalettes.scheme(appearance.accent, dark)
        }
    }
    val extras = remember(appearance.accent, dark, wallpaper, scheme) {
        if (wallpaper) StepPalettes.extrasFrom(scheme, dark) else StepPalettes.extras(appearance.accent, dark)
    }
    val motion = when (appearance.motion) {
        MotionMode.EXPRESSIVE -> MotionScheme.expressive()
        MotionMode.STANDARD -> MotionScheme.standard()
    }
    CompositionLocalProvider(LocalStepColors provides extras) {
        MaterialExpressiveTheme(
            colorScheme = scheme,
            motionScheme = motion,
            shapes = StepShapes,
            typography = StepTypography,
            content = content,
        )
    }
}
