package com.modscreating.unlimitedspace.tools;

import com.modscreating.unlimitedspace.core.galaxy.Galaxy;
import com.modscreating.unlimitedspace.core.worldgen.PlanetWorldgenProfile;
import com.modscreating.unlimitedspace.core.worldgen.biome.V3ColumnSampler;
import com.modscreating.unlimitedspace.core.worldgen.biome.WorldgenColumnSample;
import com.modscreating.unlimitedspace.core.worldgen.features.LavaFieldSites;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.Locale;

/**
 * PROG RUN 4 - WHERE THE LAVA LATTICE ACTUALLY PUTS ITS LAKES.
 *
 * <p>The in-game census kept reporting {@code lavaColumns=0} at coordinates taken from
 * {@code Act3LavaSite}, which reads the {@code lavaMask} channel - a DIFFERENT mechanism from the
 * {@link LavaFieldSites} cell lattice that {@code applyMoltenLakes} uses. Measuring at the wrong
 * coordinate is indistinguishable from measuring a missing feature, so this probe enumerates the
 * lattice itself: for a real world it walks the lake cells around the origin and prints, for each
 * PRESENT site, the centre, the radius the chunk generator will use and the edifice chance gate.
 *
 * <p>Tagged {@code audit}. Output is stdout only.
 */
@Tag("audit")
public final class Probe6LavaSites {

    private static final long SEED = 19234L;

    @Test
    void printLakeSites() {
        Galaxy galaxy = Galaxy.from(SEED);
        String code = "system_0000_planet_00";
        PlanetWorldgenProfile profile = null;
        for (int system = 0; system < 12 && profile == null; system++) {
            if (!galaxy.exists(system)) continue;
            for (var obj : galaxy.getStarSystem(galaxy.systemId(system)).canonicalCelestialObjects()) {
                if (obj.kind() == com.modscreating.unlimitedspace.core.galaxy.ObjectKind.PLANET
                        && obj.planet().id().code().equals(code)) {
                    profile = PlanetWorldgenProfile.from(obj.planet().id(), SEED);
                    break;
                }
            }
        }
        if (profile == null) {
            System.out.println("MISSING " + code);
            return;
        }
        long featureSeed = profile.geology().featureSeed();
        V3ColumnSampler sampler = FinalWorldgenPackage.samplerFor(profile);
        System.out.println("== " + code + " featureSeed=" + featureSeed
                + " LAKE_CELL_CHUNKS=" + LavaFieldSites.LAKE_CELL_CHUNKS
                + " MAX_POOL_RADIUS=" + LavaFieldSites.MAX_POOL_RADIUS);
        int printed = 0;
        int present = 0;
        int passed = 0;
        int caldera = 0;
        WorldgenColumnSample col = new WorldgenColumnSample();
        for (int cellX = -80; cellX <= 80 && printed < 12; cellX++) {
            for (int cellZ = -80; cellZ <= 80 && printed < 12; cellZ++) {
                LavaFieldSites.Site site = LavaFieldSites.lakeSite(featureSeed, cellX, cellZ);
                if (!site.present()) continue;
                present++;
                double relief = 0.0;
                if (sampler != null) {
                    sampler.sampleColumn(site.centerX(), site.centerZ(), col);
                    relief = Math.abs(col.volcanicRelief);
                }
                double t = Math.max(0.0, Math.min(1.0, (relief - 6.0) / 42.0));
                double onEdifice = t * t * (3.0 - 2.0 * t);
                double chance = 0.10 + 0.62 * onEdifice;
                boolean keep = site.chance() <= chance;
                if (keep) passed++;
                if (!keep) continue;
                // PROG RUN 5 - the CALDERA FLATNESS term, computed exactly as
                // PlanetFeaturePlacer.localReliefSpread computes it in production, so the probe
                // reports the same accept/refuse decision the generator makes.
                double spread = Double.MAX_VALUE;
                if (sampler != null) {
                    int r = (int) Math.ceil(LavaFieldSites.MAX_POOL_RADIUS);
                    int[] h = new int[(2 * r / 8 + 1) * (2 * r / 8 + 1)];
                    int n = 0;
                    for (int dz = -r; dz <= r && n < h.length; dz += 8) {
                        for (int dx = -r; dx <= r && n < h.length; dx += 8) {
                            if (dx * dx + dz * dz > r * r) continue;
                            sampler.sampleColumn(site.centerX() + dx, site.centerZ() + dz, col);
                            h[n++] = (int) Math.round(col.height);
                        }
                    }
                    if (n >= 4) {
                        int[] c = java.util.Arrays.copyOf(h, n);
                        java.util.Arrays.sort(c);
                        spread = c[(int) Math.round(0.90 * (n - 1))]
                                - c[(int) Math.round(0.10 * (n - 1))];
                    }
                }
                boolean flat = spread <= LavaFieldSites.CALDERA_MAX_SPREAD;
                if (flat) caldera++;
                printed++;
                System.out.println(String.format(Locale.ROOT,
                        "   SITE cell=%d,%d centre=%d,%d chance=%.3f relief=%.2f gate=%.3f spread=%s caldera=%s  tp: /tp @s %d 90 %d 0 25",
                        cellX, cellZ, site.centerX(), site.centerZ(), site.chance(), relief,
                        chance, spread == Double.MAX_VALUE ? "n/a" : String.format("%.1f", spread),
                        flat ? "YES" : "no", site.centerX(), site.centerZ()));
            }
        }
        System.out.println("   present=" + present + " passedGate=" + passed
                + " calderaFlat=" + caldera + " (CALDERA_MAX_SPREAD=" + LavaFieldSites.CALDERA_MAX_SPREAD + ")");
    }
}
