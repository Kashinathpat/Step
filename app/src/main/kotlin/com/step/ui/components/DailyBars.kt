package com.step.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.step.domain.Formatters
import com.step.domain.GoalProgress
import com.step.ui.theme.LocalStepColors
import kotlin.math.max

data class DayBar(val steps: Int, val label: String, val description: String, val enabled: Boolean = true)

object DailyBarsMath {
    fun scaleMax(steps: List<Int>, goal: Int): Float = max(1f, max(goal * 1.12f, (steps.maxOrNull() ?: 0).toFloat()) * 1.04f)
}

private val ChartHeight = 212.dp
private val LabelHeight = 28.dp
private val LabelGap = 8.dp

@Composable
fun DailyBars(bars: List<DayBar>, goal: Int, selected: Int, onSelect: (Int) -> Unit, wide: Boolean, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val tick = rememberTick()
    val scaleMax = DailyBarsMath.scaleMax(bars.map { it.steps }, goal)
    val goalFraction = goal / scaleMax
    Box(modifier.fillMaxWidth().height(ChartHeight + LabelGap + LabelHeight)) {
        if (goal > 0) {
            Box(
                Modifier.fillMaxWidth().height(ChartHeight).drawBehind {
                    val y = size.height * (1f - goalFraction)
                    val dash = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 5.dp.toPx()))
                    drawLine(scheme.outline, Offset(0f, y), Offset(size.width, y), 1.5.dp.toPx(), pathEffect = dash)
                }
            )
        }
        Row(Modifier.fillMaxSize().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(if (wide) 8.dp else 3.dp)) {
            bars.forEachIndexed { index, bar ->
                Bar(bar, bar.steps / scaleMax, GoalProgress(bar.steps, goal).reached, index == selected, wide) {
                    if (index != selected) tick()
                    onSelect(index)
                }
            }
        }
        if (goal > 0) {
            Text(
                "Goal ${Formatters.steps(goal)}",
                Modifier
                    .align(if (wide) Alignment.TopStart else Alignment.TopEnd)
                    .offset(y = ChartHeight * (1f - goalFraction) - 28.dp)
                    .background(scheme.inverseSurface, CircleShape)
                    .padding(horizontal = 9.dp, vertical = 3.dp),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = scheme.inverseOnSurface,
            )
        }
    }
}

@Composable
private fun RowScope.Bar(bar: DayBar, fraction: Float, met: Boolean, selected: Boolean, wide: Boolean, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val height = animateFloatAsState(fraction, motion.defaultSpatialSpec(), label = "barHeight")
    val corner by animateDpAsState(if (wide) (if (selected) 24.dp else 12.dp) else (if (selected) 6.dp else 4.dp), motion.fastSpatialSpec(), label = "barCorner")
    val color by animateColorAsState(
        when {
            selected -> scheme.primary
            met -> LocalStepColors.current.accentMid
            else -> scheme.surfaceContainerHighest
        },
        motion.defaultEffectsSpec(),
        label = "barColor",
    )
    Column(
        Modifier
            .weight(1f)
            .fillMaxHeight()
            .selectable(
                selected = selected,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                enabled = bar.enabled,
                role = Role.Button,
                onClick = onClick,
            )
            .semantics { contentDescription = bar.description },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(LabelGap),
    ) {
        Box(
            Modifier.fillMaxWidth().height(ChartHeight).drawBehind {
                val h = (size.height * height.value).coerceIn(6.dp.toPx(), size.height)
                val r = corner.toPx().coerceIn(0f, minOf(size.width, h) / 2)
                drawRoundRect(color, Offset(0f, size.height - h), Size(size.width, h), CornerRadius(r))
            }
        )
        val pill = wide && selected
        Box(
            Modifier
                .height(LabelHeight)
                .background(if (pill) scheme.primary else Color.Transparent, CircleShape)
                .padding(horizontal = if (wide) 6.dp else 0.dp)
                .clearAndSetSemantics { },
            contentAlignment = Alignment.Center,
        ) {
            Text(
                bar.label,
                Modifier.wrapContentSize(unbounded = true),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = when {
                    pill -> scheme.onPrimary
                    selected -> scheme.primary
                    else -> scheme.onSurfaceVariant
                },
                maxLines = 1,
            )
        }
    }
}
