package com.danulykk.coctracker.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Pets
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.SubcomposeAsyncImage
import com.danulykk.coctracker.domain.AppState
import com.danulykk.coctracker.domain.FormatUtils
import com.danulykk.coctracker.domain.HelperSim
import com.danulykk.coctracker.domain.SpriteResolver
import com.danulykk.coctracker.domain.UpgradeSlot
import com.danulykk.coctracker.ui.theme.CocColors
import kotlin.math.max

@Composable
fun UpgradeSprite(
    name: String,
    category: String = "builder",
    size: Dp = 44.dp,
    modifier: Modifier = Modifier
) {
    val uri = remember(name) { SpriteResolver.resolveAssetUri(name) }
    val isPreview = LocalInspectionMode.current
    val fallbackIcon = when (category) {
        "lab" -> Icons.Rounded.Science
        "pet" -> Icons.Rounded.Pets
        else -> Icons.Rounded.Build
    }
    val fallbackTint = when (category) {
        "lab" -> CocColors.Cyan
        "pet" -> CocColors.Purple
        else -> CocColors.Amber
    }

    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0x66000000))
            .border(1.dp, Color(0x1AFFFFFF), RoundedCornerShape(10.dp)),
        contentAlignment = Alignment.Center
    ) {
        if (uri != null && !isPreview) {
            SubcomposeAsyncImage(
                model = uri,
                contentDescription = name,
                contentScale = ContentScale.Fit,
                modifier = Modifier.size(size - 6.dp),
                loading = {
                    Icon(fallbackIcon, contentDescription = null, tint = fallbackTint, modifier = Modifier.size(size * 0.55f))
                },
                error = {
                    Icon(fallbackIcon, contentDescription = null, tint = fallbackTint, modifier = Modifier.size(size * 0.55f))
                }
            )
        } else {
            Icon(fallbackIcon, contentDescription = name, tint = fallbackTint, modifier = Modifier.size(size * 0.55f))
        }
    }
}

@Composable
fun StatusPill(
    text: String,
    color: Color,
    background: Color = color.copy(alpha = 0.16f),
    modifier: Modifier = Modifier
) {
    Surface(
        color = background,
        shape = RoundedCornerShape(6.dp),
        border = BorderStroke(1.dp, color.copy(alpha = 0.35f)),
        modifier = modifier
    ) {
        Text(
            text = text,
            color = color,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
        )
    }
}

@Composable
fun ImportJsonDialog(
    onDismiss: () -> Unit,
    onImport: (String) -> Boolean
) {
    var jsonText by remember { mutableStateOf("") }
    val clipboard = LocalClipboardManager.current
    val haptic = LocalHapticFeedback.current

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CocColors.BgCardElevated,
        title = {
            Text("Import Village JSON", fontWeight = FontWeight.Bold, color = CocColors.TextPrimary)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "In Clash of Clans: Settings -> More Settings -> Data Export -> Copy, then tap Paste below.",
                    style = MaterialTheme.typography.bodySmall,
                    color = CocColors.TextSecondary
                )
                OutlinedButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        clipboard.getText()?.text?.let { pasted ->
                            jsonText = pasted
                            if (pasted.trim().startsWith("{") && onImport(pasted)) {
                                onDismiss()
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    border = BorderStroke(1.dp, CocColors.Amber.copy(alpha = 0.6f))
                ) {
                    Icon(Icons.Rounded.ContentPaste, contentDescription = null, tint = CocColors.Amber, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Paste & Import from Clipboard", color = CocColors.Amber, fontWeight = FontWeight.Bold)
                }
                OutlinedTextField(
                    value = jsonText,
                    onValueChange = { jsonText = it },
                    placeholder = { Text("{\"tag\":\"#...\",\"buildings\":[...]}", fontSize = 12.sp) },
                    minLines = 4,
                    maxLines = 6,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (jsonText.isNotBlank() && onImport(jsonText)) {
                        onDismiss()
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = CocColors.Amber, contentColor = CocColors.BgRoot)
            ) {
                Text("Import Now", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = CocColors.TextSecondary)
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ApprenticeAssignSheet(
    state: AppState,
    now: Long,
    highlightSlotId: Int? = null,
    onDismiss: () -> Unit,
    onAssign: (slotId: Int, isOnce: Boolean) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var isOnceMode by remember { mutableStateOf(false) }
    val haptic = LocalHapticFeedback.current

    val activeBuilders = remember(state.slotsData, now, highlightSlotId) {
        (0..6).mapNotNull { id ->
            val slot = state.slotsData[id]
            if (slot != null && slot.finishTime > now) id to slot else null
        }.sortedWith(
            compareByDescending<Pair<Int, UpgradeSlot>> { it.first == highlightSlotId }
                .thenByDescending { it.second.finishTime }
        )
    }
    val longestFinish = activeBuilders.maxOfOrNull { it.second.finishTime } ?: 0L
    val readyAt = HelperSim.getHelperReadyAt(state, "builder", now)
    val cdRem = max(0L, readyAt - now)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = CocColors.BgCardElevated
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.Bolt, contentDescription = null, tint = CocColors.Amber)
                    Text(
                        "Builder's Apprentice (Lv ${state.settings.apprenticeHours})",
                        style = MaterialTheme.typography.titleMedium,
                        color = CocColors.TextPrimary
                    )
                }
                StatusPill(
                    text = if (cdRem > 0L) "CD: ${FormatUtils.formatShortDuration(cdRem)}" else "Ready",
                    color = if (cdRem > 0L) CocColors.Amber else CocColors.Green
                )
            }

            if (cdRem > 0L) {
                Text(
                    text = "Cooldown active: assigning queues Apprentice cleanly without cutting hours upfront (1:1 with in-game timer).",
                    style = MaterialTheme.typography.bodySmall,
                    color = CocColors.TextSecondary
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = !isOnceMode,
                    onClick = { isOnceMode = false },
                    label = { Text("Auto (Every 23h)") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = CocColors.Amber.copy(alpha = 0.22f),
                        selectedLabelColor = CocColors.AmberBright
                    )
                )
                FilterChip(
                    selected = isOnceMode,
                    onClick = { isOnceMode = true },
                    label = { Text("Once (1 Shift, -${state.settings.apprenticeHours}h)") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = CocColors.Cyan.copy(alpha = 0.22f),
                        selectedLabelColor = CocColors.Cyan
                    )
                )
            }

            if (activeBuilders.isEmpty()) {
                Text(
                    "No active builder upgrades to boost.",
                    color = CocColors.TextSecondary,
                    modifier = Modifier.padding(vertical = 16.dp)
                )
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(activeBuilders, key = { it.first }) { (id, slot) ->
                        val isAssigned = slot.autoHelper
                        val isSuggested = highlightSlotId != null && id == highlightSlotId
                        val isLongest = slot.finishTime == longestFinish
                        val remStr = FormatUtils.formatShortDuration(slot.finishTime - now)
                        val borderColor = when {
                            isAssigned -> CocColors.Amber
                            isSuggested -> CocColors.AmberBright
                            else -> CocColors.Border
                        }
                        Surface(
                            color = if (isSuggested) CocColors.Amber.copy(alpha = 0.08f) else CocColors.BgCard,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, borderColor),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onAssign(id, isOnceMode)
                                    onDismiss()
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                UpgradeSprite(name = slot.name, category = "builder", size = 38.dp)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = slot.name,
                                        color = CocColors.TextPrimary,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(Modifier.height(3.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Text("$remStr left", fontSize = 12.sp, color = CocColors.TextSecondary)
                                        if (isSuggested) StatusPill("Stagger", CocColors.AmberBright)
                                        if (isLongest) StatusPill("Longest", CocColors.Green)
                                        if (isAssigned) StatusPill(if (slot.autoOnce) "Once" else "Auto", CocColors.Cyan)
                                    }
                                }
                                Text(
                                    text = if (isAssigned && slot.autoOnce == isOnceMode) "Remove" else "Assign",
                                    color = if (isAssigned && slot.autoOnce == isOnceMode) CocColors.Red else CocColors.Amber,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
