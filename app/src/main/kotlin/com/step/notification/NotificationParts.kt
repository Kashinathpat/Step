package com.step.notification

import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.step.R

object NotificationParts {
    private const val FLAGS = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT

    fun activity(context: Context, requestCode: Int, intent: Intent): PendingIntent =
        PendingIntent.getActivity(context, requestCode, intent, FLAGS)

    fun service(context: Context, requestCode: Int, intent: Intent): PendingIntent =
        PendingIntent.getService(context, requestCode, intent, FLAGS)

    fun ongoing(context: Context, channelId: String, open: PendingIntent): Notification.Builder =
        Notification.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_stat_step)
            .setContentIntent(open)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
            .setCategory(Notification.CATEGORY_STATUS)
}
