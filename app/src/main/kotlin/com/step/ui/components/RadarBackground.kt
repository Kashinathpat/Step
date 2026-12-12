package com.step.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import kotlin.math.max

object RadarMath {
    const val RING_COUNT = 3
    const val SPACING = 46f
    const val MAX_RADIUS = 138f
    const val SPEED = 21f

    fun radius(ring: Int, travelled: Float): Float = (travelled + ring * SPACING) % MAX_RADIUS

    fun alpha(radius: Float): Float = max(0f, 0.45f - radius / 300f)

    val periodMillis: Int get() = (MAX_RADIUS / SPEED * 1000).toInt()
}

@Composable
fun RadarBackground(modifier: Modifier = Modifier) {
    val color = MaterialTheme.colorScheme.primary
    val transition = rememberInfiniteTransition(label = "radar")
    val travelled by transition.animateFloat(
        0f, RadarMath.MAX_RADIUS,
        infiniteRepeatable(tween(RadarMath.periodMillis, easing = LinearEasing)),
        label = "radar",
    )
    Canvas(modifier.fillMaxSize()) {
        val center = Offset(size.width - 45.dp.toPx(), 37.dp.toPx())
        for (ring in 0 until RadarMath.RING_COUNT) {
            val radius = RadarMath.radius(ring, travelled)
            drawCircle(color, radius.dp.toPx(), center, alpha = RadarMath.alpha(radius), style = Stroke(2.dp.toPx()))
        }
    }
}
