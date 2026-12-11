package com.step.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.step.ui.theme.card
import kotlin.math.roundToInt

@Composable
fun SlidingSegmented(
    options: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val tick = rememberTick()
    val scheme = MaterialTheme.colorScheme
    val position by animateFloatAsState(selected.toFloat(), MaterialTheme.motionScheme.defaultSpatialSpec(), label = "thumb")
    Box(modifier.fillMaxWidth().clip(CircleShape).background(scheme.surfaceContainer).padding(4.dp)) {
        BoxWithConstraints(Modifier.matchParentSize()) {
            val itemWidth = maxWidth / options.size
            val itemWidthPx = with(LocalDensity.current) { itemWidth.toPx() }
            Box(
                Modifier
                    .offset { IntOffset((itemWidthPx * position).roundToInt(), 0) }
                    .width(itemWidth)
                    .fillMaxHeight()
                    .shadow(2.dp, CircleShape)
                    .background(scheme.card, CircleShape)
            )
        }
        Row(Modifier.fillMaxWidth()) {
            options.forEachIndexed { index, label ->
                val color by animateColorAsState(
                    if (index == selected) scheme.onSurface else scheme.onSurfaceVariant,
                    MaterialTheme.motionScheme.defaultEffectsSpec(),
                    label = "segment",
                )
                Box(
                    Modifier
                        .weight(1f)
                        .height(34.dp)
                        .clip(CircleShape)
                        .selectable(selected = index == selected, role = Role.Tab, onClick = {
                            if (index != selected) tick()
                            onSelect(index)
                        }),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(label, color = color, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@Composable
fun RoundIconButton(
    icon: ImageVector,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    size: Dp = 36.dp,
) {
    val tick = rememberTick()
    Surface(
        onClick = { tick(); onClick() },
        modifier = modifier.size(size),
        enabled = enabled,
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = description, modifier = Modifier.size(size * 0.5f).alpha(if (enabled) 1f else 0.38f))
        }
    }
}
