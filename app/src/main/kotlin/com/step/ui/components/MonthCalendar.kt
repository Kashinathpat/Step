package com.step.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.step.domain.DayLevel
import com.step.domain.DayTotal
import com.step.domain.MonthGrid
import com.step.ui.theme.LobedShape
import java.time.DayOfWeek
import java.util.Locale

private class DayLook(val shape: Shape, val fill: Color, val content: Color)

@Composable
private fun DayLevel.look(): DayLook {
    val scheme = MaterialTheme.colorScheme
    return when (this) {
        DayLevel.MET -> DayLook(LobedShape.COOKIE, scheme.primary, scheme.onPrimary)
        DayLevel.OVER_HALF -> DayLook(CircleShape, scheme.primaryContainer, scheme.onPrimaryContainer)
        DayLevel.UNDER_HALF -> DayLook(CircleShape, scheme.surfaceContainerHighest, scheme.onSurface)
    }
}

@Composable
fun MonthCalendar(
    days: List<DayTotal>,
    bars: List<DayBar>,
    goal: Int,
    selected: Int,
    onSelect: (Int) -> Unit,
    firstDayOfWeek: DayOfWeek,
    locale: Locale,
    modifier: Modifier = Modifier,
) {
    val blanks = days.firstOrNull()?.let { MonthGrid.leadingBlanks(it.date, firstDayOfWeek) } ?: 0
    val cells: List<Int?> = List(blanks) { null } + days.indices
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(Modifier.fillMaxWidth().padding(bottom = 4.dp)) {
            MonthGrid.weekdayInitials(firstDayOfWeek, locale).forEach {
                Text(
                    it,
                    Modifier.weight(1f).clearAndSetSemantics { },
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            cells.chunked(7).forEach { week ->
                Row(Modifier.fillMaxWidth()) {
                    repeat(7) { slot ->
                        Box(Modifier.weight(1f).height(45.dp), contentAlignment = Alignment.Center) {
                            week.getOrNull(slot)?.let { i -> DayCell(days[i], bars[i], goal, i == selected) { onSelect(i) } }
                        }
                    }
                }
            }
        }
        Legend(Modifier.padding(top = 10.dp))
    }
}

@Composable
private fun DayCell(day: DayTotal, bar: DayBar, goal: Int, selected: Boolean, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val tick = rememberTick()
    val look = MonthGrid.level(day.stats.steps, goal).look()
    Box(
        Modifier
            .size(45.dp)
            .then(if (bar.enabled) Modifier.background(look.fill, look.shape) else Modifier)
            .then(if (selected) Modifier.border(2.5.dp, scheme.onSurface, look.shape) else Modifier)
            .selectable(
                selected = selected,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                enabled = bar.enabled,
                role = Role.Button,
                onClick = { tick(); onClick() },
            )
            .semantics { contentDescription = bar.description },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            day.date.dayOfMonth.toString(),
            Modifier.clearAndSetSemantics { },
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = if (bar.enabled) look.content else scheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun Legend(modifier: Modifier) {
    val labels = listOf(DayLevel.MET to "Goal met", DayLevel.OVER_HALF to "Over half", DayLevel.UNDER_HALF to "Under half")
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        labels.forEach { (level, label) ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                val look = level.look()
                Box(Modifier.size(16.dp).background(look.fill, look.shape))
                Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
