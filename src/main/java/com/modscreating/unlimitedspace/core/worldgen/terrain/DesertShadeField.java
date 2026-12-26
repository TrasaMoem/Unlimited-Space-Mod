package com.modscreating.unlimitedspace.core.worldgen.terrain;

import com.modscreating.unlimitedspace.core.seed.Seeds;
import com.modscreating.unlimitedspace.core.worldgen.character.PlanetCharacter;
import com.modscreating.unlimitedspace.core.worldgen.profile.PlanetPhysicalProfile;

/**
 * WG PASS C (R1 DESERT) — THE sand-shade biome authority.
 *
 * <p>One continuous, domain-warped Voronoi field shared by:
 * <ul>
 *   <li>{@code BiomeMaskField} — the visible biome of a desert column is the shade biome
 *       ({@code dark_sand_dunes}, {@code vanilla_sand_plain}, …);</li>
 *   <li>{@code MaterialVariantField} — the surface material of the same column is the shade's
 *       own sand, so the HUD name and the block can never disagree;</li>
 *   <li>{@code DesertLandforms} / {@code PlanetFeaturePlacer} — quicksand is placed ONLY inside
 *       the vanilla-sand biome.</li>
 * </ul>
 *
 * <p>The geometry is a jittered-cell Voronoi (3x3 neighbourhood, hash-derived sites) sampled at a
 * strongly domain-warped point: cells are typically several hundred blocks across (≈250-700 with
 * the jitter and the warp) with ragged, noisy borders, and each cell is assigned one of seven sand
 * shades by a weighted hash. Adjacent cells that draw the same shade merge into one large biome,
 * exactly like vanilla biome cells.
 *
 * <p>Pure domain, allocation-free, no Minecraft types. The namespace hash is precomputed so a
 * per-column sample is nine primitive mixes plus the warp noise.
 */
public final class DesertShadeField {

    public static final int VANILLA = 0;
    public static final int RED_SAND = 1;
    public static final int PALE = 2;
    public static final int AMBER = 3;
    public static final int RUST = 4;
    public static final int DARK = 5;
    public static final int COUNT = 6;

    /** Lattice spacing of the jittered shade cells, in blocks. */
    public static final int CELL = 512;
    private static final double JITTER_MIN = 0.16;
    private static final double JITTER_SPAN = 0.68;

    /** Weighted share of each shade (sums to 1.0). */
    private static final double[] WEIGHTS = {0.22, 0.16, 0.18, 0.16, 0.15, 0.13};

    private static final String[] MATERIAL_IDS = {
            "van.sand", "van.red_sand", "us.pale_sand",
            "us.amber_sand", "us.rust_sand", "us.dark_sand"
    };
    /** Dune (erg) variety names — the requested biome ids. */
    private static final String[] DUNE_IDS = {
            "vanilla_sand_dunes", "red_sand_erg", "pale_sand_dunes",
            "amber_dunes", "rust_sand_dunes", "dark_sand_dunes"
    };
    /** Flat-dune (small ripples) variety names — the merged {@code dune_plain} family. */
    private static final String[] PLAIN_IDS = {
            "vanilla_sand_plain", "red_sand_plain", "pale_sand_plains",
            "amber_sand_plain", "rust_sand_plain", "dark_sand_plain"
    };
    private static final String[] SHADE_KEYS = {
            "vanilla_sand", "red_sand", "pale_sand",
            "amber_sand", "rust_sand", "dark_sand"
    };

    private static final long NS_SITE = Seeds.hash("us.desert.shade.site");

    private DesertShadeField() {}

    /** Seed shared by terrain, biome, material and feature layers (derived from the profile). */
    public static long seedOf(PlanetCharacter character) {
        if (character == null || character.profile() == null) return 0L;
        return seedOf(character.profile());
    }

    public static long seedOf(PlanetPhysicalProfile p) {
        if (p == null) return 0L;
        return Double.doubleToLongBits(p.temperature() + 1.0)
                ^ Double.doubleToLongBits(p.humidity() + 3.0)
                ^ Double.doubleToLongBits(p.waterAbundance() + 7.0)
                ^ Double.doubleToLongBits(p.tectonicActivity() + 11.0);
    }

    /**
     * One column sample, packed into a positive long:
     * bits 0-2 = shade index (0..5), bits 3-6 = edge confidence quantised 0..15
     * (15 deep inside a cell, 0 right on a border).
     */
    public static int samplePacked(long seed, int x, int z) {
        long s = seed ^ 0x5A4DE5EEDL;
        double wx = x + 230.0 * (GlobalTerrainFields.value01d(s + 0x11L, x, z, 1.0 / 620.0, 5) - 0.5)
                + 68.0 * (GlobalTerrainFields.value01d(s + 0x12L, x, z, 1.0 / 210.0, 6) - 0.5);
        double wz = z + 230.0 * (GlobalTerrainFields.value01d(s + 0x13L, x, z, 1.0 / 620.0, 7) - 0.5)
                + 68.0 * (GlobalTerrainFields.value01d(s + 0x14L, x, z, 1.0 / 210.0, 8) - 0.5);
        int cx0 = (int) Math.floor(wx / CELL);
        int cz0 = (int) Math.floor(wz / CELL);
        double d1 = Double.MAX_VALUE;
        double d2 = Double.MAX_VALUE;
        long h1 = 0L;
        for (int dz = -1; dz <= 1; dz++) {
            for (int dx = -1; dx <= 1; dx++) {
                int cx = cx0 + dx;
                int cz = cz0 + dz;
                long h = Seeds.derive2(s, NS_SITE, cx, cz);
                double sx = (cx + JITTER_MIN + JITTER_SPAN * Seeds.fraction(h, 1L)) * CELL;
                double sz = (cz + JITTER_MIN + JITTER_SPAN * Seeds.fraction(h, 2L)) * CELL;
                double ex = wx - sx;
                double ez = wz - sz;
                double d = Math.sqrt(ex * ex + ez * ez);
                if (d < d1) {
                    d2 = d1;
                    d1 = d;
                    h1 = h;
                } else if (d < d2) {
                    d2 = d;
                }
            }
        }
        int shade = shadeOfHash(h1);
        double edge = d2 - d1;                       // blocks from the Voronoi border (approx 2*dist)
        double conf = (edge - 1.5) / 22.0;
        if (conf < 0.0) conf = 0.0;
        if (conf > 1.0) conf = 1.0;
        int q = (int) Math.round(conf * 15.0);
        return shade | (q << 3);
    }

    public static int shadeOf(int packed) {
        return packed & 7;
    }

    /** 0 right on a border, 1 well inside a shade cell. */
    public static double edgeConfidence(int packed) {
        return ((packed >> 3) & 15) / 15.0;
    }

    public static int shadeAt(long seed, int x, int z) {
        return shadeOf(samplePacked(seed, x, z));
    }

    private static int shadeOfHash(long h) {
        double f = Seeds.fraction(h, 3L);
        double acc = 0.0;
        for (int i = 0; i < COUNT; i++) {
            acc += WEIGHTS[i];
            if (f < acc) return i;
        }
        return COUNT - 1;
    }

    // ---------------------------------------------------------------- names / lookups

    public static String materialId(int shade) {
        return MATERIAL_IDS[Math.max(0, Math.min(COUNT - 1, shade))];
    }

    public static String key(int shade) {
        return SHADE_KEYS[Math.max(0, Math.min(COUNT - 1, shade))];
    }

    public static String biomeId(int shade, boolean plain) {
        int i = Math.max(0, Math.min(COUNT - 1, shade));
        return plain ? PLAIN_IDS[i] : DUNE_IDS[i];
    }

    /** Shade index of a material id, or -1 when it is not a desert sand shade. */
    public static int shadeOfMaterial(String id) {
        if (id == null) return -1;
        for (int i = 0; i < COUNT; i++) {
            if (MATERIAL_IDS[i].equals(id)) return i;
        }
        return -1;
    }

    public static boolean isShadeMaterial(String id) {
        return shadeOfMaterial(id) >= 0;
    }

    /** Shade index of a biome candidate id, or -1 when it is not a shade biome. */
    public static int shadeOfBiome(String id) {
        if (id == null) return -1;
        for (int i = 0; i < COUNT; i++) {
            if (DUNE_IDS[i].equals(id) || PLAIN_IDS[i].equals(id)) return i;
        }
        return -1;
    }

    public static boolean isShadeBiome(String id) {
        return shadeOfBiome(id) >= 0;
    }

    /** True for the flat-ripple variety of a shade biome. */
    public static boolean isPlainBiome(String id) {
        if (id == null) return false;
        for (int i = 0; i < COUNT; i++) {
            if (PLAIN_IDS[i].equals(id)) return true;
        }
        return false;
    }

    /** The vanilla-sand biome family (either the dune or the flat variety). */
    public static boolean isVanillaBiome(String id) {
        return shadeOfBiome(id) == VANILLA;
    }
}
