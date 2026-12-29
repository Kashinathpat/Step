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
class SettingsContentTest {
    private val autoPauseChanges = mutableListOf<Boolean>()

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
    private val appearanceChanges = mutableListOf<Appearance>()
    private var calibration = CalibrationInfo.NONE
    private var profile = Profile()
    private val opened = mutableListOf<GuidanceAction>()
    private val profileChanges = mutableListOf<Profile>()
    private var widgetOptions = WidgetOptions()
    private val widgetChanges = mutableListOf<WidgetOptions>()
    private var stepNotification = true
    private val notificationChanges = mutableListOf<Boolean>()

    private var finished = emptySet<GuidanceAction>()
    private var detected = setOf(GuidanceAction.BATTERY)
    private val ticked = mutableListOf<Pair<GuidanceAction, Boolean>>()

    private fun show(state: HealthUiState) = rule.setContent {
        StepTheme {
            SettingsContent(
                SettingsState(
                    profile, appearance, stepNotification, widgetOptions, true, calibration, state, miui,
                    BackgroundGuidance.steps(manufacturer, detected), finished, detected,
                ),
                SettingsActions(
                    onProfile = { profileChanges += it },
                    onAppearance = { appearanceChanges += it },
                    onStepNotification = { notificationChanges += it },
                    onWidgetOptions = { widgetChanges += it },
                    onAutoPause = { autoPauseChanges += it },
                    onResetCalibration = { resets++ },
                    onConnectHealth = { connect++ },
                    onSyncHealth = { sync++ },
                    onReimportHealth = { reimport++ },
                    onReimportMiui = { miuiReimport++ },
                    onOpenGuidance = { opened += it },
                    onFinishGuidance = { action, done -> ticked += action to done },
                ),
                PaddingValues(),
            )
        }
    }

    private fun textStarts(text: String) = rule.onNodeWithText(text, substring = true)

    @Test
    fun notConnectedOffersConnect() {
        show(HealthUiState.NotConnected)
        rule.onNodeWithText("Connect").performClick()
        assertEquals(1, connect)
    }

    @Test
    fun unavailableAndUpdateRequiredExplainThemselves() {
        show(HealthUiState.Unavailable)
        rule.onNodeWithText("Not available on this phone.").assertIsDisplayed()
    }

    @Test
    fun updateRequiredExplainsItself() {
        show(HealthUiState.UpdateRequired)
        rule.onNodeWithText("Update Health Connect from the Play Store to import your steps.").assertIsDisplayed()
    }

    @Test
    fun connectedShowsSyncActions() {
        show(HealthUiState.Connected(lastSyncMillis = null, syncing = false, failed = false))
        textStarts("Connected. Read-only").assertIsDisplayed()
        rule.onNodeWithText("Sync now").performClick()
        rule.onNodeWithText("Re-import").performClick()
        assertEquals(1, sync)
        assertEquals(1, reimport)
    }

    @Test
    fun syncingDisablesActions() {
        show(HealthUiState.Connected(lastSyncMillis = 1L, syncing = true, failed = false))
        textStarts("Working on it").assertIsDisplayed()
        rule.onNodeWithText("Sync now").assertIsNotEnabled()
    }

    @Test
    fun failureIsShown() {
        show(HealthUiState.Connected(lastSyncMillis = 1L, syncing = false, failed = true))
        textStarts("The last try failed.").assertIsDisplayed()
    }

    @Test
    fun missingAccessToPastDataIsExplainedAndCanBeAllowed() {
        show(HealthUiState.Connected(lastSyncMillis = 1L, syncing = false, failed = false, hasHistory = false))
        rule.onNodeWithText("Only the last 30 days", substring = true).assertExists()
        rule.onNodeWithText("Allow past data").performClick()
        assertEquals(1, connect)
    }

    @Test
    fun missingBackgroundAccessIsExplainedAndCanBeAllowed() {
        show(HealthUiState.Connected(lastSyncMillis = 1L, syncing = false, failed = false, backgroundMissing = true))
        rule.onNodeWithText("syncs only while Step is open", substring = true).assertExists()
        rule.onNodeWithText("Allow past data").assertDoesNotExist()
        rule.onNodeWithText("Allow in background").performClick()
        assertEquals(1, connect)
    }

    @Test
    fun connectedStatesItIsReadOnly() {
        show(HealthUiState.Connected(lastSyncMillis = null, syncing = false, failed = false))
        textStarts("Step never changes your data.").assertIsDisplayed()
    }

    @Test
    fun otherPhonesGetOnlyTheBatteryStep() {
        show(HealthUiState.Loading)
        rule.onNodeWithText("0 of 1 done").assertIsDisplayed()
        rule.onNodeWithText("Unrestricted battery use").performClick()
        assertEquals(listOf(GuidanceAction.BATTERY), opened)
        rule.onNodeWithText("Autostart").assertDoesNotExist()
    }

    @Test
    fun xiaomiPhonesGetAutostartSteps() {
        manufacturer = "Xiaomi"
        show(HealthUiState.Loading)
        rule.onNodeWithText("Autostart").performClick()
        rule.onNodeWithText("Battery saver: No restrictions").performClick()
        assertEquals(listOf(GuidanceAction.AUTOSTART, GuidanceAction.APP_DETAILS), opened)
        assertEquals("opening a screen does not claim it is done", 0, ticked.size)
    }

    @Test
    fun onlyStepsAndroidCannotCheckAreTickedByHand() {
        manufacturer = "Xiaomi"
        finished = setOf(GuidanceAction.BATTERY)
        show(HealthUiState.Loading)
        rule.onNodeWithText("1 of 3 done").assertIsDisplayed()
        rule.onNodeWithContentDescription("Autostart: not done").performClick()
        assertEquals(listOf(GuidanceAction.AUTOSTART to true), ticked)
        rule.onNodeWithContentDescription("Unrestricted battery use: done", substring = true).performClick()
        assertEquals(1, ticked.size)
    }

    @Test
    fun aDetectedAutostartNeedsNoTick() {
        manufacturer = "Xiaomi"
        detected = setOf(GuidanceAction.BATTERY, GuidanceAction.AUTOSTART)
        show(HealthUiState.Loading)
        rule.onNodeWithText("MIUI stops background apps without it.").assertIsDisplayed()
        rule.onNodeWithContentDescription("Autostart: not done", substring = true).performClick()
        assertEquals(0, ticked.size)
        rule.onNodeWithContentDescription("Battery saver: No restrictions: not done").performClick()
        assertEquals(listOf(GuidanceAction.APP_DETAILS to true), ticked)
    }

    @Test
    fun realmeAutoLaunchIsTickedByHand() {
        manufacturer = "realme"
        show(HealthUiState.Loading)
        rule.onNodeWithText("0 of 2 done").assertIsDisplayed()
        rule.onNodeWithContentDescription("Allow auto launch: not done").performClick()
        assertEquals(listOf(GuidanceAction.AUTOSTART to true), ticked)
    }

    @Test
    fun aReportedBatterySaverLeavesTwoStepsAndNothingToTick() {
        manufacturer = "Xiaomi"
        detected = GuidanceAction.entries.toSet()
        finished = setOf(GuidanceAction.AUTOSTART)
        show(HealthUiState.Loading)
        rule.onNodeWithText("1 of 2 done").assertIsDisplayed()
        rule.onNodeWithText("Unrestricted battery use").assertDoesNotExist()
        rule.onNodeWithText("App info, then Battery saver.").assertIsDisplayed()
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
        textStarts("Ready to import. Includes days before").assertIsDisplayed()
        rule.onNodeWithText("Re-import").performClick()
        assertEquals(1, miuiReimport)
    }

    @Test
    fun xiaomiHistoryShowsFailure() {
        miui = MiuiUiState.Ready(lastSyncMillis = 1L, syncing = false, failed = true)
        show(HealthUiState.Loading)
        textStarts("The last try failed.").assertIsDisplayed()
    }

    @Test
    fun strideRowShowsTheCalibration() {
        profile = Profile(strideCalibration = 1.05f)
        calibration = CalibrationInfo(5, 95, 115, Confidence.HIGH)
        show(HealthUiState.Loading)
        rule.onNodeWithText("Calibration \u00D71.05. From 5 walks, at 95 to 115 steps/min.").assertIsDisplayed()
    }

    @Test
    fun uncalibratedStrideExplainsHowToCalibrate() {
        show(HealthUiState.Loading)
        rule.onNodeWithText("A GPS walk of 300 m or more tunes your stride.").assertIsDisplayed()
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
        rule.onNodeWithText("Your own setting, so walks do not change it.").assertIsDisplayed()
        rule.onNodeWithText("Stride 78.0 cm").assertIsDisplayed()
        textStarts("Calibration").assertDoesNotExist()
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
        rule.onNodeWithContentDescription("Ocean color").performClick()
        assertEquals(Accent.OCEAN, appearanceChanges.last().accent)
        rule.onNodeWithContentDescription("Clay color").performClick()
        assertEquals(Accent.CLAY, appearanceChanges.last().accent)
    }

    @Test
    fun currentAccentIsNamed() {
        appearance = Appearance(accent = Accent.CLAY)
        show(HealthUiState.Loading)
        rule.onNodeWithText("Clay").assertIsDisplayed()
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
        rule.onNodeWithText("Springy").assertIsDisplayed()
    }

    @Test
    fun strideShowsTheCurrentLength() {
        profile = Profile(heightCm = 180f, strideCalibration = 1f)
        show(HealthUiState.Loading)
        rule.onNodeWithText("Stride 74.7 cm").assertIsDisplayed()
    }

    @Test
    fun customStrideIsHiddenUntilAdvancedIsOpened() {
        show(HealthUiState.Loading)
        rule.onNodeWithText("Step length in cm, empty for automatic").assertDoesNotExist()
        rule.onNodeWithText("Custom stride").performClick()
        rule.onNodeWithText("Step length in cm, empty for automatic").assertIsDisplayed()
    }

    @Test
    fun advancedStartsOpenWhenACustomStrideIsSet() {
        profile = Profile(manualStrideCm = 78f)
        show(HealthUiState.Loading)
        rule.onNodeWithText("Step length in cm, empty for automatic").assertIsDisplayed()
        rule.onNodeWithText("Reset").assertDoesNotExist()
    }

    @Test
    fun customStrideInputIsReportedWhenValid() {
        show(HealthUiState.Loading)
        rule.onNodeWithText("Custom stride").performClick()
        rule.onNodeWithText("Step length in cm, empty for automatic").performTextInput("80")
        assertEquals(80f, profileChanges.last().manualStrideCm)
        rule.onNodeWithText("Step length in cm, empty for automatic").performTextClearance()
        assertEquals(null, profileChanges.last().manualStrideCm)
    }

    @Test
    fun goalHeightWeightAndSexAreReported() {
        show(HealthUiState.Loading)
        rule.onNodeWithContentDescription("Increase Height, cm").performClick()
        assertEquals(Profile().heightCm + 1f, profileChanges.last().heightCm)
        rule.onNodeWithContentDescription("Decrease Weight, kg").performClick()
        assertEquals(Profile().weightKg - 1f, profileChanges.last().weightKg)
        rule.onNodeWithText("Female").performClick()
        assertEquals(Sex.FEMALE, profileChanges.last().sex)
        rule.onNodeWithContentDescription("Daily goal").performSemanticsAction(SemanticsActions.SetProgress) { it(12_000f) }
        assertEquals(12_000, profileChanges.last().dailyGoal)
    }

    @Test
    fun notificationSwitchIsShownAndToggled() {
        show(HealthUiState.Loading)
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
        rule.onNodeWithText("Live count in the shade. When off, steps still catch up on opening.").assertIsDisplayed()
    }

    @Test
    fun widgetOptionIsShownAndToggled() {
        show(HealthUiState.Loading)
        rule.onNodeWithText("Hourly chart on 4\u00D72 widget").performClick()
        assertEquals(WidgetOptions(hourlyChart = false), widgetChanges.last())
    }

    @Test
    fun turnedOffPulseStripIsReflectedInTheSwitch() {
        widgetOptions = WidgetOptions(hourlyChart = false)
        show(HealthUiState.Loading)
        rule.onNodeWithText("Hourly chart on 4\u00D72 widget").performClick()
        assertEquals(WidgetOptions(hourlyChart = true), widgetChanges.last())
    }

    @Test
    fun syncTimeFormatting() {
        assertEquals("11 Mar, 09:30", formatSyncTime(1_773_221_400_000, ZoneId.of("UTC"), Locale.US))
    }

    @Test
    fun autoPauseCanBeSwitchedOff() {
        show(HealthUiState.Loading)
        rule.onNodeWithText("Auto-pause").performClick()
        assertEquals(listOf(false), autoPauseChanges)
    }
}
