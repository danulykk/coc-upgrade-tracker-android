package com.danulykk.coctracker.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.danulykk.coctracker.data.TrackerRepository
import com.danulykk.coctracker.domain.VillageImporter
import com.danulykk.coctracker.widget.TrackerGlanceWidget
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action
        if (action !in ALLOWED_ACTIONS) return

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val appCtx = context.applicationContext
                NotificationScheduler.createNotificationChannels(appCtx)
                val repo = TrackerRepository(appCtx)
                val current = repo.getCurrentState()
                val (changed, updated) = VillageImporter.advanceAllDeferredSlots(current)
                val finalState = if (changed) {
                    repo.saveState(updated)
                    updated
                } else current
                NotificationScheduler.rescheduleAll(appCtx, finalState)
                TrackerGlanceWidget.updateAllWidgets(appCtx)
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        // String literal avoids InlinedApi lint warning on minSdk 29 (introduced in API 31 AlarmManager)
        private const val ACTION_EXACT_ALARM_STATE_CHANGED =
            "android.app.action.SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED"

        private val ALLOWED_ACTIONS = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            ACTION_EXACT_ALARM_STATE_CHANGED
        )
    }
}
