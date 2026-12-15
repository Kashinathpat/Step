package com.step.service

import android.app.Application
import android.app.Notification
import android.app.NotificationManager
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.step.StepApp
import com.step.data.StepDatabase
import com.step.data.inMemoryDb
import com.step.data.tempProfileRepository
import com.step.testContainer
import com.step.tracking.FakeStepSensorSource
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLooper

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class StepTrackingServiceTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val app = ApplicationProvider.getApplicationContext<Application>() as StepApp
    private lateinit var db: StepDatabase

    @Before
    fun setUp() {
        db = inMemoryDb(app)
    }

    @After
    fun tearDown() = db.close()

    private fun waitUntil(condition: () -> Boolean) {
        val deadline = System.currentTimeMillis() + 5_000
        while (!condition() && System.currentTimeMillis() < deadline) {
            ShadowLooper.idleMainLooper()
            Thread.sleep(10)
        }
        assertTrue(condition())
    }

    private fun posted(): List<Notification> =
        shadowOf(app.getSystemService(NotificationManager::class.java)).allNotifications

    @Test
    fun startsWithAPlainPlaceholderThenShowsTheRichNotification() {
        app.container = testContainer(db, tempProfileRepository(folder.root))
        val service = Robolectric.buildService(StepTrackingService::class.java).create().get()
        val placeholder = shadowOf(service).lastForegroundNotification
        assertNotNull(placeholder)
        assertFalse(placeholder.extras.getBoolean("android.contains.customView"))
        waitUntil { posted().any { it.extras.getBoolean("android.contains.customView") } }
        val rich = posted().first { it.extras.getBoolean("android.contains.customView") }
        assertNull(rich.actions)
        assertEquals("0 steps", rich.extras.getCharSequence(Notification.EXTRA_TITLE).toString())
        assertNull(rich.bigContentView)
    }

    @Test
    fun stopsItselfWithoutAStepSensor() {
        app.container = testContainer(db, tempProfileRepository(folder.root), FakeStepSensorSource(available = false))
        val service = Robolectric.buildService(StepTrackingService::class.java).create().get()
        assertTrue(shadowOf(service).isStoppedBySelf)
    }
}
