package com.example.fitnessapp.water

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.glance.appwidget.updateAll
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class MidnightResetReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val prefs = context.getSharedPreferences(WaterPrefs.PREFS_NAME, Context.MODE_PRIVATE)
        WaterPrefs.syncDayAndResetIfMidnight(context, prefs)
        WaterPrefs.scheduleMidnightReset(context)

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            try {
                WaterWidget().updateAll(context)
            } finally {
                pendingResult.finish()
            }
        }
    }
}
