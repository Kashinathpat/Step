package com.step.ui

import android.app.Application
import android.content.Intent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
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

    @Before
    fun setUp() {
        db = inMemoryDb(app)
        val profiles = tempProfileRepository(folder.root)
        runBlocking { profiles.markOnboarded() }
        app.container = testContainer(db, profiles)
    }

    @After
    fun tearDown() = db.close()

    @Test
    fun startsOnTheTodayTab() {
        rule.setContent { StepTheme { StepRoot(app.container, true, {}, {}) } }
        rule.waitUntil(5_000) { rule.onAllNodesWithTextCount("of 8,000 daily steps") > 0 }
        rule.onNodeWithText("of 8,000 daily steps").assertIsDisplayed()
    }

    @Test
    fun anOpenTodayRequestIsConsumedAndLeavesTheTodayTab() {
        var handled = 0
        rule.setContent { StepTheme { StepRoot(app.container, true, {}, {}, openTodayRequest = true, onOpenTodayHandled = { handled++ }) } }
        rule.waitUntil(5_000) { rule.onAllNodesWithTextCount("of 8,000 daily steps") > 0 }
        rule.onNodeWithText("of 8,000 daily steps").assertIsDisplayed()
        assertEquals(1, handled)
    }

    @Test
    fun theTodayIntentTargetsTheMainActivity() {
        val intent: Intent = MainActivity.openTodayIntent(app)
        assertEquals(MainActivity.ACTION_OPEN_TODAY, intent.action)
        assertEquals(MainActivity::class.java.name, intent.component?.className)
    }
}

private fun androidx.compose.ui.test.junit4.ComposeContentTestRule.onAllNodesWithTextCount(text: String): Int =
    onAllNodes(androidx.compose.ui.test.hasText(text)).fetchSemanticsNodes().size
