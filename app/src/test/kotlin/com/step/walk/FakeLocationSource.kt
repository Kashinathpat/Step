package com.step.walk

import com.step.domain.GpsFix
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow

class FakeLocationSource : LocationSource {
    val events = MutableSharedFlow<GpsFix>(extraBufferCapacity = 4096)

    override fun fixes(): Flow<GpsFix> = events
}
