package com.modscreating.unlimitedspace.core.worldgen.features;

import com.modscreating.unlimitedspace.core.seed.Seeds;

/**
 * PROG RUN 4 - THE LAVA FIELD LATTICE: the placement authority for molten bodies.
 *
 * <h2>The defect this replaces</h2>
 * {@code PlanetFeaturePlacer.placePool} placed a pool at a local offset inside ONE chunk and then
 * required the whole basin to fit inside that chunk. With {@code radius = ceil(maxRadius) + 1} and
 * {@code maxRadius = max(radiusX, radiusZ) * 2.15} (base radius 2..15), the arithmetic was
 * unsatisfiable for every pool with {@code radius >= 8}:
 *
 * <pre>
 *   span = max(1, 16 - 2 * (radius + 1))        -> 1 as soon as radius >= 7
 *   lx   = radius + 1 + fraction * span         -> radius + 1
 *   guard: lx + radius >= 2 * radius + 1 >= 17  -> always outside the 16-block chunk
 * </pre>
 *
 * <p>So every large pool - i.e. every lava lake the morphology system can produce - was silently
 * discarded, and the same code path also places the province brine pools and the oasis basin. That
 * is why a volcanic world measured {@code lavaMaskShare 0.0721} and showed no lava at all.
 *
 * <h2>The fix: a LATTICE, not a per-chunk offset</h2>
 * A site is a property of a CELL of {@code cellChunks x cellChunks} chunks, not of a chunk. Its
 * centre, its morphology seed and its existence are all pure functions of
 * {@code (featureSeed, cellX, cellZ)}. A chunk therefore does not "own" a pool; it asks which cells
 * can reach it and draws its own INTERSECTION with each. That keeps three properties at once:
 *
 * <ul>
 *   <li><b>deterministic per {@code (seed, id)}</b> - the same cell always yields the same site, so
 *       a pool is drawn identically by every chunk it crosses;</li>
 *   <li><b>chunk-bounded writes</b> - the generator only ever writes inside the chunk it was given,
 *       which is the real contract of {@code fillFromNoise};</li>
 *   <li><b>pools larger than a chunk</b> - the basin is no longer clipped by a 16-block box.</li>
 * </ul>
 *
 * <p>Pure domain: no Minecraft types, no world access.
 */
public final class LavaFieldSites {

    /**
     * Cell size of the LAKE lattice, in chunks. 6 chunks = 96 blocks: a cell is wider than the
     * largest pool (radius 34) plus its centre jitter, so a lake stays inside its own cell and a
     * 3x3 neighbourhood is more than enough to find every site that can reach a chunk.
     */
    public static final int LAKE_CELL_CHUNKS = 6;
    /** Cell size of the ordinary (brine / geothermal) pool lattice, in chunks. */
    public static final int POOL_CELL_CHUNKS = 4;
    /** How many cells to either side must be inspected for a site that can reach this chunk. */
    public static final int CELL_RANGE = 1;

    /**
     * Conservative bounding radius of a pool in blocks. It is the morphology's own proven bound
     * ({@code 2.15 * 15 = 32.25}) plus one block of rounding margin, and it is what the lattice
     * uses to decide whether a cell can reach a chunk WITHOUT building the morphology.
     */
    public static final double MAX_POOL_RADIUS = 34.0;

    /**
     * PROG RUN 5 - the largest surface-height spread a lake site may have across its own declared
     * radius and still be a CALDERA rather than a slope.
     *
     * <p>Measured on VOLCANIC_system_0000_planet_00 (seed 19234): the pre-terrain surface across a
     * 34-block disc on a cone flank spans 40-70 blocks, while a summit/caldera floor spans under 20.
     * 20.0 is therefore the boundary between "a basin exists here" and "this is a hillside".
     *
     * <p>It lives here, next to {@link #MAX_POOL_RADIUS}, because it is a property of the SITE
     * LATTICE and not of the placer: the probe that reports site statistics
     * ({@code Probe6LavaSites}) must read the very same number the generator applies, or the two
     * disagree about which sites are real.
     */
    public static final double CALDERA_MAX_SPREAD = 20.0;

    /** Longest outflow channel a lake may produce, in blocks. */
    public static final int MAX_FLOW_LENGTH = 84;

    private LavaFieldSites() {}

    /**
     * One candidate site. {@code present} is false when the cell rolled no site at all; the caller
     * then does nothing, which is the common case and costs two hash mixes.
     */
    public record Site(boolean present, long seed, int centerX, int centerZ, double chance) {
        static Site none() {
            return new Site(false, 0L, 0, 0, 0.0);
        }
    }

    /** Blocks per cell for a given lattice. */
    public static int cellBlocks(int cellChunks) {
        return cellChunks * 16;
    }

    /**
     * The LAKE site of a cell, in WORLD coordinates.
     *
     * <p>The chance is a property of the cell alone. The centre is jittered inside the cell but
     * never closer than {@link #MAX_POOL_RADIUS} to its edge, so the largest possible pool still
     * fits inside the cell - which is what makes the 3x3 neighbourhood sufficient.
     */
    public static Site lakeSite(long featureSeed, int cellX, int cellZ) {
        return site(featureSeed, cellX, cellZ, LAKE_CELL_CHUNKS, "us.lava.lake");
    }

    /** The ordinary pool site (brine / geothermal) of a cell, in world coordinates. */
    public static Site poolSite(long featureSeed, int cellX, int cellZ) {
        return site(featureSeed, cellX, cellZ, POOL_CELL_CHUNKS, "us.lava.pool");
    }

    private static Site site(long featureSeed, int cellX, int cellZ, int cellChunks,
                             String namespace) {
        long seed = Seeds.derive(featureSeed, namespace, cellX, cellZ);
        int cell = cellBlocks(cellChunks);
        int margin = (int) Math.ceil(MAX_POOL_RADIUS) + 2;
        int half = cell / 2;
        // Keep the centre far enough from the cell edge that the largest pool stays inside.
        int jitter = Math.max(1, half - margin);
        int baseX = cellX * cell + half;
        int baseZ = cellZ * cell + half;
        int cx = baseX + (int) Math.round(Seeds.rangeDouble(seed, 1L, -jitter, jitter));
        int cz = baseZ + (int) Math.round(Seeds.rangeDouble(seed, 2L, -jitter, jitter));
        return new Site(true, seed, cx, cz, Seeds.fraction(seed, 3L));
    }

    /**
     * The cells whose sites can reach the chunk at {@code (chunkX, chunkZ)}.
     *
     * <p>Returned as {@code {minCellX, maxCellX, minCellZ, maxCellZ}} for a lattice.
     */
    public static int[] cellSpan(int chunkX, int chunkZ, int cellChunks) {
        int minX = Math.floorDiv(chunkX, cellChunks) - CELL_RANGE;
        int maxX = Math.floorDiv(chunkX, cellChunks) + CELL_RANGE;
        int minZ = Math.floorDiv(chunkZ, cellChunks) - CELL_RANGE;
        int maxZ = Math.floorDiv(chunkZ, cellChunks) + CELL_RANGE;
        return new int[]{minX, maxX, minZ, maxZ};
    }

    /** True when a circle of {@code radius} at ({@code cx},{@code cz}) can touch a chunk. */
    public static boolean reachesChunk(int cx, int cz, double radius,
                                       int minBX, int minBZ) {
        // Closest point of the 16x16 chunk box to the circle centre.
        double nx = Math.max(minBX, Math.min(minBX + 15, cx));
        double nz = Math.max(minBZ, Math.min(minBZ + 15, cz));
        double dx = cx - nx;
        double dz = cz - nz;
        return dx * dx + dz * dz <= radius * radius;
    }
}
