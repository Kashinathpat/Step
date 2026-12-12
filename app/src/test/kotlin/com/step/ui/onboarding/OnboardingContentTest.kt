package com.step.ui.onboarding

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.step.domain.Profile
import com.step.domain.Sex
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
    private val profileChanges = mutableListOf<Profile>()

    private fun show(page: Int, granted: Boolean) = rule.setContent {
        StepTheme() {
            OnboardingContent(
                page = page,
                permissionGranted = granted,
                profile = Profile(),
                health = health,
                onConnectHealth = { connected++ },
                onRequestPermission = { requested++ },
                onProfileChange = { profileChanges += it },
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

    @Test
    fun progressBarsNameTheCurrentStep() {
        show(0, granted = true)
        rule.onNodeWithContentDescription("Step 1 of 3").assertExists()
    }

    @Test
    fun progressFollowsThePage() {
        show(2, granted = true)
        rule.onNodeWithContentDescription("Step 3 of 3").assertExists()
    }

    @Test
    fun welcomePageDescribesTheHardwareCounter() {
        show(0, granted = false)
        rule.onNodeWithText("Welcome to Step").assertIsDisplayed()
        rule.onNodeWithText("Built-in hardware step counter").assertIsDisplayed()
        rule.onNodeWithText("Activity access granted.").assertDoesNotExist()
    }

    @Test
    fun healthPageSaysItIsReadOnly() {
        show(1, granted = true)
        rule.onNodeWithText("READ-ONLY").assertIsDisplayed()
        rule.onNodeWithText("Connected. Your history is imported.").assertDoesNotExist()
    }

    @Test
    fun connectButtonIsHiddenOnceConnected() {
        health = HealthUiState.Connected(lastSyncMillis = 1L, syncing = false, failed = false)
        show(1, granted = true)
        rule.onNodeWithText("Connect Health Connect").assertDoesNotExist()
        rule.onNodeWithText("Skip for now").assertDoesNotExist()
    }

    @Test
    fun profilePageEditsReachTheCaller() {
        show(2, granted = true)
        rule.onNodeWithText("About you").assertIsDisplayed()
        rule.onNodeWithContentDescription("Increase Height (cm)").performClick()
        assertEquals(Profile().heightCm + 1f, profileChanges.last().heightCm)
        rule.onNodeWithText("Female").performClick()
        assertEquals(Sex.FEMALE, profileChanges.last().sex)
        rule.onNodeWithContentDescription("Daily goal").performSemanticsAction(SemanticsActions.SetProgress) { it(15_000f) }
        assertEquals(15_000, profileChanges.last().dailyGoal)
    }
}
