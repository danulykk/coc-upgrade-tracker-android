package com.danulykk.coctracker.domain

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min

data class LeagueRate(
    val key: String,
    val name: String,
    val shiny: Int,
    val glowy: Int,
    val starry: Int,
    val minTrophies: Int
)

data class OreTotals(
    val shiny: Int = 0,
    val glowy: Int = 0,
    val starry: Int = 0
)

data class OrePlan(
    val leagueKey: String,
    val leagueName: String,
    val isAssumedLeague: Boolean,
    val dailyShiny: Double,
    val dailyGlowy: Double,
    val dailyStarry: Double,
    val netShiny: Int,
    val netGlowy: Int,
    val netStarry: Int,
    val walletShiny: Int,
    val walletGlowy: Int,
    val walletStarry: Int,
    val daysShiny: Int,
    val daysGlowy: Int,
    val daysStarry: Int,
    val maxDays: Int,
    val bottleneck: String,
    val bottleneckLabel: String,
    val finishMs: Long?,
    val finishDateFormatted: String,
    val tip: String?,
    val winRate: Double,
    val drawRate: Double,
    val lossRate: Double,
    val outcomeMultiplier: Double
)

data class MissingEquipmentItem(
    val data: Int,
    val name: String,
    val hero: String,
    val epic: Boolean
)

object OreEngine {
    private val finishDateFmt = DateTimeFormatter.ofPattern("EEE, MMM d, yyyy", Locale.US)

    val LEAGUE_STAR_BONUS_RATES: Map<String, LeagueRate> = linkedMapOf(
        "legend" to LeagueRate("legend", "Legend League (5000+)", 1100, 65, 2, 5000),
        "electro" to LeagueRate("electro", "Electro League (4600-4999)", 1070, 63, 2, 4600),
        "dragon" to LeagueRate("dragon", "Dragon League (4200-4599)", 1040, 61, 1, 4200),
        "titan" to LeagueRate("titan", "Titan League (3800-4199)", 1010, 58, 1, 3800),
        "pekka" to LeagueRate("pekka", "P.E.K.K.A League (3400-3799)", 950, 55, 1, 3400),
        "golem" to LeagueRate("golem", "Golem League (3000-3399)", 875, 51, 1, 3000),
        "witch" to LeagueRate("witch", "Witch League (2600-2999)", 725, 45, 1, 2600),
        "valkyrie" to LeagueRate("valkyrie", "Valkyrie League (2200-2599)", 625, 39, 1, 2200),
        "wizard" to LeagueRate("wizard", "Wizard League (1800-2199)", 550, 33, 1, 1800),
        "archer" to LeagueRate("archer", "Archer League (1400-1799)", 475, 28, 1, 1400),
        "barbarian" to LeagueRate("barbarian", "Barbarian / Skeleton (<1400)", 375, 23, 0, 0)
    )

    fun mapLeagueNameToKey(name: String?): String? {
        if (name.isNullOrBlank()) return null
        val lower = name.lowercase().trim()
        return when {
            "legend" in lower -> "legend"
            "electro" in lower -> "electro"
            "dragon" in lower -> "dragon"
            "titan" in lower -> "titan"
            "pekka" in lower || "p.e.k.k.a" in lower -> "pekka"
            "golem" in lower -> "golem"
            "witch" in lower -> "witch"
            "valkyrie" in lower -> "valkyrie"
            "wizard" in lower -> "wizard"
            "archer" in lower -> "archer"
            "barbarian" in lower || "skeleton" in lower -> "barbarian"
            else -> null
        }
    }

    fun resolveEffectiveLeague(settingLeague: String?): String {
        val legacyMap = mapOf(
            "titan1" to "electro",
            "titan2" to "dragon",
            "titan3" to "titan",
            "champ1" to "titan",
            "champ2" to "pekka",
            "champ3" to "pekka",
            "master" to "witch",
            "crystal" to "valkyrie",
            "gold" to "barbarian"
        )
        val normalized = settingLeague?.let { legacyMap[it] ?: it }
        if (!normalized.isNullOrBlank() && normalized != "auto") {
            val mapped = mapLeagueNameToKey(normalized) ?: normalized
            if (LEAGUE_STAR_BONUS_RATES.containsKey(mapped)) return mapped
        }
        return "legend"
    }

    fun resolveEquipmentMeta(dataId: Int, catalog: Map<String, EquipmentMeta>): EquipmentMeta {
        return catalog[dataId.toString()] ?: EquipmentMeta("Equipment #$dataId", "Hero", false)
    }

    fun calculateEquipmentUpgradeCosts(
        curLevel: Int,
        targetLevel: Int?,
        isEpic: Boolean,
        costTable: OreCostTable = DefaultGameCatalog.oreCostTable
    ): OreTotals {
        val table = if (isEpic) costTable.epic else costTable.common
        val fromLv = max(0, curLevel)
        val toLv = min(table.maxLevel, targetLevel ?: table.maxLevel)
        var shiny = 0
        var glowy = 0
        var starry = 0
        for (lv in (fromLv + 1)..toLv) {
            shiny += table.shiny.getOrElse(lv) { 0 }
            glowy += table.glowy.getOrElse(lv) { 0 }
            starry += table.starry.getOrElse(lv) { 0 }
        }
        return OreTotals(shiny, glowy, starry)
    }

    fun calculateOrePlan(
        totalsNeeded: OreTotals,
        oreSettings: OreSettings = OreSettings(),
        now: Long = System.currentTimeMillis(),
        assumptions: EconomicAssumptions = EconomicAssumptions()
    ): OrePlan {
        val isAssumedLeague = oreSettings.trophyLeague.isBlank() || oreSettings.trophyLeague == "auto"
        val leagueKey = resolveEffectiveLeague(oreSettings.trophyLeague)
        val leagueRate = LEAGUE_STAR_BONUS_RATES[leagueKey] ?: LEAGUE_STAR_BONUS_RATES.getValue("legend")
        val leagueDisplayName = if (isAssumedLeague) "${leagueRate.name} (assumed)" else leagueRate.name

        val continuousWarsPerWk = assumptions.warsPerWeekContinuous.value
        val cwlActiveDays = assumptions.regularWarDaysPerMonth.cwlDays
        val regularCwDays = assumptions.regularWarDaysPerMonth.value
        val drawRateWeight = assumptions.warDrawRate.value
        val winMult = assumptions.warOutcomeMultipliers.win
        val drawMult = assumptions.warOutcomeMultipliers.draw
        val lossMult = assumptions.warOutcomeMultipliers.loss
        val warBaseShiny = assumptions.warTargetMaxOrePerAttack.shiny * 2.0
        val warBaseGlowy = assumptions.warTargetMaxOrePerAttack.glowy * 2.0
        val warBaseStarry = assumptions.warTargetMaxOrePerAttack.starry * 2.0
        val cwlAttackBaseShiny = assumptions.cwlAttackBase.shiny.toDouble()
        val cwlAttackBaseGlowy = assumptions.cwlAttackBase.glowy.toDouble()
        val cwlAttackBaseStarry = assumptions.cwlAttackBase.starry.toDouble()
        val eventMonthlyShiny = assumptions.monthlyEventOres.shiny.toDouble()
        val eventMonthlyGlowy = assumptions.monthlyEventOres.glowy.toDouble()
        val eventMonthlyStarry = assumptions.monthlyEventOres.starry.toDouble()

        val starDailyShiny = leagueRate.shiny.toDouble()
        val starDailyGlowy = leagueRate.glowy.toDouble()
        val starDailyStarry = leagueRate.starry.toDouble()

        val warsPerDay = when (oreSettings.warFrequency) {
            "always" -> continuousWarsPerWk / 7.0
            "twice" -> 2.0 / 7.0
            "once" -> 1.0 / 7.0
            "none" -> 0.0
            else -> continuousWarsPerWk / 7.0
        }

        val winRate = (oreSettings.warWinRate / 100.0).coerceIn(0.0, 1.0)
        val drawRate = if (oreSettings.warDrawRate != null) {
            (oreSettings.warDrawRate / 100.0).coerceIn(0.0, 1.0 - winRate)
        } else {
            if (winRate >= 1.0) 0.0 else min(0.12, (1.0 - winRate) * (drawRateWeight * 3.5))
        }
        val lossRate = max(0.0, kotlin.math.round((1.0 - winRate - drawRate) * 10000.0) / 10000.0)
        val outcomeMultiplier = (winRate * winMult) + (drawRate * drawMult) + (lossRate * lossMult)

        val cwMonthFactor = if (oreSettings.cwlActive) (regularCwDays / 30.0) else 1.0
        val cwDailyShiny = warsPerDay * (warBaseShiny * outcomeMultiplier) * cwMonthFactor
        val cwDailyGlowy = warsPerDay * (warBaseGlowy * outcomeMultiplier) * cwMonthFactor
        val cwDailyStarry = warsPerDay * (warBaseStarry * outcomeMultiplier) * cwMonthFactor

        val cwlDailyShiny = if (oreSettings.cwlActive) (cwlActiveDays * cwlAttackBaseShiny * outcomeMultiplier / 30.0) else 0.0
        val cwlDailyGlowy = if (oreSettings.cwlActive) (cwlActiveDays * cwlAttackBaseGlowy * outcomeMultiplier / 30.0) else 0.0
        val cwlDailyStarry = if (oreSettings.cwlActive) (cwlActiveDays * cwlAttackBaseStarry * outcomeMultiplier / 30.0) else 0.0

        val raidDailyGlowy = (oreSettings.raidGlowyPacks * 50.0) / 7.0
        val raidDailyStarry = (oreSettings.raidStarryPacks * 5.0) / 7.0
        val raidDailyShiny = (oreSettings.raidShinyPacks * 500.0) / 7.0

        val eventDailyShiny = if (oreSettings.includeEvents) eventMonthlyShiny / 30.0 else 0.0
        val eventDailyGlowy = if (oreSettings.includeEvents) eventMonthlyGlowy / 30.0 else 0.0
        val eventDailyStarry = if (oreSettings.includeEvents) eventMonthlyStarry / 30.0 else 0.0

        val dailyShiny = starDailyShiny + cwDailyShiny + cwlDailyShiny + raidDailyShiny + eventDailyShiny
        val dailyGlowy = starDailyGlowy + cwDailyGlowy + cwlDailyGlowy + raidDailyGlowy + eventDailyGlowy
        val dailyStarry = starDailyStarry + cwDailyStarry + cwlDailyStarry + raidDailyStarry + eventDailyStarry

        val walletShiny = max(0, oreSettings.walletShiny)
        val walletGlowy = max(0, oreSettings.walletGlowy)
        val walletStarry = max(0, oreSettings.walletStarry)

        val netShiny = max(0, totalsNeeded.shiny - walletShiny)
        val netGlowy = max(0, totalsNeeded.glowy - walletGlowy)
        val netStarry = max(0, totalsNeeded.starry - walletStarry)

        val daysShiny = if (netShiny == 0) 0 else if (dailyShiny > 0) ceil(netShiny / dailyShiny).toInt() else 9999
        val daysGlowy = if (netGlowy == 0) 0 else if (dailyGlowy > 0) ceil(netGlowy / dailyGlowy).toInt() else 9999
        val daysStarry = if (netStarry == 0) 0 else if (dailyStarry > 0) ceil(netStarry / dailyStarry).toInt() else 9999

        val maxDays = maxOf(daysShiny, daysGlowy, daysStarry)
        val (bottleneck, bottleneckLabel) = when {
            maxDays == 0 -> "none" to "All Maxed"
            maxDays == daysGlowy -> "glowy" to "Glowy Ore Bottleneck"
            maxDays == daysStarry -> "starry" to "Starry Ore Bottleneck"
            else -> "shiny" to "Shiny Ore Bottleneck"
        }

        val finishMs = if (maxDays > 0) now + maxDays * 86_400_000L else null
        val finishDateFormatted = finishMs?.let {
            Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()).format(finishDateFmt)
        } ?: "Completed"

        var tip: String? = null
        if (bottleneck == "glowy" && oreSettings.raidGlowyPacks == 0) {
            val saved = daysGlowy - ceil(netGlowy / (dailyGlowy + 50.0 / 7.0)).toInt()
            if (saved > 0) tip = "Buying +50 Glowy Ore (1 pack) weekly with Raid Medals saves ~$saved day${if (saved > 1) "s" else ""}."
        } else if (bottleneck == "starry" && oreSettings.raidStarryPacks == 0) {
            val saved = daysStarry - ceil(netStarry / (dailyStarry + 5.0 / 7.0)).toInt()
            if (saved > 0) tip = "Buying +5 Starry Ore (1 pack) weekly with Raid Medals finishes ~$saved day${if (saved > 1) "s" else ""} faster."
        } else if (bottleneck == "shiny" && oreSettings.raidShinyPacks == 0) {
            val saved = daysShiny - ceil(netShiny / (dailyShiny + 500.0 / 7.0)).toInt()
            if (saved > 0) tip = "Buying +500 Shiny Ore (1 pack) weekly with Raid Medals saves ~$saved day${if (saved > 1) "s" else ""}."
        } else if (isAssumedLeague && maxDays > 0) {
            tip = "Forecast assumes Legend League (+1,100 Shiny / +65 Glowy / +2 Starry daily). Adjust in Ore Variables below if needed."
        }

        return OrePlan(
            leagueKey = leagueKey,
            leagueName = leagueDisplayName,
            isAssumedLeague = isAssumedLeague,
            dailyShiny = dailyShiny,
            dailyGlowy = dailyGlowy,
            dailyStarry = dailyStarry,
            netShiny = netShiny,
            netGlowy = netGlowy,
            netStarry = netStarry,
            walletShiny = walletShiny,
            walletGlowy = walletGlowy,
            walletStarry = walletStarry,
            daysShiny = daysShiny,
            daysGlowy = daysGlowy,
            daysStarry = daysStarry,
            maxDays = maxDays,
            bottleneck = bottleneck,
            bottleneckLabel = bottleneckLabel,
            finishMs = finishMs,
            finishDateFormatted = finishDateFormatted,
            tip = tip,
            winRate = winRate,
            drawRate = drawRate,
            lossRate = lossRate,
            outcomeMultiplier = outcomeMultiplier
        )
    }

    fun getMissingEquipment(
        snapshotEquipment: List<SnapshotItem>,
        catalog: Map<String, EquipmentMeta>
    ): List<MissingEquipmentItem> {
        val ownedIds = snapshotEquipment.map { it.data }.toSet()
        val heroOrder = mapOf("King" to 1, "Queen" to 2, "Warden" to 3, "RC" to 4, "Prince" to 5, "Duke" to 6)
        return catalog.entries
            .mapNotNull { (idStr, meta) ->
                val id = idStr.toIntOrNull() ?: return@mapNotNull null
                if (id in ownedIds) null else MissingEquipmentItem(id, meta.name, meta.hero, meta.epic)
            }
            .sortedWith(
                compareBy<MissingEquipmentItem>({ heroOrder[it.hero] ?: 99 }, { !it.epic }, { it.name })
            )
    }
}
