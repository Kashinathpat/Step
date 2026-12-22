package com.step.ui.history

import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.step.domain.Formatters
import com.step.domain.HistorySummary
import com.step.domain.Period
import com.step.ui.components.CardSurface
import com.step.ui.components.DailyBars
import com.step.ui.components.MonthHeatmap
import com.step.ui.components.MorphCard
import com.step.ui.components.RoundIconButton
import com.step.ui.components.SegmentedButtons
import com.step.ui.components.rememberTick
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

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
        state.summary?.let {
            TotalsGrid(it)
            HighlightStrip(it, onOpenDay)
        }
        ChartCard(state, onOpenDay)
    }
}

@Composable
private fun PeriodNavigator(state: HistoryState, onPrevious: () -> Unit, onNext: () -> Unit) {
    val locale = LocalConfiguration.current.locales[0]
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 18.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RoundIconButton(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Previous", onPrevious)
        Text(rangeLabel(state, locale), style = MaterialTheme.typography.titleMedium)
        RoundIconButton(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Next", onNext, enabled = state.canGoNext)
    }
}

fun rangeLabel(state: HistoryState, locale: Locale = Locale.getDefault()): String {
    val range = state.range
    return when (state.period) {
        Period.MONTH -> range.start.format(DateTimeFormatter.ofPattern("MMMM yyyy", locale))
        Period.WEEK -> {
            val start = range.start.format(DateTimeFormatter.ofPattern("d MMM", locale))
            val end = range.end.format(DateTimeFormatter.ofPattern("d MMM", locale))
            "$start - $end"
        }
    }
}

@Composable
private fun TotalsGrid(summary: HistorySummary) {
    Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            TotalTile("Steps", Formatters.steps(summary.totalSteps), "", "Avg ${Formatters.steps(summary.averageSteps)} /d", Modifier.weight(1f))
            TotalTile(
                "Distance", "%.1f".format(summary.totalDistanceMeters / 1000), "km",
                "Avg %.1f km /d".format(summary.averageDistanceMeters / 1000), Modifier.weight(1f),
            )
        }
        Row(Modifier.height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            TotalTile(
                "Calories", Formatters.steps(summary.totalKcal.toInt()), "kcal",
                "Avg ${Formatters.steps(summary.averageKcal.toInt())} /d", Modifier.weight(1f),
            )
            TotalTile(
                "Time", Formatters.duration(summary.totalActiveMillis), "",
                "Avg ${Formatters.duration(summary.averageActiveMillis)} /d", Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun TotalTile(label: String, value: String, unit: String, average: String, modifier: Modifier) {
    val scheme = MaterialTheme.colorScheme
    MorphCard(modifier = modifier.semantics(mergeDescendants = true) { contentDescription = "$label $value $unit".trim() }) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant)
        Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(value, style = MaterialTheme.typography.headlineMedium)
            if (unit.isNotEmpty()) {
                Text(unit, Modifier.padding(bottom = 3.dp), style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant)
            }
        }
        Text(
            average,
            Modifier.padding(top = 6.dp).background(scheme.surfaceContainerHigh, CircleShape).padding(horizontal = 8.dp, vertical = 3.dp),
            style = MaterialTheme.typography.labelSmall,
            color = scheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun HighlightStrip(summary: HistorySummary, onOpenDay: (LocalDate) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val locale = LocalConfiguration.current.locales[0]
    val best = summary.bestDay
    Row(Modifier.padding(horizontal = 16.dp).height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        MorphCard(
            modifier = Modifier.weight(1f),
            onClick = best?.let { { onOpenDay(it.date) } },
            restRadius = 20.dp,
            pressedRadius = 14.dp,
            contentPadding = PaddingValues(horizontal = 13.dp, vertical = 11.dp),
        ) {
            HighlightRow(
                Icons.Filled.EmojiEvents, scheme.tertiaryContainer, scheme.onTertiaryContainer,
                "Best day" + (best?.let { " \u00B7 ${it.date.dayOfWeek.getDisplayName(TextStyle.SHORT, locale)}" } ?: ""),
                best?.let { Formatters.steps(it.stats.steps) } ?: "-",
            )
        }
        MorphCard(
            modifier = Modifier.weight(1f),
            restRadius = 20.dp,
            contentPadding = PaddingValues(horizontal = 13.dp, vertical = 11.dp),
        ) {
            HighlightRow(
                Icons.Filled.Check, scheme.primaryContainer, scheme.onPrimaryContainer,
                "Goal reached", "${summary.goalDays}/${summary.countedDays} days",
            )
        }
    }
}

@Composable
private fun HighlightRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    chip: Color,
    chipContent: Color,
    label: String,
    value: String,
) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(Modifier.size(30.dp).background(chip, RoundedCornerShape(11.dp)), contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = null, tint = chipContent, modifier = Modifier.size(17.dp))
        }
        Column {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
        }
    }
}

@Composable
private fun ChartCard(state: HistoryState, onOpenDay: (LocalDate) -> Unit) {
    val locale = LocalConfiguration.current.locales[0]
    val tick = rememberTick()
    val days = state.days
    var selected by remember(state.range) { mutableIntStateOf(-1) }
    var heatmap by rememberSaveable { mutableStateOf(false) }
    val defaultIndex = days.indexOfLast { !it.date.isAfter(state.today) }.coerceAtLeast(0)
    val pick = if (selected in days.indices) selected else defaultIndex
    val day = days.getOrNull(pick)
    CardSurface {
        if (day == null) {
            Text("No data for this period.", style = MaterialTheme.typography.titleMedium)
            return@CardSurface
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(dayLabel(day.date, locale), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    "${Formatters.steps(day.stats.steps)} steps \u00B7 ${Formatters.kilometers(day.stats.distanceMeters, locale)} km",
                    style = MaterialTheme.typography.titleMedium,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                if (state.period == Period.MONTH) {
                    Surface(
                        onClick = { tick(); heatmap = !heatmap },
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    ) {
                        Text(
                            if (heatmap) "Bars" else "Heatmap",
                            Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                }
                Button(
                    onClick = { tick(); onOpenDay(day.date) },
                    contentPadding = PaddingValues(start = 12.dp, end = 10.dp, top = 6.dp, bottom = 6.dp),
                ) {
                    Text("Details", style = MaterialTheme.typography.labelMedium)
                    Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.padding(start = 4.dp).size(14.dp))
                }
            }
        }
        if (state.period == Period.MONTH && heatmap) {
            MonthHeatmap(days, state.goal, pick, { selected = it }, state.firstDayOfWeek, locale)
        } else {
            DailyBars(
                values = days.map { it.stats.steps },
                labels = chartLabels(state, locale),
                goal = state.goal,
                selected = pick,
                onSelect = { selected = it },
                contentDescription = "Daily steps chart, ${Formatters.steps(days.sumOf { it.stats.steps })} steps in this period",
            )
        }
    }
}

fun dayLabel(date: LocalDate, locale: Locale = Locale.getDefault()): String =
    date.format(DateTimeFormatter.ofPattern("EEE, d MMM", locale))

fun chartLabels(state: HistoryState, locale: Locale = Locale.getDefault()): List<String> =
    state.days.map { day ->
        when (state.period) {
            Period.WEEK -> day.date.dayOfWeek.getDisplayName(TextStyle.SHORT, locale)
            Period.MONTH -> {
                val d = day.date.dayOfMonth
                if (d == 1 || d % 5 == 0) d.toString() else ""
            }
        }
    }
