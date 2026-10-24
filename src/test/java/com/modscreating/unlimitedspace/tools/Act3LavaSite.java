package com.modscreating.unlimitedspace.tools;

import com.modscreating.unlimitedspace.core.galaxy.Galaxy;
import com.modscreating.unlimitedspace.core.galaxy.ObjectKind;
import com.modscreating.unlimitedspace.core.worldgen.PlanetWorldgenProfile;
import com.modscreating.unlimitedspace.core.worldgen.biome.V3ColumnSampler;
import com.modscreating.unlimitedspace.core.worldgen.biome.WorldgenColumnSample;
import com.modscreating.unlimitedspace.core.worldgen.features.OasisModel;
import com.modscreating.unlimitedspace.core.seed.Seeds;
import com.modscreating.unlimitedspace.core.worldgen.features.LavaPoolMorphology;
import com.modscreating.unlimitedspace.core.worldgen.fluids.WaterPhaseModel;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.Locale;

/**
 * ACT-3 DIAGNOSTIC — where is the lava, exactly.
 *
 * <p>MEASURED, and the reason this test exists: a full 9600x9600 scan of
 * {@code VOLCANIC_system_0000_planet_00} found the highest {@code lavaMask} column (0.83) and the
 * in-game camera there showed no lava at all — only basalt. {@code lavaMask} is ELIGIBILITY, not
 * placement: {@code PlanetFeaturePlacer.applyOasis} only builds a molten pool on a designated oasis
 * chunk (one per 64x64-chunk cell), and only when the site is above boiling, carries geothermal
 * support and has a basin to pond in. This test replays that exact predicate over the lattice so the
 * camera can be pointed at a site the generator actually filled.
 */
@Tag("audit")
class Act3LavaSite {

    @Test
    void lavaOasisSites() {
        long seed = 19234L;
        Galaxy galaxy = Galaxy.from(seed);
        String[] targets = {"system_0000_planet_00", "system_0005_planet_00"};

        for (String code : targets) {
            PlanetWorldgenProfile profile = null;
            for (int system = 0; system < 12 && profile == null; system++) {
                if (!galaxy.exists(system)) {
                    continue;
                }
                for (var obj : galaxy.getStarSystem(galaxy.systemId(system))
                        .canonicalCelestialObjects()) {
                    if (obj.kind() == ObjectKind.PLANET
                            && obj.planet().id().code().equals(code)) {
                        profile = PlanetWorldgenProfile.from(obj.planet().id(), seed);
                        break;
                    }
                }
            }
            if (profile == null) {
                System.out.println("== " + code + " NOT FOUND");
                continue;
            }
            V3ColumnSampler sampler = FinalWorldgenPackage.samplerFor(profile);
            if (sampler == null) {
                System.out.println("== " + code + " NO SAMPLER");
                continue;
            }
            int sea = (int) Math.round(profile.seaLevel());
            WorldgenColumnSample col = new WorldgenColumnSample();
            long worldSeed = profile.planetSeed();
            double baseK = profile.properties().temperature();

            System.out.println("== " + code + " baseT=" + String.format(Locale.ROOT, "%.1f", baseK)
                    + " K sea=" + sea + " planetSeed=" + worldSeed);

            int found = 0;
            int designated = 0;
            for (int cellX = -10; cellX <= 10; cellX++) {
                for (int cellZ = -10; cellZ <= 10; cellZ++) {
                    for (int ox = 0; ox < OasisModel.OASIS_CELL_CHUNKS; ox += 1) {
                        // Only the designated chunk of the cell can host a pool; scanning all 64x64
                        // chunks would be 4096 lookups per cell for one hit, so ask the predicate
                        // directly and skip the rest.
                        for (int oz = 0; oz < OasisModel.OASIS_CELL_CHUNKS; oz += 1) {
                            int cx = cellX * OasisModel.OASIS_CELL_CHUNKS + ox;
                            int cz = cellZ * OasisModel.OASIS_CELL_CHUNKS + oz;
                            if (!OasisModel.isDesignatedChunk(worldSeed, cx, cz)) {
                                continue;
                            }
                            designated++;
                            int sx = cx * 16 + 8;
                            int sz = cz * 16 + 8;
                            sampler.sampleColumn(sx, sz, col);
                            if (col.height <= sea) {
                                continue;
                            }
                            double localK = WaterPhaseModel.localSurfaceKelvin(
                                    baseK, col.temperature01, col.elevation01);
                            double geothermal = Math.max(col.geothermalShare,
                                    0.5 * col.volcanicIntensity);
                            OasisModel.Kind kind = OasisModel.kindFor(localK,
                                    WaterPhaseModel.ofProfile(profile.geology().physical()), col.lavaEligibility,
                                    geothermal);
                            boolean basin = OasisModel.lavaBasinSupported(
                                    col.basinEnvelope, col.volcanicRelief);
                            if (kind == OasisModel.Kind.LAVA && basin) {
                                found++;
                                // The exact centre the placer uses (PlanetFeaturePlacer.poolCentre,
                                // replicated here because it is private): the pool is a basin a few
                                // blocks wide, so the chunk centre is metres away from the lava and
                                // the camera has to be ON the centre.
                                LavaPoolMorphology morph =
                                        LavaPoolMorphology.of(oasisSeed(worldSeed, cx, cz));
                                int radius = (int) Math.ceil(morph.maxRadius()) + 1;
                                int span = Math.max(1, 16 - 2 * (radius + 1));
                                long s = oasisSeed(worldSeed, cx, cz);
                                int lx = radius + 1
                                        + (int) (Seeds.fraction(s, 4L) * span);
                                int lz = radius + 1
                                        + (int) (Seeds.fraction(s, 5L) * span);
                                int px = cx * 16 + lx;
                                int pz = cz * 16 + lz;
                                System.out.println("   LAVA at " + sx + " " + (col.height + 1) + " " + sz
                                        + "  (chunk " + cx + "," + cz + ")"
                                        + "  localK=" + fmt(localK)
                                        + " geothermal=" + fmt(geothermal)
                                        + " lavaElig=" + fmt(col.lavaEligibility)
                                        + " basin=" + fmt(col.basinEnvelope)
                                        + " vRelief=" + fmt(col.volcanicRelief)
                                        + "  poolCentre=" + px + "," + pz + " r=" + radius
                                        + "  tp: /tp @s " + px + " " + (col.height + 6) + " " + pz
                                        + " 0 90");
                                if (found >= 6) {
                                    System.out.println("   designated=" + designated
                                            + " scanned, stopping at 6 sites");
                                    return;
                                }
                            }
                        }
                    }
                }
            }
            System.out.println("   designated=" + designated + " lavaSites=" + found);
        }
    }

    /** The same seed derivation the placer uses for the pool, so the centre can never differ. */
    private static long oasisSeed(long worldSeed, int cx, int cz) {
        return Seeds.derive(worldSeed, "unlimitedspace.oasis.pool", cx, cz);
    }

    private static String fmt(double v) {
        return String.format(Locale.ROOT, "%.3f", v);
    }
}
