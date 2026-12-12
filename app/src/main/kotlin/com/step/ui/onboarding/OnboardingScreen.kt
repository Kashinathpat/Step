package com.step.ui.onboarding

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsWalk
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.step.domain.Profile
import com.step.healthconnect.HealthUiState
import com.step.ui.settings.BodyStats
import com.step.ui.settings.GoalControl
import com.step.ui.settings.SexSelector
import com.step.ui.theme.card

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
        ProgressBars(page, Modifier.padding(horizontal = 20.dp, vertical = 14.dp))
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
            Page(
                Modifier.fillMaxSize().padding(horizontal = 24.dp).padding(bottom = 20.dp),
                body = {
                    when (current) {
                        0 -> WelcomeBody()
                        1 -> HealthBody(health)
                        else -> ProfileBody(profile, onProfileChange)
                    }
                },
                actions = {
                    when (current) {
                        0 -> WelcomeActions(permissionGranted, onRequestPermission, onNext)
                        1 -> HealthActions(health, onConnectHealth, onNext, onBack)
                        else -> ProfileActions(onBack, onFinish)
                    }
                },
            )
        }
    }
}

@Composable
private fun Page(modifier: Modifier, body: @Composable ColumnScope.() -> Unit, actions: @Composable ColumnScope.() -> Unit) {
    Column(modifier, verticalArrangement = Arrangement.SpaceBetween) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(14.dp), content = body)
        Column(Modifier.padding(top = 14.dp), verticalArrangement = Arrangement.spacedBy(10.dp), content = actions)
    }
}

@Composable
private fun ProgressBars(page: Int, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().semantics { contentDescription = "Step ${page + 1} of $ONBOARDING_PAGES" },
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        repeat(ONBOARDING_PAGES) { index ->
            val fill by animateFloatAsState(if (index <= page) 1f else 0f, MaterialTheme.motionScheme.defaultEffectsSpec(), label = "bar")
            Box(
                Modifier.weight(1f).height(4.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHighest),
            ) {
                Box(Modifier.fillMaxHeight().fillMaxWidth(fill).background(MaterialTheme.colorScheme.primary))
            }
        }
    }
}

@Composable
private fun HeroCard(color: Color, content: @Composable () -> Unit) {
    Surface(Modifier.fillMaxWidth().height(164.dp), shape = RoundedCornerShape(32.dp), color = color) {
        Box(contentAlignment = Alignment.Center) { content() }
    }
}

@Composable
private fun IconTile(icon: ImageVector, container: Color, content: Color, size: Int = 60) {
    Box(Modifier.size(size.dp).clip(RoundedCornerShape((size / 3).dp)).background(container), contentAlignment = Alignment.Center) {
        Icon(icon, contentDescription = null, tint = content, modifier = Modifier.size((size / 2).dp))
    }
}

@Composable
private fun Headline(text: String) {
    Text(text, style = MaterialTheme.typography.displaySmall.copy(fontSize = 32.sp))
}

@Composable
private fun Blurb(text: String) {
    Text(text, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun WelcomeBody() {
    val scheme = MaterialTheme.colorScheme
    HeroCard(scheme.primaryContainer) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            IconTile(Icons.AutoMirrored.Filled.DirectionsWalk, scheme.primary, scheme.onPrimary)
            Text("Built-in hardware step counter", style = MaterialTheme.typography.labelLarge, color = scheme.onPrimaryContainer)
        }
    }
    Headline("Welcome to Step")
    Blurb(
        "Count steps, distance, calories and the time for every kilometer. " +
            "Step uses your phone's built-in step counter, so it keeps counting even when the app is closed."
    )
}

@Composable
private fun WelcomeActions(granted: Boolean, onRequestPermission: () -> Unit, onNext: () -> Unit) {
    if (granted) {
        Row(
            Modifier.fillMaxWidth().clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer).padding(vertical = 15.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Filled.Check, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(18.dp))
            Text("Activity access granted.", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
        }
    } else {
        Button(onClick = onRequestPermission, modifier = Modifier.fillMaxWidth().height(52.dp)) { Text("Allow activity access") }
    }
    if (granted) {
        Button(onClick = onNext, modifier = Modifier.fillMaxWidth().height(52.dp)) { Text("Continue") }
    } else {
        FilledTonalButton(onClick = onNext, enabled = false, modifier = Modifier.fillMaxWidth().height(52.dp)) { Text("Continue") }
        TextButton(onClick = onNext, modifier = Modifier.fillMaxWidth()) { Text("Skip for now") }
    }
}

@Composable
private fun HealthBody(health: HealthUiState) {
    val scheme = MaterialTheme.colorScheme
    HeroCard(scheme.tertiaryContainer) {
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
            IconTile(Icons.Filled.Favorite, scheme.card, scheme.tertiary, 52)
            Text("READ-ONLY", style = MaterialTheme.typography.labelLarge, color = scheme.onTertiaryContainer)
            IconTile(Icons.AutoMirrored.Filled.DirectionsWalk, scheme.card, scheme.primary, 52)
        }
    }
    Headline("Past steps")
    Blurb(
        "Bring in step history from other apps through Health Connect. " +
            "Step only reads this data and never changes or adds anything there."
    )
    val (text, good) = when (health) {
        HealthUiState.Loading -> "Checking Health Connect..." to false
        HealthUiState.Unavailable -> "Health Connect is not available on this phone. You can skip this." to false
        HealthUiState.UpdateRequired ->
            "Update Health Connect from the Play Store to use this. You can also connect later in Settings." to false
        HealthUiState.NotConnected -> null to false
        is HealthUiState.Connected ->
            (if (health.syncing) "Connected. Importing your history..." else "Connected. Your history is imported.") to true
    }
    if (text != null) {
        Surface(
            Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            color = if (good) scheme.primaryContainer else scheme.surfaceContainer,
        ) {
            Text(
                text,
                Modifier.padding(16.dp),
                style = MaterialTheme.typography.titleSmall,
                color = if (good) scheme.onPrimaryContainer else scheme.onSurface,
            )
        }
    }
}

@Composable
private fun HealthActions(health: HealthUiState, onConnect: () -> Unit, onNext: () -> Unit, onBack: () -> Unit) {
    if (health == HealthUiState.NotConnected) {
        Button(onClick = onConnect, modifier = Modifier.fillMaxWidth().height(52.dp)) { Text("Connect Health Connect") }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedButton(onClick = onBack, modifier = Modifier.weight(1f).height(52.dp)) { Text("Back") }
        if (health is HealthUiState.Connected) {
            Button(onClick = onNext, modifier = Modifier.weight(1f).height(52.dp)) { Text("Continue") }
        } else {
            FilledTonalButton(onClick = onNext, modifier = Modifier.weight(1f).height(52.dp)) { Text("Skip for now") }
        }
    }
}

@Composable
private fun ProfileBody(profile: Profile, onChange: (Profile) -> Unit) {
    Headline("About you")
    Blurb("Height and weight make distance and calories more accurate. You can change them later.")
    BodyStats(profile, onChange)
    SexSelector(profile.sex, { onChange(profile.copy(sex = it)) })
    Surface(
        Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.card,
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        GoalControl(profile.dailyGoal, { onChange(profile.copy(dailyGoal = it)) }, Modifier.padding(14.dp))
    }
}

@Composable
private fun ProfileActions(onBack: () -> Unit, onFinish: () -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedButton(onClick = onBack, modifier = Modifier.weight(1f).height(52.dp)) { Text("Back") }
        Button(onClick = onFinish, modifier = Modifier.weight(1f).height(52.dp)) { Text("Start") }
    }
}
