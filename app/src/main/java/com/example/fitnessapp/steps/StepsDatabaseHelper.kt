package com.example.fitnessapp.steps

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.example.fitnessapp.water.WaterDatabaseHelper
import java.util.Calendar

data class DailyStepsEntry(
    val date: String,
    val totalSteps: Int,
    val goalSteps: Int
)

class StepsDatabaseHelper(context: Context) :
    SQLiteOpenHelper(context.applicationContext, DATABASE_NAME, null, DATABASE_VERSION) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE $TABLE_DAILY_STEPS (
                $COL_DATE TEXT PRIMARY KEY,
                $COL_TOTAL_STEPS INTEGER NOT NULL,
                $COL_GOAL_STEPS INTEGER NOT NULL
            )
            """.trimIndent()
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit

    fun upsertDay(date: String, totalSteps: Int, goalSteps: Int) {
        val values = ContentValues().apply {
            put(COL_DATE, date)
            put(COL_TOTAL_STEPS, totalSteps.coerceAtLeast(0))
            put(COL_GOAL_STEPS, goalSteps.coerceAtLeast(1))
        }
        writableDatabase.insertWithOnConflict(
            TABLE_DAILY_STEPS,
            null,
            values,
            SQLiteDatabase.CONFLICT_REPLACE
        )
    }

    fun deleteDay(date: String) {
        writableDatabase.delete(
            TABLE_DAILY_STEPS,
            "$COL_DATE = ?",
            arrayOf(date)
        )
    }

    fun getEntriesForLastDays(days: Int): List<DailyStepsEntry> {
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, -(days - 1))
        val cutoffDate = WaterDatabaseHelper.formatDate(cal.time)

        val entries = mutableListOf<DailyStepsEntry>()
        readableDatabase.query(
            TABLE_DAILY_STEPS,
            arrayOf(COL_DATE, COL_TOTAL_STEPS, COL_GOAL_STEPS),
            "$COL_DATE >= ?",
            arrayOf(cutoffDate),
            null,
            null,
            "$COL_DATE ASC"
        ).use { cursor ->
            val dateIdx = cursor.getColumnIndexOrThrow(COL_DATE)
            val totalIdx = cursor.getColumnIndexOrThrow(COL_TOTAL_STEPS)
            val goalIdx = cursor.getColumnIndexOrThrow(COL_GOAL_STEPS)
            while (cursor.moveToNext()) {
                entries.add(
                    DailyStepsEntry(
                        date = cursor.getString(dateIdx),
                        totalSteps = cursor.getInt(totalIdx),
                        goalSteps = cursor.getInt(goalIdx)
                    )
                )
            }
        }
        return entries
    }

    companion object {
        private const val DATABASE_NAME = "steps_tracker.db"
        private const val DATABASE_VERSION = 1
        private const val TABLE_DAILY_STEPS = "daily_steps"
        private const val COL_DATE = "date"
        private const val COL_TOTAL_STEPS = "total_steps"
        private const val COL_GOAL_STEPS = "goal_steps"
    }
}
