package com.danulykk.coctracker.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.danulykk.coctracker.domain.AppState
import com.danulykk.coctracker.domain.CategoryCompletion
import com.danulykk.coctracker.domain.GameData
import com.danulykk.coctracker.domain.VillageAnalytics
import com.danulykk.coctracker.ui.PreviewSampleData
import com.danulykk.coctracker.ui.components.StatusPill
import com.danulykk.coctracker.ui.theme.CoCTrackerTheme
import com.danulykk.coctracker.ui.theme.CocColors

@Composable
fun VillageScreen(
    state: AppState,
    gameData: GameData,
    now: Long,
    onOpenImportDialog: () -> Unit
) {
    val summary = remember(state.villageSnapshot, state.slotsData, state.settings, now / 60_000L) {
        VillageAnalytics.computeFullAnalytics(state, gameData, now)
    }
    val expandedMap = remember { mutableStateMapOf<String, Boolean>() }

    if (summary == null) {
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
                    Text("No Village Snapshot Yet", style = MaterialTheme.typography.titleMedium, color = CocColors.TextPrimary)
                    Text(
                        "Export your Village JSON in Clash of Clans to unlock full TH19 completion stats, remaining builder days, and equipment analytics.",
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

    val overall = summary.overall

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 92.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // TH19 Overall Progress Header Card
        item(key = "th19_overall") {
            Surface(
                color = CocColors.BgCardElevated,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, CocColors.Amber.copy(alpha = 0.4f))
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // Circular Completion Gauge
                    Box(modifier = Modifier.size(84.dp), contentAlignment = Alignment.Center) {
                        Canvas(modifier = Modifier.size(84.dp)) {
                            val stroke = Stroke(width = 9.dp.toPx(), cap = StrokeCap.Round)
                            drawArc(
                                color = CocColors.BgChip,
                                startAngle = 0f,
                                sweepAngle = 360f,
                                useCenter = false,
                                style = stroke
                            )
                            drawArc(
                                color = CocColors.Amber,
                                startAngle = -90f,
                                sweepAngle = 3.6f * overall.pctNoWallsFloat,
                                useCenter = false,
                                style = stroke
                            )
                        }
                        Text("${overall.pctNoWalls}%", fontWeight = FontWeight.ExtraBold, fontSize = 16.sp, color = CocColors.TextPrimary)
                    }

                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            StatusPill("TH19 Village", CocColors.AmberBright)
                            Text("${overall.levelsLeftNoWalls} lvls left", fontSize = 12.sp, color = CocColors.TextSecondary)
                        }
                        Text(
                            "Est. Builder Time: ~${overall.effectiveBuilderDays} Days",
                            style = MaterialTheme.typography.titleSmall,
                            color = CocColors.TextPrimary
                        )
                        Text(
                            "~${overall.rawBuilderDays}d without Apprentice • ${state.settings.discount}% GP",
                            fontSize = 11.5.sp,
                            color = CocColors.TextSecondary
                        )
                        Text(
                            "Core: ${overall.curNoWalls}/${overall.maxNoWalls} • With Walls: ${overall.pctWithWalls}%",
                            fontSize = 11.sp,
                            color = CocColors.TextMuted
                        )
                    }
                }
            }
        }

        // Expandable Category Cards
        items(summary.categories, key = { it.id }) { cat ->
            CategoryCompletionCard(
                category = cat,
                isExpanded = expandedMap[cat.id] == true,
                onToggle = { expandedMap[cat.id] = !(expandedMap[cat.id] == true) }
            )
        }
    }
}

@Composable
private fun CategoryCompletionCard(
    category: CategoryCompletion,
    isExpanded: Boolean,
    onToggle: () -> Unit
) {
    Surface(
        color = CocColors.BgCard,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, CocColors.Border),
        modifier = Modifier.clickable { onToggle() }
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(
                        if (isExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = null,
                        tint = CocColors.TextSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(category.title, fontWeight = FontWeight.Bold, color = CocColors.TextPrimary, fontSize = 14.sp)
                }
                Text(
                    String.format(java.util.Locale.US, "%.1f%%", category.pct),
                    fontWeight = FontWeight.ExtraBold,
                    color = if (category.pct >= 100f) CocColors.Green else CocColors.Amber,
                    fontSize = 14.sp
                )
            }

            LinearProgressIndicator(
                progress = { (category.pct / 100f).coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(4.dp)),
                color = if (category.pct >= 100f) CocColors.Green else CocColors.Amber,
                trackColor = CocColors.BgChip
            )

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Levels: ${category.cur} / ${category.max}", fontSize = 12.sp, color = CocColors.TextSecondary)
                Text(category.subtitle, fontSize = 12.sp, color = CocColors.TextMuted)
            }

            AnimatedVisibility(visible = isExpanded) {
                Column(modifier = Modifier.padding(top = 6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    HorizontalDivider(color = CocColors.Border)
                    if (category.items.isEmpty()) {
                        Text("All maxed for TH19!", fontSize = 12.sp, color = CocColors.Green, fontWeight = FontWeight.SemiBold)
                    } else {
                        category.items.forEach { item ->
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(item.name, fontSize = 13.sp, color = CocColors.TextPrimary)
                                    if (item.upgradingCount > 0) {
                                        val prefix = if (item.upgradingCount > 1) "${item.upgradingCount}x " else ""
                                        StatusPill("${prefix}Upgrading", CocColors.Cyan)
                                    }
                                }
                                val cntPrefix = if (item.cnt > 1) "${item.cnt}x " else ""
                                Text(
                                    "${cntPrefix}Lv ${item.lvl}/${item.cap} (+${item.diff})",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = CocColors.AmberBright
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Preview(
    name = "Village - Pixel 9 Pro",
    showBackground = true,
    backgroundColor = 0xFF090C12,
    device = "spec:width=412dp,height=915dp,dpi=420"
)
@Composable
fun VillageScreenPreview() {
    CoCTrackerTheme {
        VillageScreen(
            state = PreviewSampleData.sampleState,
            gameData = PreviewSampleData.gameData,
            now = PreviewSampleData.NOW_MS,
            onOpenImportDialog = {}
        )
    }
}
