<#
.SYNOPSIS
  Runs the instrumented tests (core:bridge, core:data, core:media, service) on one of the owner's phones, offline, then puts its network back (TR-032).

.DESCRIPTION
  Some of these tests start the real core, which must never reach WhatsApp (TRD §10). The script switches the phone
  to airplane mode with Wi-Fi and mobile data off, waits until it cannot reach the internet, runs the tests, and in
  every case restores airplane mode, Wi-Fi and mobile data to what they were. Unplugged in the middle it waits five
  minutes for the phone and says so if it stays away. The tests check for no network
  themselves too (assertOffline) and fail before the core starts if the phone is online.

  The phone must be attached by USB cable: switching Wi-Fi off would cut a wireless adb connection mid-run.
  The tests install their own test packages; the debug app, its archive and its Keystore key are not touched.
  While the tests run (about 3 minutes) the phone has no calls, messages or data.

.EXAMPLE
  .\scripts\phone-tests.ps1                # the one phone attached by USB
  .\scripts\phone-tests.ps1 -Serial ABC123 # a named USB device
  .\scripts\phone-tests.ps1 -KeepDaemon    # leave the Gradle daemon running for another build right after
#>
param(
    [string]$Serial,
    [switch]$KeepDaemon
)
$ErrorActionPreference = 'Stop'

$repo = (Resolve-Path (Join-Path $PSScriptRoot '..')).Path
if (-not $env:ANDROID_HOME) { throw 'ANDROID_HOME is not set (docs/system-map.md, "This machine")' }
# The SDK's adb, not scrcpy's older copy: the two restart each other's server (docs/testing.md).
$adb = Join-Path $env:ANDROID_HOME 'platform-tools\adb.exe'

# USB devices only: wireless serials contain ':' or '._adb-tls'; emulators start with 'emulator-'.
$usb = @(& $adb devices | Select-Object -Skip 1 | Where-Object { $_ -match "^(\S+)\s+device$" } |
        ForEach-Object { ($_ -split '\s+')[0] } |
        Where-Object { $_ -notmatch ':' -and $_ -notmatch '_adb-tls' -and $_ -notmatch '^emulator-' })
if ($Serial) {
    if ($usb -notcontains $Serial) { throw "'$Serial' is not attached by USB (adb devices). Wireless adb would drop when Wi-Fi goes off." }
} elseif ($usb.Count -eq 1) {
    $Serial = $usb[0]
} elseif ($usb.Count -eq 0) {
    throw 'No phone attached by USB. Connect one with a cable and allow USB debugging; wireless adb would drop when Wi-Fi goes off.'
} else {
    throw "More than one USB device ($($usb -join ', ')): name one with -Serial."
}
$env:ANDROID_SERIAL = $Serial

function Invoke-Phone([string]$command) { (& $adb shell $command | Out-String).Trim() }

$abi = Invoke-Phone 'getprop ro.product.cpu.abi'
if ($abi -ne 'arm64-v8a') { throw "The device's ABI is '$abi'; the local core build is arm64-v8a only." }

# Remember the network state to put back.
$wasAirplane = (Invoke-Phone 'settings get global airplane_mode_on') -eq '1'
$wasWifi = (Invoke-Phone 'settings get global wifi_on') -ne '0'
$wasData = (Invoke-Phone 'settings get global mobile_data') -eq '1'

# True once the phone says itself that it is back as it was. Unplugged in the middle of a run it cannot be told (2026-12-25).
function Restore-Network {
    $ErrorActionPreference = 'Continue'
    foreach ($try in 1..20) {
        if (-not $wasAirplane) { & $adb shell cmd connectivity airplane-mode disable *> $null }
        if ($wasWifi) { & $adb shell svc wifi enable *> $null }
        if ($wasData) { & $adb shell svc data enable *> $null }
        $airplane = Invoke-Phone 'settings get global airplane_mode_on'
        if ($airplane -eq $(if ($wasAirplane) { '1' } else { '0' })) {
            Write-Output "Network put back (airplane mode $(if ($wasAirplane) { 'on' } else { 'off' }), Wi-Fi $(if ($wasWifi) { 'on' } else { 'off' }), mobile data $(if ($wasData) { 'on' } else { 'off' }))."
            return
        }
        if ($try -eq 1) { Write-Output 'The phone does not answer. Plug the cable in again: its network is still off.' }
        Start-Sleep -Seconds 15
    }
    Write-Output 'NETWORK NOT PUT BACK: the phone is gone. On the phone, turn airplane mode off and Wi-Fi on.'
    $script:exitCode = 1
}

$exitCode = 1
try {
    & $adb shell cmd connectivity airplane-mode enable | Out-Null
    & $adb shell svc wifi disable | Out-Null
    & $adb shell svc data disable | Out-Null
    $offline = $false
    # ping's "Network is unreachable" on stderr is the answer we wait for; under 'Stop', Windows PowerShell turns a
    # native command's stderr into a terminating error, so the check runs under 'Continue' (first phone run, TR-030).
    $ErrorActionPreference = 'Continue'
    # Both: the Moto reaches nothing at once, but Android keeps its mobile network for another 40 s or so, and the
    # tests then refuse to start the core (2026-12-26).
    foreach ($i in 1..90) {
        & $adb shell ping -c 1 -W 2 8.8.8.8 *> $null
        $unreachable = $LASTEXITCODE -ne 0
        $active = Invoke-Phone 'dumpsys connectivity | grep -m1 Active.default.network'
        if ($unreachable -and $active -match 'none') { $offline = $true; break }
        Start-Sleep -Seconds 1
    }
    $ErrorActionPreference = 'Stop'
    if (-not $offline) { throw 'The phone still has a network after 90 s; not running the tests.' }
    Write-Output "Phone $Serial is offline; running the instrumented tests."

    $modules = @('core/bridge', 'core/data', 'core/media', 'service')
    foreach ($m in $modules) {
        Remove-Item -Recurse -Force -ErrorAction SilentlyContinue (Join-Path $repo "android/$m/build/outputs/androidTest-results/connected")
    }
    Push-Location (Join-Path $repo 'android')
    try {
        $ErrorActionPreference = 'Continue'
        & .\gradlew.bat --continue :core:bridge:connectedDebugAndroidTest :core:data:connectedDebugAndroidTest :core:media:connectedDebugAndroidTest :service:connectedDebugAndroidTest 2>&1 |
            ForEach-Object { "$_" }
        $gradleCode = $LASTEXITCODE
        $ErrorActionPreference = 'Stop'
    } finally {
        Pop-Location
    }

    # Gradle can report success for a crashed run: read the result files (CLAUDE.md, "Commands").
    $problems = @()
    $total = 0
    foreach ($m in $modules) {
        $files = @(Get-ChildItem -Recurse -Filter '*.xml' -ErrorAction SilentlyContinue `
                (Join-Path $repo "android/$m/build/outputs/androidTest-results/connected"))
        if ($files.Count -eq 0) { $problems += "$m wrote no result file"; continue }
        foreach ($f in $files) {
            $text = Get-Content -Raw $f.FullName
            if ($text -match '<failure') { $problems += "$m has a failure in $($f.Name)" }
            if ($text -match 'tests="0"') { $problems += "$m ran no tests ($($f.Name))" }
            if ($text -match 'tests="(\d+)"') { $total += [int]$Matches[1] }
        }
    }
    if ($gradleCode -ne 0) { $problems += "Gradle exited with $gradleCode" }
    if ($problems.Count -gt 0) {
        Write-Output "FAILED: $($problems -join '; ')"
    } else {
        Write-Output "PASSED: $total tests, 0 failures."
        $exitCode = 0
    }
} finally {
    Restore-Network
    if (-not $KeepDaemon) {
        Push-Location (Join-Path $repo 'android')
        & .\gradlew.bat --stop *> $null
        Pop-Location
        Write-Output 'Gradle daemons stopped.'
    }
}
exit $exitCode
