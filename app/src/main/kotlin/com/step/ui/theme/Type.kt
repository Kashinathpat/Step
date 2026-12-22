package com.step.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.step.R

private val Weights = listOf(400, 500, 600, 650, 700, 750, 800, 850)

@OptIn(ExperimentalTextApi::class)
private fun robotoFlex(opticalSize: Float) = FontFamily(
    Weights.map { weight ->
        Font(
            R.font.roboto_flex,
            FontWeight(weight),
            variationSettings = FontVariation.Settings(FontVariation.weight(weight), FontVariation.Setting("opsz", opticalSize)),
        )
    }
)

private val TextFamily = robotoFlex(15f)
private val TitleFamily = robotoFlex(26f)
private val DisplayFamily = robotoFlex(60f)

private fun style(family: FontFamily, size: Int, line: Int, weight: Int, spacing: Float = 0f) =
    TextStyle(fontFamily = family, fontSize = size.sp, lineHeight = line.sp, fontWeight = FontWeight(weight), letterSpacing = spacing.sp)

val StepTypography = Typography(
    displayLarge = style(DisplayFamily, 64, 66, 800, -0.5f),
    displayMedium = style(DisplayFamily, 44, 50, 800, -0.6f),
    displaySmall = style(DisplayFamily, 36, 42, 750, -0.4f),
    headlineLarge = style(TitleFamily, 32, 38, 800),
    headlineMedium = style(TitleFamily, 26, 32, 750),
    headlineSmall = style(TitleFamily, 24, 30, 700),
    titleLarge = style(TitleFamily, 19, 26, 700),
    titleMedium = style(TextFamily, 17, 24, 700),
    titleSmall = style(TextFamily, 15, 20, 650),
    bodyLarge = style(TextFamily, 16, 24, 400),
    bodyMedium = style(TextFamily, 15, 21, 400),
    bodySmall = style(TextFamily, 14, 20, 400),
    labelLarge = style(TextFamily, 15, 20, 650),
    labelMedium = style(TextFamily, 14, 18, 500),
    labelSmall = style(TextFamily, 13, 17, 500),
)
