package com.danulykk.coctracker.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.danulykk.coctracker.domain.AppState
import com.danulykk.coctracker.domain.FormatUtils
import com.danulykk.coctracker.domain.GameData
import com.danulykk.coctracker.domain.TimelineAnalyzer
import com.danulykk.coctracker.ui.PreviewSampleData
import com.danulykk.coctracker.ui.components.StatusPill
import com.danulykk.coctracker.ui.components.UpgradeSprite
import com.danulykk.coctracker.ui.theme.CoCTrackerTheme
import com.danulykk.coctracker.ui.theme.CocColors

@Composable
fun TimelineScreen(
    state: AppState,
    gameData: GameData,
    now: Long,
    onStaggerSlot: (Int) -> Unit
) {
    val analysis = remember(state.slotsData, state.settings.apprenticeHours, now / 30_000L) {
        TimelineAnalyzer.analyze(state.slotsData, gameData.slotDefinitions, state.settings, now)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 92.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "timeline_header") {
            Surface(
                color = CocColors.BgCardElevated,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, CocColors.Border)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.CalendarMonth, contentDescription = null, tint = CocColors.Amber)
                        Column {
                            Text("Builder Schedule", style = MaterialTheme.typography.titleMedium, color = CocColors.TextPrimary)
                            Text("${analysis.totalDurationMs / 86_400_000L}-day horizon • ${analysis.activeCount} active", fontSize = 12.sp, color = CocColors.TextSecondary)
                        }
                    }
                    when {
                        analysis.clashes.isNotEmpty() -> StatusPill("${analysis.clashes.size} Clash${if (analysis.clashes.size > 1) "es" else ""}", CocColors.Amber)
                        analysis.idleCount > 0 -> StatusPill("${analysis.idleCount} Idle", CocColors.NightBlue)
                        else -> StatusPill("Balanced", CocColors.Green)
                    }
                }
            }
        }

        // Resource Clash (<2h) Alert Banner
        analysis.advice?.let { advice ->
            item(key = "clash_banner") {
                Surface(
                    color = CocColors.Amber.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, CocColors.Amber.copy(alpha = 0.5f))
                ) {
                    Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Rounded.Warning, contentDescription = null, tint = CocColors.Amber, modifier = Modifier.size(18.dp))
                                Text("Resource Clash: 40M+ Loot Spike", color = CocColors.AmberBright, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            }
                            StatusPill("${advice.primaryClash.diffHoursText}h apart", CocColors.Amber)
                        }
                        Text(advice.text, fontSize = 12.sp, color = CocColors.TextPrimary, lineHeight = 17.sp)
                        Text(
                            "Suggestion: Assign Apprentice (-${advice.apprenticeHours}h) to ${advice.targetName} for ~${advice.staggerGapHours}h gap.",
                            fontSize = 12.sp,
                            color = CocColors.TextSecondary
                        )
                        Button(
                            onClick = { onStaggerSlot(advice.targetSlotId) },
                            colors = ButtonDefaults.buttonColors(containerColor = CocColors.Amber, contentColor = CocColors.BgRoot),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Rounded.Bolt, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Stagger with Apprentice", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // Builder Gantt Rows
        itemsIndexed(analysis.builders, key = { _, row -> row.id }) { idx, row ->
            val timeStr = if (row.isIdle) "Idle" else FormatUtils.formatShortDuration(row.remainingMs)
            val finishText = if (row.isIdle) "Ready for upgrade" else FormatUtils.formatHumanFinish(row.finishTime, now).text
            val barBrush = if (row.hasClash) {
                Brush.horizontalGradient(listOf(CocColors.Red, CocColors.Amber))
            } else {
                Brush.horizontalGradient(listOf(Color(0xFF2563EB), CocColors.Cyan))
            }

            Surface(
                color = if (row.hasClash) CocColors.Red.copy(alpha = 0.08f) else CocColors.BgCard,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, if (row.hasClash) CocColors.Amber.copy(alpha = 0.45f) else CocColors.Border)
            ) {
                Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("#${idx + 1}", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = CocColors.TextMuted)
                        UpgradeSprite(name = row.upgradeName, category = "builder", size = 34.dp)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = row.upgradeName,
                                fontWeight = FontWeight.SemiBold,
                                color = CocColors.TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                fontSize = 14.sp
                            )
                            Text(finishText, fontSize = 11.sp, color = CocColors.TextSecondary)
                        }
                        Text(
                            text = timeStr,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = if (row.isIdle) CocColors.TextMuted else if (row.hasClash) CocColors.AmberBright else CocColors.Cyan
                        )
                    }

                    // Gantt Bar Track
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(14.dp)
                            .clip(RoundedCornerShape(7.dp))
                            .background(Color(0x66000000))
                    ) {
                        if (!row.isIdle) {
                            val fraction = (row.percent / 100f).coerceIn(0.03f, 1f)
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(fraction)
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(7.dp))
                                    .background(barBrush)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Preview(
    name = "Timeline - Pixel 9 Pro",
    showBackground = true,
    backgroundColor = 0xFF090C12,
    device = "spec:width=412dp,height=915dp,dpi=420"
)
@Composable
fun TimelineScreenPreview() {
    CoCTrackerTheme {
        TimelineScreen(
            state = PreviewSampleData.sampleState,
            gameData = PreviewSampleData.gameData,
            now = PreviewSampleData.NOW_MS,
            onStaggerSlot = {}
        )
    }
}
