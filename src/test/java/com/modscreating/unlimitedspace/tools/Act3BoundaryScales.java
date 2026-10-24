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
 * ACT-3 A2 — the octave-weight sweep, on a harness that is PROVEN equal to production.
 *
 * <h2>What the amplitude sweep already ruled out</h2>
 * {@link Act3BoundarySweep} swept the bias amplitude from 1 to 12 gate widths. It reproduced
 * production exactly at the current value and then showed that raising the amplitude buys nothing:
 * the boundary converges on the level set of the detail field itself, so more amplitude just
 * overwrites more of the interior ({@code changed} 11.5% -> 34.4% on seed 0xc100) while the
 * turning gain stays flat and the contact count FALLS. The amplitude is therefore not the lever.
 *
 * <h2>What is left</h2>
 * The character of the displaced contour is the character of {@code rawDetail}'s own level set.
 * {@code rawDetail = E_BROAD*broad(192) + E_MEDIUM*medium(64) + E_FINE*fine(22)} with weights
 * 0.10/0.30/0.60 — the FINE octave now carries the energy, so the level set detaches tongues instead
 * of being dominated by a 192-block smooth curve. This class sweeps the weight distribution and
 * reports the erosion contract for each, so the constant is chosen from a measurement with its
 * negative results recorded.
 *
 * <h2>Why the harness is not a drift risk</h2>
 * The octave stack is re-implemented here ONLY so the weights can vary, and it is validated
 * against the production field on every column of every seed before any sweep number is printed:
 * at the production weights the harness must agree with
 * {@link BoundaryTransitionField#edgeDetail} bit for bit. If it does not, the test fails and no
 * sweep result is emitted. The pair key, the warp wavelength and the hash are copied verbatim from
 * {@code BoundaryTransitionField}; the warp DEPTH and the octave WEIGHTS are read from it, because
 * those are exactly the constants this class exists to vary and they must not be able to drift.
 */
@Tag("audit")
public class Act3BoundaryScales {

    private static final long[] SEEDS = {0xC100L, 0xC101L, 0xC102L, 0xC103L};
    private static final int RES = 96;
    private static final int STEP = 8;
    private static final int ORIGIN = -(RES / 2) * STEP;

    /**
     * broad / medium / fine weight triples tried, all summing to 1.
     *
     * <p>The first row is the PRODUCTION triple, read from the field rather than copied, so the
     * validated control row is always whatever production currently is. The second row is the
     * previous production triple ({@code W_*}), kept so the negative result that justified the
     * inversion stays in the record: it is the row whose turning gain never detached a tongue.
     */
    private static final double[][] WEIGHTS = {
            {BoundaryTransitionField.E_BROAD, BoundaryTransitionField.E_MEDIUM,
                    BoundaryTransitionField.E_FINE},   // production
            {0.50, 0.32, 0.18},   // the previous production triple (W_*), kept as the negative result
            {0.34, 0.40, 0.26},
            {0.25, 0.42, 0.33},
            {0.20, 0.40, 0.40},
            {0.15, 0.35, 0.50},
    };

    @Test
    void theOctaveWeightsAreSweptAgainstTheErosionContract() {
        for (long seed : SEEDS) {
            V3ColumnSampler sampler = V3PreviewChannels.samplerFor(seed,
                    new PlanetPhysicalProfile(
                            0.45, null, 0.65, 0.6, null, 0.60, 0.60 * 0.5, 0.5, 0.55, 0.10, 0.30,
                            0.45, 0.2, 0.4, 0.3, 0.2, 0.35, 0.1, 0.2, 0.5, 0.5, null, null),
                    ReliefArchetype.ROLLING);
            BiomeMaskField field = sampler.biomeField();
            BoundaryTransitionField boundary = field.boundaryField();
            WorldgenColumnSample col = new WorldgenColumnSample();

            int[][] v33 = new int[RES][RES];
            int[][] winner = new int[RES][RES];
            int[][] runnerUp = new int[RES][RES];
            double[][] margin = new double[RES][RES];
            double[][] weight = new double[RES][RES];
            double[][] orient = new double[RES][RES];
            // Per column, the THREE octaves of the production pair, captured once. Re-weighting
            // them is then a pure linear combination and cannot drift from the field.
            double[][] oBroad = new double[RES][RES];
            double[][] oMedium = new double[RES][RES];
            double[][] oFine = new double[RES][RES];
            long planetSeed = boundary.seed();
            int validated = 0;
            int mismatch = 0;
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
                    v33[iz][ix] = bestIdx;
                    if (bw > 0.0 && runnerIdx >= 0) {
                        winner[iz][ix] = bestIdx;
                        runnerUp[iz][ix] = runnerIdx;
                        margin[iz][ix] = bestScore - secondScore;
                        weight[iz][ix] = bw;
                        orient[iz][ix] = bestIdx < runnerIdx ? 1.0 : -1.0;
                        long pair = pairKey(planetSeed, bestIdx, runnerIdx);
                        oBroad[iz][ix] = octave(pair ^ 0x62L, 192.0, x, z);
                        oMedium[iz][ix] = octave(pair ^ 0x6DL, 64.0, x, z);
                        oFine[iz][ix] = octave(pair ^ 0x66L, 22.0, x, z);
                        // PROOF the re-implementation equals production: the production weights
                        // must reproduce edgeDetail exactly.
                        double mine = BoundaryTransitionField.E_BROAD * oBroad[iz][ix]
                                + BoundaryTransitionField.E_MEDIUM * oMedium[iz][ix]
                                + BoundaryTransitionField.E_FINE * oFine[iz][ix];
                        if (mine == boundary.edgeDetail(bestIdx, runnerIdx, x, z)) validated++;
                        else mismatch++;
                    } else {
                        winner[iz][ix] = -1;
                    }
                }
            }
            if (mismatch != 0) {
                throw new AssertionError("harness drift: " + mismatch + " of " + validated
                        + " columns disagree with production edgeDetail on seed 0x"
                        + Long.toHexString(seed));
            }
            Spectrum s33 = Spectrum.of(v33);
            System.out.println(String.format(Locale.ROOT,
                    "[ACT3-X] seed=0x%s harnessValidated=%d/%d V3.3 len=%.3f turns=%.4f "
                            + "contacts=%d pockets=%d big=%.3f",
                    Long.toHexString(seed), validated, validated + mismatch, s33.lengthPerCell,
                    s33.turnsPerCell, s33.contacts, s33.pockets, s33.largestComponentShare));

            for (double[] w : WEIGHTS) {
                int[][] grid = new int[RES][RES];
                int changed = 0;
                for (int iz = 0; iz < RES; iz++) {
                    for (int ix = 0; ix < RES; ix++) {
                        if (winner[iz][ix] < 0) {
                            grid[iz][ix] = v33[iz][ix];
                            continue;
                        }
                        double detail = w[0] * oBroad[iz][ix] + w[1] * oMedium[iz][ix]
                                + w[2] * oFine[iz][ix];
                        // The amplitude is the gate. Act3BoundaryLeverage measured
                        // min(0.30*bestScore, GEOMETRY_MARGIN_FULL) == GEOMETRY_MARGIN_FULL on
                        // 100% of the gated columns of all four audit seeds (bestScore 0.68-1.30
                        // against a gate of 0.15), so the RELATIVE_PERTURBATION term is inert and
                        // the clamp is what production actually applies.
                        double bias = orient[iz][ix] * detail * weight[iz][ix]
                                * BoundaryTransitionField.GEOMETRY_MARGIN_FULL;
                        int effective = margin[iz][ix] <= bias ? runnerUp[iz][ix] : winner[iz][ix];
                        grid[iz][ix] = effective;
                        if (effective != v33[iz][ix]) changed++;
                    }
                }
                Spectrum s = Spectrum.of(grid);
                System.out.println(String.format(Locale.ROOT,
                        "[ACT3-X]   w=%.2f/%.2f/%.2f len=%.3f turns=%.4f contacts=%d pockets=%d "
                                + "big=%.3f turnsGain=%+.4f pocketGain=%+d contactGain=%+d "
                                + "changed=%.2f%%",
                        w[0], w[1], w[2], s.lengthPerCell, s.turnsPerCell, s.contacts, s.pockets,
                        s.largestComponentShare, s.turnsPerCell - s33.turnsPerCell,
                        s.pockets - s33.pockets, s.contacts - s33.contacts,
                        100.0 * changed / (RES * (double) RES)));
            }
        }
    }

    // ------------------------------------------------------------------ the field, copied verbatim

    private static long pairKey(long planetSeed, int indexA, int indexB) {
        int lo = indexA < indexB ? indexA : indexB;
        int hi = indexA < indexB ? indexB : indexA;
        return planetSeed ^ (((long) lo * 0x9E3779B97F4A7C15L)
                ^ ((long) hi * 0xC2B2AE3D27D4EB4FL)
                ^ 0x626F756E64617279L);
    }

    private static double octave(long s, double wavelength, int x, int z) {
        double warpWavelength = wavelength * 4.0;
        // The EROSION stack's depth, read from production. It is NOT the dither stack's
        // (DITHER_WARP_DEPTH_FRACTION = 0.75): the two were split in ACT-3 after sharing one
        // constant was measured to be what put the visible mottle back.
        double warpBlocks = wavelength * BoundaryTransitionField.WARP_DEPTH_FRACTION;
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
