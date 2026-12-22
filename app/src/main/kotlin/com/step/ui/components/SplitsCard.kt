package com.step.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.step.domain.Formatters
import com.step.domain.Split
import com.step.ui.theme.LocalStepColors

object SplitMath {
    const val COLLAPSED = 5
    private const val MAX_FRACTION = 0.92f

    fun fraction(split: Split, longestMillis: Long): Float =
        if (longestMillis <= 0) 0f else split.durationMillis.toFloat() / longestMillis * MAX_FRACTION

    fun fastest(splits: List<Split>): Split? =
        splits.filter { it.complete }.takeIf { it.size >= 2 }?.minByOrNull { it.durationMillis }

    fun averageMillisPerKm(splits: List<Split>): Long {
        val meters = splits.sumOf { it.distanceMeters }
        return if (meters <= 0.0) 0 else (splits.sumOf { it.durationMillis } * 1000.0 / meters).toLong()
    }

    fun collapsible(count: Int): Boolean = count > COLLAPSED + 1
}

@Composable
fun SplitsCard(splits: List<Split>) {
    var all by rememberSaveable { mutableStateOf(false) }
    val tick = rememberTick()
    val collapsible = SplitMath.collapsible(splits.size)
    val longest = splits.maxOfOrNull { it.durationMillis } ?: 0
    val fastest = SplitMath.fastest(splits)
    SectionCard("Time per km", caption = "${Formatters.pace(SplitMath.averageMillisPerKm(splits))} /km average") {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            (if (collapsible && !all) splits.take(SplitMath.COLLAPSED) else splits).forEach {
                SplitRow(it, SplitMath.fraction(it, longest), it == fastest)
            }
        }
        if (collapsible) {
            Button(
                onClick = { tick(); all = !all },
                modifier = Modifier.fillMaxWidth().height(48.dp),
                colors = ButtonDefaults.buttonColors(MaterialTheme.colorScheme.surfaceContainerHigh, MaterialTheme.colorScheme.onSurface),
            ) {
                Text(if (all) "Show fewer" else "Show all ${splits.size}", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun SplitRow(split: Split, fraction: Float, isFastest: Boolean) {
    val scheme = MaterialTheme.colorScheme
    val width by animateFloatAsState(fraction, MaterialTheme.motionScheme.defaultSpatialSpec(), label = "split")
    val fill = when {
        isFastest -> scheme.tertiary
        split.complete -> scheme.primary
        else -> LocalStepColors.current.accentMid
    }
    val timeColor = if (isFastest) scheme.tertiary else scheme.onSurface
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            if (split.complete) "Km ${split.index}" else "${Formatters.kilometers(split.distanceMeters)} km",
            Modifier.width(56.dp),
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 1,
        )
        Box(Modifier.weight(1f).height(16.dp).clip(CircleShape).background(scheme.surfaceContainerHighest)) {
            Box(Modifier.fillMaxWidth(width.coerceIn(0.05f, 1f)).fillMaxHeight().background(fill, CircleShape))
        }
        Row(Modifier.width(66.dp), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
            if (isFastest) Icon(Icons.Filled.Bolt, contentDescription = "Fastest", tint = timeColor, modifier = Modifier.size(16.dp))
            Text(
                Formatters.clock(split.durationMillis),
                color = timeColor,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
            )
        }
    }
}
