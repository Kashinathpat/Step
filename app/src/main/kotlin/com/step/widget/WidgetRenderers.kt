package com.step.widget

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import androidx.core.graphics.createBitmap
import androidx.core.graphics.withClip
import com.step.ui.components.charts.ChartAxisMath
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

object TideRenderer {
    const val PHASE = 0.85f
    private const val FILL_SPAN = 0.84f
    private const val BOTTOM_INSET = 4f
    private const val MIN_VISIBLE_FILL = 0.005f
    private const val BUBBLES = 9

    fun vertical(widthPx: Int, heightPx: Int, density: Float, cornerDp: Float, progress: Float, overflow: Float, palette: WidgetPalette): Bitmap {
        val w = widthPx / density
        val h = heightPx / density
        return card(widthPx, heightPx, density, cornerDp, palette) { canvas ->
            wave(canvas, w, h, min(1f, progress), 6.5f, 0.022f, PHASE * 0.9f, palette.waveBase1, null)
            wave(canvas, w, h, min(1f, progress) * 0.94f, 5.2f, 0.028f, -PHASE * 1.1f + 1.4f, palette.waveBase2, palette.waveCrest)
            if (overflow > 0.01f) {
                wave(canvas, w, h, overflow, 6f, 0.025f, -PHASE * 1.15f + 0.6f, palette.waveOver1, null)
                wave(canvas, w, h, overflow * 0.92f, 4.8f, 0.032f, PHASE * 1.35f + 2.2f, palette.waveOver2, palette.waveOverCrest)
                bubbles(canvas, w, h, overflow, palette.secondary)
            }
        }
    }

    fun horizontal(widthPx: Int, heightPx: Int, density: Float, cornerDp: Float, progress: Float, overflow: Float, palette: WidgetPalette): Bitmap {
        val w = widthPx / density
        val h = heightPx / density
        return card(widthPx, heightPx, density, cornerDp, palette) { canvas ->
            sweep(canvas, w, h, min(1f, progress), 6.5f, 0.08f, PHASE, palette.waveBase1, null)
            sweep(canvas, w, h, min(1f, progress) * 0.95f, 5f, 0.11f, -PHASE * 1.15f + 1.2f, palette.waveBase2, palette.waveCrest)
            if (overflow > 0.01f) sweep(canvas, w, h, overflow, 5.8f, 0.095f, -PHASE * 1.2f, palette.waveOver1, palette.waveOverCrest)
        }
    }

    private fun card(widthPx: Int, heightPx: Int, density: Float, cornerDp: Float, palette: WidgetPalette, draw: (Canvas) -> Unit): Bitmap {
        val bitmap = createBitmap(max(1, widthPx), max(1, heightPx))
        val canvas = Canvas(bitmap)
        canvas.scale(density, density)
        val w = widthPx / density
        val h = heightPx / density
        val radius = min(cornerDp, min(w, h) / 2f)
        val bounds = RectF(0f, 0f, w, h)
        val clip = Path().apply { addRoundRect(bounds, radius, radius, Path.Direction.CW) }
        canvas.withClip(clip) {
            drawColor(palette.surface)
            draw(this)
        }
        val border = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1f
            color = palette.hairline
        }
        canvas.drawRoundRect(RectF(0.5f, 0.5f, w - 0.5f, h - 0.5f), radius, radius, border)
        return bitmap
    }

    private fun waveY(x: Float, base: Float, amp: Float, freq: Float, phase: Float) =
        base + sin(x * freq + phase) * amp + cos(x * freq * 0.55f - phase * 0.75f) * (amp * 0.42f)

    private fun wave(canvas: Canvas, w: Float, h: Float, fill: Float, amp: Float, freq: Float, phase: Float, color: Int, crest: Int?) {
        if (fill <= MIN_VISIBLE_FILL) return
        val base = h - fill * (h * FILL_SPAN) - BOTTOM_INSET
        val path = Path().apply {
            moveTo(0f, h)
            var x = 0f
            while (x <= w) { lineTo(x, waveY(x, base, amp, freq, phase)); x += 4f }
            lineTo(w, waveY(w, base, amp, freq, phase))
            lineTo(w, h)
            close()
        }
        canvas.drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color })
        if (crest != null) {
            val line = Path().apply {
                moveTo(0f, waveY(0f, base, amp, freq, phase))
                var x = 4f
                while (x <= w) { lineTo(x, waveY(x, base, amp, freq, phase)); x += 4f }
                lineTo(w, waveY(w, base, amp, freq, phase))
            }
            canvas.drawPath(line, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 1.6f
                this.color = crest
            })
        }
    }

    private fun sweep(canvas: Canvas, w: Float, h: Float, fill: Float, amp: Float, freq: Float, phase: Float, color: Int, crest: Int?) {
        if (fill <= MIN_VISIBLE_FILL) return
        val base = fill * (w * 0.92f) + 6f
        val path = Path().apply {
            moveTo(0f, 0f)
            var y = 0f
            while (y <= h) { lineTo(base + sin(y * freq + phase) * amp, y); y += 3f }
            lineTo(base + sin(h * freq + phase) * amp, h)
            lineTo(0f, h)
            close()
        }
        canvas.drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color })
        if (crest != null) {
            val line = Path().apply {
                moveTo(base + sin(phase) * amp, 0f)
                var y = 3f
                while (y <= h) { lineTo(base + sin(y * freq + phase) * amp, y); y += 3f }
            }
            canvas.drawPath(line, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 1.6f
                this.color = crest
            })
        }
    }

    private fun bubbles(canvas: Canvas, w: Float, h: Float, overflow: Float, color: Int) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color; alpha = 70 }
        val span = h * overflow * 0.75f + 12f
        for (i in 0 until BUBBLES) {
            val x = ((i * 41 + 19) % max(1, (w - 24f).toInt())) + 12f
            val travel = (PHASE * 14f + i * 29f) % span
            val y = h - travel - 6f
            if (y > h - overflow * h * 0.82f) canvas.drawCircle(x, y, 1.6f + (i % 3) * 0.8f, paint)
        }
    }
}

object PulseRenderer {
    private const val MIN_PERCENT = 14
    private const val EMPTY_PERCENT = 10
    const val CHART_GUTTER = 26f
    private const val CHART_GUTTER_GAP = 5f
    private const val CHART_TOP_INSET = 6f
    const val CHART_LABEL_ROW = 14f
    private const val CHART_TEXT = 9f
    private const val CHART_BAR_GAP = 2.5f
    private const val CHART_MIN_BAR = 2f
    private val CHART_HOURS = listOf(0, 6, 12, 18, 23)

    fun render(values: List<Int>, widthPx: Int, heightPx: Int, density: Float, gapDp: Float, overflow: Boolean, palette: WidgetPalette): Bitmap {
        val bitmap = createBitmap(max(1, widthPx), max(1, heightPx))
        if (values.isEmpty()) return bitmap
        val canvas = Canvas(bitmap)
        canvas.scale(density, density)
        val w = widthPx / density
        val h = heightPx / density
        val peak = peakIndex(values)
        val top = (values.maxOrNull() ?: 0).coerceAtLeast(1)
        val slot = w / values.size
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        values.forEachIndexed { i, v ->
            val percent = if (v > 0) max(MIN_PERCENT, Math.round(v.toFloat() / top * 100)) else EMPTY_PERCENT
            val barHeight = h * percent / 100f
            val isPeak = i == peak
            paint.color = when {
                isPeak -> if (overflow) palette.secondary else palette.primary
                v > 0 -> palette.onPrimaryContainer
                else -> palette.outline
            }
            paint.alpha = when {
                isPeak -> 255
                v > 0 -> 107
                else -> 115
            }
            val barWidth = slot - gapDp
            canvas.drawRoundRect(RectF(i * slot + gapDp / 2f, h - barHeight, i * slot + gapDp / 2f + barWidth, h), barWidth / 2f, barWidth / 2f, paint)
        }
        return bitmap
    }

    fun renderChart(values: List<Int>, widthPx: Int, heightPx: Int, density: Float, overflow: Boolean, palette: WidgetPalette): Bitmap {
        val bitmap = createBitmap(max(1, widthPx), max(1, heightPx))
        if (values.isEmpty()) return bitmap
        val canvas = Canvas(bitmap)
        canvas.scale(density, density)
        val w = widthPx / density
        val h = heightPx / density
        val axis = ChartAxisMath.axis((values.maxOrNull() ?: 0).toFloat(), targetIntervals = 2)
        val chartTop = CHART_TOP_INSET
        val chartBottom = h - CHART_LABEL_ROW
        val chartHeight = chartBottom - chartTop
        val left = CHART_GUTTER
        val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.textSecondary
            textSize = CHART_TEXT
        }
        val grid = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.outline
            strokeWidth = 1f
        }
        text.textAlign = Paint.Align.RIGHT
        axis.ticks.forEach { tick ->
            val y = chartBottom - chartHeight * tick / axis.top
            canvas.drawLine(left, y, w, y, grid)
            canvas.drawText(ChartAxisMath.label(tick), left - CHART_GUTTER_GAP, y + CHART_TEXT * 0.35f, text)
        }
        val peak = peakIndex(values)
        val slot = (w - left) / values.size
        val barWidth = slot - CHART_BAR_GAP
        val bar = Paint(Paint.ANTI_ALIAS_FLAG)
        values.forEachIndexed { i, v ->
            val barHeight = max(CHART_MIN_BAR, chartHeight * v / axis.top)
            val isPeak = i == peak
            bar.color = when {
                isPeak -> if (overflow) palette.secondary else palette.primary
                v > 0 -> palette.onPrimaryContainer
                else -> palette.outline
            }
            bar.alpha = if (isPeak) 255 else if (v > 0) 107 else 115
            val x = left + i * slot + CHART_BAR_GAP / 2f
            canvas.drawRoundRect(RectF(x, chartBottom - barHeight, x + barWidth, chartBottom), barWidth / 2f, barWidth / 2f, bar)
        }
        text.textAlign = Paint.Align.CENTER
        CHART_HOURS.forEach { hour ->
            if (hour < values.size) canvas.drawText("%02d".format(hour), left + hour * slot + slot / 2f, h - CHART_TEXT * 0.2f, text)
        }
        return bitmap
    }

    fun peakIndex(values: List<Int>): Int? = values.indices.maxByOrNull { values[it] }?.takeIf { values[it] > 0 }

    fun bucket(hourly: List<Int>, count: Int): List<Int> {
        if (count <= 0 || hourly.isEmpty()) return emptyList()
        val size = hourly.size / count
        if (size <= 0) return hourly.take(count)
        return List(count) { i -> (0 until size).sumOf { j -> hourly.getOrElse(i * size + j) { 0 } } }
    }
}
