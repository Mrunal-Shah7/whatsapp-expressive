<#
.SYNOPSIS
  Records the motions on the OnePlus from the debug app's sample host (change 023).

.DESCRIPTION
  The sample host shows made-up data in a process of its own. While the script runs the phone is in airplane mode with
  Wi-Fi and mobile data off, so no real message can arrive and show in a recording. Airplane mode, Wi-Fi, mobile data
  and the animation speed are put back in every case. Tell the owner first: the phone has no calls or data meanwhile.

  The debug app must be installed, the phone unlocked and attached by USB cable (wireless adb would drop with Wi-Fi).

.EXAMPLE
  .\scripts\motion-phone.ps1 -Out C:\Temp\motion             # every motion, at normal speed and without animations
  .\scripts\motion-phone.ps1 -Out C:\Temp\motion -Only nav   # one of them
#>
param(
    [Parameter(Mandatory)][string]$Out,
    [string]$Serial,
    [string[]]$Only
)
$ErrorActionPreference = 'Stop'
if (-not $env:ANDROID_HOME) { throw 'ANDROID_HOME is not set (docs/system-map.md, "This machine")' }
$adb = Join-Path $env:ANDROID_HOME 'platform-tools\adb.exe'
$activity = 'com.xenostar.zapfast/.sample.SampleHostActivity'

$repo = (Resolve-Path (Join-Path $PSScriptRoot '..')).Path
$Out = [IO.Path]::GetFullPath($Out)
if ($Out.StartsWith($repo, [StringComparison]::OrdinalIgnoreCase)) { throw 'Recordings stay out of the repository.' }
New-Item -ItemType Directory -Force $Out | Out-Null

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

function Open-Page([string]$page) {
    Invoke-Phone "am start -W -n $activity --es page $page" | Out-Null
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

# Something that happens on the open page (change 025, SampleConversation; change 026, SampleChatList; change 027,
# SampleOnboarding).
function Get-Event([string]$name) { "am start -n $activity --es do $name > /dev/null 2>&1" }

# The middle of the element with this text or description, from Android's own view of the screen. -Part: it only has to
# contain the name, as a bubble's description does.
function Find-Element([string]$name, [switch]$Part) {
    foreach ($try in 1..5) {
        Invoke-Phone 'uiautomator dump /data/local/tmp/zap-ui.xml' | Out-Null
        [xml]$tree = Invoke-Phone 'cat /data/local/tmp/zap-ui.xml'
        $node = $tree.SelectNodes('//node') |
            Where-Object {
                $_.text -eq $name -or $_.'content-desc' -eq $name -or ($Part -and $_.'content-desc' -like "*$name*")
            } | Select-Object -First 1
        if ($node -and $node.bounds -match '\[(\d+),(\d+)\]\[(\d+),(\d+)\]') {
            return @([int](([int]$Matches[1] + [int]$Matches[3]) / 2), [int](([int]$Matches[2] + [int]$Matches[4]) / 2))
        }
        Start-Sleep -Milliseconds 500
    }
    throw "'$name' is not on the screen."
}

# A tab in the bar at the bottom: "Chats" is the list's title too.
function Find-Tab([string]$name) {
    Invoke-Phone 'uiautomator dump /data/local/tmp/zap-ui.xml' | Out-Null
    [xml]$tree = Invoke-Phone 'cat /data/local/tmp/zap-ui.xml'
    foreach ($node in $tree.SelectNodes('//node')) {
        if ($node.text -eq $name -and $node.bounds -match '\[(\d+),(\d+)\]\[(\d+),(\d+)\]' -and [int]$Matches[2] -gt $height * 0.8) {
            return @([int](([int]$Matches[1] + [int]$Matches[3]) / 2), [int](([int]$Matches[2] + [int]$Matches[4]) / 2))
        }
    }
    throw "The tab '$name' is not on the screen."
}

# --- The motions (plan 023, "Phone script"): name, page, seconds, and the input once the page is open ---
# screenrecord leaves out the end of a still screen, so each input ends on a change after the one that matters.

$back = {
    param([bool]$release)
    $y = [int]($height / 2)
    $steps = 1..8 | ForEach-Object { "input motionevent MOVE $([int]($width * 0.05 * $_)) $y; sleep 0.06" }
    $home_ = 7..0 | ForEach-Object { "input motionevent MOVE $([int]($width * 0.05 * $_) + 1) $y; sleep 0.03" }
    $parts = @("input motionevent DOWN 1 $y") + $steps
    if (-not $release) { $parts += $home_ }
    ($parts + "input motionevent UP $(if ($release) { [int]($width * 0.4) } else { 1 }) $y") -join '; '
}
# The swipe that docks a reply card on Maya's last bubble.
$reply = {
    $bubble = Find-Element 'Sounds great, see you at 7' -Part
    "input swipe $([int]($width * 0.25)) $($bubble[1]) $([int]($width * 0.75)) $($bubble[1]) 250"
}
# From Welcome to Link, before the recording.
$toLink = {
    Invoke-Phone (Get-Tap (Find-Element 'I understand the risk')) | Out-Null; Start-Sleep -Milliseconds 400
    Invoke-Phone (Get-Tap (Find-Element 'Get started')) | Out-Null; Start-Sleep 1
    Invoke-Phone (Get-Tap (Find-Element 'Continue')) | Out-Null; Start-Sleep 1
}
# A hold that ends beside the button, so that nothing opens.
function Get-Hold([int[]]$at) {
    "input motionevent DOWN $($at[0]) $($at[1]); sleep 0.6; input motionevent MOVE $($at[0]) $($at[1] - 400); " +
    "input motionevent UP $($at[0]) $($at[1] - 400); sleep 0.6"
}
$openChat = { Invoke-Phone (Get-Tap (Find-Element 'Maya Rodriguez')) | Out-Null; Start-Sleep 1 }

$motions = @(
    @{ Name = 'buttons'; Page = 'motion'; Seconds = 12; Input = {
            ('Small', 'Medium', 'Close', 'Tonal', 'Primary' | ForEach-Object { Get-Press (Find-Element $_) }) -join '; sleep 0.6; ' } }
    @{ Name = 'link-tabs'; Page = 'link'; Seconds = 6; Input = {
            $code = Find-Element 'Pairing code'; $qr = Find-Element 'QR code'
            "$(Get-Press $qr); sleep 0.6; $(Get-Press $code); sleep 0.6; $(Get-Tap $qr)" } }
    @{ Name = 'nav'; Page = 'chats'; Seconds = 6; Input = {
            # Once before the recording: right after an install the first visit to a screen stutters.
            $round = ('Updates', 'Calls', 'Settings', 'Chats' | ForEach-Object { Get-Tap (Find-Tab $_) }) -join '; sleep 0.8; '
            Invoke-Phone $round | Out-Null; Start-Sleep 1
            $round } }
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
    @{ Name = 'status'; Page = 'motion'; Seconds = 4; Input = {
            $morph = Find-Element 'Morph'; "$(Get-Tap $morph); sleep 1.5; $(Get-Tap $morph)" } }
    @{ Name = 'fade-through'; Page = 'motion'; Seconds = 5; Input = {
            $there = Find-Element 'Second tab'
            Invoke-Phone (Get-Tap $there) | Out-Null; Start-Sleep 1
            $return = Find-Element 'First tab'; Invoke-Phone (Get-Tap $return) | Out-Null; Start-Sleep 1
            "$(Get-Tap $there); sleep 1.5; $(Get-Tap $return)" } }
    @{ Name = 'shared-axis'; Page = 'motion'; Seconds = 5; Input = {
            $there = Find-Element 'Open sub-screen'
            Invoke-Phone (Get-Tap $there) | Out-Null; Start-Sleep 1
            $return = Find-Element 'Back from sub-screen'; Invoke-Phone (Get-Tap $return) | Out-Null; Start-Sleep 1
            "$(Get-Tap $there); sleep 1.5; $(Get-Tap $return)" } }
    @{ Name = 'back-let-go'; Page = 'motion'; Seconds = 6; Input = {
            Invoke-Phone (Get-Tap (Find-Element 'Open sub-screen')) | Out-Null; Start-Sleep 1; & $back $false } }
    @{ Name = 'back-done'; Page = 'motion'; Seconds = 6; Input = {
            Invoke-Phone (Get-Tap (Find-Element 'Open sub-screen')) | Out-Null; Start-Sleep 1; & $back $true } }
    # The conversation (change 025)
    @{ Name = 'message'; Page = 'conversation'; Seconds = 7; Input = {
            "$(Get-Event 'message'); sleep 1.5; $(Get-Event 'message'); sleep 1.5" } }
    @{ Name = 'three'; Page = 'conversation'; Seconds = 7; Input = {
            "$(Get-Event 'three'); sleep 1.5; $(Get-Event 'three'); sleep 1.5" } }
    @{ Name = 'own'; Page = 'conversation'; Seconds = 8; Input = {
            # Sent from the box, twice quickly.
            Invoke-Phone (Get-Tap (Find-Element 'Message')) | Out-Null; Start-Sleep 1
            Invoke-Phone 'input text Hi' | Out-Null
            $send = Find-Element 'Send'
            "sleep 0.5; $(Get-Tap $send); sleep 1.5; $(Get-Event 'own'); $(Get-Event 'own'); sleep 1.5" } }
    @{ Name = 'typing'; Page = 'group'; Seconds = 7; Input = {
            "$(Get-Event 'typing'); sleep 2; $(Get-Event 'message'); sleep 1.5" } }
    @{ Name = 'reaction'; Page = 'conversation'; Seconds = 7; Input = {
            "$(Get-Event 'react'); sleep 2.5; $(Get-Event 'react'); sleep 2" } }
    @{ Name = 'reply-card'; Page = 'conversation'; Seconds = 8; Input = {
            $swipe = & $reply
            Invoke-Phone $swipe | Out-Null; Start-Sleep 1
            $close = Find-Element 'Cancel reply'; Invoke-Phone (Get-Tap $close) | Out-Null; Start-Sleep 1
            "$swipe; sleep 1.5; $(Get-Tap $close); sleep 1; $swipe; sleep 1" } }
    @{ Name = 'preview-card'; Page = 'conversation'; Seconds = 9; Input = {
            Invoke-Phone (Get-Event 'preview') | Out-Null; Start-Sleep 3
            $close = Find-Element 'Remove preview'; Invoke-Phone (Get-Tap $close) | Out-Null; Start-Sleep 1
            "$(Get-Event 'preview'); sleep 3; $(Get-Tap $close); sleep 1.5" } }
    @{ Name = 'conv-buttons'; Page = 'conversation'; Seconds = 10; Input = {
            Invoke-Phone (Get-Tap (Find-Element 'Message')) | Out-Null; Start-Sleep 1
            Invoke-Phone 'input text Hi' | Out-Null
            # Far enough up for the jump button, above the keyboard.
            $up = "input swipe $middle $high $middle $([int]($height * 0.55)) 150; sleep 0.3"
            Invoke-Phone "$up; $up; $up; $up" | Out-Null; Start-Sleep 1
            $arrow = Find-Element 'Back'; $jump = Find-Element 'Scroll to newest message'; $send = Find-Element 'Send'
            # Held, then slid off, so the chat stays.
            "input motionevent DOWN $($arrow[0]) $($arrow[1]); sleep 0.6; " +
            "input motionevent MOVE $middle $middle; input motionevent UP $middle $middle; sleep 0.6; " +
            "$(Get-Press $jump); sleep 1.2; $(Get-Press $send); sleep 1.5" } }
    @{ Name = 'chat-open'; Page = 'chats'; Seconds = 6; Input = {
            $row = Find-Element 'Maya Rodriguez'
            "$(Get-Tap $row); sleep 2; $(Get-Event 'message'); sleep 1" } }
    @{ Name = 'chat-back'; Page = 'chats'; Seconds = 6; Input = {
            $row = Find-Element 'Maya Rodriguez'
            & $openChat
            $arrow = Find-Element 'Back'
            "$(Get-Tap $arrow); sleep 1.5; $(Get-Tap $row); sleep 1" } }
    @{ Name = 'chat-back-let-go'; Page = 'chats'; Seconds = 7; Input = { & $openChat; & $back $false } }
    @{ Name = 'chat-back-done'; Page = 'chats'; Seconds = 6; Input = { & $openChat; & $back $true } }
    # The chat list and the tabs (change 026)
    @{ Name = 'row-press'; Page = 'chats'; Seconds = 7; Input = {
            # Held so long that nothing opens; then held and slid off.
            $row = Find-Element 'Lena Fischer'
            "$(Get-Press $row 900); sleep 0.8; input motionevent DOWN $($row[0]) $($row[1]); sleep 0.6; " +
            "input motionevent MOVE $($row[0]) $($row[1] - 150); input motionevent MOVE $($row[0]) $($row[1] - 400); " +
            "input motionevent UP $($row[0]) $($row[1] - 400); sleep 0.8" } }
    @{ Name = 'chat-near'; Page = 'chats'; Seconds = 7; Input = {
            "$(Get-Event 'chat-near'); sleep 1.5; $(Get-Event 'chat-near'); sleep 1.5" } }
    @{ Name = 'chat-far'; Page = 'chats'; Seconds = 7; Input = {
            "$(Get-Event 'chat-far'); sleep 1.5; $(Get-Event 'chat-far'); sleep 1.5" } }
    @{ Name = 'chat-read'; Page = 'chats'; Seconds = 7; Input = {
            "$(Get-Event 'chat-read'); sleep 1.5; $(Get-Event 'chat-read'); sleep 1.5" } }
    @{ Name = 'chat-gone'; Page = 'chats'; Seconds = 7; Input = {
            "$(Get-Event 'chat-gone'); sleep 1.5; $(Get-Event 'chat-gone'); sleep 1.5" } }
    @{ Name = 'chat-ten'; Page = 'chats'; Seconds = 8; Input = {
            "$(Get-Event 'chat-ten'); sleep 3; $(Get-Event 'chat-near'); sleep 1" } }
    @{ Name = 'chat-near-scrolled'; Page = 'chats'; Seconds = 9; Input = {
            Invoke-Phone "input swipe $middle $low $middle $high 600" | Out-Null; Start-Sleep 1
            "$(Get-Event 'chat-near'); sleep 1.5; $(Get-Event 'chat-first'); sleep 1.5; $(Get-Event 'chat-near'); sleep 1" } }
    @{ Name = 'tab-back'; Page = 'chats'; Seconds = 10; Input = {
            $calls = Find-Tab 'Calls'; $chats = Find-Tab 'Chats'
            Invoke-Phone "$(Get-Tap $calls); sleep 1; $(Get-Tap $chats)" | Out-Null; Start-Sleep 1
            "$(Get-Tap $calls); sleep 1; $(Get-Tap $chats); sleep 1; $(Get-Tap $calls); sleep 1; " +
            "$(& $back $false); sleep 0.8; $(& $back $true); sleep 1" } }
    # From Welcome to the chats (change 027)
    @{ Name = 'onb-steps'; Page = 'onboarding'; Seconds = 9; Input = {
            $tick = Find-Element 'I understand the risk'; $start = Find-Element 'Get started'
            Invoke-Phone "$(Get-Tap $tick); sleep 0.4; $(Get-Tap $start)" | Out-Null; Start-Sleep 1
            $next = Find-Element 'Continue'; $arrow = Find-Element 'Back'
            Invoke-Phone (Get-Tap $arrow) | Out-Null; Start-Sleep 1
            "$(Get-Tap $start); sleep 1.2; $(Get-Tap $next); sleep 1.2; $(Get-Tap $arrow); sleep 1.2; $(Get-Tap $arrow); sleep 1.2" } }
    @{ Name = 'onb-back'; Page = 'onboarding'; Seconds = 9; Input = {
            & $toLink; "$(& $back $false); sleep 1; $(& $back $true); sleep 1" } }
    @{ Name = 'onb-buttons'; Page = 'onboarding'; Seconds = 9; Input = {
            Invoke-Phone (Get-Tap (Find-Element 'I understand the risk')) | Out-Null; Start-Sleep -Milliseconds 400
            Invoke-Phone (Get-Tap (Find-Element 'Get started')) | Out-Null; Start-Sleep 1
            ('Not now', 'Allow', 'Continue', 'Back' | ForEach-Object { Get-Hold (Find-Element $_) }) -join '; ' } }
    @{ Name = 'onb-heroes'; Page = 'onboarding'; Seconds = 7; Input = {
            # The large shape has no name: its middle is half the width, and as far down as the status bar and 169 dp.
            $tick = Find-Element 'I understand the risk'; $start = Find-Element 'Get started'
            "$(Get-Press @($middle, [int]($height * 0.21)) 1200); sleep 0.8; $(Get-Tap $tick); sleep 0.6; $(Get-Hold $start)" } }
    @{ Name = 'onb-link-buttons'; Page = 'onboarding'; Seconds = 6; Input = {
            & $toLink
            Invoke-Phone (Get-Event 'code') | Out-Null; Start-Sleep 2
            ('Copy code', 'Back' | ForEach-Object { Get-Hold (Find-Element $_) }) -join '; ' } }
    @{ Name = 'onb-tabs'; Page = 'onboarding'; Seconds = 9; Input = {
            & $toLink
            $qr = Find-Element 'QR code'; $code = Find-Element 'Pairing code'
            Invoke-Phone (Get-Tap $qr) | Out-Null; Start-Sleep 1
            $instead = Find-Element 'Use a pairing code instead'
            Invoke-Phone (Get-Tap $code) | Out-Null; Start-Sleep 1
            "$(Get-Tap $qr); sleep 1.2; $(Get-Tap $code); sleep 1.2; $(Get-Tap $qr); sleep 1.2; $(Get-Tap $instead); sleep 1.2" } }
    @{ Name = 'onb-card'; Page = 'onboarding'; Seconds = 11; Input = {
            & $toLink
            "$(Get-Event 'code'); sleep 2; $(Get-Event 'renew'); sleep 3; $(Get-Event 'expire'); sleep 1.5; $(Get-Event 'code'); sleep 1.5" } }
    @{ Name = 'onb-qr'; Page = 'onboarding'; Seconds = 8; Input = {
            & $toLink
            Invoke-Phone (Get-Tap (Find-Element 'QR code')) | Out-Null; Start-Sleep 1
            "$(Get-Event 'qr'); sleep 2; $(Get-Event 'qr'); sleep 2" } }
    @{ Name = 'onb-linked'; Page = 'onboarding'; Seconds = 14; Input = {
            & $toLink
            # "Open chats" is where "Continue" was, at the bottom.
            $open = @($middle, [int]($height * 0.92))
            "$(Get-Event 'linked'); sleep 3; $(Get-Press @($middle, [int]($height * 0.25)) 900); sleep 0.6; " +
            "$(Get-Event 'synced'); sleep 1.5; $(Get-Tap $open); sleep 1.5; $(Get-Event 'unlinked'); sleep 1.5" } }
    @{ Name = 'fail'; Page = 'conversation'; Seconds = 6; Input = { "$(Get-Event 'fail'); sleep 3" } }
)
if ($Only) {
    $motions = @($motions | Where-Object { $Only -contains $_.Name })
    if (-not $motions) { throw "No motion is named '$Only'." }
}

function Save-Motion($motion, [string]$suffix) {
    # Android cannot read a screen that never rests (Welcome breathes), so its elements are found with animations off.
    $speed = Invoke-Phone 'settings get global animator_duration_scale'
    $restless = $motion.Page -eq 'onboarding' -and $speed -ne '0'
    if ($restless) { Invoke-Phone 'settings put global animator_duration_scale 0' | Out-Null }
    Open-Page $motion.Page
    $line = & $motion.Input
    if ($restless) { Invoke-Phone 'settings put global animator_duration_scale 1; sleep 0.5' | Out-Null }
    $there = "/data/local/tmp/zap-$($motion.Name).mp4"
    # Recording and input start together on the phone; screenrecord stops by itself.
    # 720 wide: the phone's encoder refuses its full 1080 (2026-12-22).
    $size720 = "720x$([int][Math]::Floor($height * 720 / $width / 2) * 2)"
    $said = Invoke-Phone "screenrecord --size $size720 --time-limit $($motion.Seconds) $there 2>&1 & sleep 1; $line; wait"
    if ($said -match 'Encoder failed') { throw "The phone could not record $($motion.Name): $said" }
    # adb reports the transfer on stderr, which Windows PowerShell can turn into an error under "Stop".
    $ErrorActionPreference = 'Continue'
    & $adb pull $there (Join-Path $Out "$($motion.Name)$suffix.mp4") 2>&1 | Out-Null
    $pulled = $LASTEXITCODE
    $ErrorActionPreference = 'Stop'
    if ($pulled -ne 0) { throw "Could not copy $($motion.Name) from the phone." }
    Invoke-Phone "rm -f $there" | Out-Null
    Write-Output "Recorded $($motion.Name)$suffix.mp4"
}

# --- Settings to put back ---

$wasAirplane = (Invoke-Phone 'settings get global airplane_mode_on') -eq '1'
$wasWifi = (Invoke-Phone 'settings get global wifi_on') -ne '0'
$wasData = (Invoke-Phone 'settings get global mobile_data') -eq '1'
# Unset means 1. It is put back as 1, never deleted: after a delete Android can go on using the last value, 0, so every
# app's animations would stay off (2026-12-22).
$wasScale = Invoke-Phone 'settings get global animator_duration_scale'
if (-not $wasScale -or $wasScale -eq 'null') { $wasScale = '1' }
if ((Invoke-Phone 'settings get secure navigation_mode') -ne '2') {
    throw 'The phone does not use gesture navigation, so the back gesture cannot be recorded.'
}

function Restore-Scale {
    Invoke-Phone "settings put global animator_duration_scale $wasScale" | Out-Null
}

try {
    Invoke-Phone 'cmd connectivity airplane-mode enable; svc wifi disable; svc data disable' | Out-Null
    $offline = $false
    foreach ($i in 1..60) {
        if ((Invoke-Phone 'dumpsys connectivity') -match 'Active default network: none') { $offline = $true; break }
        Start-Sleep -Seconds 1
    }
    if (-not $offline) { throw 'The phone is still online after 60 s; nothing was recorded.' }
    Write-Output "Phone $Serial is offline."
    foreach ($motion in $motions) { Save-Motion $motion '' }
    Invoke-Phone 'settings put global animator_duration_scale 0' | Out-Null
    foreach ($motion in $motions) { Save-Motion $motion '-reduced' }
} finally {
    Restore-Scale
    if (-not $wasAirplane) { Invoke-Phone 'cmd connectivity airplane-mode disable' | Out-Null }
    if ($wasWifi) { Invoke-Phone 'svc wifi enable' | Out-Null }
    if ($wasData) { Invoke-Phone 'svc data enable' | Out-Null }
    Invoke-Phone 'rm -f /data/local/tmp/zap-*' | Out-Null
    # Read back from the phone, not from what was asked for: a pulled cable would leave it offline.
    $now = Invoke-Phone 'settings get global airplane_mode_on; settings get global wifi_on; settings get global mobile_data; settings get global animator_duration_scale'
    $want = "$([int]$wasAirplane) $([int]$wasWifi) $([int]$wasData) $wasScale"
    if ((($now -split '\s+') -join ' ') -eq $want) {
        Write-Output "Put back (airplane mode, Wi-Fi, mobile data, animation speed): $want"
    } else {
        Write-Warning "The phone's settings are NOT as before. Airplane mode, Wi-Fi, mobile data, animation speed were: $want; now: $now. Put them back by hand."
    }
}
