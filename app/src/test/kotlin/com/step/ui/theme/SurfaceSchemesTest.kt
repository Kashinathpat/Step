package com.step.ui.theme

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.step.domain.Accent
import com.step.domain.Appearance
import com.step.domain.ThemeMode
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment

@RunWith(AndroidJUnit4::class)
class SurfaceSchemesTest {
    private val context get() = ApplicationProvider.getApplicationContext<Application>()

    private fun primary(dark: Boolean, accent: Accent = Accent.CLAY) = StepPalettes.scheme(accent, dark).primary

    @Test
    fun theSystemThemeFollowsNightMode() {
        val system = Appearance(ThemeMode.SYSTEM, Accent.CLAY)
        RuntimeEnvironment.setQualifiers("night")
        assertEquals(primary(dark = true), SurfaceSchemes.widget(context, system).primary)
        RuntimeEnvironment.setQualifiers("notnight")
        assertEquals(primary(dark = false), SurfaceSchemes.widget(context, system).primary)
    }

    @Test
    fun aChosenThemeWinsOnWidgetsButNotInTheShade() {
        val dark = Appearance(ThemeMode.DARK, Accent.CLAY)
        RuntimeEnvironment.setQualifiers("notnight")
        assertEquals(primary(dark = true), SurfaceSchemes.widget(context, dark).primary)
        assertEquals(primary(dark = false), SurfaceSchemes.notification(context, dark).primary)
    }
}
