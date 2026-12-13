package com.example.fitnessapp.water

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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.fitnessapp.DeleteVectorIcon
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.roundToInt

private enum class TrackPeriod(val label: String, val subtitle: String) {
    DAY("Day", "Today"),
    WEEK("Week", "This Week"),
    MONTH("Month", "This Month")
}

private data class ChartBarItem(
    val label: String,
    val percent: Int,
    val totalMl: Int
)

@Composable
fun WaterTrackScreen(
    isDark: Boolean,
    entries: List<DailyWaterEntry>,
    todayLogs: List<WaterLogEntry>,
    todayWaterMl: Int,
    todayGoalMl: Int,
    onDeleteLogEntry: (WaterLogEntry) -> Unit,
    onDeleteDayRecord: (String) -> Unit,
    onBack: () -> Unit
) {
    var selectedPeriod by remember { mutableStateOf(TrackPeriod.DAY) }
    var recordPendingDelete by remember { mutableStateOf<DailyWaterEntry?>(null) }
    var logPendingDelete by remember { mutableStateOf<WaterLogEntry?>(null) }
    val context = LocalContext.current

    val bgColor = if (isDark) Color(0xFF0B121A) else Color(0xFFF3F7FB)
    val cardBg = if (isDark) Color(0xFF111C28) else Color.White
    val cardBorder = if (isDark) Color(0xFF1E3246) else Color(0xFFDCE7F3)
    val primaryText = if (isDark) Color.White else Color(0xFF0F172A)
    val secondaryText = if (isDark) Color(0xFF8FA6BD) else Color(0xFF64748B)
    val blueAccent = if (isDark) Color(0xFF38BDF8) else Color(0xFF0284C7)
    val blueDeep = if (isDark) Color(0xFF0288D1) else Color(0xFF0369A1)
    val badgeBg = if (isDark) Color(0xFF183145) else Color(0xFFEAF5FD)

    val todayStr = remember { WaterDatabaseHelper.todayDateString() }
    val entryMap = remember(entries, todayWaterMl, todayGoalMl, todayStr) {
        entries.associateBy { it.date }.toMutableMap().apply {
            if (!containsKey(todayStr) || todayWaterMl > 0) {
                put(todayStr, DailyWaterEntry(todayStr, todayWaterMl, todayGoalMl))
            }
        }
    }

    val chartBars = remember(selectedPeriod, entryMap, todayStr) {
        buildChartBars(selectedPeriod, entryMap, todayStr)
    }

    val avgMl = remember(chartBars) {
        if (chartBars.isEmpty()) 0 else chartBars.map { it.totalMl }.average().roundToInt()
    }
    val avgPercent = remember(chartBars) {
        if (chartBars.isEmpty()) 0 else chartBars.map { it.percent }.average().roundToInt()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(bgColor)
            .systemBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            OutlinedButton(
                onClick = {
                    WaterPrefs.triggerWaterHaptic(context)
                    onBack()
                },
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                border = BorderStroke(1.dp, cardBorder),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = primaryText)
            ) {
                Text("Back", fontSize = 13.sp)
            }
            Text(
                text = "Hydration Track",
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                color = primaryText
            )
            Spacer(modifier = Modifier.size(56.dp))
        }

        // Day (default) / Week / Month
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(50),
            colors = CardDefaults.cardColors(containerColor = cardBg),
            border = BorderStroke(1.dp, cardBorder)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                TrackPeriod.entries.forEach { period ->
                    val isSelected = period == selectedPeriod
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(50))
                            .background(if (isSelected) blueAccent else Color.Transparent)
                            .clickable {
                                WaterPrefs.triggerWaterHaptic(context)
                                selectedPeriod = period
                            }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = period.label,
                            fontSize = 14.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = if (isSelected) Color.White else secondaryText
                        )
                    }
                }
            }
        }

        // Hydration Stats Bar Chart Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = cardBg),
            border = BorderStroke(1.dp, cardBorder)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Hydration Stats",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = primaryText
                    )
                    Text(
                        text = selectedPeriod.subtitle,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = blueAccent
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(190.dp),
                    verticalAlignment = Alignment.Bottom
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxHeight()
                            .padding(bottom = 22.dp, top = 18.dp, end = 8.dp),
                        verticalArrangement = Arrangement.SpaceBetween,
                        horizontalAlignment = Alignment.End
                    ) {
                        listOf("100", "75", "50", "25", "0").forEach { tick ->
                            Text(
                                text = tick,
                                fontSize = 11.sp,
                                color = secondaryText
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    ) {
                        val gridColor = if (isDark) Color(0xFF1F3042) else Color(0xFFE2E8F0)
                        Canvas(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(bottom = 22.dp, top = 18.dp)
                        ) {
                            val dashEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
                            for (i in 0..4) {
                                val y = size.height * (i / 4f)
                                drawLine(
                                    color = gridColor,
                                    start = Offset(0f, y),
                                    end = Offset(size.width, y),
                                    strokeWidth = 1.5f,
                                    pathEffect = dashEffect
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxSize(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.Bottom
                        ) {
                            chartBars.forEach { bar ->
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight(),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Bottom
                                ) {
                                    Text(
                                        text = "${bar.percent}%",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = blueAccent,
                                        maxLines = 1
                                    )
                                    Spacer(modifier = Modifier.height(3.dp))
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxWidth(),
                                        contentAlignment = Alignment.BottomCenter
                                    ) {
                                        val fraction = (bar.percent / 100f).coerceIn(0.04f, 1f)
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth(0.45f)
                                                .fillMaxHeight(fraction)
                                                .clip(RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp))
                                                .background(
                                                    brush = Brush.verticalGradient(
                                                        colors = listOf(
                                                            Color(0xFF38BDF8),
                                                            blueDeep
                                                        )
                                                    )
                                                )
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = bar.label,
                                        fontSize = 11.sp,
                                        color = secondaryText,
                                        textAlign = TextAlign.Center,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        Text(
            text = "Progress Summary",
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            color = primaryText
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SummaryStatCard(
                modifier = Modifier.weight(1f),
                cardBg = cardBg,
                cardBorder = cardBorder,
                badgeBg = badgeBg,
                badgeText = "💧",
                valueText = WaterPrefs.formatVolume(avgMl),
                labelText = when (selectedPeriod) {
                    TrackPeriod.DAY -> "Today's Intake"
                    TrackPeriod.WEEK -> "Weekly Average"
                    TrackPeriod.MONTH -> "Monthly Average"
                },
                primaryText = primaryText,
                secondaryText = secondaryText
            )
            SummaryStatCard(
                modifier = Modifier.weight(1f),
                cardBg = cardBg,
                cardBorder = cardBorder,
                badgeBg = badgeBg,
                badgeText = "🎯",
                valueText = "$avgPercent%",
                labelText = "Average Goal",
                primaryText = primaryText,
                secondaryText = secondaryText
            )
        }

        // Daily Records: on Day tab show all timestamped logs; on Week/Month show daily summaries
        val sortedHistory = remember(entryMap) {
            entryMap.values.sortedByDescending { it.date }
        }
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = cardBg),
            border = BorderStroke(1.dp, cardBorder)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = if (selectedPeriod == TrackPeriod.DAY) "Today's Water Logs" else "Daily Records",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = primaryText
                )

                if (selectedPeriod == TrackPeriod.DAY) {
                    if (todayLogs.isEmpty()) {
                        Text(
                            text = "No water logged today.",
                            fontSize = 13.sp,
                            color = secondaryText
                        )
                    } else {
                        todayLogs.forEach { log ->
                            val sign = if (log.amountMl >= 0) "+" else ""
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "$sign${WaterPrefs.formatVolume(log.amountMl)}",
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (log.amountMl >= 0) primaryText else Color(0xFFEF4444)
                                    )
                                    Text(
                                        text = log.timeLabel,
                                        fontSize = 12.sp,
                                        color = secondaryText
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        WaterPrefs.triggerWaterHaptic(context)
                                        logPendingDelete = log
                                    },
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    DeleteVectorIcon(tint = Color(0xFFEF4444))
                                }
                            }
                        }
                    }
                } else {
                    if (sortedHistory.isEmpty()) {
                        Text(
                            text = "No records yet.",
                            fontSize = 13.sp,
                            color = secondaryText
                        )
                    } else {
                        sortedHistory.take(14).forEach { entry ->
                            val pct = ((entry.totalMl.toFloat() / entry.goalMl) * 100)
                                .toInt()
                                .coerceAtLeast(0)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = formatDisplayDate(entry.date, todayStr),
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = primaryText
                                    )
                                    Text(
                                        text = "${WaterPrefs.formatVolume(entry.totalMl)} / ${WaterPrefs.formatVolume(entry.goalMl)} ($pct%)",
                                        fontSize = 12.sp,
                                        color = secondaryText
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        WaterPrefs.triggerWaterHaptic(context)
                                        recordPendingDelete = entry
                                    },
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    DeleteVectorIcon(tint = Color(0xFFEF4444))
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    logPendingDelete?.let { log ->
        val sign = if (log.amountMl >= 0) "+" else ""
        AlertDialog(
            onDismissRequest = { logPendingDelete = null },
            containerColor = cardBg,
            title = {
                Text(
                    text = "Remove Water Log?",
                    color = primaryText,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = "Remove $sign${WaterPrefs.formatVolume(log.amountMl)} logged at ${log.timeLabel}?",
                    color = secondaryText,
                    fontSize = 14.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        WaterPrefs.triggerWaterHaptic(context)
                        onDeleteLogEntry(log)
                        logPendingDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFFEF4444),
                        contentColor = Color.White
                    )
                ) {
                    Text("Remove", fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    WaterPrefs.triggerWaterHaptic(context)
                    logPendingDelete = null
                }) {
                    Text("Cancel", color = secondaryText)
                }
            }
        )
    }

    recordPendingDelete?.let { entry ->
        AlertDialog(
            onDismissRequest = { recordPendingDelete = null },
            containerColor = cardBg,
            title = {
                Text(
                    text = "Remove Record?",
                    color = primaryText,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = "Delete water intake record for ${formatDisplayDate(entry.date, todayStr)} (${WaterPrefs.formatVolume(entry.totalMl)})?",
                    color = secondaryText,
                    fontSize = 14.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        WaterPrefs.triggerWaterHaptic(context)
                        onDeleteDayRecord(entry.date)
                        recordPendingDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFFEF4444),
                        contentColor = Color.White
                    )
                ) {
                    Text("Remove", fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    WaterPrefs.triggerWaterHaptic(context)
                    recordPendingDelete = null
                }) {
                    Text("Cancel", color = secondaryText)
                }
            }
        )
    }
}

@Composable
private fun SummaryStatCard(
    modifier: Modifier,
    cardBg: Color,
    cardBorder: Color,
    badgeBg: Color,
    badgeText: String,
    valueText: String,
    labelText: String,
    primaryText: Color,
    secondaryText: Color
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = cardBg),
        border = BorderStroke(1.dp, cardBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(badgeBg),
                contentAlignment = Alignment.Center
            ) {
                Text(text = badgeText, fontSize = 15.sp)
            }
            Column {
                Text(
                    text = valueText,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = primaryText
                )
                Text(
                    text = labelText,
                    fontSize = 11.sp,
                    color = secondaryText
                )
            }
        }
    }
}

private fun buildChartBars(
    period: TrackPeriod,
    entryMap: Map<String, DailyWaterEntry>,
    todayStr: String
): List<ChartBarItem> {
    return when (period) {
        TrackPeriod.DAY -> {
            val entry = entryMap[todayStr]
            val ml = entry?.totalMl ?: 0
            val goal = entry?.goalMl ?: WaterPrefs.DEFAULT_WATER_GOAL_ML
            val pct = ((ml.toFloat() / goal) * 100).roundToInt().coerceIn(0, 100)
            listOf(ChartBarItem("Today", pct, ml))
        }
        TrackPeriod.WEEK -> {
            val cal = Calendar.getInstance()
            cal.add(Calendar.DAY_OF_YEAR, -6)
            val dayFmt = SimpleDateFormat("EEE", Locale.US)
            (0..6).map {
                val dateStr = WaterDatabaseHelper.formatDate(cal.time)
                val entry = entryMap[dateStr]
                val ml = entry?.totalMl ?: 0
                val goal = entry?.goalMl ?: WaterPrefs.DEFAULT_WATER_GOAL_ML
                val pct = ((ml.toFloat() / goal) * 100).roundToInt().coerceIn(0, 100)
                val item = ChartBarItem(dayFmt.format(cal.time), pct, ml)
                cal.add(Calendar.DAY_OF_YEAR, 1)
                item
            }
        }
        TrackPeriod.MONTH -> {
            val cal = Calendar.getInstance()
            cal.add(Calendar.DAY_OF_YEAR, -27)
            (1..4).map { weekIdx ->
                var sumMl = 0
                var sumGoal = 0
                repeat(7) {
                    val dateStr = WaterDatabaseHelper.formatDate(cal.time)
                    val entry = entryMap[dateStr]
                    if (entry != null) {
                        sumMl += entry.totalMl
                        sumGoal += entry.goalMl
                    }
                    cal.add(Calendar.DAY_OF_YEAR, 1)
                }
                val avgMl = sumMl / 7
                val pct = if (sumGoal > 0) {
                    ((sumMl.toFloat() / sumGoal) * 100).roundToInt().coerceIn(0, 100)
                } else {
                    0
                }
                ChartBarItem("W$weekIdx", pct, avgMl)
            }
        }
    }
}

private fun formatDisplayDate(dateStr: String, todayStr: String): String {
    if (dateStr == todayStr) return "Today ($dateStr)"
    return try {
        val parsed = SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(dateStr)
        if (parsed != null) {
            SimpleDateFormat("EEE, MMM d", Locale.US).format(parsed)
        } else {
            dateStr
        }
    } catch (_: Exception) {
        dateStr
    }
}
