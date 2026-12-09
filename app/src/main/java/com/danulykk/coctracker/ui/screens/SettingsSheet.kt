package com.danulykk.coctracker.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.danulykk.coctracker.domain.AppSettings
import com.danulykk.coctracker.notifications.NotificationScheduler
import com.danulykk.coctracker.ui.components.StatusPill
import com.danulykk.coctracker.ui.theme.CocColors
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsSheet(
    settings: AppSettings,
    onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit,
    onSendTestNotification: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var exactAlarmAllowed by remember {
        mutableStateOf(NotificationScheduler.canScheduleExactAlarms(context))
    }

    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                exactAlarmAllowed = NotificationScheduler.canScheduleExactAlarms(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = CocColors.BgCardElevated
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Tracker Settings", style = MaterialTheme.typography.titleLarge, color = CocColors.TextPrimary)
                StatusPill("100% Offline", CocColors.Green)
            }

            // Exact Alarm Permission Card (critical on Android 14/15 Pixel 9 Pro)
            Surface(
                color = if (exactAlarmAllowed) CocColors.Green.copy(alpha = 0.08f) else CocColors.Amber.copy(alpha = 0.12f),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, if (exactAlarmAllowed) CocColors.Green.copy(alpha = 0.4f) else CocColors.Amber.copy(alpha = 0.6f))
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(
                            imageVector = if (exactAlarmAllowed) Icons.Rounded.Verified else Icons.Rounded.Warning,
                            contentDescription = null,
                            tint = if (exactAlarmAllowed) CocColors.Green else CocColors.Amber,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = if (exactAlarmAllowed) "Exact Pixel Alarms Active" else "Enable Exact Alarms for 1-Second Accuracy",
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = CocColors.TextPrimary
                        )
                    }
                    Text(
                        text = if (exactAlarmAllowed) {
                            "Timers fire even in Android Doze mode and restore automatically after reboot."
                        } else {
                            "Grant Alarms & Reminders permission so builder & helper notifications fire on the exact second."
                        },
                        fontSize = 12.sp,
                        color = CocColors.TextSecondary
                    )
                    if (!exactAlarmAllowed) {
                        Button(
                            onClick = {
                                context.startActivity(NotificationScheduler.buildExactAlarmSettingsIntent(context))
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = CocColors.Amber, contentColor = CocColors.BgRoot)
                        ) {
                            Icon(Icons.Rounded.Alarm, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.size(6.dp))
                            Text("Grant Exact Alarm Permission", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // Gold Pass Discount
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Gold Pass Builder & Lab Boost", fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = CocColors.TextPrimary)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0, 10, 15, 20).forEach { pct ->
                        FilterChip(
                            selected = settings.discount == pct,
                            onClick = { onUpdateSettings { it.copy(discount = pct) } },
                            label = { Text("$pct%") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = CocColors.Amber.copy(alpha = 0.22f),
                                selectedLabelColor = CocColors.AmberBright
                            )
                        )
                    }
                }
            }

            HorizontalDivider(color = CocColors.Border)

            // Helper Hut Levels
            Text("Helper Hut Levels (Auto-updated on JSON import)", fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = CocColors.TextPrimary)

            HelperLevelSlider(
                title = "Apprentice Builder",
                value = settings.apprenticeHours,
                range = 1..8,
                suffix = "h/day",
                accent = CocColors.Amber
            ) { v -> onUpdateSettings { it.copy(apprenticeHours = v) } }

            HelperLevelSlider(
                title = "Lab Assistant (Auto Slot #7)",
                value = settings.assistantHours,
                range = 1..12,
                suffix = "h/day",
                accent = CocColors.Cyan
            ) { v -> onUpdateSettings { it.copy(assistantHours = v) } }

            HelperLevelSlider(
                title = "Alchemist",
                value = settings.alchemistLevel,
                range = 0..7,
                suffix = "Lv",
                accent = CocColors.Purple
            ) { v -> onUpdateSettings { it.copy(alchemistLevel = v) } }

            HelperLevelSlider(
                title = "Prospector (Ore Converter)",
                value = settings.prospectorLevel,
                range = 0..5,
                suffix = "Lv",
                accent = CocColors.Starry
            ) { v -> onUpdateSettings { it.copy(prospectorLevel = v) } }

            HorizontalDivider(color = CocColors.Border)

            // Local Notification Toggles
            Text("Local Android Notifications", fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = CocColors.TextPrimary)

            NotificationToggleRow(
                title = "Upgrade Completion Alerts",
                subtitle = "Builders, Laboratory & Pet House exact timers",
                checked = settings.notifyUpgrades
            ) { c -> onUpdateSettings { it.copy(notifyUpgrades = c) } }

            NotificationToggleRow(
                title = "Helper Hut Cooldown Alerts",
                subtitle = "Isolated alerts for Apprentice, Assistant, Alchemist & Prospector",
                checked = settings.notifyHelpers
            ) { c -> onUpdateSettings { it.copy(notifyHelpers = c) } }

            OutlinedButton(
                onClick = onSendTestNotification,
                modifier = Modifier.fillMaxWidth(),
                border = BorderStroke(1.dp, CocColors.Cyan.copy(alpha = 0.6f))
            ) {
                Icon(Icons.Rounded.NotificationsActive, contentDescription = null, tint = CocColors.Cyan, modifier = Modifier.size(18.dp))
                Spacer(Modifier.size(8.dp))
                Text("Send Test Notification", color = CocColors.Cyan, fontWeight = FontWeight.Bold)
            }

            Spacer(Modifier.height(4.dp))
        }
    }
}

@Composable
private fun HelperLevelSlider(
    title: String,
    value: Int,
    range: IntRange,
    suffix: String,
    accent: androidx.compose.ui.graphics.Color,
    onValueChange: (Int) -> Unit
) {
    Column {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(title, fontSize = 12.sp, color = CocColors.TextSecondary)
            Text(
                if (suffix == "Lv") "Lv $value" else "Lv $value ($value$suffix)",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = accent
            )
        }
        Slider(
            value = value.toFloat().coerceIn(range.first.toFloat(), range.last.toFloat()),
            onValueChange = { onValueChange(it.roundToInt().coerceIn(range.first, range.last)) },
            valueRange = range.first.toFloat()..range.last.toFloat(),
            steps = (range.last - range.first - 1).coerceAtLeast(0),
            colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent)
        )
    }
}

@Composable
private fun NotificationToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, fontSize = 13.sp, color = CocColors.TextPrimary, fontWeight = FontWeight.Medium)
            Text(subtitle, fontSize = 11.sp, color = CocColors.TextSecondary)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(checkedTrackColor = CocColors.Amber)
        )
    }
}
