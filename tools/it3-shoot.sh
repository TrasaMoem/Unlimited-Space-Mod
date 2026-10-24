#!/usr/bin/env bash
# ACT-3 visual capture driver.
#
# One invocation = one planet = the four rubric frames (1 ground, 2 aerial, 3 top, 5 f3 overlay).
# It drives the ALREADY RUNNING dev client through tools/visual-shot.ps1 (layout-independent raw
# VK codes) and renames Minecraft's auto-named screenshot into docs/visual/shots/it3/.
#
#   tools/it3-shoot.sh VOLCANIC system_0000_planet_00
#   tools/it3-shoot.sh --probe            # only report whether the client window exists
#
# Nothing here touches worldgen: it is a camera.
set -u

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
SHOT_PS="$ROOT/tools/visual-shot.ps1"
SHOT_DIR="$ROOT/docs/visual/shots/it3"
MC_SHOTS="$ROOT/run_visual/screenshots"
mkdir -p "$SHOT_DIR"

say() { printf '[it3] %s\n' "$*"; }

run_chat() { # $1 = command, $2 = wait ms
    powershell -NoProfile -ExecutionPolicy Bypass -File "$SHOT_PS" -Chat "$1" -WaitMs "${2:-700}" 2>&1 |
        tr -d '\r' | grep -E "NO_MINECRAFT_WINDOW|FOCUS_FAILED|^OK" | sed 's/^/[it3]   /'
}

press() { # $1 = vk code
    powershell -NoProfile -ExecutionPolicy Bypass -File "$SHOT_PS" -Key "$1" -WaitMs 300 2>&1 |
        tr -d '\r' | grep -E "NO_MINECRAFT_WINDOW|FOCUS_FAILED|^OK" >/dev/null
}

shot() { # $1 = family, $2 = code, $3 = frame label
    local before newest
    before=$(ls -1 "$MC_SHOTS" 2>/dev/null | wc -l)
    powershell -NoProfile -ExecutionPolicy Bypass -File "$SHOT_PS" -Shot -WaitMs 300 2>&1 |
        tr -d '\r' | grep -E "NO_MINECRAFT_WINDOW|FOCUS_FAILED" | sed 's/^/[it3]   /'
    sleep 1
    newest=$(ls -1t "$MC_SHOTS"/*.png 2>/dev/null | head -1)
    if [ -z "$newest" ]; then say "NO SCREENSHOT for $3"; return 1; fi
    cp "$newest" "$SHOT_DIR/${1}_19234_${2}_${3}.png"
    say "saved $(basename "$SHOT_DIR/${1}_19234_${2}_${3}.png")"
}

if [ "${1:-}" = "--probe" ]; then
    powershell -NoProfile -ExecutionPolicy Bypass -File "$SHOT_PS" -Chat "/time query daytime" -WaitMs 500 2>&1 |
        tr -d '\r'
    exit 0
fi

FAMILY="${1:?family}"
CODE="${2:?planet code, e.g. system_0000_planet_00}"
SYS=$(printf '%s' "$CODE" | sed -E 's/^system_0*([0-9]+)_planet_.*/\1/')
OBJ=$(printf '%s' "$CODE" | sed -E 's/.*_planet_0*([0-9]+)$/\1/')
DIM="unlimitedspace:planet/${CODE}/surface"

say "planet=$FAMILY/$CODE dim=$DIM (sys=$SYS obj=$OBJ)"

run_chat "/gamemode survival" 400
run_chat "/effect give @s minecraft:resistance 999999 255 true" 300
run_chat "/effect give @s minecraft:water_breathing 999999 255 true" 300
run_chat "/time set noon" 300
run_chat "/gamerule doDaylightCycle false" 300
run_chat "/weather clear" 300

# The dimension is created by nav (it errors with "No rocket" on an unvisited planet, which is
# fine - the world exists afterwards).
run_chat "/unlimitedspace nav $SYS $OBJ 0" 1800

# ---- frame 1: ground, standing on the surface (fall from y=140, resistance = no fall damage)
run_chat "/execute in $DIM run tp @s 0 140 0 0 12" 1200
sleep 6
shot "$FAMILY" "$CODE" "1_ground"

# ---- frame 2: aerial, oblique
run_chat "/gamemode creative" 300
run_chat "/tp @s ~ 170 ~ 0 55" 900
sleep 3
shot "$FAMILY" "$CODE" "2_aerial"

# ---- frame 3: top-down
run_chat "/tp @s ~ 285 ~ 0 90" 900
sleep 3
shot "$FAMILY" "$CODE" "3_top"

# ---- frame 5: the F3 overlay on the ground (block, biome, coordinates in one picture)
run_chat "/gamemode survival" 300
run_chat "/execute in $DIM run tp @s 0 140 0 0 10" 1200
sleep 6
press 0x72            # F3
sleep 1
shot "$FAMILY" "$CODE" "5_f3"
press 0x72            # F3 off
say "done $FAMILY/$CODE"
