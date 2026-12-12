package com.step.ui.components

import androidx.compose.animation.core.RepeatMode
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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.step.domain.RouteGeometry
import com.step.domain.TrackPoint

@Composable
fun RouteView(
    track: List<TrackPoint>,
    modifier: Modifier = Modifier,
    live: Boolean = false,
) {
    val scheme = MaterialTheme.colorScheme
    val measurer = rememberTextMeasurer()
    val transition = rememberInfiniteTransition(label = "route")
    val pulse by transition.animateFloat(0f, 1f, infiniteRepeatable(tween(1_800), RepeatMode.Restart), label = "pulse")
    val markerStyle = TextStyle(color = scheme.inverseOnSurface, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)

    Canvas(modifier.fillMaxSize().semantics { contentDescription = "Route map" }) {
        val grid = 30.dp.toPx()
        var x = 0f
        while (x < size.width) {
            drawLine(scheme.onSurface.copy(alpha = 0.07f), Offset(x, 0f), Offset(x, size.height), strokeWidth = 1.dp.toPx())
            x += grid
        }
        var y = 0f
        while (y < size.height) {
            drawLine(scheme.onSurface.copy(alpha = 0.07f), Offset(0f, y), Offset(size.width, y), strokeWidth = 1.dp.toPx())
            y += grid
        }

        val layout = RouteGeometry.layout(track, size.width, size.height, padding = 22.dp.toPx())
        val points = layout.points
        if (points.isEmpty()) return@Canvas
        if (points.size > 1) {
            val path = Path().apply {
                moveTo(points[0].x, points[0].y)
                for (i in 1 until points.size) lineTo(points[i].x, points[i].y)
            }
            drawPath(path, scheme.primary, style = Stroke(if (live) 5.dp.toPx() else 4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        }

        layout.markers.forEach { marker ->
            val center = Offset(marker.at.x, marker.at.y)
            drawCircle(scheme.inverseSurface, 11.dp.toPx(), center)
            val text = measurer.measure(marker.label, markerStyle)
            drawText(text, topLeft = Offset(center.x - text.size.width / 2f, center.y - text.size.height / 2f))
        }

        if (!live) {
            val start = layout.first!!
            drawCircle(scheme.onSurface, 5.dp.toPx(), Offset(start.x, start.y))
        }
        val end = layout.last!!
        val endCenter = Offset(end.x, end.y)
        if (live) drawCircle(scheme.tertiary, (8 + pulse * 10).dp.toPx(), endCenter, alpha = 0.35f * (1f - pulse))
        drawCircle(scheme.tertiary, if (live) 8.dp.toPx() else 6.dp.toPx(), endCenter)
    }
}
