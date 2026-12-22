package com.step.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.step.domain.Formatters
import com.step.domain.Split
import kotlin.math.max

object LadderMath {
    private const val MIN_SCALE_SECONDS = 720L
    private const val MIN_FRACTION = 0.38f
    private const val MAX_FRACTION = 0.98f
    const val PARTIAL_FRACTION = 0.34f

    fun scaleMillis(splits: List<Split>): Long =
        max(MIN_SCALE_SECONDS * 1000, splits.filter { it.complete }.maxOfOrNull { it.durationMillis } ?: 0L)

    fun fraction(split: Split, scaleMillis: Long): Float =
        if (!split.complete) PARTIAL_FRACTION
        else max(MIN_FRACTION, split.durationMillis.toFloat() / scaleMillis * MAX_FRACTION).coerceAtMost(MAX_FRACTION)

    fun fastest(splits: List<Split>): Split? =
        splits.filter { it.complete }.takeIf { it.size >= 2 }?.minByOrNull { it.durationMillis }

    fun trend(splits: List<Split>): List<Float> {
        val seconds = splits.filter { it.complete }.map { it.durationMillis / 1000f }
        if (seconds.size < 2) return emptyList()
        val low = seconds.min()
        val range = (seconds.max() - low).takeIf { it > 0f } ?: 1f
        return seconds.map { (it - low) / range }
    }
}

@Composable
fun SplitsCard(splits: List<Split>) {
    var selected by rememberSaveable { mutableIntStateOf(-1) }
    val tick = rememberTick()
    val trend = LadderMath.trend(splits)
    SectionCard(
        title = "Time per km",
        subtitle = if (splits.isEmpty()) null else "Fastest split highlighted",
        trailing = if (trend.isEmpty()) null else ({ TrendLine(trend) }),
    ) {
        if (splits.isEmpty()) {
            Text(
                "Walk a full kilometer to see your split times.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            return@SectionCard
        }
        val scale = LadderMath.scaleMillis(splits)
        val fastest = LadderMath.fastest(splits)
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            splits.forEach { split ->
                SplitRow(
                    split = split,
                    fraction = LadderMath.fraction(split, scale),
                    isFastest = split == fastest,
                    selected = selected == split.index,
                    onClick = {
                        tick()
                        selected = if (selected == split.index) -1 else split.index
                    },
                )
            }
        }
    }
}

@Composable
private fun SplitRow(split: Split, fraction: Float, isFastest: Boolean, selected: Boolean, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val width by animateFloatAsState(fraction, MaterialTheme.motionScheme.slowSpatialSpec(), label = "split")
    val label = if (split.complete) "Km ${split.index}" else "${Formatters.kilometers(split.distanceMeters)} km"
    val time = Formatters.clock(split.durationMillis)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) scheme.surfaceContainerHigh else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(label, Modifier.width(56.dp), style = MaterialTheme.typography.labelLarge)
        Box(Modifier.weight(1f).height(18.dp).clip(CircleShape).background(scheme.surfaceContainerHigh)) {
            val fill = Modifier.fillMaxWidth(width.coerceIn(0.05f, 1f)).fillMaxHeight().clip(CircleShape)
            if (split.complete) {
                Box(fill.background(if (isFastest) scheme.tertiary else scheme.primary))
            } else {
                StripedFill(fill, scheme.primary, scheme.primaryContainer)
            }
        }
        Row(Modifier.width(72.dp), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
            if (isFastest) Icon(Icons.Filled.Bolt, contentDescription = "Fastest", tint = scheme.tertiary, modifier = Modifier.size(14.dp))
            Text(
                time,
                textAlign = TextAlign.End,
                color = if (isFastest) scheme.tertiary else scheme.onSurface,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.ExtraBold,
            )
        }
    }
}

@Composable
private fun StripedFill(modifier: Modifier, stripe: Color, base: Color) {
    Canvas(modifier) {
        drawRect(base)
        val step = 12.dp.toPx()
        var x = -size.height
        while (x < size.width) {
            drawLine(stripe, Offset(x, size.height), Offset(x + size.height, 0f), strokeWidth = 6.dp.toPx())
            x += step
        }
    }
}

@Composable
private fun TrendLine(points: List<Float>) {
    val color = MaterialTheme.colorScheme.primary
    Canvas(Modifier.size(width = 88.dp, height = 26.dp).semantics { contentDescription = "Split time trend" }) {
        val padX = 3.dp.toPx()
        val top = 3.dp.toPx()
        val usable = size.height - top * 2
        val path = Path()
        points.forEachIndexed { i, v ->
            val x = padX + i * (size.width - padX * 2) / (points.size - 1)
            val y = size.height - top - v * usable
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(path, color, style = Stroke(2.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}
