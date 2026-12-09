package com.danulykk.coctracker.domain

import kotlin.math.floor
import kotlin.math.max
import kotlin.math.roundToLong

data class HelperSimResult(
    val realDurationMs: Long,
    val shifts: Int,
    val savedMs: Long
)

data class DeferredAdvanceResult(
    val changed: Boolean,
    val updatedSlot: UpgradeSlot
)

/**
 * Pure Kotlin Helper Hut simulation engine.
 * Preserves all strict invariants:
 * - 1:1 in-game timer while CD > 0 (no premature hour deductions)
 * - Deferred shift application via advanceDeferredAutoHelperSlot
 * - Strictly isolated cooldowns for builder, lab, alchemist, prospector
 */
object HelperSim {
    const val HOUR_MS = 3_600_000L

    fun simulateAutoHelper(
        workRemainingMs: Long,
        bonusHoursPerShift: Int,
        initialCooldownMs: Long = 0L
    ): HelperSimResult {
        if (workRemainingMs <= 0L || bonusHoursPerShift <= 0) {
            return HelperSimResult(max(0L, workRemainingMs), 0, 0L)
        }
        val shiftRealMs = 1.0 * HOUR_MS
        val shiftWorkMs = (1.0 + bonusHoursPerShift) * HOUR_MS
        val cooldownMs = 22.0 * HOUR_MS

        var workLeft = workRemainingMs.toDouble()
        var realElapsed = 0.0
        var shifts = 0

        if (initialCooldownMs > 0L) {
            if (workLeft <= initialCooldownMs) {
                return HelperSimResult(workLeft.roundToLong(), 0, 0L)
            }
            workLeft -= initialCooldownMs
            realElapsed += initialCooldownMs
        }

        while (workLeft > 0.0) {
            shifts++
            if (workLeft <= shiftWorkMs) {
                realElapsed += workLeft / (1.0 + bonusHoursPerShift)
                workLeft = 0.0
                break
            } else {
                workLeft -= shiftWorkMs
                realElapsed += shiftRealMs
            }

            if (workLeft <= cooldownMs) {
                realElapsed += workLeft
                workLeft = 0.0
                break
            } else {
                workLeft -= cooldownMs
                realElapsed += cooldownMs
            }
        }

        return HelperSimResult(
            realDurationMs = realElapsed.roundToLong(),
            shifts = shifts,
            savedMs = max(0L, (workRemainingMs - realElapsed).roundToLong())
        )
    }

    fun simulateSingleHelperShift(
        workRemainingMs: Long,
        bonusHoursPerShift: Int,
        initialCooldownMs: Long = 0L
    ): HelperSimResult {
        if (workRemainingMs <= 0L || bonusHoursPerShift <= 0) {
            return HelperSimResult(max(0L, workRemainingMs), 0, 0L)
        }
        val shiftRealMs = 1.0 * HOUR_MS
        val shiftWorkMs = (1.0 + bonusHoursPerShift) * HOUR_MS

        var workLeft = workRemainingMs.toDouble()
        var realElapsed = 0.0

        if (initialCooldownMs > 0L) {
            if (workLeft <= initialCooldownMs) {
                return HelperSimResult(workLeft.roundToLong(), 0, 0L)
            }
            workLeft -= initialCooldownMs
            realElapsed += initialCooldownMs
        }

        if (workLeft <= shiftWorkMs) {
            realElapsed += workLeft / (1.0 + bonusHoursPerShift)
        } else {
            workLeft -= shiftWorkMs
            realElapsed += shiftRealMs
            realElapsed += workLeft
        }

        return HelperSimResult(
            realDurationMs = realElapsed.roundToLong(),
            shifts = 1,
            savedMs = max(0L, (workRemainingMs - realElapsed).roundToLong())
        )
    }

    fun getUnboostedWorkLeftNow(
        slot: UpgradeSlot?,
        now: Long,
        bonusHours: Int = 8
    ): Long {
        if (slot == null || !slot.autoHelper || slot.autoStartMs <= 0L || (slot.autoShifts == 0 && slot.autoInitCooldownMs <= 0L)) {
            return max(0L, (slot?.finishTime ?: 0L) - now)
        }
        val bonusH = if (bonusHours > 0) bonusHours else 8
        val shiftRealMs = 1L * HOUR_MS
        val initCd = max(0L, slot.autoInitCooldownMs)

        var elapsedReal = max(0L, now - slot.autoStartMs)
        var workDone = 0L

        if (initCd > 0L) {
            if (elapsedReal <= initCd) {
                return max(0L, slot.autoInitialWorkMs - elapsedReal)
            }
            workDone += initCd
            elapsedReal -= initCd
        }

        if (slot.autoOnce) {
            workDone += if (elapsedReal <= shiftRealMs) {
                elapsedReal * (1L + bonusH)
            } else {
                (1L + bonusH) * HOUR_MS + (elapsedReal - shiftRealMs)
            }
            return max(0L, slot.autoInitialWorkMs - workDone)
        }

        val cycleRealMs = 23L * HOUR_MS
        val fullCycles = elapsedReal / cycleRealMs
        val remInCycle = elapsedReal % cycleRealMs

        workDone += fullCycles * (23L + bonusH) * HOUR_MS
        workDone += if (remInCycle <= shiftRealMs) {
            remInCycle * (1L + bonusH)
        } else {
            (1L + bonusH) * HOUR_MS + (remInCycle - shiftRealMs)
        }

        return max(0L, slot.autoInitialWorkMs - workDone)
    }

    fun getAutoSlotHutReadyAt(slot: UpgradeSlot?, now: Long = System.currentTimeMillis()): Long {
        if (slot == null || !slot.autoHelper || slot.autoStartMs <= 0L) return 0L
        val cycle = 23L * HOUR_MS
        val initCd = max(0L, slot.autoInitCooldownMs)
        val t = max(0L, now - slot.autoStartMs)

        if (slot.autoShifts == 0) {
            return if (initCd > 0L) slot.autoStartMs + initCd else 0L
        }
        if (t < initCd) {
            return slot.autoStartMs + initCd
        }
        if (slot.autoOnce) {
            return slot.autoStartMs + initCd + cycle
        }
        val elapsedAfterInit = t - initCd
        val cycleIndex = floor(elapsedAfterInit.toDouble() / cycle.toDouble()).toLong()
        return slot.autoStartMs + initCd + (cycleIndex + 1L) * cycle
    }

    fun getHelperReadyAt(
        state: AppState,
        category: String = "builder",
        now: Long = System.currentTimeMillis()
    ): Long {
        val hc = state.helperCooldowns
        var readyAt = when (category) {
            "builder" -> max(hc.apprentice, hc.builderCooldown)
            "lab" -> max(hc.assistant, hc.labCooldown)
            "alchemist" -> hc.alchemist
            "prospector" -> hc.prospector
            else -> hc.hut
        }

        for ((id, slot) in state.slotsData) {
            if (!slot.autoHelper || slot.finishTime <= now) continue
            val slotCat = slot.category.ifBlank {
                when (id) {
                    7, 8 -> "lab"
                    9 -> "pet"
                    else -> "builder"
                }
            }
            if (slotCat == category) {
                val autoReady = getAutoSlotHutReadyAt(slot, now)
                if (autoReady > readyAt) readyAt = autoReady
            }
        }
        return readyAt
    }

    fun getHutReadyAt(state: AppState, now: Long = System.currentTimeMillis()): Long {
        val hc = state.helperCooldowns
        var hutReadyAt = listOf(
            hc.hut,
            hc.apprentice,
            hc.assistant,
            hc.alchemist,
            hc.prospector,
            hc.builderCooldown,
            hc.labCooldown
        ).maxOrNull() ?: 0L

        for ((_, slot) in state.slotsData) {
            if (slot.autoHelper && slot.finishTime > now) {
                val autoReady = getAutoSlotHutReadyAt(slot, now)
                if (autoReady > hutReadyAt) hutReadyAt = autoReady
            }
        }
        return hutReadyAt
    }

    fun advanceDeferredAutoHelperSlot(
        slot: UpgradeSlot,
        settings: AppSettings,
        now: Long = System.currentTimeMillis()
    ): DeferredAdvanceResult {
        if (!slot.autoHelper || slot.autoShifts != 0) {
            return DeferredAdvanceResult(false, slot)
        }
        val initCd = slot.autoInitCooldownMs
        if (initCd <= 0L || slot.autoStartMs <= 0L) {
            return DeferredAdvanceResult(false, slot)
        }

        val cooldownEndsAt = slot.autoStartMs + initCd
        if (now < cooldownEndsAt || slot.finishTime <= cooldownEndsAt) {
            return DeferredAdvanceResult(false, slot)
        }

        val workAtCooldownEnd = slot.finishTime - cooldownEndsAt
        val isLab = slot.category == "lab"
        val bonusH = if (isLab) settings.assistantHours else settings.apprenticeHours

        return if (bonusH > 0 && workAtCooldownEnd > 0L) {
            val sim = if (slot.autoOnce) {
                simulateSingleHelperShift(workAtCooldownEnd, bonusH, 0L)
            } else {
                simulateAutoHelper(workAtCooldownEnd, bonusH, 0L)
            }
            DeferredAdvanceResult(
                changed = true,
                updatedSlot = slot.copy(
                    autoStartMs = cooldownEndsAt,
                    autoInitCooldownMs = 0L,
                    autoInitialWorkMs = workAtCooldownEnd,
                    finishTime = cooldownEndsAt + sim.realDurationMs,
                    autoShifts = sim.shifts,
                    autoSavedMs = sim.savedMs,
                    autoBonusHours = bonusH
                )
            )
        } else {
            DeferredAdvanceResult(
                changed = true,
                updatedSlot = slot.copy(
                    autoInitCooldownMs = 0L,
                    autoShifts = -1
                )
            )
        }
    }

    fun cooldownLeftInCycle(slot: UpgradeSlot?, now: Long = System.currentTimeMillis()): Long {
        if (slot == null || !slot.autoHelper || slot.autoStartMs <= 0L) return 0L
        val cycle = 23L * HOUR_MS
        val shift = HOUR_MS
        var t = max(0L, now - slot.autoStartMs)
        val initCd = max(0L, slot.autoInitCooldownMs)
        if (t < initCd) return initCd - t
        t = (t - initCd) % cycle
        return if (t < shift) 0L else cycle - t
    }
}
