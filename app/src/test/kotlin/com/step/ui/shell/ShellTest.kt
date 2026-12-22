package com.step.ui.shell

import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.step.domain.SpeedPoint
import com.step.domain.WalkSnapshot
import com.step.ui.theme.StepTheme
import com.step.ui.walkBannerText
import com.step.walk.WalkState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ShellTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun navBarShowsAllThreeTabsWithTheCurrentOneSelected() {
        rule.setContent { StepTheme { StepNavBar(Tab.History, {}) } }
        rule.onNodeWithText("Today").assertIsNotSelected()
        rule.onNodeWithText("History").assertIsSelected()
        rule.onNodeWithText("Walk").assertIsNotSelected()
    }

    @Test
    fun navBarReportsTheTappedTab() {
        val taps = mutableListOf<Tab>()
        rule.setContent { StepTheme { StepNavBar(Tab.Today, { taps += it }) } }
        rule.onNodeWithText("Walk").performClick()
        rule.onNodeWithText("History").performClick()
        assertEquals(listOf(Tab.Walk, Tab.History), taps)
    }

    @Test
    fun navBarSelectionFollowsState() {
        var tab by mutableStateOf(Tab.Today)
        rule.setContent { StepTheme { StepNavBar(tab, { tab = it }) } }
        rule.onNodeWithText("Walk").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("Walk").assertIsSelected()
        rule.onNodeWithText("Today").assertIsNotSelected()
    }

    @Test
    fun topBarShowsTitleAndOpensSettings() {
        var opened = 0
        rule.setContent { StepTheme { StepTopBar("History", { opened++ }) } }
        rule.onNodeWithText("History").assertIsDisplayed()
        rule.onNodeWithContentDescription("Settings").performClick()
        assertEquals(1, opened)
    }

    @Test
    fun bannerShowsTextAndIsClickable() {
        var clicks = 0
        rule.setContent { StepTheme { ActiveWalkBanner("2.34 km \u00B7 26:52", { clicks++ }) } }
        rule.onNodeWithText("2.34 km \u00B7 26:52").performClick()
        assertEquals(1, clicks)
    }

    @Test
    fun settingsSheetIsHiddenUntilOpened() {
        var visible by mutableStateOf(false)
        rule.setContent { StepTheme { SettingsSheet(visible, { visible = false }) { Text("sheet body") } } }
        rule.onNodeWithText("sheet body").assertDoesNotExist()
        visible = true
        rule.waitForIdle()
        rule.onNodeWithText("sheet body").assertIsDisplayed()
        rule.onNodeWithText("Settings").assertIsDisplayed()
    }

    @Test
    fun settingsSheetBackButtonCloses() {
        var visible by mutableStateOf(true)
        rule.setContent { StepTheme { SettingsSheet(visible, { visible = false }) { Text("sheet body") } } }
        rule.onNodeWithContentDescription("Back").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("sheet body").assertDoesNotExist()
    }

    @Test
    fun shellShowsTitleNavBarAndContent() {
        rule.setContent { StepTheme { StepShell(Tab.Today, {}, "Today", {}, null, {}) { Text("page content") } } }
        rule.onNodeWithText("page content").assertIsDisplayed()
        rule.onNodeWithContentDescription("Settings").assertIsDisplayed()
        rule.onNodeWithText("Walk").assertIsDisplayed()
    }

    @Test
    fun shellHidesTheTopBarWhenThereIsNoTitle() {
        rule.setContent { StepTheme { StepShell(Tab.History, {}, null, {}, null, {}) { Text("detail") } } }
        rule.onNodeWithContentDescription("Settings").assertDoesNotExist()
        rule.onNodeWithText("detail").assertIsDisplayed()
    }

    @Test
    fun shellShowsTheWalkBannerOnlyWhenGiven() {
        var banner by mutableStateOf<String?>(null)
        var taps = 0
        rule.setContent { StepTheme { StepShell(Tab.Today, {}, "Today", {}, banner, { taps++ }) { Text("x") } } }
        rule.onNodeWithText("1.20 km \u00B7 10:00").assertDoesNotExist()
        banner = "1.20 km \u00B7 10:00"
        rule.waitForIdle()
        rule.onNodeWithText("1.20 km \u00B7 10:00").performClick()
        assertEquals(1, taps)
        banner = null
        rule.waitForIdle()
        rule.onNodeWithText("1.20 km \u00B7 10:00").assertDoesNotExist()
    }

    @Test
    fun shellForwardsDockAndSettingsTaps() {
        val tabs = mutableListOf<Tab>()
        var settings = 0
        rule.setContent { StepTheme { StepShell(Tab.Today, { tabs += it }, "Today", { settings++ }, null, {}) { Text("x") } } }
        rule.onNodeWithText("History").performClick()
        rule.onNodeWithContentDescription("Settings").performClick()
        assertEquals(listOf(Tab.History), tabs)
        assertEquals(1, settings)
    }

    @Test
    fun pausedWalkBannerSaysSo() {
        val snapshot = WalkSnapshot(2_340.0, 1_612_000, null, 0, emptyList(), emptyList(), paused = true)
        assertEquals("Paused \u00B7 2.34 km \u00B7 26:52", walkBannerText(WalkState.Active(snapshot, 0, true, 0)))
    }

    @Test
    fun walkBannerTextShowsDistanceAndTime() {
        val snapshot = WalkSnapshot(2_340.0, 1_612_000, null, 0, emptyList(), listOf(SpeedPoint(100.0, 5.0)))
        assertEquals("2.34 km \u00B7 26:52", walkBannerText(WalkState.Active(snapshot, 0, true, 0)))
    }

    @Test
    fun contentGetsMoreRoomWhileTheWalkBannerShows() {
        var banner by mutableStateOf<String?>(null)
        var bottom = 0.dp
        rule.setContent {
            StepTheme { StepShell(Tab.Today, {}, "Today", {}, banner, {}) { bottom = it.calculateBottomPadding() } }
        }
        rule.waitForIdle()
        val resting = bottom
        banner = "2.34 km"
        rule.waitForIdle()
        assertTrue(bottom > resting)
    }

    @Test
    fun snackbarShowsAboveTheNavBarWithItsAction() {
        val host = SnackbarHostState()
        var result: SnackbarResult? = null
        rule.setContent {
            StepTheme { StepShell(Tab.Walk, {}, "Walk", {}, null, {}, snackbar = host) { } }
            LaunchedEffect(Unit) { result = host.showSnackbar("Walk deleted", "Undo") }
        }
        rule.onNodeWithText("Walk deleted").assertIsDisplayed()
        rule.onNodeWithText("Undo").performClick()
        rule.waitForIdle()
        assertEquals(SnackbarResult.ActionPerformed, result)
    }
}
