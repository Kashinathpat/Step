package com.step.ui.history

import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.step.domain.DayTotal
import com.step.domain.Formatters
import com.step.domain.HistoryPeriods
import com.step.domain.HistorySummary
import com.step.domain.Period
import com.step.ui.components.CardSurface
import com.step.ui.components.DailyBars
import com.step.ui.components.DayBar
import com.step.ui.components.FitText
import com.step.ui.components.Metric
import com.step.ui.components.MetricGrid
import com.step.ui.components.MonthCalendar
import com.step.ui.components.RoundIconButton
import com.step.ui.components.SegmentedButtons
import com.step.ui.components.StatTile
import com.step.ui.components.TileColors
import com.step.ui.components.rememberTick
import com.step.ui.theme.LobedShape
import com.step.ui.theme.groupedShape
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.abs

const val HISTORY_CONTENT_TAG = "history-content"

@Composable
fun HistoryContent(
    state: HistoryState,
    onPeriodChange: (Period) -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onOpenDay: (LocalDate) -> Unit,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    val swipeThreshold = with(LocalDensity.current) { 80.dp.toPx() }
    Column(
        modifier
            .testTag(HISTORY_CONTENT_TAG)
            .pointerInput(state.range, state.canGoNext) {
                var total = 0f
                detectHorizontalDragGestures(
                    onDragStart = { total = 0f },
                    onDragEnd = {
                        if (total > swipeThreshold) onPrevious()
                        else if (total < -swipeThreshold && state.canGoNext) onNext()
                    },
                    onHorizontalDrag = { _, delta -> total += delta },
                )
            }
            .verticalScroll(rememberScrollState())
            .padding(contentPadding),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SegmentedButtons(
            options = listOf("Week", "Month"),
            selected = state.period.ordinal,
            onSelect = { onPeriodChange(Period.entries[it]) },
            modifier = Modifier.padding(horizontal = 16.dp),
        )
        PeriodNavigator(state, onPrevious, onNext)
        var picked by rememberSaveable(state.range) { mutableIntStateOf(-1) }
        val selected = if (picked in state.days.indices) picked else state.days.indexOfLast { !it.date.isAfter(state.today) }
        val day = state.days.getOrNull(selected)
        val summary = state.summary
        if (day == null || summary == null) {
            CardSurface { Text("No data for this period.", style = MaterialTheme.typography.titleMedium) }
        } else {
            PeriodCard(state, summary, selected) { picked = it }
            SelectedDayCard(day, onOpenDay)
            Totals(summary)
            Highlights(state, summary, onOpenDay)
        }
    }
}

@Composable
private fun PeriodNavigator(state: HistoryState, onPrevious: () -> Unit, onNext: () -> Unit) {
    val locale = LocalConfiguration.current.locales[0]
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RoundIconButton(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Previous", onPrevious, size = 48.dp)
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(rangeLabel(state, locale), style = MaterialTheme.typography.titleLarge)
            Text(offsetLabel(state), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        RoundIconButton(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Next", onNext, enabled = state.canGoNext, size = 48.dp)
    }
}

fun offsetLabel(state: HistoryState): String {
    val unit = if (state.period == Period.WEEK) "week" else "month"
    return when (state.offset) {
        0 -> "This $unit"
        1 -> "Last $unit"
        else -> "${state.offset} ${unit}s ago"
    }
}

fun rangeLabel(state: HistoryState, locale: Locale = Locale.getDefault()): String {
    val (start, end) = state.range
    fun LocalDate.text(pattern: String) = format(DateTimeFormatter.ofPattern(pattern, locale))
    return when {
        state.period == Period.MONTH -> start.text("MMMM yyyy")
        start.month == end.month -> "${start.dayOfMonth} \u2013 ${end.text("d MMM")}"
        else -> "${start.text("d MMM")} \u2013 ${end.text("d MMM")}"
    }
}

fun trendLabel(state: HistoryState, locale: Locale = Locale.getDefault()): String? {
    val summary = state.summary?.takeIf { it.finishedDays > 0 } ?: return null
    val percent = HistoryPeriods.trendPercent(summary.averageSteps, state.previousAverage) ?: return null
    val before = if (state.period == Period.WEEK) "week before" else state.range.start.minusMonths(1).month.getDisplayName(TextStyle.FULL_STANDALONE, locale)
    return "${if (percent < 0) "\u2212" else "+"}${abs(percent)}% on $before"
}

@Composable
private fun PeriodCard(state: HistoryState, summary: HistorySummary, selected: Int, onSelect: (Int) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val locale = LocalConfiguration.current.locales[0]
    val month = state.period == Period.MONTH
    var calendar by rememberSaveable { mutableStateOf(false) }
    val bars = remember(state, selected, locale) { dayBars(state, selected, locale) }
    CardSurface {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Column {
                Text(Formatters.steps(summary.averageSteps, locale), style = MaterialTheme.typography.displayMedium)
                Text(if (summary.todayLeftOut) "average a day, without today" else "average a day", style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
            }
            trendLabel(state, locale)?.let {
                val up = it.startsWith("+")
                Surface(
                    shape = CircleShape,
                    color = if (up) scheme.primaryContainer else scheme.surfaceContainerHigh,
                    contentColor = if (up) scheme.onPrimaryContainer else scheme.onSurface,
                ) {
                    FitText(it, MaterialTheme.typography.labelMedium, Modifier.padding(horizontal = 12.dp, vertical = 7.dp))
                }
            }
        }
        if (month && calendar) {
            MonthCalendar(state.days, bars, state.goal, selected, onSelect, state.firstDayOfWeek, locale)
        } else {
            DailyBars(bars, state.goal, selected, onSelect, wide = !month)
        }
        if (month) SegmentedButtons(listOf("Bars", "Calendar"), if (calendar) 1 else 0, { calendar = it == 1 }, Modifier.padding(top = 4.dp))
    }
}

fun dayBars(state: HistoryState, selected: Int, locale: Locale = Locale.getDefault()): List<DayBar> {
    val spoken = DateTimeFormatter.ofPattern("EEEE, d MMMM", locale)
    return state.days.mapIndexed { index, day ->
        val future = day.date.isAfter(state.today)
        val number = day.date.dayOfMonth
        val label = when {
            state.period == Period.WEEK -> day.date.dayOfWeek.getDisplayName(TextStyle.SHORT, locale)
            index == selected -> number.toString()
            abs(index - selected) > 1 && (number == 1 || number % 5 == 0) -> number.toString()
            else -> ""
        }
        val steps = if (future) "no data yet" else "${Formatters.steps(day.stats.steps, locale)} steps"
        DayBar(day.stats.steps, label, "${day.date.format(spoken)}, $steps", enabled = !future)
    }
}

@Composable
private fun SelectedDayCard(day: DayTotal, onOpenDay: (LocalDate) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val locale = LocalConfiguration.current.locales[0]
    val tick = rememberTick()
    CardSurface(color = scheme.tertiaryContainer) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(day.date.format(DateTimeFormatter.ofPattern("EEEE, d MMMM", locale)), style = MaterialTheme.typography.bodyMedium)
                FitText("${Formatters.steps(day.stats.steps, locale)} steps", MaterialTheme.typography.headlineLarge)
                Text(
                    "${Formatters.kilometers(day.stats.distanceMeters, locale)} km \u00B7 ${Formatters.steps(day.stats.activeKcal.toInt(), locale)} kcal",
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            Button(
                onClick = { tick(); onOpenDay(day.date) },
                modifier = Modifier.height(52.dp),
                colors = ButtonDefaults.buttonColors(scheme.tertiary, scheme.onTertiary),
                contentPadding = PaddingValues(horizontal = 20.dp),
            ) { Text("Details", style = MaterialTheme.typography.labelLarge) }
        }
    }
}

@Composable
private fun Totals(summary: HistorySummary) {
    val locale = LocalConfiguration.current.locales[0]
    fun count(value: Double) = Formatters.steps(value.toInt(), locale)
    MetricGrid(
        listOf(
            Metric(Formatters.steps(summary.totalSteps, locale), "${Formatters.steps(summary.averageSteps, locale)} a day", "Steps"),
            Metric(
                "${Formatters.kilometers(summary.totalDistanceMeters, locale)} km",
                "${Formatters.kilometers(summary.averageDistanceMeters, locale)} km a day", "Distance",
            ),
            Metric("${count(summary.totalKcal)} kcal", "${count(summary.averageKcal)} a day", "Calories"),
            Metric(Formatters.duration(summary.totalActiveMillis), "${Formatters.duration(summary.averageActiveMillis)} a day", "Active time"),
        ),
        Modifier.padding(horizontal = 16.dp),
    )
}

@Composable
private fun Highlights(state: HistoryState, summary: HistorySummary, onOpenDay: (LocalDate) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val locale = LocalConfiguration.current.locales[0]
    val colors = TileColors(scheme.secondaryContainer, scheme.onSecondaryContainer, scheme.primary, scheme.onPrimary)
    val best = summary.bestDay
    val bestName = best?.date?.let {
        if (state.period == Period.WEEK) it.dayOfWeek.getDisplayName(TextStyle.SHORT, locale) else it.format(DateTimeFormatter.ofPattern("d MMM", locale))
    }
    Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        StatTile(
            best?.let { Formatters.steps(it.stats.steps, locale) } ?: "\u2013", if (bestName == null) "best day" else "best, $bestName",
            Icons.Filled.EmojiEvents, LobedShape.SUNNY, colors, groupedShape(topStart = true, bottomStart = true), Modifier.weight(1f),
            onClick = best?.let { { onOpenDay(it.date) } },
        )
        StatTile("${summary.goalDays} of ${summary.countedDays}", "goal days", Icons.Filled.Check, LobedShape.COOKIE, colors, groupedShape(), Modifier.weight(1f))
        StatTile(
            if (summary.bestStreak == 1) "1 day" else "${summary.bestStreak} days", "best streak",
            Icons.Filled.LocalFireDepartment, LobedShape.FLOWER, colors, groupedShape(topEnd = true, bottomEnd = true), Modifier.weight(1f),
        )
    }
}
