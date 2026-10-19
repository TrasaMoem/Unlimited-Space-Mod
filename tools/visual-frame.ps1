param(
    [Parameter(Mandatory=$true)][string]$Out,
    [switch]$F3
)

# ACT-Q: take ONE frame with the HUD hidden (or the F3 overlay on top of it) and copy the newest
# screenshot to $Out. Wraps visual-shot.ps1 so a frame is one command instead of four.

$ErrorActionPreference = "Stop"
$dir = Split-Path -Parent $MyInvocation.MyCommand.Path
$root = Split-Path -Parent $dir

$before = Get-ChildItem -Path (Join-Path $root "run_visual\screenshots") -Filter *.png |
    Sort-Object LastWriteTime -Descending | Select-Object -First 1

$args = @("-File", (Join-Path $dir "visual-shot.ps1"), "-WaitMs", "600", "-Shot")
if ($F3) { $args += "-Debug" } else { $args += "-HideHud" }
& powershell -ExecutionPolicy Bypass @args | Out-Null

Start-Sleep -Milliseconds 900

$after = Get-ChildItem -Path (Join-Path $root "run_visual\screenshots") -Filter *.png |
    Sort-Object LastWriteTime -Descending | Select-Object -First 1
if ($null -eq $after) { Write-Output "NO_SCREENSHOT"; exit 1 }
if ($before -and $after.FullName -eq $before.FullName) { Write-Output "NO_NEW_SCREENSHOT"; exit 2 }

$target = $Out
if (-not [System.IO.Path]::IsPathRooted($target)) { $target = Join-Path $root $target }
$dir2 = Split-Path -Parent $target
if (-not (Test-Path $dir2)) { New-Item -ItemType Directory -Path $dir2 -Force | Out-Null }
Copy-Item -Path $after.FullName -Destination $target -Force
Write-Output ("FRAME " + $target)
exit 0
