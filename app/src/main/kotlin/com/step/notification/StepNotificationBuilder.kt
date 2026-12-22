package com.step.notification

import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.graphics.Bitmap
import android.widget.RemoteViews
import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.toArgb
import com.step.MainActivity
import com.step.R
import com.step.domain.Appearance
import com.step.domain.Formatters
import com.step.domain.LastValueCache
import com.step.domain.TodaySummary
import com.step.ui.theme.SurfaceSchemes

class StepNotificationBuilder(private val context: Context) {
    private val density = context.resources.displayMetrics.density
    private val bars = LastValueCache<List<Any>, Bitmap>()

    fun build(channelId: String, data: TodaySummary, appearance: Appearance): Notification {
        val scheme = SurfaceSchemes.notification(context, appearance)
        return NotificationParts.ongoing(context, channelId, openToday())
            .setColor(scheme.primary.toArgb())
            .setContentTitle(stepsText(data))
            .setContentText("${data.distanceText} \u00B7 ${data.kcalText}")
            .setStyle(Notification.DecoratedCustomViewStyle())
            .setCustomContentView(content(data, scheme, contentWidthDp()))
            .build()
    }

    fun placeholder(channelId: String): Notification =
        NotificationParts.ongoing(context, channelId, openToday())
            .setContentTitle(context.getString(R.string.notification_waiting))
            .build()

    fun content(data: TodaySummary, scheme: ColorScheme, widthDp: Float): RemoteViews {
        val goal = data.goalProgress
        val percent = (goal.ratio * 100).toInt()
        val views = RemoteViews(context.packageName, R.layout.notification_step)
        views.setTextViewText(R.id.steps, stepsText(data))
        views.setTextViewText(R.id.status, goal.status(short = true))
        views.setTextColor(R.id.status, (if (goal.reached) scheme.tertiary else scheme.primary).toArgb())
        views.setImageViewBitmap(
            R.id.bar,
            bars.get(listOf(percent, widthDp, scheme.primary, scheme.tertiary)) {
                NotificationArt.segmentBar(widthDp, BAR_DP, density, percent, scheme)
            },
        )
        views.setTextViewText(R.id.line, "${data.distanceText} \u00B7 ${data.kcalText} \u00B7 ${data.activeTime}")
        return views
    }

    private fun stepsText(data: TodaySummary) = context.getString(R.string.notification_title, Formatters.steps(data.steps))

    private fun contentWidthDp(): Float =
        (context.resources.displayMetrics.widthPixels / density - CONTENT_MARGIN_DP).coerceAtLeast(MIN_WIDTH_DP)

    private fun openToday(): PendingIntent = NotificationParts.activity(context, 0, MainActivity.openTodayIntent(context))

    companion object {
        private const val BAR_DP = 8f
        private const val CONTENT_MARGIN_DP = 150f
        private const val MIN_WIDTH_DP = 200f
    }
}
