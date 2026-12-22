package com.step.ui

import android.app.Application
import android.content.Intent
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.step.MainActivity
import com.step.StepApp
import com.step.data.StepDatabase
import com.step.data.inMemoryDb
import com.step.data.memoryProfileRepository
import com.step.domain.Calibration
import com.step.domain.TrackPoint
import com.step.testContainer
import com.step.ui.theme.StepTheme
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h900dp")
class StepRootLaunchTest {
    private val rule = createComposeRule()
    private val database = object : ExternalResource() {
        override fun before() {
            db = inMemoryDb(app)
            val profiles = memoryProfileRepository()
            runBlocking { profiles.markOnboarded() }
            app.container = testContainer(db, profiles)
        }

        override fun after() = db.close()
    }

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(database).around(rule)

    private val app = ApplicationProvider.getApplicationContext<Application>() as StepApp
    private lateinit var db: StepDatabase

    @Test
    fun startsOnTheTodayTab() {
        rule.setContent { StepTheme { StepRoot(app.container, true, {}, {}) } }
        waitForToday()
    }

    @Test
    fun anOpenTodayRequestIsConsumedAndLeavesTheTodayTab() {
        var handled = 0
        rule.setContent { StepTheme { StepRoot(app.container, true, {}, {}, openTodayRequest = true, onOpenTodayHandled = { handled++ }) } }
        waitForToday()
        assertEquals(1, handled)
    }

    @Test
    fun theTodayIntentTargetsTheMainActivity() {
        val intent: Intent = MainActivity.openTodayIntent(app)
        assertEquals(MainActivity.ACTION_OPEN_TODAY, intent.action)
        assertEquals(MainActivity::class.java.name, intent.component?.className)
    }

    @Test
    fun tappingADayOpensItAndBackReturnsToToday() {
        rule.setContent { StepTheme { StepRoot(app.container, true, {}, {}) } }
        waitForToday()
        rule.waitUntil(5_000) { rule.onAllNodes(hasText("Last 7 days")).fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithContentDescription("Today, 0 steps").performClick()
        rule.onNodeWithText("Last 7 days").assertDoesNotExist()
        rule.onNodeWithContentDescription("Back").performClick()
        waitForToday()
    }

    @Test
    fun startWalkOnTodayGoesToTheWalkTab() {
        rule.setContent { StepTheme { StepRoot(app.container, true, {}, {}) } }
        waitForToday()
        rule.onNodeWithContentDescription("Start walk").performClick()
        rule.onNodeWithText("How far today?").assertExists()
    }

    @Test
    fun aWalkSavedAfterACutIsAnnouncedAndCanBeOpened() {
        val points = listOf(TrackPoint(1_000, 12.0, 77.0, 0.0), TrackPoint(601_000, 12.007, 77.0, 780.0))
        runBlocking {
            app.container.walks.saveDraft(1_000, 601_000, 1_000, points)
            app.container.walkRecorder.recoverLostWalk()
        }
        rule.setContent { StepTheme { StepRoot(app.container, true, {}, {}) } }
        waitForText("Your last walk was cut short, but it is saved")
        rule.onNodeWithText("View").performClick()
        rule.waitUntil(5_000) { rule.onAllNodes(hasContentDescription("Back")).fetchSemanticsNodes().isNotEmpty() }
        rule.waitUntil(5_000) { app.container.walkRecorder.recoveredWalk.value == null }
    }

    @Test
    fun undoBringsBackTheStrideCalibrationAfterAReset() {
        val learned = Calibration(0.93f, 0.002f)
        runBlocking { app.container.profiles.setCalibration(learned) }
        fun saved() = runBlocking { app.container.profiles.current() }.let { Calibration(it.strideCalibration, it.strideSlope) }
        rule.setContent { StepTheme { StepRoot(app.container, true, {}, {}) } }
        waitForToday()
        rule.onNodeWithContentDescription("Settings").performClick()
        waitForText("Reset")
        rule.onNodeWithText("Reset").performScrollTo().performClick()
        waitForText("Stride calibration reset")
        assertEquals(Calibration.NEUTRAL, saved())
        rule.onNodeWithText("Undo").performClick()
        rule.waitUntil(5_000) { saved() == learned }
    }

    private fun waitForText(text: String) = rule.waitUntil(5_000) { rule.onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty() }

    private fun waitForToday() = rule.waitUntil(5_000) {
        rule.onAllNodes(hasContentDescription("of 8,000 steps", substring = true)).fetchSemanticsNodes().isNotEmpty()
    }
}
