package com.danulykk.coctracker.domain

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.max

data class HumanFinish(
    val text: String,
    val isToday: Boolean,
    val isTomorrow: Boolean
)

object FormatUtils {
    private val timeFmt = DateTimeFormatter.ofPattern("HH:mm", Locale.US)
    private val distantFmt = DateTimeFormatter.ofPattern("EEE, MMM d, HH:mm", Locale.US)

    fun isNightFinish(finishTimeMs: Long, zoneId: ZoneId = ZoneId.systemDefault()): Boolean {
        val zdt = Instant.ofEpochMilli(finishTimeMs).atZone(zoneId)
        val hour = zdt.hour
        return hour in 0..7
    }

    fun formatHumanFinish(
        finishTimeMs: Long,
        nowMs: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): HumanFinish {
        val target = Instant.ofEpochMilli(finishTimeMs).atZone(zoneId)
        val today = Instant.ofEpochMilli(nowMs).atZone(zoneId).toLocalDate()
        val targetDate = target.toLocalDate()

        return when (targetDate) {
            today -> HumanFinish("Today, ${target.format(timeFmt)}", isToday = true, isTomorrow = false)
            today.plusDays(1) -> HumanFinish("Tomorrow, ${target.format(timeFmt)}", isToday = false, isTomorrow = true)
            else -> HumanFinish(target.format(distantFmt), isToday = false, isTomorrow = false)
        }
    }

    fun formatCountdown(remainingMs: Long, showSeconds: Boolean = true): String {
        val rem = max(0L, remainingMs)
        if (rem <= 0L) return "READY!"
        val totalSec = rem / 1000L
        val d = totalSec / 86400L
        val h = (totalSec % 86400L) / 3600L
        val m = (totalSec % 3600L) / 60L
        val s = totalSec % 60L
        return when {
            d > 0 -> "${d}d ${h}h ${m}m"
            h > 0 && showSeconds -> "${h}h ${m}m ${s}s"
            h > 0 -> "${h}h ${m}m"
            showSeconds -> "${m}m ${s}s"
            else -> "${m}m"
        }
    }

    fun formatShortDuration(remainingMs: Long): String {
        val rem = max(0L, remainingMs)
        val totalMin = rem / 60_000L
        val d = totalMin / 1440L
        val h = (totalMin % 1440L) / 60L
        val m = totalMin % 60L
        return when {
            d > 0 -> "${d}d ${h}h ${m}m"
            h > 0 -> "${h}h ${m}m"
            else -> "${m}m"
        }
    }

    fun formatTimeAgo(tsMs: Long, nowMs: Long = System.currentTimeMillis()): String {
        if (tsMs <= 0L) return "never"
        val diff = max(0L, nowMs - tsMs)
        return when {
            diff < 60_000L -> "just now"
            diff < 3_600_000L -> "${diff / 60_000L}m ago"
            diff < 86_400_000L -> "${diff / 3_600_000L}h ago"
            else -> "${diff / 86_400_000L}d ago"
        }
    }

    fun getNightRescueAdvice(
        slot: UpgradeSlot,
        settings: AppSettings,
        nowMs: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): String? {
        if (slot.finishTime <= nowMs || slot.category == "pet") return null
        if (!isNightFinish(slot.finishTime, zoneId)) return null

        val isLab = slot.category == "lab"
        val bonusH = if (isLab) settings.assistantHours else settings.apprenticeHours
        val helperName = if (isLab) "Lab Assistant" else "Apprentice"

        if (slot.autoHelper) {
            return "Night Finish (${Instant.ofEpochMilli(slot.finishTime).atZone(zoneId).format(timeFmt)}) — consider a Potion to pull before 00:00."
        }

        val workLeft = max(0L, slot.finishTime - nowMs)
        val simAuto = HelperSim.simulateAutoHelper(workLeft, bonusH, 0L)
        val newFinishAuto = nowMs + simAuto.realDurationMs
        if (!isNightFinish(newFinishAuto, zoneId)) {
            val timeStr = Instant.ofEpochMilli(newFinishAuto).atZone(zoneId).format(timeFmt)
            return "Night Rescue: Assign $helperName (Auto) to move finish to $timeStr"
        }
        val simOnce = HelperSim.simulateSingleHelperShift(workLeft, bonusH, 0L)
        val newFinishOnce = nowMs + simOnce.realDurationMs
        if (!isNightFinish(newFinishOnce, zoneId)) {
            val timeStr = Instant.ofEpochMilli(newFinishOnce).atZone(zoneId).format(timeFmt)
            return "Night Rescue: Assign $helperName (Once) to move finish to $timeStr"
        }
        return "Night Finish (${Instant.ofEpochMilli(slot.finishTime).atZone(zoneId).format(timeFmt)}) — Builder Potion can shift to daytime."
    }
}
