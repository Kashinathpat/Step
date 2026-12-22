package com.step.ui.onboarding

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsWalk
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.step.domain.Profile
import com.step.healthconnect.HealthUiState
import com.step.ui.settings.BodyStats
import com.step.ui.settings.GoalControl
import com.step.ui.settings.SexSelector
import com.step.ui.theme.LobedShape
import com.step.ui.theme.LocalWavy

const val ONBOARDING_PAGES = 3

@Composable
fun OnboardingContent(
    page: Int,
    permissionGranted: Boolean,
    profile: Profile,
    health: HealthUiState,
    onConnectHealth: () -> Unit,
    onRequestPermission: () -> Unit,
    onProfileChange: (Profile) -> Unit,
    onNext: () -> Unit,
    onBack: () -> Unit,
    onFinish: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxSize().safeDrawingPadding()) {
        ProgressBars(page, Modifier.padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 12.dp))
        AnimatedContent(
            targetState = page,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            transitionSpec = {
                val forward = targetState > initialState
                (slideInHorizontally { if (forward) it / 3 else -it / 3 } + fadeIn()) togetherWith
                    (slideOutHorizontally { if (forward) -it / 3 else it / 3 } + fadeOut())
            },
            label = "onboarding-page",
        ) { current ->
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                when (current) {
                    0 -> WelcomePage()
                    1 -> HistoryPage(health)
                    else -> ProfilePage(profile, onProfileChange)
                }
            }
        }
        val connect = page == 1 && health == HealthUiState.NotConnected
        val ask = page == 0 && !permissionGranted
        Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = when {
                    ask -> onRequestPermission
                    connect -> onConnectHealth
                    page == ONBOARDING_PAGES - 1 -> onFinish
                    else -> onNext
                },
                modifier = Modifier.fillMaxWidth().height(72.dp),
            ) {
                Text(
                    when {
                        ask -> "Allow activity access"
                        connect -> "Connect Health Connect"
                        page == ONBOARDING_PAGES - 1 -> "Start counting"
                        else -> "Continue"
                    },
                    style = MaterialTheme.typography.titleLarge,
                )
            }
            Row(Modifier.height(56.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (page > 0) {
                    Button(
                        onClick = onBack,
                        modifier = Modifier.weight(1f).height(56.dp),
                        colors = ButtonDefaults.buttonColors(MaterialTheme.colorScheme.surfaceContainerHigh, MaterialTheme.colorScheme.onSurface),
                    ) { Text("Back", style = MaterialTheme.typography.titleMedium) }
                }
                if (ask || connect) {
                    TextButton(onClick = onNext, modifier = Modifier.weight(1f).height(56.dp)) {
                        Text(if (ask) "Not now" else "Skip", style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
        }
    }
}

@Composable
private fun ProgressBars(page: Int, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().semantics { contentDescription = "Step ${page + 1} of $ONBOARDING_PAGES" },
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        repeat(ONBOARDING_PAGES) { index ->
            val weight by animateFloatAsState(if (index == page) 1.8f else 1f, MaterialTheme.motionScheme.defaultSpatialSpec(), label = "bar")
            val color = if (index <= page) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHighest
            Box(Modifier.weight(weight.coerceAtLeast(0.1f)).height(8.dp).background(color, CircleShape))
        }
    }
}

@Composable
private fun slowTurn(): State<Float> =
    if (!LocalWavy.current) remember { mutableFloatStateOf(0f) }
    else rememberInfiniteTransition(label = "art").animateFloat(0f, 360f, infiniteRepeatable(tween(28_500, easing = LinearEasing)), label = "turn")

@Composable
private fun ArtBadge(shape: LobedShape, size: Dp, fill: Color, icon: ImageVector, tint: Color, turn: () -> Float, modifier: Modifier = Modifier) {
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        Box(Modifier.fillMaxSize().graphicsLayer { rotationZ = turn() }.background(fill, shape))
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(size * 0.44f))
    }
}

@Composable
private fun ArtCard(color: Color, content: @Composable (width: Dp, turn: () -> Float) -> Unit) {
    val turn = slowTurn()
    Surface(Modifier.padding(horizontal = 16.dp).fillMaxWidth().aspectRatio(1.06f), shape = RoundedCornerShape(48.dp), color = color) {
        BoxWithConstraints { content(maxWidth) { turn.value } }
    }
}

@Composable
private fun Headline(title: String, blurb: String) {
    Column(Modifier.padding(horizontal = 20.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(title, style = MaterialTheme.typography.displayMedium)
        Text(blurb, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun WelcomePage() {
    val scheme = MaterialTheme.colorScheme
    ArtCard(scheme.primaryContainer) { width, turn ->
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            ArtBadge(LobedShape.BIG_COOKIE, width * 0.79f, scheme.primary, Icons.AutoMirrored.Filled.DirectionsWalk, scheme.onPrimary, turn)
        }
    }
    Headline("Every step, counted", "Step uses your phone's own step counter, so it keeps counting even when the app is closed.")
}

@Composable
private fun HistoryPage(health: HealthUiState) {
    val scheme = MaterialTheme.colorScheme
    ArtCard(scheme.tertiaryContainer) { width, turn ->
        ArtBadge(LobedShape.FLOWER, width * 0.47f, scheme.tertiary, Icons.Filled.Favorite, scheme.onTertiary, turn, Modifier.offset(width * 0.09f, width * 0.18f))
        ArtBadge(
            LobedShape.COOKIE, width * 0.39f, scheme.primary, Icons.AutoMirrored.Filled.DirectionsWalk, scheme.onPrimary, { -turn() },
            Modifier.offset(width * 0.53f, width * 0.42f),
        )
    }
    Headline("Bring your past steps", "Import history from other apps through Health Connect. Step only reads it and never changes anything there.")
    val note = when (health) {
        HealthUiState.NotConnected -> null
        HealthUiState.Loading -> "Checking Health Connect\u2026"
        HealthUiState.Unavailable -> "Health Connect is not available on this phone."
        HealthUiState.UpdateRequired -> "Update Health Connect from the Play Store to use this. You can connect later in Settings."
        is HealthUiState.Connected -> if (health.syncing) "Connected. Importing your history\u2026" else "Connected. Your history is imported."
    }
    if (note != null) {
        val good = health is HealthUiState.Connected
        Surface(
            Modifier.padding(horizontal = 16.dp).fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            color = if (good) scheme.primaryContainer else scheme.surfaceContainer,
        ) { Text(note, Modifier.padding(horizontal = 20.dp, vertical = 16.dp), style = MaterialTheme.typography.titleSmall) }
    }
}

@Composable
private fun ProfilePage(profile: Profile, onChange: (Profile) -> Unit) {
    Headline("A little about you", "This makes distance and calories more accurate. You can change it later.")
    BodyStats(profile, onChange, Modifier.padding(horizontal = 16.dp))
    SexSelector(profile.sex, { onChange(profile.copy(sex = it)) }, Modifier.padding(horizontal = 16.dp))
    GoalControl(profile) { onChange(profile.copy(dailyGoal = it)) }
}
