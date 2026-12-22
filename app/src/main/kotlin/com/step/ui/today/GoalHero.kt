package com.step.ui.today

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.step.domain.Formatters
import com.step.domain.GoalProgress
import com.step.ui.components.WavyRing
import com.step.ui.theme.LobedShape
import com.step.ui.theme.LocalStepColors
import com.step.ui.theme.LocalWavy
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private val CountEasing = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)
private val BurstEasing = CubicBezierEasing(0.2f, 0.8f, 0.3f, 1f)
private const val COUNT_UP_MILLIS = 1_500
private const val LIVE_MILLIS = 600
private const val BURST_MILLIS = 1_700
private const val BURST_BITS = 12
private const val UNKNOWN = -1

@Composable
fun GoalHero(steps: Int, goal: Int, loaded: Boolean, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val wavy = LocalWavy.current
    val shown = remember { Animatable(if (loaded) steps.toFloat() else 0f) }
    val burst = remember { Animatable(1f) }
    var known by remember { mutableIntStateOf(if (loaded) steps else UNKNOWN) }

    suspend fun celebrate() {
        if (!wavy) return
        burst.snapTo(0f)
        burst.animateTo(1f, tween(BURST_MILLIS, easing = LinearEasing))
    }

    LaunchedEffect(steps, goal, loaded) {
        if (!loaded) return@LaunchedEffect
        val before = known
        known = steps
        val crossed = before != UNKNOWN && !GoalProgress(before, goal).reached && GoalProgress(steps, goal).reached
        shown.animateTo(steps.toFloat(), tween(if (before == UNKNOWN) COUNT_UP_MILLIS else LIVE_MILLIS, easing = CountEasing))
        if (crossed) {
            haptics.performHapticFeedback(HapticFeedbackType.Confirm)
            scope.launch { celebrate() }
        }
    }

    fun replay() {
        scope.launch {
            shown.snapTo(0f)
            shown.animateTo(steps.toFloat(), tween(COUNT_UP_MILLIS, easing = CountEasing))
            if (GoalProgress(steps, goal).reached) celebrate()
        }
    }

    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val corner by animateDpAsState(if (pressed) 72.dp else 44.dp, MaterialTheme.motionScheme.defaultSpatialSpec(), label = "heroCorner")
    val description = "${Formatters.steps(steps)} of ${Formatters.steps(goal)} steps. ${GoalProgress(steps, goal).summary()}"
    Surface(
        onClick = ::replay,
        modifier = modifier.fillMaxWidth().height(344.dp).clearAndSetSemantics {
            contentDescription = description
            onClick("Replay") { replay(); true }
        },
        interactionSource = interaction,
        shape = RoundedCornerShape(corner),
        color = scheme.primaryContainer,
        contentColor = scheme.onPrimaryContainer,
    ) {
        Box(contentAlignment = Alignment.Center) {
            WavyRing({ if (goal > 0) shown.value / goal else 0f }, Modifier.size(316.dp))
            BurstLayer { burst.value }
            HeroCount({ shown.value.roundToInt() }, goal)
        }
    }
}

@Composable
private fun HeroCount(shown: () -> Int, goal: Int) {
    val scheme = MaterialTheme.colorScheme
    val progress = GoalProgress(shown(), goal)
    val count = Formatters.steps(progress.steps)
    // Sized in dp so a large system font cannot push the number through the ring.
    val fontSize = with(LocalDensity.current) {
        when {
            count.length <= 5 -> 64.dp
            count.length == 6 -> 58.dp
            count.length == 7 -> 52.dp
            else -> 42.dp
        }.toSp()
    }
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(count, style = MaterialTheme.typography.displayLarge.copy(fontSize = fontSize), maxLines = 1)
        Text("of ${Formatters.steps(goal)} steps", style = MaterialTheme.typography.bodyLarge)
        Surface(
            Modifier.padding(top = 10.dp),
            shape = CircleShape,
            color = if (progress.reached) scheme.tertiary else scheme.primary,
            contentColor = if (progress.reached) scheme.onTertiary else scheme.onPrimary,
        ) {
            Row(
                Modifier.height(36.dp).padding(horizontal = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (progress.reached) Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                Text(progress.summary(), style = MaterialTheme.typography.labelLarge, maxLines = 1)
            }
        }
    }
}

@Composable
private fun BurstLayer(progress: () -> Float) {
    val scheme = MaterialTheme.colorScheme
    val colors = listOf(scheme.primary, scheme.tertiary, LocalStepColors.current.accentMid)
    val shapes = remember { listOf(LobedShape.COOKIE, LobedShape.CLOVER, LobedShape.FLOWER, LobedShape.SUNNY) }
    val density = LocalDensity.current
    val bit = 34.dp
    val outlines = remember(density) {
        val side = with(density) { bit.toPx() }
        shapes.map { it.createOutline(Size(side, side), LayoutDirection.Ltr, density) as Outline.Generic }
    }
    Canvas(Modifier.fillMaxSize()) {
        val t = progress()
        if (t >= 1f) return@Canvas
        val eased = BurstEasing.transform(t)
        val alpha = minOf(1f, t / 0.25f, (1f - t) / 0.35f).coerceAtLeast(0f)
        val half = bit.toPx() / 2
        val pivot = Offset(half, half)
        val size = 0.2f + 0.8f * eased
        for (i in 0 until BURST_BITS) {
            val angle = (i * 2 * PI / BURST_BITS).toFloat()
            val reach = (138 + i % 3 * 32).dp.toPx() * eased
            withTransform({
                translate(center.x + cos(angle) * reach * 1.25f - half, center.y + sin(angle) * reach - half)
                rotate(if (i % 2 == 0) -200f * eased else 200f * eased, pivot)
                scale(size, size, pivot)
            }) {
                drawPath(outlines[i % outlines.size].path, colors[i % colors.size], alpha)
            }
        }
    }
}
