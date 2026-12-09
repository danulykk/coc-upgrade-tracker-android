package com.danulykk.coctracker.domain

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlin.math.abs
import kotlin.math.max

/**
 * Pure Kotlin Village JSON Importer, State Sanitizer & Helper Slot Orchestrator.
 * Enforces all 7 strict invariants:
 * - Lab Assistant (Slot #7) permanently auto-assigned when active
 * - Pet House (Slot #9) never assigned helpers
 * - Isolated cooldowns: apprentice (93000000), assistant (93000001), alchemist (93000002), prospector (93000003)
 * - 1:1 in-game timer while CD > 0 (no premature hour deductions)
 * - Self-healing fallback "#dataId" slot names
 */
object VillageImporter {
    private val jsonParser = Json { ignoreUnknownKeys = true; isLenient = true }
    private val fallbackNameRegex = Regex("""^(?:Building|Trap|Hero|Guardian|Troop|Spell|Siege|Pet|Lab)\s*#(\d+)""", RegexOption.IGNORE_CASE)
    private val lvSuffixRegex = Regex("""(\s*\(Lv\s*\d+\))$""", RegexOption.IGNORE_CASE)

    fun looksLikeVillageExport(raw: String?): Boolean {
        if (raw.isNullOrBlank()) return false
        val trimmed = raw.trim()
        return trimmed.startsWith("{") && trimmed.contains("\"buildings\"") && trimmed.contains("\"data\"")
    }

    private fun parseSnapshotList(arr: JsonArray?): List<SnapshotItem> {
        if (arr == null) return emptyList()
        return arr.mapNotNull { el ->
            val obj = el as? JsonObject ?: return@mapNotNull null
            val data = obj["data"]?.jsonPrimitive?.intOrNull ?: return@mapNotNull null
            val lvl = obj["lvl"]?.jsonPrimitive?.intOrNull ?: 0
            val cnt = obj["cnt"]?.jsonPrimitive?.intOrNull ?: 1
            SnapshotItem(data, lvl, cnt)
        }
    }

    private data class TimerEntry(
        val name: String,
        val baseName: String,
        val remainingMs: Long,
        val dataId: Int,
        val lvl: Int?
    )

    private fun collectTimers(
        arr: JsonArray?,
        categoryLabel: String,
        baseMs: Long,
        now: Long,
        gameData: GameData,
        includeModules: Boolean = false
    ): Pair<List<TimerEntry>, TimerEntry?> {
        val normal = mutableListOf<TimerEntry>()
        var goblin: TimerEntry? = null
        if (arr == null) return normal to goblin

        fun pushTimer(obj: JsonObject, customBaseName: String? = null) {
            val timerSec = obj["timer"]?.jsonPrimitive?.longOrNull ?: 0L
            if (timerSec <= 0L) return
            val remainingMs = max(0L, (baseMs + timerSec * 1000L) - now)
            if (remainingMs <= 0L) return
            val dataId = obj["data"]?.jsonPrimitive?.intOrNull ?: return
            val lvl = obj["lvl"]?.jsonPrimitive?.intOrNull
            val baseName = customBaseName ?: gameData.resolveName(dataId, categoryLabel)
            val nextLv = if (lvl != null) " (Lv ${lvl + 1})" else ""
            val entry = TimerEntry(baseName + nextLv, baseName, remainingMs, dataId, lvl)
            val isExtra = obj["extra"]?.jsonPrimitive?.booleanOrNull == true
            if (isExtra) goblin = entry else normal.add(entry)
        }

        for (el in arr) {
            val obj = el as? JsonObject ?: continue
            pushTimer(obj)
            if (includeModules) {
                val mods = obj["modules"] as? JsonArray
                mods?.forEach { m -> (m as? JsonObject)?.let { pushTimer(it, "Crafted Module") } }
            }
        }
        return normal to goblin
    }

    fun parseAndApplyVillageJson(
        rawJson: String,
        currentState: AppState,
        gameData: GameData,
        now: Long = System.currentTimeMillis()
    ): AppState {
        val root = jsonParser.parseToJsonElement(rawJson).jsonObject
        val buildingsArr = root["buildings"] as? JsonArray
        require(buildingsArr != null && buildingsArr.isNotEmpty() &&
            (buildingsArr[0] as? JsonObject)?.get("data")?.jsonPrimitive?.intOrNull != null
        ) { "Invalid Village export: missing or malformed 'buildings' array." }

        val exportTs = root["timestamp"]?.jsonPrimitive?.longOrNull
        val baseMs = if (exportTs != null && abs(now - exportTs * 1000L) < 86_400_000L) exportTs * 1000L else now
        val tag = root["tag"]?.jsonPrimitive?.contentOrNull?.trim() ?: currentState.settings.playerTag

        var settings = currentState.settings.copy(playerTag = tag)
        var maxHelperFinish = 0L
        var apprenticeFinish = 0L
        var assistantFinish = 0L
        var alchemistFinish = 0L
        var prospectorFinish = 0L

        val helpersArr = root["helpers"] as? JsonArray
        helpersArr?.forEach { el ->
            val h = el as? JsonObject ?: return@forEach
            val hData = h["data"]?.jsonPrimitive?.intOrNull ?: return@forEach
            val hLvl = h["lvl"]?.jsonPrimitive?.intOrNull
            val cdMs = (h["helper_cooldown"]?.jsonPrimitive?.longOrNull ?: 0L) * 1000L
            val finishCd = if (cdMs > 0L) max(0L, baseMs + cdMs) else 0L
            if (finishCd > maxHelperFinish) maxHelperFinish = finishCd

            when (hData) {
                93000000 -> {
                    if (hLvl != null) settings = settings.copy(apprenticeHours = hLvl.coerceIn(1, 8))
                    if (finishCd > 0L) apprenticeFinish = finishCd
                }
                93000001 -> {
                    if (hLvl != null) settings = settings.copy(assistantHours = hLvl.coerceIn(1, 12))
                    if (finishCd > 0L) assistantFinish = finishCd
                }
                93000002 -> {
                    if (hLvl != null) settings = settings.copy(alchemistLevel = hLvl.coerceAtLeast(1))
                    if (finishCd > 0L) alchemistFinish = finishCd
                }
                93000003 -> {
                    if (hLvl != null) settings = settings.copy(prospectorLevel = hLvl.coerceAtLeast(1))
                    if (finishCd > 0L) prospectorFinish = finishCd
                }
            }
        }

        val helperCooldowns = HelperCooldowns(
            hut = if (maxHelperFinish > now) maxHelperFinish else 0L,
            apprentice = if (apprenticeFinish > now) apprenticeFinish else 0L,
            assistant = if (assistantFinish > now) assistantFinish else 0L,
            alchemist = if (alchemistFinish > now) alchemistFinish else 0L,
            prospector = if (prospectorFinish > now) prospectorFinish else 0L,
            builderCooldown = if (apprenticeFinish > now) apprenticeFinish else 0L,
            labCooldown = if (assistantFinish > now) assistantFinish else 0L
        )

        val apprenticeCdRem = max(0L, helperCooldowns.apprentice - now)
        val assistantCdRem = max(0L, helperCooldowns.assistant - now)

        val snapshot = VillageSnapshot(
            importedAt = now,
            buildings = parseSnapshotList(buildingsArr),
            traps = parseSnapshotList(root["traps"] as? JsonArray),
            heroes = parseSnapshotList(root["heroes"] as? JsonArray),
            guardians = parseSnapshotList(root["guardians"] as? JsonArray),
            units = parseSnapshotList(root["units"] as? JsonArray),
            spells = parseSnapshotList(root["spells"] as? JsonArray),
            siegeMachines = parseSnapshotList(root["siege_machines"] as? JsonArray),
            pets = parseSnapshotList(root["pets"] as? JsonArray),
            equipment = parseSnapshotList(root["equipment"] as? JsonArray)
        )

        // Preserve previous builder apprentice assignment
        var prevAutoBuilderName: String? = null
        var prevAutoBuilderId: Int? = null
        var prevAutoBuilderOnce = false
        for ((_, s) in currentState.slotsData) {
            if (s.autoHelper && s.category == "builder") {
                prevAutoBuilderName = s.baseName.ifBlank { s.name }
                prevAutoBuilderId = s.dataId
                prevAutoBuilderOnce = s.autoOnce
            }
        }

        val (b1, g1) = collectTimers(buildingsArr, "Building", baseMs, now, gameData, includeModules = true)
        val (b2, g2) = collectTimers(root["traps"] as? JsonArray, "Trap", baseMs, now, gameData)
        val (b3, g3) = collectTimers(root["heroes"] as? JsonArray, "Hero", baseMs, now, gameData)
        val (b4, g4) = collectTimers(root["guardians"] as? JsonArray, "Guardian", baseMs, now, gameData)

        val builderUpgrades = (b1 + b2 + b3 + b4).sortedBy { it.remainingMs }.toMutableList()
        var goblinBuilder = g1 ?: g2 ?: g3 ?: g4
        if (goblinBuilder == null && builderUpgrades.size > 6) {
            goblinBuilder = builderUpgrades.removeAt(builderUpgrades.lastIndex)
        }

        val (l1, lg1) = collectTimers(root["units"] as? JsonArray, "Troop", baseMs, now, gameData)
        val (l2, lg2) = collectTimers(root["spells"] as? JsonArray, "Spell", baseMs, now, gameData)
        val (l3, lg3) = collectTimers(root["siege_machines"] as? JsonArray, "Siege", baseMs, now, gameData)
        val labUpgrades = (l1 + l2 + l3).sortedBy { it.remainingMs }.toMutableList()
        var goblinLab = lg1 ?: lg2 ?: lg3
        if (goblinLab == null && labUpgrades.size > 1) {
            goblinLab = labUpgrades.removeAt(labUpgrades.lastIndex)
        }

        val (p1, pg1) = collectTimers(root["pets"] as? JsonArray, "Pet", baseMs, now, gameData)
        val petUpgrade = p1.firstOrNull() ?: pg1

        fun makeSlot(slotIdx: Int, item: TimerEntry): UpgradeSlot {
            val def = gameData.slotDefinitions.find { it.id == slotIdx }
            val cat = def?.category ?: when (slotIdx) {
                7, 8 -> "lab"
                9 -> "pet"
                else -> "builder"
            }
            val title = def?.name ?: "Slot $slotIdx"
            return UpgradeSlot(
                id = slotIdx,
                name = item.name,
                baseName = item.baseName,
                dataId = item.dataId,
                lvl = item.lvl,
                category = cat,
                slotTitle = title,
                finishTime = now + item.remainingMs,
                autoHelper = false
            )
        }

        val newSlots = mutableMapOf<Int, UpgradeSlot>()
        for (i in 0 until 6) {
            if (i < builderUpgrades.size) newSlots[i] = makeSlot(i, builderUpgrades[i])
        }
        goblinBuilder?.let { newSlots[6] = makeSlot(6, it) }
        labUpgrades.firstOrNull()?.let { newSlots[7] = makeSlot(7, it) }
        goblinLab?.let { newSlots[8] = makeSlot(8, it) }
        petUpgrade?.let { newSlots[9] = makeSlot(9, it) }

        fun attachImportedHelper(slot: UpgradeSlot, cdRemMs: Long, isOnce: Boolean): UpgradeSlot {
            val workLeft = max(0L, slot.finishTime - now)
            val bonusH = if (slot.category == "builder") settings.apprenticeHours else settings.assistantHours
            return slot.copy(
                autoHelper = true,
                autoOnce = isOnce,
                autoStartMs = now,
                autoInitialWorkMs = workLeft,
                autoInitCooldownMs = max(0L, cdRemMs),
                autoBonusHours = bonusH,
                autoShifts = 0,
                autoSavedMs = 0L
            )
        }

        // Restore previous builder apprentice assignment without double-deducting in-game timer
        var apprenticeAssigned = false
        for ((id, s) in newSlots.toMap()) {
            if (s.category == "builder" && !apprenticeAssigned && (
                (prevAutoBuilderId != null && s.dataId == prevAutoBuilderId) ||
                (prevAutoBuilderName != null && (s.baseName == prevAutoBuilderName || s.name == prevAutoBuilderName))
            )) {
                newSlots[id] = attachImportedHelper(s, apprenticeCdRem, prevAutoBuilderOnce)
                apprenticeAssigned = true
            }
        }

        // Lab Assistant is ALWAYS permanently auto-assigned to Slot #7 when active (preserving 1:1 timer)
        newSlots[7]?.let { s7 ->
            newSlots[7] = attachImportedHelper(s7, assistantCdRem, isOnce = false)
        }

        return sanitizeState(
            currentState.copy(
                settings = settings,
                updatedAt = now,
                helperCooldowns = helperCooldowns,
                slotsData = newSlots,
                villageSnapshot = snapshot
            ),
            gameData,
            now
        )
    }

    fun sanitizeState(
        state: AppState,
        gameData: GameData,
        now: Long = System.currentTimeMillis()
    ): AppState {
        val updatedSlots = state.slotsData.toMutableMap()

        for ((id, rawSlot) in updatedSlots.toMap()) {
            var slot = rawSlot
            // Invariant: Pet House (Slot #9) can NEVER have helpers assigned
            if ((slot.category == "pet" || id == 9) && slot.autoHelper) {
                slot = slot.copy(
                    autoHelper = false,
                    autoOnce = false,
                    autoStartMs = 0L,
                    autoInitialWorkMs = 0L,
                    autoInitCooldownMs = 0L,
                    autoShifts = 0,
                    autoSavedMs = 0L
                )
            }

            // Self-heal fallback names like "Building #1000106 (Lv 2)"
            val match = fallbackNameRegex.find(slot.name.ifBlank { slot.baseName })
            val idToResolve = slot.dataId ?: match?.groupValues?.get(1)?.toIntOrNull()
            if (idToResolve != null) {
                val resolved = gameData.cocIdMap[idToResolve.toString()]
                    ?: DefaultGameCatalog.fallbackCocIdMap[idToResolve.toString()]
                if (resolved != null && (match != null || slot.baseName.contains("#"))) {
                    val lvSuffix = lvSuffixRegex.find(slot.name)?.groupValues?.get(1)
                        ?: slot.lvl?.let { " (Lv ${it + 1})" }
                        ?: ""
                    slot = slot.copy(
                        dataId = idToResolve,
                        baseName = resolved,
                        name = resolved + lvSuffix
                    )
                }
            }
            updatedSlots[id] = slot
        }

        // Invariant: Lab Assistant (Slot #7) is ALWAYS auto-assigned when active
        updatedSlots[7]?.let { s7 ->
            if (s7.finishTime > now) {
                val normalized = if (!s7.autoHelper || s7.autoStartMs <= 0L || s7.autoInitialWorkMs <= 0L) {
                    val workLeft = max(0L, s7.finishTime - now)
                    val labCd = max(0L, HelperSim.getHelperReadyAt(state, "lab", now) - now)
                    s7.copy(
                        category = "lab",
                        autoHelper = true,
                        autoOnce = false,
                        autoStartMs = now,
                        autoInitialWorkMs = workLeft,
                        autoInitCooldownMs = labCd,
                        autoBonusHours = state.settings.assistantHours,
                        autoShifts = s7.autoShifts,
                        autoSavedMs = s7.autoSavedMs
                    )
                } else s7.copy(category = "lab", autoHelper = true, autoOnce = false)
                updatedSlots[7] = normalized
            }
        }

        return state.copy(slotsData = updatedSlots)
    }

    fun toggleAutoHelper(
        state: AppState,
        slotId: Int,
        isOnce: Boolean = false,
        initialCooldownMs: Long? = null,
        now: Long = System.currentTimeMillis()
    ): AppState {
        val target = state.slotsData[slotId] ?: return state
        if (target.category == "pet" || slotId == 9) return state // Strict Pet House guard
        if (slotId == 7) return state // Strict Lab Assistant permanent auto-assignment guard

        val slotCat = target.category.ifBlank { if (slotId == 7 || slotId == 8) "lab" else "builder" }
        val slots = state.slotsData.toMutableMap()
        var cooldowns = state.helperCooldowns

        fun disableAuto(s: UpgradeSlot): UpgradeSlot {
            val bonusH = if (s.autoBonusHours > 0) s.autoBonusHours else if (s.category == "builder") state.settings.apprenticeHours else state.settings.assistantHours
            val workLeft = HelperSim.getUnboostedWorkLeftNow(s, now, bonusH)
            return s.copy(
                autoHelper = false,
                autoOnce = false,
                autoStartMs = 0L,
                autoInitialWorkMs = 0L,
                autoInitCooldownMs = 0L,
                autoShifts = 0,
                autoSavedMs = 0L,
                finishTime = now + workLeft
            )
        }

        // Toggle off if already assigned in same mode
        if (target.autoHelper && target.autoOnce == isOnce) {
            slots[slotId] = disableAuto(target)
            return state.copy(slotsData = slots, updatedAt = now)
        }

        // Restore unboosted before switching mode
        var workingSlot = if (target.autoHelper) disableAuto(target) else target

        // Unassign any other slot in same category
        for ((otherId, otherSlot) in slots.toMap()) {
            if (otherId != slotId && otherSlot.category == slotCat && otherSlot.autoHelper) {
                slots[otherId] = disableAuto(otherSlot)
            }
        }

        val effectiveCd = initialCooldownMs ?: max(0L, HelperSim.getHelperReadyAt(state.copy(slotsData = slots), slotCat, now) - now)
        val workLeft = max(0L, workingSlot.finishTime - now)
        val bonusH = if (slotCat == "builder") state.settings.apprenticeHours else state.settings.assistantHours

        workingSlot = if (effectiveCd > 0L) {
            // Invariant: Do NOT cut hours while cooldown is active (1:1 with in-game timer)
            workingSlot.copy(
                category = slotCat,
                autoHelper = true,
                autoOnce = isOnce,
                autoStartMs = now,
                autoInitialWorkMs = workLeft,
                autoInitCooldownMs = effectiveCd,
                autoBonusHours = bonusH,
                autoShifts = 0,
                autoSavedMs = 0L,
                finishTime = now + workLeft
            )
        } else {
            val sim = if (isOnce) {
                HelperSim.simulateSingleHelperShift(workLeft, bonusH, 0L)
            } else {
                HelperSim.simulateAutoHelper(workLeft, bonusH, 0L)
            }
            val nextCd = now + 23L * HelperSim.HOUR_MS
            cooldowns = if (slotCat == "builder") {
                cooldowns.copy(
                    hut = max(cooldowns.hut, nextCd),
                    apprentice = nextCd,
                    builderCooldown = nextCd
                )
            } else {
                cooldowns.copy(
                    hut = max(cooldowns.hut, nextCd),
                    assistant = nextCd,
                    labCooldown = nextCd
                )
            }
            workingSlot.copy(
                category = slotCat,
                autoHelper = true,
                autoOnce = isOnce,
                autoStartMs = now,
                autoInitialWorkMs = workLeft,
                autoInitCooldownMs = 0L,
                autoBonusHours = bonusH,
                autoShifts = sim.shifts,
                autoSavedMs = sim.savedMs,
                finishTime = now + sim.realDurationMs
            )
        }

        slots[slotId] = workingSlot
        return state.copy(slotsData = slots, helperCooldowns = cooldowns, updatedAt = now)
    }

    fun advanceAllDeferredSlots(state: AppState, now: Long = System.currentTimeMillis()): Pair<Boolean, AppState> {
        var anyChanged = false
        val slots = state.slotsData.toMutableMap()
        var hc = state.helperCooldowns

        for ((id, slot) in slots.toMap()) {
            val res = HelperSim.advanceDeferredAutoHelperSlot(slot, state.settings, now)
            if (res.changed) {
                anyChanged = true
                slots[id] = res.updatedSlot
                val isLab = id == 7 || slot.category == "lab"
                val nextCd = res.updatedSlot.autoStartMs + 23L * HelperSim.HOUR_MS
                hc = if (isLab) {
                    hc.copy(hut = max(hc.hut, nextCd), assistant = nextCd, labCooldown = nextCd)
                } else {
                    hc.copy(hut = max(hc.hut, nextCd), apprentice = nextCd, builderCooldown = nextCd)
                }
            }
        }
        return anyChanged to if (anyChanged) state.copy(slotsData = slots, helperCooldowns = hc, updatedAt = now) else state
    }

    fun refreshAutoHelperSlots(state: AppState, now: Long = System.currentTimeMillis()): AppState {
        val slots = state.slotsData.toMutableMap()
        for ((id, slot) in slots.toMap()) {
            if (!slot.autoHelper || slot.finishTime <= now) continue
            val isLab = id == 7 || id == 8 || slot.category == "lab"
            val newBonusH = if (isLab) state.settings.assistantHours else state.settings.apprenticeHours
            val initCd = slot.autoInitCooldownMs

            if (slot.autoStartMs > 0L && initCd > 0L && now < slot.autoStartMs + initCd) {
                slots[id] = slot.copy(
                    autoBonusHours = newBonusH,
                    autoShifts = 0,
                    autoSavedMs = 0L,
                    finishTime = if (slot.autoInitialWorkMs > 0L) slot.autoStartMs + slot.autoInitialWorkMs else slot.finishTime
                )
                continue
            }
            if (slot.autoShifts == 0 && initCd == 0L) {
                slots[id] = slot.copy(autoBonusHours = newBonusH)
                continue
            }

            if (slot.autoStartMs > 0L && slot.autoInitialWorkMs > 0L) {
                val sim = if (slot.autoOnce) {
                    HelperSim.simulateSingleHelperShift(slot.autoInitialWorkMs, newBonusH, initCd)
                } else {
                    HelperSim.simulateAutoHelper(slot.autoInitialWorkMs, newBonusH, initCd)
                }
                slots[id] = slot.copy(
                    autoBonusHours = newBonusH,
                    autoShifts = sim.shifts,
                    autoSavedMs = sim.savedMs,
                    finishTime = slot.autoStartMs + sim.realDurationMs
                )
            }
        }
        return state.copy(slotsData = slots, updatedAt = now)
    }

    fun sortSlotDefinitions(
        defs: List<SlotDefinition>,
        slotsData: Map<Int, UpgradeSlot>,
        now: Long = System.currentTimeMillis()
    ): List<SlotDefinition> {
        fun rank(def: SlotDefinition): Pair<Int, Long> {
            val s = slotsData[def.id]
            return when {
                s == null -> 2 to def.id.toLong()
                s.finishTime <= now -> 0 to s.finishTime
                else -> 1 to s.finishTime
            }
        }
        return defs.sortedWith(compareBy({ rank(it).first }, { rank(it).second }))
    }
}
