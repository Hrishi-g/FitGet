package com.example.fitnessapp.steps

import android.Manifest
import android.content.Context
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.core.content.ContextCompat
import com.example.fitnessapp.water.WaterDatabaseHelper
import com.example.fitnessapp.water.WaterPrefs
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

object StepTracker {
    private const val KEY_STEPS_DATE = "steps_active_date"
    private const val KEY_LAST_SENSOR_STEPS = "steps_last_sensor_value"

    fun hasActivityPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACTIVITY_RECOGNITION
        ) == PackageManager.PERMISSION_GRANTED

    fun hasStepSensor(context: Context): Boolean {
        val sensorManager = context.getSystemService(SensorManager::class.java) ?: return false
        return sensorManager.getDefaultSensor(Sensor.TYPE_STEP_COUNTER) != null
    }

    fun syncDateIfNeeded(context: Context, prefs: SharedPreferences) {
        val today = WaterDatabaseHelper.todayDateString()
        val lastDate = prefs.getString(KEY_STEPS_DATE, null)
        val db = StepsDatabaseHelper(context)
        val goal = WaterPrefs.getStepsGoal(prefs)
        if (lastDate == null) {
            prefs.edit().putString(KEY_STEPS_DATE, today).apply()
            db.upsertDay(today, prefs.getInt(WaterPrefs.KEY_STEPS, 0), goal)
        } else if (lastDate != today) {
            db.upsertDay(lastDate, prefs.getInt(WaterPrefs.KEY_STEPS, 0), goal)
            prefs.edit()
                .putString(KEY_STEPS_DATE, today)
                .putInt(WaterPrefs.KEY_STEPS, 0)
                .apply()
            db.upsertDay(today, 0, goal)
        }
    }

    fun onSensorReading(context: Context, prefs: SharedPreferences, sensorTotalSteps: Int): Int {
        syncDateIfNeeded(context, prefs)
        val lastSensor = prefs.getInt(KEY_LAST_SENSOR_STEPS, -1)
        val currentSteps = prefs.getInt(WaterPrefs.KEY_STEPS, 0)

        val delta = when {
            lastSensor < 0 -> 0
            sensorTotalSteps >= lastSensor -> sensorTotalSteps - lastSensor
            else -> sensorTotalSteps // Device rebooted; sensor restarted at 0
        }

        val updatedSteps = (currentSteps + delta).coerceAtLeast(0)
        prefs.edit()
            .putInt(KEY_LAST_SENSOR_STEPS, sensorTotalSteps)
            .putInt(WaterPrefs.KEY_STEPS, updatedSteps)
            .apply()
        StepsDatabaseHelper(context).upsertDay(
            WaterDatabaseHelper.todayDateString(),
            updatedSteps,
            WaterPrefs.getStepsGoal(prefs)
        )
        return updatedSteps
    }

    fun resetTodaySteps(context: Context, prefs: SharedPreferences) {
        val today = WaterDatabaseHelper.todayDateString()
        val goal = WaterPrefs.getStepsGoal(prefs)
        prefs.edit()
            .putString(KEY_STEPS_DATE, today)
            .putInt(WaterPrefs.KEY_STEPS, 0)
            .apply()
        val db = StepsDatabaseHelper(context)
        db.deleteDay(today)
        db.upsertDay(today, 0, goal)
    }

    /**
     * Performs a quick one-shot read of TYPE_STEP_COUNTER (used by StepsWidget when refreshing).
     */
    suspend fun readSensorOnce(context: Context, prefs: SharedPreferences) {
        if (!hasActivityPermission(context)) return
        val sensorManager = context.getSystemService(SensorManager::class.java) ?: return
        val sensor = sensorManager.getDefaultSensor(Sensor.TYPE_STEP_COUNTER) ?: return

        withTimeoutOrNull(1500L) {
            suspendCancellableCoroutine { cont ->
                val listener = object : SensorEventListener {
                    override fun onSensorChanged(event: SensorEvent) {
                        val total = event.values.firstOrNull()?.toInt() ?: 0
                        onSensorReading(context, prefs, total)
                        sensorManager.unregisterListener(this)
                        if (cont.isActive) cont.resume(Unit)
                    }

                    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
                }
                val registered = sensorManager.registerListener(
                    listener,
                    sensor,
                    SensorManager.SENSOR_DELAY_FASTEST
                )
                if (!registered) {
                    if (cont.isActive) cont.resume(Unit)
                } else {
                    cont.invokeOnCancellation {
                        sensorManager.unregisterListener(listener)
                    }
                }
            }
        }
    }
}
