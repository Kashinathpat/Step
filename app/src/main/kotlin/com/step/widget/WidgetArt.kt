package com.step.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.material3.ColorScheme
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.content.res.ResourcesCompat
import androidx.core.graphics.createBitmap
import com.step.R
import com.step.domain.Formatters
import com.step.domain.TodaySummary
import com.step.ui.components.RingSpec
import com.step.ui.components.drawWavyRing
import com.step.ui.theme.LobedShape
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

class WidgetStyle(val scheme: ColorScheme, val wavy: Boolean = true, val hourlyChart: Boolean = true)

// Drawn as one picture: widgets cannot use the app's own font or a wavy ring in any other way.
object WidgetArt {
    fun render(context: Context, size: DpSize, data: TodaySummary, style: WidgetStyle): Bitmap {
        val density = context.resources.displayMetrics.density
        val bitmap = createBitmap(max(1, (size.width.value * density).roundToInt()), max(1, (size.height.value * density).roundToInt()))
        val layout = WidgetLayout.forSize(size)
        val face = checkNotNull(ResourcesCompat.getFont(context, R.font.roboto_flex))
        val area = Size(bitmap.width.toFloat(), bitmap.height.toFloat())
        CanvasDrawScope().draw(Density(density * layout.scale(size)), LayoutDirection.Ltr, Canvas(bitmap.asImageBitmap()), area) {
            WidgetPainter(this, face, data, style).draw(layout)
        }
        return bitmap
    }

    fun description(data: TodaySummary): String =
        "${Formatters.steps(data.steps)} of ${Formatters.steps(data.goal)} steps. ${data.goalProgress.status()}. ${data.distanceText}, ${data.kcalText}, ${data.activeTime} active"
}

private class WidgetPainter(
    scope: DrawScope,
    private val face: Typeface,
    private val data: TodaySummary,
    private val style: WidgetStyle,
) : DrawScope by scope {
    private val scheme = style.scheme
    private val goal = data.goalProgress
    private val count = Formatters.steps(data.steps)

    fun draw(layout: WidgetLayout) = when (layout) {
        WidgetLayout.TALL -> tall()
        WidgetLayout.WIDE -> wide()
        WidgetLayout.SLIM -> slim()
        WidgetLayout.SHORT -> short()
        WidgetLayout.LOBED -> lobed()
    }

    private fun tall() {
        card()
        val left = 22.dp.toPx()
        val right = size.width - left
        val top = 20.dp.toPx()
        val ringSize = 120.dp.toPx()
        ring(Offset(left, top), ringSize, 20f)
        val x = left + ringSize + 18.dp.toPx()
        val block = top + 6.dp.toPx()
        text(count, x, block + 25.dp.toPx(), 46.dp, 800, right - x)
        text("of ${Formatters.steps(data.goal)} steps", x, block + 62.dp.toPx(), 15.dp, 400, right - x)
        pill(x, block + 94.dp.toPx(), right - x)

        val footer = size.height - top - 9.dp.toPx()
        val gap = 13.dp.toPx()
        bars(Rect(left, top + ringSize + gap, right, footer - 9.dp.toPx() - gap), 4.dp)
        val third = (right - left) / 3 - 4.dp.toPx()
        text(data.distanceText, left, footer, 15.dp, 600, third)
        text(data.kcalText, (left + right) / 2, footer, 15.dp, 600, third, Paint.Align.CENTER)
        text(data.activeTime, right, footer, 15.dp, 600, third, Paint.Align.RIGHT)
    }

    private fun wide() {
        card()
        val left = 16.dp.toPx()
        val right = size.width - 22.dp.toPx()
        val ringSize = min(size.height - 2 * left, size.width * 0.34f)
        val top = (size.height - ringSize) / 2
        ring(Offset(left, top), ringSize, 20f)
        val x = left + ringSize + 16.dp.toPx()
        val room = right - x
        val telemetry = "${data.distanceText} \u00B7 ${data.kcalText}"
        if (style.hourlyChart) {
            text(count, x, top + 21.dp.toPx(), 38.dp, 800, room)
            bars(Rect(x, top + 50.dp.toPx(), right, top + ringSize - 25.dp.toPx()), 2.dp)
            text(telemetry, x, top + ringSize - 8.dp.toPx(), 14.dp, 600, room)
        } else {
            text(count, x, center.y - 23.dp.toPx(), 38.dp, 800, room)
            text("of ${Formatters.steps(data.goal)} steps", x, center.y + 9.dp.toPx(), 15.dp, 400, room)
            text(telemetry, x, center.y + 34.dp.toPx(), 14.dp, 600, room)
        }
    }

    private fun slim() {
        card()
        val x = badgeRing(56.dp, 30f, 14.dp)
        val right = size.width - 16.dp.toPx()
        text(count, x, center.y, 30.dp, 800, right - x)
        val label = goal.status(short = true)
        val free = right - x - paint(30.dp, 800).measureText(count) - 14.dp.toPx()
        val width = pillWidth(label)
        if (width <= free) pill(right - width, center.y, width)
    }

    private fun short() {
        card()
        val x = badgeRing(48.dp, 32f, 10.dp)
        text(count, x, center.y, 27.dp, 800, size.width - 12.dp.toPx() - x)
    }

    private fun lobed() {
        val side = min(size.width, size.height)
        val shape = if (goal.reached) LobedShape.FLOWER else LobedShape.COOKIE
        val fill = if (goal.reached) scheme.tertiaryContainer else scheme.primaryContainer
        inset((size.width - side) / 2, (size.height - side) / 2) {
            drawOutline(shape.createOutline(size, layoutDirection, this), fill)
        }
        val color = if (goal.reached) scheme.onTertiaryContainer else scheme.onPrimaryContainer
        text(count, center.x, center.y - 10.dp.toPx(), 38.dp, 800, side * 0.74f, Paint.Align.CENTER, color)
        text(goal.status(short = true), center.x, center.y + 21.dp.toPx(), 15.dp, 600, side * 0.66f, Paint.Align.CENTER, color)
    }

    private fun card() {
        val radius = min(36.dp.toPx(), size.height / 2)
        drawRoundRect(scheme.primaryContainer, cornerRadius = CornerRadius(radius))
    }

    private fun badgeRing(ringSize: Dp, stroke: Float, gap: Dp): Float {
        val left = 12.dp.toPx()
        ring(Offset(left, center.y - ringSize.toPx() / 2), ringSize.toPx(), stroke)
        return left + ringSize.toPx() + gap.toPx()
    }

    private fun ring(at: Offset, side: Float, stroke: Float) {
        val progress = goal.ratio.toFloat()
        val wavy = style.wavy
        val colors = scheme
        inset(at.x, at.y, size.width - at.x - side, size.height - at.y - side) {
            drawWavyRing(RingSpec.WIDGET, progress, stroke, wavy, 0f, colors, colors.primaryContainer, Path())
        }
    }

    private fun bars(area: Rect, gap: Dp) {
        val values = data.hourly
        val peak = values.maxOrNull() ?: return
        val slot = (area.width + gap.toPx()) / values.size
        val width = slot - gap.toPx()
        values.forEachIndexed { i, value ->
            val height = max(4.dp.toPx(), area.height * value / max(1, peak))
            val alpha = if (value == 0) 0.2f else if (value == peak) 1f else 0.45f
            drawRoundRect(
                scheme.primary, Offset(area.left + i * slot, area.bottom - height), Size(width, height),
                CornerRadius(min(4.dp.toPx(), width / 2)), alpha = alpha,
            )
        }
    }

    private fun pillWidth(label: String) = paint(14.dp, 650).measureText(label) + 24.dp.toPx()

    private fun pill(x: Float, centerY: Float, room: Float) {
        val label = goal.status(short = true)
        val width = min(pillWidth(label), room)
        val height = 30.dp.toPx()
        drawRoundRect(
            if (goal.reached) scheme.tertiary else scheme.primary,
            Offset(x, centerY - height / 2), Size(width, height), CornerRadius(height / 2),
        )
        text(label, x + width / 2, centerY, 14.dp, 650, width - 16.dp.toPx(), Paint.Align.CENTER, if (goal.reached) scheme.onTertiary else scheme.onPrimary)
    }

    private fun paint(size: Dp, weight: Int) = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
        typeface = face
        textSize = size.toPx()
        fontFeatureSettings = "tnum"
        fontVariationSettings = "'wght' $weight, 'opsz' ${size.value.coerceIn(8f, 144f)}"
    }

    private fun text(
        value: String, x: Float, centerY: Float, size: Dp, weight: Int, room: Float,
        align: Paint.Align = Paint.Align.LEFT, color: Color = scheme.onPrimaryContainer,
    ) {
        val paint = paint(size, weight)
        val width = paint.measureText(value)
        if (width > room) paint.textSize *= max(0f, room) / width
        paint.textAlign = align
        paint.color = color.toArgb()
        drawContext.canvas.nativeCanvas.drawText(value, x, centerY + paint.textSize * CAP_HEIGHT / 2, paint)
    }

    private companion object {
        const val CAP_HEIGHT = 0.711f
    }
}
