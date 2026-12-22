<#
.SYNOPSIS
  Compares how smoothly a chat scrolls on the OnePlus with two builds of the debug app (change 025, AC-11).

.DESCRIPTION
  Each run installs its build over the app, opens the chat at -Row and swipes: 4 rounds to warm up, then 6 rounds that
  are measured with Android's gfxinfo. A round is two swipes down and two up. The builds take turns, six runs each. If
  the second build's average share of late ("janky") frames is more than 2 percentage points higher, six more runs each
  are added and all twelve are compared. About 9 minutes, or 18.

  It types and sends nothing. Use the owner's own chat ("You"), find its row first, and tell the owner. The phone must
  be unlocked. The second build stays installed.

.EXAMPLE
  .\scripts\scroll-phone.ps1 -Before C:\Temp\main.apk -After C:\Temp\branch.apk -Row 500,435
#>
param(
    [Parameter(Mandatory)][string]$Before,
    [Parameter(Mandatory)][string]$After,
    [Parameter(Mandatory)][int[]]$Row,
    [string]$Serial,
    [int]$Runs = 6
)
$ErrorActionPreference = 'Stop'
if (-not $env:ANDROID_HOME) { throw 'ANDROID_HOME is not set (docs/system-map.md, "This machine")' }
$adb = Join-Path $env:ANDROID_HOME 'platform-tools\adb.exe'
if ($Serial) { $env:ANDROID_SERIAL = $Serial }
if ($Row.Count -ne 2) { throw '-Row takes the row as x,y.' }

$swipes = @"
am start -W -n com.xenostar.zapfast/.MainActivity > /dev/null; sleep 4
input tap $($Row[0]) $($Row[1]); sleep 2
down() { input swipe 540 800 540 1800 250; sleep 0.3; }
up() { input swipe 540 1800 540 800 250; sleep 0.3; }
round() { down; down; up; up; }
for i in 1 2 3 4; do round; done
p=`$(pidof com.xenostar.zapfast); dumpsys gfxinfo `$p reset > /dev/null
for i in 1 2 3 4 5 6; do round; done
dumpsys gfxinfo `$p | grep -E 'Total frames rendered|Janky frames:'
input keyevent KEYCODE_BACK
"@ -replace "`r", ''

function Measure-Build([string]$apk) {
    # adb reports progress on stderr, which Windows PowerShell can turn into an error under "Stop".
    $ErrorActionPreference = 'Continue'
    $said = (& $adb install -r $apk 2>&1 | Out-String)
    if ($said -notmatch 'Success') { throw "Could not install ${apk}: $said" }
    $answer = (& $adb shell $swipes | Out-String)
    $ErrorActionPreference = 'Stop'
    if ($answer -notmatch 'Total frames rendered: (\d+)') { throw "No frames were counted: $answer" }
    $frames = [int]$Matches[1]
    if ($frames -lt 500 -or $answer -notmatch 'Janky frames: \d+ \(([\d.]+)%\)') { throw "Too few frames ($frames): is the chat open?" }
    [double]::Parse($Matches[1], [Globalization.CultureInfo]::InvariantCulture)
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
if ((Get-Difference) -gt 2) { Write-Output 'More than 2 points higher: as many runs again.'; Add-Runs }
$average = { param($all) [Math]::Round(($all | Measure-Object -Average).Average, 1) }
Write-Output "Average late frames: before $(& $average $shares.Before) %, after $(& $average $shares.After) %, difference $([Math]::Round((Get-Difference), 1)) points."
Write-Output $(if ((Get-Difference) -gt 2) { 'OVER the limit of 2 points.' } else { 'Within the limit of 2 points.' })
