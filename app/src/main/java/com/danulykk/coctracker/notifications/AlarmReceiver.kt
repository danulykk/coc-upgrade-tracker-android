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

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        val pendingResult = goAsync()

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val repo = TrackerRepository(context.applicationContext)
                when (action) {
                    NotificationScheduler.ACTION_DEFERRED_HELPER -> {
                        val current = repo.getCurrentState()
                        val (changed, updated) = VillageImporter.advanceAllDeferredSlots(current)
                        if (changed) {
                            repo.saveState(updated)
                            NotificationScheduler.rescheduleAll(context.applicationContext, updated)
                        }
                        TrackerGlanceWidget.updateAllWidgets(context.applicationContext)
                    }
                    NotificationScheduler.ACTION_UPGRADE_DONE,
                    NotificationScheduler.ACTION_HELPER_READY -> {
                        val title = intent.getStringExtra(NotificationScheduler.EXTRA_TITLE) ?: "CoC TH19 Tracker"
                        val body = intent.getStringExtra(NotificationScheduler.EXTRA_BODY) ?: "Timer complete!"
                        val notifId = intent.getIntExtra(NotificationScheduler.EXTRA_NOTIF_ID, 9999)
                        val channel = intent.getStringExtra(NotificationScheduler.EXTRA_CHANNEL)
                            ?: NotificationScheduler.CHANNEL_UPGRADES
                        val tag = intent.getStringExtra(NotificationScheduler.EXTRA_PLAYER_TAG) ?: ""

                        NotificationScheduler.showNotificationNow(
                            context = context.applicationContext,
                            notifId = notifId,
                            channel = channel,
                            title = title,
                            body = body,
                            playerTag = tag
                        )
                        TrackerGlanceWidget.updateAllWidgets(context.applicationContext)
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
