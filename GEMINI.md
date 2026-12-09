# CoC TH19 Upgrade Tracker — Native Android Project Rules

## Overview
100% standalone, offline-first native Android application built with **Kotlin + Jetpack Compose + Material 3 + Jetpack Glance Home Screen Widget + AlarmManager**, targeting **Google Pixel 9 Pro** (Android 15 / API 35).
- Zero server, zero Telegram bot, zero Google Apps Script, and zero Node/web dependencies.
- All code, UI text, comments, documentation, and git commits must be in **English**.

## Local Toolchain & Windows ASCII Junction
The workspace resides under a non-ASCII OneDrive path (`Робочий стіл`), which can break Android AAPT2 / Gradle resource compilation. Always run Gradle commands from the preconfigured ASCII junction:
- **Junction path**: `%LOCALAPPDATA%\Android\clash-link` -> workspace root
- **JDK 17**: `%LOCALAPPDATA%\Android\jdk-17` (`JAVA_HOME`)
- **Android SDK (API 35, build-tools 35.0.0, platform-tools)**: `%LOCALAPPDATA%\Android\Sdk` (`ANDROID_HOME`)
- **Android CLI**: `%USERPROFILE%\AppData\AndroidCLI\android.exe` (`android` in PATH)

## Commands
Run Gradle commands from `%LOCALAPPDATA%\Android\clash-link`:
- `.\gradlew.bat testDebugUnitTest` — Runs all JUnit domain, asset, and invariant tests (`app/src/test/`).
- `.\gradlew.bat lintDebug` — Runs Android Lint checks across manifest, resources, and Kotlin sources.
- `.\gradlew.bat assembleDebug` — Builds debug APK (`app/build/outputs/apk/debug/app-debug.apk`).
- `.\gradlew.bat assembleRelease` — Builds minified & resource-shrunk release APK (`app/build/outputs/apk/release/app-release.apk`).
- `.\tools\deploy-pixel.ps1` — Runs unit tests, builds APK via the ASCII junction, installs onto a connected Pixel 9 Pro via `adb install -r`, and launches `MainActivity` (pass `-Release` for a release build, `-SkipTests` to skip JUnit).

## Project Structure
- `app/src/main/assets/gamedata.json` — Version-controlled TH19 catalog, max caps, durations, equipment costs, and economic assumptions.
- `app/src/main/assets/sprites/` — 128 version-controlled PNG sprites loaded via `SpriteResolver` (`file:///android_asset/sprites/<name>.png`).
- `app/src/main/java/com/danulykk/coctracker/domain/` — Pure Kotlin domain engines (`HelperSim`, `OreEngine`, `VillageImporter`, `VillageAnalytics`, `TimelineAnalyzer`, `UpgradeRecommender`, `CwlRadar`, `SpriteResolver`, `FormatUtils`, `Models`). Keep pure Kotlin with no Android UI dependencies so JUnit tests run fast on JVM.
- `app/src/main/java/com/danulykk/coctracker/data/` — Offline persistence (`DataStore<Preferences>`) and asset loading (`TrackerRepository`).
- `app/src/main/java/com/danulykk/coctracker/notifications/` — Exact alarms (`AlarmManager`), boot restoration (`BootReceiver`), and local notifications (`NotificationScheduler`).
- `app/src/main/java/com/danulykk/coctracker/widget/` — Home Screen Widget (`TrackerGlanceWidget`) + periodic WorkManager refresh.
- `app/src/main/java/com/danulykk/coctracker/ui/` — Jetpack Compose screens (`UpgradesScreen`, `TimelineScreen`, `VillageScreen`, `OresScreen`, `SettingsSheet`), reusable components, Material 3 dark theme, and `@Preview` functions (`PreviewSampleData`).

## Domain & UI Invariants (Strict)
1. **Lab Assistant (Slot #7)**: Always permanently auto-assigned when an upgrade is active (`autoHelper = true`), with NO manual `+ Assign` button rendered on the Lab slot card.
2. **Slot Cards**: Never render progress bars on slot cards — keep slot card layout minimal and clean.
3. **Timers & Helper Cooldown (1:1 with Game)**: While a helper's cooldown is active (`CD > 0`), assigning/enabling a helper does NOT deduct hours upfront. The upgrade timer runs 1:1 with the in-game clock, and time deduction is applied deferred (`HelperSim.advanceDeferredAutoHelperSlot`) only when the cooldown reaches 0.
4. **Isolated Cooldowns**: Builder's Apprentice (`93000000` / `apprentice` / `builderCooldown`), Lab Assistant (`93000001` / `assistant` / `labCooldown`), Alchemist (`93000002` / `alchemist`), and Prospector (`93000003` / `prospector`) levels and cooldowns are strictly isolated from one another.
5. **Pet House (Slot #9)**: Never allow helper assignment on Pet House upgrades (matching Clash of Clans mechanics); `sanitizeState` and `toggleAutoHelper` must both enforce this guard.
6. **Self-Healing Names & Sprite Collision Guards**: Legacy `#dataId` fallback names are self-healed on load/import, and `SpriteResolver` must keep `Super Wizard Tower` and `Meteor Golem` unmapped (`null`) to avoid sprite collisions.

## Verification & Previews
- Always run `.\gradlew.bat testDebugUnitTest` (via `%LOCALAPPDATA%\Android\clash-link`) after modifying domain, data, asset, or UI code.
- When changing Compose UI, verify `@Preview` functions (`UpgradesScreenPreview`, `TimelineScreenPreview`, `VillageScreenPreview`, `OresScreenPreview`) using the Android Compose Preview sidecar (`reference`: `gradle://.?:app@debug`, `project_dir`: `C:\Users\danya\AppData\Local\Android\clash-link`).
