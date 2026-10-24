package com.modscreating.unlimitedspace.tools;

import com.modscreating.unlimitedspace.core.galaxy.Galaxy;
import com.modscreating.unlimitedspace.core.galaxy.ObjectKind;
import com.modscreating.unlimitedspace.core.worldgen.PlanetWorldgenProfile;
import com.modscreating.unlimitedspace.core.worldgen.biome.V3ColumnSampler;
import com.modscreating.unlimitedspace.core.worldgen.biome.WorldgenColumnSample;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * ACT-3 DIAGNOSTIC — picks the in-game camera spots for section E (frames 1, 2, 3, 5).
 *
 * <p>WHY THIS EXISTS: the previous session drove the client by hand and guessed coordinates, so a
 * "ground" frame could land in water, in a wall, or 200 blocks from anything worth looking at, and
 * the same planet could never be shot twice. This test reads the SAME sampler the game uses and
 * prints, per world, exact {@code x y z yaw pitch} values for:
 *
 * <ul>
 *   <li>{@code GROUND} — solid land, 6..45 blocks above sea, with real relief around it;</li>
 *   <li>{@code AERIAL} — the same column 56 blocks up, looking 30 degrees down;</li>
 *   <li>{@code TOP} — the same column 111 blocks up, looking straight down (the mottle view);</li>
 *   <li>{@code SHORE} — the land column closest to open water;</li>
 *   <li>{@code LAVA} — for VOLCANIC: the strongest {@code lavaMask} column on land.</li>
 * </ul>
 *
 * <p>MEASURED, first version: a single 24-block grid inside 1200x1200 returned "no lava" on
 * VOLCANIC_system_0000_planet_00 although the transect lane reports lavaMaskShare=7.2% there, and
 * it returned 11 land columns out of 2601 on BARREN_system_0000_planet_01 and 0 on
 * OCEANIC_system_0001_planet_01. Camera spots are therefore searched COARSE over 8000x8000 (a
 * world is not 1200 blocks wide) and only the shortlist is refined.
 *
 * <p>It writes nothing and asserts nothing; it prints a table that the shell script copies into
 * {@code /tp} commands. Tagged {@code audit} because it samples ~16k columns per world.
 */
@Tag("audit")
class Act3FrameSpots {

    /** Worlds from {@code docs/diag/ACT2-FAMILY.md} (seed 19234), one representative each. */
    private static final Map<String, String> TARGETS = new LinkedHashMap<>();

    static {
        TARGETS.put("FOREST", "system_0013_planet_01");
        TARGETS.put("BARREN", "system_0000_planet_01");
        TARGETS.put("ROCKY", "system_0002_planet_01");
        TARGETS.put("OCEANIC", "system_0001_planet_01");
        TARGETS.put("VOLCANIC", "system_0000_planet_00");
        TARGETS.put("ICE", "system_0000_planet_03");
        TARGETS.put("DESERT", "system_0005_planet_01");
    }

    private static final int COARSE_STEP = 64;
    private static final int COARSE_HALF = 4000;
    private static final int SHORTLIST = 40;

    @Test
    void cameraSpotsPerFamily() {
        long seed = 19234L;
        Galaxy galaxy = Galaxy.from(seed);
        Map<String, PlanetWorldgenProfile> found = new LinkedHashMap<>();
        Map<String, Integer> objectIndex = new LinkedHashMap<>();
        for (int system = 0; system < 20 && found.size() < TARGETS.size(); system++) {
            if (!galaxy.exists(system)) {
                continue;
            }
            var objs = galaxy.getStarSystem(galaxy.systemId(system)).canonicalCelestialObjects();
            for (int oi = 0; oi < objs.size(); oi++) {
                var obj = objs.get(oi);
                if (obj.kind() != ObjectKind.PLANET) {
                    continue;
                }
                String code = obj.planet().id().code();
                for (var e : TARGETS.entrySet()) {
                    if (e.getValue().equals(code) && !found.containsKey(e.getKey())) {
                        found.put(e.getKey(), PlanetWorldgenProfile.from(obj.planet().id(), seed));
                        // `/unlimitedspace nav <system> <object> 0` indexes canonicalCelestialObjects()
                        // directly, and that list starts with the star, so the orbit index is NOT the
                        // nav object index. Measured: nav 13 2 0 landed on system_0013_planet_00.
                        objectIndex.put(e.getKey(), oi);
                    }
                }
            }
        }

        for (var e : TARGETS.entrySet()) {
            PlanetWorldgenProfile profile = found.get(e.getKey());
            if (profile == null) {
                System.out.println("== " + e.getKey() + " " + e.getValue() + " NOT FOUND");
                continue;
            }
            V3ColumnSampler sampler = FinalWorldgenPackage.samplerFor(profile);
            if (sampler == null) {
                System.out.println("== " + e.getKey() + " " + e.getValue() + " NO SAMPLER");
                continue;
            }
            int sea = (int) Math.round(profile.seaLevel());
            WorldgenColumnSample col = new WorldgenColumnSample();

            // ---- pass 1: coarse, the whole world ----
            List<Spot> land = new ArrayList<>();
            List<Spot> coast = new ArrayList<>();
            Spot lava = null;
            double bestLava = -1e9;
            int sampled = 0;
            int highest = Integer.MIN_VALUE;
            Spot highestSpot = null;
            for (int z = -COARSE_HALF; z <= COARSE_HALF; z += COARSE_STEP) {
                for (int x = -COARSE_HALF; x <= COARSE_HALF; x += COARSE_STEP) {
                    sampler.sampleColumn(x, z, col);
                    sampled++;
                    int h = col.height;
                    if (h > highest) {
                        highest = h;
                        highestSpot = new Spot(x, h, z, 0);
                    }
                    if (col.lavaMask > bestLava) {
                        bestLava = col.lavaMask;
                        lava = new Spot(x, h, z, col.lavaMask);
                    }
                    if (h <= sea) {
                        continue;
                    }
                    land.add(new Spot(x, h, z, 0));
                    if (h <= sea + 9) {
                        coast.add(new Spot(x, h, z, 0));
                    }
                }
            }

            // ---- pass 2: refine the shortlist (relief is 9 extra samples, so only a few) ----
            Spot ground = null;
            double bestGround = -1e9;
            land.sort(Comparator.comparingDouble((Spot s) -> Math.abs(s.y() - (sea + 18))));
            for (Spot s : land.subList(0, Math.min(SHORTLIST, land.size()))) {
                double span = reliefSpan(sampler, col, s.x(), s.z());
                double score = Math.min(span, 70.0) - Math.abs(s.y() - (sea + 18)) * 0.25;
                if (score > bestGround) {
                    bestGround = score;
                    ground = new Spot(s.x(), s.y(), s.z(), span);
                }
            }

            Spot shore = null;
            double bestShore = -1e9;
            for (Spot s : coast.subList(0, Math.min(SHORTLIST, coast.size()))) {
                double water = waterNeighbours(sampler, col, s.x(), s.z(), sea);
                if (water > bestShore) {
                    bestShore = water;
                    shore = new Spot(s.x(), s.y(), s.z(), water);
                }
            }

            System.out.println("== " + e.getKey() + " " + e.getValue()
                    + " surface=" + profile.properties().surface()
                    + " sea=" + sea + " land=" + land.size() + "/" + sampled
                    + " highest=" + highest
                    + "  navObjectIndex=" + objectIndex.get(e.getKey()));
            if (ground != null) {
                System.out.println("   GROUND  " + tp(ground.x(), ground.y() + 1, ground.z(), 0, 8)
                        + "   (relief span " + fmt(ground.score()) + ")");
                System.out.println("   AERIAL  " + tp(ground.x(), ground.y() + 56, ground.z(), 0, 30));
                System.out.println("   TOP     " + tp(ground.x(), ground.y() + 111, ground.z(), 0, 90));
            } else if (highestSpot != null) {
                // No land above sea at all: the "ground" frame is the highest point of the world.
                System.out.println("   ISLAND  " + tp(highestSpot.x(), highestSpot.y() + 1,
                        highestSpot.z(), 0, 8) + "   (highest column, no land above sea)");
                System.out.println("   AERIAL  " + tp(highestSpot.x(), highestSpot.y() + 56,
                        highestSpot.z(), 0, 30));
            }
            if (shore != null) {
                System.out.println("   SHORE   " + tp(shore.x(), shore.y() + 1, shore.z(), 0, 6)
                        + "   (water neighbours " + fmt(shore.score()) + ")");
            }
            if (lava != null && lava.score() > 0.5) {
                System.out.println("   LAVA    " + tp(lava.x(), lava.y() + 1, lava.z(), 0, 12)
                        + "   (lavaMask " + fmt(lava.score) + ")");
                System.out.println("   LAVAAIR " + tp(lava.x(), lava.y() + 45, lava.z(), 0, 35));
            } else {
                System.out.println("   LAVA    none (max lavaMask "
                        + (lava == null ? "n/a" : fmt(lava.score())) + " over the whole scan)");
            }
        }
    }

    /** Height span of the 3x3 neighbourhood at 48 blocks, i.e. what the camera will see. */
    private static double reliefSpan(V3ColumnSampler sampler, WorldgenColumnSample col,
                                     int x, int z) {
        int lo = Integer.MAX_VALUE;
        int hi = Integer.MIN_VALUE;
        for (int dz = -48; dz <= 48; dz += 48) {
            for (int dx = -48; dx <= 48; dx += 48) {
                sampler.sampleColumn(x + dx, z + dz, col);
                lo = Math.min(lo, col.height);
                hi = Math.max(hi, col.height);
            }
        }
        return hi - lo;
    }

    /** Count of water columns in the 5x5 ring at 32 blocks around the spot. */
    private static double waterNeighbours(V3ColumnSampler sampler, WorldgenColumnSample col,
                                          int x, int z, int sea) {
        int water = 0;
        for (int dz = -32; dz <= 32; dz += 32) {
            for (int dx = -32; dx <= 32; dx += 32) {
                if (dx == 0 && dz == 0) {
                    continue;
                }
                sampler.sampleColumn(x + dx, z + dz, col);
                if (col.height <= sea) {
                    water++;
                }
            }
        }
        return water;
    }

    private static String tp(int x, int y, int z, int yaw, int pitch) {
        return String.format(Locale.ROOT, "/tp @s %d %d %d %d %d", x, y, z, yaw, pitch);
    }

    private static String fmt(double v) {
        return String.format(Locale.ROOT, "%.2f", v);
    }

    private record Spot(int x, int y, int z, double score) {
    }
}
