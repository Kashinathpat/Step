package com.step.ui.onboarding

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.step.domain.Profile
import com.step.healthconnect.HealthUiState
import com.step.ui.theme.StepTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h2000dp")
class OnboardingContentTest {
    @get:Rule
    val rule = createComposeRule()

    private var requested = 0
    private var next = 0
    private var back = 0
    private var finished = 0
    private var connected = 0
    private var health: HealthUiState = HealthUiState.NotConnected

    private fun show(page: Int, granted: Boolean) = rule.setContent {
        StepTheme(dynamicColor = false) {
            OnboardingContent(
                page = page,
                permissionGranted = granted,
                profile = Profile(),
                health = health,
                onConnectHealth = { connected++ },
                onRequestPermission = { requested++ },
                onProfileChange = {},
                onNext = { next++ },
                onBack = { back++ },
                onFinish = { finished++ },
            )
        }
    }

    @Test
    fun continueIsDisabledUntilPermissionGranted() {
        show(0, granted = false)
        rule.onNodeWithText("Continue").assertIsNotEnabled()
        rule.onNodeWithText("Allow activity access").performClick()
        assertEquals(1, requested)
    }

    @Test
    fun skipStillAdvances() {
        show(0, granted = false)
        rule.onNodeWithText("Skip for now").performClick()
        assertEquals(1, next)
    }

    @Test
    fun grantedPermissionEnablesContinue() {
        show(0, granted = true)
        rule.onNodeWithText("Activity access granted.").assertExists()
        rule.onNodeWithText("Continue").assertIsEnabled().performClick()
        assertEquals(1, next)
    }

    @Test
    fun profilePageHasBackAndStart() {
        show(2, granted = true)
        rule.onNodeWithText("Back").performClick()
        rule.onNodeWithText("Start").performClick()
        assertEquals(1, back)
        assertEquals(1, finished)
    }

    @Test
    fun healthPageOffersConnectAndSkip() {
        show(1, granted = true)
        rule.onNodeWithText("Past steps").assertIsDisplayed()
        rule.onNodeWithText("Connect Health Connect").performClick()
        assertEquals(1, connected)
        rule.onNodeWithText("Skip for now").performClick()
        rule.onNodeWithText("Back").performClick()
        assertEquals(1, next)
        assertEquals(1, back)
    }

    @Test
    fun connectedHealthPageContinues() {
        health = HealthUiState.Connected(lastSyncMillis = 1L, syncing = false, failed = false)
        show(1, granted = true)
        rule.onNodeWithText("Connected. Your history is imported.").assertIsDisplayed()
        rule.onNodeWithText("Continue").performClick()
        assertEquals(1, next)
    }

    @Test
    fun importingIsShownWhileSyncing() {
        health = HealthUiState.Connected(lastSyncMillis = null, syncing = true, failed = false)
        show(1, granted = true)
        rule.onNodeWithText("Connected. Importing your history...").assertIsDisplayed()
    }

    @Test
    fun unavailableHealthConnectCanBeSkipped() {
        health = HealthUiState.Unavailable
        show(1, granted = true)
        rule.onNodeWithText("Health Connect is not available on this phone. You can skip this.").assertIsDisplayed()
        rule.onNodeWithText("Skip for now").performClick()
        assertEquals(1, next)
    }

    @Test
    fun updateRequiredAndLoadingStatesExplainThemselves() {
        health = HealthUiState.UpdateRequired
        show(1, granted = true)
        rule.onNodeWithText("Update Health Connect from the Play Store to use this. You can also connect later in Settings.").assertIsDisplayed()
    }

    @Test
    fun loadingStateIsShown() {
        health = HealthUiState.Loading
        show(1, granted = true)
        rule.onNodeWithText("Checking Health Connect...").assertIsDisplayed()
    }
}
