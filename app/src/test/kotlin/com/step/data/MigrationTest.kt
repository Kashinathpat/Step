package com.step.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class MigrationTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    private fun createDatabase(name: String, version: Int) {
        val schema = JSONObject(File("schemas/com.step.data.StepDatabase/$version.json").readText()).getJSONObject("database")
        val db = SQLiteDatabase.openOrCreateDatabase(context.getDatabasePath(name), null)
        val entities = schema.getJSONArray("entities")
        for (i in 0 until entities.length()) {
            val entity = entities.getJSONObject(i)
            val table = entity.getString("tableName")
            db.execSQL(entity.getString("createSql").replace("\${TABLE_NAME}", table))
            val indices = entity.optJSONArray("indices")
            for (j in 0 until (indices?.length() ?: 0)) {
                db.execSQL(indices!!.getJSONObject(j).getString("createSql").replace("\${TABLE_NAME}", table))
            }
        }
        val setup = schema.getJSONArray("setupQueries")
        for (i in 0 until setup.length()) db.execSQL(setup.getString(i))
        db.execSQL("INSERT INTO minute_bucket(minuteStart, steps, activeMillis) VALUES (60000, 42, 1000)")
        db.version = version
        db.close()
    }

    @Test
    fun migrationFromOneToTwoKeepsDataAndAddsHealthTable() = runTest {
        createDatabase("migration.db", 1)
        val db = Room.databaseBuilder(context, StepDatabase::class.java, "migration.db")
            .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)
            .allowMainThreadQueries()
            .build()
        assertEquals(42, db.stepDao().observeMinutes(0, 120_000).first().single().steps)
        db.healthDao().insertAll(listOf(HcHourEntity(3_600_000, 7)))
        assertEquals(7, db.healthDao().observeHours(0, Long.MAX_VALUE).first().single().steps)
        val id = db.walkDao().save(WalkSessionEntity(startMillis = 1, endMillis = 2, distanceMeters = 3.0, steps = 4, movingMillis = 5, calibratedTo = null), emptyList())
        assertEquals(3.0, db.walkDao().session(id)!!.distanceMeters, 0.0)
        db.miuiDao().insertAll(listOf(MiuiHourEntity(1, 2)))
        db.close()
    }

    @Test
    fun migrationFromTwoToThreeAddsWalkTables() = runTest {
        createDatabase("migration23.db", 2)
        val db = Room.databaseBuilder(context, StepDatabase::class.java, "migration23.db")
            .addMigrations(MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)
            .allowMainThreadQueries()
            .build()
        assertEquals(42, db.stepDao().observeMinutes(0, 120_000).first().single().steps)
        val id = db.walkDao().save(
            WalkSessionEntity(startMillis = 1, endMillis = 2, distanceMeters = 1500.0, steps = 2000, movingMillis = 900_000, calibratedTo = 1.05f),
            listOf(WalkPointEntity(sessionId = 0, timeMillis = 1, distanceMeters = 0.0, latitude = 1.0, longitude = 2.0)),
        )
        assertEquals(1, db.walkDao().points(id).size)
        assertEquals(1.05f, db.walkDao().session(id)!!.calibratedTo!!, 0.0001f)
        db.close()
    }

    @Test
    fun migrationFromThreeToFourAddsXiaomiTable() = runTest {
        createDatabase("migration34.db", 3)
        val db = Room.databaseBuilder(context, StepDatabase::class.java, "migration34.db")
            .addMigrations(MIGRATION_3_4, MIGRATION_4_5)
            .allowMainThreadQueries()
            .build()
        assertEquals(42, db.stepDao().observeMinutes(0, 120_000).first().single().steps)
        db.miuiDao().insertAll(listOf(MiuiHourEntity(3_600_000, 99)))
        assertEquals(99, db.miuiDao().observeHours(0, Long.MAX_VALUE).first().single().steps)
        db.close()
    }

    @Test
    fun migrationFromFourToFiveKeepsWalksAndAddsTheDraft() = runTest {
        createDatabase("migration45.db", 4)
        SQLiteDatabase.openDatabase(context.getDatabasePath("migration45.db").path, null, SQLiteDatabase.OPEN_READWRITE).use {
            it.execSQL("INSERT INTO walk_session(startMillis, endMillis, distanceMeters, steps, movingMillis) VALUES (1, 2, 900.0, 1200, 5)")
        }
        val db = Room.databaseBuilder(context, StepDatabase::class.java, "migration45.db")
            .addMigrations(MIGRATION_4_5)
            .allowMainThreadQueries()
            .build()
        assertEquals(1200, db.walkDao().observeSessions().first().single().steps)
        db.walkDao().putDraft(WalkDraftEntity(startMillis = 1, endMillis = 2, steps = 3))
        assertEquals(3, db.walkDao().draft()!!.steps)
        db.close()
    }
}
