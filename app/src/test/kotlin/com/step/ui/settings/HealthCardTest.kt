package com.step.ui.settings

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.step.domain.Accent
import com.step.domain.Appearance
import com.step.domain.CalibrationInfo
import com.step.domain.Confidence
import com.step.domain.MotionMode
import com.step.domain.Profile
import com.step.domain.Sex
import com.step.domain.WidgetOptions
import com.step.domain.ThemeMode
import com.step.healthconnect.HealthUiState
import com.step.miui.MiuiUiState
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
    private var manufacturer = "samsung"
    private var miui: MiuiUiState = MiuiUiState.Hidden
    private var miuiReimport = 0
    private var resets = 0
    private var appearance = Appearance()
    private var wallpaper = true
    private val appearanceChanges = mutableListOf<Appearance>()
    private var calibration = CalibrationInfo.NONE
    private var profile = Profile()
    private val opened = mutableListOf<GuidanceAction>()
    private val profileChanges = mutableListOf<Profile>()
    private var widgetOptions = WidgetOptions()
    private val widgetChanges = mutableListOf<WidgetOptions>()
    private var stepNotification = true
    private val notificationChanges = mutableListOf<Boolean>()

    private fun show(state: HealthUiState) = rule.setContent {
        StepTheme() {
            SettingsContent(
                appearance = appearance,
                onAppearanceChange = { appearanceChanges += it },
                wallpaperAvailable = wallpaper,
                widgetOptions = widgetOptions,
                onWidgetOptionsChange = { widgetChanges += it },
                stepNotification = stepNotification,
                onStepNotificationChange = { notificationChanges += it },
                profile = profile,
                onChange = { profileChanges += it },
                calibration = calibration,
                onResetCalibration = { resets++ },
                health = state,
                onConnectHealth = { connect++ },
                onSyncHealth = { sync++ },
                onReimportHealth = { reimport++ },
                miui = miui,
                onReimportMiui = { miuiReimport++ },
                manufacturer = manufacturer,
                onOpenBackgroundSetting = { opened += it },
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
        show(HealthUiState.Connected(lastSyncMillis = null, syncing = false, failed = false))
        rule.onNodeWithText("Connected").assertIsDisplayed()
        rule.onNodeWithText("Sync now").performClick()
        rule.onNodeWithText("Re-import all").performClick()
        assertEquals(1, sync)
        assertEquals(1, reimport)
    }

    @Test
    fun syncingDisablesActions() {
        show(HealthUiState.Connected(lastSyncMillis = 1L, syncing = true, failed = false))
        rule.onNodeWithText("Syncing...").assertIsDisplayed()
        rule.onNodeWithText("Sync now").assertIsNotEnabled()
    }

    @Test
    fun failureIsShown() {
        show(HealthUiState.Connected(lastSyncMillis = 1L, syncing = false, failed = true))
        rule.onNodeWithText("Last sync failed. Try again.").assertIsDisplayed()
    }

    @Test
    fun connectedStatesItIsReadOnly() {
        show(HealthUiState.Connected(lastSyncMillis = null, syncing = false, failed = false))
        rule.onNodeWithText("Step only reads your Health Connect data. It never changes or adds anything there.").assertIsDisplayed()
    }

    @Test
    fun otherPhonesGetOnlyTheBatteryStep() {
        show(HealthUiState.Loading)
        rule.onNodeWithText("Allow unrestricted battery use").assertIsDisplayed()
        rule.onNodeWithText("Open battery settings").performClick()
        assertEquals(listOf(GuidanceAction.BATTERY), opened)
        rule.onNodeWithText("Turn on autostart").assertDoesNotExist()
    }

    @Test
    fun xiaomiPhonesGetAutostartSteps() {
        manufacturer = "Xiaomi"
        show(HealthUiState.Loading)
        rule.onNodeWithText("Turn on autostart").assertIsDisplayed()
        rule.onNodeWithText("Open autostart").performClick()
        rule.onNodeWithText("Open app info").performClick()
        assertEquals(listOf(GuidanceAction.AUTOSTART, GuidanceAction.APP_DETAILS), opened)
    }

    @Test
    fun xiaomiHistoryCardIsHiddenOnOtherPhones() {
        show(HealthUiState.Loading)
        rule.onNodeWithText("Xiaomi step history").assertDoesNotExist()
    }

    @Test
    fun xiaomiHistoryNeedsPermission() {
        miui = MiuiUiState.NeedsPermission
        show(HealthUiState.Loading)
        rule.onNodeWithText("Allow physical activity access to import your history.").assertIsDisplayed()
    }

    @Test
    fun xiaomiHistoryReimportAndStates() {
        miui = MiuiUiState.Ready(lastSyncMillis = null, syncing = false, failed = false)
        show(HealthUiState.Loading)
        rule.onNodeWithText("Ready").assertIsDisplayed()
        rule.onNodeWithText("Re-import all").performClick()
        assertEquals(1, miuiReimport)
    }

    @Test
    fun xiaomiHistoryShowsFailure() {
        miui = MiuiUiState.Ready(lastSyncMillis = 1L, syncing = false, failed = true)
        show(HealthUiState.Loading)
        rule.onNodeWithText("Import failed. Try again.").assertIsDisplayed()
    }

    @Test
    fun strideSectionShowsConfidence() {
        profile = Profile(strideCalibration = 1.05f)
        calibration = CalibrationInfo(5, 95, 115, Confidence.HIGH)
        show(HealthUiState.Loading)
        rule.onNodeWithText("Calibration x1.05 - Well calibrated").assertIsDisplayed()
        rule.onNodeWithText("From 5 walks, at 95 to 115 steps/min.").assertIsDisplayed()
    }

    @Test
    fun uncalibratedStrideExplainsHowToCalibrate() {
        show(HealthUiState.Loading)
        rule.onNodeWithText("Calibration x1.00 - Not calibrated yet").assertIsDisplayed()
        rule.onNodeWithText("Reset").assertIsNotEnabled()
    }

    @Test
    fun resetCalibrationCallsBack() {
        profile = Profile(strideCalibration = 1.08f, strideSlope = 0.002f)
        calibration = CalibrationInfo(3, 95, 110, Confidence.MEDIUM)
        show(HealthUiState.Loading)
        rule.onNodeWithText("Reset").performClick()
        assertEquals(1, resets)
    }

    @Test
    fun resetIsOfferedWhenOnlyWalksExist() {
        calibration = CalibrationInfo(1, 100, 100, Confidence.LOW)
        show(HealthUiState.Loading)
        rule.onNodeWithText("Reset").assertIsEnabled()
    }

    @Test
    fun customStrideHidesCalibrationDetails() {
        profile = Profile(manualStrideCm = 78f)
        show(HealthUiState.Loading)
        rule.onNodeWithText("Using your custom stride.").assertIsDisplayed()
        rule.onNodeWithText("Calibration x1.00 - Not calibrated yet").assertDoesNotExist()
    }

    @Test
    fun themeChoiceIsReported() {
        show(HealthUiState.Loading)
        rule.onNodeWithText("Dark").performClick()
        assertEquals(ThemeMode.DARK, appearanceChanges.last().theme)
    }

    @Test
    fun motionChoiceIsReported() {
        show(HealthUiState.Loading)
        rule.onNodeWithText("Standard").performClick()
        assertEquals(MotionMode.STANDARD, appearanceChanges.last().motion)
    }

    @Test
    fun accentSwatchesAreReported() {
        show(HealthUiState.Loading)
        rule.onNodeWithContentDescription("Teal accent").performClick()
        assertEquals(Accent.TEAL, appearanceChanges.last().accent)
        rule.onNodeWithContentDescription("Wallpaper accent").performClick()
        assertEquals(Accent.WALLPAPER, appearanceChanges.last().accent)
    }

    @Test
    fun wallpaperSwatchIsHiddenWhereUnavailable() {
        wallpaper = false
        show(HealthUiState.Loading)
        rule.onNodeWithContentDescription("Wallpaper accent").assertDoesNotExist()
        rule.onNodeWithContentDescription("Olive accent").assertIsDisplayed()
    }

    @Test
    fun currentAccentIsNamed() {
        appearance = Appearance(accent = Accent.TERRACOTTA)
        show(HealthUiState.Loading)
        rule.onNodeWithText("Terracotta").assertIsDisplayed()
    }

    @Test
    fun themeCaptionFollowsTheSystem() {
        show(HealthUiState.Loading)
        rule.onNodeWithText("Following system (light)").assertIsDisplayed()
    }

    @Test
    fun explicitThemeHasNoFollowingCaption() {
        appearance = Appearance(theme = ThemeMode.DARK)
        show(HealthUiState.Loading)
        rule.onNodeWithText("Following system (light)").assertDoesNotExist()
    }

    @Test
    fun motionCaptionDescribesTheScheme() {
        show(HealthUiState.Loading)
        rule.onNodeWithText("Springy and bouncy").assertIsDisplayed()
    }

    @Test
    fun strideShowsTheCurrentLength() {
        profile = Profile(heightCm = 170f, strideCalibration = 1f)
        show(HealthUiState.Loading)
        rule.onNodeWithText("cm walking stride").assertIsDisplayed()
    }

    @Test
    fun confidenceBarsDescribeTheLevel() {
        calibration = CalibrationInfo(5, 95, 115, Confidence.HIGH)
        show(HealthUiState.Loading)
        rule.onNodeWithContentDescription("Confidence 3 of 3").assertIsDisplayed()
    }

    @Test
    fun customStrideIsHiddenUntilAdvancedIsOpened() {
        show(HealthUiState.Loading)
        rule.onNodeWithText("Custom stride (cm, optional)").assertDoesNotExist()
        rule.onNodeWithText("Advanced").performClick()
        rule.onNodeWithText("Custom stride (cm, optional)").assertIsDisplayed()
    }

    @Test
    fun advancedStartsOpenWhenACustomStrideIsSet() {
        profile = Profile(manualStrideCm = 78f)
        show(HealthUiState.Loading)
        rule.onNodeWithText("Custom stride (cm, optional)").assertIsDisplayed()
        rule.onNodeWithText("Reset").assertDoesNotExist()
    }

    @Test
    fun customStrideInputIsReportedWhenValid() {
        show(HealthUiState.Loading)
        rule.onNodeWithText("Advanced").performClick()
        rule.onNodeWithText("Custom stride (cm, optional)").performTextInput("80")
        assertEquals(80f, profileChanges.last().manualStrideCm)
        rule.onNodeWithText("Custom stride (cm, optional)").performTextClearance()
        assertEquals(null, profileChanges.last().manualStrideCm)
    }

    @Test
    fun goalHeightWeightAndSexAreReported() {
        show(HealthUiState.Loading)
        rule.onNodeWithContentDescription("Increase Height (cm)").performClick()
        assertEquals(Profile().heightCm + 1f, profileChanges.last().heightCm)
        rule.onNodeWithContentDescription("Decrease Weight (kg)").performClick()
        assertEquals(Profile().weightKg - 1f, profileChanges.last().weightKg)
        rule.onNodeWithText("Female").performClick()
        assertEquals(Sex.FEMALE, profileChanges.last().sex)
        rule.onNodeWithContentDescription("Daily goal").performSemanticsAction(SemanticsActions.SetProgress) { it(12_000f) }
        assertEquals(12_000, profileChanges.last().dailyGoal)
    }

    @Test
    fun notificationSwitchIsShownAndToggled() {
        show(HealthUiState.Loading)
        rule.onNodeWithText("Notification").assertIsDisplayed()
        rule.onNodeWithText("Step notification").performClick()
        assertEquals(false, notificationChanges.last())
    }

    @Test
    fun offNotificationSwitchTurnsBackOn() {
        stepNotification = false
        show(HealthUiState.Loading)
        rule.onNodeWithText("Step notification").performClick()
        assertEquals(true, notificationChanges.last())
    }

    @Test
    fun notificationSwitchExplainsWhatOffMeans() {
        show(HealthUiState.Loading)
        rule.onNodeWithText("Today's steps in the notification shade. Off stops the always-on step service; your phone still counts steps and catches up when you open Step.").assertIsDisplayed()
    }

    @Test
    fun widgetOptionIsShownAndToggled() {
        show(HealthUiState.Loading)
        rule.onNodeWithText("Home screen widget").assertIsDisplayed()
        rule.onNodeWithText("Hourly pulse strip").performClick()
        assertEquals(WidgetOptions(pulseStrip = false), widgetChanges.last())
    }

    @Test
    fun turnedOffPulseStripIsReflectedInTheSwitch() {
        widgetOptions = WidgetOptions(pulseStrip = false)
        show(HealthUiState.Loading)
        rule.onNodeWithText("Hourly pulse strip").performClick()
        assertEquals(WidgetOptions(pulseStrip = true), widgetChanges.last())
    }

    @Test
    fun thereIsNoWalkButtonOption() {
        show(HealthUiState.Loading)
        rule.onNodeWithText("Quick walk button").assertDoesNotExist()
    }

    @Test
    fun healthConnectIsLabelledReadOnly() {
        show(HealthUiState.NotConnected)
        rule.onNodeWithText("Read-only").assertIsDisplayed()
    }

    @Test
    fun syncTimeFormatting() {
        assertEquals("11 Mar, 09:30", formatSyncTime(1_773_221_400_000, ZoneId.of("UTC"), Locale.US))
    }
}
