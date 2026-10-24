# ACT-3 E, second pass: the lava pool, a shore frame that actually looks at the water, and a
# two-shot F3 pair per family.
#
# WHY THE SECOND PASS EXISTS (all three measured, not guessed):
#  * the first "lava" camera was pointed at the highest lavaMask column (0.83) and the frame showed
#    no lava at all. lavaMask is eligibility; a pool is only built on a designated oasis chunk
#    (Act3LavaSite replayed that predicate and printed six real sites);
#  * the first OCEANIC shore frame looked ALONG the beach, not at the water;
#  * the F3 overlay is a game-state toggle and a posted press is occasionally lost, so one family's
#    "_5_f3" frame came back with no overlay at all. Two consecutive frames with one press between
#    them are complementary by construction: exactly one of them carries the overlay.

param(
    [string]$Only = ""
)

$ErrorActionPreference = "Stop"
$root = "C:\Users\trasa\OneDrive\Desktop\UnlimitedSpace project full\unlimitedSpaceFolder"
$shots = Join-Path $root "run_visual\screenshots"
$out = Join-Path $root "docs\visual\shots\it3"
$log = Join-Path $root "_act3_client3.log"

function Post([string]$text, [int]$wait = 900) {
    & (Join-Path $root "tools\mc-post.ps1") -Text $text -WaitMs $wait | Out-Null
}

function Shot([string]$name, [int]$settle = 10000) {
    Start-Sleep -Milliseconds $settle
    & (Join-Path $root "tools\mc-post.ps1") -Shot | Out-Null
    Start-Sleep -Milliseconds 800
    $newest = Get-ChildItem $shots -Filter *.png | Sort-Object LastWriteTime -Descending |
              Select-Object -First 1
    if (-not $newest) { Write-Output "  !! no screenshot for $name"; return }
    Move-Item -Force $newest.FullName (Join-Path $out ($name + ".png"))
    Write-Output ("  " + $name)
}

function Tp([string]$dim, [int]$x, [int]$y, [int]$z, [int]$yaw, [int]$pitch, [int]$wait = 3000) {
    Post ("/execute in " + $dim + " run tp @s " + $x + " " + $y + " " + $z + " " + $yaw + " " + $pitch) $wait
}

# ---- 1. the lava pool on VOLCANIC_system_0000_planet_00 (site from Act3LavaSite) ----
if ($Only -eq "" -or $Only -eq "LAVA") {
    $dim = "unlimitedspace:planet/system_0000_planet_00/surface"
    Write-Output "== LAVA"
    Tp $dim -9768 250 -1896 0 30 9000
    Post "/time set noon" 400
    Post "/gamemode spectator @s" 400
    Tp $dim -9768 70 -1896 0 25 3500
    Shot "VOLCANIC_system_0000_planet_00_4_lava"
    Tp $dim -9768 84 -1896 0 45 3000
    Shot "VOLCANIC_system_0000_planet_00_4_lava_aerial"
    # a second site, in case the first pool is behind a ridge
    Tp $dim -5384 90 -2392 0 30 3500
    Shot "VOLCANIC_system_0000_planet_00_4_lava_b"
}

# ---- 2. OCEANIC: stand at the water's edge and look in four directions ----
if ($Only -eq "" -or $Only -eq "OCEANIC") {
    $dim = "unlimitedspace:planet/system_0001_planet_01/surface"
    Write-Output "== OCEANIC shore"
    Tp $dim -2208 150 -4000 0 30 9000
    Post "/gamemode spectator @s" 400
    foreach ($yaw in 0, 90, 180, 270) {
        Tp $dim -2208 86 -4000 $yaw -8 2600
        Shot ("OCEANIC_system_0001_planet_01_4_shore_y" + $yaw)
    }
}

# ---- 3. F3 pairs ----
$plan = @(
    @{ f = "FOREST";   sys = 13; code = "system_0013_planet_01"; g = @(3744, 61, -3552) },
    @{ f = "BARREN";   sys = 0;  code = "system_0000_planet_01"; g = @(-1312, 73, -480) },
    @{ f = "ROCKY";    sys = 2;  code = "system_0002_planet_01"; g = @(-544, 63, -800) },
    @{ f = "OCEANIC";  sys = 1;  code = "system_0001_planet_01"; g = @(2208, 99, -3104) },
    @{ f = "VOLCANIC"; sys = 0;  code = "system_0000_planet_00"; g = @(2592, 56, -3936) },
    @{ f = "ICE";      sys = 0;  code = "system_0000_planet_03"; g = @(-1248, 73, -3232) },
    @{ f = "DESERT";   sys = 5;  code = "system_0005_planet_01"; g = @(-2016, 73, -608) }
)

foreach ($w in $plan) {
    if ($Only -ne "" -and $Only -ne $w.f -and $Only -ne "F3") { continue }
    $dim = "unlimitedspace:planet/" + $w.code + "/surface"
    $g = $w.g
    Write-Output ("== F3 " + $w.f)
    Tp $dim ([int]$g[0]) ([int]$g[1]) ([int]$g[2]) 0 5 4000
    & (Join-Path $root "tools\mc-post.ps1") -Debug | Out-Null
    Shot ($w.f + "_" + $w.code + "_5_f3a") 10000
    & (Join-Path $root "tools\mc-post.ps1") -Debug | Out-Null
    Shot ($w.f + "_" + $w.code + "_5_f3b") 10000
    & (Join-Path $root "tools\mc-post.ps1") -Debug | Out-Null   # leave the overlay OFF
}

Write-Output "DONE"
