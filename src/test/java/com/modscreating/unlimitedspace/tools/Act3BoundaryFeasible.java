package com.modscreating.unlimitedspace.tools;

import com.modscreating.unlimitedspace.core.worldgen.biome.BiomeMaskField;
import com.modscreating.unlimitedspace.core.worldgen.biome.BoundaryTransitionField;
import com.modscreating.unlimitedspace.core.worldgen.biome.V3ColumnSampler;
import com.modscreating.unlimitedspace.core.worldgen.biome.WorldgenColumnSample;
import com.modscreating.unlimitedspace.core.worldgen.profile.PlanetPhysicalProfile;
import com.modscreating.unlimitedspace.core.worldgen.relief.ReliefArchetype;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.Locale;

/**
 * ACT-3 A2 — the FEASIBILITY experiment: is there ANY configuration of the V3.4 boundary layer
 * that satisfies its own erosion contract once the domain warp is correct?
 *
 * <h2>Why this test exists</h2>
 * Run 3 fixed a real bug in {@link BoundaryTransitionField}: the integer {@code value01} overload
 * delegated with {@code 1.0 / wavelength}, so every octave's domain warp was per-block white noise
 * with an amplitude of {@code 0.75 * wavelength} blocks. That bug was the measured cause of the
 * visible surface mottle, so it had to be fixed. It also turned out to be the thing that was
 * supplying the erosion signature the V3.4 guards measure.
 *
 * <p>Three sweeps have now bounded the problem:
 * <ul>
 *   <li>amplitude 1 -> 12 gate widths: turning gain flat, contacts FALL, overwritten interior
 *       11.5% -> 34.4%;</li>
 *   <li>octave weights 0.50/0.32/0.18 -> 0.10/0.30/0.60: aggregate turning gain 0.0018 -> 0.0084;</li>
 *   <li>warp depth 0.75 -> 12: aggregate turning gain 0.0018 -> 0.0139, but seed 0xc103 inverts.</li>
 * </ul>
 * None of them reaches the guard's {@code aggregate turnsGain > 0.02}, and none keeps every seed
 * non-regressing. This class runs the cross product and reports, for each configuration, whether
 * the FULL guard set is satisfiable. If at least one configuration passes, that configuration is
 * the answer and the constants move to it. If none does, the contract itself was calibrated against
 * the bug and that is the finding to report.
 *
 * <h2>Fidelity</h2>
 * The octave stack is re-implemented only so the weights and the depth can vary.
 * {@link #validateAgainstProduction} proves the harness equals {@link BoundaryTransitionField#edgeDetail}
 * bit for bit on every gated column of every seed at the production configuration, which is read
 * from the field rather than assumed. If it does not, the test throws and prints nothing.
 */
@Tag("audit")
public class Act3BoundaryFeasible {

    private static final long[] SEEDS = {0xC100L, 0xC101L, 0xC102L, 0xC103L};
    private static final int RES = 96;
    private static final int STEP = 8;
    private static final int ORIGIN = -(RES / 2) * STEP;

    private static final double[][] WEIGHTS = {
            {0.15, 0.35, 0.50}, {0.12, 0.33, 0.55}, {0.10, 0.30, 0.60}, {0.08, 0.27, 0.65},
    };
    private static final double[] DEPTHS = {3.0, 4.0, 5.0, 6.0};

    @Test
    void theFeasibilityOfTheErosionContractIsMeasured() {
        // Fidelity first: prove the harness equals production at the production configuration,
        // before any swept number is printed. This is unconditional and does not depend on the
        // sweep containing the production pair (it does not, and that is fine).
        for (long seed : SEEDS) {
            validateAgainstProduction(seed);
        }
        int feasible = 0;
        for (double[] w : WEIGHTS) {
            for (double depth : DEPTHS) {
                double aggTurns = 0.0;
                int aggPocket = 0;
                int aggContact = 0;
                boolean allSeedsOk = true;
                boolean anyNoise = false;
                boolean anyConfetti = false;
                double worstLen = Double.MAX_VALUE;
                double worstTurns = Double.MAX_VALUE;
                StringBuilder per = new StringBuilder();
                for (long seed : SEEDS) {
                    Captured cap = capture(seed);
                    Spectrum s33 = Spectrum.of(cap.v33);
                    int[][] grid = render(cap, w, depth);
                    Spectrum s = Spectrum.of(grid);
                    double turnsGain = s.turnsPerCell - s33.turnsPerCell;
                    int pocketGain = s.pockets - s33.pockets;
                    int contactGain = s.contacts - s33.contacts;
                    aggTurns += turnsGain;
                    aggPocket += pocketGain;
                    aggContact += contactGain;
                    worstLen = Math.min(worstLen, s.lengthPerCell / Math.max(1e-9, s33.lengthPerCell));
                    worstTurns = Math.min(worstTurns,
                            s.turnsPerCell / Math.max(1e-9, s33.turnsPerCell));
                    // The per-seed clauses of the contract, verbatim.
                    boolean seedOk = turnsGain >= 0.0 && pocketGain > 0 && contactGain > 0
                            && s.lengthPerCell > s33.lengthPerCell * 0.80
                            && s.turnsPerCell < s33.turnsPerCell * 6.0 + 0.5
                            && s.largestComponentShare > 0.25;
                    if (!seedOk) allSeedsOk = false;
                    if (s.turnsPerCell >= s33.turnsPerCell * 6.0 + 0.5) anyNoise = true;
                    if (s.largestComponentShare <= 0.25) anyConfetti = true;
                    per.append(String.format(Locale.ROOT, " 0x%s:t%+.4f/p%+d/c%+d",
                            Long.toHexString(seed), turnsGain, pocketGain, contactGain));
                }
                boolean contract = allSeedsOk && aggTurns > 0.02 && aggPocket >= 2 * SEEDS.length
                        && aggContact >= 2 * SEEDS.length && worstLen > 0.80 && !anyNoise
                        && !anyConfetti;
                if (contract) feasible++;
                System.out.println(String.format(Locale.ROOT,
                        "[ACT3-F] w=%.2f/%.2f/%.2f depth=%.2f aggTurns=%.4f aggPocket=%+d "
                                + "aggContact=%+d worstLen=%.3f allSeedsOk=%s%s",
                        w[0], w[1], w[2], depth, aggTurns, aggPocket, aggContact, worstLen,
                        allSeedsOk, contract ? "  <== SATISFIES THE CONTRACT" : ""));
                System.out.println("[ACT3-F]   per-seed" + per);
            }
        }
        System.out.println("[ACT3-F] RESULT configurations=" + (WEIGHTS.length * DEPTHS.length)
                + " satisfyingTheFullContract=" + feasible);
    }

    // ------------------------------------------------------------------ capture and render

    private static final class Captured {
        int[][] v33;
        int[][] winner;
        int[][] runnerUp;
        double[][] margin;
        double[][] weight;
        double[][] orient;
        int[][] xs;
        int[][] zs;
        long[] pairs;
    }

    private static Captured capture(long seed) {
        V3ColumnSampler sampler = V3PreviewChannels.samplerFor(seed,
                new PlanetPhysicalProfile(
                        0.45, null, 0.65, 0.6, null, 0.60, 0.60 * 0.5, 0.5, 0.55, 0.10, 0.30,
                        0.45, 0.2, 0.4, 0.3, 0.2, 0.35, 0.1, 0.2, 0.5, 0.5, null, null),
                ReliefArchetype.ROLLING);
        BiomeMaskField field = sampler.biomeField();
        BoundaryTransitionField boundary = field.boundaryField();
        WorldgenColumnSample col = new WorldgenColumnSample();
        Captured c = new Captured();
        c.v33 = new int[RES][RES];
        c.winner = new int[RES][RES];
        c.runnerUp = new int[RES][RES];
        c.margin = new double[RES][RES];
        c.weight = new double[RES][RES];
        c.orient = new double[RES][RES];
        c.xs = new int[RES][RES];
        c.zs = new int[RES][RES];
        c.pairs = new long[RES * RES];
        for (int iz = 0; iz < RES; iz++) {
            for (int ix = 0; ix < RES; ix++) {
                int x = ORIGIN + ix * STEP;
                int z = ORIGIN + iz * STEP;
                sampler.sampleColumn(x, z, col);
                double bestScore = col.bestScore;
                double secondScore = col.secondBestScore;
                double bw = col.boundaryWeight;
                int runnerIdx = col.runnerUp == null ? -1 : col.runnerUp.catalogueIndex();
                field.classify(col, false);
                int bestIdx = col.biome.catalogueIndex();
                c.v33[iz][ix] = bestIdx;
                c.xs[iz][ix] = x;
                c.zs[iz][ix] = z;
                if (bw > 0.0 && runnerIdx >= 0) {
                    c.winner[iz][ix] = bestIdx;
                    c.runnerUp[iz][ix] = runnerIdx;
                    c.margin[iz][ix] = bestScore - secondScore;
                    c.weight[iz][ix] = bw;
                    c.orient[iz][ix] = bestIdx < runnerIdx ? 1.0 : -1.0;
                    c.pairs[iz * RES + ix] = pairKey(boundary.seed(), bestIdx, runnerIdx);
                } else {
                    c.winner[iz][ix] = -1;
                }
            }
        }
        return c;
    }

    /**
     * The fidelity gate, run ONCE per seed against the production configuration and NOT against
     * whatever the sweep happens to contain.
     *
     * <p>This used to be {@code if (depth == 0.75) { ...compare... }} inside {@link #capture}, which
     * was DEAD CODE: the swept depths are 3/4/5/6, so the branch never fired and the javadoc's
     * "must agree bit for bit at the production pair" was a claim nothing checked. It became
     * visible in the full suite when the production constants moved (ACT-3 split the erosion and
     * dither stacks): the two harnesses that DID reach their control threw, this one stayed green
     * for the wrong reason. The comparison is therefore now unconditional and parameterised by the
     * production constants read from the field.
     */
    private static void validateAgainstProduction(long seed) {
        V3ColumnSampler sampler = V3PreviewChannels.samplerFor(seed,
                new PlanetPhysicalProfile(
                        0.45, null, 0.65, 0.6, null, 0.60, 0.60 * 0.5, 0.5, 0.55, 0.10, 0.30,
                        0.45, 0.2, 0.4, 0.3, 0.2, 0.35, 0.1, 0.2, 0.5, 0.5, null, null),
                ReliefArchetype.ROLLING);
        BiomeMaskField field = sampler.biomeField();
        BoundaryTransitionField boundary = field.boundaryField();
        WorldgenColumnSample col = new WorldgenColumnSample();
        int validated = 0;
        int mismatch = 0;
        for (int iz = 0; iz < RES; iz++) {
            for (int ix = 0; ix < RES; ix++) {
                int x = ORIGIN + ix * STEP;
                int z = ORIGIN + iz * STEP;
                sampler.sampleColumn(x, z, col);
                double bw = col.boundaryWeight;
                int runnerIdx = col.runnerUp == null ? -1 : col.runnerUp.catalogueIndex();
                field.classify(col, false);
                int bestIdx = col.biome.catalogueIndex();
                if (!(bw > 0.0) || runnerIdx < 0) continue;
                long pair = pairKey(boundary.seed(), bestIdx, runnerIdx);
                double detail = BoundaryTransitionField.E_BROAD
                        * octave(pair ^ 0x62L, 192.0, x, z,
                                BoundaryTransitionField.WARP_DEPTH_FRACTION)
                        + BoundaryTransitionField.E_MEDIUM
                        * octave(pair ^ 0x6DL, 64.0, x, z,
                                BoundaryTransitionField.WARP_DEPTH_FRACTION)
                        + BoundaryTransitionField.E_FINE
                        * octave(pair ^ 0x66L, 22.0, x, z,
                                BoundaryTransitionField.WARP_DEPTH_FRACTION);
                if (detail == boundary.edgeDetail(bestIdx, runnerIdx, x, z)) validated++;
                else mismatch++;
            }
        }
        if (mismatch != 0) {
            throw new AssertionError("harness drift at the production configuration: " + mismatch
                    + " of " + validated + " columns disagree with production edgeDetail on seed 0x"
                    + Long.toHexString(seed));
        }
        System.out.println(String.format(Locale.ROOT,
                "[ACT3-F] seed=0x%s harnessValidated=%d/%d against production "
                        + "(E_*=%s/%s/%s, depth=%s)",
                Long.toHexString(seed), validated, validated + mismatch,
                BoundaryTransitionField.E_BROAD, BoundaryTransitionField.E_MEDIUM,
                BoundaryTransitionField.E_FINE, BoundaryTransitionField.WARP_DEPTH_FRACTION));
    }

    private static int[][] render(Captured c, double[] w, double depth) {
        int[][] grid = new int[RES][RES];
        for (int iz = 0; iz < RES; iz++) {
            for (int ix = 0; ix < RES; ix++) {
                if (c.winner[iz][ix] < 0) {
                    grid[iz][ix] = c.v33[iz][ix];
                    continue;
                }
                long pair = c.pairs[iz * RES + ix];
                int x = c.xs[iz][ix];
                int z = c.zs[iz][ix];
                double detail = w[0] * octave(pair ^ 0x62L, 192.0, x, z, depth)
                        + w[1] * octave(pair ^ 0x6DL, 64.0, x, z, depth)
                        + w[2] * octave(pair ^ 0x66L, 22.0, x, z, depth);
                double bias = c.orient[iz][ix] * detail * c.weight[iz][ix]
                        * BoundaryTransitionField.GEOMETRY_MARGIN_FULL;
                grid[iz][ix] = c.margin[iz][ix] <= bias ? c.runnerUp[iz][ix] : c.winner[iz][ix];
            }
        }
        return grid;
    }

    // ------------------------------------------------------------------ the field, copied verbatim

    private static long pairKey(long planetSeed, int indexA, int indexB) {
        int lo = indexA < indexB ? indexA : indexB;
        int hi = indexA < indexB ? indexB : indexA;
        return planetSeed ^ (((long) lo * 0x9E3779B97F4A7C15L)
                ^ ((long) hi * 0xC2B2AE3D27D4EB4FL)
                ^ 0x626F756E64617279L);
    }

    private static double octave(long s, double wavelength, int x, int z, double depthFraction) {
        double warpWavelength = wavelength * 4.0;
        double warpBlocks = wavelength * depthFraction;
        double wx = x + warpBlocks * (value01(s ^ 0x77A1L, x, z, warpWavelength) - 0.5);
        double wz = z + warpBlocks * (value01(s ^ 0x77A2L, x, z, warpWavelength) - 0.5);
        return value01(s, wx, wz, wavelength) * 2.0 - 1.0;
    }

    private static double value01(long s, int x, int z, double wavelength) {
        return value01(s, (double) x, (double) z, wavelength);
    }

    private static double value01(long s, double wx, double wz, double wavelength) {
        double sx = wx / wavelength;
        double sz = wz / wavelength;
        int x0 = floor(sx);
        int z0 = floor(sz);
        double tx = smoothstep(sx - x0);
        double tz = smoothstep(sz - z0);
        double c00 = corner(s, x0, z0);
        double c10 = corner(s, x0 + 1, z0);
        double c01 = corner(s, x0, z0 + 1);
        double c11 = corner(s, x0 + 1, z0 + 1);
        double a = c00 + (c10 - c00) * tx;
        double b = c01 + (c11 - c01) * tx;
        return a + (b - a) * tz;
    }

    private static double corner(long s, int cx, int cz) {
        long h = s + (long) cx * 0x9E3779B97F4A7C15L + (long) cz * 0xC2B2AE3D27D4EB4FL;
        h ^= h >>> 33;
        h *= 0xFF51AFD7ED558CCDL;
        h ^= h >>> 29;
        h *= 0xC4CEB9FE1A85EC53L;
        h ^= h >>> 32;
        return (h >>> 11) * 0x1.0p-53;
    }

    private static int floor(double v) {
        int i = (int) v;
        return v < i ? i - 1 : i;
    }

    private static double smoothstep(double t) {
        return t * t * (3.0 - 2.0 * t);
    }

    // ------------------------------------------------------------------ the measurement (verbatim)

    private static final class Spectrum {
        double lengthPerCell;
        double turnsPerCell;
        double sharpTurnsPerCell;
        int contacts;
        int pockets;
        double largestComponentShare;

        static Spectrum of(int[][] grid) {
            int res = grid.length;
            Spectrum s = new Spectrum();
            int edges = 0;
            for (int z = 0; z < res; z++) {
                for (int x = 0; x < res; x++) {
                    if (x + 1 < res && grid[z][x] != grid[z][x + 1]) edges++;
                    if (z + 1 < res && grid[z][x] != grid[z + 1][x]) edges++;
                }
            }
            s.lengthPerCell = edges / (double) (res * res);

            double turns = 0.0;
            int sharp = 0;
            for (int z = 0; z < res; z++) {
                double prev = 0.0;
                boolean have = false;
                for (int x = 0; x < res; x++) {
                    boolean border = x + 1 < res && grid[z][x] != grid[z][x + 1];
                    if (!border) {
                        have = false;
                        continue;
                    }
                    double slope = 0.0;
                    if (z + 1 < res) {
                        boolean a = grid[z][x] != grid[z + 1][x];
                        boolean b = grid[z][x + 1] != grid[z + 1][x + 1];
                        slope = (a == b) ? 0.0 : (a ? 1.0 : -1.0);
                    }
                    if (have) {
                        double d = Math.abs(slope - prev) * (Math.PI / 4.0);
                        turns += d;
                        if (d > Math.PI / 4.0) sharp++;
                    }
                    prev = slope;
                    have = true;
                }
            }
            s.turnsPerCell = turns / (double) (res * res);
            s.sharpTurnsPerCell = sharp / (double) (res * res);

            int cells = res * res;
            int[] label = new int[cells];
            java.util.Map<Integer, Integer> histogram = new java.util.HashMap<>();
            for (int i = 0; i < cells; i++) {
                label[i] = grid[i / res][i % res];
                histogram.merge(label[i], 1, Integer::sum);
            }
            int dominant = label[0];
            int best = 0;
            for (java.util.Map.Entry<Integer, Integer> e : histogram.entrySet()) {
                if (e.getValue() > best) {
                    best = e.getValue();
                    dominant = e.getKey();
                }
            }
            int[] compId = new int[cells];
            java.util.Arrays.fill(compId, -1);
            int[] stack = new int[cells];
            int comps = 0;
            int inner = 0;
            int largest = 0;
            int nonDominant = 0;
            for (int i = 0; i < cells; i++) {
                if (label[i] != dominant) nonDominant++;
            }
            for (int i = 0; i < cells; i++) {
                if (label[i] == dominant || compId[i] >= 0) continue;
                int sp = 0;
                stack[sp++] = i;
                compId[i] = comps;
                boolean touchesEdge = false;
                int size = 0;
                while (sp > 0) {
                    int cur = stack[--sp];
                    size++;
                    int cx = cur % res;
                    int cy = cur / res;
                    if (cx == 0 || cy == 0 || cx == res - 1 || cy == res - 1) touchesEdge = true;
                    if (cx > 0 && label[cur - 1] != dominant && compId[cur - 1] < 0) {
                        compId[cur - 1] = comps;
                        stack[sp++] = cur - 1;
                    }
                    if (cx + 1 < res && label[cur + 1] != dominant && compId[cur + 1] < 0) {
                        compId[cur + 1] = comps;
                        stack[sp++] = cur + 1;
                    }
                    if (cy > 0 && label[cur - res] != dominant && compId[cur - res] < 0) {
                        compId[cur - res] = comps;
                        stack[sp++] = cur - res;
                    }
                    if (cy + 1 < res && label[cur + res] != dominant && compId[cur + res] < 0) {
                        compId[cur + res] = comps;
                        stack[sp++] = cur + res;
                    }
                }
                comps++;
                if (size > largest) largest = size;
                if (!touchesEdge && size >= 2) inner++;
            }
            s.contacts = comps;
            s.pockets = inner;
            s.largestComponentShare = nonDominant == 0 ? 1.0 : largest / (double) nonDominant;
            return s;
        }
    }
}
