package com.example.fitnessapp.water

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.example.fitnessapp.MainActivity
import com.example.fitnessapp.R
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.merge

private val WaterAmountKey = ActionParameters.Key<Int>("water_amount_ml")

private data class WaterWidgetState(
    val waterMl: Int,
    val goalMl: Int,
    val buttons: List<Int>,
    val isDark: Boolean,
    val lastLoggedText: String
)

class WaterWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val prefs = context.getSharedPreferences(WaterPrefs.PREFS_NAME, Context.MODE_PRIVATE)
        WaterPrefs.syncDayAndResetIfMidnight(context, prefs)
        WaterPrefs.scheduleMidnightReset(context)

        fun readState(sharedPrefs: SharedPreferences): WaterWidgetState {
            val isDark = WaterPrefs.getWaterWidgetDark(context, sharedPrefs)
            return WaterWidgetState(
                waterMl = sharedPrefs.getInt(WaterPrefs.KEY_WATER, 0),
                goalMl = WaterPrefs.getWaterGoal(sharedPrefs),
                buttons = WaterPrefs.getSelectedButtons(sharedPrefs),
                isDark = isDark,
                lastLoggedText = WaterPrefs.getLastWaterText(sharedPrefs, isDark)
            )
        }

        val initialState = readState(prefs)
        val stateFlow = merge(
            callbackFlow {
                val listener = SharedPreferences.OnSharedPreferenceChangeListener { sharedPrefs, key ->
                    if (
                        key == null ||
                        key == WaterPrefs.KEY_WATER ||
                        key == WaterPrefs.KEY_WATER_GOAL ||
                        key == WaterPrefs.KEY_WATER_SELECTED ||
                        key == WaterPrefs.KEY_WATER_PRESETS ||
                        key == WaterPrefs.KEY_WATER_THEME ||
                        key == WaterPrefs.KEY_LAST_WATER_AMOUNT ||
                        key == WaterPrefs.KEY_LAST_WATER_TIME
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
            val progress = (state.waterMl.toFloat() / state.goalMl).coerceIn(0f, 1f)
            val percent = ((state.waterMl.toFloat() / state.goalMl) * 100).toInt().coerceAtLeast(0)
            val remainingMl = (state.goalMl - state.waterMl).coerceAtLeast(0)

            val cardDrawable = if (isDark) R.drawable.widget_card_dark else R.drawable.widget_card_light
            val dividerColor = if (isDark) Color(0xFF1F3042) else Color(0xFFE3ECF5)
            val primaryText = if (isDark) Color.White else Color(0xFF0F172A)
            val secondaryText = if (isDark) Color(0xFF8FA6BD) else Color(0xFF64748B)

            val dropletBitmap = remember { WaterPrefs.createDropletBitmap() }
            val gaugeBitmap = remember(progress, isDark) {
                WaterPrefs.createWaterGaugeBitmap(progress, isDark)
            }
            val cupBitmap = remember(isDark) { WaterPrefs.createCupIconBitmap(isDark) }
            val bottleBitmap = remember { WaterPrefs.createBottleIconBitmap() }

            Column(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .background(ImageProvider(cardDrawable))
                    .padding(horizontal = 12.dp, vertical = 10.dp)
                    .clickable(actionStartActivity<MainActivity>()),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = GlanceModifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Image(
                        provider = ImageProvider(dropletBitmap),
                        contentDescription = "Water",
                        modifier = GlanceModifier.size(18.dp)
                    )
                    Spacer(modifier = GlanceModifier.width(6.dp))
                    Column(modifier = GlanceModifier.defaultWeight()) {
                        Text(
                            text = "Water Intake",
                            style = TextStyle(
                                color = ColorProvider(primaryText),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            )
                        )
                        Text(
                            text = "Goal: ${WaterPrefs.formatVolume(state.goalMl)}",
                            style = TextStyle(
                                color = ColorProvider(secondaryText),
                                fontSize = 10.sp
                            )
                        )
                    }
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            text = "%,d ml".format(state.waterMl),
                            style = TextStyle(
                                color = ColorProvider(primaryText),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        )
                        Text(
                            text = " / $percent%",
                            style = TextStyle(
                                color = ColorProvider(secondaryText),
                                fontSize = 11.sp
                            )
                        )
                    }
                }

                Spacer(modifier = GlanceModifier.height(6.dp))
                Box(
                    modifier = GlanceModifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(dividerColor)
                ) {}
                Spacer(modifier = GlanceModifier.height(8.dp))

                Row(
                    modifier = GlanceModifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = GlanceModifier.size(82.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            provider = ImageProvider(gaugeBitmap),
                            contentDescription = null,
                            contentScale = ContentScale.Fit,
                            modifier = GlanceModifier.size(82.dp)
                        )
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "%,d".format(state.waterMl),
                                style = TextStyle(
                                    color = ColorProvider(primaryText),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                            Text(
                                text = if (remainingMl > 0) "${remainingMl} left" else "Done!",
                                style = TextStyle(
                                    color = ColorProvider(secondaryText),
                                    fontSize = 9.sp
                                )
                            )
                        }
                    }

                    Spacer(modifier = GlanceModifier.width(10.dp))

                    Column(
                        modifier = GlanceModifier.defaultWeight(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        state.buttons.forEachIndexed { index, amountMl ->
                            if (index > 0) {
                                Spacer(modifier = GlanceModifier.height(6.dp))
                            }
                            val isPrimary = index == 1 || state.buttons.size == 1
                            val pillDrawable = when {
                                isPrimary && isDark -> R.drawable.pill_primary_dark
                                isPrimary && !isDark -> R.drawable.pill_primary_light
                                !isPrimary && isDark -> R.drawable.pill_secondary_dark
                                else -> R.drawable.pill_secondary_light
                            }
                            val pillTextColor = if (isPrimary || isDark) {
                                Color.White
                            } else {
                                Color(0xFF0F172A)
                            }
                            val iconBitmap = if (isPrimary) bottleBitmap else cupBitmap

                            Row(
                                modifier = GlanceModifier
                                    .fillMaxWidth()
                                    .background(ImageProvider(pillDrawable))
                                    .padding(horizontal = 10.dp, vertical = 7.dp)
                                    .clickable(
                                        actionRunCallback<AddWaterAction>(
                                            actionParametersOf(WaterAmountKey to amountMl)
                                        )
                                    ),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Image(
                                    provider = ImageProvider(iconBitmap),
                                    contentDescription = null,
                                    contentScale = ContentScale.Fit,
                                    modifier = GlanceModifier.size(14.dp)
                                )
                                Spacer(modifier = GlanceModifier.width(5.dp))
                                Text(
                                    text = WaterPrefs.formatButtonLabel(amountMl),
                                    style = TextStyle(
                                        color = ColorProvider(pillTextColor),
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = GlanceModifier.height(6.dp))
                Box(
                    modifier = GlanceModifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(dividerColor)
                ) {}
                Spacer(modifier = GlanceModifier.height(4.dp))

                Row(
                    modifier = GlanceModifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = state.lastLoggedText,
                        modifier = GlanceModifier.defaultWeight(),
                        style = TextStyle(
                            color = ColorProvider(secondaryText),
                            fontSize = 10.sp
                        )
                    )
                    Text(
                        text = if (isDark) "•••" else "+",
                        style = TextStyle(
                            color = ColorProvider(secondaryText),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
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
                ComponentName(context, WaterWidgetReceiver::class.java)
            )
            ids.forEach { appWidgetId ->
                runCatching {
                    val glanceId = glanceManager.getGlanceIdBy(appWidgetId)
                    WaterWidget().update(context, glanceId)
                }
            }
        }
    }
}

class AddWaterAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        val amountMl = parameters[WaterAmountKey] ?: 250
        val prefs = context.getSharedPreferences(WaterPrefs.PREFS_NAME, Context.MODE_PRIVATE)
        WaterPrefs.triggerWidgetHaptic(context)
        WaterPrefs.recordWaterAdd(context, prefs, amountMl)
        WaterPrefs.scheduleMidnightReset(context)
        WaterWidget.updateAllWidgets(context)
    }
}

class WaterWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = WaterWidget()
}
