<#
.SYNOPSIS
  Builds the Rust bridge for Android inside WSL2 (TRD §9.2), or with -CheckCore checks that the core fork builds for
  Android without its desktop code. Works from any checkout folder.

.EXAMPLE
  .\scripts\wsl-build-core.ps1            # arm64-v8a
  .\scripts\wsl-build-core.ps1 -WithX86   # also x86_64 for the emulator
  .\scripts\wsl-build-core.ps1 -CheckCore -WithX86   # the core-only check (scripts/check-core.sh), both ABIs
#>
param(
    [switch]$WithX86,
    [switch]$CheckCore,
    [string]$Distro = 'Ubuntu-24.04'
)
$ErrorActionPreference = 'Stop'

$repo = (Resolve-Path (Join-Path $PSScriptRoot '..')).Path
$linuxRepo = wsl.exe -d $Distro -e wslpath -a ($repo -replace '\\', '/')
if ($LASTEXITCODE -ne 0 -or -not $linuxRepo) {
    throw "WSL distribution '$Distro' could not translate '$repo' (is it installed? wsl -l -v)"
}
$linuxRepo = "$linuxRepo".Trim()
# Quote for bash: wrap in single quotes and escape any single quote inside the path.
$quoted = "'" + ($linuxRepo -replace "'", "'\''") + "'"

$script = if ($CheckCore) { 'scripts/check-core.sh' } else { 'scripts/build-core.sh' }
$flag = if ($WithX86) { '--with-x86' } else { '' }
# A login shell loads ~/.profile, which sets ANDROID_NDK_HOME and puts cargo on PATH.
# cargo reports progress on stderr; Windows PowerShell 5.1 would turn that into errors under 'Stop', so the
# exit code decides success instead.
$ErrorActionPreference = 'Continue'
wsl.exe -d $Distro -e bash -lc "cd $quoted && $script $flag" 2>&1 | ForEach-Object { "$_" }
if ($LASTEXITCODE -ne 0) { throw "$script failed with exit code $LASTEXITCODE" }
