package com.step.notification

import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.widget.RemoteViews
import com.step.MainActivity
import com.step.R
import com.step.domain.Appearance
import com.step.domain.Formatters
import com.step.domain.LastValueCache
import com.step.domain.TodaySummary
import com.step.widget.WidgetPalette
import com.step.widget.WidgetPalettes

class StepNotificationBuilder(private val context: Context) {
    private val density = context.resources.displayMetrics.density
    private val pills = LastValueCache<List<Any>, Bitmap>()
    private val bars = LastValueCache<List<Any>, Bitmap>()

    fun build(channelId: String, data: TodaySummary, appearance: Appearance): Notification {
        val night = WidgetPalettes.isSystemNight(context)
        val palette = WidgetPalettes.forNotification(context, appearance)
        return NotificationParts.ongoing(context, channelId, openToday())
            .setColor(palette.primary)
            .setContentTitle(context.getString(R.string.notification_title, Formatters.steps(data.steps)))
            .setContentText(
                context.getString(R.string.notification_text, Formatters.kilometers(data.distanceMeters), data.activeKcal.toInt().toString())
            )
            .setStyle(Notification.DecoratedCustomViewStyle())
            .setCustomContentView(content(data, palette, night, contentWidthDp()))
            .build()
    }

    fun placeholder(channelId: String): Notification =
        NotificationParts.ongoing(context, channelId, openToday())
            .setContentTitle(context.getString(R.string.notification_waiting))
            .build()

    fun content(data: TodaySummary, palette: WidgetPalette, night: Boolean, widthDp: Float): RemoteViews {
        val over = data.overflowSteps > 0
        val track = if (night) Color.argb(56, 255, 255, 255) else Color.argb(46, 0, 0, 0)
        val views = RemoteViews(context.packageName, R.layout.notification_step)
        views.setTextViewText(R.id.steps, Formatters.steps(data.steps))
        views.setTextViewText(R.id.goal, "/ ${Formatters.goalShort(data.goal)}")
        views.setImageViewBitmap(
            R.id.pill,
            pills.get(listOf(data.percent, over, palette.progressContainer(over))) {
                NotificationArt.pill("${data.percent}%", palette.progressContainer(over), palette.onProgressContainer(over), density)
            },
        )
        views.setImageViewBitmap(
            R.id.bar,
            bars.get(listOf(data.percent, widthDp, track, palette.primary, palette.secondary)) {
                NotificationArt.segmentBar(widthDp, BAR_DP, density, data.percent, track, palette)
            },
        )
        views.setTextViewText(
            R.id.line,
            "${Formatters.kilometers(data.distanceMeters)} km \u00B7 ${data.activeKcal.toInt()} kcal \u00B7 ${data.activeTime}",
        )
        return views
    }

    private fun contentWidthDp(): Float =
        (context.resources.displayMetrics.widthPixels / density - CONTENT_MARGIN_DP).coerceAtLeast(MIN_WIDTH_DP)

    private fun openToday(): PendingIntent = NotificationParts.activity(context, 0, MainActivity.openTodayIntent(context))

    companion object {
        private const val BAR_DP = 8f
        private const val CONTENT_MARGIN_DP = 150f
        private const val MIN_WIDTH_DP = 200f
    }
}
