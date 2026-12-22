<#
.SYNOPSIS
  Measures the collapsing title, or records the motions, on the OnePlus from the debug app's sample host (change 023).

.DESCRIPTION
  The sample host shows made-up data in a process of its own. While the script runs the phone is in airplane mode with
  Wi-Fi and mobile data off, so no real message can arrive and show in a recording. Airplane mode, Wi-Fi, mobile data
  and the animation speed are put back in every case. Tell the owner first: the phone has no calls or data meanwhile.

  The debug app must be installed, the phone unlocked and attached by USB cable (wireless adb would drop with Wi-Fi).

.EXAMPLE
  .\scripts\motion-phone.ps1 -Do title                        # smooth title against the switch, about 3 minutes
  .\scripts\motion-phone.ps1 -Do record -Out C:\Temp\motion   # every motion, at normal speed and without animations
  .\scripts\motion-phone.ps1 -Do record -Out C:\Temp\motion -Only nav
#>
param(
    [Parameter(Mandatory)][ValidateSet('title', 'record')][string]$Do,
    [string]$Serial,
    [string]$Out,
    [string]$Only
)
$ErrorActionPreference = 'Stop'
if (-not $env:ANDROID_HOME) { throw 'ANDROID_HOME is not set (docs/system-map.md, "This machine")' }
$adb = Join-Path $env:ANDROID_HOME 'platform-tools\adb.exe'
$activity = 'com.xenostar.zapfast/.sample.SampleHostActivity'
$process = 'com.xenostar.zapfast:sample'

if ($Do -eq 'record') {
    if (-not $Out) { throw 'Name a folder for the recordings with -Out.' }
    $repo = (Resolve-Path (Join-Path $PSScriptRoot '..')).Path
    $Out = [IO.Path]::GetFullPath($Out)
    if ($Out.StartsWith($repo, [StringComparison]::OrdinalIgnoreCase)) { throw 'Recordings stay out of the repository.' }
    New-Item -ItemType Directory -Force $Out | Out-Null
}

# USB devices only, as in phone-tests.ps1.
$usb = @(& $adb devices | Select-Object -Skip 1 | Where-Object { $_ -match "^(\S+)\s+device$" } |
        ForEach-Object { ($_ -split '\s+')[0] } |
        Where-Object { $_ -notmatch ':' -and $_ -notmatch '_adb-tls' -and $_ -notmatch '^emulator-' })
if ($Serial) {
    if ($usb -notcontains $Serial) { throw "'$Serial' is not attached by USB (adb devices)." }
} elseif ($usb.Count -eq 1) {
    $Serial = $usb[0]
} else {
    throw "Expected one phone attached by USB, found $($usb.Count): connect it, or name one with -Serial."
}
$env:ANDROID_SERIAL = $Serial

function Invoke-Phone([string]$command) { (& $adb shell $command | Out-String).Trim() }

function Open-Page([string]$page, [string]$title = 'smooth') {
    Invoke-Phone "am start -W -n $activity --es page $page --es title $title" | Out-Null
    Start-Sleep -Milliseconds 700
}

$size = [regex]::Matches((Invoke-Phone 'wm size'), '(\d+)x(\d+)') | Select-Object -Last 1
$width = [int]$size.Groups[1].Value
$height = [int]$size.Groups[2].Value
$middle = [int]($width / 2)
$low = [int]($height * 0.7)
$high = [int]($height * 0.3)

# --- What the phone is asked to do, as one shell line each, so the timing is the phone's own ---

function Get-Press([int[]]$at, [int]$ms = 600) {
    "input motionevent DOWN $($at[0]) $($at[1]); sleep $($ms / 1000); input motionevent UP $($at[0]) $($at[1])"
}
function Get-Tap([int[]]$at) { "input tap $($at[0]) $($at[1])" }
function Get-Scroll([int]$ms) {
    "input swipe $middle $low $middle $high $ms; sleep 0.2; " +
    "input swipe $middle $high $middle $low $ms; sleep 0.2; input swipe $middle $high $middle $low $ms"
}

# The middle of the element with this text or description, from Android's own view of the screen.
function Find-Element([string]$name) {
    foreach ($try in 1..5) {
        Invoke-Phone 'uiautomator dump /data/local/tmp/zap-ui.xml' | Out-Null
        [xml]$tree = Invoke-Phone 'cat /data/local/tmp/zap-ui.xml'
        $node = $tree.SelectNodes('//node') |
            Where-Object { $_.text -eq $name -or $_.'content-desc' -eq $name } | Select-Object -First 1
        if ($node -and $node.bounds -match '\[(\d+),(\d+)\]\[(\d+),(\d+)\]') {
            return @([int](([int]$Matches[1] + [int]$Matches[3]) / 2), [int](([int]$Matches[2] + [int]$Matches[4]) / 2))
        }
        Start-Sleep -Milliseconds 500
    }
    throw "'$name' is not on the screen."
}

# --- The motions (plan 023, "Phone script"): name, page, seconds, and the input once the page is open ---

$back = {
    param([bool]$release)
    $y = [int]($height / 2)
    $steps = 1..8 | ForEach-Object { "input motionevent MOVE $([int]($width * 0.05 * $_)) $y; sleep 0.06" }
    $home_ = 7..0 | ForEach-Object { "input motionevent MOVE $([int]($width * 0.05 * $_) + 1) $y; sleep 0.03" }
    $parts = @("input motionevent DOWN 1 $y") + $steps
    if (-not $release) { $parts += $home_ }
    ($parts + "input motionevent UP $(if ($release) { [int]($width * 0.4) } else { 1 }) $y") -join '; '
}
$motions = @(
    @{ Name = 'buttons'; Page = 'motion'; Seconds = 12; Input = {
            ('Small', 'Medium', 'Close', 'Tonal', 'Primary' | ForEach-Object { Get-Press (Find-Element $_) }) -join '; sleep 0.6; ' } }
    @{ Name = 'link-tabs'; Page = 'link'; Seconds = 6; Input = {
            $code = Find-Element 'Pairing code'; $qr = Find-Element 'QR code'
            "$(Get-Press $qr); sleep 0.6; $(Get-Press $code); sleep 0.6; $(Get-Tap $qr)" } }
    @{ Name = 'nav'; Page = 'chats'; Seconds = 6; Input = {
            ('Updates', 'Calls', 'Settings', 'Chats' | ForEach-Object { Get-Tap (Find-Element $_) }) -join '; sleep 0.8; ' } }
    @{ Name = 'mic-send'; Page = 'conversation'; Seconds = 8; Input = {
            $field = Find-Element 'Message'; $button = Find-Element 'Record voice message'
            # The keyboard moves the button up, so it is found once more with the field focused.
            Invoke-Phone (Get-Tap $field) | Out-Null; Start-Sleep 1
            $button = Find-Element 'Record voice message'
            "sleep 0.5; input text Hi; sleep 1.5; $(Get-Tap $button)" } }
    @{ Name = 'title'; Page = 'chats'; Seconds = 6; Input = { Get-Scroll 900 } }
    @{ Name = 'player'; Page = 'player'; Seconds = 12; Input = {
            $centre = @($middle, [int]($height / 2))
            Invoke-Phone (Get-Tap $centre) | Out-Null; Start-Sleep 1
            $sound = Find-Element 'Mute'; $seek = [int](Find-Element 'Back 10 seconds')[1] - [int]($width * 0.11)
            "$(Get-Tap $centre); sleep 1; $(Get-Tap $centre); sleep 1; " +
            "input swipe $([int]($width * 0.25)) $seek $([int]($width * 0.75)) $seek 2000; sleep 0.5; " +
            "$(Get-Tap $sound); sleep 0.8; $(Get-Tap $sound)" } }
    @{ Name = 'hero'; Page = 'motion'; Seconds = 4; Input = { Get-Press (Find-Element 'MR') 900 } }
    @{ Name = 'status'; Page = 'motion'; Seconds = 4; Input = { Get-Tap (Find-Element 'Morph') } }
    @{ Name = 'fade-through'; Page = 'motion'; Seconds = 5; Input = {
            $there = Find-Element 'Second tab'; "$(Get-Tap $there); sleep 1.5; $(Get-Tap $there)" } }
    @{ Name = 'shared-axis'; Page = 'motion'; Seconds = 5; Input = {
            $there = Find-Element 'Open sub-screen'
            Invoke-Phone (Get-Tap $there) | Out-Null; Start-Sleep 1
            $return = Find-Element 'Back from sub-screen'; Invoke-Phone (Get-Tap $return) | Out-Null; Start-Sleep 1
            "$(Get-Tap $there); sleep 1.5; $(Get-Tap $return)" } }
    @{ Name = 'back-let-go'; Page = 'motion'; Seconds = 6; Input = {
            Invoke-Phone (Get-Tap (Find-Element 'Open sub-screen')) | Out-Null; Start-Sleep 1; & $back $false } }
    @{ Name = 'back-done'; Page = 'motion'; Seconds = 6; Input = {
            Invoke-Phone (Get-Tap (Find-Element 'Open sub-screen')) | Out-Null; Start-Sleep 1; & $back $true } }
)
if ($Only) {
    $motions = @($motions | Where-Object { $_.Name -eq $Only })
    if (-not $motions) { throw "No motion is named '$Only'." }
}

function Measure-Title {
    $sum = @{ smooth = @(0, 0); switch = @(0, 0) }
    function Measure-Run([string]$title) {
        Open-Page 'chats' $title
        $id = Invoke-Phone "pidof $process"
        if (-not $id) { throw "The sample host's process ($process) is not running." }
        Invoke-Phone "dumpsys gfxinfo $id reset > /dev/null; $(Get-Scroll 300); sleep 0.5" | Out-Null
        $stats = Invoke-Phone "dumpsys gfxinfo $id"
        if ($stats -notmatch "\[$([regex]::Escape($process))\]") { throw "gfxinfo did not report $process." }
        $frames = [int][regex]::Match($stats, 'Total frames rendered: (\d+)').Groups[1].Value
        $janky = [int][regex]::Match($stats, 'Janky frames: (\d+)').Groups[1].Value
        if ($frames -eq 0) { throw 'No frames were drawn: is the phone unlocked?' }
        return @($frames, $janky)
    }
    foreach ($title in 'smooth', 'switch') {
        $run = Measure-Run $title
        Write-Output "Warm-up, ${title}: $($run[1]) of $($run[0]) frames janky"
    }
    foreach ($round in 1..10) {
        foreach ($title in 'smooth', 'switch', 'switch', 'smooth') {
            $run = Measure-Run $title
            $sum[$title][0] += $run[0]
            $sum[$title][1] += $run[1]
        }
    }
    $rate = [regex]::Match((Invoke-Phone 'dumpsys display'), 'renderFrameRate (\d+)').Groups[1].Value
    $share = @{}
    foreach ($title in 'smooth', 'switch') {
        $share[$title] = 100.0 * $sum[$title][1] / $sum[$title][0]
        Write-Output ('{0}: {1} of {2} frames janky, {3:N2} % (20 runs)' -f $title, $sum[$title][1], $sum[$title][0], $share[$title])
    }
    $more = $share['smooth'] - $share['switch']
    Write-Output ('Process {0}, display at {1} Hz. Smooth minus switch: {2:N2} points.' -f $process, $rate, $more)
    Write-Output $(if ($more -le 1.0) { 'PASS: the smooth title ships.' } else { 'FAIL: the switch ships.' })
}

function Save-Motion($motion, [string]$suffix) {
    Open-Page $motion.Page
    $line = & $motion.Input
    $there = "/data/local/tmp/zap-$($motion.Name).mp4"
    # Recording and input start together on the phone; screenrecord stops by itself.
    Invoke-Phone "screenrecord --time-limit $($motion.Seconds) $there & sleep 1; $line; wait" | Out-Null
    & $adb pull $there (Join-Path $Out "$($motion.Name)$suffix.mp4") | Out-Null
    Invoke-Phone "rm -f $there" | Out-Null
    Write-Output "Recorded $($motion.Name)$suffix.mp4"
}

# --- Settings to put back ---

$wasAirplane = (Invoke-Phone 'settings get global airplane_mode_on') -eq '1'
$wasWifi = (Invoke-Phone 'settings get global wifi_on') -ne '0'
$wasData = (Invoke-Phone 'settings get global mobile_data') -eq '1'
$wasScale = Invoke-Phone 'settings get global animator_duration_scale'
if ($Do -eq 'record' -and (Invoke-Phone 'settings get secure navigation_mode') -ne '2') {
    throw 'The phone does not use gesture navigation, so the back gesture cannot be recorded.'
}

function Restore-Scale {
    if ($wasScale -eq 'null' -or -not $wasScale) { Invoke-Phone 'settings delete global animator_duration_scale' | Out-Null }
    else { Invoke-Phone "settings put global animator_duration_scale $wasScale" | Out-Null }
}

try {
    Invoke-Phone 'cmd connectivity airplane-mode enable; svc wifi disable; svc data disable' | Out-Null
    $offline = $false
    foreach ($i in 1..60) {
        if ((Invoke-Phone 'dumpsys connectivity') -match 'Active default network: none') { $offline = $true; break }
        Start-Sleep -Seconds 1
    }
    if (-not $offline) { throw 'The phone is still online after 60 s; nothing was measured or recorded.' }
    Write-Output "Phone $Serial is offline."
    if ($Do -eq 'title') {
        Measure-Title
    } else {
        foreach ($motion in $motions) { Save-Motion $motion '' }
        Invoke-Phone 'settings put global animator_duration_scale 0' | Out-Null
        foreach ($motion in $motions) { Save-Motion $motion '-reduced' }
    }
} finally {
    Restore-Scale
    if (-not $wasAirplane) { Invoke-Phone 'cmd connectivity airplane-mode disable' | Out-Null }
    if ($wasWifi) { Invoke-Phone 'svc wifi enable' | Out-Null }
    if ($wasData) { Invoke-Phone 'svc data enable' | Out-Null }
    Invoke-Phone 'rm -f /data/local/tmp/zap-*' | Out-Null
    Write-Output "Put back: airplane mode $(if ($wasAirplane) { 'on' } else { 'off' }), Wi-Fi $(if ($wasWifi) { 'on' } else { 'off' }), mobile data $(if ($wasData) { 'on' } else { 'off' }), animation speed $(if ($wasScale -eq 'null') { 'as set by Android' } else { $wasScale })."
}
