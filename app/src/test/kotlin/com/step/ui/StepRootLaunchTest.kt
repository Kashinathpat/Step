package com.step.ui

import org.junit.Assert.assertNull
import com.step.data.WalkSessionEntity
import android.app.Application
import android.content.Intent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.step.MainActivity
import com.step.StepApp
import com.step.data.StepDatabase
import com.step.data.inMemoryDb
import com.step.data.tempProfileRepository
import com.step.testContainer
import com.step.ui.theme.StepTheme
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.rules.RuleChain
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h900dp")
class StepRootLaunchTest {
    private val rule = createComposeRule()
    private val folder = TemporaryFolder()
    private val database = object : ExternalResource() {
        override fun before() {
            db = inMemoryDb(app)
            val profiles = tempProfileRepository(folder.root)
            runBlocking { profiles.markOnboarded() }
            app.container = testContainer(db, profiles)
        }

        override fun after() = db.close()
    }

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(folder).around(database).around(rule)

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
    @Config(qualifiers = "w411dp-h2000dp")
    fun historyKeepsItsViewAndDayAfterADayPage() {
        rule.setContent { StepTheme { StepRoot(app.container, true, {}, {}) } }
        waitForToday()
        rule.onNodeWithText("History").performClick()
        rule.onNodeWithText("Month").performClick()
        rule.waitUntil(5_000) { rule.onAllNodes(hasText("Calendar")).fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithText("Calendar").performClick()
        val first = LocalDate.now().withDayOfMonth(1).format(DateTimeFormatter.ofPattern("EEEE, d MMMM"))
        rule.onNodeWithContentDescription("$first, 0 steps").performClick()
        rule.onNodeWithText("Details").performClick()
        rule.onNodeWithContentDescription("Back").performClick()
        rule.onNodeWithText("Goal met").assertIsDisplayed()
        rule.onNodeWithContentDescription("$first, 0 steps").assertIsSelected()
    }

    @Test
    @Config(qualifiers = "w411dp-h2000dp")
    fun aDeletedWalkCanBeBroughtBack() {
        val session = WalkSessionEntity(startMillis = 1_797_000_000_000, endMillis = 1_797_002_300_000, distanceMeters = 3_420.0, steps = 4_480, movingMillis = 2_300_000, calibratedTo = null)
        val id = runBlocking { app.container.walks.save(session, emptyList()) }
        rule.setContent { StepTheme { StepRoot(app.container, true, {}, {}) } }
        waitForToday()
        rule.onNodeWithText("Walk").performClick()
        waitForText("3.42 km")
        rule.onNodeWithText("3.42 km").performClick()
        waitForText("calories")
        rule.onNodeWithContentDescription("Delete walk").performClick()
        waitForText("Undo")
        assertNull(runBlocking { app.container.walks.session(id) })
        rule.onNodeWithText("No walks yet").assertIsDisplayed()
        rule.onNodeWithText("Undo").performClick()
        waitForText("3.42 km")
        assertEquals(id, runBlocking { app.container.walks.session(id)?.id })
    }

    private fun waitForText(text: String) = rule.waitUntil(5_000) { rule.onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty() }

    private fun waitForToday() = rule.waitUntil(5_000) {
        rule.onAllNodes(hasContentDescription("of 8,000 steps", substring = true)).fetchSemanticsNodes().isNotEmpty()
    }
}
