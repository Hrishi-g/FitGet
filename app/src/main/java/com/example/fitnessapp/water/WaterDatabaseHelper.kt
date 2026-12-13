package com.example.fitnessapp.water

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class DailyWaterEntry(
    val date: String,
    val totalMl: Int,
    val goalMl: Int
)

data class WaterLogEntry(
    val id: Long,
    val date: String,
    val amountMl: Int,
    val timestampMs: Long,
    val timeLabel: String
)

class WaterDatabaseHelper(context: Context) :
    SQLiteOpenHelper(context.applicationContext, DATABASE_NAME, null, DATABASE_VERSION) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE $TABLE_DAILY_WATER (
                $COL_DATE TEXT PRIMARY KEY,
                $COL_TOTAL_ML INTEGER NOT NULL,
                $COL_GOAL_ML INTEGER NOT NULL
            )
            """.trimIndent()
        )
        createLogsTable(db)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) {
            createLogsTable(db)
        }
    }

    private fun createLogsTable(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $TABLE_WATER_LOGS (
                $COL_ID INTEGER PRIMARY KEY AUTOINCREMENT,
                $COL_DATE TEXT NOT NULL,
                $COL_AMOUNT_ML INTEGER NOT NULL,
                $COL_TIMESTAMP_MS INTEGER NOT NULL,
                $COL_TIME_LABEL TEXT NOT NULL
            )
            """.trimIndent()
        )
    }

    fun upsertDay(date: String, totalMl: Int, goalMl: Int) {
        val values = ContentValues().apply {
            put(COL_DATE, date)
            put(COL_TOTAL_ML, totalMl.coerceAtLeast(0))
            put(COL_GOAL_ML, goalMl.coerceAtLeast(1))
        }
        writableDatabase.insertWithOnConflict(
            TABLE_DAILY_WATER,
            null,
            values,
            SQLiteDatabase.CONFLICT_REPLACE
        )
    }

    fun insertLog(date: String, amountMl: Int, timestampMs: Long, timeLabel: String) {
        val values = ContentValues().apply {
            put(COL_DATE, date)
            put(COL_AMOUNT_ML, amountMl)
            put(COL_TIMESTAMP_MS, timestampMs)
            put(COL_TIME_LABEL, timeLabel)
        }
        writableDatabase.insert(TABLE_WATER_LOGS, null, values)
    }

    fun getLogsForDate(date: String): List<WaterLogEntry> {
        val logs = mutableListOf<WaterLogEntry>()
        readableDatabase.query(
            TABLE_WATER_LOGS,
            arrayOf(COL_ID, COL_DATE, COL_AMOUNT_ML, COL_TIMESTAMP_MS, COL_TIME_LABEL),
            "$COL_DATE = ?",
            arrayOf(date),
            null,
            null,
            "$COL_TIMESTAMP_MS DESC, $COL_ID DESC"
        ).use { cursor ->
            val idIdx = cursor.getColumnIndexOrThrow(COL_ID)
            val dateIdx = cursor.getColumnIndexOrThrow(COL_DATE)
            val amountIdx = cursor.getColumnIndexOrThrow(COL_AMOUNT_ML)
            val tsIdx = cursor.getColumnIndexOrThrow(COL_TIMESTAMP_MS)
            val timeIdx = cursor.getColumnIndexOrThrow(COL_TIME_LABEL)
            while (cursor.moveToNext()) {
                logs.add(
                    WaterLogEntry(
                        id = cursor.getLong(idIdx),
                        date = cursor.getString(dateIdx),
                        amountMl = cursor.getInt(amountIdx),
                        timestampMs = cursor.getLong(tsIdx),
                        timeLabel = cursor.getString(timeIdx)
                    )
                )
            }
        }
        return logs
    }

    fun deleteLog(logId: Long) {
        writableDatabase.delete(
            TABLE_WATER_LOGS,
            "$COL_ID = ?",
            arrayOf(logId.toString())
        )
    }

    fun deleteDay(date: String) {
        writableDatabase.delete(
            TABLE_DAILY_WATER,
            "$COL_DATE = ?",
            arrayOf(date)
        )
        writableDatabase.delete(
            TABLE_WATER_LOGS,
            "$COL_DATE = ?",
            arrayOf(date)
        )
    }

    fun getEntriesForLastDays(days: Int): List<DailyWaterEntry> {
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, -(days - 1))
        val cutoffDate = formatDate(cal.time)

        val entries = mutableListOf<DailyWaterEntry>()
        readableDatabase.query(
            TABLE_DAILY_WATER,
            arrayOf(COL_DATE, COL_TOTAL_ML, COL_GOAL_ML),
            "$COL_DATE >= ?",
            arrayOf(cutoffDate),
            null,
            null,
            "$COL_DATE ASC"
        ).use { cursor ->
            val dateIdx = cursor.getColumnIndexOrThrow(COL_DATE)
            val totalIdx = cursor.getColumnIndexOrThrow(COL_TOTAL_ML)
            val goalIdx = cursor.getColumnIndexOrThrow(COL_GOAL_ML)
            while (cursor.moveToNext()) {
                entries.add(
                    DailyWaterEntry(
                        date = cursor.getString(dateIdx),
                        totalMl = cursor.getInt(totalIdx),
                        goalMl = cursor.getInt(goalIdx)
                    )
                )
            }
        }
        return entries
    }

    companion object {
        private const val DATABASE_NAME = "fitness_tracker.db"
        private const val DATABASE_VERSION = 2
        private const val TABLE_DAILY_WATER = "daily_water"
        private const val TABLE_WATER_LOGS = "water_logs"
        private const val COL_ID = "id"
        private const val COL_DATE = "date"
        private const val COL_TOTAL_ML = "total_ml"
        private const val COL_GOAL_ML = "goal_ml"
        private const val COL_AMOUNT_ML = "amount_ml"
        private const val COL_TIMESTAMP_MS = "timestamp_ms"
        private const val COL_TIME_LABEL = "time_label"

        fun todayDateString(): String = formatDate(Date())

        fun formatDate(date: Date): String =
            SimpleDateFormat("yyyy-MM-dd", Locale.US).format(date)
    }
}
