package com.example.fitnessapp

import android.Manifest
import android.content.Context
import android.content.SharedPreferences
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.appwidget.GlanceAppWidgetManager
import com.example.fitnessapp.steps.StepTracker
import com.example.fitnessapp.steps.StepsDatabaseHelper
import com.example.fitnessapp.steps.StepsTrackScreen
import com.example.fitnessapp.steps.StepsWidget
import com.example.fitnessapp.steps.StepsWidgetReceiver
import com.example.fitnessapp.water.WaterDatabaseHelper
import com.example.fitnessapp.water.WaterPrefs
import com.example.fitnessapp.water.WaterSettingsScreen
import com.example.fitnessapp.water.WaterTrackScreen
import com.example.fitnessapp.water.WaterWidget
import com.example.fitnessapp.water.WaterWidgetReceiver
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private enum class AppScreen {
    Dashboard,
    WaterSettings,
    WaterTrack,
    StepsTrack
}

private enum class GoalEditTarget {
    Steps,
    Water
}

internal data class AppColors(
    val isDark: Boolean,
    val background: Color,
    val cardBg: Color,
    val cardBorder: Color,
    val chipBg: Color,
    val primaryText: Color,
    val secondaryText: Color,
    val stepsAccent: Color,
    val stepsTrack: Color,
    val waterAccent: Color,
    val waterTrack: Color,
    val selectedCardBg: Color
)

private fun appColorsFor(isDark: Boolean): AppColors = if (isDark) {
    AppColors(
        isDark = true,
        background = Color(0xFF0B121A),
        cardBg = Color(0xFF111C28),
        cardBorder = Color(0xFF1E3246),
        chipBg = Color(0xFF1B2B3C),
        primaryText = Color.White,
        secondaryText = Color(0xFF8FA6BD),
        stepsAccent = Color(0xFF38BDF8),
        stepsTrack = Color(0xFF1D3044),
        waterAccent = Color(0xFF0288D1),
        waterTrack = Color(0xFF183145),
        selectedCardBg = Color(0xFF132C3F)
    )
} else {
    AppColors(
        isDark = false,
        background = Color(0xFFF3F7FB),
        cardBg = Color(0xFFFFFFFF),
        cardBorder = Color(0xFFDCE7F3),
        chipBg = Color(0xFFEAF2FA),
        primaryText = Color(0xFF0F172A),
        secondaryText = Color(0xFF64748B),
        stepsAccent = Color(0xFF0284C7),
        stepsTrack = Color(0xFFDCE6F0),
        waterAccent = Color(0xFF0284C7),
        waterTrack = Color(0xFFDCE6F0),
        selectedCardBg = Color(0xFFEAF5FD)
    )
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val prefs = getSharedPreferences(WaterPrefs.PREFS_NAME, Context.MODE_PRIVATE)
        WaterPrefs.syncDayAndResetIfMidnight(this, prefs)
        StepTracker.syncDateIfNeeded(this, prefs)
        WaterPrefs.scheduleMidnightReset(this)

        setContent {
            var currentScreen by remember { mutableStateOf(AppScreen.Dashboard) }
            var editingGoal by remember { mutableStateOf<GoalEditTarget?>(null) }
            var confirmReset by remember { mutableStateOf<GoalEditTarget?>(null) }
            var hasStepPermission by remember {
                mutableStateOf(StepTracker.hasActivityPermission(this))
            }
            val hasStepSensor = remember { StepTracker.hasStepSensor(this) }
            var steps by remember { mutableIntStateOf(prefs.getInt(WaterPrefs.KEY_STEPS, 0)) }
            var waterMl by remember { mutableIntStateOf(prefs.getInt(WaterPrefs.KEY_WATER, 0)) }
            var stepsGoal by remember { mutableIntStateOf(WaterPrefs.getStepsGoal(prefs)) }
            var waterGoalMl by remember { mutableIntStateOf(WaterPrefs.getWaterGoal(prefs)) }
            var appDark by remember {
                mutableStateOf(WaterPrefs.getAppDark(this, prefs))
            }
            var stepsWidgetDark by remember {
                mutableStateOf(WaterPrefs.getStepsWidgetDark(this, prefs))
            }
            var waterWidgetDark by remember {
                mutableStateOf(WaterPrefs.getWaterWidgetDark(this, prefs))
            }
            var waterPresets by remember { mutableStateOf(WaterPrefs.getPresets(prefs)) }
            var selectedWaterButtons by remember {
                mutableStateOf(WaterPrefs.getSelectedButtons(prefs))
            }
            val scope = rememberCoroutineScope()
            val permissionLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.RequestPermission()
            ) { granted ->
                hasStepPermission = granted
            }

            DisposableEffect(hasStepPermission, hasStepSensor) {
                if (!hasStepPermission || !hasStepSensor) {
                    return@DisposableEffect onDispose {}
                }
                val sensorManager = getSystemService(SensorManager::class.java)
                val stepSensor = sensorManager?.getDefaultSensor(Sensor.TYPE_STEP_COUNTER)
                if (sensorManager == null || stepSensor == null) {
                    return@DisposableEffect onDispose {}
                }
                val sensorListener = object : SensorEventListener {
                    override fun onSensorChanged(event: SensorEvent) {
                        val total = event.values.firstOrNull()?.toInt() ?: return
                        val updated = StepTracker.onSensorReading(this@MainActivity, prefs, total)
                        if (updated != steps) {
                            steps = updated
                            scope.launch { StepsWidget.updateAllWidgets(this@MainActivity) }
                        }
                    }

                    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
                }
                sensorManager.registerListener(
                    sensorListener,
                    stepSensor,
                    SensorManager.SENSOR_DELAY_UI
                )
                onDispose {
                    sensorManager.unregisterListener(sensorListener)
                }
            }

            DisposableEffect(prefs) {
                val listener = SharedPreferences.OnSharedPreferenceChangeListener { sharedPrefs, key ->
                    if (key == null || key == WaterPrefs.KEY_STEPS) {
                        steps = sharedPrefs.getInt(WaterPrefs.KEY_STEPS, 0)
                    }
                    if (key == null || key == WaterPrefs.KEY_WATER) {
                        waterMl = sharedPrefs.getInt(WaterPrefs.KEY_WATER, 0)
                    }
                    if (key == null || key == WaterPrefs.KEY_STEPS_GOAL) {
                        stepsGoal = WaterPrefs.getStepsGoal(sharedPrefs)
                    }
                    if (key == null || key == WaterPrefs.KEY_WATER_GOAL) {
                        waterGoalMl = WaterPrefs.getWaterGoal(sharedPrefs)
                    }
                    if (key == null || key == WaterPrefs.KEY_APP_THEME) {
                        appDark = WaterPrefs.getAppDark(this@MainActivity, sharedPrefs)
                    }
                    if (key == null || key == WaterPrefs.KEY_STEPS_THEME) {
                        stepsWidgetDark = WaterPrefs.getStepsWidgetDark(this@MainActivity, sharedPrefs)
                    }
                    if (key == null || key == WaterPrefs.KEY_WATER_THEME) {
                        waterWidgetDark = WaterPrefs.getWaterWidgetDark(this@MainActivity, sharedPrefs)
                    }
                    if (key == null || key == WaterPrefs.KEY_WATER_PRESETS) {
                        waterPresets = WaterPrefs.getPresets(sharedPrefs)
                    }
                    if (key == null || key == WaterPrefs.KEY_WATER_SELECTED) {
                        selectedWaterButtons = WaterPrefs.getSelectedButtons(sharedPrefs)
                    }
                }
                prefs.registerOnSharedPreferenceChangeListener(listener)
                steps = prefs.getInt(WaterPrefs.KEY_STEPS, 0)
                waterMl = prefs.getInt(WaterPrefs.KEY_WATER, 0)
                stepsGoal = WaterPrefs.getStepsGoal(prefs)
                waterGoalMl = WaterPrefs.getWaterGoal(prefs)
                appDark = WaterPrefs.getAppDark(this@MainActivity, prefs)
                stepsWidgetDark = WaterPrefs.getStepsWidgetDark(this@MainActivity, prefs)
                waterWidgetDark = WaterPrefs.getWaterWidgetDark(this@MainActivity, prefs)
                waterPresets = WaterPrefs.getPresets(prefs)
                selectedWaterButtons = WaterPrefs.getSelectedButtons(prefs)
                scope.launch {
                    StepsWidget.updateAllWidgets(this@MainActivity)
                    WaterWidget.updateAllWidgets(this@MainActivity)
                }
                onDispose {
                    prefs.unregisterOnSharedPreferenceChangeListener(listener)
                }
            }

            val colors = remember(appDark) { appColorsFor(appDark) }

            MaterialTheme(
                colorScheme = if (appDark) {
                    darkColorScheme(background = colors.background, surface = colors.cardBg)
                } else {
                    lightColorScheme(background = colors.background, surface = colors.cardBg)
                }
            ) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = colors.background
                ) {
                    when (currentScreen) {
                        AppScreen.Dashboard -> {
                            FitnessDashboard(
                                colors = colors,
                                appDark = appDark,
                                onToggleAppTheme = {
                                    WaterPrefs.triggerWaterHaptic(this@MainActivity)
                                    val next = !appDark
                                    appDark = next
                                    WaterPrefs.setAppDark(prefs, next)
                                },
                                steps = steps,
                                stepsGoal = stepsGoal,
                                stepsWidgetDark = stepsWidgetDark,
                                hasStepSensor = hasStepSensor,
                                hasStepPermission = hasStepPermission,
                                onRequestStepPermission = {
                                    WaterPrefs.triggerWaterHaptic(this@MainActivity)
                                    permissionLauncher.launch(Manifest.permission.ACTIVITY_RECOGNITION)
                                },
                                waterMl = waterMl,
                                waterGoalMl = waterGoalMl,
                                waterWidgetDark = waterWidgetDark,
                                waterButtons = selectedWaterButtons,
                                onToggleStepsWidgetTheme = {
                                    WaterPrefs.triggerWaterHaptic(this@MainActivity)
                                    val next = !stepsWidgetDark
                                    stepsWidgetDark = next
                                    WaterPrefs.setStepsWidgetDark(prefs, next)
                                    scope.launch { StepsWidget.updateAllWidgets(this@MainActivity) }
                                },
                                onToggleWaterWidgetTheme = {
                                    WaterPrefs.triggerWaterHaptic(this@MainActivity)
                                    val next = !waterWidgetDark
                                    waterWidgetDark = next
                                    WaterPrefs.setWaterWidgetDark(prefs, next)
                                    scope.launch { WaterWidget.updateAllWidgets(this@MainActivity) }
                                },
                                onResetSteps = {
                                    WaterPrefs.triggerWaterHaptic(this@MainActivity)
                                    confirmReset = GoalEditTarget.Steps
                                },
                                onEditStepsGoal = {
                                    WaterPrefs.triggerWaterHaptic(this@MainActivity)
                                    editingGoal = GoalEditTarget.Steps
                                },
                                onOpenStepsTrack = {
                                    WaterPrefs.triggerWaterHaptic(this@MainActivity)
                                    currentScreen = AppScreen.StepsTrack
                                },
                                onPinStepsWidget = {
                                    WaterPrefs.triggerWaterHaptic(this@MainActivity)
                                    scope.launch {
                                        val pinned = GlanceAppWidgetManager(this@MainActivity)
                                            .requestPinGlanceAppWidget(
                                                receiver = StepsWidgetReceiver::class.java,
                                                preview = StepsWidget()
                                            )
                                        if (!pinned) {
                                            Toast.makeText(
                                                this@MainActivity,
                                                "Long-press home screen → Widgets to add",
                                                Toast.LENGTH_SHORT
                                            ).show()
                                        }
                                    }
                                },
                                onAddWater = { delta ->
                                    WaterPrefs.triggerWaterHaptic(this@MainActivity)
                                    WaterPrefs.recordWaterAdd(this@MainActivity, prefs, delta)
                                    waterMl = prefs.getInt(WaterPrefs.KEY_WATER, 0)
                                    scope.launch { WaterWidget.updateAllWidgets(this@MainActivity) }
                                },
                                onResetWater = {
                                    WaterPrefs.triggerWaterHaptic(this@MainActivity)
                                    confirmReset = GoalEditTarget.Water
                                },
                                onEditWaterGoal = {
                                    WaterPrefs.triggerWaterHaptic(this@MainActivity)
                                    editingGoal = GoalEditTarget.Water
                                },
                                onOpenWaterSettings = {
                                    WaterPrefs.triggerWaterHaptic(this@MainActivity)
                                    currentScreen = AppScreen.WaterSettings
                                },
                                onOpenWaterTrack = {
                                    WaterPrefs.triggerWaterHaptic(this@MainActivity)
                                    currentScreen = AppScreen.WaterTrack
                                },
                                onPinWaterWidget = {
                                    WaterPrefs.triggerWaterHaptic(this@MainActivity)
                                    scope.launch {
                                        val pinned = GlanceAppWidgetManager(this@MainActivity)
                                            .requestPinGlanceAppWidget(
                                                receiver = WaterWidgetReceiver::class.java,
                                                preview = WaterWidget()
                                            )
                                        if (!pinned) {
                                            Toast.makeText(
                                                this@MainActivity,
                                                "Long-press home screen → Widgets to add",
                                                Toast.LENGTH_SHORT
                                            ).show()
                                        }
                                    }
                                }
                            )
                        }

                        AppScreen.WaterTrack -> {
                            BackHandler { currentScreen = AppScreen.Dashboard }
                            var trackRefreshTick by remember { mutableIntStateOf(0) }
                            val db = remember { WaterDatabaseHelper(this@MainActivity) }
                            val historyEntries = remember(waterMl, waterGoalMl, trackRefreshTick) {
                                db.getEntriesForLastDays(30)
                            }
                            val todayLogs = remember(waterMl, trackRefreshTick) {
                                db.getLogsForDate(WaterDatabaseHelper.todayDateString())
                            }
                            WaterTrackScreen(
                                isDark = appDark,
                                entries = historyEntries,
                                todayLogs = todayLogs,
                                todayWaterMl = waterMl,
                                todayGoalMl = waterGoalMl,
                                onDeleteLogEntry = { log ->
                                    WaterPrefs.deleteWaterLog(this@MainActivity, prefs, log)
                                    waterMl = prefs.getInt(WaterPrefs.KEY_WATER, 0)
                                    scope.launch { WaterWidget.updateAllWidgets(this@MainActivity) }
                                    trackRefreshTick++
                                },
                                onDeleteDayRecord = { date ->
                                    db.deleteDay(date)
                                    if (date == WaterDatabaseHelper.todayDateString()) {
                                        WaterPrefs.resetTodayWater(this@MainActivity, prefs)
                                        waterMl = 0
                                        scope.launch { WaterWidget.updateAllWidgets(this@MainActivity) }
                                    }
                                    trackRefreshTick++
                                },
                                onBack = { currentScreen = AppScreen.Dashboard }
                            )
                        }

                        AppScreen.WaterSettings -> {
                            BackHandler { currentScreen = AppScreen.Dashboard }
                            WaterSettingsScreen(
                                colors = colors,
                                presets = waterPresets,
                                selectedButtons = selectedWaterButtons,
                                onUpdatePresets = { updatedPresets, updatedSelected ->
                                    waterPresets = updatedPresets
                                    selectedWaterButtons = updatedSelected
                                    WaterPrefs.savePresets(prefs, updatedPresets)
                                    WaterPrefs.saveSelectedButtons(prefs, updatedSelected)
                                    scope.launch { WaterWidget.updateAllWidgets(this@MainActivity) }
                                },
                                onConfirmSelection = { confirmed ->
                                    selectedWaterButtons = confirmed
                                    WaterPrefs.saveSelectedButtons(prefs, confirmed)
                                    scope.launch { WaterWidget.updateAllWidgets(this@MainActivity) }
                                    currentScreen = AppScreen.Dashboard
                                },
                                onBack = { currentScreen = AppScreen.Dashboard }
                            )
                        }

                        AppScreen.StepsTrack -> {
                            BackHandler { currentScreen = AppScreen.Dashboard }
                            var stepsRefreshTick by remember { mutableIntStateOf(0) }
                            val db = remember { StepsDatabaseHelper(this@MainActivity) }
                            val historyEntries = remember(steps, stepsGoal, stepsRefreshTick) {
                                db.getEntriesForLastDays(30)
                            }
                            StepsTrackScreen(
                                isDark = appDark,
                                entries = historyEntries,
                                todaySteps = steps,
                                todayGoalSteps = stepsGoal,
                                onDeleteDayRecord = { date ->
                                    db.deleteDay(date)
                                    if (date == WaterDatabaseHelper.todayDateString()) {
                                        StepTracker.resetTodaySteps(this@MainActivity, prefs)
                                        steps = 0
                                        scope.launch { StepsWidget.updateAllWidgets(this@MainActivity) }
                                    }
                                    stepsRefreshTick++
                                },
                                onBack = { currentScreen = AppScreen.Dashboard }
                            )
                        }
                    }

                    editingGoal?.let { target ->
                        GoalEditDialog(
                            colors = colors,
                            target = target,
                            currentGoal = if (target == GoalEditTarget.Steps) stepsGoal else waterGoalMl,
                            onDismiss = { editingGoal = null },
                            onSave = { newGoal ->
                                when (target) {
                                    GoalEditTarget.Steps -> {
                                        stepsGoal = newGoal
                                        WaterPrefs.saveStepsGoal(this@MainActivity, prefs, newGoal)
                                        scope.launch { StepsWidget.updateAllWidgets(this@MainActivity) }
                                    }
                                    GoalEditTarget.Water -> {
                                        waterGoalMl = newGoal
                                        WaterPrefs.saveWaterGoal(this@MainActivity, prefs, newGoal)
                                        scope.launch { WaterWidget.updateAllWidgets(this@MainActivity) }
                                    }
                                }
                                editingGoal = null
                            }
                        )
                    }

                    confirmReset?.let { target ->
                        ResetConfirmDialog(
                            colors = colors,
                            target = target,
                            onDismiss = { confirmReset = null },
                            onConfirm = {
                                when (target) {
                                    GoalEditTarget.Steps -> {
                                        StepTracker.resetTodaySteps(this@MainActivity, prefs)
                                        steps = 0
                                        scope.launch { StepsWidget.updateAllWidgets(this@MainActivity) }
                                    }
                                    GoalEditTarget.Water -> {
                                        WaterPrefs.resetTodayWater(this@MainActivity, prefs)
                                        waterMl = 0
                                        scope.launch { WaterWidget.updateAllWidgets(this@MainActivity) }
                                    }
                                }
                                confirmReset = null
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FitnessDashboard(
    colors: AppColors,
    appDark: Boolean,
    onToggleAppTheme: () -> Unit,
    steps: Int,
    stepsGoal: Int,
    stepsWidgetDark: Boolean,
    hasStepSensor: Boolean,
    hasStepPermission: Boolean,
    onRequestStepPermission: () -> Unit,
    waterMl: Int,
    waterGoalMl: Int,
    waterWidgetDark: Boolean,
    waterButtons: List<Int>,
    onToggleStepsWidgetTheme: () -> Unit,
    onToggleWaterWidgetTheme: () -> Unit,
    onResetSteps: () -> Unit,
    onEditStepsGoal: () -> Unit,
    onOpenStepsTrack: () -> Unit,
    onPinStepsWidget: () -> Unit,
    onAddWater: (Int) -> Unit,
    onResetWater: () -> Unit,
    onEditWaterGoal: () -> Unit,
    onOpenWaterSettings: () -> Unit,
    onOpenWaterTrack: () -> Unit,
    onPinWaterWidget: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .systemBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Daily Tracker",
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.primaryText
                )
                Text(
                    text = "Manage your steps & water widgets",
                    fontSize = 13.sp,
                    color = colors.secondaryText
                )
            }
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(colors.cardBg)
                    .clickable(onClick = onToggleAppTheme),
                contentAlignment = Alignment.Center
            ) {
                ThemeVectorIcon(
                    isDark = appDark,
                    tint = if (appDark) Color(0xFF38BDF8) else Color(0xFFF59E0B)
                )
            }
        }

        MetricCard(
            colors = colors,
            title = "STEPS",
            valueText = "%,d".format(steps),
            goalText = "Goal: %,d steps".format(stepsGoal),
            progress = (steps.toFloat() / stepsGoal).coerceIn(0f, 1f),
            accentColor = colors.stepsAccent,
            trackColor = colors.stepsTrack,
            isWidgetDark = stepsWidgetDark,
            onToggleWidgetTheme = onToggleStepsWidgetTheme,
            primaryActions = if (hasStepSensor && !hasStepPermission) {
                listOf(
                    MetricAction("Enable Step Sensor", onRequestStepPermission)
                )
            } else {
                emptyList()
            },
            secondaryActions = listOf(
                MetricAction("Goal", onEditStepsGoal),
                MetricAction("Track", onOpenStepsTrack),
                MetricAction("Reset", onResetSteps)
            ),
            pinWidgetLabel = "Add Steps Widget to Home",
            onPinWidget = onPinStepsWidget
        )

        MetricCard(
            colors = colors,
            title = "WATER INTAKE",
            valueText = "%,d ml".format(waterMl),
            goalText = "Goal: ${WaterPrefs.formatVolume(waterGoalMl)}",
            progress = (waterMl.toFloat() / waterGoalMl).coerceIn(0f, 1f),
            accentColor = colors.waterAccent,
            trackColor = colors.waterTrack,
            isWidgetDark = waterWidgetDark,
            onToggleWidgetTheme = onToggleWaterWidgetTheme,
            primaryActions = waterButtons.map { amountMl ->
                MetricAction(WaterPrefs.formatButtonLabel(amountMl)) { onAddWater(amountMl) }
            },
            deductActions = waterButtons.map { amountMl ->
                MetricAction("-${WaterPrefs.formatVolume(amountMl)}") { onAddWater(-amountMl) }
            },
            secondaryActions = listOf(
                MetricAction("Goal", onEditWaterGoal),
                MetricAction("Buttons", onOpenWaterSettings),
                MetricAction("Track", onOpenWaterTrack),
                MetricAction("Reset", onResetWater)
            ),
            pinWidgetLabel = "Add Water Widget to Home",
            onPinWidget = onPinWaterWidget
        )
    }
}

private data class MetricAction(
    val label: String,
    val onClick: () -> Unit
)

@Composable
private fun MetricCard(
    colors: AppColors,
    title: String,
    valueText: String,
    goalText: String,
    progress: Float,
    accentColor: Color,
    trackColor: Color,
    isWidgetDark: Boolean,
    onToggleWidgetTheme: () -> Unit,
    primaryActions: List<MetricAction>,
    deductActions: List<MetricAction> = emptyList(),
    secondaryActions: List<MetricAction>,
    pinWidgetLabel: String,
    onPinWidget: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = colors.cardBg),
        border = BorderStroke(1.dp, colors.cardBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp,
                    color = accentColor
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(colors.chipBg)
                            .clickable(onClick = onToggleWidgetTheme),
                        contentAlignment = Alignment.Center
                    ) {
                        ThemeVectorIcon(
                            isDark = isWidgetDark,
                            tint = if (isWidgetDark) Color(0xFF38BDF8) else Color(0xFFF59E0B)
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(trackColor)
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = "${(progress * 100).toInt()}%",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = accentColor
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = valueText,
                    fontSize = 32.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.primaryText
                )
                Text(
                    text = goalText,
                    fontSize = 13.sp,
                    color = colors.secondaryText
                )
            }

            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp)),
                color = accentColor,
                trackColor = trackColor
            )

            if (primaryActions.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    primaryActions.forEach { action ->
                        Button(
                            onClick = action.onClick,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = accentColor,
                                contentColor = Color.White
                            )
                        ) {
                            Text(
                                text = action.label,
                                maxLines = 1,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }

            if (deductActions.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    deductActions.forEach { action ->
                        OutlinedButton(
                            onClick = action.onClick,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(50),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                            border = BorderStroke(1.dp, colors.cardBorder),
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = colors.secondaryText
                            )
                        ) {
                            Text(
                                text = action.label,
                                maxLines = 1,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                secondaryActions.forEach { action ->
                    OutlinedButton(
                        onClick = action.onClick,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                        border = BorderStroke(1.dp, colors.cardBorder),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = colors.primaryText
                        )
                    ) {
                        Text(
                            text = action.label,
                            maxLines = 1,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }

            TextButton(
                onClick = onPinWidget,
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(vertical = 2.dp)
            ) {
                Text(
                    text = "+ $pinWidgetLabel",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = accentColor
                )
            }
        }
    }
}

@Composable
internal fun ThemeVectorIcon(isDark: Boolean, tint: Color) {
    Canvas(modifier = Modifier.size(16.dp)) {
        val w = size.width
        val h = size.height
        val cx = w / 2f
        val cy = h / 2f
        if (isDark) {
            // Crescent moon
            val path = Path().apply {
                addOval(
                    androidx.compose.ui.geometry.Rect(
                        left = w * 0.18f,
                        top = h * 0.16f,
                        right = w * 0.84f,
                        bottom = h * 0.82f
                    )
                )
            }
            val cut = Path().apply {
                addOval(
                    androidx.compose.ui.geometry.Rect(
                        left = w * 0.38f,
                        top = h * 0.10f,
                        right = w * 0.94f,
                        bottom = h * 0.66f
                    )
                )
            }
            val crescent = Path.combine(
                androidx.compose.ui.graphics.PathOperation.Difference,
                path,
                cut
            )
            drawPath(crescent, color = tint)
        } else {
            // Sun
            val r = w * 0.22f
            drawCircle(color = tint, radius = r, center = Offset(cx, cy))
            val inner = w * 0.32f
            val outer = w * 0.46f
            for (i in 0 until 8) {
                val angle = (i * 45.0) * PI / 180.0
                val sx = cx + (inner * cos(angle)).toFloat()
                val sy = cy + (inner * sin(angle)).toFloat()
                val ex = cx + (outer * cos(angle)).toFloat()
                val ey = cy + (outer * sin(angle)).toFloat()
                drawLine(
                    color = tint,
                    start = Offset(sx, sy),
                    end = Offset(ex, ey),
                    strokeWidth = 2.2f,
                    cap = StrokeCap.Round
                )
            }
        }
    }
}

@Composable
internal fun DeleteVectorIcon(tint: Color) {
    Canvas(modifier = Modifier.size(18.dp)) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = 2.2f, cap = StrokeCap.Round)
        // Lid
        drawLine(tint, Offset(w * 0.20f, h * 0.26f), Offset(w * 0.80f, h * 0.26f), strokeWidth = 2.2f, cap = StrokeCap.Round)
        drawLine(tint, Offset(w * 0.38f, h * 0.15f), Offset(w * 0.62f, h * 0.15f), strokeWidth = 2.2f, cap = StrokeCap.Round)
        // Body
        drawRoundRect(
            color = tint,
            topLeft = Offset(w * 0.26f, h * 0.28f),
            size = Size(w * 0.48f, h * 0.56f),
            cornerRadius = CornerRadius(3f, 3f),
            style = stroke
        )
        // Inner bars
        drawLine(tint, Offset(w * 0.42f, h * 0.42f), Offset(w * 0.42f, h * 0.70f), strokeWidth = 2f, cap = StrokeCap.Round)
        drawLine(tint, Offset(w * 0.58f, h * 0.42f), Offset(w * 0.58f, h * 0.70f), strokeWidth = 2f, cap = StrokeCap.Round)
    }
}

@Composable
private fun ResetConfirmDialog(
    colors: AppColors,
    target: GoalEditTarget,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    val isSteps = target == GoalEditTarget.Steps
    val context = LocalContext.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.cardBg,
        title = {
            Text(
                text = if (isSteps) "Reset Steps?" else "Reset Water Intake?",
                color = colors.primaryText,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Text(
                text = if (isSteps) {
                    "This will reset today's step count to 0. Are you sure?"
                } else {
                    "This will reset today's water intake to 0 ml. Are you sure?"
                },
                color = colors.secondaryText,
                fontSize = 14.sp
            )
        },
        confirmButton = {
            Button(
                onClick = {
                    WaterPrefs.triggerWaterHaptic(context)
                    onConfirm()
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFFEF4444),
                    contentColor = Color.White
                )
            ) {
                Text("Reset", fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(onClick = {
                WaterPrefs.triggerWaterHaptic(context)
                onDismiss()
            }) {
                Text("Cancel", color = colors.secondaryText)
            }
        }
    )
}

@Composable
private fun GoalEditDialog(
    colors: AppColors,
    target: GoalEditTarget,
    currentGoal: Int,
    onDismiss: () -> Unit,
    onSave: (Int) -> Unit
) {
    val isSteps = target == GoalEditTarget.Steps
    val accentColor = if (isSteps) colors.stepsAccent else colors.waterAccent
    val context = LocalContext.current

    val presets = if (isSteps) WaterPrefs.STEPS_GOAL_PRESETS else WaterPrefs.WATER_GOAL_PRESETS_ML
    val initialIndex = remember(currentGoal, isSteps) {
        presets.indices.minByOrNull { abs(presets[it] - currentGoal) } ?: 1
    }
    var selectedIndex by remember(currentGoal, isSteps) { mutableIntStateOf(initialIndex) }
    val chosenGoal = presets[selectedIndex]

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.cardBg,
        title = {
            Text(
                text = if (isSteps) "Set Steps Goal" else "Set Water Goal",
                color = colors.primaryText,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = if (isSteps) {
                        "%,d steps".format(chosenGoal)
                    } else {
                        "${chosenGoal / 1000}L (${WaterPrefs.formatVolume(chosenGoal)})"
                    },
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    color = accentColor
                )
                Slider(
                    value = selectedIndex.toFloat(),
                    onValueChange = { raw ->
                        val nextIdx = raw.roundToInt().coerceIn(0, presets.lastIndex)
                        if (nextIdx != selectedIndex) {
                            WaterPrefs.triggerWaterHaptic(context)
                            selectedIndex = nextIdx
                        }
                    },
                    valueRange = 0f..presets.lastIndex.toFloat(),
                    steps = presets.size - 2,
                    colors = SliderDefaults.colors(
                        thumbColor = accentColor,
                        activeTrackColor = accentColor,
                        inactiveTrackColor = if (isSteps) colors.stepsTrack else colors.waterTrack,
                        activeTickColor = Color.White,
                        inactiveTickColor = accentColor.copy(alpha = 0.5f)
                    )
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    presets.forEachIndexed { index, value ->
                        val isChosen = index == selectedIndex
                        Text(
                            text = if (isSteps) "${value / 1000}k" else "${value / 1000}L",
                            fontSize = 11.sp,
                            fontWeight = if (isChosen) FontWeight.Bold else FontWeight.Normal,
                            color = if (isChosen) accentColor else colors.secondaryText
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    WaterPrefs.triggerWaterHaptic(context)
                    onSave(chosenGoal)
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = accentColor,
                    contentColor = Color.White
                )
            ) {
                Text("Save", fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(onClick = {
                WaterPrefs.triggerWaterHaptic(context)
                onDismiss()
            }) {
                Text("Cancel", color = colors.secondaryText)
            }
        }
    )
}
