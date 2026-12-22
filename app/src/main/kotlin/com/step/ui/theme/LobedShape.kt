package com.step.ui.theme

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

enum class LobedShape(private val lobes: Int, private val radius: Float, private val depth: Float, private val phase: Float = 0f) : Shape {
    COOKIE(9, 46f, 3.4f),
    CLOVER(4, 42f, 7.5f, PI.toFloat()),
    FLOWER(6, 45f, 4.8f),
    SUNNY(8, 45f, 4.6f),
    BIG_COOKIE(12, 47f, 2.6f);

    fun radiusAt(angle: Float): Float = (radius + depth * cos(lobes * angle + phase)) / HALF_GRID

    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val half = min(size.width, size.height) / 2f
        val path = Path()
        for (i in 0 until POINTS) {
            val angle = (i * 2 * PI / POINTS).toFloat()
            val r = half * radiusAt(angle)
            val x = size.width / 2f + r * sin(angle)
            val y = size.height / 2f - r * cos(angle)
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
        return Outline.Generic(path)
    }

    private companion object {
        const val POINTS = 180
        const val HALF_GRID = 50f
    }
}
