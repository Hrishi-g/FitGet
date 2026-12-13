package com.example.fitnessapp.water

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.PI
import kotlin.math.sin

object WaterPrefs {
    const val PREFS_NAME = "fitness_prefs"
    const val KEY_STEPS = "steps_today"
    const val KEY_WATER = "water_ml"
    const val KEY_STEPS_GOAL = "steps_goal"
    const val KEY_WATER_GOAL = "water_goal_ml"
    const val KEY_WATER_PRESETS = "water_presets"
    const val KEY_WATER_SELECTED = "water_selected_buttons"
    const val KEY_APP_THEME = "app_theme"
    const val KEY_STEPS_THEME = "steps_widget_theme"
    const val KEY_WATER_THEME = "water_widget_theme"
    const val KEY_LAST_WATER_AMOUNT = "last_water_amount"
    const val KEY_LAST_WATER_TIME = "last_water_time"
    const val KEY_LAST_ACTIVE_DATE = "last_active_date"

    private const val THEME_LIGHT = "light"
    private const val THEME_DARK = "dark"

    const val DEFAULT_STEPS_GOAL = 10_000
    const val DEFAULT_WATER_GOAL_ML = 2_000

    const val MIN_BUTTONS = 1
    const val MAX_BUTTONS = 2
    const val MAX_PRESETS = 5

    val DEFAULT_PRESETS = listOf(250, 500, 1000)
    val DEFAULT_SELECTED = listOf(250, 500)
    val STEPS_GOAL_PRESETS = listOf(2_000, 5_000, 8_000, 10_000, 12_000, 15_000, 20_000)
    val WATER_GOAL_PRESETS_ML = listOf(1_000, 2_000, 3_000, 4_000, 5_000, 7_000, 10_000)

    fun getAppDark(context: Context, prefs: SharedPreferences): Boolean =
        isDarkForKey(prefs, KEY_APP_THEME)

    fun setAppDark(prefs: SharedPreferences, isDark: Boolean) {
        prefs.edit().putString(KEY_APP_THEME, if (isDark) THEME_DARK else THEME_LIGHT).apply()
    }

    fun getStepsWidgetDark(context: Context, prefs: SharedPreferences): Boolean =
        isDarkForKey(prefs, KEY_STEPS_THEME)

    fun setStepsWidgetDark(prefs: SharedPreferences, isDark: Boolean) {
        prefs.edit().putString(KEY_STEPS_THEME, if (isDark) THEME_DARK else THEME_LIGHT).apply()
    }

    fun getWaterWidgetDark(context: Context, prefs: SharedPreferences): Boolean =
        isDarkForKey(prefs, KEY_WATER_THEME)

    fun setWaterWidgetDark(prefs: SharedPreferences, isDark: Boolean) {
        prefs.edit().putString(KEY_WATER_THEME, if (isDark) THEME_DARK else THEME_LIGHT).apply()
    }

    private fun isDarkForKey(prefs: SharedPreferences, key: String): Boolean =
        prefs.getString(key, THEME_LIGHT) == THEME_DARK

    fun getStepsGoal(prefs: SharedPreferences): Int =
        prefs.getInt(KEY_STEPS_GOAL, DEFAULT_STEPS_GOAL).coerceAtLeast(1)

    fun saveStepsGoal(context: Context, prefs: SharedPreferences, goal: Int) {
        val cleanGoal = goal.coerceAtLeast(1)
        prefs.edit().putInt(KEY_STEPS_GOAL, cleanGoal).apply()
        val today = WaterDatabaseHelper.todayDateString()
        val currentSteps = prefs.getInt(KEY_STEPS, 0)
        com.example.fitnessapp.steps.StepsDatabaseHelper(context).upsertDay(today, currentSteps, cleanGoal)
    }

    fun getWaterGoal(prefs: SharedPreferences): Int =
        prefs.getInt(KEY_WATER_GOAL, DEFAULT_WATER_GOAL_ML).coerceAtLeast(1)

    fun saveWaterGoal(context: Context, prefs: SharedPreferences, goalMl: Int) {
        val cleanGoal = goalMl.coerceAtLeast(1)
        prefs.edit().putInt(KEY_WATER_GOAL, cleanGoal).apply()
        val today = WaterDatabaseHelper.todayDateString()
        val currentWater = prefs.getInt(KEY_WATER, 0)
        WaterDatabaseHelper(context).upsertDay(today, currentWater, cleanGoal)
    }

    fun syncDayAndResetIfMidnight(context: Context, prefs: SharedPreferences): Boolean {
        val today = WaterDatabaseHelper.todayDateString()
        val lastDate = prefs.getString(KEY_LAST_ACTIVE_DATE, null)
        val db = WaterDatabaseHelper(context)
        val goalMl = getWaterGoal(prefs)

        if (lastDate == null) {
            prefs.edit().putString(KEY_LAST_ACTIVE_DATE, today).apply()
            db.upsertDay(today, prefs.getInt(KEY_WATER, 0), goalMl)
            return false
        }

        if (lastDate != today) {
            val previousWater = prefs.getInt(KEY_WATER, 0)
            db.upsertDay(lastDate, previousWater, goalMl)
            prefs.edit()
                .putString(KEY_LAST_ACTIVE_DATE, today)
                .putInt(KEY_WATER, 0)
                .remove(KEY_LAST_WATER_AMOUNT)
                .remove(KEY_LAST_WATER_TIME)
                .apply()
            db.upsertDay(today, 0, goalMl)
            return true
        }

        return false
    }

    fun triggerWaterHaptic(context: Context) {
        triggerHapticInternal(context, fromWidget = false)
    }

    fun triggerWidgetHaptic(context: Context) {
        triggerHapticInternal(context, fromWidget = true)
    }

    private fun triggerHapticInternal(context: Context, fromWidget: Boolean) {
        val vibrator = context.getSystemService(VibratorManager::class.java)?.defaultVibrator ?: return
        if (!vibrator.hasVibrator()) return

        val effect = if (
            vibrator.areAllEffectsSupported(VibrationEffect.EFFECT_CLICK) ==
            Vibrator.VIBRATION_EFFECT_SUPPORT_YES
        ) {
            VibrationEffect.createPredefined(VibrationEffect.EFFECT_CLICK)
        } else {
            VibrationEffect.createOneShot(35L, VibrationEffect.DEFAULT_AMPLITUDE)
        }

        // Android 15 blocks USAGE_TOUCH from background BroadcastReceivers (widgets),
        // whereas USAGE_NOTIFICATION is permitted when the app is not in the foreground.
        val usage = if (fromWidget) {
            VibrationAttributes.USAGE_NOTIFICATION
        } else {
            VibrationAttributes.USAGE_TOUCH
        }
        val attrs = VibrationAttributes.Builder()
            .setUsage(usage)
            .build()
        vibrator.vibrate(effect, attrs)
    }

    fun recordWaterAdd(context: Context, prefs: SharedPreferences, amountMl: Int) {
        syncDayAndResetIfMidnight(context, prefs)
        val currentWater = prefs.getInt(KEY_WATER, 0)
        val updatedWater = (currentWater + amountMl).coerceAtLeast(0)
        val nowMs = System.currentTimeMillis()
        val timeText = SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(nowMs))
        val today = WaterDatabaseHelper.todayDateString()
        val goalMl = getWaterGoal(prefs)

        val editor = prefs.edit()
            .putString(KEY_LAST_ACTIVE_DATE, today)
            .putInt(KEY_WATER, updatedWater)
        if (amountMl > 0) {
            editor.putInt(KEY_LAST_WATER_AMOUNT, amountMl)
                .putString(KEY_LAST_WATER_TIME, timeText)
        } else if (updatedWater == 0) {
            editor.remove(KEY_LAST_WATER_AMOUNT)
                .remove(KEY_LAST_WATER_TIME)
        }
        editor.apply()

        val db = WaterDatabaseHelper(context)
        db.upsertDay(today, updatedWater, goalMl)
        if (amountMl != 0) {
            db.insertLog(today, amountMl, nowMs, timeText)
        }
    }

    fun deleteWaterLog(context: Context, prefs: SharedPreferences, log: WaterLogEntry) {
        val db = WaterDatabaseHelper(context)
        db.deleteLog(log.id)
        val today = WaterDatabaseHelper.todayDateString()
        if (log.date == today) {
            val currentWater = prefs.getInt(KEY_WATER, 0)
            val updatedWater = (currentWater - log.amountMl).coerceAtLeast(0)
            val editor = prefs.edit().putInt(KEY_WATER, updatedWater)
            if (updatedWater == 0) {
                editor.remove(KEY_LAST_WATER_AMOUNT).remove(KEY_LAST_WATER_TIME)
            }
            editor.apply()
            db.upsertDay(today, updatedWater, getWaterGoal(prefs))
        }
    }

    fun resetTodayWater(context: Context, prefs: SharedPreferences) {
        val today = WaterDatabaseHelper.todayDateString()
        val goalMl = getWaterGoal(prefs)
        prefs.edit()
            .putString(KEY_LAST_ACTIVE_DATE, today)
            .putInt(KEY_WATER, 0)
            .remove(KEY_LAST_WATER_AMOUNT)
            .remove(KEY_LAST_WATER_TIME)
            .apply()
        val db = WaterDatabaseHelper(context)
        db.deleteDay(today)
        db.upsertDay(today, 0, goalMl)
    }

    fun scheduleMidnightReset(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(context, MidnightResetReceiver::class.java)
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            1001,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val nextMidnight = Calendar.getInstance().apply {
            add(Calendar.DAY_OF_YEAR, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 5)
            set(Calendar.MILLISECOND, 0)
        }
        alarmManager.setAndAllowWhileIdle(
            AlarmManager.RTC_WAKEUP,
            nextMidnight.timeInMillis,
            pendingIntent
        )
    }

    fun getLastWaterText(prefs: SharedPreferences, isDark: Boolean): String {
        val amount = prefs.getInt(KEY_LAST_WATER_AMOUNT, 0)
        val time = prefs.getString(KEY_LAST_WATER_TIME, null)
        if (amount <= 0 || time.isNullOrBlank()) {
            return if (isDark) "Last logged: --" else "Last add: --"
        }
        return if (isDark) {
            "Last logged: ${formatVolume(amount)} · $time"
        } else {
            "Last add: ${formatVolume(amount)} at $time"
        }
    }

    fun getPresets(prefs: SharedPreferences): List<Int> {
        val raw = prefs.getString(KEY_WATER_PRESETS, null) ?: return DEFAULT_PRESETS
        val parsed = raw.split(",")
            .mapNotNull { it.trim().toIntOrNull() }
            .filter { it > 0 }
            .distinct()
        return parsed.ifEmpty { DEFAULT_PRESETS }
    }

    fun savePresets(prefs: SharedPreferences, presets: List<Int>) {
        val clean = presets.filter { it > 0 }.distinct().sorted()
        prefs.edit().putString(KEY_WATER_PRESETS, clean.joinToString(",")).apply()
    }

    fun getSelectedButtons(prefs: SharedPreferences): List<Int> {
        val presets = getPresets(prefs)
        val raw = prefs.getString(KEY_WATER_SELECTED, null)
        val parsed = raw?.split(",")
            ?.mapNotNull { it.trim().toIntOrNull() }
            ?.filter { it > 0 && it in presets }
            ?.distinct()
            ?.take(MAX_BUTTONS)
            .orEmpty()
        return parsed.ifEmpty {
            DEFAULT_SELECTED.filter { it in presets }.ifEmpty { listOf(presets.first()) }
        }
    }

    fun saveSelectedButtons(prefs: SharedPreferences, selected: List<Int>) {
        val clean = selected.filter { it > 0 }.distinct().take(MAX_BUTTONS)
        if (clean.isNotEmpty()) {
            prefs.edit().putString(KEY_WATER_SELECTED, clean.joinToString(",")).apply()
        }
    }

    fun formatVolume(ml: Int): String =
        if (ml >= 1000 && ml % 1000 == 0) "${ml / 1000} L" else "%,d ml".format(ml)

    fun formatButtonLabel(ml: Int): String =
        if (ml >= 1000 && ml % 1000 == 0) "+${ml / 1000} L" else "+$ml ml"

    fun createWaterGaugeBitmap(progress: Float, isDark: Boolean): Bitmap {
        val size = 260
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val clamped = progress.coerceIn(0f, 1f)

        val strokeWidth = 18f
        val padding = strokeWidth / 2f + 8f
        val center = size / 2f
        val innerRadius = center - padding - strokeWidth / 2f - 4f

        if (clamped > 0f) {
            canvas.save()
            val clipPath = Path().apply {
                addCircle(center, center, innerRadius, Path.Direction.CW)
            }
            canvas.clipPath(clipPath)

            val waterTop = (center + innerRadius) - (2f * innerRadius * clamped)
            val waveAmplitude = if (clamped >= 0.98f || clamped <= 0.02f) 0f else 6f
            val wavePath = Path().apply {
                val startX = center - innerRadius
                val endX = center + innerRadius
                moveTo(startX, center + innerRadius + 10f)
                lineTo(startX, waterTop)
                var x = startX
                while (x <= endX) {
                    val phase = ((x - startX) / (2f * innerRadius)) * 2f * PI.toFloat()
                    val y = waterTop + waveAmplitude * sin(phase)
                    lineTo(x, y)
                    x += 4f
                }
                lineTo(endX, center + innerRadius + 10f)
                close()
            }

            val topColor = if (isDark) AndroidColor.argb(150, 56, 189, 248) else AndroidColor.argb(120, 125, 211, 252)
            val bottomColor = if (isDark) AndroidColor.argb(210, 2, 132, 199) else AndroidColor.argb(175, 56, 189, 248)
            val wavePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    center, waterTop,
                    center, center + innerRadius,
                    topColor, bottomColor,
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawPath(wavePath, wavePaint)
            canvas.restore()
        }

        val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            this.strokeWidth = strokeWidth
            color = if (isDark) AndroidColor.rgb(34, 51, 69) else AndroidColor.rgb(220, 230, 240)
        }
        val oval = RectF(padding, padding, size - padding, size - padding)
        canvas.drawArc(oval, 0f, 360f, false, trackPaint)

        if (clamped > 0f) {
            val arcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                this.strokeWidth = strokeWidth
                strokeCap = Paint.Cap.ROUND
                shader = LinearGradient(
                    padding, padding,
                    size - padding, size - padding,
                    if (isDark) AndroidColor.rgb(103, 232, 249) else AndroidColor.rgb(56, 189, 248),
                    AndroidColor.rgb(2, 132, 199),
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawArc(oval, -90f, 360f * clamped, false, arcPaint)
        }

        return bitmap
    }

    fun createDropletBitmap(): Bitmap {
        val size = 64
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val path = Path().apply {
            moveTo(32f, 6f)
            cubicTo(32f, 6f, 52f, 28f, 52f, 41f)
            cubicTo(52f, 52f, 43f, 59f, 32f, 59f)
            cubicTo(21f, 59f, 12f, 52f, 12f, 41f)
            cubicTo(12f, 28f, 32f, 6f, 32f, 6f)
            close()
        }
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                20f, 8f, 46f, 58f,
                AndroidColor.rgb(103, 232, 249),
                AndroidColor.rgb(2, 132, 199),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawPath(path, paint)
        return bitmap
    }

    fun createCupIconBitmap(isDark: Boolean): Bitmap {
        val size = 48
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 3.5f
            color = if (isDark) AndroidColor.rgb(125, 211, 252) else AndroidColor.rgb(2, 132, 199)
        }
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = if (isDark) AndroidColor.argb(140, 56, 189, 248) else AndroidColor.argb(120, 56, 189, 248)
        }
        val waterPath = Path().apply {
            moveTo(14f, 22f)
            lineTo(34f, 22f)
            lineTo(31f, 40f)
            lineTo(17f, 40f)
            close()
        }
        canvas.drawPath(waterPath, fillPaint)

        val cupPath = Path().apply {
            moveTo(11f, 10f)
            lineTo(37f, 10f)
            lineTo(32f, 40f)
            lineTo(16f, 40f)
            close()
        }
        canvas.drawPath(cupPath, strokePaint)
        return bitmap
    }

    fun createBottleIconBitmap(): Bitmap {
        val size = 48
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 3.2f
            color = AndroidColor.WHITE
        }
        canvas.drawRect(20f, 6f, 28f, 11f, paint)
        val bodyPath = Path().apply {
            moveTo(19f, 11f)
            lineTo(29f, 11f)
            lineTo(32f, 18f)
            lineTo(32f, 41f)
            lineTo(16f, 41f)
            lineTo(16f, 18f)
            close()
        }
        canvas.drawPath(bodyPath, paint)
        canvas.drawLine(17f, 26f, 31f, 26f, paint)
        return bitmap
    }
}
