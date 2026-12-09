---
name: th-update
description: Update CoC TH19 Upgrade Tracker game data, max level caps, upgrade durations, equipment catalog, and PNG sprites when Supercell releases a new Town Hall, troop, defense, hero, pet, helper, or balance update.
---

# Clash of Clans Game Data & Sprite Update Guide

## Source of Truth Files
All game data and visual assets live natively inside the Android app module:
1. `app/src/main/assets/gamedata.json`
   - `gameVersion`: e.g. `"TH19 (Nov 2026)"`
   - `cocIdMap`: Clash of Clans internal `data` ID -> display name (e.g. `"1000108": "Firecracker Tower"`)
   - `th18MaxCaps`: max level per `data` ID for the current Town Hall (key name preserved for backwards compatibility with `Models.kt`)
   - `upgradeDurationsDays`: base upgrade duration in days (before Gold Pass discount)
   - `equipmentCatalog`: Hero Equipment `data` ID -> `{ name, hero, epic }`
   - `oreCostTable` & `economicAssumptions`: Ore upgrade tables and war/CWL/event assumptions
2. `app/src/main/assets/sprites/*.png`
   - Lowercase kebab-case PNG icons (e.g. `firecracker-tower.png`, `heroic-spell.png`).
3. `app/src/main/java/com/danulykk/coctracker/domain/Models.kt` (`DefaultGameCatalog.fallbackCocIdMap`)
   - Keep critical new TH IDs mirrored here as offline fallback for self-healing `#dataId` slot names.
4. `app/src/main/java/com/danulykk/coctracker/domain/SpriteResolver.kt`
   - Add explicit overrides if a new item name could collide with an existing sprite substring (for example, `Super Wizard Tower` and `Meteor Golem` are mapped to `null` so they do not match `Wizard Tower` or `Golem`).

## Update Checklist
1. **Collect new IDs** from an exported Clash of Clans Village JSON (`buildings`, `traps`, `heroes`, `guardians`, `units`, `spells`, `siege_machines`, `pets`, `equipment`, `helpers`).
2. **Update `app/src/main/assets/gamedata.json`**:
   - Add new IDs to `cocIdMap`, `th18MaxCaps`, `upgradeDurationsDays`, and (if applicable) `equipmentCatalog`.
   - Bump `gameVersion`.
3. **Add missing sprites** into `app/src/main/assets/sprites/<slug>.png` (verify file size > 1 KB and clean transparent PNG).
4. **Update fallback & resolver**:
   - Mirror new critical TH IDs into `DefaultGameCatalog.fallbackCocIdMap` in `Models.kt`.
   - Check `SpriteResolver.kt` for substring collision edge cases.
5. **Add unit test assertions** in `app/src/test/java/com/danulykk/coctracker/domain/DomainEngineTest.kt` for the new IDs, caps, and sprite paths.
6. **Verify via ASCII junction**:
   ```powershell
   Push-Location "$env:LOCALAPPDATA\Android\clash-link"
   .\gradlew.bat testDebugUnitTest assembleDebug
   Pop-Location
   ```
7. **Check strict invariants** before finishing:
   - Lab Slot #7 always auto-assigned, no manual `+ Assign` button.
   - Zero progress bars on slot cards.
   - Helper cooldowns strictly isolated (Apprentice `93000000`, Lab Assistant `93000001`, Alchemist `93000002`, Prospector `93000003`).
   - Pet House Slot #9 never allows helper assignment.
   - No premature hour deduction while helper `CD > 0`.
