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
    suspend fun read(endedAfterMillis: Long): List<StepInterval>
}

class AndroidMiuiStepSource(private val context: Context) : MiuiStepSource {
    override fun availability(): MiuiAvailability = when {
        context.packageManager.resolveContentProvider(AUTHORITY, 0) == null -> MiuiAvailability.UNAVAILABLE
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACTIVITY_RECOGNITION) !=
            PackageManager.PERMISSION_GRANTED -> MiuiAvailability.NEEDS_PERMISSION
        else -> MiuiAvailability.READY
    }

    override suspend fun read(endedAfterMillis: Long): List<StepInterval> = withContext(Dispatchers.IO) {
        val result = mutableListOf<StepInterval>()
        context.contentResolver.query(
            "content://$AUTHORITY/item".toUri(),
            arrayOf(BEGIN, END, STEPS),
            "$END > ?",
            arrayOf(endedAfterMillis.toString()),
            "$BEGIN ASC",
        )?.use { cursor ->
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
        const val AUTHORITY = "com.miui.providers.steps"
        const val BEGIN = "_begin_time"
        const val END = "_end_time"
        const val STEPS = "_steps"
    }
}
