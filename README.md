# CoC TH19 Upgrade Tracker — Offline-First Native Android App

![Kotlin](https://img.shields.io/badge/Kotlin-Android-7F52FF?logo=kotlin&logoColor=white)
![Jetpack Compose](https://img.shields.io/badge/UI-Jetpack%20Compose%20%2B%20Material%203-4285F4?logo=jetpackcompose&logoColor=white)
![Android API](https://img.shields.io/badge/Android-API%2029%E2%80%9335-3DDC84?logo=android&logoColor=white)
![Offline-First](https://img.shields.io/badge/Privacy-100%25%20Offline--First-2EA44F)

## Overview

A 100% standalone, privacy-first native Android application built with **Kotlin**, **Jetpack Compose**, **Material 3**, **Jetpack Glance**, and **AlarmManager**. Designed to track Clash of Clans TH19 village progression, deferred helper cooldowns, hero equipment ore economy, and Clan War League (CWL) readiness locally on-device — with **zero backend servers, zero analytics trackers, and zero external runtime dependencies**.

---

## Key Technical Features

- **1:1 Deferred Helper Cooldown Simulation (`HelperSim`):** Mirrors in-game helper mechanics accurately. While a helper's cooldown is active (`CD > 0`), assigning a helper defers bonus time deduction (`advanceDeferredAutoHelperSlot`) until cooldown expiration rather than subtracting hours prematurely, with strictly isolated cooldown state across Builder's Apprentice, Lab Assistant, Alchemist, and Prospector.
- **Ore Bottleneck & Economy Engine (`OreEngine`):** Models Shiny, Glowy, and Starry Ore income across trophy leagues, war frequencies, CWL participation, and Raid Medal packs, calculating exact completion timelines for prioritized Hero Equipment.
- **Self-Healing Village JSON Importer (`VillageImporter`):** Parses Clash of Clans village export JSON from the system clipboard, maps internal entity IDs against a versioned local catalog (`gamedata.json`) with built-in fallback IDs, and self-heals legacy `#dataId` labels.
- **Timeline & Builder Collision Analyzer (`TimelineAnalyzer`, `UpgradeRecommender`, `VillageAnalytics`, `CwlRadar`):** Detects overlapping upgrade finishes, identifies builder idle gaps, computes Town Hall completion readiness, and recommends optimal next upgrades.
- **Material 3 Home Screen Widget & Exact Alarms (`TrackerGlanceWidget`, `AlarmReceiver`, `BootReceiver`):** Provides at-a-glance active slot tracking via Jetpack Glance with periodic `WorkManager` refresh, alongside Doze-safe `AlarmManager` notifications restored automatically across device reboots.

---

## Architecture & Modules

```text
app/src/main/
├── assets/
│   ├── gamedata.json               # Versioned TH19 caps, durations, equipment & ore tables
│   └── sprites/                    # 128 bundled PNG assets resolved locally via SpriteResolver
├── java/com/danulykk/coctracker/
│   ├── domain/                     # Pure JVM Kotlin domain engines (fast unit-testable logic)
│   ├── data/                       # DataStore<Preferences> offline persistence & asset repository
│   ├── notifications/              # Exact AlarmManager scheduling, BootReceiver & NotificationScheduler
│   ├── widget/                     # Jetpack Glance Home Screen Widget & WorkManager updater
│   └── ui/                         # Compose Material 3 screens, ViewModel & @Preview fixtures
└── test/java/com/danulykk/coctracker/domain/
    └── DomainEngineTest.kt         # JUnit suite covering domain invariants, assets & edge cases

tools/
└── deploy-pixel.ps1                # PowerShell build, test & ADB deployment automation script
```

---

## Build & Test

### Standard Gradle Commands
```bash
# Run pure-JVM JUnit domain, asset & invariant tests
./gradlew testDebugUnitTest

# Run Android Lint checks
./gradlew lintDebug

# Build debug APK
./gradlew assembleDebug
```

### Windows Automated Build, Test & ADB Deploy (`tools/deploy-pixel.ps1`)
```powershell
.\tools\deploy-pixel.ps1
# Optional flags: -Release | -SkipTests | -DeviceSerial <serial>
```

---

## Disclaimer

This material is unofficial and is not endorsed by Supercell. For more information see Supercell's Fan Content Policy: https://supercell.com/en/fan-content-policy/.
