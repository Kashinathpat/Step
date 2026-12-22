package com.step.miui

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import com.step.domain.StepInterval
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

enum class MiuiAvailability { UNAVAILABLE, NEEDS_PERMISSION, READY }

interface MiuiStepSource {
    fun availability(): MiuiAvailability
    suspend fun read(endedAfterMillis: Long, endedByMillis: Long): List<StepInterval>
}

class AndroidMiuiStepSource(private val context: Context) : MiuiStepSource {
    override fun availability(): MiuiAvailability = when {
        context.packageManager.resolveContentProvider(AUTHORITY, 0) == null -> MiuiAvailability.UNAVAILABLE
        // Xiaomi grants this at install or never, so there is nothing to ask the user for.
        !granted(READ_PERMISSION) -> MiuiAvailability.UNAVAILABLE
        !granted(Manifest.permission.ACTIVITY_RECOGNITION) -> MiuiAvailability.NEEDS_PERMISSION
        else -> MiuiAvailability.READY
    }

    private fun granted(permission: String) =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

    override suspend fun read(endedAfterMillis: Long, endedByMillis: Long): List<StepInterval> = withContext(Dispatchers.IO) {
        val result = mutableListOf<StepInterval>()
        val rows = context.contentResolver.query(
            "content://$AUTHORITY/item".toUri(),
            arrayOf(BEGIN, END, STEPS),
            "$END > ? AND $END <= ?",
            arrayOf(endedAfterMillis.toString(), endedByMillis.toString()),
            "$BEGIN ASC",
        )
        checkNotNull(rows) { "Xiaomi step history did not answer" }.use { cursor ->
            val begin = cursor.getColumnIndexOrThrow(BEGIN)
            val end = cursor.getColumnIndexOrThrow(END)
            val steps = cursor.getColumnIndexOrThrow(STEPS)
            while (cursor.moveToNext()) {
                result += StepInterval(cursor.getLong(begin), cursor.getLong(end), cursor.getInt(steps))
            }
        }
        result
    }

    private companion object {
        const val READ_PERMISSION = "miui.permission.READ_STEPS"
        const val AUTHORITY = "com.miui.providers.steps"
        const val BEGIN = "_begin_time"
        const val END = "_end_time"
        const val STEPS = "_steps"
    }
}
