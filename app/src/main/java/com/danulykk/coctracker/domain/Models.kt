package com.danulykk.coctracker.domain

import kotlinx.serialization.Serializable

@Serializable
data class SlotDefinition(
    val id: Int,
    val name: String,
    val category: String,
    val style: String
)

@Serializable
data class EquipmentMeta(
    val name: String,
    val hero: String,
    val epic: Boolean = false
)

@Serializable
data class OreRarityCost(
    val maxLevel: Int,
    val shiny: List<Int>,
    val glowy: List<Int>,
    val starry: List<Int>
)

@Serializable
data class OreCostTable(
    val common: OreRarityCost,
    val epic: OreRarityCost
)

@Serializable
data class NumericAssumption(
    val value: Double,
    val source: String = "",
    val description: String = ""
)

@Serializable
data class RegularWarDaysAssumption(
    val value: Double = 23.0,
    val cwlDays: Double = 7.0,
    val ratio: String = "23/30",
    val source: String = "",
    val description: String = ""
)

@Serializable
data class WarOutcomeMultipliers(
    val win: Double = 1.0,
    val draw: Double = 0.75,
    val loss: Double = 0.50,
    val source: String = ""
)

@Serializable
data class OreRewardBundle(
    val shiny: Int,
    val glowy: Int,
    val starry: Int,
    val source: String = ""
)

@Serializable
data class EconomicAssumptions(
    val asOf: String = "November 2026",
    val source: String = "Supercell Official CoC TH19 Mechanics & War Economy",
    val warsPerWeekContinuous: NumericAssumption = NumericAssumption(3.5),
    val regularWarDaysPerMonth: RegularWarDaysAssumption = RegularWarDaysAssumption(),
    val warDrawRate: NumericAssumption = NumericAssumption(0.10),
    val warOutcomeMultipliers: WarOutcomeMultipliers = WarOutcomeMultipliers(),
    val warTargetMaxOrePerAttack: OreRewardBundle = OreRewardBundle(1110, 39, 6),
    val cwlAttackBase: OreRewardBundle = OreRewardBundle(2220, 78, 12),
    val monthlyEventOres: OreRewardBundle = OreRewardBundle(3000, 350, 50)
)

@Serializable
data class GameData(
    val gameVersion: String = "TH19 (Nov 2026)",
    val slotDefinitions: List<SlotDefinition> = DefaultGameCatalog.slotDefinitions,
    val heroNamesList: List<String> = DefaultGameCatalog.heroNamesList,
    val cocIdMap: Map<String, String> = DefaultGameCatalog.fallbackCocIdMap,
    val equipmentCatalog: Map<String, EquipmentMeta> = emptyMap(),
    val oreCostTable: OreCostTable = DefaultGameCatalog.oreCostTable,
    val th18MaxCaps: Map<String, Int> = emptyMap(),
    val upgradeDurationsDays: Map<String, Double> = emptyMap(),
    val economicAssumptions: EconomicAssumptions = EconomicAssumptions()
) {
    fun resolveName(dataId: Int, fallbackCategory: String = "Item"): String {
        val key = dataId.toString()
        return cocIdMap[key]
            ?: DefaultGameCatalog.fallbackCocIdMap[key]
            ?: "$fallbackCategory #$dataId"
    }
}

@Serializable
data class OreSettings(
    val trophyLeague: String = "auto",
    val warFrequency: String = "always",
    val warWinRate: Int = 75,
    val warDrawRate: Int? = null,
    val cwlActive: Boolean = true,
    val raidShinyPacks: Int = 0,
    val raidGlowyPacks: Int = 1,
    val raidStarryPacks: Int = 1,
    val includeEvents: Boolean = true,
    val walletShiny: Int = 0,
    val walletGlowy: Int = 0,
    val walletStarry: Int = 0
)

@Serializable
data class AppSettings(
    val discount: Int = 20,
    val apprenticeHours: Int = 8,
    val assistantHours: Int = 12,
    val alchemistLevel: Int = 1,
    val prospectorLevel: Int = 0,
    val playerTag: String = "",
    val notifyUpgrades: Boolean = true,
    val notifyHelpers: Boolean = true,
    val notifyNightAlerts: Boolean = true,
    val priorityOnlyOres: Boolean = false,
    val priorityEquipIds: List<Int> = emptyList(),
    val oreSettings: OreSettings = OreSettings()
)

@Serializable
data class HelperCooldowns(
    val hut: Long = 0L,
    val apprentice: Long = 0L,
    val assistant: Long = 0L,
    val alchemist: Long = 0L,
    val prospector: Long = 0L,
    val builderCooldown: Long = 0L,
    val labCooldown: Long = 0L
)

@Serializable
data class UpgradeSlot(
    val id: Int = 0,
    val name: String,
    val baseName: String = name,
    val dataId: Int? = null,
    val lvl: Int? = null,
    val category: String = "builder",
    val slotTitle: String = "",
    val finishTime: Long,
    val autoHelper: Boolean = false,
    val autoOnce: Boolean = false,
    val autoStartMs: Long = 0L,
    val autoInitialWorkMs: Long = 0L,
    val autoInitCooldownMs: Long = 0L,
    val autoBonusHours: Int = 8,
    val autoShifts: Int = 0,
    val autoSavedMs: Long = 0L
)

@Serializable
data class SnapshotItem(
    val data: Int,
    val lvl: Int = 0,
    val cnt: Int = 1
)

@Serializable
data class VillageSnapshot(
    val importedAt: Long = 0L,
    val buildings: List<SnapshotItem> = emptyList(),
    val traps: List<SnapshotItem> = emptyList(),
    val heroes: List<SnapshotItem> = emptyList(),
    val guardians: List<SnapshotItem> = emptyList(),
    val units: List<SnapshotItem> = emptyList(),
    val spells: List<SnapshotItem> = emptyList(),
    val siegeMachines: List<SnapshotItem> = emptyList(),
    val pets: List<SnapshotItem> = emptyList(),
    val equipment: List<SnapshotItem> = emptyList()
)

@Serializable
data class AppState(
    val settings: AppSettings = AppSettings(),
    val updatedAt: Long = 0L,
    val helperCooldowns: HelperCooldowns = HelperCooldowns(),
    val slotsData: Map<Int, UpgradeSlot> = emptyMap(),
    val villageSnapshot: VillageSnapshot? = null
)

object DefaultGameCatalog {
    val slotDefinitions = listOf(
        SlotDefinition(0, "Builder 1", "builder", "type-builder"),
        SlotDefinition(1, "Builder 2", "builder", "type-builder"),
        SlotDefinition(2, "Builder 3", "builder", "type-builder"),
        SlotDefinition(3, "Builder 4", "builder", "type-builder"),
        SlotDefinition(4, "Builder 5", "builder", "type-builder"),
        SlotDefinition(5, "Builder 6", "builder", "type-builder"),
        SlotDefinition(6, "Goblin Builder", "builder", "type-goblin"),
        SlotDefinition(7, "Lab Researcher", "lab", "type-lab"),
        SlotDefinition(8, "Goblin Researcher", "lab", "type-goblin"),
        SlotDefinition(9, "Pet House", "pet", "type-pet")
    )

    val heroNamesList = listOf(
        "Barbarian King",
        "Archer Queen",
        "Minion Prince",
        "Grand Warden",
        "Royal Champion",
        "Dragon Duke"
    )

    val fallbackCocIdMap = mapOf(
        "1000001" to "Town Hall",
        "1000105" to "Guardian Shrine",
        "1000106" to "Squad Barracks",
        "1000107" to "Spiky Tower",
        "1000108" to "Firecracker Tower",
        "119000000" to "Wizard Hall",
        "119000001" to "Archer Hall",
        "119000002" to "Barbarian Hall",
        "26000153" to "Heroic Spell",
        "4000195" to "Barch Squad",
        "4000196" to "Giant Wizard Squad",
        "4000197" to "Wall Breaker Squad",
        "4000198" to "Minion Squad",
        "4000199" to "Balloon Squad",
        "4000200" to "Golem Witch Squad",
        "4000201" to "Hog Rider Squad",
        "4000202" to "Miner Squad",
        "4000203" to "Healer Squad",
        "4000204" to "P.E.K.K.A Titan Squad",
        "4000205" to "Dragons Squad",
        "4000206" to "Baby Dragon Squad",
        "93000003" to "Prospector"
    )

    val oreCostTable = OreCostTable(
        common = OreRarityCost(
            maxLevel = 18,
            shiny = listOf(0, 0, 120, 240, 400, 600, 840, 1120, 1440, 1800, 1900, 2000, 2100, 2200, 2300, 2400, 2500, 2600, 2700),
            glowy = listOf(0, 0, 0, 20, 0, 0, 100, 0, 0, 200, 0, 0, 400, 0, 0, 600, 0, 0, 600),
            starry = List(19) { 0 }
        ),
        epic = OreRarityCost(
            maxLevel = 27,
            shiny = listOf(0, 0, 120, 240, 400, 600, 840, 1120, 1440, 1800, 1900, 2000, 2100, 2200, 2300, 2400, 2500, 2600, 2700, 2800, 2900, 3000, 3100, 3200, 3300, 3400, 3500, 3600),
            glowy = listOf(0, 0, 0, 20, 0, 0, 100, 0, 0, 200, 0, 0, 400, 0, 0, 600, 0, 0, 600, 0, 0, 600, 0, 0, 600, 0, 0, 600),
            starry = listOf(0, 0, 0, 0, 0, 0, 0, 0, 0, 10, 0, 0, 20, 0, 0, 30, 0, 0, 50, 0, 0, 100, 0, 0, 120, 0, 0, 150)
        )
    )
}
