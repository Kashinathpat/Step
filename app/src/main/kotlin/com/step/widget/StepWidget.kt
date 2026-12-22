package com.step.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.provideContent
import androidx.glance.layout.Box
import androidx.glance.layout.ContentScale
import androidx.glance.layout.fillMaxSize
import com.step.MainActivity
import com.step.StepApp
import com.step.domain.MotionMode
import com.step.domain.TodaySummary
import com.step.ui.theme.SurfaceSchemes
import kotlinx.coroutines.flow.first

class StepWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val container = (context.applicationContext as StepApp).container
        val data = container.todaySummary().first()
        val appearance = container.profiles.appearance.first()
        val options = container.profiles.widgetOptions.first()
        val style = WidgetStyle(SurfaceSchemes.widget(context, appearance), appearance.motion == MotionMode.EXPRESSIVE, options.hourlyChart)
        provideContent { StepWidgetContent(data, style) }
    }
}

@Composable
fun StepWidgetContent(data: TodaySummary, style: WidgetStyle) {
    val context = LocalContext.current
    Box(
        GlanceModifier
            .fillMaxSize()
            .appWidgetBackground()
            .clickable(actionStartActivity(MainActivity.openTodayIntent(context))),
    ) {
        Image(
            provider = ImageProvider(WidgetArt.render(context, LocalSize.current, data, style)),
            contentDescription = WidgetArt.description(data),
            modifier = GlanceModifier.fillMaxSize(),
            contentScale = ContentScale.Fit,
        )
    }
}
