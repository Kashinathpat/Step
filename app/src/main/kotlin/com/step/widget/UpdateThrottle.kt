package com.step.widget

class UpdateThrottle(
    private val minIntervalMillis: Long,
    private val nowMillis: () -> Long = System::currentTimeMillis,
) {
    private var last = Long.MIN_VALUE

    @Synchronized
    fun tryAcquire(): Boolean {
        val now = nowMillis()
        if (last != Long.MIN_VALUE && now - last < minIntervalMillis) return false
        last = now
        return true
    }
}
