package com.modscreating.unlimitedspace.core.worldgen.terrain;

import com.modscreating.unlimitedspace.core.planets.PlanetSurface;
import com.modscreating.unlimitedspace.core.seed.Seeds;

/**
 * WG PASS F — deterministic 3D cave field for every SOLID planet surface.
 *
 * <p>Four morphologies, all pure functions of (planet seed, surface type, x, y, z):
 * <ul>
 *   <li><b>cheese caverns</b> — blobby rooms from a two-octave 3D value-noise threshold;</li>
 *   <li><b>spaghetti tunnels</b> — worm tunnels where two independent 3D noise fields are both
 *       close to 0.5 (the classic intersection-of-two-isosurfaces trick);</li>
 *   <li><b>vertical shafts / chimneys</b> — a 2D cell lattice; part of them are sinkholes that
 *       breach the surface, the rest are blind chimneys that connect deep caves to mid levels;</li>
 *   <li><b>cave-mouth chambers</b> — a 2D cell lattice of surface mouths (a funnel opening)
 *       connected to an ellipsoid chamber just below the surface.</li>
 * </ul>
 *
 * <p>Cost: the 3D fields are precomputed ONCE per chunk on a 4×4×4 grid (5×5 columns, one
 * sample every 4 blocks in y) from per-chunk lattice corner tables, then interpolated per block.
 * The lattice corner tables are tiny (a handful of corner hashes per field per chunk), so a
 * chunk costs a few hundred hashes plus a linear pass over the grid — no allocation, no
 * per-block noise. All scratch lives in a caller-owned {@link Scratch}; the field itself has no
 * mutable state and is safe to share between chunk-generation workers.
 *
 * <p>Block rules are applied by the caller (the chunk generator): a normal cave never reaches
 * the top {@link #ROOF_THICKNESS} blocks of a column, never enters the bottom
 * {@link #FLOOR_MARGIN} blocks, is skipped for columns under a fluid body, and shafts / mouths
 * are the only places where the surface layer is breached.
 */
public final class CaveField {

    /** Horizontal spacing of the per-chunk cave grid (blocks). */
    public static final int STEP = 4;
    /** Grid points per horizontal axis: 0, 4, 8, 12, 16. */
    public static final int GRID_XZ = 5;
    /** Solid roof kept between a normal cave and the surface. */
    public static final int ROOF_THICKNESS = 4;
    /** Solid floor kept above minY (never carve the bottom layers). */
    public static final int FLOOR_MARGIN = 5;
    /** On VOLCANIC worlds, deep caves below minY + this depth hold supported lava at their floor. */
    public static final int DEEP_LAVA_DEPTH = 28;

    private static final int MAX_LAYERS = 200; // supports up to 800 blocks of world height

    private static final long NS_CHEESE0 = Seeds.hash("us.cave.cheese0");
    private static final long NS_CHEESE1 = Seeds.hash("us.cave.cheese1");
    private static final long NS_TUNNEL0 = Seeds.hash("us.cave.tunnel0");
    private static final long NS_TUNNEL1 = Seeds.hash("us.cave.tunnel1");
    private static final long NS_SHAFT = Seeds.hash("us.cave.shaft");
    private static final long NS_MOUTH = Seeds.hash("us.cave.mouth");

    private static final double CHEESE_FREQ = 1.0 / 52.0;
    private static final double CHEESE_FINE_FREQ = 1.0 / 22.6;
    private static final double TUNNEL_FREQ = 1.0 / 34.0;

    private static final int SHAFT_CELL = 112;
    private static final int MOUTH_CELL = 176;

    private CaveField() {}

    /** Caves exist on every SOLID surface; gas giants and ocean floors are left alone. */
    public static boolean enabled(PlanetSurface surface) {
        if (surface == null) return false;
        return surface != PlanetSurface.OCEANIC && surface != PlanetSurface.GASEOUS;
    }

    /** Depth above minY under which VOLCANIC caves hold supported lava at their floor. */
    public static int deepLavaY(int minY, PlanetSurface surface) {
        return surface == PlanetSurface.SOLID_VOLCANIC ? minY + DEEP_LAVA_DEPTH : Integer.MIN_VALUE;
    }

    // ------------------------------------------------------------------ per-type flavour

    /** Per-surface morphology tuning. Immutable. */
    public static final class Params {
        public final PlanetSurface surface;
        public final double cheeseThreshold;
        public final double tunnelThreshold;
        public final double shaftChance;
        public final double shaftReachSurfaceShare;
        public final double mouthChance;

        Params(PlanetSurface surface, double cheeseThreshold, double tunnelThreshold,
               double shaftChance, double shaftReachSurfaceShare, double mouthChance) {
            this.surface = surface;
            this.cheeseThreshold = cheeseThreshold;
            this.tunnelThreshold = tunnelThreshold;
            this.shaftChance = shaftChance;
            this.shaftReachSurfaceShare = shaftReachSurfaceShare;
            this.mouthChance = mouthChance;
        }
    }

    private static final Params ROCKY = new Params(PlanetSurface.SOLID_ROCKY,
            0.735, 0.026, 0.30, 0.62, 0.55);
    private static final Params DESERT = new Params(PlanetSurface.SOLID_DESERT,
            0.745, 0.028, 0.32, 0.62, 0.50);
    private static final Params BARREN = new Params(PlanetSurface.SOLID_BARREN,
            0.742, 0.028, 0.32, 0.62, 0.50);
    private static final Params VOLCANIC = new Params(PlanetSurface.SOLID_VOLCANIC,
            0.735, 0.030, 0.25, 0.60, 0.45);
    private static final Params ICE = new Params(PlanetSurface.SOLID_ICE,
            0.735, 0.026, 0.25, 0.60, 0.45);
    private static final Params FOREST = new Params(PlanetSurface.SOLID_FOREST,
            0.735, 0.027, 0.28, 0.62, 0.50);

    public static Params paramsFor(PlanetSurface surface) {
        if (surface == null) return ROCKY;
        return switch (surface) {
            case SOLID_DESERT -> DESERT;
            case SOLID_BARREN -> BARREN;
            case SOLID_VOLCANIC -> VOLCANIC;
            case SOLID_ICE -> ICE;
            case SOLID_FOREST -> FOREST;
            default -> ROCKY; // SOLID_ROCKY (incl. crystal worlds)
        };
    }

    // ------------------------------------------------------------------ noise lattice

    /**
     * One 3D value-noise field with its integer lattice corners precomputed for a chunk.
     * Trilinear smoothstep interpolation between corners. Reused per thread (no allocation
     * after warm-up).
     */
    private static final class Lattice {
        private static final int MAX_N = 6;
        private static final int MAX_NY = 40;
        private final float[] v = new float[MAX_N * MAX_N * MAX_NY];
        private long seed;
        private long ns;
        private double freq;
        private int ix0, iy0, iz0, nx, ny, nz;

        void build(long seed, long ns, double freq, int minBX, int minBZ, int minY, int maxY) {
            this.seed = seed;
            this.ns = ns;
            this.freq = freq;
            ix0 = floor(minBX * freq);
            int ix1 = floor((minBX + 16) * freq) + 1;
            iz0 = floor(minBZ * freq);
            int iz1 = floor((minBZ + 16) * freq) + 1;
            iy0 = floor(minY * freq);
            int iy1 = floor(maxY * freq) + 1;
            nx = Math.min(MAX_N, ix1 - ix0 + 1);
            ny = Math.min(MAX_NY, iy1 - iy0 + 1);
            nz = Math.min(MAX_N, iz1 - iz0 + 1);
            int i = 0;
            for (int yy = 0; yy < ny; yy++) {
                long wy = iy0 + yy;
                for (int zz = 0; zz < nz; zz++) {
                    long wz = iz0 + zz;
                    for (int xx = 0; xx < nx; xx++) {
                        long h = Seeds.derive3(seed, ns, ix0 + xx, wy, wz);
                        v[i++] = (float) Seeds.fraction(h, 0L);
                    }
                }
            }
        }

        float sample(double x, double y, double z) {
            double sx = x * freq - ix0;
            double sy = y * freq - iy0;
            double sz = z * freq - iz0;
            int x0 = (int) sx;
            int y0 = (int) sy;
            int z0 = (int) sz;
            if (x0 < 0) x0 = 0;
            if (z0 < 0) z0 = 0;
            if (y0 < 0) y0 = 0;
            if (x0 > nx - 2) x0 = nx - 2;
            if (z0 > nz - 2) z0 = nz - 2;
            if (y0 > ny - 2) y0 = ny - 2;
            float tx = smooth(sx - x0);
            float ty = smooth(sy - y0);
            float tz = smooth(sz - z0);
            int base = (y0 * nz + z0) * nx + x0;
            int base1 = base + nz * nx;
            float v000 = v[base];
            float v100 = v[base + 1];
            float v001 = v[base + nx];
            float v101 = v[base + nx + 1];
            float v010 = v[base1];
            float v110 = v[base1 + 1];
            float v011 = v[base1 + nx];
            float v111 = v[base1 + nx + 1];
            float a = v000 + (v100 - v000) * tx;
            float b = v001 + (v101 - v001) * tx;
            float c = v010 + (v110 - v010) * tx;
            float d = v011 + (v111 - v011) * tx;
            float e = a + (b - a) * tz;
            float f = c + (d - c) * tz;
            return e + (f - e) * ty;
        }

        private static float smooth(double t) {
            return (float) (t * t * (3.0 - 2.0 * t));
        }

        private static int floor(double v) {
            int i = (int) v;
            return v < i ? i - 1 : i;
        }
    }

    // ------------------------------------------------------------------ per-thread scratch

    /**
     * Caller-owned (one per chunk-worker thread) scratch: the per-chunk cave grid, the four
     * lattice tables, and the current column's interpolated potential line plus shaft / mouth
     * descriptors. Never shared between threads.
     */
    public static final class Scratch {
        private final float[] grid = new float[GRID_XZ * GRID_XZ * MAX_LAYERS];
        private final float[] line = new float[MAX_LAYERS];
        private final Lattice cheese0 = new Lattice();
        private final Lattice cheese1 = new Lattice();
        private final Lattice tunnel0 = new Lattice();
        private final Lattice tunnel1 = new Lattice();

        private long seed;
        private Params params = ROCKY;
        private int minY;
        private int layers;

        // current column
        private int h;
        private boolean shaftOn;
        private double shaftD2;
        private double shaftR2;
        private double shaftFunnelR2;
        private int shaftTop;
        private int shaftBottom;
        private int shaftFunnelStart;
        private boolean mouthOn;
        private double mouthD2;
        private double mouthR;
        private double mouthDepth;
        private double chamberR;
        private double chamberR2;
        private double chamberCy;
        private double chamberRy;

        public Scratch() {}

        public Params params() { return params; }

        /** Builds the chunk's cave grid. {@code maxY} is the highest block Y of the chunk. */
        public void prepare(long planetSeed, PlanetSurface surface, int minBX, int minBZ,
                            int minY, int maxY) {
            this.seed = planetSeed;
            this.params = paramsFor(surface);
            this.minY = minY;
            int span = Math.max(1, maxY - minY);
            this.layers = Math.min(MAX_LAYERS, span / STEP + 2);
            int gridMaxY = minY + (layers - 1) * STEP;
            cheese0.build(seed, NS_CHEESE0, CHEESE_FREQ, minBX, minBZ, minY, gridMaxY);
            cheese1.build(seed, NS_CHEESE1, CHEESE_FINE_FREQ, minBX, minBZ, minY, gridMaxY);
            tunnel0.build(seed, NS_TUNNEL0, TUNNEL_FREQ, minBX, minBZ, minY, gridMaxY);
            tunnel1.build(seed, NS_TUNNEL1, TUNNEL_FREQ, minBX, minBZ, minY, gridMaxY);
            double cheeseThr = params.cheeseThreshold;
            double tunnelThr = params.tunnelThreshold;
            for (int gx = 0; gx < GRID_XZ; gx++) {
                int wx = minBX + gx * STEP;
                for (int gz = 0; gz < GRID_XZ; gz++) {
                    int wz = minBZ + gz * STEP;
                    int base = (gx * GRID_XZ + gz) * layers;
                    for (int k = 0; k < layers; k++) {
                        int wy = minY + k * STEP;
                        float cheese = 0.72f * cheese0.sample(wx, wy, wz)
                                + 0.28f * cheese1.sample(wx, wy, wz);
                        float ta = tunnel0.sample(wx, wy, wz);
                        float tb = tunnel1.sample(wx, wy, wz);
                        float dev = Math.max(Math.abs(ta - 0.5f), Math.abs(tb - 0.5f));
                        float pot = Math.max(cheese - (float) cheeseThr,
                                (float) tunnelThr - dev);
                        grid[base + k] = pot;
                    }
                }
            }
        }

        /**
         * Starts a column: interpolates the cave potential along y and resolves the column's
         * shaft / mouth descriptors. {@code lx, lz} are chunk-local (0..15), {@code bx, bz}
         * world coordinates, {@code surfaceY} the column's terrain surface height.
         */
        public void beginColumn(int lx, int lz, int bx, int bz, int surfaceY) {
            this.h = surfaceY;
            int ix = lx >> 2;
            int iz = lz >> 2;
            float wx = (lx & 3) * 0.25f;
            float wz = (lz & 3) * 0.25f;
            int rowA = (ix * GRID_XZ + iz) * layers;
            int rowB = ((ix + 1) * GRID_XZ + iz) * layers;
            int rowC = (ix * GRID_XZ + (iz + 1)) * layers;
            int rowD = ((ix + 1) * GRID_XZ + (iz + 1)) * layers;
            for (int k = 0; k < layers; k++) {
                float a = grid[rowA + k] + (grid[rowB + k] - grid[rowA + k]) * wx;
                float b = grid[rowC + k] + (grid[rowD + k] - grid[rowC + k]) * wx;
                line[k] = a + (b - a) * wz;
            }
            resolveShaft(bx, bz);
            resolveMouth(bx, bz);
        }

        private void resolveShaft(int bx, int bz) {
            shaftOn = false;
            int cx = Math.floorDiv(bx, SHAFT_CELL);
            int cz = Math.floorDiv(bz, SHAFT_CELL);
            long cell = Seeds.derive2(seed, NS_SHAFT, cx, cz);
            if (Seeds.fraction(cell, 1L) >= params.shaftChance) return;
            double ox = 0.18 + 0.64 * Seeds.fraction(cell, 2L);
            double oz = 0.18 + 0.64 * Seeds.fraction(cell, 3L);
            double centreX = cx * SHAFT_CELL + ox * SHAFT_CELL;
            double centreZ = cz * SHAFT_CELL + oz * SHAFT_CELL;
            double dx = bx + 0.5 - centreX;
            double dz = bz + 0.5 - centreZ;
            double r = 2.0 + 3.2 * Seeds.fraction(cell, 4L);
            boolean reach = Seeds.fraction(cell, 5L) < params.shaftReachSurfaceShare;
            double blind = 10.0 + 30.0 * Seeds.fraction(cell, 6L);
            // Shafts connect the surface (sinkhole) or mid levels to the deep caves, never the
            // whole crust from the world floor: they span 45..120 blocks below the surface.
            double depth = 45.0 + 75.0 * Seeds.fraction(cell, 7L);
            shaftD2 = dx * dx + dz * dz;
            shaftR2 = r * r;
            shaftFunnelR2 = (r * 1.7) * (r * 1.7);
            shaftBottom = Math.max(minY + FLOOR_MARGIN, h - (int) depth);
            if (reach) {
                shaftTop = h;
                shaftFunnelStart = h - 7;
            } else {
                shaftTop = h - ROOF_THICKNESS - (int) blind;
                shaftFunnelStart = Integer.MAX_VALUE;
            }
            shaftOn = shaftTop > shaftBottom && shaftD2 < shaftFunnelR2;
        }

        private void resolveMouth(int bx, int bz) {
            mouthOn = false;
            int cx = Math.floorDiv(bx, MOUTH_CELL);
            int cz = Math.floorDiv(bz, MOUTH_CELL);
            long cell = Seeds.derive2(seed, NS_MOUTH, cx, cz);
            if (Seeds.fraction(cell, 1L) >= params.mouthChance) return;
            double ox = 0.16 + 0.68 * Seeds.fraction(cell, 2L);
            double oz = 0.16 + 0.68 * Seeds.fraction(cell, 3L);
            double centreX = cx * MOUTH_CELL + ox * MOUTH_CELL;
            double centreZ = cz * MOUTH_CELL + oz * MOUTH_CELL;
            double dx = bx + 0.5 - centreX;
            double dz = bz + 0.5 - centreZ;
            double mouthR = 4.5 + 4.5 * Seeds.fraction(cell, 4L);
            double depth = 12.0 + 10.0 * Seeds.fraction(cell, 5L);
            double chamberR = 9.0 + 6.0 * Seeds.fraction(cell, 6L);
            double chamberRy = chamberR * 0.6;
            mouthD2 = dx * dx + dz * dz;
            if (mouthD2 > chamberR * chamberR) return;
            this.mouthR = mouthR;
            this.mouthDepth = depth;
            this.chamberR = chamberR;
            this.chamberR2 = chamberR * chamberR;
            this.chamberRy = chamberRy;
            this.chamberCy = h - depth - chamberRy * 0.5;
            mouthOn = true;
        }

        /**
         * Whether the cave field carves block y of the current column. The caller applies the
         * world-level rules (fluid columns, lava, flavour) on top.
         */
        public boolean carvedAt(int y) {
            if (y > h || y < minY + FLOOR_MARGIN) return false;
            if (y <= h - ROOF_THICKNESS) {
                int rel = y - minY;
                int k = rel >> 2;
                if (k + 1 < layers) {
                    float pot = line[k] + (line[k + 1] - line[k]) * ((rel & 3) * 0.25f);
                    if (pot > 0f) return true;
                }
            }
            if (shaftOn && y >= shaftBottom && y <= shaftTop
                    && shaftD2 < (y >= shaftFunnelStart ? shaftFunnelR2 : shaftR2)) {
                return true;
            }
            if (mouthOn) {
                double dy = h - y;
                if (dy >= 0.0 && dy < mouthDepth) {
                    double t = dy / mouthDepth;
                    double rr = mouthR * (1.0 - t * t);
                    if (mouthD2 < rr * rr) return true;
                }
                double q = (y - chamberCy) / chamberRy;
                if (q > -1.0 && q < 1.0 && mouthD2 / chamberR2 + q * q < 1.0) return true;
            }
            return false;
        }

        /** True when the current column's surface block itself is breached (cave mouth/sinkhole). */
        public boolean breachesSurface() {
            return carvedAt(h);
        }
    }
}
