package com.step.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Shapes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import com.step.domain.Accent
import com.step.domain.Appearance
import com.step.domain.MotionMode

val LocalStepColors = staticCompositionLocalOf { StepPalettes.extras(Accent.OLIVE, dark = false) }

val LocalWavy = staticCompositionLocalOf { true }

val StepShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(44.dp),
)

fun groupedShape(topStart: Boolean = false, topEnd: Boolean = false, bottomEnd: Boolean = false, bottomStart: Boolean = false): Shape {
    fun corner(outer: Boolean) = if (outer) 28.dp else 6.dp
    return RoundedCornerShape(corner(topStart), corner(topEnd), corner(bottomEnd), corner(bottomStart))
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun StepTheme(
    appearance: Appearance = Appearance(),
    systemDark: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val dark = appearance.theme.isDark(systemDark)
    val scheme = remember(appearance.accent, dark) { StepPalettes.scheme(appearance.accent, dark) }
    val extras = remember(appearance.accent, dark) { StepPalettes.extras(appearance.accent, dark) }
    val expressive = appearance.motion == MotionMode.EXPRESSIVE
    val motion = remember(expressive) { if (expressive) MotionScheme.expressive() else MotionScheme.standard() }
    CompositionLocalProvider(LocalStepColors provides extras, LocalWavy provides expressive) {
        MaterialExpressiveTheme(
            colorScheme = scheme,
            motionScheme = motion,
            shapes = StepShapes,
            typography = StepTypography,
            content = content,
        )
    }
}
