package com.step.data

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import java.io.File

fun inMemoryDb(context: Context): StepDatabase =
    Room.inMemoryDatabaseBuilder(context, StepDatabase::class.java).allowMainThreadQueries().build()

fun tempProfileRepository(dir: File, name: String = "profile"): ProfileRepository {
    val store = PreferenceDataStoreFactory.create(scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)) {
        File(dir, "$name.preferences_pb")
    }
    return ProfileRepository(store)
}
