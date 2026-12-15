package com.step.notification

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import androidx.core.graphics.createBitmap
import com.step.domain.RouteGeometry
import com.step.domain.TrackPoint
import com.step.widget.WidgetPalette
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

object NotificationArt {
    fun pill(text: String, background: Int, foreground: Int, density: Float): Bitmap {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = PILL_TEXT * density
            typeface = Typeface.DEFAULT_BOLD
            color = foreground
        }
        val metrics = paint.fontMetrics
        val width = paint.measureText(text) + 2f * PILL_PAD_H * density
        val height = metrics.descent - metrics.ascent + 2f * PILL_PAD_V * density
        val bitmap = createBitmap(max(1, width.roundToInt()), max(1, height.roundToInt()))
        val canvas = Canvas(bitmap)
        val back = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = background }
        canvas.drawRoundRect(RectF(0f, 0f, bitmap.width.toFloat(), bitmap.height.toFloat()), bitmap.height / 2f, bitmap.height / 2f, back)
        canvas.drawText(text, PILL_PAD_H * density, PILL_PAD_V * density - metrics.ascent, paint)
        return bitmap
    }

    fun extraSegments(percent: Int): Int = if (percent > 100) ((percent - 100) / 10f).roundToInt().coerceIn(1, SEGMENTS) else 0

    fun segmentBar(widthDp: Float, heightDp: Float, density: Float, percent: Int, track: Int, palette: WidgetPalette): Bitmap {
        val bitmap = createBitmap(max(1, (widthDp * density).roundToInt()), max(1, (heightDp * density).roundToInt()))
        val canvas = Canvas(bitmap)
        canvas.scale(density, density)
        val extra = extraSegments(percent)
        val unit = (widthDp - SEGMENT_GAP * (SEGMENTS + extra - 1)) / (SEGMENTS + extra * EXTRA_WIDTH)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        var x = 0f
        for (i in 0 until SEGMENTS) {
            paint.color = track
            canvas.drawRoundRect(RectF(x, 0f, x + unit, heightDp), heightDp / 2f, heightDp / 2f, paint)
            val filled = (min(percent, 100) / 100f * SEGMENTS - i).coerceIn(0f, 1f)
            if (filled > 0f) {
                paint.color = palette.primary
                val end = x + unit * filled
                canvas.drawRoundRect(RectF(x, 0f, end, heightDp), min(heightDp / 2f, (end - x) / 2f), heightDp / 2f, paint)
            }
            x += unit + SEGMENT_GAP
        }
        paint.color = palette.secondary
        repeat(extra) {
            val width = unit * EXTRA_WIDTH
            canvas.drawRoundRect(RectF(x, 0f, x + width, heightDp), heightDp / 2f, heightDp / 2f, paint)
            x += width + SEGMENT_GAP
        }
        return bitmap
    }

    fun routeSketch(route: List<TrackPoint>, sizeDp: Float, density: Float, palette: WidgetPalette): Bitmap {
        val px = max(1, (sizeDp * density).roundToInt())
        val bitmap = createBitmap(px, px)
        val canvas = Canvas(bitmap)
        canvas.scale(density, density)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = palette.primaryContainer }
        canvas.drawRoundRect(RectF(0f, 0f, sizeDp, sizeDp), ROUTE_RADIUS, ROUTE_RADIUS, paint)
        val points = RouteGeometry.layout(route, sizeDp, sizeDp, ROUTE_PADDING).points
        if (points.size > 1) {
            val line = Path().apply {
                moveTo(points.first().x, points.first().y)
                points.drop(1).forEach { lineTo(it.x, it.y) }
            }
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = ROUTE_STROKE
            paint.strokeCap = Paint.Cap.ROUND
            paint.strokeJoin = Paint.Join.ROUND
            paint.color = palette.onPrimaryContainer
            canvas.drawPath(line, paint)
        }
        val head = points.lastOrNull()
        paint.style = Paint.Style.FILL
        paint.color = palette.primary
        canvas.drawCircle(head?.x ?: (sizeDp / 2f), head?.y ?: (sizeDp / 2f), ROUTE_DOT, paint)
        return bitmap
    }

    const val SEGMENTS = 10
    private const val SEGMENT_GAP = 3f
    private const val EXTRA_WIDTH = 0.55f
    private const val PILL_TEXT = 10.5f
    private const val PILL_PAD_H = 8f
    private const val PILL_PAD_V = 3f
    private const val ROUTE_RADIUS = 16f
    private const val ROUTE_PADDING = 10f
    private const val ROUTE_STROKE = 2.6f
    private const val ROUTE_DOT = 3.4f
}
