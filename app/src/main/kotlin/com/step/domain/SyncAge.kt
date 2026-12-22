package com.step.domain

object SyncAge {
    const val FRESH_MILLIS = 5 * 60_000L

    // A time in the future means the clock was changed, so it does not count as fresh.
    fun isFresh(lastSyncMillis: Long?, nowMillis: Long): Boolean =
        lastSyncMillis != null && nowMillis - lastSyncMillis in 0 until FRESH_MILLIS
}
