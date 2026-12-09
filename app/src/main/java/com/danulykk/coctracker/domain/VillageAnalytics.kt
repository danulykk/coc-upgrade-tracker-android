package com.danulykk.coctracker.domain

import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

data class UnfinishedItem(
    val dataId: Int,
    val name: String,
    val cnt: Int,
    val lvl: Int,
    val cap: Int,
    val diff: Int,
    val upgradingCount: Int = 0
)

data class CategoryCompletion(
    val id: String,
    val title: String,
    val cur: Int,
    val max: Int,
    val subtitle: String,
    val pct: Float,
    val items: List<UnfinishedItem>
)

data class OverallProgress(
    val curNoWalls: Int,
    val maxNoWalls: Int,
    val pctNoWalls: String,
    val pctNoWallsFloat: Float,
    val levelsLeftNoWalls: Int,
    val curWithWalls: Int,
    val maxWithWalls: Int,
    val pctWithWalls: String,
    val effectiveBuilderDays: Int,
    val rawBuilderDays: Int,
    val effectiveLabDays: Int,
    val unknownCount: Int
)

data class EquipmentCardModel(
    val dataId: Int,
    val name: String,
    val hero: String,
    val epic: Boolean,
    val curLvl: Int,
    val maxLvl: Int,
    val isPriority: Boolean,
    val isMaxed: Boolean,
    val shinyNeed: Int,
    val glowyNeed: Int,
    val starryNeed: Int
)

data class VillageAnalyticsSummary(
    val overall: OverallProgress,
    val categories: List<CategoryCompletion>,
    val ownedEquipment: List<EquipmentCardModel>,
    val missingEquipment: List<MissingEquipmentItem>,
    val orePlan: OrePlan,
    val shinySpent: Int,
    val glowySpent: Int,
    val starrySpent: Int,
    val isNoPrioritySelected: Boolean
)

object VillageAnalytics {
    private val lvStripRegex = Regex("""\s*\(Lv\s*\d+\)$""", RegexOption.IGNORE_CASE)
    private val lvExtractRegex = Regex("""\(Lv\s*(\d+)\)""", RegexOption.IGNORE_CASE)

    fun isIgnoredBuildingId(numId: Int): Boolean =
        numId in 102000000..103999999 || numId in 119000000..119000099

    fun normalizeInstantBuildingLvl(numId: Int, lvl: Int, cap: Int): Int {
        return if (cap == 1 && (numId == 1000064 || numId == 1000093 || numId == 1000097 || numId == 1000105)) {
            max(1, lvl)
        } else lvl
    }

    fun getCategoryItems(
        catId: String,
        snap: VillageSnapshot,
        gameData: GameData,
        slotsData: Map<Int, UpgradeSlot> = emptyMap(),
        now: Long = System.currentTimeMillis()
    ): List<UnfinishedItem> {
        val caps = gameData.th18MaxCaps
        val rawList = mutableListOf<UnfinishedItem>()

        fun addItem(item: SnapshotItem, label: String) {
            if (isIgnoredBuildingId(item.data)) return
            val cap = caps[item.data.toString()] ?: return
            val effLvl = normalizeInstantBuildingLvl(item.data, item.lvl, cap)
            if (effLvl < cap) {
                rawList.add(
                    UnfinishedItem(
                        dataId = item.data,
                        name = gameData.resolveName(item.data, label),
                        cnt = max(1, item.cnt),
                        lvl = effLvl,
                        cap = cap,
                        diff = cap - effLvl
                    )
                )
            }
        }

        when (catId) {
            "structures" -> snap.buildings.filter { it.data != 1000010 }.forEach { addItem(it, "Building") }
            "heroes" -> snap.heroes.forEach { addItem(it, "Hero") }
            "guardians" -> snap.guardians.forEach { addItem(it, "Guardian") }
            "traps" -> snap.traps.forEach { addItem(it, "Trap") }
            "lab" -> (snap.units + snap.spells + snap.siegeMachines).forEach { addItem(it, "Lab") }
            "pets" -> snap.pets.forEach { addItem(it, "Pet") }
            "walls" -> snap.buildings.filter { it.data == 1000010 }.forEach { addItem(it, "Walls") }
        }

        val consolidated = linkedMapOf<String, UnfinishedItem>()
        for (it in rawList) {
            val k = "${it.name}__${it.lvl}__${it.cap}"
            val existing = consolidated[k]
            consolidated[k] = if (existing != null) existing.copy(cnt = existing.cnt + it.cnt) else it
        }

        val sorted = consolidated.values.sortedWith(compareBy({ it.name }, { it.lvl }))

        // Track exact-level and manual (unleveled) active slots with per-row capping & spillover
        val exactByNameAndLvl = mutableMapOf<String, Int>()
        val manualPoolByName = mutableMapOf<String, Int>()
        for ((_, slot) in slotsData) {
            if (slot.finishTime <= now) continue
            val cleanBase = slot.baseName.ifBlank { slot.name }.replace(lvStripRegex, "").trim().lowercase()
            if (cleanBase.isEmpty()) continue
            val lvMatch = lvExtractRegex.find(slot.name)
            val fromLvl = when {
                lvMatch != null -> lvMatch.groupValues[1].toIntOrNull()?.minus(1)
                slot.lvl != null -> slot.lvl
                else -> null
            }
            if (fromLvl != null) {
                val k = "$cleanBase:$fromLvl"
                exactByNameAndLvl[k] = (exactByNameAndLvl[k] ?: 0) + 1
            } else {
                manualPoolByName[cleanBase] = (manualPoolByName[cleanBase] ?: 0) + 1
            }
        }

        return sorted.map { item ->
            val cleanName = item.name.trim().lowercase()
            val exact = exactByNameAndLvl["$cleanName:${item.lvl}"] ?: 0
            val availForManual = max(0, item.cnt - exact)
            val manualPool = manualPoolByName[cleanName] ?: 0
            val manualAssigned = min(availForManual, manualPool)
            if (manualAssigned > 0) {
                manualPoolByName[cleanName] = manualPool - manualAssigned
            }
            item.copy(upgradingCount = min(item.cnt, exact + manualAssigned))
        }
    }

    fun computeFullAnalytics(
        state: AppState,
        gameData: GameData,
        now: Long = System.currentTimeMillis()
    ): VillageAnalyticsSummary? {
        val snap = state.villageSnapshot ?: return null
        val caps = gameData.th18MaxCaps
        val durations = gameData.upgradeDurationsDays
        val discountFactor = 1.0 - (state.settings.discount / 100.0)
        var unknownCount = 0

        fun getDur(id: Int, fallback: Double): Double = durations[id.toString()] ?: fallback

        var bCur = 0; var bMax = 0; var bRem = 0; var totalBuildingDays = 0.0
        var wCur = 0; var wMax = 0; var wMaxedCnt = 0; var wTotalCnt = 0

        for (b in snap.buildings) {
            if (isIgnoredBuildingId(b.data)) continue
            val cap = caps[b.data.toString()]
            if (cap == null) {
                unknownCount++
                continue
            }
            val cnt = max(1, b.cnt)
            val lvl = min(cap, normalizeInstantBuildingLvl(b.data, b.lvl, cap))
            if (b.data == 1000010) {
                wCur += lvl * cnt
                wMax += cap * cnt
                wTotalCnt += cnt
                if (lvl >= cap) wMaxedCnt += cnt
            } else {
                val rem = max(0, cap - lvl) * cnt
                bCur += lvl * cnt
                bMax += cap * cnt
                bRem += rem
                totalBuildingDays += rem * getDur(b.data, 14.5)
            }
        }

        data class CatStat(val cur: Int, val max: Int, val rem: Int, val days: Double)
        fun sumCat(items: List<SnapshotItem>, fallbackDur: Double): CatStat {
            var cur = 0; var maxV = 0; var rem = 0; var days = 0.0
            for (it in items) {
                val cap = caps[it.data.toString()]
                if (cap == null) {
                    unknownCount++
                    continue
                }
                val cnt = max(1, it.cnt)
                val lvl = min(cap, it.lvl)
                val r = max(0, cap - lvl) * cnt
                cur += lvl * cnt
                maxV += cap * cnt
                rem += r
                days += r * getDur(it.data, fallbackDur)
            }
            return CatStat(cur, maxV, rem, days)
        }

        val trapsStat = sumCat(snap.traps, 6.0)
        val heroesStat = sumCat(snap.heroes, 8.0)
        val guardiansStat = sumCat(snap.guardians, 8.0)
        val petsStat = sumCat(snap.pets, 8.0)
        val labStat = sumCat(snap.units + snap.spells + snap.siegeMachines, 13.5)

        val rawBuilderDays = (totalBuildingDays + trapsStat.days + heroesStat.days + guardiansStat.days) * discountFactor / 6.0
        val apprenticeFactor = 24.0 / (24.0 + (state.settings.apprenticeHours.coerceAtLeast(1) / 6.0))
        val effectiveBuilderDays = (rawBuilderDays * apprenticeFactor).roundToInt()

        val rawLabDays = labStat.days * discountFactor
        val assistantFactor = 24.0 / (24.0 + state.settings.assistantHours.coerceAtLeast(1))
        val effectiveLabDays = (rawLabDays * assistantFactor).roundToInt()

        val curNoWalls = bCur + trapsStat.cur + heroesStat.cur + guardiansStat.cur + petsStat.cur + labStat.cur
        val maxNoWalls = bMax + trapsStat.max + heroesStat.max + guardiansStat.max + petsStat.max + labStat.max
        val curWithWalls = curNoWalls + wCur
        val maxWithWalls = maxNoWalls + wMax
        val pctNoWallsFloat = if (maxNoWalls > 0) (curNoWalls.toFloat() / maxNoWalls.toFloat()) * 100f else 0f
        val pctWithWallsFloat = if (maxWithWalls > 0) (curWithWalls.toFloat() / maxWithWalls.toFloat()) * 100f else 0f

        val overall = OverallProgress(
            curNoWalls = curNoWalls,
            maxNoWalls = maxNoWalls,
            pctNoWalls = String.format(java.util.Locale.US, "%.1f", pctNoWallsFloat),
            pctNoWallsFloat = pctNoWallsFloat.coerceIn(0f, 100f),
            levelsLeftNoWalls = max(0, maxNoWalls - curNoWalls),
            curWithWalls = curWithWalls,
            maxWithWalls = maxWithWalls,
            pctWithWalls = String.format(java.util.Locale.US, "%.1f", pctWithWallsFloat),
            effectiveBuilderDays = effectiveBuilderDays,
            rawBuilderDays = rawBuilderDays.roundToInt(),
            effectiveLabDays = effectiveLabDays,
            unknownCount = unknownCount
        )

        fun buildCat(id: String, title: String, cur: Int, maxV: Int, sub: String): CategoryCompletion {
            val pct = if (maxV > 0) ((cur.toFloat() / maxV.toFloat()) * 100f).coerceIn(0f, 100f) else 100f
            return CategoryCompletion(id, title, cur, maxV, sub, pct, getCategoryItems(id, snap, gameData, state.slotsData, now))
        }

        val categories = buildList {
            add(buildCat("structures", "Structures & Defenses", bCur, bMax, "$bRem upgrade levels left"))
            add(buildCat("heroes", "Heroes (TH19)", heroesStat.cur, heroesStat.max, "${heroesStat.rem} hero levels left"))
            if (guardiansStat.max > 0) {
                add(buildCat("guardians", "TH19 Guardians", guardiansStat.cur, guardiansStat.max, "${guardiansStat.rem} guardian levels left"))
            }
            add(buildCat("traps", "Traps", trapsStat.cur, trapsStat.max, "${trapsStat.rem} trap levels left"))
            add(buildCat("lab", "Laboratory", labStat.cur, labStat.max, "${labStat.rem} lvls (~${effectiveLabDays}d est.)"))
            add(buildCat("pets", "Hero Pets", petsStat.cur, petsStat.max, "${petsStat.rem} pet levels left"))
            add(buildCat("walls", "Walls (Lv 20)", wCur, wMax, "$wMaxedCnt / ${if (wTotalCnt > 0) wTotalCnt else 350} maxed"))
        }

        // Equipment & Ore Economy
        val prioritySet = state.settings.priorityEquipIds.toSet()
        var shinyNeeded = 0; var glowyNeeded = 0; var starryNeeded = 0
        var shinySpent = 0; var glowySpent = 0; var starrySpent = 0

        val equipCards = snap.equipment.map { eq ->
            val meta = OreEngine.resolveEquipmentMeta(eq.data, gameData.equipmentCatalog)
            val table = if (meta.epic) gameData.oreCostTable.epic else gameData.oreCostTable.common
            val curLv = min(table.maxLevel, max(1, eq.lvl))
            val isPriority = eq.data in prioritySet
            val isMaxed = curLv >= table.maxLevel

            var iShiny = 0; var iGlowy = 0; var iStarry = 0
            for (lv in 2..table.maxLevel) {
                if (lv <= curLv) {
                    shinySpent += table.shiny.getOrElse(lv) { 0 }
                    glowySpent += table.glowy.getOrElse(lv) { 0 }
                    starrySpent += table.starry.getOrElse(lv) { 0 }
                } else {
                    iShiny += table.shiny.getOrElse(lv) { 0 }
                    iGlowy += table.glowy.getOrElse(lv) { 0 }
                    iStarry += table.starry.getOrElse(lv) { 0 }
                }
            }
            if (!state.settings.priorityOnlyOres || isPriority) {
                shinyNeeded += iShiny
                glowyNeeded += iGlowy
                starryNeeded += iStarry
            }
            EquipmentCardModel(
                dataId = eq.data,
                name = meta.name,
                hero = meta.hero,
                epic = meta.epic,
                curLvl = curLv,
                maxLvl = table.maxLevel,
                isPriority = isPriority,
                isMaxed = isMaxed,
                shinyNeed = iShiny,
                glowyNeed = iGlowy,
                starryNeed = iStarry
            )
        }.sortedWith(
            compareBy<EquipmentCardModel>(
                { when { !it.isMaxed && it.isPriority -> 1; !it.isMaxed -> 2; else -> 3 } },
                { -it.curLvl },
                { it.name }
            )
        )

        val missingEquip = OreEngine.getMissingEquipment(snap.equipment, gameData.equipmentCatalog)
        val priorityOwnedCount = equipCards.count { it.isPriority }
        val isNoPrioritySelected = state.settings.priorityOnlyOres && priorityOwnedCount == 0
        val orePlan = OreEngine.calculateOrePlan(
            totalsNeeded = if (isNoPrioritySelected) OreTotals() else OreTotals(shinyNeeded, glowyNeeded, starryNeeded),
            oreSettings = state.settings.oreSettings,
            now = now,
            assumptions = gameData.economicAssumptions
        )

        return VillageAnalyticsSummary(
            overall = overall,
            categories = categories,
            ownedEquipment = equipCards,
            missingEquipment = missingEquip,
            orePlan = orePlan,
            shinySpent = shinySpent,
            glowySpent = glowySpent,
            starrySpent = starrySpent,
            isNoPrioritySelected = isNoPrioritySelected
        )
    }
}
