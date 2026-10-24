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
 *   d &lt;  SHELF     target = MIN * (d / SHELF)          the COASTAL SHELF (ACT-3 D)
 *   d &gt;= SHELF     target = MIN + (d - SHELF) * GAIN   the open ocean deepens with the terrain
 * </pre>
 *
 * <p>It is continuous at {@code d = 0} (a shoreline column is untouched) and at {@code d = SHELF}
 * (both branches give {@code MIN}). Because it is a function of the column's OWN depth, it needs no
 * distance-to-shore query, no second hydrology pass and no per-column allocation.
 *
 * <h2>ACT-3 D - the shelf</h2>
 * The ACT-2 form was {@code 15 + (d - 1) * 1.9}: the FIRST block of water already fell to 15, so the
 * shore of an OCEANIC world was a 14-block wall you could not walk down and could not see the bottom
 * of from the beach. The ramp above replaces that wall with a shelf: the depth grows by ~2 blocks per
 * block of terrain drop, so wherever the land itself descends gently the sea floor does too, and the
 * water only reaches the 15-block minimum once the terrain is {@value #SHELF_TERRAIN_DEPTH} blocks
 * below sea level. Offshore nothing changes: the minimum depth of {@value #MIN_OCEAN_DEPTH} blocks is
 * still guaranteed from {@code d = SHELF} outward.
 *
 * <p>Applied ONLY to {@link PlanetSurface#OCEANIC}: a frozen ocean keeps its ice shelf, a lake on a
 * forest world keeps its basin, and no other family's relief is touched.
 */
public final class SeabedProfile {

    /** Minimum depth of the open ocean, in blocks (the user's acceptance number). */
    public static final int MIN_OCEAN_DEPTH = 15;
    /**
     * ACT-3 D: how far the composed terrain must drop below sea level before the water column
     * reaches {@link #MIN_OCEAN_DEPTH}. Below this the seabed follows the land down a shelf instead
     * of falling off a wall. Measured on the produced terrain: the depth grows 2, 4, 6, 8, 9, 11,
     * 13, 15 blocks over these 8 blocks of terrain drop - a walkable, visible shelf.
     */
    public static final int SHELF_TERRAIN_DEPTH = 8;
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
        double target;
        if (d < SHELF_TERRAIN_DEPTH) {
            // The shelf: depth is proportional to the terrain's own depth, so the coast descends
            // at the same gentle rate the land does instead of stepping down 15 blocks at once.
            target = MIN_OCEAN_DEPTH * (d / (double) SHELF_TERRAIN_DEPTH);
        } else {
            // Open ocean: the water column grows with the terrain's own depth, so the sea floor is
            // 30-70 blocks down and the basins are deeper still.
            target = MIN_OCEAN_DEPTH + (d - SHELF_TERRAIN_DEPTH) * DEEP_GAIN;
        }
        int depth = (int) Math.round(Math.min(target, MAX_OCEAN_DEPTH));
        // The floor may never rise above the terrain it replaces (a shelf column is still a
        // sub-sea column): the ramp above already guarantees it, this keeps it true if the
        // constants are ever retuned.
        if (depth < d) depth = d;
        return sea - depth;
    }
}
