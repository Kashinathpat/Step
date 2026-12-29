package com.step.walk

import android.app.Application
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import java.util.concurrent.TimeUnit

@RunWith(AndroidJUnit4::class)
class GoogleLocationPromptTest {
    @Test
    fun aPhoneWithoutPlayServicesHasNoPopUp() {
        val prompt = GoogleLocationPrompt(ApplicationProvider.getApplicationContext<Application>())
        val answer = CoroutineScope(Dispatchers.Main).async { prompt.sender() }
        shadowOf(Looper.getMainLooper()).idleFor(3, TimeUnit.SECONDS)
        assertTrue(answer.isCompleted)
        assertNull(answer.getCompleted())
    }
}
