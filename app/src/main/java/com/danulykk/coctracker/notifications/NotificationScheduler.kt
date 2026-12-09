package com.danulykk.coctracker.notifications

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.danulykk.coctracker.MainActivity
import com.danulykk.coctracker.R
import com.danulykk.coctracker.data.TrackerRepository
import com.danulykk.coctracker.domain.AppState
import com.danulykk.coctracker.domain.HelperSim

object NotificationScheduler {
    const val CHANNEL_UPGRADES = "upgrades_done"
    const val CHANNEL_HELPERS = "helpers_ready"
    const val CHANNEL_ALERTS = "alerts_schedule"

    const val ACTION_UPGRADE_DONE = "com.danulykk.coctracker.ACTION_UPGRADE_DONE"
    const val ACTION_HELPER_READY = "com.danulykk.coctracker.ACTION_HELPER_READY"
    const val ACTION_DEFERRED_HELPER = "com.danulykk.coctracker.ACTION_DEFERRED_HELPER"

    const val EXTRA_TITLE = "extra_title"
    const val EXTRA_BODY = "extra_body"
    const val EXTRA_NOTIF_ID = "extra_notif_id"
    const val EXTRA_CHANNEL = "extra_channel"
    const val EXTRA_PLAYER_TAG = "extra_player_tag"

    private const val REQ_SLOT_BASE = 1000
    private const val REQ_DEFERRED_BASE = 2000
    private const val REQ_HELPER_APPRENTICE = 3001
    private const val REQ_HELPER_ASSISTANT = 3002
    private const val REQ_HELPER_ALCHEMIST = 3003
    private const val REQ_HELPER_PROSPECTOR = 3004

    fun createNotificationChannels(context: Context) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val upgradesChannel = NotificationChannel(
            CHANNEL_UPGRADES,
            "Upgrade Completions",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Alerts when Builders, Laboratory, or Pet House upgrades finish."
            enableVibration(true)
        }

        val helpersChannel = NotificationChannel(
            CHANNEL_HELPERS,
            "Helper Hut Cooldowns",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Individual alerts when Apprentice Builder, Lab Assistant, Alchemist, or Prospector is ready."
            enableVibration(true)
        }

        val alertsChannel = NotificationChannel(
            CHANNEL_ALERTS,
            "Schedule & CWL Alerts",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Night Finish warnings and CWL hero safety reminders."
        }

        nm.createNotificationChannels(listOf(upgradesChannel, helpersChannel, alertsChannel))
    }

    fun canScheduleExactAlarms(context: Context): Boolean {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            am.canScheduleExactAlarms()
        } else {
            true
        }
    }

    fun buildExactAlarmSettingsIntent(context: Context): Intent {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                data = Uri.fromParts("package", context.packageName, null)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        } else {
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
    }

    fun rescheduleAll(context: Context, state: AppState) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val now = System.currentTimeMillis()
        val tag = state.settings.playerTag

        // 1. Cancel all prior slot & deferred alarms (slots 0..9)
        for (slotId in 0..9) {
            cancelAlarm(context, am, REQ_SLOT_BASE + slotId, ACTION_UPGRADE_DONE)
            cancelAlarm(context, am, REQ_DEFERRED_BASE + slotId, ACTION_DEFERRED_HELPER)
        }
        cancelAlarm(context, am, REQ_HELPER_APPRENTICE, ACTION_HELPER_READY)
        cancelAlarm(context, am, REQ_HELPER_ASSISTANT, ACTION_HELPER_READY)
        cancelAlarm(context, am, REQ_HELPER_ALCHEMIST, ACTION_HELPER_READY)
        cancelAlarm(context, am, REQ_HELPER_PROSPECTOR, ACTION_HELPER_READY)

        // 2. Schedule upgrade completion & deferred auto-helper alarms
        for ((slotId, slot) in state.slotsData) {
            if (slot.finishTime > now + 2_000L && state.settings.notifyUpgrades) {
                val categoryEmoji = when (slot.category) {
                    "lab" -> "Laboratory"
                    "pet" -> "Pet House"
                    else -> slot.slotTitle.ifBlank { "Builder ${slotId + 1}" }
                }
                scheduleExact(
                    context = context,
                    am = am,
                    requestCode = REQ_SLOT_BASE + slotId,
                    triggerAtMs = slot.finishTime,
                    action = ACTION_UPGRADE_DONE,
                    title = "${slot.name} Complete!",
                    body = "$categoryEmoji is now free. Tap to open Clash of Clans.",
                    notifId = REQ_SLOT_BASE + slotId,
                    channel = CHANNEL_UPGRADES,
                    playerTag = tag
                )
            }

            // Silent deferred shift alarm when autoInitCooldownMs expires
            if (slot.autoHelper && slot.autoShifts == 0 && slot.autoInitCooldownMs > 0L && slot.autoStartMs > 0L) {
                val cdEnd = slot.autoStartMs + slot.autoInitCooldownMs
                if (cdEnd > now + 2_000L && cdEnd < slot.finishTime) {
                    scheduleExact(
                        context = context,
                        am = am,
                        requestCode = REQ_DEFERRED_BASE + slotId,
                        triggerAtMs = cdEnd + 1_000L,
                        action = ACTION_DEFERRED_HELPER,
                        title = "",
                        body = "",
                        notifId = REQ_DEFERRED_BASE + slotId,
                        channel = CHANNEL_HELPERS,
                        playerTag = tag
                    )
                }
            }
        }

        // 3. Schedule isolated Helper Hut cooldown alerts
        if (state.settings.notifyHelpers) {
            val apprenticeReady = HelperSim.getHelperReadyAt(state, "builder", now)
            if (apprenticeReady > now + 2_000L) {
                scheduleExact(
                    context, am, REQ_HELPER_APPRENTICE, apprenticeReady, ACTION_HELPER_READY,
                    "Apprentice Builder Ready!",
                    "Apprentice Builder (Lv ${state.settings.apprenticeHours}) cooldown finished. Assign to your longest upgrade!",
                    REQ_HELPER_APPRENTICE, CHANNEL_HELPERS, tag
                )
            }

            val assistantReady = HelperSim.getHelperReadyAt(state, "lab", now)
            if (assistantReady > now + 2_000L) {
                scheduleExact(
                    context, am, REQ_HELPER_ASSISTANT, assistantReady, ACTION_HELPER_READY,
                    "Lab Assistant Ready!",
                    "Lab Assistant (Lv ${state.settings.assistantHours}) cooldown finished and ready to boost research.",
                    REQ_HELPER_ASSISTANT, CHANNEL_HELPERS, tag
                )
            }

            val alchemistReady = HelperSim.getHelperReadyAt(state, "alchemist", now)
            if (alchemistReady > now + 2_000L) {
                scheduleExact(
                    context, am, REQ_HELPER_ALCHEMIST, alchemistReady, ACTION_HELPER_READY,
                    "Alchemist Ready!",
                    "Alchemist (Lv ${state.settings.alchemistLevel}) resource conversion is available again.",
                    REQ_HELPER_ALCHEMIST, CHANNEL_HELPERS, tag
                )
            }

            val prospectorReady = HelperSim.getHelperReadyAt(state, "prospector", now)
            if (prospectorReady > now + 2_000L) {
                scheduleExact(
                    context, am, REQ_HELPER_PROSPECTOR, prospectorReady, ACTION_HELPER_READY,
                    "Prospector Ready!",
                    "Prospector (Lv ${state.settings.prospectorLevel}) daily ore conversion is ready!",
                    REQ_HELPER_PROSPECTOR, CHANNEL_HELPERS, tag
                )
            }
        }
    }

    private fun scheduleExact(
        context: Context,
        am: AlarmManager,
        requestCode: Int,
        triggerAtMs: Long,
        action: String,
        title: String,
        body: String,
        notifId: Int,
        channel: String,
        playerTag: String
    ) {
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            this.action = action
            putExtra(EXTRA_TITLE, title)
            putExtra(EXTRA_BODY, body)
            putExtra(EXTRA_NOTIF_ID, notifId)
            putExtra(EXTRA_CHANNEL, channel)
            putExtra(EXTRA_PLAYER_TAG, playerTag)
        }
        val pi = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        try {
            if (canScheduleExactAlarms(context)) {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMs, pi)
            } else {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMs, pi)
            }
        } catch (_: SecurityException) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMs, pi)
        }
    }

    private fun cancelAlarm(context: Context, am: AlarmManager, requestCode: Int, action: String) {
        val intent = Intent(context, AlarmReceiver::class.java).apply { this.action = action }
        val pi = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (pi != null) {
            am.cancel(pi)
            pi.cancel()
        }
    }

    fun showNotificationNow(
        context: Context,
        notifId: Int,
        channel: String,
        title: String,
        body: String,
        playerTag: String = ""
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPi = PendingIntent.getActivity(
            context,
            notifId,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(context, channel)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(
                if (channel == CHANNEL_UPGRADES) NotificationCompat.PRIORITY_HIGH
                else NotificationCompat.PRIORITY_DEFAULT
            )
            .setAutoCancel(true)
            .setContentIntent(contentPi)

        // Direct action button to launch Clash of Clans from the notification shade
        TrackerRepository.buildLaunchClashIntent(context, playerTag)?.let { cocIntent ->
            val cocPi = PendingIntent.getActivity(
                context,
                notifId + 50_000,
                cocIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.addAction(0, "Open Clash of Clans", cocPi)
        }

        NotificationManagerCompat.from(context).notify(notifId, builder.build())
    }
}
