package com.step.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.test.runTest
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class MigrationTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    private fun createVersionOneDatabase(name: String) {
        val schema = JSONObject(File("schemas/com.step.data.StepDatabase/1.json").readText()).getJSONObject("database")
        val db = SQLiteDatabase.openOrCreateDatabase(context.getDatabasePath(name), null)
        val entities = schema.getJSONArray("entities")
        for (i in 0 until entities.length()) {
            val entity = entities.getJSONObject(i)
            db.execSQL(entity.getString("createSql").replace("\${TABLE_NAME}", entity.getString("tableName")))
        }
        val setup = schema.getJSONArray("setupQueries")
        for (i in 0 until setup.length()) db.execSQL(setup.getString(i))
        db.execSQL("INSERT INTO minute_bucket(minuteStart, steps, activeMillis) VALUES (60000, 42, 1000)")
        db.version = 1
        db.close()
    }

    @Test
    fun migrationFromOneToTwoKeepsDataAndAddsHealthTable() = runTest {
        createVersionOneDatabase("migration.db")
        val db = Room.databaseBuilder(context, StepDatabase::class.java, "migration.db")
            .addMigrations(MIGRATION_1_2)
            .allowMainThreadQueries()
            .build()
        assertEquals(42, db.stepDao().minutes(0, 120_000).single().steps)
        db.healthDao().insertAll(listOf(HcHourEntity(3_600_000, 7)))
        assertEquals(7, db.healthDao().hours(0, Long.MAX_VALUE).single().steps)
        db.close()
    }
}
