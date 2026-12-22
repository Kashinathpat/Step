package com.step.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun HoldButton(
    text: String,
    onHoldComplete: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    holdMillis: Int = 900,
) {
    val scheme = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val fill = remember { Animatable(0f) }
    var hint by remember { mutableStateOf(false) }
    val complete by rememberUpdatedState(onHoldComplete)

    LaunchedEffect(hint) {
        if (hint) {
            delay(1_600)
            hint = false
        }
    }

    Box(
        modifier
            .height(64.dp)
            .clip(CircleShape)
            .background(scheme.errorContainer)
            .semantics {
                role = Role.Button
                contentDescription = text
                onLongClick(label = text) {
                    complete()
                    true
                }
            }
            .drawBehind { drawRect(scheme.error.copy(alpha = 0.3f), size = Size(size.width * fill.value, size.height)) }
            .pointerInput(holdMillis) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    hint = false
                    val job = scope.launch {
                        fill.animateTo(1f, tween(holdMillis, easing = LinearEasing))
                        haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                        complete()
                        fill.snapTo(0f)
                    }
                    waitForUpOrCancellation()
                    if (job.isActive) {
                        job.cancel()
                        hint = true
                        scope.launch { fill.animateTo(0f, tween(150)) }
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Row(Modifier.padding(horizontal = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) Icon(icon, contentDescription = null, tint = scheme.onErrorContainer, modifier = Modifier.size(20.dp))
            FitText(if (hint) "Keep holding" else text, MaterialTheme.typography.titleMedium, color = scheme.onErrorContainer)
        }
    }
}
