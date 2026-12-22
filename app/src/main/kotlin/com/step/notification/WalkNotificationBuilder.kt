package com.step.notification

import android.app.Notification
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.drawable.Icon
import android.os.SystemClock
import android.view.View
import android.widget.RemoteViews
import com.step.MainActivity
import com.step.R
import com.step.domain.Formatters
import com.step.domain.LastValueCache
import com.step.service.WalkSessionService
import com.step.walk.WalkState
import com.step.widget.WidgetPalette

class WalkNotificationBuilder(
    private val context: Context,
    private val elapsedRealtime: () -> Long = SystemClock::elapsedRealtime,
) {
    private val density = context.resources.displayMetrics.density
    private val routes = LastValueCache<List<Any?>, Bitmap>()

    fun placeholder(channelId: String, palette: WidgetPalette): Notification =
        base(channelId, palette)
            .setContentTitle(context.getString(R.string.walk_waiting))
            .addAction(action(R.string.walk_action_stop, WalkSessionService.ACTION_STOP))
            .build()

    fun build(channelId: String, state: WalkState.Active, palette: WidgetPalette): Notification {
        val paused = state.snapshot.paused
        val toggle = if (paused) R.string.walk_action_resume to WalkSessionService.ACTION_RESUME else R.string.walk_action_pause to WalkSessionService.ACTION_PAUSE
        if (!state.locationOn) {
            return base(channelId, palette)
                .setContentTitle(context.getString(R.string.walk_location_off))
                .setContentText(context.getString(R.string.walk_location_off_text, Formatters.steps(state.steps)))
                .addAction(action(toggle.first, toggle.second))
                .addAction(action(R.string.walk_action_stop, WalkSessionService.ACTION_STOP))
                .build()
        }
        if (!state.hasFix) return placeholder(channelId, palette)
        return base(channelId, palette)
            .setContentTitle(title(state))
            .setContentText(text(state))
            .setStyle(Notification.DecoratedCustomViewStyle())
            .setCustomContentView(content(state, palette))
            .addAction(action(toggle.first, toggle.second))
            .addAction(action(R.string.walk_action_stop, WalkSessionService.ACTION_STOP))
            .build()
    }

    fun content(state: WalkState.Active, palette: WidgetPalette): RemoteViews {
        val snapshot = state.snapshot
        val views = RemoteViews(context.packageName, R.layout.notification_walk)
        val head = snapshot.route.lastOrNull()
        views.setImageViewBitmap(
            R.id.route,
            routes.get(listOf(snapshot.route.size, head, palette.primaryContainer, palette.onPrimaryContainer, palette.primary)) {
                NotificationArt.routeSketch(snapshot.route, ROUTE_DP, density, palette)
            },
        )
        views.setTextViewText(R.id.status, context.getString(if (snapshot.paused) R.string.walk_paused_label else R.string.walk_live))
        views.setTextColor(R.id.status, if (snapshot.paused) palette.textSecondary else palette.primary)
        views.setTextViewText(R.id.steps, context.getString(R.string.walk_steps, Formatters.steps(state.steps)))
        views.setTextViewText(R.id.distance, Formatters.kilometers(snapshot.distanceMeters))
        views.setTextViewText(R.id.pace, Formatters.pace(pace(state)))
        if (snapshot.paused) {
            views.setViewVisibility(R.id.timer, View.GONE)
            views.setViewVisibility(R.id.timeStatic, View.VISIBLE)
            views.setTextViewText(R.id.timeStatic, Formatters.clock(snapshot.elapsedMillis))
        } else {
            views.setViewVisibility(R.id.timeStatic, View.GONE)
            views.setViewVisibility(R.id.timer, View.VISIBLE)
            views.setChronometer(R.id.timer, elapsedRealtime() - snapshot.elapsedMillis, null, true)
        }
        return views
    }

    private fun pace(state: WalkState.Active): Long = state.snapshot.currentPaceMillisPerKm ?: state.snapshot.averagePaceMillisPerKm

    private fun title(state: WalkState.Active): String {
        val distance = Formatters.kilometers(state.snapshot.distanceMeters)
        val pace = pace(state)
        return if (pace > 0) context.getString(R.string.walk_title, distance, Formatters.pace(pace)) else context.getString(R.string.walk_title_no_pace, distance)
    }

    private fun text(state: WalkState.Active): String {
        val steps = Formatters.steps(state.steps)
        return if (state.snapshot.paused) {
            context.getString(R.string.walk_text_paused, steps, Formatters.clock(state.snapshot.elapsedMillis))
        } else {
            context.getString(R.string.walk_text_walking, steps)
        }
    }

    private fun base(channelId: String, palette: WidgetPalette): Notification.Builder =
        NotificationParts.ongoing(context, channelId, NotificationParts.activity(context, OPEN_REQUEST, Intent(context, MainActivity::class.java)))
            .setColor(palette.primary)

    private fun action(title: Int, action: String): Notification.Action =
        Notification.Action.Builder(
            null as Icon?,
            context.getString(title),
            NotificationParts.service(context, action.hashCode(), Intent(context, WalkSessionService::class.java).setAction(action)),
        ).build()

    private companion object {
        const val OPEN_REQUEST = 1
        const val ROUTE_DP = 52f
    }
}
