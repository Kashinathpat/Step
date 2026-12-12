package com.step.widget

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import androidx.core.graphics.createBitmap

object RingRenderer {
    const val SIZE_PX = 256
    private const val STROKE_PX = 28f

    fun render(progress: Float, overflow: Float, trackColor: Int, progressColor: Int, overflowColor: Int): Bitmap {
        val bitmap = createBitmap(SIZE_PX, SIZE_PX)
        val canvas = Canvas(bitmap)
        val inset = STROKE_PX / 2f
        val bounds = RectF(inset, inset, SIZE_PX - inset, SIZE_PX - inset)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = STROKE_PX
            strokeCap = Paint.Cap.ROUND
        }
        paint.color = trackColor
        canvas.drawArc(bounds, 0f, 360f, false, paint)
        val sweep = WidgetRing.sweepDegrees(progress)
        if (sweep > 0f) {
            paint.color = progressColor
            canvas.drawArc(bounds, -90f, sweep, false, paint)
        }
        val extra = WidgetRing.sweepDegrees(overflow)
        if (extra > 0f) {
            paint.color = overflowColor
            canvas.drawArc(bounds, -90f, extra, false, paint)
        }
        return bitmap
    }
}
