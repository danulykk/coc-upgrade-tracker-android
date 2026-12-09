package com.danulykk.coctracker.domain

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.roundToLong

data class RecBadge(
    val type: String, // "day" | "night" | "cwl-safe" | "cwl-warn" | "clash" | "gap"
    val label: String
)

data class UpgradeRecommendation(
    val dataId: Int,
    val name: String,
    val currentLvl: Int,
    val targetLvl: Int,
    val cap: Int,
    val categoryType: String,
    val isHero: Boolean,
    val durationText: String,
    val projectedFinish: Long,
    val isNight: Boolean,
    val cwlSafe: Boolean,
    val clashConflict: Boolean,
    val badges: List<RecBadge>,
    val totalScore: Int
)

data class RecommenderResult(
    val status: String, // "no_snapshot" | "ok"
    val idleCount: Int,
    val startTime: Long,
    val recommendations: List<UpgradeRecommendation>
)

object UpgradeRecommender {
    private val lvSuffixRegex = Regex("""\s*\(lv\.?\s*\d+\)$""", RegexOption.IGNORE_CASE)
    private val lvInlineRegex = Regex("""\s+lv\.?\s*\d+$""", RegexOption.IGNORE_CASE)
    private val lvCaptureRegex = Regex("""\(lv\.?\s*(\d+)\)""", RegexOption.IGNORE_CASE)

    private fun normalizeName(str: String?): String =
        (str ?: "").replace(lvSuffixRegex, "").replace(lvInlineRegex, "").trim().lowercase()

    fun getRecommendations(
        state: AppState,
        gameData: GameData,
        now: Long = System.currentTimeMillis()
    ): RecommenderResult {
        val snap = state.villageSnapshot ?: return RecommenderResult("no_snapshot", 0, now, emptyList())
        val caps = gameData.th18MaxCaps
        val durations = gameData.upgradeDurationsDays
        val gpMult = max(0.1, 1.0 - (state.settings.discount / 100.0))

        val activeBuilderFinishes = mutableListOf<Long>()
        var idleCount = 0
        val activeById = mutableMapOf<Int, Int>()
        val activeByName = mutableMapOf<String, Int>()
        val activeByIdAndLvl = mutableMapOf<String, Int>()
        val activeByNameAndLvl = mutableMapOf<String, Int>()

        for (i in 0..6) {
            val s = state.slotsData[i]
            if (s != null && s.finishTime > now) {
                activeBuilderFinishes.add(s.finishTime)
                val fromLvl = s.lvl ?: lvCaptureRegex.find(s.name)?.groupValues?.get(1)?.toIntOrNull()?.minus(1)
                if (s.dataId != null) {
                    activeById[s.dataId] = (activeById[s.dataId] ?: 0) + 1
                    if (fromLvl != null) {
                        val k = "${s.dataId}:$fromLvl"
                        activeByIdAndLvl[k] = (activeByIdAndLvl[k] ?: 0) + 1
                    }
                }
                val norm = normalizeName(s.baseName.ifBlank { s.name })
                if (norm.isNotEmpty()) {
                    activeByName[norm] = (activeByName[norm] ?: 0) + 1
                    if (fromLvl != null) {
                        val k = "$norm:$fromLvl"
                        activeByNameAndLvl[k] = (activeByNameAndLvl[k] ?: 0) + 1
                    }
                }
            } else if (i < 6) {
                idleCount++
            }
        }

        activeBuilderFinishes.sort()
        val earliestFreeTime = if (idleCount > 0) now else (activeBuilderFinishes.firstOrNull() ?: now)
        val comparisonFinishes = if (idleCount > 0) activeBuilderFinishes else activeBuilderFinishes.drop(1)

        data class Candidate(
            val dataId: Int,
            val name: String,
            val currentLvl: Int,
            val cap: Int,
            val categoryType: String,
            val isHero: Boolean
        )

        val candidates = mutableListOf<Candidate>()

        fun processCategory(items: List<SnapshotItem>, categoryLabel: String, categoryType: String) {
            val consolidated = linkedMapOf<String, Triple<Int, Int, Int>>() // key -> (dataId, lvl, cnt)
            val totalUnmaxedById = mutableMapOf<Int, Int>()
            val levelGroupsById = mutableMapOf<Int, Int>()

            for (item in items) {
                val id = item.data
                if (id == 1000010 || id == 1000064 || id == 1000093 || id == 1000097 || id == 1000105 ||
                    id in 102000000..103999999 || id in 119000000..119000099
                ) continue
                val cap = caps[id.toString()] ?: continue
                if (item.lvl >= cap) continue

                val cnt = max(1, item.cnt)
                val key = "$id:${item.lvl}"
                val prev = consolidated[key]
                if (prev != null) {
                    consolidated[key] = Triple(id, item.lvl, prev.third + cnt)
                } else {
                    consolidated[key] = Triple(id, item.lvl, cnt)
                    levelGroupsById[id] = (levelGroupsById[id] ?: 0) + 1
                }
                totalUnmaxedById[id] = (totalUnmaxedById[id] ?: 0) + cnt
            }

            for ((_, triple) in consolidated) {
                val (id, lvl, cnt) = triple
                val cap = caps[id.toString()] ?: continue
                val name = gameData.resolveName(id, categoryLabel)
                val norm = normalizeName(name)
                val activeCnt = max(activeById[id] ?: 0, activeByName[norm] ?: 0)
                if (activeCnt >= (totalUnmaxedById[id] ?: cnt)) continue

                if ((levelGroupsById[id] ?: 1) > 1) {
                    val activeAtLvl = max(
                        activeByIdAndLvl["$id:$lvl"] ?: 0,
                        activeByNameAndLvl["$norm:$lvl"] ?: 0
                    )
                    if (activeAtLvl >= cnt) continue
                }

                candidates.add(
                    Candidate(
                        dataId = id,
                        name = name,
                        currentLvl = lvl,
                        cap = cap,
                        categoryType = categoryType,
                        isHero = categoryType == "heroes" || CwlRadar.isHeroUpgrade(name, gameData.heroNamesList)
                    )
                )
            }
        }

        processCategory(snap.buildings, "Building", "structures")
        processCategory(snap.heroes, "Hero", "heroes")
        processCategory(snap.guardians, "Guardian", "guardians")
        processCategory(snap.traps, "Trap", "traps")

        val scored = candidates.map { cand ->
            val rawDays = durations[cand.dataId.toString()]
                ?: if (cand.isHero) 8.0 else if (cand.categoryType == "traps") 6.0 else 14.0
            val durationMs = (rawDays * 86_400_000.0 * gpMult).roundToLong()
            val projectedFinish = earliestFreeTime + durationMs

            val isNight = FormatUtils.isNightFinish(projectedFinish)
            val nightScore = if (isNight) -50 else 35

            var cwlSafe = true
            var cwlScore = 0
            if (cand.isHero) {
                val warn = CwlRadar.getCwlWarning(projectedFinish, cand.name, "builder", gameData.heroNamesList)
                if (warn.overlaps) {
                    cwlSafe = false
                    cwlScore = -120
                } else {
                    cwlScore = 30
                }
            }

            var minGapMs = Long.MAX_VALUE
            for (finish in comparisonFinishes) {
                val gap = abs(projectedFinish - finish)
                if (gap < minGapMs) minGapMs = gap
            }

            val clashConflict = minGapMs < 2L * 3_600_000L
            val gapScore = when {
                clashConflict -> -40
                minGapMs >= 12L * 3_600_000L -> 30
                minGapMs >= 6L * 3_600_000L -> 15
                else -> 0
            }

            val lower = cand.name.lowercase()
            val strategicScore = when {
                cand.isHero -> 40
                "firecracker tower" in lower || "spiky tower" in lower || "eagle artillery" in lower ||
                    "monolith" in lower || "scattershot" in lower || "ricochet cannon" in lower ||
                    "multi-archer" in lower || "clan castle" in lower || "laboratory" in lower ||
                    "hero hall" in lower || "blacksmith" in lower || "town hall" in lower -> 35
                "multi-gear" in lower || "super wizard" in lower || "revenge tower" in lower ||
                    "firespitter" in lower || "squad barracks" in lower || "inferno" in lower ||
                    "x-bow" in lower || "spell tower" in lower || "wizard tower" in lower ||
                    "air defense" in lower -> 25
                cand.categoryType == "traps" -> 15
                else -> 10
            }

            val totalScore = strategicScore + nightScore + cwlScore + gapScore
            val totalHours = (durationMs / 3_600_000.0).roundToInt()
            val d = totalHours / 24
            val h = totalHours % 24
            val durationText = if (d > 0) "${d}d ${h}h" else "${h}h"

            val badges = mutableListOf<RecBadge>()
            badges.add(if (!isNight) RecBadge("day", "Daytime Finish") else RecBadge("night", "Night Finish"))
            if (cand.isHero) {
                badges.add(if (cwlSafe) RecBadge("cwl-safe", "CWL Safe") else RecBadge("cwl-warn", "CWL Lock"))
            }
            if (clashConflict) {
                badges.add(RecBadge("clash", "Loot Clash (<2h)"))
            } else if (minGapMs != Long.MAX_VALUE && minGapMs >= 12L * 3_600_000L) {
                val gapH = (minGapMs / 3_600_000.0).roundToInt()
                badges.add(RecBadge("gap", "+${gapH}h Loot Window"))
            }

            UpgradeRecommendation(
                dataId = cand.dataId,
                name = cand.name,
                currentLvl = cand.currentLvl,
                targetLvl = cand.currentLvl + 1,
                cap = cand.cap,
                categoryType = cand.categoryType,
                isHero = cand.isHero,
                durationText = durationText,
                projectedFinish = projectedFinish,
                isNight = isNight,
                cwlSafe = cwlSafe,
                clashConflict = clashConflict,
                badges = badges,
                totalScore = totalScore
            )
        }.sortedByDescending { it.totalScore }

        val seenNames = mutableSetOf<String>()
        val unique = scored.filter { seenNames.add(it.name) }.take(3)

        return RecommenderResult(
            status = "ok",
            idleCount = idleCount,
            startTime = earliestFreeTime,
            recommendations = unique
        )
    }
}
