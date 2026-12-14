package com.example.fitnessapp.steps

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.ImageProvider
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.LinearProgressIndicator
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.example.fitnessapp.MainActivity
import com.example.fitnessapp.R
import com.example.fitnessapp.water.WaterPrefs
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.merge

private data class StepsWidgetState(
    val steps: Int,
    val goal: Int,
    val isDark: Boolean
)

class StepsWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val prefs = context.getSharedPreferences(WaterPrefs.PREFS_NAME, Context.MODE_PRIVATE)
        StepTracker.syncDateIfNeeded(context, prefs)
        StepTracker.readSensorOnce(context, prefs)

        fun readState(sharedPrefs: SharedPreferences): StepsWidgetState = StepsWidgetState(
            steps = sharedPrefs.getInt(WaterPrefs.KEY_STEPS, 0),
            goal = WaterPrefs.getStepsGoal(sharedPrefs),
            isDark = WaterPrefs.getStepsWidgetDark(context, sharedPrefs)
        )

        val initialState = readState(prefs)
        val stateFlow = merge(
            callbackFlow {
                val listener = SharedPreferences.OnSharedPreferenceChangeListener { sharedPrefs, key ->
                    if (
                        key == null ||
                        key == WaterPrefs.KEY_STEPS ||
                        key == WaterPrefs.KEY_STEPS_GOAL ||
                        key == WaterPrefs.KEY_STEPS_THEME
                    ) {
                        trySend(readState(sharedPrefs))
                    }
                }
                prefs.registerOnSharedPreferenceChangeListener(listener)
                trySend(readState(prefs))
                awaitClose {
                    prefs.unregisterOnSharedPreferenceChangeListener(listener)
                }
            },
            callbackFlow {
                refreshTrigger.collect {
                    trySend(readState(prefs))
                }
            }
        )

        provideContent {
            val state by stateFlow.collectAsState(initial = initialState)
            val isDark = state.isDark
            val progress = (state.steps.toFloat() / state.goal).coerceIn(0f, 1f)
            val percent = ((state.steps.toFloat() / state.goal) * 100).toInt().coerceAtLeast(0)

            val cardDrawable = if (isDark) R.drawable.widget_card_dark else R.drawable.widget_card_light
            val accentColor = if (isDark) Color(0xFF38BDF8) else Color(0xFF0284C7)
            val primaryText = if (isDark) Color.White else Color(0xFF0F172A)
            val secondaryText = if (isDark) Color(0xFF8FA6BD) else Color(0xFF64748B)
            val trackColor = if (isDark) Color(0xFF223345) else Color(0xFFDCE6F0)

            Column(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .background(ImageProvider(cardDrawable))
                    .padding(14.dp)
                    .clickable(actionStartActivity<MainActivity>()),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = GlanceModifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "STEPS",
                        modifier = GlanceModifier.defaultWeight(),
                        style = TextStyle(
                            color = ColorProvider(accentColor),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    )
                    Text(
                        text = "$percent%",
                        style = TextStyle(
                            color = ColorProvider(secondaryText),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium
                        )
                    )
                }
                Spacer(modifier = GlanceModifier.height(4.dp))
                Text(
                    text = "%,d".format(state.steps),
                    style = TextStyle(
                        color = ColorProvider(primaryText),
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold
                    )
                )
                Text(
                    text = "of %,d goal".format(state.goal),
                    style = TextStyle(
                        color = ColorProvider(secondaryText),
                        fontSize = 11.sp
                    )
                )
                Spacer(modifier = GlanceModifier.height(8.dp))
                LinearProgressIndicator(
                    progress = progress,
                    modifier = GlanceModifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .cornerRadius(3.dp),
                    color = ColorProvider(accentColor),
                    backgroundColor = ColorProvider(trackColor)
                )
            }
        }
    }

    companion object {
        private val refreshTrigger = MutableStateFlow(0)

        suspend fun updateAllWidgets(context: Context) {
            refreshTrigger.value += 1
            val appWidgetManager = AppWidgetManager.getInstance(context)
            val glanceManager = GlanceAppWidgetManager(context)
            val ids = appWidgetManager.getAppWidgetIds(
                ComponentName(context, StepsWidgetReceiver::class.java)
            )
            ids.forEach { appWidgetId ->
                runCatching {
                    val glanceId = glanceManager.getGlanceIdBy(appWidgetId)
                    StepsWidget().update(context, glanceId)
                }
            }
        }
    }
}

class StepsWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = StepsWidget()
}
