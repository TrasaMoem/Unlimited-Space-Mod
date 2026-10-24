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
 * ACT-3 A2 — the amplitude sweep that chooses {@link BoundaryTransitionField}'s bias ceiling
 * FROM DATA instead of from taste.
 *
 * <h2>Why a sweep is legitimate here and "tune until green" is not</h2>
 * The layer's own javadoc states the design: {@code PERTURBATION_BAND_WIDTHS = 1.0}, "a tongue that
 * crosses the whole band and detaches into a pocket is the defining feature of an eroded contact".
 * The code does not implement that: it clamps the amplitude at
 * {@code GEOMETRY_MARGIN_FULL} and then multiplies by the decaying {@code boundaryWeight}, which
 * {@link Act3BoundaryLeverage} measured at a mean flip fraction of 0.154-0.224 of the gate — the
 * contour is displaced by a FIFTH of a band, so no tongue can ever detach and the erosion guards
 * cannot be met. The sweep below measures what amplitude actually delivers the documented
 * behaviour, and the negative results are recorded so the constant is a measurement, not a fit.
 *
 * <h2>Why this harness is EXACT and not a copy of the noise</h2>
 * It re-implements none of the field. For every column it reads the production sample
 * ({@code bestScore}, {@code secondBestScore}, {@code boundaryWeight}, winner and runner-up
 * catalogue indices, {@code x}, {@code z}), calls the production
 * {@link BoundaryTransitionField#edgeDetail} for the very value {@code bias()} multiplies, and
 * re-applies the layer's own flip condition with a candidate amplitude. The V3.3 map comes from
 * {@code classify(col, false)} on the same sample — the same isolation trick
 * {@code V4BoundaryTransitionTest} uses. At the amplitude production currently applies the harness
 * reproduces the published V4 numbers bit for bit, which is what makes the sweep meaningful.
 */
@Tag("audit")
public class Act3BoundarySweep {

    private static final long[] SEEDS = {0xC100L, 0xC101L, 0xC102L, 0xC103L};
    private static final int RES = 96;
    private static final int STEP = 8;
    private static final int ORIGIN = -(RES / 2) * STEP;

    /** Multiples of {@link BoundaryTransitionField#GEOMETRY_MARGIN_FULL} tried as the amplitude. */
    private static final double[] MULTIPLES = {1.0, 1.5, 2.0, 3.0, 4.0, 6.0, 8.0, 12.0};

    @Test
    void theAmplitudeIsSweptAgainstTheErosionContract() {
        // One pass over the grid per seed, recording everything the flip needs. The V3.3 map and
        // every per-column quantity are amplitude-independent, so they are captured ONCE.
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
            // Per column: the winner, the runner-up, the margin, the gate weight, the raw detail
            // and its orientation. All independent of the amplitude.
            int[][] winner = new int[RES][RES];
            int[][] runnerUp = new int[RES][RES];
            double[][] margin = new double[RES][RES];
            double[][] weight = new double[RES][RES];
            double[][] detail = new double[RES][RES];
            double[][] orient = new double[RES][RES];
            int gated = 0;
            for (int iz = 0; iz < RES; iz++) {
                for (int ix = 0; ix < RES; ix++) {
                    sampler.sampleColumn(ORIGIN + ix * STEP, ORIGIN + iz * STEP, col);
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
                        detail[iz][ix] = boundary.edgeDetail(bestIdx, runnerIdx,
                                ORIGIN + ix * STEP, ORIGIN + iz * STEP);
                        orient[iz][ix] = bestIdx < runnerIdx ? 1.0 : -1.0;
                        gated++;
                    } else {
                        winner[iz][ix] = -1;
                    }
                }
            }
            Spectrum s33 = Spectrum.of(v33);
            System.out.println(String.format(Locale.ROOT,
                    "[ACT3-W] seed=0x%s V3.3 len=%.3f turns=%.4f contacts=%d pockets=%d big=%.3f"
                            + " gatedColumns=%d/%d",
                    Long.toHexString(seed), s33.lengthPerCell, s33.turnsPerCell, s33.contacts,
                    s33.pockets, s33.largestComponentShare, gated, RES * RES));

            for (double multiple : MULTIPLES) {
                double amp = multiple * BoundaryTransitionField.GEOMETRY_MARGIN_FULL;
                int[][] grid = new int[RES][RES];
                int changed = 0;
                for (int iz = 0; iz < RES; iz++) {
                    for (int ix = 0; ix < RES; ix++) {
                        if (winner[iz][ix] < 0) {
                            grid[iz][ix] = v33[iz][ix];
                            continue;
                        }
                        double bias = orient[iz][ix] * detail[iz][ix] * weight[iz][ix] * amp;
                        int effective = margin[iz][ix] <= bias ? runnerUp[iz][ix] : winner[iz][ix];
                        grid[iz][ix] = effective;
                        if (effective != v33[iz][ix]) changed++;
                    }
                }
                Spectrum s = Spectrum.of(grid);
                System.out.println(String.format(Locale.ROOT,
                        "[ACT3-W]   amp=%.3f (%.1f gates) len=%.3f turns=%.4f contacts=%d "
                                + "pockets=%d big=%.3f turnsGain=%+.4f pocketGain=%+d "
                                + "contactGain=%+d changed=%.2f%%",
                        amp, multiple, s.lengthPerCell, s.turnsPerCell, s.contacts, s.pockets,
                        s.largestComponentShare, s.turnsPerCell - s33.turnsPerCell,
                        s.pockets - s33.pockets, s.contacts - s33.contacts,
                        100.0 * changed / (RES * (double) RES)));
            }
        }
    }

    // ------------------------------------------------------------------ the measurement (verbatim
    // from V4BoundaryTransitionTest.Spectrum, so the numbers are directly comparable)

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
