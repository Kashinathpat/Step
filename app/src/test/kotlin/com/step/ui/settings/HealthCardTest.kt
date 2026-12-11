package com.step.ui.settings

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.test.assertIsDisplayed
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
import java.time.ZoneId
import java.util.Locale

@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h3000dp")
class HealthCardTest {
    @get:Rule
    val rule = createComposeRule()

    private var connect = 0
    private var sync = 0
    private var reimport = 0

    private fun show(state: HealthUiState) = rule.setContent {
        StepTheme(dynamicColor = false) {
            SettingsContent(
                profile = Profile(),
                onChange = {},
                health = state,
                onConnectHealth = { connect++ },
                onSyncHealth = { sync++ },
                onReimportHealth = { reimport++ },
                contentPadding = PaddingValues(),
            )
        }
    }

    @Test
    fun notConnectedOffersConnect() {
        show(HealthUiState.NotConnected)
        rule.onNodeWithText("Connect").performClick()
        assertEquals(1, connect)
    }

    @Test
    fun unavailableAndUpdateRequiredExplainThemselves() {
        show(HealthUiState.Unavailable)
        rule.onNodeWithText("Health Connect is not available on this phone.").assertIsDisplayed()
    }

    @Test
    fun updateRequiredExplainsItself() {
        show(HealthUiState.UpdateRequired)
        rule.onNodeWithText("Update Health Connect from the Play Store to import your step history.").assertIsDisplayed()
    }

    @Test
    fun connectedShowsSyncActions() {
        show(HealthUiState.Connected(canWrite = true, lastSyncMillis = null, syncing = false, failed = false))
        rule.onNodeWithText("Connected").assertIsDisplayed()
        rule.onNodeWithText("Sync now").performClick()
        rule.onNodeWithText("Re-import all").performClick()
        assertEquals(1, sync)
        assertEquals(1, reimport)
    }

    @Test
    fun syncingDisablesActions() {
        show(HealthUiState.Connected(canWrite = true, lastSyncMillis = 1L, syncing = true, failed = false))
        rule.onNodeWithText("Syncing...").assertIsDisplayed()
        rule.onNodeWithText("Sync now").assertIsNotEnabled()
    }

    @Test
    fun failureIsShown() {
        show(HealthUiState.Connected(canWrite = true, lastSyncMillis = 1L, syncing = false, failed = true))
        rule.onNodeWithText("Last sync failed. Try again.").assertIsDisplayed()
    }

    @Test
    fun missingWriteAccessOffersGrant() {
        show(HealthUiState.Connected(canWrite = false, lastSyncMillis = null, syncing = false, failed = false))
        rule.onNodeWithText("Grant access").performClick()
        assertEquals(1, connect)
    }

    @Test
    fun syncTimeFormatting() {
        assertEquals("11 Mar, 09:30", formatSyncTime(1_773_221_400_000, ZoneId.of("UTC"), Locale.US))
    }
}
