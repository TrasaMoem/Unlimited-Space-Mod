package com.modscreating.unlimitedspace.tools;

import com.modscreating.unlimitedspace.core.worldgen.biome.BiomeMaskField;
import com.modscreating.unlimitedspace.core.worldgen.biome.V3ColumnSampler;
import com.modscreating.unlimitedspace.core.worldgen.biome.WorldgenColumnSample;
import com.modscreating.unlimitedspace.core.worldgen.profile.PlanetPhysicalProfile;
import com.modscreating.unlimitedspace.core.worldgen.relief.ReliefArchetype;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.Locale;

/**
 * ACT-3 A2 diagnostic — the V3.3-vs-V3.4 boundary erosion spectrum, printed for EVERY audit seed
 * without asserting, so the aggregate guard numbers exist as data even when a per-seed assertion
 * fails first and the aggregate line is never reached.
 *
 * <p>The reason this exists: {@code V4BoundaryTransitionTest.theBoundaryIrregularitySpectrumIsMeasuredAgainstV33}
 * asserts per-seed BEFORE it prints the aggregate, so a single seed failing hides the population
 * figure. This class runs the identical loop and the identical {@link Spectrum} measurement and
 * prints all four seeds plus the aggregate.
 *
 * <p>The measurement is a VERBATIM copy of the V4 harness (same grid, same step, same origin, same
 * profile, same {@code classify(col,false)} isolation trick, same component labelling). The copy is
 * proven faithful by reproducing the published V4 line for seed 0xc100.
 */
@Tag("audit")
public class Act3BoundaryErosion {

    private static final long[] SEEDS = {0xC100L, 0xC101L, 0xC102L, 0xC103L};
    private static final int RES = 96;
    private static final int STEP = 8;
    private static final int ORIGIN = -(RES / 2) * STEP;

    @Test
    void theErosionSpectrumIsPrintedForEverySeed() {
        double aggregateTurnsGain = 0.0;
        double aggregatePocketGain = 0.0;
        double aggregateContactGain = 0.0;
        double worstLengthRatio = Double.MAX_VALUE;
        double worstTurnsRatio = Double.MAX_VALUE;
        int worstSeed = 0;
        for (long seed : SEEDS) {
            V3ColumnSampler sampler = V3PreviewChannels.samplerFor(seed,
                    new PlanetPhysicalProfile(
                            0.45, null, 0.65, 0.6, null, 0.60, 0.60 * 0.5, 0.5, 0.55, 0.10, 0.30,
                            0.45, 0.2, 0.4, 0.3, 0.2, 0.35, 0.1, 0.2, 0.5, 0.5, null, null),
                    ReliefArchetype.ROLLING);
            BiomeMaskField field = sampler.biomeField();
            WorldgenColumnSample col = new WorldgenColumnSample();

            int[][] v34 = new int[RES][RES];
            int[][] v33 = new int[RES][RES];
            int geometryGateColumns = 0;
            for (int iz = 0; iz < RES; iz++) {
                for (int ix = 0; ix < RES; ix++) {
                    sampler.sampleColumn(ORIGIN + ix * STEP, ORIGIN + iz * STEP, col);
                    v34[iz][ix] = col.biome.catalogueIndex();
                    if (col.boundaryWeight > 0.0) geometryGateColumns++;
                    field.classify(col, false);
                    v33[iz][ix] = col.biome.catalogueIndex();
                }
            }
            Spectrum s33 = Spectrum.of(v33);
            Spectrum s34 = Spectrum.of(v34);
            int changed = 0;
            for (int iz = 0; iz < RES; iz++) {
                for (int ix = 0; ix < RES; ix++) {
                    if (v33[iz][ix] != v34[iz][ix]) changed++;
                }
            }
            double turnsGain = s34.turnsPerCell - s33.turnsPerCell;
            aggregateTurnsGain += turnsGain;
            aggregatePocketGain += s34.pockets - s33.pockets;
            aggregateContactGain += s34.contacts - s33.contacts;
            worstLengthRatio = Math.min(worstLengthRatio,
                    s34.lengthPerCell / Math.max(1e-9, s33.lengthPerCell));
            worstTurnsRatio = Math.min(worstTurnsRatio,
                    s34.turnsPerCell / Math.max(1e-9, s33.turnsPerCell));
            if (s34.pockets - s33.pockets <= 0) worstSeed++;
            System.out.println(String.format(Locale.ROOT,
                    "[ACT3-E] seed=0x%s  V3.3 len=%.3f turns=%.4f contacts=%d pockets=%d big=%.3f"
                            + "  ||  V3.4 len=%.3f turns=%.4f contacts=%d pockets=%d big=%.3f"
                            + "  ||  turnsGain=%+.4f pocketGain=%+d contactGain=%+d changed=%.2f%%"
                            + " geomGate=%.1f%%",
                    Long.toHexString(seed),
                    s33.lengthPerCell, s33.turnsPerCell, s33.contacts, s33.pockets,
                    s33.largestComponentShare,
                    s34.lengthPerCell, s34.turnsPerCell, s34.contacts, s34.pockets,
                    s34.largestComponentShare,
                    turnsGain, s34.pockets - s33.pockets, s34.contacts - s33.contacts,
                    100.0 * changed / (RES * (double) RES),
                    100.0 * geometryGateColumns / (RES * (double) RES)));
        }
        System.out.println(String.format(Locale.ROOT,
                "[ACT3-E] AGGREGATE turnsGain=%.4f (guard > 0.02) pocketGain=%d (guard >= 8) "
                        + "contactGain=%d (guard >= 8) worstLengthRatio=%.3f worstTurnsRatio=%.3f "
                        + "seedsWithNoNewPocket=%d/4",
                aggregateTurnsGain, (int) aggregatePocketGain, (int) aggregateContactGain,
                worstLengthRatio, worstTurnsRatio, worstSeed));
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
