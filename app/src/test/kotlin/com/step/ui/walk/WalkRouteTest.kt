package com.step.ui.walk

import android.Manifest
import android.app.Activity
import android.app.Application
import android.app.PendingIntent
import android.content.Intent
import android.content.IntentSender
import android.location.LocationManager
import android.os.Looper
import android.provider.Settings
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.core.app.ActivityOptionsCompat
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.step.StepApp
import com.step.data.StepDatabase
import com.step.data.inMemoryDb
import com.step.data.memoryProfileRepository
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
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h2000dp")
class WalkRouteTest {
    private val rule = createComposeRule()
    private val database = object : ExternalResource() {
        override fun before() {
            db = inMemoryDb(app)
            app.container = testContainer(db, memoryProfileRepository(), location = location, locationPrompt = { sender })
            shadowOf(app).grantPermissions(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
            manager.setProviderEnabled(LocationManager.GPS_PROVIDER, true)
        }

        override fun after() = db.close()
    }

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(database).around(rule)

    private val app = ApplicationProvider.getApplicationContext<Application>() as StepApp
    private val location = FakeLocationSource()
    private val manager get() = shadowOf(app.getSystemService(LocationManager::class.java))
    private lateinit var db: StepDatabase

    private var tooShort = 0
    private var sender: IntentSender? = null
    private val launched = mutableListOf<Any?>()
    private var requestCode = 0
    private val results = object : ActivityResultRegistryOwner {
        override val activityResultRegistry = object : ActivityResultRegistry() {
            override fun <I, O> onLaunch(requestCode: Int, contract: ActivityResultContract<I, O>, input: I, options: ActivityOptionsCompat?) {
                launched += input
                this@WalkRouteTest.requestCode = requestCode
            }
        }
    }

    private fun show() = rule.setContent {
        CompositionLocalProvider(LocalActivityResultRegistryOwner provides results) {
            StepTheme { WalkRoute(app.container, PaddingValues(), {}, { tooShort++ }) }
        }
    }

    private fun phoneShowsAPopUp(): IntentSender =
        PendingIntent.getActivity(app, 0, Intent("turn-on-location"), PendingIntent.FLAG_IMMUTABLE).intentSender.also { sender = it }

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
    fun aPhoneWithThePopUpShowsItInsteadOfStepsOwnDialog() {
        val popUp = phoneShowsAPopUp()
        manager.setProviderEnabled(LocationManager.GPS_PROVIDER, false)
        show()
        rule.onNodeWithText("Start walk").performClick()
        rule.waitForIdle()
        assertEquals(listOf(popUp), launched.map { (it as IntentSenderRequest).intentSender })
        rule.onNodeWithText("Turn on location?").assertDoesNotExist()
        assertNull(shadowOf(app).nextStartedActivity)
        assertEquals(WalkState.Idle, recorderState())
    }

    private fun askThenAnswer(resultCode: Int, gpsOn: Boolean) {
        phoneShowsAPopUp()
        manager.setProviderEnabled(LocationManager.GPS_PROVIDER, false)
        show()
        rule.onNodeWithText("Start walk").performClick()
        rule.waitForIdle()
        if (gpsOn) manager.setProviderEnabled(LocationManager.GPS_PROVIDER, true)
        rule.runOnUiThread { results.activityResultRegistry.dispatchResult(requestCode, resultCode, null) }
        shadowOf(Looper.getMainLooper()).idle()
        rule.waitForIdle()
    }

    @Test
    fun turningLocationOnInThePopUpStartsTheWalk() {
        askThenAnswer(Activity.RESULT_OK, gpsOn = true)
        rule.waitUntil(5_000) { recorderState() is WalkState.Active }
        assertEquals(WalkSessionService::class.java.name, shadowOf(app).nextStartedService.component?.className)
    }

    @Test
    fun theWalkStartsWhenGpsComesOnShortlyAfterThePopUp() {
        askThenAnswer(Activity.RESULT_OK, gpsOn = false)
        assertEquals(WalkState.Idle, recorderState())
        toggleGps(true)
        rule.waitUntil(5_000) { recorderState() is WalkState.Active }
    }

    @Test
    fun refusingThePopUpDoesNotStartTheWalkEvenIfLocationComesOnLater() {
        askThenAnswer(Activity.RESULT_CANCELED, gpsOn = false)
        toggleGps(true)
        waitForText("GPS ready")
        assertEquals(WalkState.Idle, recorderState())
        assertNull(shadowOf(app).nextStartedService)
    }

    @Test
    fun theWalkDoesNotStartWhenGpsStaysOffAfterThePopUp() {
        askThenAnswer(Activity.RESULT_OK, gpsOn = false)
        rule.mainClock.advanceTimeBy(6_000)
        toggleGps(true)
        waitForText("GPS ready")
        assertEquals(WalkState.Idle, recorderState())
    }

    @Test
    fun theBannerDuringAWalkUsesThePopUpToo() {
        phoneShowsAPopUp()
        show()
        rule.onNodeWithText("Start walk").performClick()
        location.enabled.value = false
        waitForText("GPS off")
        rule.onNodeWithText("Turn on").performClick()
        rule.waitForIdle()
        assertEquals(1, launched.size)
        assertNull(shadowOf(app).nextStartedActivity)
        assertTrue("the walk carries on", recorderState() is WalkState.Active)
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
        rule.onNodeWithText("GPS ready").assertIsDisplayed()
        toggleGps(false)
        waitForText("Location is off")
        toggleGps(true)
        waitForText("GPS ready")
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
        waitForText("Searching GPS")
        location.enabled.value = false
        waitForText("GPS off")
        rule.onNodeWithText("Location is off. Distance and pace stop updating until you turn it back on.").assertIsDisplayed()
        rule.onNodeWithText("Turn on").performClick()
        assertEquals(Settings.ACTION_LOCATION_SOURCE_SETTINGS, shadowOf(app).nextStartedActivity.action)
    }

    @Test
    fun theBannerGoesAwayWhenLocationComesBack() {
        show()
        rule.onNodeWithText("Start walk").performClick()
        location.enabled.value = false
        waitForText("GPS off")
        location.enabled.value = true
        rule.waitUntil(5_000) { rule.onAllNodes(hasText("GPS off")).fetchSemanticsNodes().isEmpty() }
        rule.onNodeWithText("Turn on").assertDoesNotExist()
    }

    @Test
    fun aWalkWithNoDistanceReportsItIsTooShort() {
        show()
        rule.onNodeWithText("Start walk").performClick()
        rule.onNode(hasContentDescription("Hold to finish")).performTouchInput { down(center) }
        rule.waitUntil(5_000) {
            shadowOf(Looper.getMainLooper()).idle()
            tooShort == 1
        }
        assertEquals(WalkState.Idle, recorderState())
    }
}
