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
import androidx.glance.unit.ColorProvider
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
        val appearance = container.profiles.appearance.first()
        provideContent { StepWidgetTheme(appearance) { StepWidgetContent(data) } }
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
            .background(GlanceTheme.colors.background)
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
    val colors = GlanceTheme.colors
    Image(
        provider = ImageProvider(
            RingRenderer.render(
                data.progress,
                data.overflow,
                colors.surfaceVariant.getColor(context).toArgb(),
                colors.primary.getColor(context).toArgb(),
                colors.tertiary.getColor(context).toArgb(),
            )
        ),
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
                style = TextStyle(color = GlanceTheme.colors.onSurface, fontSize = 22.sp, fontWeight = FontWeight.Bold),
            )
            Text("steps", style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant, fontSize = 11.sp))
        }
    }
}

@Composable
private fun WideLayout(data: WidgetData) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = GlanceModifier.fillMaxSize()) {
        Box(contentAlignment = Alignment.Center, modifier = GlanceModifier.size(88.dp)) {
            Ring(data, GlanceModifier.fillMaxSize())
            Text(
                "${data.percent}%",
                style = TextStyle(color = GlanceTheme.colors.onSurface, fontSize = 16.sp, fontWeight = FontWeight.Bold),
            )
        }
        Spacer(GlanceModifier.width(16.dp))
        Column {
            Text(
                Formatters.steps(data.steps),
                style = TextStyle(color = GlanceTheme.colors.onSurface, fontSize = 30.sp, fontWeight = FontWeight.Bold),
            )
            Text(
                if (data.reached) "Goal reached" else "of ${Formatters.steps(data.goal)} steps",
                style = TextStyle(
                    color = if (data.reached) GlanceTheme.colors.primary else GlanceTheme.colors.onSurfaceVariant,
                    fontSize = 12.sp,
                    fontWeight = if (data.reached) FontWeight.Bold else FontWeight.Normal,
                ),
            )
            Spacer(GlanceModifier.size(8.dp))
            Row {
                Pill("${Formatters.kilometers(data.distanceMeters)} km", GlanceTheme.colors.primaryContainer, GlanceTheme.colors.onPrimaryContainer)
                Spacer(GlanceModifier.width(8.dp))
                Pill("${data.activeKcal.toInt()} kcal", GlanceTheme.colors.tertiaryContainer, GlanceTheme.colors.onTertiaryContainer)
            }
        }
    }
}

@Composable
private fun Pill(text: String, container: ColorProvider, content: ColorProvider) {
    Box(
        modifier = GlanceModifier.background(container).cornerRadius(12.dp).padding(horizontal = 9.dp, vertical = 4.dp),
    ) {
        Text(text, style = TextStyle(color = content, fontSize = 12.sp, fontWeight = FontWeight.Medium))
    }
}
