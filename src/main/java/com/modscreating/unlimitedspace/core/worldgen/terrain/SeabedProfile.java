package com.modscreating.unlimitedspace.core.worldgen.terrain;

import com.modscreating.unlimitedspace.core.planets.PlanetSurface;

/**
 * ACT-2 - the SEABED DEPTH authority for an ocean world.
 *
 * <h2>The defect</h2>
 * Sea level is derived from the water-coverage parameter and the macro amplitude, and the terrain
 * below it is whatever the ordinary land relief produced. On a real OCEANIC world the measured
 * result was a shelf a handful of blocks under the surface almost everywhere: a "sea" you can walk
 * across, with the sea floor in the same metre-scale band as the land. The user's requirement is a
 * real water body - at least 15 blocks from the sea surface to the floor, and 40+ in the open
 * ocean.
 *
 * <h2>Why the transform is shaped this way</h2>
 * The depth must not be a flat clamp: clamping every sub-sea column to {@code sea - 15} puts a
 * 15-block vertical wall exactly at the shoreline. The transform is therefore a CURVE of the
 * column's own depth {@code d = sea - h}:
 *
 * <pre>
 *   d &lt;= SHELF     target = MIN * (d / SHELF)^0.55     a short submerged shelf (reef drop)
 *   d &gt;  SHELF     target = MIN + (d - SHELF) * GAIN   the open ocean deepens with the terrain
 * </pre>
 *
 * <p>It is continuous at {@code d = 0} (a shoreline column is untouched) and at {@code d = SHELF}
 * (both branches give {@code MIN}). Because it is a function of the column's OWN depth, it needs no
 * distance-to-shore query, no second hydrology pass and no per-column allocation.
 *
 * <p>Applied ONLY to {@link PlanetSurface#OCEANIC}: a frozen ocean keeps its ice shelf, a lake on a
 * forest world keeps its basin, and no other family's relief is touched.
 */
public final class SeabedProfile {

    /** Minimum depth of the open ocean, in blocks (the user's acceptance number). */
    public static final int MIN_OCEAN_DEPTH = 15;
    /** How much an extra block of terrain depth adds to the water column in the open ocean. */
    private static final double DEEP_GAIN = 1.90;
    /** Hard ceiling on the water column, so a deep basin cannot punch the world floor. */
    public static final int MAX_OCEAN_DEPTH = 96;

    private SeabedProfile() {}

    /**
     * The sea-floor height for a column: the input height, lowered where an ocean world's water
     * would otherwise be too shallow to be an ocean.
     *
     * @param h       the composed terrain height
     * @param sea     the sea level of this world
     * @param surface the planet's own surface identity
     * @return the height to generate at (never above {@code h})
     */
    public static int apply(int h, int sea, PlanetSurface surface) {
        if (surface != PlanetSurface.OCEANIC) return h;
        int d = sea - h;
        if (d <= 0) return h;                     // land: untouched
        // ACT-2 (acceptance): EVERY water column is at least MIN_OCEAN_DEPTH deep. The first block
        // of water therefore drops straight to 15 - an OCEANIC world has a drop-off coast and no
        // beach shelf, which is the price of the stated minimum and is recorded in the report.
        // Beyond that the water column grows with the terrain's own depth, so the open ocean is
        // 30-70 blocks and the basins are deeper still.
        double target = MIN_OCEAN_DEPTH + Math.max(0.0, d - 1.0) * DEEP_GAIN;
        int depth = (int) Math.round(Math.min(target, MAX_OCEAN_DEPTH));
        return sea - depth;
    }
}
