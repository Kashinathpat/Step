package com.step.ui.walk

import android.Manifest
import android.app.Application
import android.location.LocationManager
import android.os.Looper
import android.provider.Settings
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.step.StepApp
import com.step.data.StepDatabase
import com.step.data.inMemoryDb
import com.step.data.tempProfileRepository
import com.step.service.WalkSessionService
import com.step.testContainer
import com.step.ui.WalkRoute
import com.step.ui.theme.StepTheme
import com.step.walk.FakeLocationSource
import com.step.walk.WalkState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.rules.RuleChain
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h2000dp")
class WalkRouteTest {
    private val rule = createComposeRule()
    private val folder = TemporaryFolder()
    private val database = object : ExternalResource() {
        override fun before() {
            db = inMemoryDb(app)
            app.container = testContainer(db, tempProfileRepository(folder.root), location = location)
            shadowOf(app).grantPermissions(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
            manager.setProviderEnabled(LocationManager.GPS_PROVIDER, true)
        }

        override fun after() = db.close()
    }

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(folder).around(database).around(rule)

    private val app = ApplicationProvider.getApplicationContext<Application>() as StepApp
    private val location = FakeLocationSource()
    private val manager get() = shadowOf(app.getSystemService(LocationManager::class.java))
    private lateinit var db: StepDatabase

    private var tooShort = 0

    private fun show() = rule.setContent { StepTheme { WalkRoute(app.container, PaddingValues(), {}, { tooShort++ }) } }

    private fun waitForText(text: String) = rule.waitUntil(5_000) { rule.onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty() }

    private fun toggleGps(enabled: Boolean) {
        manager.setProviderEnabled(LocationManager.GPS_PROVIDER, enabled)
        shadowOf(Looper.getMainLooper()).idle()
        rule.waitForIdle()
    }

    private fun recorderState() = app.container.walkRecorder.state.value

    @Test
    fun startingWithLocationOffAsksToTurnItOnAndDoesNotStart() {
        manager.setProviderEnabled(LocationManager.GPS_PROVIDER, false)
        show()
        rule.onNodeWithText("Start walk").performClick()
        rule.onNodeWithText("Turn on location?").assertIsDisplayed()
        assertEquals(WalkState.Idle, recorderState())
        assertNull(shadowOf(app).nextStartedService)
    }

    @Test
    fun turnOnOpensTheLocationSettings() {
        manager.setProviderEnabled(LocationManager.GPS_PROVIDER, false)
        show()
        rule.onNodeWithText("Start walk").performClick()
        rule.onNodeWithText("Turn on").performClick()
        assertEquals(Settings.ACTION_LOCATION_SOURCE_SETTINGS, shadowOf(app).nextStartedActivity.action)
        rule.onNodeWithText("Turn on location?").assertDoesNotExist()
        assertEquals(WalkState.Idle, recorderState())
    }

    @Test
    fun notNowClosesTheDialogAndOpensNothing() {
        manager.setProviderEnabled(LocationManager.GPS_PROVIDER, false)
        show()
        rule.onNodeWithText("Start walk").performClick()
        rule.onNodeWithText("Not now").performClick()
        rule.onNodeWithText("Turn on location?").assertDoesNotExist()
        assertNull(shadowOf(app).nextStartedActivity)
        assertEquals(WalkState.Idle, recorderState())
    }

    @Test
    fun theIdleCardFollowsLocationBeingSwitchedOnAndOff() {
        show()
        rule.onNodeWithText("GPS Ready").assertIsDisplayed()
        toggleGps(false)
        waitForText("Location is off")
        toggleGps(true)
        waitForText("GPS Ready")
    }

    @Test
    fun startingWithLocationOnBeginsTheWalkAndItsService() {
        show()
        rule.onNodeWithText("Start walk").performClick()
        assertTrue(recorderState() is WalkState.Active)
        val service = shadowOf(app).nextStartedService
        assertNotNull(service)
        assertEquals(WalkSessionService::class.java.name, service.component?.className)
    }

    @Test
    fun withoutAnyPermissionItAsksToAllowLocation() {
        shadowOf(app).denyPermissions(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
        show()
        rule.onNodeWithText("Location needed").assertIsDisplayed()
        rule.onNodeWithText("Allow location").assertIsDisplayed()
        rule.onNodeWithText("Turn on location?").assertDoesNotExist()
    }

    @Test
    fun approximateOnlyAsksForPreciseLocation() {
        shadowOf(app).denyPermissions(Manifest.permission.ACCESS_FINE_LOCATION)
        show()
        rule.onNodeWithText("Precise location needed").assertIsDisplayed()
        rule.onNodeWithText("Allow precise location").assertIsDisplayed()
    }

    @Test
    fun turningLocationOffDuringAWalkShowsTheBannerAndItsShortcut() {
        show()
        rule.onNodeWithText("Start walk").performClick()
        waitForText("SEARCHING GPS")
        location.enabled.value = false
        waitForText("GPS OFF")
        rule.onNodeWithText("Location is off. Distance and pace stop updating until you turn it back on.").assertIsDisplayed()
        rule.onNodeWithText("Turn on").performClick()
        assertEquals(Settings.ACTION_LOCATION_SOURCE_SETTINGS, shadowOf(app).nextStartedActivity.action)
    }

    @Test
    fun theBannerGoesAwayWhenLocationComesBack() {
        show()
        rule.onNodeWithText("Start walk").performClick()
        location.enabled.value = false
        waitForText("GPS OFF")
        location.enabled.value = true
        rule.waitUntil(5_000) { rule.onAllNodes(hasText("GPS OFF")).fetchSemanticsNodes().isEmpty() }
        rule.onNodeWithText("Turn on").assertDoesNotExist()
    }

    @Test
    fun aWalkWithNoDistanceReportsItIsTooShort() {
        show()
        rule.onNodeWithText("Start walk").performClick()
        rule.onNode(hasContentDescription("Hold to stop and save")).performTouchInput { down(center) }
        rule.waitUntil(5_000) { tooShort == 1 }
        assertEquals(WalkState.Idle, recorderState())
    }
}
