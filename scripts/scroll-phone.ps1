<#
.SYNOPSIS
  Measures on the OnePlus how smoothly a chat scrolls (change 025, AC-11), the chat list scrolls, or the tabs change
  (change 026, AC-9).

.DESCRIPTION
  -What chat (the default): each run installs its build over the app, finds the chat named -Chat in the list, opens it, checks that it is the one
  that opened, and swipes: 4 rounds to warm up, then 6 rounds that
  are measured with Android's gfxinfo. A round is two swipes down and two up. The builds take turns, six runs each. If
  the second build's average share of late ("janky") frames is more than 2 percentage points higher, six more runs each
  are added and all twelve are compared. About 9 minutes, or 18.

  -What list: the build -After only. The same swipes on the chat list, 4 rounds to warm up and 6 measured, three times.
  At most 1 % of the frames may be late on average. About 2 minutes.

  -What tabs: both builds in turns, three runs each: Updates, Calls, Settings, Chats, 2 rounds to warm up and 6 measured.
  At most 2 percentage points more late frames than -Before. About 5 minutes. Neither of the two opens a chat.

  -Compile lets Android compile the app after each install, as it does by itself after some days (docs/testing.md):
  without it a fresh install is slower than what the owner uses.

  It types and sends nothing, and prints no names. For a chat, use the owner's own ("You"). Tell the owner first: this
  is the real app, online, and a chat that is open counts as read. The phone must be unlocked and be left alone. The
  build -After stays installed.

.EXAMPLE
  .\scripts\scroll-phone.ps1 -Before C:\Temp\main.apk -After C:\Temp\branch.apk
  .\scripts\scroll-phone.ps1 -What list -Compile -After C:\Temp\branch.apk
  .\scripts\scroll-phone.ps1 -What tabs -Compile -Before C:\Temp\main.apk -After C:\Temp\branch.apk
#>
param(
    [string]$Before,
    [Parameter(Mandatory)][string]$After,
    [ValidateSet('chat', 'list', 'tabs')][string]$What = 'chat',
    [switch]$Compile,
    [string]$Chat = 'You',
    [string]$Serial,
    [int]$Runs = $(if ($What -eq 'chat') { 6 } else { 3 })
)
$ErrorActionPreference = 'Stop'
if ($What -ne 'list' -and -not $Before) { throw "-What $What compares two builds: name the one before with -Before." }
$leastFrames = if ($What -eq 'tabs') { 100 } else { 500 }
if (-not $env:ANDROID_HOME) { throw 'ANDROID_HOME is not set (docs/system-map.md, "This machine")' }
$adb = Join-Path $env:ANDROID_HOME 'platform-tools\adb.exe'
if ($Serial) { $env:ANDROID_SERIAL = $Serial }

$swipes = @"
down() { input swipe 540 800 540 1800 250; sleep 0.3; }
up() { input swipe 540 1800 540 800 250; sleep 0.3; }
# Swipes and taps only ever go to ZapFast: if another window comes to the front, it stops.
here() { dumpsys window 2>/dev/null | grep -q 'mCurrentFocus=.*com.xenostar.zapfast/' || { echo LEFT; exit 1; }; }
round() { here; down; down; up; up; }
START
for i in WARM; do round; done
p=`$(pidof com.xenostar.zapfast); dumpsys gfxinfo `$p reset > /dev/null
for i in 1 2 3 4 5 6; do round; done
dumpsys gfxinfo `$p | grep -E 'Total frames rendered|Janky frames:'
input keyevent KEYCODE_HOME
"@ -replace "`r", ''

# The chat list starts at its top, where a swipe down would pull to reconnect: one swipe up first, and up comes first.
$swipes = switch ($What) {
    'chat' { $swipes.Replace('START', '').Replace('WARM', '1 2 3 4') }
    'list' { $swipes.Replace('here; down; down; up; up;', 'here; up; up; down; down;').Replace('START', 'up; up').Replace('WARM', '1 2 3 4') }
    'tabs' { $swipes.Replace('here; down; down; up; up;', 'TAPS').Replace('START', '').Replace('WARM', '1 2') }
}

# What the app shows now. It holds real names: nothing of it is printed.
function Get-Screen {
    foreach ($try in 1..5) {
        $dump = (& $adb shell 'uiautomator dump /data/local/tmp/zap-ui.xml > /dev/null; cat /data/local/tmp/zap-ui.xml; rm -f /data/local/tmp/zap-ui.xml' | Out-String)
        if ($dump -match '<hierarchy') { return [xml]$dump }
        Start-Sleep -Milliseconds 500
    }
    throw 'The screen could not be read.'
}

function Test-InChat([xml]$screen) { $null -ne $screen.SelectSingleNode("//node[@class='android.widget.EditText']") }

function Open-App {
    & $adb shell 'am force-stop com.xenostar.zapfast; am start -W -n com.xenostar.zapfast/.MainActivity > /dev/null; sleep 5' | Out-Null
    $list = Get-Screen
    if (Test-InChat $list) { throw 'The app opened in a chat instead of the chat list.' }
    $list
}

# A tap on each tab, by its name in the bar at the bottom: "Chats" is the list's title too.
function Get-TabTaps([xml]$screen) {
    $taps = foreach ($name in 'Updates', 'Calls', 'Settings', 'Chats') {
        $spots = foreach ($node in $screen.SelectNodes('//node')) {
            if ($node.text -ceq $name -and $node.bounds -match '\[(\d+),(\d+)\]\[(\d+),(\d+)\]' -and [int]$Matches[2] -gt 1800) {
                "here; input tap $([int](([int]$Matches[1] + [int]$Matches[3]) / 2)) $([int](([int]$Matches[2] + [int]$Matches[4]) / 2)); sleep 0.7;"
            }
        }
        if (@($spots).Count -ne 1) { throw "The tab '$name' is not in the bar once." }
        $spots
    }
    $taps -join ' '
}

# The chat list must be longer than the script scrolls. On a short one a swipe down would reach the top and pull to
# reconnect.
function Test-LongList {
    $shown = foreach ($more in 3, 1) {
        foreach ($i in 1..$more) { & $adb shell 'input swipe 540 1800 540 800 250; sleep 0.8' | Out-Null }
        @((Get-Screen).SelectNodes('//node') | ForEach-Object { $_.text + $_.bounds }) -join '|'
    }
    $shown[0] -cne $shown[1]
}

# Opens the chat by its name, wherever its row is by now, and goes on only if that is the one that opened.
function Open-Chat {
    $list = Open-App
    $row = @($list.SelectNodes('//node') | Where-Object { $_.text -ceq $Chat })
    if ($row.Count -ne 1 -or $row[0].bounds -notmatch '\[(\d+),(\d+)\]\[(\d+),(\d+)\]') { throw "'$Chat' is not in the list once." }
    & $adb shell "input tap $([int](([int]$Matches[1] + [int]$Matches[3]) / 2)) $([int](([int]$Matches[2] + [int]$Matches[4]) / 2)); sleep 2" | Out-Null
    $open = Get-Screen
    # In the top bar only: a quote further down can name the same person.
    $title = @($open.SelectNodes('//node') | Where-Object {
            $_.text -ceq $Chat -and $_.bounds -match '\]\[\d+,(\d+)\]' -and [int]$Matches[1] -lt 330
        })
    if (-not (Test-InChat $open) -or $title.Count -lt 1) {
        & $adb shell 'input keyevent KEYCODE_HOME' | Out-Null
        throw "The chat that opened is not '$Chat': stopped."
    }
}

function Measure-Build([string]$apk) {
    # adb reports progress on stderr, which Windows PowerShell can turn into an error under "Stop".
    $ErrorActionPreference = 'Continue'
    $said = (& $adb install -r $apk 2>&1 | Out-String)
    if ($said -notmatch 'Success') { throw "Could not install ${apk}: $said" }
    if ($Compile) {
        $said = (& $adb shell 'cmd package compile -m speed -f com.xenostar.zapfast' | Out-String)
        if ($said -notmatch 'Success') { throw "Android could not compile the app: $said" }
    }
    $steps = $swipes
    if ($What -eq 'chat') { Open-Chat } else { $list = Open-App }
    if ($What -ne 'chat') {
        # Also for the list: the tabs show that this is the chat list, and not a lock screen or a dialog.
        $taps = Get-TabTaps $list
        $steps = $swipes.Replace('TAPS', $taps)
    }
    if ($What -eq 'list' -and -not $script:long) {
        if (-not (Test-LongList)) { throw 'The chat list is too short to be scrolled without reaching its top.' }
        $script:long = $true
        Open-App | Out-Null
    }
    $answer = (& $adb shell $steps | Out-String)
    $ErrorActionPreference = 'Stop'
    if ($answer -match 'LEFT') { throw 'Another window came to the front: stopped.' }
    if ($answer -notmatch 'Total frames rendered: (\d+)') { throw "No frames were counted: $answer" }
    $frames = [int]$Matches[1]
    if ($frames -lt $leastFrames -or $answer -notmatch 'Janky frames: \d+ \(([\d.]+)%\)') { throw "Too few frames ($frames): is the $What on the screen?" }
    [double]::Parse($Matches[1], [Globalization.CultureInfo]::InvariantCulture)
}

if ($What -eq 'list') {
    $late = foreach ($i in 1..$Runs) {
        $share = Measure-Build $After
        Write-Host "Run ${i}: $share %"
        $share
    }
    $mean = [Math]::Round(($late | Measure-Object -Average).Average, 2)
    Write-Output "Average late frames: $mean %."
    Write-Output $(if ($mean -gt 1) { 'OVER the limit of 1 %.' } else { 'Within the limit of 1 %.' })
    return
}

$shares = @{ Before = @(); After = @() }
function Add-Runs {
    foreach ($i in 1..$Runs) {
        $shares.Before += Measure-Build $Before
        $shares.After += Measure-Build $After
        Write-Output "Run $($shares.After.Count): before $($shares.Before[-1]) %, after $($shares.After[-1]) %"
    }
}
function Get-Difference {
    ($shares.After | Measure-Object -Average).Average - ($shares.Before | Measure-Object -Average).Average
}

Add-Runs
if ($What -eq 'chat' -and (Get-Difference) -gt 2) { Write-Output 'More than 2 points higher: as many runs again.'; Add-Runs }
$average = { param($all) [Math]::Round(($all | Measure-Object -Average).Average, 1) }
Write-Output "Average late frames: before $(& $average $shares.Before) %, after $(& $average $shares.After) %, difference $([Math]::Round((Get-Difference), 1)) points."
Write-Output $(if ((Get-Difference) -gt 2) { 'OVER the limit of 2 points.' } else { 'Within the limit of 2 points.' })
