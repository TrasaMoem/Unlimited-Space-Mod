package com.modscreating.unlimitedspace.core.worldgen.terrain;

import com.modscreating.unlimitedspace.core.worldgen.character.PlanetCharacter;

/**
 * WG PASS B — the DESERT DUNE-PLAIN field.
 *
 * <p>One continuous mask in [0,1] shared by the terrain composer (where it damps the mega-dune
 * relief and inserts 1-4 block ripples/barchans) and by the biome classifier (where it elects the
 * {@code dune_plain} biome over {@code dune_sea}). Because both layers read the SAME function, the
 * flat sand plain biome always sits on ground that really is a flat sand plain.
 *
 * <p>The field is a domain-warped two-octave value noise at ~1100 blocks, thresholded in its top
 * ~35%, so a desert world is roughly one third low-relief sand plain and two thirds erg / rock.
 */
public final class DesertPlainField {

    private DesertPlainField() {}

    /** Seed derived from the planet character (identical in terrain and biome layers). */
    public static long seedOf(PlanetCharacter character) {
        if (character == null || character.profile() == null) return 0L;
        return Double.doubleToLongBits(character.profile().temperature() + 1.0)
                ^ Double.doubleToLongBits(character.profile().humidity() + 3.0)
                ^ Double.doubleToLongBits(character.profile().waterAbundance() + 7.0)
                ^ Double.doubleToLongBits(character.profile().tectonicActivity() + 11.0);
    }

    public static double mask(PlanetCharacter character, int x, int z) {
        return mask(seedOf(character), x, z);
    }

    /** Target share of the desert that is flat dune plain (~32%). */
    public static final double PLAIN_SHARE = 0.36;

    private static final java.util.Map<Long, Double> THRESHOLDS =
            new java.util.concurrent.ConcurrentHashMap<>();

    /** Plainness in [0,1]: 1 = flat dune plain, 0 = erg / ordinary desert. */
    public static double mask(long seed, int x, int z) {
        long s = seed ^ 0x5DE5E27A1L;
        double g = raw(s, x, z);
        double thr = THRESHOLDS.computeIfAbsent(s, k -> quantile(s, 1.0 - PLAIN_SHARE));
        double t = (g - thr) / 0.045;
        if (t <= 0.0) return 0.0;
        if (t >= 1.0) return 1.0;
        return t * t * (3.0 - 2.0 * t);
    }

    private static double raw(long s, int x, int z) {
        double wx = x + 170.0 * (GlobalTerrainFields.value01d(s + 0x21L, x, z, 1.0 / 700.0, 3) - 0.5)
                + 46.0 * (GlobalTerrainFields.value01d(s + 0x22L, x, z, 1.0 / 190.0, 4) - 0.5);
        double wz = z + 170.0 * (GlobalTerrainFields.value01d(s + 0x23L, x, z, 1.0 / 700.0, 5) - 0.5)
                + 46.0 * (GlobalTerrainFields.value01d(s + 0x24L, x, z, 1.0 / 190.0, 6) - 0.5);
        return 0.70 * GlobalTerrainFields.value01d(s + 0x25L, wx, wz, 1.0 / 1100.0, 0)
                + 0.30 * GlobalTerrainFields.value01d(s + 0x26L, wx, wz, 1.0 / 430.0, 1);
    }

    /** Quantile of the field over a coarse 32x32 planet-wide sample (cached per seed). */
    private static double quantile(long s, double q) {
        double[] v = new double[32 * 32];
        int n = 0;
        for (int iz = 0; iz < 32; iz++) {
            for (int ix = 0; ix < 32; ix++) {
                v[n++] = raw(s, (ix - 16) * 700, (iz - 16) * 700);
            }
        }
        java.util.Arrays.sort(v);
        int idx = (int) Math.round(q * (n - 1));
        return v[Math.max(0, Math.min(n - 1, idx))];
    }
}
