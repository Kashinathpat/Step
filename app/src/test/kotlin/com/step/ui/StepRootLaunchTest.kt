package com.step.ui

import android.app.Application
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.step.AppContainer
import com.step.StepApp
import com.step.data.StepDatabase
import com.step.data.WalkRepository
import com.step.data.StepRepository
import com.step.data.inMemoryDb
import com.step.data.tempProfileRepository
import com.step.healthconnect.FakeHealthDataSource
import com.step.healthconnect.HealthConnectSync
import com.step.miui.FakeMiuiStepSource
import com.step.miui.MiuiStepSync
import com.step.tracking.FakeStepSensorSource
import com.step.tracking.TrackingController
import com.step.ui.theme.StepTheme
import com.step.walk.FakeLocationSource
import com.step.walk.StrideCalibrationUpdater
import com.step.walk.WalkRecorder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h900dp")
class StepRootLaunchTest {
    @get:Rule
    val rule = createComposeRule()

    @get:Rule
    val folder = TemporaryFolder()

    private val app = ApplicationProvider.getApplicationContext<Application>() as StepApp
    private lateinit var db: StepDatabase
    private lateinit var container: AppContainer

    @Before
    fun setUp() {
        db = inMemoryDb(app)
        val profiles = tempProfileRepository(folder.root)
        val source = FakeStepSensorSource()
        val steps = StepRepository(db.stepDao(), db.healthDao(), db.miuiDao(), profiles)
        val walks = WalkRepository(db.walkDao())
        val calibration = StrideCalibrationUpdater(walks, profiles)
        val recorder = WalkRecorder(FakeLocationSource(), source, walks, profiles, calibration, CoroutineScope(Dispatchers.Default))
        container = AppContainer(
            profiles, steps, source, TrackingController(source, steps), HealthConnectSync(FakeHealthDataSource(), db.healthDao(), profiles),
            walks, recorder, calibration, MiuiStepSync(FakeMiuiStepSource(), db.miuiDao(), profiles),
        )
        runBlocking { profiles.markOnboarded() }
    }

    @After
    fun tearDown() = db.close()

    @Test
    fun startsOnTheTodayTab() {
        rule.setContent { StepTheme { StepRoot(container, true, {}, {}) } }
        rule.waitUntil(5_000) { rule.onAllNodesWithTextCount("Today") > 0 }
        rule.onNodeWithText("of 8,000 daily steps").assertIsDisplayed()
    }

    @Test
    fun anOpenWalkRequestSwitchesToTheWalkTabAndIsConsumed() {
        var handled = 0
        rule.setContent { StepTheme { StepRoot(container, true, {}, {}, openWalkRequest = true, onOpenWalkHandled = { handled++ }) } }
        rule.waitUntil(5_000) { rule.onAllNodesWithTextCount("Track a walk with GPS") > 0 }
        rule.onNodeWithText("Track a walk with GPS").assertIsDisplayed()
        assertEquals(1, handled)
    }
}

private fun androidx.compose.ui.test.junit4.ComposeContentTestRule.onAllNodesWithTextCount(text: String): Int =
    onAllNodes(androidx.compose.ui.test.hasText(text)).fetchSemanticsNodes().size
