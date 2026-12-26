package com.modscreating.unlimitedspace.core.worldgen.features;

import com.modscreating.unlimitedspace.core.seed.Seeds;

/**
 * R2 - BARREN LANDFORMS: pure-domain placement authority for the one liquid form a barren
 * badlands world carries - the RARE, VERY DEEP OASIS.
 *
 * <p>The reference ({@code References/Barren/barren_description.txt}): "no water, or if very
 * lucky there is very little, as mini oases, but they must be very deep down to at least somehow
 * cause the presence of water on such planets". So an oasis is:
 * <ul>
 *   <li><b>rare</b> - one candidate per {@link #OASIS_CELL}-block cell, {@link #OASIS_CHANCE}
 *       of cells host one (about 2.4 per km2 candidate cells, ~0.8 oases/km2);</li>
 *   <li><b>tiny</b> - radius 4..7 blocks;</li>
 *   <li><b>very deep</b> - the basin floor is carved 9..15 blocks below the surrounding ground
 *       and the water table sits at most ~45% of that depth below the rim, so the pool is only
 *       visible from the rim and never floods the badlands.</li>
 * </ul>
 * Pure functions of {@code (featureSeed, x, z)} - no Minecraft types, no world access.
 */
public final class BarrenLandforms {

    /** Oasis lattice cell in blocks. */
    public static final int OASIS_CELL = 384;
    /** Fraction of cells that host an oasis. */
    public static final double OASIS_CHANCE = 0.35;

    private BarrenLandforms() {}

    /** One oasis site of a cell. */
    public record Oasis(boolean present, long seed, int centerX, int centerZ, double radius,
                        int depth) {
        static Oasis none() {
            return new Oasis(false, 0L, 0, 0, 0, 0);
        }
    }

    /** The oasis whose rim contains (x, z), or none. Deterministic. */
    public static Oasis oasisAt(long seed, int x, int z) {
        int cx0 = Math.floorDiv(x, OASIS_CELL);
        int cz0 = Math.floorDiv(z, OASIS_CELL);
        for (int dz = -1; dz <= 1; dz++) {
            for (int dx = -1; dx <= 1; dx++) {
                int cellX = cx0 + dx;
                int cellZ = cz0 + dz;
                long h = Seeds.derive(seed, "us.barren.oasis", cellX, cellZ);
                if (Seeds.fraction(h, 0) >= OASIS_CHANCE) continue;
                int cx = cellX * OASIS_CELL + OASIS_CELL / 2
                        + (int) Math.round(Seeds.rangeDouble(h, 1, -0.30, 0.30) * OASIS_CELL);
                int cz = cellZ * OASIS_CELL + OASIS_CELL / 2
                        + (int) Math.round(Seeds.rangeDouble(h, 2, -0.30, 0.30) * OASIS_CELL);
                double radius = 4.0 + 3.0 * Seeds.fraction(h, 3);
                if (Math.hypot(x - cx, z - cz) > radius * 1.28) continue;
                int depth = 9 + (int) (6.99 * Seeds.fraction(h, 4));
                return new Oasis(true, h, cx, cz, radius, depth);
            }
        }
        return Oasis.none();
    }

    /** Water depth (blocks) of an oasis: the pool sits deep, well below the rim. */
    public static int waterDepth(int oasisDepth) {
        return Math.max(2, (int) Math.round(oasisDepth * 0.45));
    }

    // ---------------------------------------------------------------- WG PASS C: boulders / scree

    private static final int BOULDER_CELL = 48;
    private static final double BOULDER_CHANCE = 0.22;
    private static final int SCREE_CELL = 96;
    private static final double SCREE_CHANCE = 0.25;
    private static final long NS_BOULDER = Seeds.hash("us.barren.boulder");
    private static final long NS_SCREE = Seeds.hash("us.barren.scree");

    /** Height (1-2 blocks) of a scattered dry hardpan boulder at (x, z), or 0 when none. */
    public static int boulderHeightAt(long seed, int x, int z) {
        int cx = Math.floorDiv(x, BOULDER_CELL);
        int cz = Math.floorDiv(z, BOULDER_CELL);
        long h = Seeds.derive2(seed ^ 0xB0D1E5L, NS_BOULDER, cx, cz);
        if (Seeds.fraction(h, 0L) >= BOULDER_CHANCE) return 0;
        double bx = cx * BOULDER_CELL + Seeds.fraction(h, 1L) * BOULDER_CELL;
        double bz = cz * BOULDER_CELL + Seeds.fraction(h, 2L) * BOULDER_CELL;
        double radius = 1.4 + 2.0 * Seeds.fraction(h, 3L);
        double d = Math.hypot(x + 0.5 - bx, z + 0.5 - bz);
        if (d > radius) return 0;
        return d < radius * 0.55 && Seeds.fraction(h, 4L) < 0.45 ? 2 : 1;
    }

    /** True where a small gravel/scree patch lies (subordinate scatter on the hardpan plates). */
    public static boolean screeAt(long seed, int x, int z) {
        int cx = Math.floorDiv(x, SCREE_CELL);
        int cz = Math.floorDiv(z, SCREE_CELL);
        long h = Seeds.derive2(seed ^ 0x5C2EE5L, NS_SCREE, cx, cz);
        if (Seeds.fraction(h, 0L) >= SCREE_CHANCE) return false;
        double bx = (cx + 0.15 + 0.70 * Seeds.fraction(h, 1L)) * SCREE_CELL;
        double bz = (cz + 0.15 + 0.70 * Seeds.fraction(h, 2L)) * SCREE_CELL;
        double radius = 3.0 + 5.0 * Seeds.fraction(h, 3L);
        double warp = 0.75 + 0.5 * com.modscreating.unlimitedspace.core.worldgen.terrain
                .GlobalTerrainFields.value01d(h + 0x31L, x, z, 1.0 / 12.0, 0);
        return Math.hypot(x + 0.5 - bx, z + 0.5 - bz) <= radius * warp;
    }
}
