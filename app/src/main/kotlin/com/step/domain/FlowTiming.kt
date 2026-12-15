package com.step.domain

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.flow

fun <T> Flow<T>.throttleLatest(periodMillis: Long): Flow<T> = flow {
    conflate().collect { value ->
        emit(value)
        delay(periodMillis)
    }
}

class LastValueCache<K, V> {
    private var key: K? = null
    private var value: V? = null

    fun get(key: K, create: () -> V): V {
        val cached = value
        if (cached != null && this.key == key) return cached
        return create().also {
            this.key = key
            value = it
        }
    }
}
