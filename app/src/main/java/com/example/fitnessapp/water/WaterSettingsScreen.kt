package com.example.fitnessapp.water

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.fitnessapp.AppColors
import com.example.fitnessapp.DeleteVectorIcon

@Composable
internal fun WaterSettingsScreen(
    colors: AppColors,
    presets: List<Int>,
    selectedButtons: List<Int>,
    onUpdatePresets: (List<Int>, List<Int>) -> Unit,
    onConfirmSelection: (List<Int>) -> Unit,
    onBack: () -> Unit
) {
    var draftSelected by remember(selectedButtons) { mutableStateOf(selectedButtons) }
    var customInput by remember { mutableStateOf("") }
    var feedbackMessage by remember { mutableStateOf<String?>(null) }
    val context = LocalContext.current

    val accentColor = colors.waterAccent
    val canAddMore = presets.size < WaterPrefs.MAX_PRESETS
    val showConfirm = draftSelected.size == WaterPrefs.MAX_BUTTONS || draftSelected != selectedButtons

    Column(
        modifier = Modifier
            .fillMaxSize()
            .systemBarsPadding()
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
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
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                border = BorderStroke(1.dp, colors.cardBorder),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.primaryText)
            ) {
                Text("Back", fontSize = 13.sp)
            }
            Text(
                text = "Water Buttons (${draftSelected.size}/${WaterPrefs.MAX_BUTTONS})",
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = colors.primaryText
            )
            Text(
                text = "${presets.size}/${WaterPrefs.MAX_PRESETS} presets",
                fontSize = 12.sp,
                color = colors.secondaryText
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = customInput,
                onValueChange = { value ->
                    customInput = value.filter { it.isDigit() }
                    feedbackMessage = null
                },
                modifier = Modifier.weight(1f),
                singleLine = true,
                enabled = canAddMore,
                placeholder = {
                    Text(
                        text = if (canAddMore) "Add custom ml (e.g. 750)" else "Max 5 presets reached",
                        fontSize = 13.sp
                    )
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = accentColor,
                    unfocusedBorderColor = colors.cardBorder,
                    focusedTextColor = colors.primaryText,
                    unfocusedTextColor = colors.primaryText
                )
            )
            Button(
                onClick = {
                    WaterPrefs.triggerWaterHaptic(context)
                    val amount = customInput.toIntOrNull()
                    when {
                        !canAddMore -> {
                            feedbackMessage = "Maximum 5 presets allowed."
                        }
                        amount == null || amount <= 0 -> {
                            feedbackMessage = "Enter a valid amount > 0 ml."
                        }
                        amount > 10_000 -> {
                            feedbackMessage = "Max preset is 10,000 ml."
                        }
                        amount in presets -> {
                            feedbackMessage = "${WaterPrefs.formatVolume(amount)} already exists."
                        }
                        else -> {
                            val updatedPresets = (presets + amount).sorted()
                            val updatedDraft = if (draftSelected.size < WaterPrefs.MAX_BUTTONS) {
                                draftSelected + amount
                            } else {
                                draftSelected
                            }
                            draftSelected = updatedDraft
                            onUpdatePresets(updatedPresets, updatedDraft)
                            customInput = ""
                            feedbackMessage = null
                        }
                    }
                },
                enabled = canAddMore,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = accentColor,
                    contentColor = Color.White
                )
            ) {
                Text("Add", fontWeight = FontWeight.SemiBold)
            }
        }

        if (feedbackMessage != null) {
            Text(
                text = feedbackMessage.orEmpty(),
                fontSize = 12.sp,
                color = accentColor
            )
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            presets.forEach { presetMl ->
                val isSelected = presetMl in draftSelected
                val isCustom = presetMl !in WaterPrefs.DEFAULT_PRESETS
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            WaterPrefs.triggerWaterHaptic(context)
                            if (isSelected) {
                                if (draftSelected.size <= WaterPrefs.MIN_BUTTONS) {
                                    feedbackMessage = "At least 1 button must be selected."
                                } else {
                                    feedbackMessage = null
                                    draftSelected = draftSelected.filterNot { it == presetMl }
                                }
                            } else {
                                if (draftSelected.size >= WaterPrefs.MAX_BUTTONS) {
                                    feedbackMessage = "Max 2 buttons allowed. Deselect one first."
                                } else {
                                    feedbackMessage = null
                                    draftSelected = draftSelected + presetMl
                                }
                            }
                        },
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (isSelected) colors.selectedCardBg else colors.cardBg
                    ),
                    border = BorderStroke(
                        width = if (isSelected) 1.5.dp else 1.dp,
                        color = if (isSelected) accentColor else colors.cardBorder
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = WaterPrefs.formatVolume(presetMl),
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = colors.primaryText
                            )
                            Text(
                                text = WaterPrefs.formatButtonLabel(presetMl),
                                fontSize = 12.sp,
                                color = colors.secondaryText
                            )
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (isCustom) {
                                IconButton(
                                    onClick = {
                                        WaterPrefs.triggerWaterHaptic(context)
                                        val remainingPresets = presets.filterNot { it == presetMl }
                                        val remainingDraft = draftSelected
                                            .filterNot { it == presetMl }
                                            .ifEmpty { listOf(remainingPresets.first()) }
                                        draftSelected = remainingDraft
                                        feedbackMessage = null
                                        onUpdatePresets(remainingPresets, remainingDraft)
                                    },
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    DeleteVectorIcon(tint = Color(0xFFEF4444))
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(if (isSelected) accentColor else colors.chipBg)
                                    .padding(horizontal = 12.dp, vertical = 5.dp)
                            ) {
                                Text(
                                    text = if (isSelected) "Selected" else "Select",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (isSelected) Color.White else colors.primaryText
                                )
                            }
                        }
                    }
                }
            }
        }

        if (showConfirm) {
            Button(
                onClick = {
                    WaterPrefs.triggerWaterHaptic(context)
                    onConfirmSelection(draftSelected)
                },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(
                    containerColor = accentColor,
                    contentColor = Color.White
                )
            ) {
                Text(
                    text = "Confirm",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
