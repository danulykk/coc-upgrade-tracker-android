package com.danulykk.coctracker.ui

import com.danulykk.coctracker.domain.AppSettings
import com.danulykk.coctracker.domain.AppState
import com.danulykk.coctracker.domain.DefaultGameCatalog
import com.danulykk.coctracker.domain.EquipmentMeta
import com.danulykk.coctracker.domain.GameData
import com.danulykk.coctracker.domain.HelperCooldowns
import com.danulykk.coctracker.domain.HelperSim
import com.danulykk.coctracker.domain.OreSettings
import com.danulykk.coctracker.domain.SnapshotItem
import com.danulykk.coctracker.domain.UpgradeSlot
import com.danulykk.coctracker.domain.VillageSnapshot

/**
 * Deterministic TH19 sample data for Jetpack Compose @Preview rendering.
 */
internal object PreviewSampleData {
    const val NOW_MS: Long = 1_795_000_000_000L
    private const val H: Long = HelperSim.HOUR_MS

    val gameData = GameData(
        cocIdMap = DefaultGameCatalog.fallbackCocIdMap + mapOf(
            "1000009" to "Archer Tower",
            "1000010" to "Walls",
            "1000014" to "Clan Castle",
            "1000015" to "Builder's Hut",
            "28000000" to "Barbarian King",
            "28000001" to "Archer Queen",
            "4000005" to "Balloon",
            "73000002" to "Unicorn"
        ),
        equipmentCatalog = mapOf(
            "90000020" to EquipmentMeta("Giant Gauntlet", "King", epic = true),
            "90000022" to EquipmentMeta("Frozen Arrow", "Queen", epic = true),
            "90000032" to EquipmentMeta("Electro Boots", "RC", epic = true),
            "90000001" to EquipmentMeta("Rage Vial", "King", epic = false),
            "90000006" to EquipmentMeta("Eternal Tome", "Warden", epic = false)
        ),
        th18MaxCaps = mapOf(
            "1000001" to 19,
            "1000009" to 21,
            "1000010" to 19,
            "1000105" to 1,
            "1000106" to 2,
            "1000107" to 2,
            "1000108" to 2,
            "28000000" to 115,
            "28000001" to 115,
            "4000005" to 14,
            "73000002" to 15
        ),
        upgradeDurationsDays = mapOf(
            "1000106" to 12.0,
            "1000107" to 14.0,
            "1000108" to 13.0,
            "28000000" to 8.0,
            "28000001" to 8.0
        )
    )

    val sampleState = AppState(
        settings = AppSettings(
            discount = 20,
            apprenticeHours = 8,
            assistantHours = 12,
            alchemistLevel = 7,
            prospectorLevel = 3,
            playerTag = "#TH19PIXEL",
            priorityEquipIds = listOf(90000032),
            oreSettings = OreSettings(
                trophyLeague = "legend",
                warFrequency = "always",
                warWinRate = 10,
                warDrawRate = 90,
                cwlActive = true,
                raidGlowyPacks = 1,
                raidStarryPacks = 1,
                walletShiny = 14_500,
                walletGlowy = 1_100,
                walletStarry = 140
            )
        ),
        updatedAt = NOW_MS,
        helperCooldowns = HelperCooldowns(
            hut = NOW_MS + 9 * H,
            apprentice = NOW_MS + 4 * H,
            assistant = NOW_MS + 9 * H,
            alchemist = 0L,
            prospector = NOW_MS + 6 * H,
            builderCooldown = NOW_MS + 4 * H,
            labCooldown = NOW_MS + 9 * H
        ),
        slotsData = mapOf(
            0 to UpgradeSlot(
                id = 0,
                name = "Firecracker Tower (Lv 2)",
                baseName = "Firecracker Tower",
                dataId = 1000108,
                lvl = 1,
                category = "builder",
                slotTitle = "Builder 1",
                finishTime = NOW_MS + 38 * H,
                autoHelper = true,
                autoOnce = false,
                autoStartMs = NOW_MS,
                autoInitialWorkMs = 38 * H,
                autoInitCooldownMs = 4 * H,
                autoBonusHours = 8
            ),
            1 to UpgradeSlot(
                id = 1,
                name = "Spiky Tower (Lv 2)",
                baseName = "Spiky Tower",
                dataId = 1000107,
                lvl = 1,
                category = "builder",
                slotTitle = "Builder 2",
                finishTime = NOW_MS + 39 * H
            ),
            2 to UpgradeSlot(
                id = 2,
                name = "Squad Barracks (Lv 2)",
                baseName = "Squad Barracks",
                dataId = 1000106,
                lvl = 1,
                category = "builder",
                slotTitle = "Builder 3",
                finishTime = NOW_MS + 76 * H
            ),
            3 to UpgradeSlot(
                id = 3,
                name = "Barbarian King (Lv 115)",
                baseName = "Barbarian King",
                dataId = 28000000,
                lvl = 114,
                category = "builder",
                slotTitle = "Builder 4",
                finishTime = NOW_MS - 300_000L
            ),
            7 to UpgradeSlot(
                id = 7,
                name = "Balloon (Lv 14)",
                baseName = "Balloon",
                dataId = 4000005,
                lvl = 13,
                category = "lab",
                slotTitle = "Lab Researcher",
                finishTime = NOW_MS + 112 * H,
                autoHelper = true,
                autoOnce = false,
                autoStartMs = NOW_MS,
                autoInitialWorkMs = 112 * H,
                autoInitCooldownMs = 9 * H,
                autoBonusHours = 12
            ),
            9 to UpgradeSlot(
                id = 9,
                name = "Unicorn (Lv 15)",
                baseName = "Unicorn",
                dataId = 73000002,
                lvl = 14,
                category = "pet",
                slotTitle = "Pet House",
                finishTime = NOW_MS + 64 * H,
                autoHelper = false
            )
        ),
        villageSnapshot = VillageSnapshot(
            importedAt = NOW_MS,
            buildings = listOf(
                SnapshotItem(1000001, lvl = 19, cnt = 1),
                SnapshotItem(1000105, lvl = 1, cnt = 1),
                SnapshotItem(1000106, lvl = 1, cnt = 1),
                SnapshotItem(1000107, lvl = 1, cnt = 2),
                SnapshotItem(1000108, lvl = 1, cnt = 2),
                SnapshotItem(1000009, lvl = 21, cnt = 4),
                SnapshotItem(1000010, lvl = 18, cnt = 125),
                SnapshotItem(1000010, lvl = 19, cnt = 200)
            ),
            heroes = listOf(
                SnapshotItem(28000000, lvl = 114, cnt = 1),
                SnapshotItem(28000001, lvl = 115, cnt = 1)
            ),
            units = listOf(
                SnapshotItem(4000005, lvl = 13, cnt = 1)
            ),
            pets = listOf(
                SnapshotItem(73000002, lvl = 14, cnt = 1)
            ),
            equipment = listOf(
                SnapshotItem(90000020, lvl = 24, cnt = 1),
                SnapshotItem(90000022, lvl = 21, cnt = 1),
                SnapshotItem(90000032, lvl = 18, cnt = 1),
                SnapshotItem(90000001, lvl = 18, cnt = 1),
                SnapshotItem(90000006, lvl = 18, cnt = 1)
            )
        )
    )
}
