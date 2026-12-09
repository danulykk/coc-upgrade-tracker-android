package com.danulykk.coctracker.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Diamond
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.danulykk.coctracker.domain.AppState
import com.danulykk.coctracker.domain.GameData
import com.danulykk.coctracker.domain.OreEngine
import com.danulykk.coctracker.domain.OrePlan
import com.danulykk.coctracker.domain.OreSettings
import com.danulykk.coctracker.domain.OreTotals
import com.danulykk.coctracker.ui.PreviewSampleData
import com.danulykk.coctracker.ui.components.StatusPill
import com.danulykk.coctracker.ui.components.UpgradeSprite
import com.danulykk.coctracker.ui.theme.CoCTrackerTheme
import com.danulykk.coctracker.ui.theme.CocColors
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.roundToInt

private data class OwnedEquipDisplay(
    val id: Int,
    val name: String,
    val hero: String,
    val epic: Boolean,
    val level: Int,
    val maxLevel: Int,
    val shiny: Int,
    val glowy: Int,
    val starry: Int,
    val isPriority: Boolean
)

@Composable
fun OresScreen(
    state: AppState,
    gameData: GameData,
    now: Long,
    onTogglePriorityOnly: () -> Unit,
    onTogglePriorityEquip: (Int) -> Unit,
    onUpdateOreSettings: ((OreSettings) -> OreSettings) -> Unit,
    onOpenImportDialog: () -> Unit
) {
    val snapshot = state.villageSnapshot
    if (snapshot == null) {
        Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            Surface(
                color = CocColors.BgCard,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, CocColors.Border)
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(Icons.Rounded.Diamond, contentDescription = null, tint = CocColors.Starry, modifier = Modifier.size(36.dp))
                    Text("No Hero Equipment Data", style = MaterialTheme.typography.titleMedium, color = CocColors.TextPrimary)
                    Text(
                        "Import your Clash of Clans Village JSON to calculate exact Shiny, Glowy & Starry Ore completion dates.",
                        style = MaterialTheme.typography.bodySmall,
                        color = CocColors.TextSecondary
                    )
                    Button(
                        onClick = onOpenImportDialog,
                        colors = ButtonDefaults.buttonColors(containerColor = CocColors.Amber, contentColor = CocColors.BgRoot)
                    ) {
                        Text("Import Village JSON", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        return
    }

    var selectedHero by rememberSaveable { mutableStateOf("All") }
    var variablesExpanded by rememberSaveable { mutableStateOf(false) }
    var missingExpanded by rememberSaveable { mutableStateOf(false) }

    val prioritySet = remember(state.settings.priorityEquipIds) { state.settings.priorityEquipIds.toSet() }
    val priorityOnly = state.settings.priorityOnlyOres

    val ownedList = remember(snapshot.equipment, gameData.equipmentCatalog, gameData.oreCostTable, prioritySet) {
        val heroOrder = mapOf("King" to 1, "Queen" to 2, "Warden" to 3, "RC" to 4, "Prince" to 5, "Duke" to 6)
        snapshot.equipment.map { item ->
            val meta = OreEngine.resolveEquipmentMeta(item.data, gameData.equipmentCatalog)
            val maxLv = if (meta.epic) gameData.oreCostTable.epic.maxLevel else gameData.oreCostTable.common.maxLevel
            val costs = OreEngine.calculateEquipmentUpgradeCosts(item.lvl, maxLv, meta.epic, gameData.oreCostTable)
            OwnedEquipDisplay(
                id = item.data,
                name = meta.name,
                hero = meta.hero,
                epic = meta.epic,
                level = item.lvl,
                maxLevel = maxLv,
                shiny = costs.shiny,
                glowy = costs.glowy,
                starry = costs.starry,
                isPriority = item.data in prioritySet
            )
        }.sortedWith(
            compareBy<OwnedEquipDisplay>(
                { !it.isPriority },
                { it.level >= it.maxLevel },
                { heroOrder[it.hero] ?: 99 },
                { !it.epic },
                { it.name }
            )
        )
    }

    val missingList = remember(snapshot.equipment, gameData.equipmentCatalog) {
        OreEngine.getMissingEquipment(snapshot.equipment, gameData.equipmentCatalog)
    }

    val scopedForPlan = remember(ownedList, priorityOnly) {
        if (priorityOnly && ownedList.any { it.isPriority }) {
            ownedList.filter { it.isPriority }
        } else {
            ownedList
        }
    }

    val totals = remember(scopedForPlan) {
        OreTotals(
            shiny = scopedForPlan.sumOf { it.shiny },
            glowy = scopedForPlan.sumOf { it.glowy },
            starry = scopedForPlan.sumOf { it.starry }
        )
    }

    val plan = remember(totals, state.settings.oreSettings, now / 60_000L, gameData.economicAssumptions) {
        OreEngine.calculateOrePlan(totals, state.settings.oreSettings, now, gameData.economicAssumptions)
    }

    val visibleOwned = remember(ownedList, selectedHero, priorityOnly) {
        ownedList.filter { item ->
            val heroOk = selectedHero == "All" || item.hero == selectedHero
            val prioOk = !priorityOnly || item.isPriority
            heroOk && prioOk
        }
    }

    val heroes = listOf("All", "King", "Queen", "Warden", "RC", "Prince", "Duke")

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 92.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "ore_hero_banner") {
            OreBottleneckHeroBanner(
                plan = plan,
                priorityOnly = priorityOnly,
                priorityCount = prioritySet.size,
                onTogglePriorityOnly = onTogglePriorityOnly
            )
        }

        item(key = "ore_boxes_row") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OreMetricCard(
                    title = "Shiny",
                    needed = plan.netShiny,
                    daily = plan.dailyShiny,
                    days = plan.daysShiny,
                    color = CocColors.Shiny,
                    isBottleneck = plan.bottleneck == "shiny",
                    modifier = Modifier.weight(1f)
                )
                OreMetricCard(
                    title = "Glowy",
                    needed = plan.netGlowy,
                    daily = plan.dailyGlowy,
                    days = plan.daysGlowy,
                    color = CocColors.Glowy,
                    isBottleneck = plan.bottleneck == "glowy",
                    modifier = Modifier.weight(1f)
                )
                OreMetricCard(
                    title = "Starry",
                    needed = plan.netStarry,
                    daily = plan.dailyStarry,
                    days = plan.daysStarry,
                    color = CocColors.Starry,
                    isBottleneck = plan.bottleneck == "starry",
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item(key = "ore_variables_card") {
            OreVariablesCard(
                oreSettings = state.settings.oreSettings,
                plan = plan,
                expanded = variablesExpanded,
                onToggleExpanded = { variablesExpanded = !variablesExpanded },
                onUpdate = onUpdateOreSettings
            )
        }

        item(key = "hero_filter_chips") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                heroes.forEach { hero ->
                    FilterChip(
                        selected = selectedHero == hero,
                        onClick = { selectedHero = hero },
                        label = { Text(hero, fontSize = 12.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = CocColors.Amber.copy(alpha = 0.22f),
                            selectedLabelColor = CocColors.AmberBright
                        )
                    )
                }
            }
        }

        item(key = "owned_header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Hero Equipment (${visibleOwned.size})",
                    style = MaterialTheme.typography.titleMedium,
                    color = CocColors.TextPrimary
                )
                Text(
                    text = "Tap star to prioritize",
                    fontSize = 11.sp,
                    color = CocColors.TextMuted
                )
            }
        }

        items(visibleOwned, key = { "eq_${it.id}" }) { item ->
            EquipmentRowCard(
                item = item,
                onTogglePriority = { onTogglePriorityEquip(item.id) }
            )
        }

        if (missingList.isNotEmpty()) {
            item(key = "missing_section") {
                Surface(
                    color = CocColors.BgCard,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, CocColors.Border)
                ) {
                    Column {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { missingExpanded = !missingExpanded }
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "Unobtained Equipment (${missingList.size})",
                                fontWeight = FontWeight.Bold,
                                color = CocColors.TextSecondary
                            )
                            Icon(
                                if (missingExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                contentDescription = null,
                                tint = CocColors.TextSecondary
                            )
                        }
                        AnimatedVisibility(visible = missingExpanded) {
                            Column(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                missingList.forEach { m ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        UpgradeSprite(name = m.name, category = "builder", size = 32.dp)
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(m.name, fontSize = 13.sp, color = CocColors.TextPrimary, fontWeight = FontWeight.Medium)
                                            Text(m.hero, fontSize = 11.sp, color = CocColors.TextMuted)
                                        }
                                        StatusPill(
                                            text = if (m.epic) "Epic" else "Common",
                                            color = if (m.epic) CocColors.Purple else CocColors.TextSecondary
                                        )
                                    }
                                }
                                Spacer(Modifier.height(4.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OreBottleneckHeroBanner(
    plan: OrePlan,
    priorityOnly: Boolean,
    priorityCount: Int,
    onTogglePriorityOnly: () -> Unit
) {
    val accent = when (plan.bottleneck) {
        "shiny" -> CocColors.Shiny
        "glowy" -> CocColors.Glowy
        "starry" -> CocColors.Starry
        else -> CocColors.Green
    }
    Surface(
        color = CocColors.BgCardElevated,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.5f))
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
                    Text(plan.bottleneckLabel, style = MaterialTheme.typography.titleMedium, color = accent)
                }
                StatusPill(
                    text = if (plan.maxDays == 0) "MAXED" else "${plan.maxDays}d left",
                    color = accent
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Projected Completion", fontSize = 11.sp, color = CocColors.TextMuted)
                    Text(
                        plan.finishDateFormatted,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = CocColors.TextPrimary
                    )
                }
                FilterChip(
                    selected = priorityOnly,
                    onClick = onTogglePriorityOnly,
                    label = {
                        Text(
                            if (priorityCount > 0) "Priority ($priorityCount)" else "Priority Only",
                            fontSize = 11.sp
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = CocColors.Starry.copy(alpha = 0.22f),
                        selectedLabelColor = CocColors.Starry
                    )
                )
            }

            if (!plan.tip.isNullOrBlank()) {
                Surface(
                    color = accent.copy(alpha = 0.1f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.28f))
                ) {
                    Text(
                        text = plan.tip,
                        fontSize = 11.sp,
                        color = CocColors.TextPrimary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun OreMetricCard(
    title: String,
    needed: Int,
    daily: Double,
    days: Int,
    color: Color,
    isBottleneck: Boolean,
    modifier: Modifier = Modifier
) {
    val nf = remember { NumberFormat.getIntegerInstance(Locale.US) }
    Surface(
        color = if (isBottleneck) color.copy(alpha = 0.12f) else CocColors.BgCard,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(if (isBottleneck) 1.5.dp else 1.dp, if (isBottleneck) color else CocColors.Border),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(11.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title.uppercase(), fontSize = 10.sp, fontWeight = FontWeight.Bold, color = color)
            Text(
                text = nf.format(needed),
                fontSize = 15.sp,
                fontWeight = FontWeight.ExtraBold,
                color = CocColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "+${if (daily >= 10) daily.roundToInt().toString() else String.format(Locale.US, "%.1f", daily)}/d",
                fontSize = 11.sp,
                color = CocColors.TextSecondary
            )
            Text(
                text = if (days == 0) "Done" else "${days}d",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = if (isBottleneck) color else CocColors.TextPrimary
            )
        }
    }
}

@Composable
private fun OreVariablesCard(
    oreSettings: OreSettings,
    plan: OrePlan,
    expanded: Boolean,
    onToggleExpanded: () -> Unit,
    onUpdate: ((OreSettings) -> OreSettings) -> Unit
) {
    Surface(
        color = CocColors.BgCard,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, CocColors.Border)
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggleExpanded)
                    .padding(14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.Tune, contentDescription = null, tint = CocColors.Cyan, modifier = Modifier.size(18.dp))
                    Column {
                        Text("Ore Income & Stash Variables", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = CocColors.TextPrimary)
                        Text(
                            "${plan.leagueName} • Win ${oreSettings.warWinRate}%",
                            fontSize = 11.sp,
                            color = CocColors.TextSecondary
                        )
                    }
                }
                Icon(
                    if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = null,
                    tint = CocColors.TextSecondary
                )
            }

            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier.padding(horizontal = 14.dp).padding(bottom = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    HorizontalDivider(color = CocColors.Border)

                    // Quick Preset: Top TH19 Clan (10% Win / 90% Draw)
                    OutlinedButton(
                        onClick = {
                            onUpdate {
                                it.copy(
                                    trophyLeague = "legend",
                                    warFrequency = "always",
                                    warWinRate = 10,
                                    warDrawRate = 90,
                                    cwlActive = true,
                                    includeEvents = true
                                )
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        border = BorderStroke(1.dp, CocColors.Amber.copy(alpha = 0.55f))
                    ) {
                        Text("Apply Top TH19 Clan Preset (10% Win / 90% Draw)", fontSize = 12.sp, color = CocColors.AmberBright)
                    }

                    // War Frequency Chips
                    Text("Clan War Frequency", fontSize = 12.sp, color = CocColors.TextSecondary, fontWeight = FontWeight.SemiBold)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("always" to "Always", "twice" to "2x/wk", "once" to "1x/wk", "none" to "None").forEach { (k, label) ->
                            FilterChip(
                                selected = oreSettings.warFrequency == k,
                                onClick = { onUpdate { it.copy(warFrequency = k) } },
                                label = { Text(label, fontSize = 11.sp) }
                            )
                        }
                    }

                    // Win Rate Slider
                    Column {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("War Win Rate", fontSize = 12.sp, color = CocColors.TextSecondary)
                            Text(
                                "${oreSettings.warWinRate}% (Draw ${ (plan.drawRate * 100).roundToInt() }% / Loss ${ (plan.lossRate * 100).roundToInt() }%)",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = CocColors.Amber
                            )
                        }
                        Slider(
                            value = oreSettings.warWinRate.toFloat(),
                            onValueChange = { v ->
                                val pct = (v / 5f).roundToInt() * 5
                                onUpdate { it.copy(warWinRate = pct.coerceIn(0, 100), warDrawRate = null) }
                            },
                            valueRange = 0f..100f,
                            colors = SliderDefaults.colors(thumbColor = CocColors.Amber, activeTrackColor = CocColors.Amber)
                        )
                    }

                    // CWL & Monthly Events toggles
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Play CWL (7 days/mo)", fontSize = 13.sp, color = CocColors.TextPrimary)
                        Switch(
                            checked = oreSettings.cwlActive,
                            onCheckedChange = { checked -> onUpdate { it.copy(cwlActive = checked) } },
                            colors = SwitchDefaults.colors(checkedTrackColor = CocColors.Amber)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Include Monthly Events", fontSize = 13.sp, color = CocColors.TextPrimary)
                        Switch(
                            checked = oreSettings.includeEvents,
                            onCheckedChange = { checked -> onUpdate { it.copy(includeEvents = checked) } },
                            colors = SwitchDefaults.colors(checkedTrackColor = CocColors.Amber)
                        )
                    }

                    // Weekly Raid Medal Packs
                    Text("Weekly Raid Medal Ore Packs (0-2)", fontSize = 12.sp, color = CocColors.TextSecondary, fontWeight = FontWeight.SemiBold)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PackStepper("Shiny", oreSettings.raidShinyPacks, CocColors.Shiny, Modifier.weight(1f)) { n ->
                            onUpdate { it.copy(raidShinyPacks = n) }
                        }
                        PackStepper("Glowy", oreSettings.raidGlowyPacks, CocColors.Glowy, Modifier.weight(1f)) { n ->
                            onUpdate { it.copy(raidGlowyPacks = n) }
                        }
                        PackStepper("Starry", oreSettings.raidStarryPacks, CocColors.Starry, Modifier.weight(1f)) { n ->
                            onUpdate { it.copy(raidStarryPacks = n) }
                        }
                    }

                    // Current Ore Stash (Wallet)
                    Text("Current Ore Stash (Deducted from Total)", fontSize = 12.sp, color = CocColors.TextSecondary, fontWeight = FontWeight.SemiBold)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StashNumberField("Shiny", oreSettings.walletShiny, Modifier.weight(1f)) { v ->
                            onUpdate { it.copy(walletShiny = v) }
                        }
                        StashNumberField("Glowy", oreSettings.walletGlowy, Modifier.weight(1f)) { v ->
                            onUpdate { it.copy(walletGlowy = v) }
                        }
                        StashNumberField("Starry", oreSettings.walletStarry, Modifier.weight(1f)) { v ->
                            onUpdate { it.copy(walletStarry = v) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PackStepper(
    label: String,
    count: Int,
    color: Color,
    modifier: Modifier = Modifier,
    onChange: (Int) -> Unit
) {
    Surface(
        color = CocColors.BgCardElevated,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, CocColors.Border),
        modifier = modifier.clickable { onChange((count + 1) % 3) }
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(label, fontSize = 11.sp, color = color, fontWeight = FontWeight.Bold)
            Text("${count}x / wk", fontSize = 12.sp, color = CocColors.TextPrimary, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun StashNumberField(
    label: String,
    value: Int,
    modifier: Modifier = Modifier,
    onValueChange: (Int) -> Unit
) {
    OutlinedTextField(
        value = if (value == 0) "" else value.toString(),
        onValueChange = { raw ->
            val digits = raw.filter { it.isDigit() }.take(6)
            onValueChange(digits.toIntOrNull() ?: 0)
        },
        label = { Text(label, fontSize = 11.sp) },
        placeholder = { Text("0", fontSize = 12.sp) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = modifier
    )
}

@Composable
private fun EquipmentRowCard(
    item: OwnedEquipDisplay,
    onTogglePriority: () -> Unit
) {
    val isMaxed = item.level >= item.maxLevel
    val nf = remember { NumberFormat.getIntegerInstance(Locale.US) }

    Surface(
        color = if (item.isPriority) CocColors.Starry.copy(alpha = 0.06f) else CocColors.BgCard,
        shape = RoundedCornerShape(13.dp),
        border = BorderStroke(
            1.dp,
            when {
                item.isPriority -> CocColors.Starry.copy(alpha = 0.55f)
                isMaxed -> CocColors.Green.copy(alpha = 0.35f)
                else -> CocColors.Border
            }
        )
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            UpgradeSprite(name = item.name, category = "builder", size = 40.dp)
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = item.name,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = CocColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (item.epic) {
                        StatusPill("EPIC", CocColors.Purple)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "${item.hero} • Lv ${item.level}/${item.maxLevel}",
                        fontSize = 11.sp,
                        color = if (isMaxed) CocColors.Green else CocColors.TextSecondary,
                        fontWeight = if (isMaxed) FontWeight.Bold else FontWeight.Normal
                    )
                    if (!isMaxed) {
                        Text(
                            buildString {
                                append("S:${nf.format(item.shiny)}")
                                if (item.glowy > 0) append(" G:${nf.format(item.glowy)}")
                                if (item.starry > 0) append(" St:${nf.format(item.starry)}")
                            },
                            fontSize = 11.sp,
                            color = CocColors.TextMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            IconButton(onClick = onTogglePriority, modifier = Modifier.size(36.dp)) {
                Icon(
                    imageVector = if (item.isPriority) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                    contentDescription = "Toggle priority",
                    tint = if (item.isPriority) CocColors.Starry else CocColors.TextMuted
                )
            }
        }
    }
}

@Preview(
    name = "Ores - Pixel 9 Pro",
    showBackground = true,
    backgroundColor = 0xFF090C12,
    device = "spec:width=412dp,height=915dp,dpi=420"
)
@Composable
fun OresScreenPreview() {
    CoCTrackerTheme {
        OresScreen(
            state = PreviewSampleData.sampleState,
            gameData = PreviewSampleData.gameData,
            now = PreviewSampleData.NOW_MS,
            onTogglePriorityOnly = {},
            onTogglePriorityEquip = {},
            onUpdateOreSettings = {},
            onOpenImportDialog = {}
        )
    }
}
