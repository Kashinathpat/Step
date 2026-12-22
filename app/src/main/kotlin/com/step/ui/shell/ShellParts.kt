package com.step.ui.shell

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.NorthEast
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.dp
import com.step.ui.components.RoundIconButton
import com.step.ui.components.rememberTick

private val BannerClearance = 72.dp

@Composable
fun StepTopBar(title: String, onSettings: () -> Unit, modifier: Modifier = Modifier, subtitle: String? = null) {
    val tick = rememberTick()
    Row(
        modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column {
            Text(title, style = MaterialTheme.typography.displaySmall)
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Surface(
            onClick = { tick(); onSettings() },
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.size(48.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.Settings, contentDescription = "Settings", modifier = Modifier.size(24.dp))
            }
        }
    }
}

@Composable
fun ActiveWalkBanner(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = CircleShape,
        color = scheme.inverseSurface,
        contentColor = scheme.inverseOnSurface,
        shadowElevation = 8.dp,
    ) {
        Row(
            Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(9.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PulseDot(scheme.inversePrimary)
            Text(text, style = MaterialTheme.typography.labelLarge)
            Icon(Icons.Filled.NorthEast, contentDescription = null, modifier = Modifier.size(14.dp))
        }
    }
}

@Composable
fun PulseDot(color: androidx.compose.ui.graphics.Color, modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "pulse")
    val ring by transition.animateFloat(
        initialValue = 0.7f,
        targetValue = 2.2f,
        animationSpec = infiniteRepeatable(tween(1800), RepeatMode.Restart),
        label = "ring",
    )
    Canvas(modifier.size(8.dp)) {
        val center = Offset(size.width / 2, size.height / 2)
        drawCircle(color, radius = size.minDimension / 2 * ring, center = center, alpha = (0.55f * (1f - (ring - 0.7f) / 1.5f)).coerceAtLeast(0f))
        drawCircle(color, radius = size.minDimension / 2, center = center)
    }
}

@Composable
fun SettingsSheet(
    visible: Boolean,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    snackbar: SnackbarHostState = remember { SnackbarHostState() },
    content: @Composable (PaddingValues) -> Unit,
) {
    val motion = MaterialTheme.motionScheme
    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = slideInHorizontally(motion.defaultSpatialSpec()) { it } + fadeIn(motion.defaultEffectsSpec()),
        exit = slideOutHorizontally(motion.defaultSpatialSpec()) { it } + fadeOut(motion.defaultEffectsSpec()),
    ) {
        BackHandler(onBack = onClose)
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Box {
                Column(Modifier.statusBarsPadding().imePadding()) {
                    Row(
                        Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RoundIconButton(Icons.AutoMirrored.Filled.ArrowBack, "Back", onClose, size = 48.dp)
                        Column {
                            Text("Settings", style = MaterialTheme.typography.headlineSmall)
                            Text(
                                "Changes save as you go",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    content(PaddingValues(bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 24.dp))
                }
                Box(Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(16.dp)) { StepSnackbarHost(snackbar) }
            }
        }
    }
}

@Composable
fun StepShell(
    tab: Tab,
    onTabChange: (Tab) -> Unit,
    title: String?,
    onOpenSettings: () -> Unit,
    walkBanner: String?,
    onBannerClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    showNav: Boolean = true,
    snackbar: SnackbarHostState = remember { SnackbarHostState() },
    content: @Composable (PaddingValues) -> Unit,
) {
    var lastBanner by remember { mutableStateOf("") }
    if (walkBanner != null) lastBanner = walkBanner
    Column(modifier.fillMaxSize()) {
        Box(Modifier.weight(1f).fillMaxWidth()) {
            Column(Modifier.fillMaxSize().statusBarsPadding()) {
                if (title != null) StepTopBar(title, onOpenSettings, subtitle = subtitle)
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    content(PaddingValues(top = 4.dp, bottom = if (walkBanner != null) BannerClearance else 20.dp))
                }
            }
            Column(
                Modifier.align(Alignment.BottomCenter).padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                AnimatedVisibility(visible = walkBanner != null) {
                    ActiveWalkBanner(lastBanner, onBannerClick)
                }
                StepSnackbarHost(snackbar)
            }
        }
        if (showNav) StepNavBar(tab, onTabChange) else Spacer(Modifier.navigationBarsPadding())
    }
}

@Composable
private fun StepSnackbarHost(state: SnackbarHostState) {
    val scheme = MaterialTheme.colorScheme
    SnackbarHost(state) { data ->
        Snackbar(
            data,
            shape = MaterialTheme.shapes.medium,
            containerColor = scheme.inverseSurface,
            contentColor = scheme.inverseOnSurface,
            actionColor = scheme.inversePrimary,
        )
    }
}
