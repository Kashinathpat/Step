package com.step.ui.today

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import com.step.domain.Formatters
import com.step.domain.GoalProgress
import com.step.ui.components.AnimatedCount
import com.step.ui.theme.LocalStepColors
import com.step.ui.theme.card
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlin.random.Random

private const val WAVE_SPEED = 1.92f
private const val BUBBLE_COUNT = 14

private class Bubble(val x: Float, val y: Float, val radius: Float, val speed: Float)

@Composable
fun LiquidHero(
    steps: Int,
    goal: Int,
    date: LocalDate,
    hintVisible: Boolean,
    onToggleHint: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val progress = GoalProgress(steps, goal)
    val scheme = MaterialTheme.colorScheme
    val colors = LocalStepColors.current
    val motion = MaterialTheme.motionScheme
    val haptics = LocalHapticFeedback.current
    val locale = LocalConfiguration.current.locales[0]

    val base by animateFloatAsState(progress.baseLevel, motion.slowSpatialSpec(), label = "base")
    val overflow by animateFloatAsState(progress.overflowLevel, motion.defaultSpatialSpec(), label = "overflow")

    val slosh = remember { Animatable(0f) }
    var previousSteps by remember { mutableIntStateOf(steps) }
    LaunchedEffect(steps) {
        val delta = steps - previousSteps
        previousSteps = steps
        if (delta > 0) {
            slosh.snapTo(LiquidMath.sloshAmplitude(slosh.value, delta))
            slosh.animateTo(0f, spring(dampingRatio = 0.3f, stiffness = 90f))
        }
    }

    var phase by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        var last = 0L
        while (true) {
            androidx.compose.animation.core.withInfiniteAnimationFrameNanos { now ->
                if (last != 0L) phase += (now - last) / 1e9f * WAVE_SPEED
                last = now
            }
        }
    }

    val confetti = remember { Confetti() }
    val burst = remember { Animatable(1f) }
    var wasReached by remember { mutableStateOf(progress.reached) }
    LaunchedEffect(progress.reached) {
        if (progress.reached && !wasReached) {
            haptics.performHapticFeedback(HapticFeedbackType.Confirm)
            burst.snapTo(0f)
            burst.animateTo(1f, tween(Confetti.DURATION_MILLIS, easing = LinearEasing))
        }
        wasReached = progress.reached
    }

    val bubbles = remember {
        val random = Random(3)
        List(BUBBLE_COUNT) { Bubble(random.nextFloat(), random.nextFloat(), 2f + random.nextFloat() * 3.5f, 0.012f + random.nextFloat() * 0.018f) }
    }

    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val radius by animateDpAsState(if (pressed) 24.dp else 32.dp, motion.fastSpatialSpec(), label = "radius")
    val scale by animateFloatAsState(if (pressed) 0.98f else 1f, motion.fastSpatialSpec(), label = "scale")

    Surface(
        onClick = {
            haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
            onToggleHint()
        },
        interactionSource = interaction,
        modifier = modifier.fillMaxWidth().height(248.dp).graphicsLayer { scaleX = scale; scaleY = scale },
        shape = RoundedCornerShape(radius),
        color = scheme.card,
        border = BorderStroke(1.dp, scheme.outlineVariant),
    ) {
        Box(Modifier.fillMaxSize().clipToBounds()) {
            Canvas(Modifier.fillMaxSize()) {
                val s = size.width / LiquidMath.DESIGN_WIDTH
                val h = size.height / s
                scale(s, pivot = Offset.Zero) {
                    drawWave(base.coerceIn(0f, 1.04f), 11f, 0.011f, phase * 0.85f, slosh.value, h, colors.waveBase1)
                    drawWave(base.coerceIn(0f, 1.04f) * 0.96f, 8f, 0.015f, -phase * 1.15f, slosh.value, h, colors.waveBase2)
                    if (overflow > 0.01f || progress.ratio > 1.0) {
                        val level = overflow.coerceIn(0f, 1.04f)
                        drawWave(level, 10f, 0.013f, -phase * 1.05f, slosh.value, h, colors.waveOverflow1)
                        drawWave(level * 0.94f, 7f, 0.017f, phase * 1.35f, slosh.value, h, colors.waveOverflow2)
                        bubbles.forEach { b ->
                            val y = ((b.y - phase * b.speed) % 1f + 1f) % 1f
                            if (y > 1f - level) {
                                drawCircle(scheme.tertiary, b.radius, Offset(b.x * LiquidMath.DESIGN_WIDTH, y * h), alpha = 0.22f)
                            }
                        }
                    }
                    if (burst.value < 1f) {
                        val origin = Offset(LiquidMath.DESIGN_WIDTH * 0.5f, h * 0.42f)
                        confetti.particles.forEachIndexed { i, p ->
                            drawCircle(
                                if (i % 2 == 0) scheme.primary else scheme.tertiary,
                                confetti.radius(p, burst.value),
                                confetti.position(p, burst.value, origin),
                                alpha = confetti.life(burst.value),
                            )
                        }
                    }
                }
            }
            Column(
                Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Chip(date.format(DateTimeFormatter.ofPattern("EEEE, MMM d", locale)), scheme.onSurfaceVariant, colors.glass)
                    if (progress.reached) {
                        Chip(progress.badge(), scheme.onTertiary, scheme.tertiary, bold = true)
                    } else {
                        Chip(progress.badge(), scheme.onSurface, colors.glass, bold = true)
                    }
                }
                Column {
                    AnimatedCount(Formatters.steps(steps), MaterialTheme.typography.displayLarge)
                    Text(
                        "of ${Formatters.steps(goal)} daily steps",
                        style = MaterialTheme.typography.labelLarge,
                        color = scheme.onSurfaceVariant,
                    )
                }
                Row(Modifier.fillMaxWidth().height(30.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    AnimatedVisibility(progress.reached, enter = fadeIn() + scaleIn(), exit = fadeOut() + scaleOut()) {
                        Surface(shape = CircleShape, color = scheme.tertiaryContainer, contentColor = scheme.onTertiaryContainer) {
                            Row(
                                Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(14.dp))
                                Text(progress.overGoalText(), style = MaterialTheme.typography.labelMedium, fontWeight = androidx.compose.ui.text.font.FontWeight.ExtraBold)
                            }
                        }
                    }
                    Box(Modifier.weight(1f))
                    AnimatedVisibility(hintVisible, enter = fadeIn() + scaleIn(initialScale = 0.9f), exit = fadeOut()) {
                        Chip(progress.hint(), scheme.onSurface, colors.glass, bold = true)
                    }
                }
            }
        }
    }
}

private fun DrawScope.drawWave(level: Float, amplitude: Float, frequency: Float, phase: Float, slosh: Float, height: Float, color: Color) {
    val baseline = LiquidMath.waveBaseline(level, height)
    val path = Path().apply {
        moveTo(0f, height)
        var x = 0f
        while (x < LiquidMath.DESIGN_WIDTH) {
            lineTo(x, LiquidMath.waveY(x, baseline, amplitude, frequency, phase, slosh))
            x += 14f
        }
        lineTo(LiquidMath.DESIGN_WIDTH, LiquidMath.waveY(LiquidMath.DESIGN_WIDTH, baseline, amplitude, frequency, phase, slosh))
        lineTo(LiquidMath.DESIGN_WIDTH, height)
        close()
    }
    drawPath(path, color)
}

@Composable
private fun Chip(text: String, content: Color, container: Color, bold: Boolean = false) {
    Surface(
        shape = CircleShape,
        color = container,
        contentColor = content,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Text(
            text,
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (bold) androidx.compose.ui.text.font.FontWeight.ExtraBold else null,
        )
    }
}
