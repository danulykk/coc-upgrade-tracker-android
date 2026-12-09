package com.danulykk.coctracker.domain

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class DomainEngineTest {

    private val testGameData = GameData(
        cocIdMap = DefaultGameCatalog.fallbackCocIdMap + mapOf(
            "1000009" to "Archer Tower",
            "1000010" to "Walls",
            "1000014" to "Clan Castle",
            "1000015" to "Builder's Hut",
            "1000071" to "Hero Hall",
            "28000000" to "Barbarian King",
            "4000005" to "Balloon",
            "73000002" to "Unicorn"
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
            "4000005" to 14
        ),
        upgradeDurationsDays = mapOf(
            "1000106" to 12.0,
            "1000107" to 14.0,
            "1000108" to 13.0,
            "28000000" to 8.0
        )
    )

    @Test
    fun helperSim_autoHelperSavesHoursCorrectly() {
        val workMs = 48L * HelperSim.HOUR_MS
        val res = HelperSim.simulateAutoHelper(workMs, bonusHoursPerShift = 8, initialCooldownMs = 0L)
        assertTrue("Auto helper should perform at least 1 shift", res.shifts >= 1)
        assertTrue("Auto helper should save positive time", res.savedMs > 0L)
        assertEquals(workMs - res.savedMs, res.realDurationMs)
    }

    @Test
    fun helperSim_noPrematureDeductionWhileCooldownActive() {
        val now = 1_700_000_000_000L
        val cdMs = 6L * HelperSim.HOUR_MS
        val initialWorkMs = 48L * HelperSim.HOUR_MS

        val state = AppState(
            settings = AppSettings(apprenticeHours = 8),
            helperCooldowns = HelperCooldowns(apprentice = now + cdMs),
            slotsData = mapOf(
                0 to UpgradeSlot(
                    id = 0,
                    name = "Firecracker Tower (Lv 2)",
                    baseName = "Firecracker Tower",
                    category = "builder",
                    finishTime = now + initialWorkMs
                )
            )
        )

        val assigned = VillageImporter.toggleAutoHelper(state, slotId = 0, isOnce = false, now = now)
        val slot = assigned.slotsData[0]!!

        // STRICT INVARIANT: While CD > 0, finishTime MUST stay 1:1 with in-game timer
        assertTrue(slot.autoHelper)
        assertEquals(0, slot.autoShifts)
        assertEquals(0L, slot.autoSavedMs)
        assertEquals(now + initialWorkMs, slot.finishTime)

        // Advance time to right after CD expires -> deferred shift applies
        val afterCd = now + cdMs + 60_000L
        val (changed, advancedState) = VillageImporter.advanceAllDeferredSlots(assigned, afterCd)
        assertTrue("Deferred auto-helper should apply once CD expires", changed)
        val shiftedSlot = advancedState.slotsData[0]!!
        assertTrue("Shifts should now be > 0", shiftedSlot.autoShifts > 0)
        assertTrue("Finish time should move earlier", shiftedSlot.finishTime < now + initialWorkMs)
    }

    @Test
    fun importer_isolatesAllFourHelperCooldownsAndProspectorVsAlchemist() {
        val now = 1_760_000_000_000L
        val tsSec = now / 1000L
        val rawJson = """
            {
              "tag": "#TH19TEST",
              "timestamp": $tsSec,
              "buildings": [
                {"data": 1000001, "lvl": 19},
                {"data": 1000105, "lvl": 0},
                {"data": 1000106, "lvl": 1, "timer": 86400},
                {"data": 1000107, "lvl": 1, "timer": 172800},
                {"data": 1000108, "lvl": 1, "timer": 259200}
              ],
              "units": [
                {"data": 4000005, "lvl": 13, "timer": 200000}
              ],
              "pets": [
                {"data": 73000002, "lvl": 10, "timer": 100000}
              ],
              "helpers": [
                {"data": 93000000, "lvl": 8, "helper_cooldown": 3600},
                {"data": 93000001, "lvl": 12, "helper_cooldown": 7200},
                {"data": 93000002, "lvl": 7, "helper_cooldown": 10800},
                {"data": 93000003, "lvl": 3, "helper_cooldown": 14400}
              ]
            }
        """.trimIndent()

        val result = VillageImporter.parseAndApplyVillageJson(rawJson, AppState(), testGameData, now)

        // Isolated levels: Prospector MUST NOT overwrite Alchemist
        assertEquals(8, result.settings.apprenticeHours)
        assertEquals(12, result.settings.assistantHours)
        assertEquals(7, result.settings.alchemistLevel)
        assertEquals(3, result.settings.prospectorLevel)

        // Isolated cooldowns
        assertEquals(now + 3_600_000L, HelperSim.getHelperReadyAt(result, "builder", now))
        assertEquals(now + 7_200_000L, HelperSim.getHelperReadyAt(result, "lab", now))
        assertEquals(now + 10_800_000L, HelperSim.getHelperReadyAt(result, "alchemist", now))
        assertEquals(now + 14_400_000L, HelperSim.getHelperReadyAt(result, "prospector", now))

        // TH19 building names resolved cleanly
        val builderNames = (0..5).mapNotNull { result.slotsData[it]?.name }
        assertTrue(builderNames.contains("Squad Barracks (Lv 2)"))
        assertTrue(builderNames.contains("Spiky Tower (Lv 2)"))
        assertTrue(builderNames.contains("Firecracker Tower (Lv 2)"))

        // STRICT INVARIANT: Lab Slot #7 auto-assigned, Pet House Slot #9 never assigned
        val labSlot = result.slotsData[7]
        assertNotNull(labSlot)
        assertTrue("Lab Slot #7 must always auto-assign Lab Assistant", labSlot!!.autoHelper)
        assertEquals("Balloon (Lv 14)", labSlot.name)

        val petSlot = result.slotsData[9]
        assertNotNull(petSlot)
        assertFalse("Pet House Slot #9 must NEVER have autoHelper", petSlot!!.autoHelper)

        // Attempting to toggle helper on Pet House Slot #9 must be rejected
        val afterPetToggle = VillageImporter.toggleAutoHelper(result, slotId = 9, isOnce = false, now = now)
        assertFalse(afterPetToggle.slotsData[9]!!.autoHelper)
    }

    @Test
    fun importer_selfHealsLegacyNumericFallbackSlotNames() {
        val state = AppState(
            slotsData = mapOf(
                0 to UpgradeSlot(
                    id = 0,
                    name = "Building #1000106 (Lv 2)",
                    baseName = "Building #1000106",
                    finishTime = System.currentTimeMillis() + 50_000L
                )
            )
        )
        val healed = VillageImporter.sanitizeState(state, testGameData)
        assertEquals("Squad Barracks (Lv 2)", healed.slotsData[0]?.name)
        assertEquals("Squad Barracks", healed.slotsData[0]?.baseName)
    }

    @Test
    fun oreEngine_topTh19ClanPresetAndStashDeduction() {
        val needed = OreTotals(shiny = 20_000, glowy = 1_500, starry = 250)
        val settings = OreSettings(
            trophyLeague = "legend",
            warFrequency = "always",
            warWinRate = 10,
            warDrawRate = 90,
            cwlActive = true,
            raidGlowyPacks = 1,
            raidStarryPacks = 1,
            walletShiny = 5_000,
            walletGlowy = 300,
            walletStarry = 50
        )
        val plan = OreEngine.calculateOrePlan(needed, settings, now = 1_760_000_000_000L)

        // 10% win (1.0) + 90% draw (0.75) = 0.775
        assertEquals(0.775, plan.outcomeMultiplier, 0.0001)
        assertEquals(15_000, plan.netShiny)
        assertEquals(1_200, plan.netGlowy)
        assertEquals(200, plan.netStarry)
        assertTrue(plan.maxDays > 0)
        assertTrue(plan.bottleneck in listOf("shiny", "glowy", "starry"))
    }

    @Test
    fun analytics_upgradingBadgeCapAndSpilloverAndInstantGuardianShrine() {
        val now = 1_760_000_000_000L
        val snap = VillageSnapshot(
            buildings = listOf(
                SnapshotItem(data = 1000105, lvl = 0, cnt = 1), // Guardian Shrine instant lv1
                SnapshotItem(data = 1000108, lvl = 0, cnt = 1), // Firecracker Tower lv0 (cnt 1)
                SnapshotItem(data = 1000108, lvl = 1, cnt = 1)  // Firecracker Tower lv1 (cnt 1)
            )
        )
        // Two manual builder slots without (Lv X) suffix for Firecracker Tower -> should cap at 1 on first row and spill 1 to second row
        val slots = mapOf(
            0 to UpgradeSlot(0, "Firecracker Tower", "Firecracker Tower", finishTime = now + 100_000L),
            1 to UpgradeSlot(1, "Firecracker Tower", "Firecracker Tower", finishTime = now + 200_000L)
        )

        val items = VillageAnalytics.getCategoryItems("structures", snap, testGameData, slots, now)
        // Guardian Shrine normalized to lv 1 == cap 1 -> not in unfinished list
        assertFalse(items.any { it.dataId == 1000105 })

        val fcRows = items.filter { it.dataId == 1000108 }
        assertEquals(2, fcRows.size)
        assertEquals(1, fcRows[0].upgradingCount)
        assertEquals(1, fcRows[1].upgradingCount)
    }

    @Test
    fun spriteResolver_resolvesTh19SpritesAndNullOverrides() {
        assertEquals("file:///android_asset/sprites/firecracker-tower.png", SpriteResolver.resolveAssetUri("Firecracker Tower (Lv 2)"))
        assertEquals("file:///android_asset/sprites/spiky-tower.png", SpriteResolver.resolveAssetUri("Spiky Tower (Lv 1)"))
        assertEquals("file:///android_asset/sprites/guardian-shrine.png", SpriteResolver.resolveAssetUri("Guardian Shrine"))
        assertEquals("file:///android_asset/sprites/squad-barracks.png", SpriteResolver.resolveAssetUri("Squad Barracks (Lv 2)"))
        assertEquals("file:///android_asset/sprites/heroic-spell.png", SpriteResolver.resolveAssetUri("Heroic Spell (Lv 1)"))
        assertNull("Super Wizard Tower must stay null to avoid Wizard Tower collision", SpriteResolver.resolveAssetUri("Super Wizard Tower"))
        assertNull("Meteor Golem must stay null to avoid Golem collision", SpriteResolver.resolveAssetUri("Meteor Golem"))
    }

    @Test
    fun bundledAssets_gamedataAndSpritesAreSelfContainedAndValid() {
        val gameDataFile = File("src/main/assets/gamedata.json")
        assertTrue("Bundled assets/gamedata.json must exist", gameDataFile.exists())

        val json = Json { ignoreUnknownKeys = true; isLenient = true }
        val parsed = json.decodeFromString<GameData>(gameDataFile.readText())
        assertTrue("slotDefinitions should contain 10 slots", parsed.slotDefinitions.size == 10)
        assertEquals("Guardian Shrine", parsed.cocIdMap["1000105"])
        assertEquals("Squad Barracks", parsed.cocIdMap["1000106"])
        assertEquals("Spiky Tower", parsed.cocIdMap["1000107"])
        assertEquals("Firecracker Tower", parsed.cocIdMap["1000108"])
        assertTrue("Equipment catalog should be populated", parsed.equipmentCatalog.size >= 25)

        val spritesDir = File("src/main/assets/sprites")
        assertTrue("Bundled assets/sprites directory must exist", spritesDir.isDirectory)
        val spriteFiles = spritesDir.listFiles { f -> f.isFile && f.extension == "png" } ?: emptyArray()
        assertTrue("Expected at least 128 bundled PNG sprites, found ${spriteFiles.size}", spriteFiles.size >= 128)
        assertTrue(File(spritesDir, "firecracker-tower.png").exists())
        assertTrue(File(spritesDir, "spiky-tower.png").exists())
        assertTrue(File(spritesDir, "squad-barracks.png").exists())
        assertTrue(File(spritesDir, "guardian-shrine.png").exists())
    }

    @Test
    fun sanitizeState_enforcesLabAutoAndStripsPetHouseHelper() {
        val now = 1_760_000_000_000L
        val corrupted = AppState(
            settings = AppSettings(assistantHours = 12),
            slotsData = mapOf(
                7 to UpgradeSlot(
                    id = 7,
                    name = "Balloon (Lv 14)",
                    baseName = "Balloon",
                    category = "lab",
                    finishTime = now + 24L * HelperSim.HOUR_MS,
                    autoHelper = false
                ),
                9 to UpgradeSlot(
                    id = 9,
                    name = "Unicorn (Lv 15)",
                    baseName = "Unicorn",
                    category = "pet",
                    finishTime = now + 24L * HelperSim.HOUR_MS,
                    autoHelper = true,
                    autoShifts = 2
                )
            )
        )

        val sanitized = VillageImporter.sanitizeState(corrupted, testGameData, now)
        assertTrue("Lab Slot #7 must always be auto-assigned when active", sanitized.slotsData[7]!!.autoHelper)
        assertFalse("Lab Slot #7 must never be in Once mode", sanitized.slotsData[7]!!.autoOnce)
        assertFalse("Pet House Slot #9 must NEVER keep autoHelper", sanitized.slotsData[9]!!.autoHelper)
        assertEquals(0, sanitized.slotsData[9]!!.autoShifts)

        // Strict guard: toggleAutoHelper must never disable Lab Slot #7 or switch it to Once mode
        val afterLabToggleOff = VillageImporter.toggleAutoHelper(sanitized, slotId = 7, isOnce = false, now = now)
        assertTrue("Lab Slot #7 must remain auto-assigned", afterLabToggleOff.slotsData[7]!!.autoHelper)
        assertFalse("Lab Slot #7 must remain Auto (not Once)", afterLabToggleOff.slotsData[7]!!.autoOnce)

        val afterLabToggleOnce = VillageImporter.toggleAutoHelper(sanitized, slotId = 7, isOnce = true, now = now)
        assertTrue("Lab Slot #7 must remain auto-assigned", afterLabToggleOnce.slotsData[7]!!.autoHelper)
        assertFalse("Lab Slot #7 must reject Once mode", afterLabToggleOnce.slotsData[7]!!.autoOnce)

        // sanitizeState must also normalize autoOnce=true on an already-initialized Lab Slot #7
        val labOnceCorrupted = sanitized.copy(
            slotsData = sanitized.slotsData + (7 to sanitized.slotsData[7]!!.copy(autoOnce = true))
        )
        val reSanitized = VillageImporter.sanitizeState(labOnceCorrupted, testGameData, now)
        assertFalse("sanitizeState must force autoOnce=false on Lab Slot #7", reSanitized.slotsData[7]!!.autoOnce)
    }

    @Test
    fun spriteResolver_everyReferencedSpriteFileExistsInBundledAssets() {
        val spritesDir = File("src/main/assets/sprites")
        assertTrue("Bundled assets/sprites directory must exist", spritesDir.isDirectory)

        val referenced = SpriteResolver.allReferencedFilenames()
        assertTrue("SpriteResolver should reference at least 120 sprites", referenced.size >= 120)

        val missing = referenced.filter { !File(spritesDir, it).isFile }
        assertTrue("Missing bundled sprite files referenced by SpriteResolver: $missing", missing.isEmpty())
    }

    @Test
    fun importer_rejectsMalformedJsonAndDetectsVillageExportsAccurately() {
        assertFalse(VillageImporter.looksLikeVillageExport(null))
        assertFalse(VillageImporter.looksLikeVillageExport(""))
        assertFalse(VillageImporter.looksLikeVillageExport("{\"hello\":\"world\"}"))
        assertTrue(VillageImporter.looksLikeVillageExport("""{"tag":"#ABC","buildings":[{"data":1000001,"lvl":19}]}"""))

        var threwOnEmptyBuildings = false
        try {
            VillageImporter.parseAndApplyVillageJson("""{"buildings":[]}""", AppState(), testGameData)
        } catch (_: IllegalArgumentException) {
            threwOnEmptyBuildings = true
        }
        assertTrue("Empty buildings array should throw IllegalArgumentException", threwOnEmptyBuildings)
    }

    @Test
    fun toggleApprentice_keepsOtherHelperCooldownsIsolated() {
        val now = 1_760_000_000_000L
        val labCd = now + 5L * HelperSim.HOUR_MS
        val alcCd = now + 7L * HelperSim.HOUR_MS
        val proCd = now + 9L * HelperSim.HOUR_MS

        val state = AppState(
            settings = AppSettings(apprenticeHours = 8),
            helperCooldowns = HelperCooldowns(
                apprentice = 0L,
                assistant = labCd,
                labCooldown = labCd,
                alchemist = alcCd,
                prospector = proCd
            ),
            slotsData = mapOf(
                0 to UpgradeSlot(
                    id = 0,
                    name = "Spiky Tower (Lv 2)",
                    baseName = "Spiky Tower",
                    category = "builder",
                    finishTime = now + 72L * HelperSim.HOUR_MS
                )
            )
        )

        val updated = VillageImporter.toggleAutoHelper(state, slotId = 0, isOnce = false, now = now)
        assertEquals(now + 23L * HelperSim.HOUR_MS, updated.helperCooldowns.apprentice)
        assertEquals(labCd, updated.helperCooldowns.assistant)
        assertEquals(labCd, updated.helperCooldowns.labCooldown)
        assertEquals(alcCd, updated.helperCooldowns.alchemist)
        assertEquals(proCd, updated.helperCooldowns.prospector)
    }

    @Test
    fun timelineAnalyzer_detectsResourceClashesUnderTwoHours() {
        val now = 1_760_000_000_000L
        val slots = mapOf(
            0 to UpgradeSlot(0, "Firecracker Tower (Lv 2)", "Firecracker Tower", category = "builder", finishTime = now + 20L * HelperSim.HOUR_MS),
            1 to UpgradeSlot(1, "Spiky Tower (Lv 2)", "Spiky Tower", category = "builder", finishTime = now + 21L * HelperSim.HOUR_MS),
            2 to UpgradeSlot(2, "Squad Barracks (Lv 2)", "Squad Barracks", category = "builder", finishTime = now + 48L * HelperSim.HOUR_MS)
        )

        val analysis = TimelineAnalyzer.analyze(slots, DefaultGameCatalog.slotDefinitions, AppSettings(apprenticeHours = 8), now)
        assertEquals(3, analysis.activeCount)
        assertEquals(1, analysis.clashes.size)
        assertNotNull(analysis.advice)
        assertTrue(0 in analysis.clashingIds && 1 in analysis.clashingIds)
        assertFalse(2 in analysis.clashingIds)
    }

    @Test
    fun recommender_handlesMissingSnapshotAndRanksUnmaxedTh19Targets() {
        val now = 1_760_000_000_000L
        val emptyResult = UpgradeRecommender.getRecommendations(AppState(), testGameData, now)
        assertEquals("no_snapshot", emptyResult.status)
        assertTrue(emptyResult.recommendations.isEmpty())

        val populated = AppState(
            settings = AppSettings(discount = 20),
            villageSnapshot = VillageSnapshot(
                importedAt = now,
                buildings = listOf(
                    SnapshotItem(1000105, lvl = 0, cnt = 1), // Guardian Shrine excluded
                    SnapshotItem(1000106, lvl = 1, cnt = 1),
                    SnapshotItem(1000107, lvl = 1, cnt = 1),
                    SnapshotItem(1000108, lvl = 1, cnt = 1)
                )
            )
        )
        val result = UpgradeRecommender.getRecommendations(populated, testGameData, now)
        assertEquals("ok", result.status)
        assertEquals(6, result.idleCount)
        assertEquals(3, result.recommendations.size)
        assertFalse(result.recommendations.any { it.dataId == 1000105 })
    }
}
