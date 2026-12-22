package com.step.notification

import android.content.res.ColorStateList
import android.os.Build
import android.view.View
import android.widget.RemoteViews
import androidx.annotation.RequiresApi
import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.step.R
import com.step.domain.GoalProgress
import com.step.ui.components.TRACK_ALPHA

object WaveProgress {
    private const val MIN_SHARE = 0.03f

    // Share of the bar in the leading color: the way to the goal, then the lap after it.
    fun leadingShare(goal: GoalProgress): Float {
        val share = (if (goal.reached) goal.ratio - 1 else goal.ratio).toFloat()
        return if (share <= 0f) 0f else share.coerceIn(MIN_SHARE, 1f)
    }

    @RequiresApi(Build.VERSION_CODES.S)
    fun apply(views: RemoteViews, goal: GoalProgress, scheme: ColorScheme) {
        val share = leadingShare(goal)
        views.setViewVisibility(R.id.wave, View.VISIBLE)
        side(views, R.id.done, share)
        side(views, R.id.rest, 1f - share)
        tint(views, R.id.doneWave, if (goal.reached) scheme.tertiary else scheme.primary)
        tint(views, R.id.restWave, scheme.primary)
        views.setInt(R.id.track, "setColorFilter", scheme.primary.copy(alpha = TRACK_ALPHA).toArgb())
        views.setViewVisibility(R.id.restWave, if (goal.reached) View.VISIBLE else View.GONE)
        views.setViewVisibility(R.id.track, if (goal.reached) View.GONE else View.VISIBLE)
    }

    private fun side(views: RemoteViews, id: Int, share: Float) {
        views.setViewVisibility(id, if (share > 0f) View.VISIBLE else View.GONE)
        if (share > 0f) views.setFloat(id, "setWeightSum", 1f / share)
    }

    @RequiresApi(Build.VERSION_CODES.S)
    private fun tint(views: RemoteViews, id: Int, color: Color) =
        views.setColorStateList(id, "setIndeterminateTintList", ColorStateList.valueOf(color.toArgb()))
}
