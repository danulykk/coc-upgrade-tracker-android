package com.danulykk.coctracker.domain

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

data class TimelineBuilderRow(
    val id: Int,
    val slotTitle: String,
    val upgradeName: String,
    val baseName: String,
    val finishTime: Long,
    val remainingMs: Long,
    val isIdle: Boolean,
    val autoHelper: Boolean,
    val autoOnce: Boolean,
    val hasClash: Boolean,
    val percent: Float
)

data class BuilderClash(
    val builderA: TimelineBuilderRow,
    val builderB: TimelineBuilderRow,
    val diffMs: Long,
    val diffHoursText: String
)

data class StaggerAdvice(
    val clashCount: Int,
    val involvedCount: Int,
    val primaryClash: BuilderClash,
    val targetSlotId: Int,
    val targetName: String,
    val apprenticeHours: Int,
    val staggerGapHours: Double,
    val text: String
)

data class TimelineAnalysis(
    val builders: List<TimelineBuilderRow>,
    val activeCount: Int,
    val idleCount: Int,
    val timelineStartMs: Long,
    val totalDurationMs: Long,
    val clashes: List<BuilderClash>,
    val clashingIds: Set<Int>,
    val advice: StaggerAdvice?
)

object TimelineAnalyzer {
    const val CLASH_THRESHOLD_MS = 2L * 3_600_000L

    fun analyze(
        slotsData: Map<Int, UpgradeSlot>,
        slotDefs: List<SlotDefinition> = DefaultGameCatalog.slotDefinitions,
        settings: AppSettings = AppSettings(),
        now: Long = System.currentTimeMillis()
    ): TimelineAnalysis {
        val builderDefs = slotDefs.filter { it.category == "builder" }
        var maxFinishTime = now
        var activeCount = 0

        val rawRows = builderDefs.map { def ->
            val slot = slotsData[def.id]
            val finishTime = slot?.finishTime ?: 0L
            val remainingMs = max(0L, finishTime - now)
            val isIdle = slot == null || remainingMs <= 0L
            if (!isIdle) {
                activeCount++
                if (finishTime > maxFinishTime) maxFinishTime = finishTime
            }
            TimelineBuilderRow(
                id = def.id,
                slotTitle = def.name,
                upgradeName = slot?.name ?: "Idle",
                baseName = slot?.baseName ?: slot?.name ?: "",
                finishTime = finishTime,
                remainingMs = remainingMs,
                isIdle = isIdle,
                autoHelper = slot?.autoHelper == true,
                autoOnce = slot?.autoOnce == true,
                hasClash = false,
                percent = 0f
            )
        }

        val minRangeMs = 7L * 86_400_000L
        val defaultRangeMs = 14L * 86_400_000L
        val maxRangeMs = 30L * 86_400_000L
        val maxFinishDelta = maxFinishTime - now
        val totalDurationMs = max(minRangeMs, min(max(defaultRangeMs, maxFinishDelta), maxRangeMs))

        val activeBuilders = rawRows.filter { !it.isIdle && it.remainingMs > 0L }.sortedBy { it.finishTime }
        val clashes = mutableListOf<BuilderClash>()
        val clashingIds = mutableSetOf<Int>()

        for (i in 0 until activeBuilders.size - 1) {
            val current = activeBuilders[i]
            val next = activeBuilders[i + 1]
            val diffMs = next.finishTime - current.finishTime
            if (diffMs < CLASH_THRESHOLD_MS) {
                clashes.add(
                    BuilderClash(
                        builderA = current,
                        builderB = next,
                        diffMs = diffMs,
                        diffHoursText = String.format(java.util.Locale.US, "%.1f", diffMs / 3_600_000.0)
                    )
                )
                clashingIds.add(current.id)
                clashingIds.add(next.id)
            }
        }

        val builders = rawRows.map { b ->
            val pct = if (b.isIdle) 0f else (((b.finishTime - now).toDouble() / totalDurationMs.toDouble()) * 100.0).toFloat().coerceIn(0f, 100f)
            b.copy(hasClash = b.id in clashingIds, percent = pct)
        }

        val advice = if (clashes.isNotEmpty()) {
            val firstClash = clashes.first()
            val bA = firstClash.builderA
            val bB = firstClash.builderB
            val appH = settings.apprenticeHours.coerceAtLeast(1)
            val targetBuilder = when {
                !bA.autoHelper -> bA
                !bB.autoHelper -> bB
                else -> bA
            }
            val diffHours = firstClash.diffMs / 3_600_000.0
            val rawGap = if (targetBuilder.id == bA.id) (appH + diffHours) else abs(appH - diffHours)
            val gapHours = kotlin.math.round(rawGap * 10.0) / 10.0
            StaggerAdvice(
                clashCount = clashes.size,
                involvedCount = clashingIds.size,
                primaryClash = firstClash,
                targetSlotId = targetBuilder.id,
                targetName = targetBuilder.upgradeName,
                apprenticeHours = appH,
                staggerGapHours = max(0.0, gapHours),
                text = "${bA.slotTitle} (${bA.upgradeName}) and ${bB.slotTitle} (${bB.upgradeName}) finish within ${firstClash.diffHoursText}h of each other! Farming 40M+ loot simultaneously risks builder downtime."
            )
        } else null

        return TimelineAnalysis(
            builders = builders,
            activeCount = activeCount,
            idleCount = builders.size - activeCount,
            timelineStartMs = now,
            totalDurationMs = totalDurationMs,
            clashes = clashes,
            clashingIds = clashingIds,
            advice = advice
        )
    }
}
