param(
    [Parameter(Mandatory = $true)][string]$Type,
    [int]$Up = 70,
    [int]$Pitch = 50,
    [switch]$NoTeleport,
    [switch]$Ground
)

# In-game verification helper: /usp typetest <type> -> wait for the teleport in latest.log ->
# spectator -> hover above the landing spot looking down at a fixed pitch -> screenshot.
$root = Split-Path -Parent $PSScriptRoot
$log = Join-Path $root "run\logs\latest.log"
$post = Join-Path $root "tools\mc-post.ps1"

function Post([string]$text, [int]$waitMs = 600) {
    if ($text -ne "") {
        & powershell -NoProfile -ExecutionPolicy Bypass -File $post -Text $text -WaitMs $waitMs | Out-Null
    } else {
        & powershell -NoProfile -ExecutionPolicy Bypass -File $post -WaitMs $waitMs | Out-Null
    }
}

function ReadLog([string]$p) {
    try {
        $fs = [IO.File]::Open($p, [IO.FileMode]::Open, [IO.FileAccess]::Read, [IO.FileShare]::ReadWrite)
        $sr = New-Object IO.StreamReader($fs)
        $t = $sr.ReadToEnd(); $sr.Close(); $fs.Close(); return $t
    } catch { return "" }
}

if (-not $NoTeleport) {
    $before = 0
    if (Test-Path $log) { $before = ([regex]::Matches((ReadLog $log), "usp\] Teleported")).Count }
    Post "/usp typetest $Type" 500
    $sw = [Diagnostics.Stopwatch]::StartNew()
    $ok = $false
    while ($sw.Elapsed.TotalSeconds -lt 160) {
        Start-Sleep -Seconds 2
        $txt = ReadLog $log
        $after = ([regex]::Matches($txt, "usp\] Teleported")).Count
        if ($after -gt $before) { $ok = $true; break }
    }
    Write-Output ("teleport=" + $ok + " wait=" + [int]$sw.Elapsed.TotalSeconds + "s")
    if (-not $ok) { return }
    Start-Sleep -Seconds 5
}

Post "/gamemode spectator" 500
Start-Sleep -Milliseconds 600
if ($Ground) {
    Post "/tp @s ~ ~12 ~ 0 35" 1200
} else {
    Post "/tp @s ~ ~$Up ~ 0 $Pitch" 1500
}
Start-Sleep -Seconds 3
& powershell -NoProfile -ExecutionPolicy Bypass -File $post -WaitMs 300 | Out-Null
& powershell -NoProfile -ExecutionPolicy Bypass -File $post -Shot | Out-Null
Start-Sleep -Milliseconds 800
$shot = Get-ChildItem (Join-Path $root "run\screenshots\*.png") | Sort-Object LastWriteTime | Select-Object -Last 1
Write-Output ("SHOT: " + $shot.FullName + " " + $shot.Length)
