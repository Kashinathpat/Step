package com.step.walk

import com.step.domain.GpsFix
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow

class FakeLocationSource : LocationSource {
    val events = MutableSharedFlow<GpsFix>(extraBufferCapacity = 4096)
    val enabled = MutableStateFlow(true)

    override val gpsEnabled: Flow<Boolean> = enabled

    override fun fixes(): Flow<GpsFix> = events
}
