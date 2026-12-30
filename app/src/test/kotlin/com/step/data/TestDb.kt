package com.step.data

import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.Flow
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.core.DataStore
import android.content.Context
import androidx.room.Room
import java.time.LocalDate

fun inMemoryDb(context: Context): StepDatabase =
    Room.inMemoryDatabaseBuilder(context, StepDatabase::class.java).allowMainThreadQueries().build()

private class MemoryPreferences : DataStore<Preferences> {
    private val state = MutableStateFlow(emptyPreferences())
    private val mutex = Mutex()
    override val data: Flow<Preferences> = state

    override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences): Preferences =
        mutex.withLock { transform(state.value).also { state.value = it } }
}

fun memoryProfileRepository(today: () -> LocalDate = LocalDate::now) = ProfileRepository(MemoryPreferences(), today)
