package com.modscreating.unlimitedspace.core.worldgen.features;

import com.modscreating.unlimitedspace.core.seed.Seeds;
import com.modscreating.unlimitedspace.core.worldgen.terrain.GlobalTerrainFields;

/**
 * WG PASS B (R3 DESERT) — deterministic quicksand patch sites.
 *
 * <p>One patch per cell of {@link #QUICKSAND_CELL} blocks with probability
 * {@link #QUICKSAND_CELL_PROB}. A patch is an irregular blob (radius 4-12 blocks, border warped by
 * a 14-block noise so it is never a circle), giving a small total share of ~1-2% of a desert's
 * surface. Pure function of {@code (featureSeed, x, z)}: the feature placer and the audit read
 * the identical site.
 */
public final class DesertLandforms {

    // WG PASS C (R1): denser and a little larger so quicksand covers ~4-5% of the vanilla-sand
    // biome (was ~1% placed / "вообще не видать"), with centres kept far enough from the cell
    // border that a warped patch can never be clipped into a straight cell edge.
    public static final int QUICKSAND_CELL = 72;
    public static final double QUICKSAND_CELL_PROB = 0.80;
    public static final double QUICKSAND_MIN_RADIUS = 4.0;
    public static final double QUICKSAND_MAX_RADIUS = 14.0;

    private static final String NS = "us.desert.quicksand";

    private DesertLandforms() {}

    /** A quicksand patch site (present = false when the cell carries no patch). */
    public record Patch(boolean present, long hash, double centerX, double centerZ,
                        double radius) {
    }

    private static final Patch NONE = new Patch(false, 0L, 0.0, 0.0, 0.0);

    /** The patch whose (warped) footprint contains (x, z), or an absent patch. */
    public static Patch patchAt(long featureSeed, int x, int z) {
        int cx = Math.floorDiv(x, QUICKSAND_CELL);
        int cz = Math.floorDiv(z, QUICKSAND_CELL);
        long h = Seeds.derive(featureSeed, NS, cx, cz);
        if (Seeds.fraction(h, 1L) >= QUICKSAND_CELL_PROB) return NONE;
        double centerX = (cx + 0.26 + 0.48 * Seeds.fraction(h, 2L)) * QUICKSAND_CELL;
        double centerZ = (cz + 0.26 + 0.48 * Seeds.fraction(h, 3L)) * QUICKSAND_CELL;
        double radius = QUICKSAND_MIN_RADIUS
                + (QUICKSAND_MAX_RADIUS - QUICKSAND_MIN_RADIUS) * Seeds.fraction(h, 4L);
        double dx = x + 0.5 - centerX;
        double dz = z + 0.5 - centerZ;
        double dist = Math.hypot(dx, dz);
        if (dist > radius * 1.30) return NONE;
        // Irregular border: a 14-block noise ring plus a broad 31-block lobe (0.66 .. 1.28 x r).
        double warp = 0.72
                + 0.44 * GlobalTerrainFields.value01d(h + 0x71L, x, z, 1.0 / 14.0, 0)
                + 0.12 * GlobalTerrainFields.value01d(h + 0x72L, x, z, 1.0 / 31.0, 1);
        double rEff = radius * warp;
        if (dist >= rEff) return NONE;
        return new Patch(true, h, centerX, centerZ, radius);
    }

    /** True when (x, z) lies inside a quicksand patch. */
    public static boolean quicksandAt(long featureSeed, int x, int z) {
        return patchAt(featureSeed, x, z).present();
    }
}
