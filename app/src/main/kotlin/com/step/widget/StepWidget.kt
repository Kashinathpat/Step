package com.step.widget

import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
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
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.step.MainActivity
import com.step.R
import com.step.StepApp
import com.step.domain.Formatters
import com.step.domain.WidgetOptions
import kotlinx.coroutines.flow.first
import java.util.Locale

class StepWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val container = (context.applicationContext as StepApp).container
        val stats = container.steps.observeToday().first()
        val hourly = container.steps.observeTodayHourly().first()
        val goal = container.profiles.current().dailyGoal
        val data = WidgetData.from(stats, goal, hourly)
        val appearance = container.profiles.appearance.first()
        val options = container.profiles.widgetOptions.first()
        val night = context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
        val palette = WidgetPalettes.resolve(context, appearance, night)
        provideContent { StepWidgetContent(data, palette, options) }
    }
}

private object Dimens {
    const val HORIZON_CORNER = 28f
    const val OVERVIEW_CORNER = 30f
    const val POCKET_CORNER = 28f
}

@Composable
fun StepWidgetContent(data: WidgetData, palette: WidgetPalette, options: WidgetOptions = WidgetOptions()) {
    val size = LocalSize.current
    val context = LocalContext.current
    val density = context.resources.displayMetrics.density
    val layout = WidgetLayout.forSize(size)
    val widthPx = (size.width.value * density).toInt()
    val heightPx = (size.height.value * density).toInt()
    val background = remember(layout, widthPx, heightPx, data.progress, data.overflow, palette) {
        when (layout) {
            WidgetLayout.PILL -> TideRenderer.horizontal(widthPx, heightPx, density, size.height.value / 2f, data.progress, data.overflow, palette)
            WidgetLayout.POCKET -> TideRenderer.vertical(widthPx, heightPx, density, Dimens.POCKET_CORNER, data.progress, data.overflow, palette)
            WidgetLayout.HORIZON -> TideRenderer.vertical(widthPx, heightPx, density, Dimens.HORIZON_CORNER, data.progress, data.overflow, palette)
            WidgetLayout.OVERVIEW -> TideRenderer.vertical(widthPx, heightPx, density, Dimens.OVERVIEW_CORNER, data.progress, data.overflow, palette)
        }
    }
    Box(
        modifier = GlanceModifier
            .fillMaxSize()
            .appWidgetBackground()
            .clickable(actionStartActivity(openToday(context))),
    ) {
        Image(
            provider = ImageProvider(background),
            contentDescription = null,
            modifier = GlanceModifier.fillMaxSize(),
            contentScale = ContentScale.FillBounds,
        )
        when (layout) {
            WidgetLayout.POCKET -> Pocket(data, palette, options, size)
            WidgetLayout.PILL -> SlimLayout(data, palette, options)
            WidgetLayout.HORIZON -> Horizon(data, palette, options, density)
            WidgetLayout.OVERVIEW -> Overview(data, palette, options, size, density)
        }
    }
}

private fun openToday(context: Context) = Intent(context, MainActivity::class.java).apply {
    action = Intent.ACTION_MAIN
    addCategory(Intent.CATEGORY_LAUNCHER)
}

private fun openWalk(context: Context) = Intent(context, MainActivity::class.java).apply {
    action = MainActivity.ACTION_OPEN_WALK
}

private fun color(value: Int) = ColorProvider(Color(value))

private fun text(value: Int, size: Float, weight: FontWeight = FontWeight.Bold, align: TextAlign? = null) =
    TextStyle(color = color(value), fontSize = size.sp, fontWeight = weight, textAlign = align)

@Composable
private fun Badge(data: WidgetData, palette: WidgetPalette, detail: Boolean) {
    val overflow = data.overflowSteps > 0
    val background = if (overflow) palette.secondaryContainer else palette.pillGlass
    val foreground = if (overflow) palette.onSecondaryContainer else palette.textPrimary
    val label = when {
        !overflow -> "${data.percent}%"
        detail -> "${data.percent}% \u00B7 +${Formatters.steps(data.overflowSteps)}"
        else -> "${data.percent}%"
    }
    Row(
        modifier = GlanceModifier.background(color(background)).cornerRadius(11.dp).padding(horizontal = 8.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (overflow) {
            Image(ImageProvider(R.drawable.ic_widget_spark), null, GlanceModifier.size(10.dp), colorFilter = ColorFilter.tint(color(foreground)))
            Spacer(GlanceModifier.width(4.dp))
        }
        Text(label, style = text(foreground, 11f, FontWeight.Bold))
    }
}

@Composable
private fun Pill(label: String, background: Int, foreground: Int, icon: Int? = null) {
    Row(
        modifier = GlanceModifier.background(color(background)).cornerRadius(12.dp).padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Image(ImageProvider(icon), null, GlanceModifier.size(12.dp), colorFilter = ColorFilter.tint(color(foreground)))
            Spacer(GlanceModifier.width(4.dp))
        }
        Text(label, style = text(foreground, 11f, FontWeight.Medium))
    }
}

@Composable
private fun WalkButton(palette: WidgetPalette, options: WidgetOptions, size: Int) {
    if (!options.walkButton) return
    val context = LocalContext.current
    Box(
        modifier = GlanceModifier
            .size(size.dp)
            .background(color(palette.primaryContainer))
            .cornerRadius((size / 2).dp)
            .clickable(actionStartActivity(openWalk(context))),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            ImageProvider(R.drawable.ic_widget_walk),
            "Open walk",
            GlanceModifier.size((size * 0.5f).dp),
            colorFilter = ColorFilter.tint(color(palette.onPrimaryContainer)),
        )
    }
}

@Composable
private fun Horizon(data: WidgetData, palette: WidgetPalette, options: WidgetOptions, density: Float) {
    val pulse = remember(data.hourly, data.overflowSteps, palette) {
        PulseRenderer.render(
            PulseRenderer.bucket(data.hourly, 12), (PULSE_WIDTH * density).toInt(), (PULSE_HEIGHT * density).toInt(),
            density, 3f, data.overflowSteps > 0, palette,
        )
    }
    Column(GlanceModifier.fillMaxSize().padding(horizontal = 15.dp, vertical = 13.dp)) {
        Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Badge(data, palette, detail = true)
            Spacer(GlanceModifier.width(7.dp))
            Text("Today", style = text(palette.textSecondary, 11.5f))
            Spacer(GlanceModifier.defaultWeight())
            WalkButton(palette, options, 32)
        }
        Spacer(GlanceModifier.defaultWeight())
        Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
            Text(Formatters.steps(data.steps), style = text(palette.textPrimary, 36f, FontWeight.Bold))
            Spacer(GlanceModifier.width(6.dp))
            Text("of ${Formatters.steps(data.goal)}", modifier = GlanceModifier.padding(bottom = 5.dp), style = text(palette.textSecondary, 12f, FontWeight.Medium))
            Spacer(GlanceModifier.defaultWeight())
            if (options.pulseStrip) {
                Column(horizontalAlignment = Alignment.End) {
                    Image(ImageProvider(pulse), "Hourly steps", GlanceModifier.size(PULSE_WIDTH.dp, PULSE_HEIGHT.dp))
                    Text("Hourly pulse", style = text(palette.textSecondary, 9f))
                }
            }
        }
        Spacer(GlanceModifier.defaultWeight())
        Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Pill("${Formatters.kilometers(data.distanceMeters)} km", palette.primaryContainer, palette.onPrimaryContainer, R.drawable.ic_widget_walk)
            Spacer(GlanceModifier.width(6.dp))
            Pill("${data.activeKcal.toInt()} kcal", palette.secondaryContainer, palette.onSecondaryContainer, R.drawable.ic_widget_flame)
            Spacer(GlanceModifier.defaultWeight())
            Text(data.activeTime, style = text(palette.textSecondary, 11.5f))
        }
    }
}

@Composable
private fun Pocket(data: WidgetData, palette: WidgetPalette, options: WidgetOptions, size: DpSize) {
    val tall = size.height.value >= POCKET_FULL_HEIGHT_DP
    Column(GlanceModifier.fillMaxSize().padding(12.dp)) {
        Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Badge(data, palette, detail = false)
            Spacer(GlanceModifier.defaultWeight())
            WalkButton(palette, options, 28)
        }
        Spacer(GlanceModifier.defaultWeight())
        Text(Formatters.steps(data.steps), style = text(palette.textPrimary, 30f))
        Text("/ ${goalShort(data.goal)} steps", style = text(palette.textSecondary, 11f, FontWeight.Medium))
        if (tall) {
            Spacer(GlanceModifier.height(8.dp))
            Box(
                GlanceModifier.fillMaxWidth().background(color(palette.pillGlass)).cornerRadius(12.dp).padding(horizontal = 8.dp, vertical = 5.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    "${Formatters.kilometers(data.distanceMeters)} km \u00B7 ${data.activeKcal.toInt()} kcal",
                    style = text(palette.textPrimary, 10.5f, align = TextAlign.Center),
                )
            }
        }
    }
}

@Composable
private fun SlimLayout(data: WidgetData, palette: WidgetPalette, options: WidgetOptions) {
    Row(GlanceModifier.fillMaxSize().padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        if (options.walkButton) {
            WalkButton(palette, options, 38)
            Spacer(GlanceModifier.width(10.dp))
        }
        Column {
            Text(Formatters.steps(data.steps), style = text(palette.textPrimary, 21f))
            Text("/ ${goalShort(data.goal)} steps", style = text(palette.textSecondary, 10.5f, FontWeight.Medium))
        }
        Spacer(GlanceModifier.defaultWeight())
        Pill("${oneDecimalKm(data.distanceMeters)} km", palette.primaryContainer, palette.onPrimaryContainer)
        Spacer(GlanceModifier.width(5.dp))
        Pill("${data.activeKcal.toInt()}", palette.secondaryContainer, palette.onSecondaryContainer)
        Spacer(GlanceModifier.width(5.dp))
        Badge(data, palette, detail = false)
    }
}

@Composable
private fun Overview(data: WidgetData, palette: WidgetPalette, options: WidgetOptions, size: DpSize, density: Float) {
    val barsWidth = size.width.value - 2 * OVERVIEW_PADDING_H - 2 * CARD_PADDING_H
    val pulse = remember(data.hourly, data.overflowSteps, palette, barsWidth) {
        PulseRenderer.render(
            data.hourly, (barsWidth * density).toInt(), (OVERVIEW_PULSE_HEIGHT * density).toInt(),
            density, 2.5f, data.overflowSteps > 0, palette,
        )
    }
    Column(GlanceModifier.fillMaxSize().padding(horizontal = OVERVIEW_PADDING_H.dp, vertical = 14.dp)) {
        Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Today", style = text(palette.textPrimary, 12f, FontWeight.Bold))
            Spacer(GlanceModifier.width(7.dp))
            Badge(data, palette, detail = true)
            Spacer(GlanceModifier.defaultWeight())
            WalkButton(palette, options, 30)
        }
        Spacer(GlanceModifier.height(6.dp))
        Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
            Text(Formatters.steps(data.steps), style = text(palette.textPrimary, 32f))
            Spacer(GlanceModifier.width(6.dp))
            Text("/ ${Formatters.steps(data.goal)}", modifier = GlanceModifier.padding(bottom = 4.dp), style = text(palette.textSecondary, 12f, FontWeight.Medium))
        }
        Spacer(GlanceModifier.height(8.dp))
        Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Pill("${Formatters.kilometers(data.distanceMeters)} km", palette.primaryContainer, palette.onPrimaryContainer)
            Spacer(GlanceModifier.width(6.dp))
            Pill("${data.activeKcal.toInt()} kcal", palette.secondaryContainer, palette.onSecondaryContainer)
            Spacer(GlanceModifier.width(6.dp))
            Pill(data.activeTime, palette.pillGlass, palette.textPrimary)
        }
        Spacer(GlanceModifier.defaultWeight())
        Column(
            GlanceModifier.fillMaxWidth().background(color(palette.elevated)).cornerRadius(18.dp).padding(horizontal = CARD_PADDING_H.dp, vertical = 10.dp),
        ) {
            Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Steps by hour", style = text(palette.textPrimary, 11f))
                Spacer(GlanceModifier.defaultWeight())
                data.peakHour?.let { Text("Peak %02d:00".format(it), style = text(palette.primary, 10f)) }
            }
            Spacer(GlanceModifier.height(6.dp))
            Image(ImageProvider(pulse), "Steps by hour", GlanceModifier.size(barsWidth.dp, OVERVIEW_PULSE_HEIGHT.dp))
            Spacer(GlanceModifier.height(4.dp))
            Row(GlanceModifier.fillMaxWidth()) {
                listOf("00", "06", "12", "18", "23").forEachIndexed { index, label ->
                    if (index > 0) Spacer(GlanceModifier.defaultWeight())
                    Text(label, style = text(palette.textSecondary, 9f, FontWeight.Medium))
                }
            }
        }
    }
}

private fun oneDecimalKm(meters: Double): String = String.format(Locale.getDefault(), "%.1f", meters / 1000)

private fun goalShort(goal: Int): String = if (goal % 1000 == 0) "${goal / 1000}k" else Formatters.steps(goal)

private const val PULSE_WIDTH = 92
private const val PULSE_HEIGHT = 26
private const val OVERVIEW_PULSE_HEIGHT = 36
private const val OVERVIEW_PADDING_H = 15
private const val CARD_PADDING_H = 12
private const val POCKET_FULL_HEIGHT_DP = 130
