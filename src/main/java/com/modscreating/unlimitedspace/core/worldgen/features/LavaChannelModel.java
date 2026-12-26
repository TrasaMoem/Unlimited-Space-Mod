package com.modscreating.unlimitedspace.core.worldgen.features;

import com.modscreating.unlimitedspace.core.seed.Seeds;

import java.util.Arrays;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.IntBinaryOperator;

/**
 * WG PASS E - THE LIVE LAVA CHANNEL MODEL (pure domain).
 *
 * <h2>Why this exists</h2>
 * The old outflow / flank "channels" were an analytic ribbon of lava SOURCE blocks placed flush
 * with the terrain, and the fissure cores were a solid ribbon of sources too. A channel that is
 * 100% sources with no air in it has no head difference and nothing for the vanilla fluid ticks
 * to do: in game it read as a frozen orange staircase.
 *
 * <p>A real channel is the opposite: a carved trench whose bed descends with the terrain, with
 * lava SOURCE blocks spaced along the thalweg (one every 3..6 blocks). The fluid ticks then
 * spread each source into the trench between them and run it downhill, so the channel fills with
 * FLOWING lava instead of static source blocks.
 *
 * <h2>Determinism and chunk-bounded writes</h2>
 * The thalweg is a pure function of the start point and the terrain height probe, so every chunk
 * that intersects the channel's neighbourhood walks the identical path and writes only its own
 * columns. {@link #traceCached} memoises the walk per (site, channel) so a 80-step walk is not
 * re-evaluated by every chunk the channel passes.
 */
public final class LavaChannelModel {

    /** Minimum distance between two lava sources along a channel, in blocks. */
    public static final int MIN_SOURCE_SPACING = 3;
    /** Maximum distance between two lava sources along a channel, in blocks. */
    public static final int MAX_SOURCE_SPACING = 6;
    /** Longest channel a single site may produce, in blocks. */
    public static final int MAX_STEPS = 84;
    /** How many consecutive flat steps the walk may take before it gives up, in blocks. */
    public static final int MAX_FLAT_RUN = 5;

    private static final int[] DX = {0, 1, 1, 1, 0, -1, -1, -1};
    private static final int[] DZ = {-1, -1, 0, 1, 1, 1, 0, -1};

    /** Bounded cache of traced paths (key = site/channel seed). */
    private static final ConcurrentHashMap<Long, Path> CACHE = new ConcurrentHashMap<>();
    private static final int CACHE_LIMIT = 512;

    /** Two-argument column predicate (x, z). */
    @FunctionalInterface
    public interface ColumnPredicate {
        boolean test(int x, int z);
    }

    private LavaChannelModel() {}

    /** One traced thalweg: world coordinates and the terrain height at each step. */
    public static final class Path {
        public final int[] xs;
        public final int[] zs;
        public final int[] hs;
        public final int length;

        Path(int[] xs, int[] zs, int[] hs, int length) {
            this.xs = xs;
            this.zs = zs;
            this.hs = hs;
            this.length = length;
        }
    }

    /**
     * Greedy downhill walk from {@code (sx, sz)}. At each step the walk moves to the lowest
     * neighbour that is strictly lower than the current column; when no neighbour is lower it
     * continues across flat ground in the current heading (at most {@link #MAX_FLAT_RUN} steps)
     * and stops when the ground rises or the flat run is exhausted. Revisiting a column stops the
     * walk. The result is deterministic for a given height probe.
     *
     * @param initDirX initial heading x (-1..1)
     * @param initDirZ initial heading z (-1..1)
     * @param height   terrain height probe (blocks)
     * @param allowed  optional mask of walkable columns (null = all)
     */
    public static Path traceDownhill(int sx, int sz, int initDirX, int initDirZ, int maxSteps,
                                     IntBinaryOperator height, ColumnPredicate allowed) {
        int cap = Math.max(1, maxSteps);
        int[] xs = new int[cap];
        int[] zs = new int[cap];
        int[] hs = new int[cap];
        int n = 0;
        int x = sx;
        int z = sz;
        int h = height.applyAsInt(x, z);
        xs[n] = x;
        zs[n] = z;
        hs[n] = h;
        n++;
        int dirX = initDirX;
        int dirZ = initDirZ;
        int flatRun = 0;
        while (n < cap) {
            int bestI = -1;
            int bestH = Integer.MAX_VALUE;
            int bestDot = Integer.MIN_VALUE;
            int flatI = -1;
            int flatDot = Integer.MIN_VALUE;
            for (int d = 0; d < 8; d++) {
                int nx = x + DX[d];
                int nz = z + DZ[d];
                if (allowed != null && !allowed.test(nx, nz)) continue;
                if (visited(xs, zs, n, nx, nz)) continue;
                int nh = height.applyAsInt(nx, nz);
                int dot = DX[d] * dirX + DZ[d] * dirZ;
                if (nh < h) {
                    if (nh < bestH || (nh == bestH && dot > bestDot)) {
                        bestH = nh;
                        bestI = d;
                        bestDot = dot;
                    }
                } else if (nh == h && dot > flatDot) {
                    flatDot = dot;
                    flatI = d;
                }
            }
            int pick;
            if (bestI >= 0) {
                pick = bestI;
                h = bestH;
                flatRun = 0;
            } else if (flatI >= 0 && flatRun < MAX_FLAT_RUN) {
                pick = flatI;
                flatRun++;
            } else {
                break;
            }
            dirX = DX[pick];
            dirZ = DZ[pick];
            x += DX[pick];
            z += DZ[pick];
            xs[n] = x;
            zs[n] = z;
            hs[n] = h;
            n++;
        }
        return new Path(xs, zs, hs, n);
    }

    /** Memoised {@link #traceDownhill}; the key must identify the site AND the channel. */
    public static Path traceCached(long key, int sx, int sz, int initDirX, int initDirZ,
                                   int maxSteps, IntBinaryOperator height,
                                   ColumnPredicate allowed) {
        Path p = CACHE.get(key);
        if (p != null) return p;
        if (CACHE.size() > CACHE_LIMIT) CACHE.clear();
        p = traceDownhill(sx, sz, initDirX, initDirZ, maxSteps, height, allowed);
        CACHE.put(key, p);
        return p;
    }

    /** Drops the path cache (probes/tests that swap the height probe between runs). */
    public static void clearCache() {
        CACHE.clear();
    }

    /**
     * Step indices along the path that carry a lava SOURCE block: always the first step, then one
     * every {@link #MIN_SOURCE_SPACING}..{@link #MAX_SOURCE_SPACING} blocks. On ground that drops
     * at least 2 blocks over the next 4 steps the spacing widens to 5..6 (the falling lava feeds
     * the next stretch by itself); on flatter ground it tightens to 3..4 (a source only spreads 3
     * blocks across flat ground). The last step always carries a source (terminal pool).
     */
    public static int[] sourceSteps(Path path, long seed) {
        int n = path.length;
        if (n <= 0) return new int[0];
        int[] out = new int[n];
        int k = 0;
        out[k++] = 0;
        int i = 0;
        while (i < n - 1) {
            int ahead = Math.min(n - 1, i + 4);
            int drop = path.hs[i] - path.hs[ahead];
            int spacing = (drop >= 2 ? 5 : 3) + (int) (Seeds.fraction(seed, 100L + i) * 2.0);
            if (spacing < MIN_SOURCE_SPACING) spacing = MIN_SOURCE_SPACING;
            if (spacing > MAX_SOURCE_SPACING) spacing = MAX_SOURCE_SPACING;
            int next = i + spacing;
            if (next >= n - 1) {
                // Terminal source: only when it keeps the minimum spacing; otherwise the last
                // source already sits within MIN_SOURCE_SPACING of the terminal pool.
                if (n - 1 - i >= MIN_SOURCE_SPACING) out[k++] = n - 1;
                break;
            }
            i = next;
            out[k++] = i;
        }
        return Arrays.copyOf(out, k);
    }

    /** Fraction of consecutive path steps that do not climb (flow can run downhill). */
    public static double downhillFraction(Path path) {
        if (path.length < 2) return 1.0;
        int ok = 0;
        for (int i = 1; i < path.length; i++) {
            if (path.hs[i] <= path.hs[i - 1]) ok++;
        }
        return ok / (double) (path.length - 1);
    }

    private static boolean visited(int[] xs, int[] zs, int n, int x, int z) {
        for (int i = 0; i < n; i++) {
            if (xs[i] == x && zs[i] == z) return true;
        }
        return false;
    }
}
