<#
.SYNOPSIS
    Builds, tests, and deploys CoC TH19 Tracker to a connected Pixel (USB or Wireless ADB).
.EXAMPLE
    .\tools\deploy-pixel.ps1
    .\tools\deploy-pixel.ps1 -Release
    .\tools\deploy-pixel.ps1 -SkipTests
#>
[CmdletBinding()]
param(
    [switch]$Release,
    [switch]$SkipTests,
    [string]$DeviceSerial = ""
)

$ErrorActionPreference = "Stop"

$jdk = "$env:LOCALAPPDATA\Android\jdk-17"
$sdk = "$env:LOCALAPPDATA\Android\Sdk"
$junction = "$env:LOCALAPPDATA\Android\clash-link"
$adb = "$sdk\platform-tools\adb.exe"

if (-not (Test-Path $jdk)) { throw "JDK 17 not found at $jdk" }
if (-not (Test-Path $adb)) { throw "adb.exe not found at $adb" }
if (-not (Test-Path $junction)) {
    $repoRoot = (Resolve-Path (Join-Path $PSScriptRoot "..")).Path
    throw "ASCII directory junction not found at $junction. Create it in PowerShell with: New-Item -ItemType Junction -Path `"$junction`" -Target `"$repoRoot`""
}

$env:JAVA_HOME = $jdk
$env:ANDROID_HOME = $sdk

Push-Location $junction
try {
    if (-not $SkipTests) {
        Write-Host "`n[1/4] Running JUnit unit tests..." -ForegroundColor Cyan
        & .\gradlew.bat testDebugUnitTest
        if ($LASTEXITCODE -ne 0) { throw "Unit tests failed." }
    } else {
        Write-Host "`n[1/4] Skipping unit tests (-SkipTests)." -ForegroundColor Yellow
    }

    $variant = if ($Release) { "Release" } else { "Debug" }
    $apkRelPath = if ($Release) {
        "app\build\outputs\apk\release\app-release.apk"
    } else {
        "app\build\outputs\apk\debug\app-debug.apk"
    }

    Write-Host "`n[2/4] Building $variant APK..." -ForegroundColor Cyan
    & .\gradlew.bat "assemble$variant"
    if ($LASTEXITCODE -ne 0) { throw "Gradle assemble$variant failed." }

    $apkFullPath = Join-Path $junction $apkRelPath
    if (-not (Test-Path $apkFullPath)) { throw "Expected APK not found at $apkFullPath" }

    Write-Host "`n[3/4] Checking connected ADB devices..." -ForegroundColor Cyan
    $rawDeviceLines = @(& $adb devices | Select-Object -Skip 1 | Where-Object { -not [string]::IsNullOrWhiteSpace($_) })
    $authorizedSerials = @($rawDeviceLines | Where-Object { $_ -match "\sdevice$" } | ForEach-Object { ($_ -split "\s+")[0] })
    $unauthorizedSerials = @($rawDeviceLines | Where-Object { $_ -match "\sunauthorized$" } | ForEach-Object { ($_ -split "\s+")[0] })
    $offlineSerials = @($rawDeviceLines | Where-Object { $_ -match "\soffline$" } | ForEach-Object { ($_ -split "\s+")[0] })

    if ($authorizedSerials.Count -eq 0) {
        if ($unauthorizedSerials.Count -gt 0) {
            Write-Host "Unauthorized ADB device detected: $($unauthorizedSerials -join ', ')" -ForegroundColor Yellow
            Write-Host "Unlock your Pixel 9 Pro and tap 'Allow USB debugging', then re-run this script." -ForegroundColor Yellow
        } elseif ($offlineSerials.Count -gt 0) {
            Write-Host "Offline ADB device detected: $($offlineSerials -join ', ')" -ForegroundColor Yellow
            Write-Host "Reconnect USB or run 'adb connect <IP>:<PORT>' for Wireless Debugging, then re-run this script." -ForegroundColor Yellow
        } else {
            Write-Host "No authorized ADB device detected." -ForegroundColor Yellow
            Write-Host "Connect Pixel 9 Pro via USB (with USB Debugging enabled) or Wireless Debugging ('adb pair' / 'adb connect'), then re-run this script."
        }
        Write-Host "Built APK is ready at: $apkFullPath" -ForegroundColor Green
        exit 0
    }

    $targetSerial = $DeviceSerial
    if ([string]::IsNullOrWhiteSpace($targetSerial)) {
        if ($authorizedSerials.Count -gt 1) {
            throw "Multiple authorized ADB devices detected ($($authorizedSerials -join ', ')). Re-run with -DeviceSerial <serial>."
        }
        $targetSerial = $authorizedSerials[0]
    } elseif ($targetSerial -notin $authorizedSerials) {
        throw "Requested device '$targetSerial' is not in authorized ADB devices ($($authorizedSerials -join ', '))."
    }

    $adbArgs = @("-s", $targetSerial)

    Write-Host "`n[4/4] Installing APK to $targetSerial and launching CoC Tracker..." -ForegroundColor Cyan
    & $adb @adbArgs install -r $apkFullPath
    if ($LASTEXITCODE -ne 0) { throw "adb install failed." }

    & $adb @adbArgs shell am start -n com.danulykk.coctracker/.MainActivity
    if ($LASTEXITCODE -ne 0) { throw "adb shell am start failed." }
    Write-Host "`nDeployed $variant build successfully!" -ForegroundColor Green
} finally {
    Pop-Location
}
