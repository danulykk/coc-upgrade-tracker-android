---
name: pixel-deploy
description: Build, test, and deploy the standalone CoC TH19 Tracker Android app to a Google Pixel 9 Pro via the Windows ASCII junction and ADB or Android CLI. Use when building APKs, running unit tests, installing to Pixel over USB or Wireless Debugging, or checking exact alarm / notification behavior on device.
---

# Pixel 9 Pro Build & ADB Deploy Workflow

## Why the ASCII Junction Matters
This workspace lives under a non-ASCII OneDrive path (`Робочий стіл`), which causes AAPT2 / Gradle failures on Windows. Always invoke Gradle or `android` CLI from the ASCII junction:
- **Project dir**: `C:\Users\danya\AppData\Local\Android\clash-link`
- **JDK 17**: `C:\Users\danya\AppData\Local\Android\jdk-17`
- **Android SDK**: `C:\Users\danya\AppData\Local\Android\Sdk`

## Quick Deploy (Recommended)
Run the repository deploy script from the workspace root:
```powershell
.\tools\deploy-pixel.ps1
```
Options:
- `-Release`: builds minified + resource-shrunk release APK (`app-release.apk`).
- `-SkipTests`: skips `testDebugUnitTest` for fast UI iteration.
- `-DeviceSerial <serial>`: targets a specific ADB serial if multiple devices/emulators are attached.

## Manual Gradle & ADB Commands
```powershell
Push-Location "$env:LOCALAPPDATA\Android\clash-link"
.\gradlew.bat testDebugUnitTest assembleDebug
adb devices
adb install -r app\build\outputs\apk\debug\app-debug.apk
adb shell am start -n com.danulykk.coctracker/.MainActivity
Pop-Location
```

## Wireless Debugging (No USB Cable Required)
On Pixel 9 Pro (`Settings -> Developer options -> Wireless debugging`):
1. First time only: tap **Pair device with pairing code** and run:
   ```powershell
   adb pair <IP>:<PAIR_PORT>
   ```
2. Connect using the IP & port shown on the Wireless debugging screen:
   ```powershell
   adb connect <IP>:<PORT>
   ```
3. Run `.\tools\deploy-pixel.ps1`.

## Post-Install Verification on Pixel 9 Pro
1. Open the app -> tap **Settings** -> grant **Alarms & Reminders** (`SCHEDULE_EXACT_ALARM`) so timers fire with 1-second accuracy during Android Doze mode.
2. Tap **Send Test Notification** to verify Android 15 notification channel delivery.
3. Long-press Pixel home screen -> **Widgets** -> add **CoC TH19 Tracker** (Jetpack Glance widget).
4. In Clash of Clans (`Settings -> More Settings -> Data Export -> Copy`), switch back to CoC Tracker and tap **Import** on the auto-detected clipboard banner.
