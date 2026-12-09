package com.danulykk.coctracker.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.Pets
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.TrackChanges
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.danulykk.coctracker.domain.AppState
import com.danulykk.coctracker.domain.CwlRadar
import com.danulykk.coctracker.domain.FormatUtils
import com.danulykk.coctracker.domain.GameData
import com.danulykk.coctracker.domain.HelperSim
import com.danulykk.coctracker.domain.SlotDefinition
import com.danulykk.coctracker.domain.UpgradeRecommendation
import com.danulykk.coctracker.domain.UpgradeRecommender
import com.danulykk.coctracker.domain.UpgradeSlot
import com.danulykk.coctracker.domain.VillageImporter
import com.danulykk.coctracker.ui.PreviewSampleData
import com.danulykk.coctracker.ui.components.StatusPill
import com.danulykk.coctracker.ui.components.UpgradeSprite
import com.danulykk.coctracker.ui.theme.CoCTrackerTheme
import com.danulykk.coctracker.ui.theme.CocColors
import kotlin.math.max

@Composable
fun UpgradesScreen(
    state: AppState,
    gameData: GameData,
    now: Long,
    clipboardJson: String?,
    onImportClipboard: (String) -> Unit,
    onDismissClipboard: () -> Unit,
    onOpenImportDialog: () -> Unit,
    onOpenApprenticeSheet: (Int?) -> Unit,
    onClearSlot: (Int) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    var recommenderExpanded by rememberSaveable { mutableStateOf(true) }

    val sortedDefs = remember(state.slotsData, now / 10_000L) {
        VillageImporter.sortSlotDefinitions(gameData.slotDefinitions, state.slotsData, now)
    }
    val visibleDefs = remember(sortedDefs, state.slotsData) {
        sortedDefs.filter { def ->
            // Hide Goblin slots (6, 8) when idle to keep Pixel mobile feed clean
            if (def.id == 6 || def.id == 8) state.slotsData[def.id] != null else true
        }
    }
    val recResult = remember(state.villageSnapshot, state.slotsData, state.settings.discount, now / 60_000L) {
        UpgradeRecommender.getRecommendations(state, gameData, now)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 92.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Clipboard Auto-Detect 1-Tap Import Banner
        if (clipboardJson != null) {
            item(key = "clipboard_banner") {
                Surface(
                    color = CocColors.Green.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, CocColors.Green.copy(alpha = 0.55f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Rounded.ContentPaste, contentDescription = null, tint = CocColors.Green)
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Village JSON detected", color = CocColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            Text("Tap Import to update all TH19 timers", color = CocColors.TextSecondary, fontSize = 11.sp)
                        }
                        Button(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onImportClipboard(clipboardJson)
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = CocColors.Green, contentColor = CocColors.BgRoot),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                        ) {
                            Text("Import", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                        IconButton(onClick = onDismissClipboard, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Rounded.Close, contentDescription = "Dismiss", tint = CocColors.TextSecondary, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }

        // 2. Bento Overview: Builders Occupancy + Isolated Helper Hut
        item(key = "bento_overview") {
            BentoOverviewSection(
                state = state,
                now = now,
                onOpenApprenticeSheet = { onOpenApprenticeSheet(null) }
            )
        }

        // 3. Collapsible Next Upgrade Recommender
        item(key = "recommender") {
            RecommenderCard(
                status = recResult.status,
                idleCount = recResult.idleCount,
                startTime = recResult.startTime,
                recommendations = recResult.recommendations,
                discount = state.settings.discount,
                now = now,
                expanded = recommenderExpanded,
                onToggleExpand = { recommenderExpanded = !recommenderExpanded },
                onOpenImport = onOpenImportDialog
            )
        }

        // 4. Active / Ready / Idle Slot Cards (NO progress bars on slot cards; NO manual assign on Lab #7)
        items(visibleDefs, key = { it.id }) { def ->
            val slot = state.slotsData[def.id]
            SlotCard(
                def = def,
                slot = slot,
                state = state,
                gameData = gameData,
                now = now,
                onClear = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onClearSlot(def.id)
                }
            )
        }
    }
}

@Composable
private fun BentoOverviewSection(
    state: AppState,
    now: Long,
    onOpenApprenticeSheet: () -> Unit
) {
    val activeBuilders = (0..5).count { (state.slotsData[it]?.finishTime ?: 0L) > now }
    val labActive = (state.slotsData[7]?.finishTime ?: 0L) > now
    val petActive = (state.slotsData[9]?.finishTime ?: 0L) > now

    val appReadyAt = HelperSim.getHelperReadyAt(state, "builder", now)
    val labReadyAt = HelperSim.getHelperReadyAt(state, "lab", now)
    val alcReadyAt = HelperSim.getHelperReadyAt(state, "alchemist", now)
    val proReadyAt = HelperSim.getHelperReadyAt(state, "prospector", now)

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // Builders & Occupancy Bar
        Surface(
            color = CocColors.BgCard,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, CocColors.Border)
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.Build, contentDescription = null, tint = CocColors.Amber, modifier = Modifier.size(18.dp))
                        Text("Active Slots", style = MaterialTheme.typography.titleSmall, color = CocColors.TextPrimary)
                    }
                    StatusPill(
                        text = "$activeBuilders / 6 Builders",
                        color = if (activeBuilders == 6) CocColors.Green else CocColors.Amber
                    )
                }

                // 8 occupancy pills (6 Builders + Lab + Pet)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    for (i in 0..5) {
                        val s = state.slotsData[i]
                        val pillColor = when {
                            s == null -> CocColors.BgChip
                            s.finishTime <= now -> CocColors.Green
                            else -> CocColors.Amber
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(8.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(pillColor)
                        )
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(if (labActive) CocColors.Cyan else CocColors.BgChip)
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(if (petActive) CocColors.Purple else CocColors.BgChip)
                    )
                }
            }
        }

        // Helper Hut Bento Card (4 strictly isolated helpers)
        Surface(
            color = CocColors.BgCard,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, CocColors.Border),
            modifier = Modifier.clickable { onOpenApprenticeSheet() }
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.Bolt, contentDescription = null, tint = CocColors.Amber, modifier = Modifier.size(18.dp))
                        Text("Helper Hut", style = MaterialTheme.typography.titleSmall, color = CocColors.TextPrimary)
                    }
                    Text("Assign Apprentice ->", color = CocColors.Amber, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    HelperMiniBadge("Apprentice Lv${state.settings.apprenticeHours}", appReadyAt, now, CocColors.Amber, Modifier.weight(1f))
                    HelperMiniBadge("Lab Asst Lv${state.settings.assistantHours}", labReadyAt, now, CocColors.Cyan, Modifier.weight(1f))
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    HelperMiniBadge("Alchemist Lv${state.settings.alchemistLevel}", alcReadyAt, now, CocColors.Purple, Modifier.weight(1f))
                    if (state.settings.prospectorLevel > 0) {
                        HelperMiniBadge("Prospector Lv${state.settings.prospectorLevel}", proReadyAt, now, CocColors.Starry, Modifier.weight(1f))
                    } else {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun HelperMiniBadge(
    label: String,
    readyAt: Long,
    now: Long,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val rem = max(0L, readyAt - now)
    val isReady = rem <= 0L
    Surface(
        color = CocColors.BgCardElevated,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, if (isReady) CocColors.Green.copy(alpha = 0.4f) else CocColors.Border),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)) {
            Text(label, fontSize = 11.sp, color = accent, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                text = if (isReady) "Ready" else "CD: ${FormatUtils.formatShortDuration(rem)}",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = if (isReady) CocColors.Green else CocColors.TextPrimary
            )
        }
    }
}

@Composable
private fun RecommenderCard(
    status: String,
    idleCount: Int,
    startTime: Long,
    recommendations: List<UpgradeRecommendation>,
    discount: Int,
    now: Long,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    onOpenImport: () -> Unit
) {
    Surface(
        color = CocColors.BgCardElevated,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, CocColors.Border)
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onToggleExpand() },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.TrackChanges, contentDescription = null, tint = CocColors.Amber, modifier = Modifier.size(18.dp))
                    Text("Next Upgrade Recommender", style = MaterialTheme.typography.titleSmall, color = CocColors.TextPrimary)
                }
                Icon(
                    if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = "Toggle",
                    tint = CocColors.TextSecondary
                )
            }

            AnimatedVisibility(visible = expanded) {
                when {
                    status == "no_snapshot" -> {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                "Import your Village JSON to unlock personalized TH19 recommendations (Daytime Finish, CWL Safety, Anti-Clash).",
                                style = MaterialTheme.typography.bodySmall,
                                color = CocColors.TextSecondary
                            )
                            OutlinedButton(onClick = onOpenImport, border = BorderStroke(1.dp, CocColors.Amber)) {
                                Text("Import Village JSON", color = CocColors.Amber, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    recommendations.isEmpty() -> {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            StatusPill("TH19 Maxed", CocColors.Green)
                            Text("All eligible defenses, heroes & traps maxed!", fontSize = 12.sp, color = CocColors.TextSecondary)
                        }
                    }
                    else -> {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            val headerPill = if (idleCount > 0) {
                                "$idleCount Builder${if (idleCount > 1) "s" else ""} Idle"
                            } else {
                                "Next frees up ${FormatUtils.formatHumanFinish(startTime, now).text}"
                            }
                            StatusPill(headerPill, if (idleCount > 0) CocColors.Green else CocColors.Amber)

                            recommendations.forEachIndexed { idx, rec ->
                                val finishInfo = FormatUtils.formatHumanFinish(rec.projectedFinish, now)
                                Surface(
                                    color = if (idx == 0) CocColors.Amber.copy(alpha = 0.08f) else CocColors.BgCard,
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, if (idx == 0) CocColors.Amber.copy(alpha = 0.45f) else CocColors.Border)
                                ) {
                                    Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            StatusPill(
                                                text = if (idx == 0) "#1 TOP PICK" else "#${idx + 1}",
                                                color = if (idx == 0) CocColors.AmberBright else CocColors.TextSecondary
                                            )
                                            Text("${rec.durationText} (-$discount% GP)", fontSize = 11.sp, color = CocColors.TextSecondary)
                                        }
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                            UpgradeSprite(name = rec.name, category = if (rec.isHero) "builder" else rec.categoryType, size = 38.dp)
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(rec.name, fontWeight = FontWeight.Bold, color = CocColors.TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                Text(
                                                    "Lv ${rec.currentLvl} -> Lv ${rec.targetLvl} (Max ${rec.cap}) • ${finishInfo.text}",
                                                    fontSize = 12.sp,
                                                    color = CocColors.TextSecondary
                                                )
                                            }
                                        }
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            rec.badges.forEach { badge ->
                                                val c = when (badge.type) {
                                                    "day" -> CocColors.AmberBright
                                                    "night" -> CocColors.NightBlue
                                                    "cwl-safe" -> CocColors.Green
                                                    "cwl-warn", "clash" -> CocColors.Red
                                                    else -> CocColors.Purple
                                                }
                                                StatusPill(badge.label, c)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Slot Card enforcing strict UI invariants:
 * 1. NEVER renders progress bars.
 * 2. Lab Slot #7 shows automatic Assistant badge with NO manual + Assign button.
 * 3. Pet House Slot #9 never shows any helper controls.
 */
@Composable
private fun SlotCard(
    def: SlotDefinition,
    slot: UpgradeSlot?,
    state: AppState,
    gameData: GameData,
    now: Long,
    onClear: () -> Unit
) {
    val remMs = if (slot != null) max(0L, slot.finishTime - now) else 0L
    val isDone = slot != null && remMs <= 0L
    val isActive = slot != null && remMs > 0L
    val isNight = isActive && FormatUtils.isNightFinish(slot!!.finishTime)
    val cwlWarn = remember(slot?.finishTime, slot?.name, def.category) {
        if (isActive) CwlRadar.getCwlWarning(slot!!.finishTime, slot.name, def.category, gameData.heroNamesList)
        else null
    }
    val nightAdvice = remember(slot?.finishTime, slot?.autoHelper, state.settings.apprenticeHours, state.settings.assistantHours, now / 60_000L) {
        if (isNight) FormatUtils.getNightRescueAdvice(slot!!, state.settings, now) else null
    }

    val headerAccent = when (def.category) {
        "lab" -> CocColors.Cyan
        "pet" -> CocColors.Purple
        else -> if (def.style == "type-goblin") CocColors.Goblin else CocColors.TextSecondary
    }
    val borderColor = when {
        isDone -> CocColors.Green.copy(alpha = 0.7f)
        def.id == 7 && isActive -> CocColors.Cyan.copy(alpha = 0.45f)
        def.id == 9 && isActive -> CocColors.Purple.copy(alpha = 0.45f)
        isNight -> CocColors.NightBlue.copy(alpha = 0.55f)
        else -> CocColors.Border
    }

    Surface(
        color = CocColors.BgCard,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, borderColor)
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            // Card Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    val slotIcon = when (def.category) {
                        "lab" -> Icons.Rounded.Science
                        "pet" -> Icons.Rounded.Pets
                        else -> Icons.Rounded.Build
                    }
                    Icon(slotIcon, contentDescription = null, tint = headerAccent, modifier = Modifier.size(15.dp))
                    Text(
                        text = def.name.uppercase(),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = headerAccent,
                        letterSpacing = 0.6.sp
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (isActive && slot!!.autoHelper) {
                        val badgeLabel = when {
                            def.id == 7 -> "ASSISTANT (AUTO)"
                            slot.autoOnce -> "APPRENTICE (ONCE)"
                            else -> "APPRENTICE (AUTO)"
                        }
                        StatusPill(badgeLabel, if (def.id == 7) CocColors.Cyan else CocColors.Amber)
                    }
                    if (cwlWarn?.overlaps == true) {
                        StatusPill("CWL ${cwlWarn.monthStr}", CocColors.Red)
                    }
                    when {
                        isDone -> StatusPill("DONE", CocColors.Green)
                        isNight -> StatusPill("NIGHT", CocColors.NightBlue)
                        isActive -> StatusPill("ACTIVE", CocColors.TextSecondary)
                        else -> StatusPill("IDLE", CocColors.TextMuted)
                    }
                }
            }

            // Card Body (NO progress bar per strict invariant)
            if (slot == null) {
                Text("Available — idle slot", color = CocColors.TextMuted, fontSize = 13.sp)
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    UpgradeSprite(name = slot.name, category = def.category, size = 46.dp)
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = slot.name,
                            style = MaterialTheme.typography.titleMedium,
                            color = CocColors.TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(
                                Icons.Rounded.Timer,
                                contentDescription = null,
                                tint = if (isDone) CocColors.Green else CocColors.Amber,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = FormatUtils.formatCountdown(remMs),
                                fontSize = 17.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (isDone) CocColors.Green else CocColors.TextPrimary
                            )
                        }
                    }
                }

                if (nightAdvice != null) {
                    Surface(
                        color = CocColors.Amber.copy(alpha = 0.10f),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, CocColors.Amber.copy(alpha = 0.30f))
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.Lightbulb, contentDescription = null, tint = CocColors.AmberBright, modifier = Modifier.size(16.dp))
                            Text(nightAdvice, fontSize = 11.5.sp, color = CocColors.AmberBright, lineHeight = 15.sp)
                        }
                    }
                }

                // Footer: Finish Time or Clear Button
                if (isDone) {
                    Button(
                        onClick = onClear,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = CocColors.Red.copy(alpha = 0.85f), contentColor = Color.White),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("Clear Completed Slot", fontWeight = FontWeight.Bold)
                    }
                } else {
                    val humanFinish = FormatUtils.formatHumanFinish(slot.finishTime, now)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            Icon(
                                if (isNight) Icons.Rounded.NightsStay else Icons.Rounded.Flag,
                                contentDescription = null,
                                tint = CocColors.TextMuted,
                                modifier = Modifier.size(13.dp)
                            )
                            Text("Finish:", fontSize = 12.sp, color = CocColors.TextMuted)
                        }
                        Text(
                            text = humanFinish.text,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (humanFinish.isToday) CocColors.AmberBright else CocColors.TextPrimary
                        )
                    }
                }
            }
        }
    }
}

@Preview(
    name = "Upgrades - Pixel 9 Pro",
    showBackground = true,
    backgroundColor = 0xFF090C12,
    device = "spec:width=412dp,height=915dp,dpi=420"
)
@Composable
fun UpgradesScreenPreview() {
    CoCTrackerTheme {
        UpgradesScreen(
            state = PreviewSampleData.sampleState,
            gameData = PreviewSampleData.gameData,
            now = PreviewSampleData.NOW_MS,
            clipboardJson = null,
            onImportClipboard = {},
            onDismissClipboard = {},
            onOpenImportDialog = {},
            onOpenApprenticeSheet = {},
            onClearSlot = {}
        )
    }
}
