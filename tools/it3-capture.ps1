# ACT-3 section E: capture frames 1, 2, 3, 5 for every family, plus the lava sequence.
#
# Coordinates come from Act3FrameSpots (docs/visual/shots/it3/SPOTS.txt), which reads the same
# sampler the game uses: they are not guessed.
#
# Every input is POSTED to the Minecraft window (see tools/mc-post.ps1), so the capture does not
# depend on which window is focused and does not steal the user's focus at all.
#
# MEASURED and fixed while building this:
#  * the planet dimension's atmosphere fog ends around 100-150 blocks, so an "aerial" from +56 is a
#    yellow-green screen with a small island of terrain in it. Frames are taken at +25 and +45.
#  * the first teleport into a fresh dimension is followed by the "Loading terrain..." overlay for
#    several seconds; the frame was a blur. The teleport is therefore repeated after 10 s.
#  * the hotbar, the player's hand and the chat ("Teleported Dev to ...", "Saved screenshot as ...")
#    sit on top of every frame. F1 hides the whole HUD for frames 1-4 and is switched off only for
#    the F3 frame, after the previous chat line has faded (11 s).

param(
    [string]$Only = "",
    [switch]$DryRun
)

$ErrorActionPreference = "Stop"
$root = "C:\Users\trasa\OneDrive\Desktop\UnlimitedSpace project full\unlimitedSpaceFolder"
$shots = Join-Path $root "run_visual\screenshots"
$out = Join-Path $root "docs\visual\shots\it3"
$log = Join-Path $root "_act3_client2.log"
New-Item -ItemType Directory -Force -Path $out | Out-Null

# family | system | planetCode | ground x,y,z | shore x,y,z | lava x,y,z
$plan = @(
    @{ f = "FOREST";   sys = 13; code = "system_0013_planet_01"; g = @(3744, 61, -3552);  s = @(1824, 44, -4000) },
    @{ f = "BARREN";   sys = 0;  code = "system_0000_planet_01"; g = @(-1312, 73, -480);  s = @(-2016, 57, -4000) },
    @{ f = "ROCKY";    sys = 2;  code = "system_0002_planet_01"; g = @(-544, 63, -800);   s = @(2848, 48, -3552) },
    @{ f = "OCEANIC";  sys = 1;  code = "system_0001_planet_01"; g = @(2208, 99, -3104);  s = @(-2208, 84, -4000) },
    @{ f = "VOLCANIC"; sys = 0;  code = "system_0000_planet_00"; g = @(2592, 56, -3936);  l = @(2976, 76, -1504) },
    @{ f = "ICE";      sys = 0;  code = "system_0000_planet_03"; g = @(-1248, 73, -3232); s = @(1760, 61, -3680) },
    @{ f = "DESERT";   sys = 5;  code = "system_0005_planet_01"; g = @(-2016, 73, -608);  s = @(-992, 56, -4000) }
)

function Post([string]$text, [int]$wait = 900) {
    & (Join-Path $root "tools\mc-post.ps1") -Text $text -WaitMs $wait | Out-Null
}

# FRAMES ARE TAKEN IN SPECTATOR MODE, NOT WITH F1.
#
# Measured: F1 is a toggle whose state lives in the GAME, not in this script, so a second run
# pressed F1 while the HUD was already hidden and every frame came back with the hotbar and the
# previous chat line on it. Spectator mode removes the hotbar and the player's hand by itself, with
# no toggle to desynchronise, and it also removes gravity, so an aerial camera does not fall while
# the screenshot is written. The chat is handled by waiting: a chat line lives 10 s, so Shot()
# sleeps 10 s before pressing F2 (the "Saved screenshot as ..." line would otherwise land in the
# next frame).
function Shot([string]$name) {
    Start-Sleep -Milliseconds 10000
    & (Join-Path $root "tools\mc-post.ps1") -Shot | Out-Null
    Start-Sleep -Milliseconds 800
    $newest = Get-ChildItem $shots -Filter *.png | Sort-Object LastWriteTime -Descending |
              Select-Object -First 1
    if (-not $newest) { Write-Output "  !! no screenshot for $name"; return }
    Move-Item -Force $newest.FullName (Join-Path $out ($name + ".png"))
    Write-Output ("  " + $name)
}

# `/unlimitedspace nav <system> <object> 0` indexes canonicalCelestialObjects(), which lists ALL
# STARS FIRST and then the planets - so the object index is not the orbit index and it differs per
# system (system 13 is binary: 0=star_00, 1=star_01, 2=planet_00). Instead of hard-coding a guess,
# the script walks the index until the log says the wanted planet was prepared. nav only PREPARES
# the world (it still answers "No rocket"), which is all a `/execute in ... run tp` needs.
function EnsureWorld([int]$sys, [string]$code) {
    for ($i = 0; $i -lt 8; $i++) {
        Post ("/unlimitedspace nav " + $sys + " " + $i + " 0") 4500
        $hit = Select-String -Path $log -Pattern ("rl=unlimitedspace:planet/" + [regex]::Escape($code) + "/surface") -ErrorAction SilentlyContinue |
               Select-Object -Last 1
        if ($hit) { return $true }
    }
    return $false
}

# MEASURED BUG, fixed here: in PowerShell `@($g[0], $g[1] + 25, $g[2])` is FOUR elements -
# ($g[1], +25, $g[2]) - because the `+` after a comma parses as unary plus. The camera went to
# z = 25 instead of z = -3552 and the "aerial" frame was byte-different but view-identical to the
# ground frame. Coordinates are therefore always built from explicitly parenthesised, typed values,
# and every teleport is verified against the server's own "Teleported Dev to x, y, z" line.
function Tp([string]$dim, [int[]]$p, [int]$yaw, [int]$pitch, [int]$wait = 2600) {
    if ($p.Count -ne 3) {
        Write-Output ("  !! bad coordinate triple: " + ($p -join "|"))
        return
    }
    $x = [int]$p[0]
    $y = [int]$p[1]
    $z = [int]$p[2]
    for ($attempt = 1; $attempt -le 2; $attempt++) {
        Post ("/execute in " + $dim + " run tp @s " + $x + " " + $y + " " + $z + " " + $yaw + " " + $pitch) $wait
        $hit = Select-String -Path $log -Pattern "Teleported Dev to ([-0-9.]+), ([-0-9.]+), ([-0-9.]+)" |
               Select-Object -Last 1
        if (-not $hit) {
            Write-Output "  !! teleport not confirmed"
            continue
        }
        $m = [regex]::Match($hit.Line, "Teleported Dev to ([-0-9.]+), ([-0-9.]+), ([-0-9.]+)")
        $dx = [math]::Abs([double]$m.Groups[1].Value - ($x + 0.5))
        $dy = [math]::Abs([double]$m.Groups[2].Value - $y)
        $dz = [math]::Abs([double]$m.Groups[3].Value - ($z + 0.5))
        if ($dx -le 1.0 -and $dy -le 1.0 -and $dz -le 1.0) { return }
        if ($attempt -eq 2) {
            Write-Output ("  !! teleport mismatch: wanted " + $x + "," + $y + "," + $z +
                          " got " + $m.Groups[1].Value + "," + $m.Groups[2].Value + "," + $m.Groups[3].Value)
        }
    }
}

foreach ($w in $plan) {
    if ($Only -ne "" -and $Only -ne $w.f) { continue }
    $dim = "unlimitedspace:planet/" + $w.code + "/surface"
    Write-Output ("== " + $w.f + "  " + $w.code)
    if ($DryRun) { continue }

    if (-not (EnsureWorld $w.sys $w.code)) {
        Write-Output ("  !! could not prepare " + $w.code)
        continue
    }

    $g = $w.g
    # first entry: the client spends several seconds on "Loading terrain..."
    Tp $dim $g 0 5 10000
    Post "/time set noon" 500
    Post "/gamemode spectator @s" 500
    Tp $dim $g 0 5 2600
    Shot ($w.f + "_" + $w.code + "_1_ground")

    Tp $dim @($g[0], ($g[1] + 25), $g[2]) 0 20 2600
    Shot ($w.f + "_" + $w.code + "_2_aerial")

    Tp $dim @($g[0], ($g[1] + 45), $g[2]) 0 75 2600
    Shot ($w.f + "_" + $w.code + "_3_top")

    if ($w.s) {
        Tp $dim $w.s 0 6 3000
        Shot ($w.f + "_" + $w.code + "_4_shore")
    }

    if ($w.l) {
        Tp $dim $w.l 0 12 3000
        Shot ($w.f + "_" + $w.code + "_4_lava")
        Tp $dim @($w.l[0], ($w.l[1] + 45), $w.l[2]) 0 35 2600
        Shot ($w.f + "_" + $w.code + "_4_lava_aerial")
    }

    # frame 5: the ground view with the F3 overlay (biome id, block under the crosshair).
    Tp $dim $g 0 5 2600
    & (Join-Path $root "tools\mc-post.ps1") -Debug | Out-Null
    Shot ($w.f + "_" + $w.code + "_5_f3")
    & (Join-Path $root "tools\mc-post.ps1") -Debug | Out-Null      # overlay off
}

Write-Output "DONE"
