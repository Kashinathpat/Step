package com.step.miui

import android.Manifest
import android.app.Application
import android.content.ContentProvider
import android.content.ContentValues
import android.content.pm.ProviderInfo
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.step.domain.StepInterval
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf

@RunWith(AndroidJUnit4::class)
class AndroidMiuiStepSourceTest {
    class Provider : ContentProvider() {
        var answers = true
        var asked: List<String> = emptyList()

        override fun onCreate() = true

        override fun query(uri: Uri, columns: Array<String>?, where: String?, args: Array<String>?, order: String?): Cursor? {
            asked = args.orEmpty().toList()
            return if (answers) MatrixCursor(columns).apply { addRow(arrayOf(10L, 20L, 30)) } else null
        }

        override fun getType(uri: Uri): String? = null
        override fun insert(uri: Uri, values: ContentValues?): Uri? = null
        override fun delete(uri: Uri, where: String?, args: Array<String>?) = 0
        override fun update(uri: Uri, values: ContentValues?, where: String?, args: Array<String>?) = 0
    }

    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val source = AndroidMiuiStepSource(app)

    private fun installProvider(): Provider {
        val info = ProviderInfo().apply {
            authority = "com.miui.providers.steps"
            name = Provider::class.java.name
            packageName = "com.miui.rom"
        }
        shadowOf(app.packageManager).addOrUpdateProvider(info)
        return Robolectric.buildContentProvider(Provider::class.java).create(info).get()
    }

    @Test
    fun itIsOnlyOfferedWhenXiaomiLetsStepRead() {
        assertEquals(MiuiAvailability.UNAVAILABLE, source.availability())
        installProvider()
        assertEquals(MiuiAvailability.UNAVAILABLE, source.availability())
        shadowOf(app).grantPermissions("miui.permission.READ_STEPS")
        assertEquals(MiuiAvailability.NEEDS_PERMISSION, source.availability())
        shadowOf(app).grantPermissions(Manifest.permission.ACTIVITY_RECOGNITION)
        assertEquals(MiuiAvailability.READY, source.availability())
    }

    @Test
    fun aReadAsksForItsOwnRangeOnly() = runTest {
        val provider = installProvider()
        assertEquals(listOf(StepInterval(10, 20, 30)), source.read(5, 25))
        assertEquals(listOf("5", "25"), provider.asked)
    }

    @Test
    fun noAnswerIsAFailureNotAnEmptyHistory() = runTest {
        installProvider().answers = false
        assertTrue(runCatching { source.read(5, 25) }.isFailure)
    }
}
