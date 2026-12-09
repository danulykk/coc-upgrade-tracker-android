package com.danulykk.coctracker.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.danulykk.coctracker.MainActivity
import com.danulykk.coctracker.data.TrackerRepository
import com.danulykk.coctracker.domain.AppState
import com.danulykk.coctracker.domain.FormatUtils
import com.danulykk.coctracker.domain.HelperSim
import com.danulykk.coctracker.domain.VillageImporter
import java.util.concurrent.TimeUnit
import kotlin.math.max

class TrackerGlanceWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val repo = TrackerRepository(context.applicationContext)
        val rawState = repo.getCurrentState()
        val now = System.currentTimeMillis()
        val (changed, state) = VillageImporter.advanceAllDeferredSlots(rawState, now)
        if (changed) {
            repo.saveState(state)
        }

        provideContent {
            TrackerWidgetContent(state = state, now = now)
        }
    }

    companion object {
        suspend fun updateAllWidgets(context: Context) {
            try {
                TrackerGlanceWidget().updateAll(context)
            } catch (_: Exception) {
                // Ignore if no widget instances placed yet
            }
        }
    }
}

@Composable
private fun TrackerWidgetContent(state: AppState, now: Long) {
    val bgCard = ColorProvider(Color(0xFF101521))
    val bgRow = ColorProvider(Color(0xFF192133))
    val textPrimary = ColorProvider(Color(0xFFF8FAFC))
    val textMuted = ColorProvider(Color(0xFF94A3B8))
    val accentAmber = ColorProvider(Color(0xFFF59E0B))
    val accentGreen = ColorProvider(Color(0xFF22C55E))
    val accentCyan = ColorProvider(Color(0xFF38BDF8))

    val activeBuilders = (0..5).count { id -> (state.slotsData[id]?.finishTime ?: 0L) > now }
    val apprenticeReady = HelperSim.getHelperReadyAt(state, "builder", now) <= now
    val assistantReady = HelperSim.getHelperReadyAt(state, "lab", now) <= now

    val upcoming = state.slotsData.values
        .sortedWith(compareBy({ it.finishTime > now }, { it.finishTime }))
        .take(4)

    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(bgCard)
            .cornerRadius(20.dp)
            .padding(12.dp)
            .clickable(actionStartActivity<MainActivity>())
    ) {
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "CoC TH19",
                style = TextStyle(color = accentAmber, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            )
            Spacer(modifier = GlanceModifier.width(8.dp))
            Text(
                text = "Builders $activeBuilders/6",
                style = TextStyle(color = textMuted, fontSize = 11.sp)
            )
            Spacer(modifier = GlanceModifier.defaultWeight())
            Text(
                text = if (apprenticeReady) "App: Ready" else "App: CD",
                style = TextStyle(
                    color = if (apprenticeReady) accentGreen else textMuted,
                    fontWeight = FontWeight.Medium,
                    fontSize = 11.sp
                )
            )
            Spacer(modifier = GlanceModifier.width(6.dp))
            Text(
                text = if (assistantReady) "Lab: Ready" else "Lab: CD",
                style = TextStyle(
                    color = if (assistantReady) accentCyan else textMuted,
                    fontWeight = FontWeight.Medium,
                    fontSize = 11.sp
                )
            )
        }

        Spacer(modifier = GlanceModifier.height(8.dp))

        if (upcoming.isEmpty()) {
            Column(
                modifier = GlanceModifier.fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Tap to import Village JSON",
                    style = TextStyle(color = textMuted, fontSize = 12.sp)
                )
            }
        } else {
            upcoming.forEach { slot ->
                val rem = max(0L, slot.finishTime - now)
                val isDone = rem <= 0L
                val timeLabel = if (isDone) "READY!" else FormatUtils.formatShortDuration(rem)
                Row(
                    modifier = GlanceModifier
                        .fillMaxWidth()
                        .padding(vertical = 3.dp, horizontal = 8.dp)
                        .background(bgRow)
                        .cornerRadius(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = slot.name,
                        maxLines = 1,
                        modifier = GlanceModifier.defaultWeight(),
                        style = TextStyle(color = textPrimary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                    )
                    Spacer(modifier = GlanceModifier.width(6.dp))
                    Text(
                        text = timeLabel,
                        style = TextStyle(
                            color = if (isDone) accentGreen else accentAmber,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
                Spacer(modifier = GlanceModifier.height(4.dp))
            }
        }
    }
}

class TrackerGlanceWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = TrackerGlanceWidget()
}

class WidgetUpdateWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {
    override suspend fun doWork(): Result {
        TrackerGlanceWidget.updateAllWidgets(applicationContext)
        return Result.success()
    }

    companion object {
        private const val WORK_NAME = "coc_th19_widget_periodic_refresh"

        fun schedulePeriodic(context: Context) {
            val req = PeriodicWorkRequestBuilder<WidgetUpdateWorker>(15, TimeUnit.MINUTES).build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                req
            )
        }
    }
}
