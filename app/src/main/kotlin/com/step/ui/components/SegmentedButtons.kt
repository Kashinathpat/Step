package com.step.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.step.ui.theme.card
import kotlin.math.roundToInt

@Composable
fun SegmentedButtons(
    options: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val tick = rememberTick()
    Row(modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        options.forEachIndexed { index, label ->
            Segment(label, index == selected, index == 0, index == options.lastIndex) {
                if (index != selected) tick()
                onSelect(index)
            }
        }
    }
}

@Composable
private fun RowScope.Segment(label: String, selected: Boolean, first: Boolean, last: Boolean, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val spatial = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()
    val corners = MaterialTheme.motionScheme.fastSpatialSpec<Dp>()
    val effects = MaterialTheme.motionScheme.defaultEffectsSpec<Color>()
    val weight by animateFloatAsState(if (selected) 1.3f else 1f, spatial, label = "segmentWeight")
    val start by animateDpAsState(if (selected || first) 24.dp else 8.dp, corners, label = "segmentStart")
    val end by animateDpAsState(if (selected || last) 24.dp else 8.dp, corners, label = "segmentEnd")
    val container by animateColorAsState(if (selected) scheme.primary else scheme.surfaceContainerHigh, effects, label = "segmentContainer")
    val content by animateColorAsState(if (selected) scheme.onPrimary else scheme.onSurface, effects, label = "segmentContent")
    Box(
        Modifier
            .weight(weight)
            .height(48.dp)
            .clip(RoundedCornerShape(start.coerceAtLeast(0.dp), end.coerceAtLeast(0.dp), end.coerceAtLeast(0.dp), start.coerceAtLeast(0.dp)))
            .background(container)
            .selectable(selected = selected, role = Role.Tab, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, color = content, style = MaterialTheme.typography.labelLarge, maxLines = 1)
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
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = description, modifier = Modifier.size(size * 0.5f).alpha(if (enabled) 1f else 0.38f))
        }
    }
}
