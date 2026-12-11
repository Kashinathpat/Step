package com.step.ui.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.step.ui.theme.LocalStepColors
import com.step.ui.theme.card

@Composable
fun MorphCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    selected: Boolean = false,
    restRadius: Dp = 26.dp,
    pressedRadius: Dp = 18.dp,
    selectedRadius: Dp = 16.dp,
    pressedScale: Float = 0.96f,
    contentPadding: PaddingValues = PaddingValues(horizontal = 15.dp, vertical = 14.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val motion = MaterialTheme.motionScheme
    val scheme = MaterialTheme.colorScheme
    val radius by animateDpAsState(
        when {
            pressed -> pressedRadius
            selected -> selectedRadius
            else -> restRadius
        },
        motion.fastSpatialSpec(),
        label = "radius",
    )
    val scale by animateFloatAsState(if (pressed) pressedScale else 1f, motion.fastSpatialSpec(), label = "scale")
    val container = if (selected) LocalStepColors.current.primarySoft.compositeOver(scheme.card) else scheme.card
    val border = BorderStroke(if (selected) 1.5.dp else 1.dp, if (selected) scheme.primary else scheme.outlineVariant)
    val shape = RoundedCornerShape(radius)
    val layered = modifier.graphicsLayer { scaleX = scale; scaleY = scale }
    if (onClick != null) {
        Surface(onClick = onClick, interactionSource = interaction, modifier = layered, shape = shape, color = container, border = border) {
            Column(Modifier.padding(contentPadding), content = content)
        }
    } else {
        Surface(modifier = layered, shape = shape, color = container, border = border) {
            Column(Modifier.padding(contentPadding), content = content)
        }
    }
}
