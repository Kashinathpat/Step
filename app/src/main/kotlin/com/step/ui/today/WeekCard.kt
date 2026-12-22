package com.step.ui.today

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.step.domain.DayTotal
import com.step.domain.Formatters
import com.step.domain.GoalProgress
import com.step.ui.components.SectionCard
import com.step.ui.components.rememberTick
import com.step.ui.theme.LobedShape
import java.time.LocalDate
import java.time.format.TextStyle

@Composable
fun WeekCard(week: List<DayTotal>, goal: Int, onOpenDay: (LocalDate) -> Unit) {
    val met = week.count { GoalProgress(it.stats.steps, goal).reached }
    SectionCard("Last ${week.size} days", caption = "$met of ${week.size} at goal") {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            week.forEachIndexed { index, day -> DayBadge(day, goal, index == week.lastIndex, onOpenDay) }
        }
    }
}

@Composable
private fun RowScope.DayBadge(day: DayTotal, goal: Int, isToday: Boolean, onOpenDay: (LocalDate) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val locale = LocalConfiguration.current.locales[0]
    val tick = rememberTick()
    val progress = GoalProgress(day.stats.steps, goal)
    val name = if (isToday) "Today" else day.date.dayOfWeek.getDisplayName(TextStyle.FULL, locale)
    Column(
        Modifier
            .weight(1f)
            .clip(RoundedCornerShape(16.dp))
            .clickable(role = Role.Button) { tick(); onOpenDay(day.date) }
            .semantics { contentDescription = "$name, ${Formatters.steps(day.stats.steps)} steps${if (progress.reached) ", goal reached" else ""}" }
            .padding(vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (progress.reached) {
            Box(Modifier.size(42.dp).background(scheme.primary, LobedShape.COOKIE), contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.Check, contentDescription = null, tint = scheme.onPrimary, modifier = Modifier.size(20.dp))
            }
        } else {
            Box(
                Modifier.size(42.dp).drawBehind {
                    val radius = size.minDimension * 0.42f
                    val stroke = Stroke(size.minDimension * 0.11f, cap = StrokeCap.Round)
                    drawCircle(scheme.surfaceContainerHighest, radius, style = stroke)
                    if (progress.steps > 0) {
                        val corner = Offset(center.x - radius, center.y - radius)
                        drawArc(scheme.primary, -90f, (progress.ratio * 360).toFloat(), false, corner, Size(radius * 2, radius * 2), style = stroke)
                    }
                }
            )
        }
        Text(
            if (isToday) "Today" else day.date.dayOfWeek.getDisplayName(TextStyle.SHORT, locale),
            Modifier.clearAndSetSemantics { },
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (isToday) FontWeight.Bold else FontWeight.Medium,
            color = if (isToday) scheme.onSurface else scheme.onSurfaceVariant,
            maxLines = 1,
            autoSize = TextAutoSize.StepBased(9.sp, 13.sp, 0.5.sp),
        )
    }
}
