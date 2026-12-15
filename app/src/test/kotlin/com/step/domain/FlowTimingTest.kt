package com.step.domain

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class FlowTimingTest {
    @Test
    fun firstValueIsImmediateThenOnlyTheLatestPerPeriod() = runTest {
        val source = flow {
            emit(1)
            delay(100)
            emit(2)
            delay(100)
            emit(3)
            delay(10_000)
            emit(4)
        }
        assertEquals(listOf(1, 3, 4), source.throttleLatest(1_000).toList())
    }

    @Test
    fun theLastValueIsNeverDropped() = runTest {
        val source = flow {
            emit(1)
            delay(10)
            emit(2)
        }
        assertEquals(listOf(1, 2), source.throttleLatest(1_000).toList())
    }

    @Test
    fun valuesFarApartAllPass() = runTest {
        val source = flow {
            emit(1)
            delay(5_000)
            emit(2)
            delay(5_000)
            emit(3)
        }
        assertEquals(listOf(1, 2, 3), source.throttleLatest(1_000).toList())
    }

    @Test
    fun cacheReusesTheValueForTheSameKey() {
        val cache = LastValueCache<List<Int>, Any>()
        var created = 0
        val first = cache.get(listOf(1, 2)) { created++; Any() }
        val second = cache.get(listOf(1, 2)) { created++; Any() }
        assertEquals(1, created)
        assert(first === second)
    }

    @Test
    fun cacheRebuildsWhenTheKeyChanges() {
        val cache = LastValueCache<Int, String>()
        assertEquals("a", cache.get(1) { "a" })
        assertEquals("b", cache.get(2) { "b" })
        assertEquals("c", cache.get(1) { "c" })
    }
}
