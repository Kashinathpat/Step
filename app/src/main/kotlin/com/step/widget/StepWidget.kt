package com.step.widget

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.step.MainActivity
import com.step.StepApp
import com.step.domain.Formatters
import kotlinx.coroutines.flow.first

val SMALL_WIDGET = DpSize(110.dp, 110.dp)
val MEDIUM_WIDGET = DpSize(250.dp, 110.dp)

class StepWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Responsive(setOf(SMALL_WIDGET, MEDIUM_WIDGET))

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val container = (context.applicationContext as StepApp).container
        val stats = container.steps.observeToday().first()
        val goal = container.profiles.current().dailyGoal
        val data = WidgetData.from(stats, goal)
        provideContent { GlanceTheme { StepWidgetContent(data) } }
    }
}

@Composable
fun StepWidgetContent(data: WidgetData) {
    val wide = LocalSize.current.width >= MEDIUM_WIDGET.width
    val context = LocalContext.current
    Box(
        modifier = GlanceModifier
            .fillMaxSize()
            .appWidgetBackground()
            .background(GlanceTheme.colors.widgetBackground)
            .cornerRadius(28.dp)
            .clickable(actionStartActivity(Intent(context, MainActivity::class.java)))
            .padding(12.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (wide) WideLayout(data) else CompactLayout(data)
    }
}

@Composable
private fun Ring(data: WidgetData, modifier: GlanceModifier) {
    val context = LocalContext.current
    val track = GlanceTheme.colors.secondaryContainer.getColor(context).toArgb()
    val progress = GlanceTheme.colors.primary.getColor(context).toArgb()
    Image(
        provider = ImageProvider(RingRenderer.render(data.progress, track, progress)),
        contentDescription = "Daily goal progress",
        modifier = modifier,
    )
}

@Composable
private fun CompactLayout(data: WidgetData) {
    Box(contentAlignment = Alignment.Center, modifier = GlanceModifier.fillMaxSize()) {
        Ring(data, GlanceModifier.fillMaxSize())
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                Formatters.steps(data.steps),
                style = TextStyle(color = GlanceTheme.colors.onSurface, fontSize = 20.sp, fontWeight = FontWeight.Bold),
            )
            Text("steps", style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant, fontSize = 11.sp))
        }
    }
}

@Composable
private fun WideLayout(data: WidgetData) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = GlanceModifier.fillMaxSize()) {
        Ring(data, GlanceModifier.size(88.dp))
        Spacer(GlanceModifier.width(16.dp))
        Column {
            Text(
                Formatters.steps(data.steps),
                style = TextStyle(color = GlanceTheme.colors.onSurface, fontSize = 30.sp, fontWeight = FontWeight.Bold),
            )
            Text(
                "of ${Formatters.steps(data.goal)} steps",
                style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant, fontSize = 12.sp),
            )
            Spacer(GlanceModifier.size(6.dp))
            Row {
                Text(
                    "${Formatters.kilometers(data.distanceMeters)} km",
                    style = TextStyle(color = GlanceTheme.colors.primary, fontSize = 14.sp, fontWeight = FontWeight.Medium),
                )
                Spacer(GlanceModifier.width(14.dp))
                Text(
                    "${data.activeKcal.toInt()} kcal",
                    style = TextStyle(color = GlanceTheme.colors.tertiary, fontSize = 14.sp, fontWeight = FontWeight.Medium),
                )
            }
        }
    }
}
