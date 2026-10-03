package com.modscreating.unlimitedspace.core.worldgen.hydrology;

/**
 * ACT-F F2 — the PURE PART of the ordinary-hydrology block stage, with no Minecraft types.
 *
 * <p>This is a verbatim extraction of the gate and depth arithmetic that
 * {@code PlanetFeaturePlacer.applyHydrologyWater} performs per column. Nothing here decides,
 * allocates a block or touches a registry: it answers two questions that used to be inseparable
 * from the chunk write — MAY this column hold standing liquid, and HOW DEEP is that body.
 *
 * <p>The production constants live HERE now, so {@code PlanetFeaturePlacer} reads them from this
 * class instead of declaring its own copies. That makes "the test and the game agree" structural
 * rather than a convention.
 *
 * <p>Extracted verbatim, logic unchanged:
 * <pre>
 *   mask = max(riverMask, lakeMask)
 *   mask &lt; HYDROLOGY_BLOCK_MASK                        -> no column
 *   height &lt;= sea, or height &gt; worldCeil            -> no column
 *   depth = 1 + floor(mask * HYDROLOGY_MAX_DEPTH_BLOCKS)
 *   floor = max(height - depth, worldFloor); floor &lt;= height
 * </pre>
 */
public final class HydrologyColumnGate {

    /**
     * The continuous mask above which a column is a genuine river channel or lake basin rather
     * than ordinary ground.
     *
     * <p>Moved here verbatim from {@code PlanetFeaturePlacer}; the value is unchanged.
     */
    public static final double HYDROLOGY_BLOCK_MASK = 0.02;

    /** Deepest standing body the ordinary hydrology may carve, in blocks (a basin, not a sea). */
    public static final int HYDROLOGY_MAX_DEPTH_BLOCKS = 5;

    private HydrologyColumnGate() {
    }

    /**
     * The standing-liquid body of one column, in block coordinates.
     *
     * @param floor the lowest block the body may occupy (inclusive)
     * @param top   the highest block the body may occupy (inclusive)
     * @param depth how many blocks the body spans
     */
    public record Column(int floor, int top, int depth) {
    }

    /**
     * The gate as production applies it: {@code max(riverMask, lakeMask)} against
     * {@link #HYDROLOGY_BLOCK_MASK}.
     */
    public static boolean accepts(double riverMask, double lakeMask) {
        return Math.max(riverMask, lakeMask) >= HYDROLOGY_BLOCK_MASK;
    }

    /**
     * The depth and the block span of one accepted column, or {@code null} when the column does not
     * qualify — which is exactly the production {@code continue}.
     *
     * @param height     the column's composed surface height
     * @param sea        sea level: below it the sea already owns the column
     * @param worldFloor lowest buildable block, inclusive
     * @param worldCeil  highest buildable block, inclusive
     */
    public static Column columnFor(double mask, int height, int sea, int worldFloor, int worldCeil) {
        if (mask < HYDROLOGY_BLOCK_MASK) {
            return null;
        }
        if (height <= sea || height > worldCeil) {
            return null;
        }
        int depth = 1 + (int) Math.floor(mask * HYDROLOGY_MAX_DEPTH_BLOCKS);
        int top = Math.min(height, worldCeil);
        int floor = Math.max(top - depth, worldFloor);
        return new Column(floor, top, depth);
    }

    /** Convenience: the two production channel values through the gate and the depth together. */
    public static Column columnFor(double riverMask, double lakeMask, int height, int sea,
                                   int worldFloor, int worldCeil) {
        return columnFor(Math.max(riverMask, lakeMask), height, sea, worldFloor, worldCeil);
    }
}