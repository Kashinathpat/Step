package com.step.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.step.domain.Pt
import com.step.domain.RouteGeometry
import com.step.domain.TrackPoint
import com.step.ui.theme.LobedShape
import com.step.ui.theme.LocalWavy

private val round = { width: Float -> Stroke(width, cap = StrokeCap.Round, join = StrokeJoin.Round) }

private fun List<Pt>.toPath() = Path().apply {
    forEachIndexed { i, p -> if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y) }
}

@Composable
private fun turning(live: Boolean): State<Float> =
    if (!live || !LocalWavy.current) remember { mutableFloatStateOf(0f) }
    else rememberInfiniteTransition(label = "marker").animateFloat(0f, 360f, infiniteRepeatable(tween(7_000, easing = LinearEasing)), label = "turn")

@Composable
fun RouteView(track: List<TrackPoint>, modifier: Modifier = Modifier, live: Boolean = false, topInset: Boolean = false) {
    val scheme = MaterialTheme.colorScheme
    val measurer = rememberTextMeasurer()
    val turn = turning(live)
    val markerStyle = MaterialTheme.typography.labelSmall.copy(color = scheme.inverseOnSurface, fontWeight = FontWeight.Bold)
    Spacer(
        modifier.fillMaxSize().semantics { contentDescription = "Walk route" }.drawWithCache {
            // The chips over a live map need clear space above the route.
            val top = if (topInset) 40.dp.toPx() else 0f
            val area = Size(size.width, size.height - top)
            val layout = RouteGeometry.layout(track, area.width, area.height, padding = 28.dp.toPx(), markerGap = 36.dp.toPx())
            val path = layout.points.toPath()
            val labels = layout.markers.map { Offset(it.at.x, it.at.y) to measurer.measure(it.label, markerStyle) }
            val markerSize = 32.dp.toPx()
            val cookie = (LobedShape.COOKIE.createOutline(Size(markerSize, markerSize), layoutDirection, this) as Outline.Generic).path
            onDrawBehind {
                val step = 44.dp.toPx()
                val grid = scheme.background.copy(alpha = 0.6f)
                var x = step / 2
                while (x < size.width) { drawLine(grid, Offset(x, 0f), Offset(x, size.height), 3.dp.toPx()); x += step }
                var y = step / 2
                while (y < size.height) { drawLine(grid, Offset(0f, y), Offset(size.width, y), 3.dp.toPx()); y += step }
                val first = layout.first ?: return@onDrawBehind
                val last = layout.last ?: return@onDrawBehind
                withTransform({ translate(0f, top) }) {
                    if (layout.points.size > 1) drawPath(path, scheme.primary, style = round(9.dp.toPx()))
                    drawCircle(scheme.background, 8.dp.toPx(), Offset(first.x, first.y))
                    drawCircle(scheme.onSurface, 8.dp.toPx(), Offset(first.x, first.y), style = Stroke(5.dp.toPx()))
                    labels.forEach { (at, text) ->
                        drawCircle(scheme.inverseSurface, 13.dp.toPx(), at)
                        drawText(text, topLeft = Offset(at.x - text.size.width / 2f, at.y - text.size.height / 2f))
                    }
                    withTransform({
                        translate(last.x - markerSize / 2, last.y - markerSize / 2)
                        rotate(turn.value, Offset(markerSize / 2, markerSize / 2))
                    }) {
                        drawPath(cookie, scheme.background, style = round(5.dp.toPx()))
                        drawPath(cookie, scheme.tertiary)
                    }
                }
            }
        }
    )
}

@Composable
fun RouteThumbnail(track: List<TrackPoint>, modifier: Modifier = Modifier) {
    val color = MaterialTheme.colorScheme.primary
    Spacer(
        modifier.drawWithCache {
            val path = RouteGeometry.layout(track, size.width, size.height, padding = 12.dp.toPx(), maxPoints = 60).points.toPath()
            onDrawBehind { drawPath(path, color, style = round(3.5.dp.toPx())) }
        }
    )
}
