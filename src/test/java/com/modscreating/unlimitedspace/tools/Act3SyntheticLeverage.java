package com.modscreating.unlimitedspace.tools;

import com.modscreating.unlimitedspace.core.worldgen.biome.BiomeCandidate;
import com.modscreating.unlimitedspace.core.worldgen.biome.BiomeMaskField;
import com.modscreating.unlimitedspace.core.worldgen.biome.WorldgenColumnSample;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * ACT-3 A2 — why the SYNTHETIC contact does not gain crossings while the real planets do.
 *
 * <p>{@code V4BoundaryTransitionTest.theSyntheticContactsAreIrregularButNotNoisy} drives the layer
 * through a TWO-candidate classifier on a hand-built linear climate ramp. Its amplitude is
 * {@code min(RELATIVE_PERTURBATION * bestScore, GEOMETRY_MARGIN_FULL)}, and on a real planet
 * {@code Act3BoundaryLeverage} measured {@code bestScore} at 0.68-1.30, so the clamp binds and the
 * amplitude is the gate. On the synthetic ramp the scores are far smaller, so the clamp does NOT
 * bind and {@code RELATIVE_PERTURBATION} is the only thing setting the displacement.
 *
 * <p>This class measures the synthetic ramp's score magnitude and margin slope directly, so the
 * constant can be chosen from that measurement rather than guessed.
 */
@Tag("audit")
public class Act3SyntheticLeverage {

    /** Multiples of the current {@code RELATIVE_PERTURBATION} tried on the synthetic ramp. */
    private static final double[] SCALES = {1.0, 2.0, 3.0, 4.0, 6.0, 8.0};

    @Test
    void theSyntheticRampLeverageIsMeasured() {
        record Scenario(String name, String a, String b) {}
        List<Scenario> scenarios = List.of(
                new Scenario("A DESERT | ROCKY", "arid_rock", "rocky_highland"),
                new Scenario("B DESERT | EARTHLIKE", "dune_sea", "temperate_lowlands"),
                new Scenario("C ICE | ROCKY", "ice_sheet", "rocky_highland"),
                new Scenario("D VOLCANIC | EARTHLIKE", "volcanic_plateau", "temperate_lowlands"));

        int w = 78;
        int h = 34;
        int block = 4;
        for (Scenario sc : scenarios) {
            List<BiomeCandidate> pair = new ArrayList<>(BiomeMaskField.defaultCandidates().stream()
                    .filter(c -> c.id().equals(sc.a()) || c.id().equals(sc.b()))
                    .toList());
            BiomeMaskField field = new BiomeMaskField(null, null, pair, 0xC100L);
            com.modscreating.unlimitedspace.core.worldgen.biome.BoundaryTransitionField boundary =
                    field.boundaryField();
            WorldgenColumnSample col = new WorldgenColumnSample();
            double sumBest = 0.0;
            double minBest = Double.MAX_VALUE;
            double maxBest = 0.0;
            double sumMargin = 0.0;
            double maxMargin = 0.0;
            double sumAmp = 0.0;
            int n = 0;
            int gated = 0;
            for (int j = 0; j < h; j++) {
                for (int i = 0; i < w; i++) {
                    col.reset(i * block, j * block);
                    col.temperature01 = 0.20 + 0.55 * (i / (double) (w - 1));
                    col.humidity01 = 0.45 - 0.25 * (i / (double) (w - 1));
                    col.precipitation01 = 0.5;
                    col.wetness01 = 0.45;
                    col.elevation01 = 0.35 + 0.10 * (j / (double) (h - 1));
                    col.slope = 0.05;
                    col.organicPotential = 0.4;
                    col.rockShare = 0.3;
                    col.sedimentShare = 0.3;
                    field.classify(col, true);
                    n++;
                    sumBest += col.bestScore;
                    minBest = Math.min(minBest, col.bestScore);
                    maxBest = Math.max(maxBest, col.bestScore);
                    sumMargin += col.boundaryMargin;
                    maxMargin = Math.max(maxMargin, col.boundaryMargin);
                    double amp = Math.min(0.30 * Math.max(col.bestScore, 1e-9),
                            com.modscreating.unlimitedspace.core.worldgen.biome.BoundaryTransitionField
                                    .GEOMETRY_MARGIN_FULL);
                    sumAmp += amp;
                    if (col.boundaryWeight > 0.0) gated++;
                }
            }
            System.out.println(String.format(Locale.ROOT,
                    "[ACT3-S] %s n=%d gated=%d(%.0f%%) bestScore mean=%.4f min=%.4f max=%.4f "
                            + "margin mean=%.5f max=%.5f amplitude mean=%.5f",
                    sc.name(), n, gated, 100.0 * gated / n, sumBest / n, minBest, maxBest,
                    sumMargin / n, maxMargin, sumAmp / n));

            // The V3.3 map and everything the flip needs, captured once.
            //
            // The pair key is built from the candidate's POSITION IN THIS FIELD'S LIST, not from
            // its catalogue index: BoundaryTransitionField.bias() is handed indexOf(best) and
            // indexOf(second), and on a two-candidate list those are 0 and 1. Using the catalogue
            // index here silently reads a different contact's noise.
            char[][] v33 = new char[h][w];
            int[][] winner = new int[h][w];
            int[][] runnerUp = new int[h][w];
            double[][] margin = new double[h][w];
            double[][] weight = new double[h][w];
            double[][] detail = new double[h][w];
            double[][] orient = new double[h][w];
            for (int j = 0; j < h; j++) {
                for (int i = 0; i < w; i++) {
                    col.reset(i * block, j * block);
                    col.temperature01 = 0.20 + 0.55 * (i / (double) (w - 1));
                    col.humidity01 = 0.45 - 0.25 * (i / (double) (w - 1));
                    col.precipitation01 = 0.5;
                    col.wetness01 = 0.45;
                    col.elevation01 = 0.35 + 0.10 * (j / (double) (h - 1));
                    col.slope = 0.05;
                    col.organicPotential = 0.4;
                    col.rockShare = 0.3;
                    col.sedimentShare = 0.3;
                    field.classify(col, false);
                    v33[j][i] = col.biome.id().equals(sc.a()) ? 'A' : 'B';
                    int ia = col.biome.id().equals(pair.get(0).id()) ? 0 : 1;
                    winner[j][i] = ia;
                    runnerUp[j][i] = 1 - ia;
                    margin[j][i] = col.bestScore - col.secondBestScore;
                    weight[j][i] = col.boundaryWeight;
                    orient[j][i] = ia < (1 - ia) ? 1.0 : -1.0;
                    detail[j][i] = boundary.edgeDetail(ia, 1 - ia, i * block, j * block);
                }
            }
            int base = crossings(v33);
            // THE decisive quantity: the margin gradient along x at the contact, in score units per
            // BLOCK. A margin-gated displacement moves the contour by bias / |grad(margin)| blocks,
            // and the bias is capped at GEOMETRY_MARGIN_FULL, so the largest displacement the layer
            // can EVER make on this ramp is GEOMETRY_MARGIN_FULL / grad blocks. If that is below one
            // sample step the measurement cannot see its own result, whatever the weights are.
            double gradSum = 0.0;
            int gradN = 0;
            for (int j = 0; j < h; j++) {
                for (int i = 1; i < w; i++) {
                    if (weight[j][i] > 0.0 && weight[j][i - 1] > 0.0) {
                        gradSum += Math.abs(margin[j][i] - margin[j][i - 1]) / block;
                        gradN++;
                    }
                }
            }
            System.out.println(String.format(Locale.ROOT,
                    "[ACT3-S]   %s meanMarginGradient=%.6f/block => maxPossibleDisplacement=%.1f "
                            + "blocks (sample step=%d blocks)",
                    sc.name(), gradSum / Math.max(1, gradN),
                    com.modscreating.unlimitedspace.core.worldgen.biome.BoundaryTransitionField
                            .GEOMETRY_MARGIN_FULL / Math.max(1e-9, gradSum / Math.max(1, gradN)),
                    block));
            for (double scale : SCALES) {
                char[][] grid = new char[h][w];
                int changed = 0;
                for (int j = 0; j < h; j++) {
                    for (int i = 0; i < w; i++) {
                        if (weight[j][i] <= 0.0 || runnerUp[j][i] < 0) {
                            grid[j][i] = v33[j][i];
                            continue;
                        }
                        // The production amplitude, verbatim: min(RELATIVE_PERTURBATION*bestScore,
                        // GEOMETRY_MARGIN_FULL). bestScore is re-read per column.
                        col.reset(i * block, j * block);
                        col.temperature01 = 0.20 + 0.55 * (i / (double) (w - 1));
                        col.humidity01 = 0.45 - 0.25 * (i / (double) (w - 1));
                        col.precipitation01 = 0.5;
                        col.wetness01 = 0.45;
                        col.elevation01 = 0.35 + 0.10 * (j / (double) (h - 1));
                        col.slope = 0.05;
                        col.organicPotential = 0.4;
                        col.rockShare = 0.3;
                        col.sedimentShare = 0.3;
                        field.classify(col, false);
                        double amp = Math.min(0.30 * scale * Math.max(col.bestScore, 1e-9),
                                com.modscreating.unlimitedspace.core.worldgen.biome
                                        .BoundaryTransitionField.GEOMETRY_MARGIN_FULL);
                        double bias = orient[j][i] * detail[j][i] * weight[j][i] * amp;
                        char flipped = v33[j][i] == 'A' ? 'B' : 'A';
                        grid[j][i] = margin[j][i] <= bias ? flipped : v33[j][i];
                        if (grid[j][i] != v33[j][i]) changed++;
                    }
                }
                System.out.println(String.format(Locale.ROOT,
                        "[ACT3-S]   %s relPerturbation=%.2f crossings=%d (V3.3=%d, need>%d) "
                                + "largestBodyShare=%.3f changed=%d",
                        sc.name(), 0.30 * scale, crossings(grid), base, (int) (base * 1.15),
                        largestBodyShare(grid), changed));
                if (scale == SCALES[SCALES.length - 1]) {
                    for (int j = 0; j < h; j += 2) {
                        System.out.println("[ACT3-S]     " + new String(v33[j]) + "   |   "
                                + new String(grid[j]));
                    }
                }
            }
        }
    }

    private static int crossings(char[][] g) {
        int h = g.length;
        int w = g[0].length;
        int c = 0;
        for (int j = 0; j < h; j++) {
            for (int i = 1; i < w; i++) {
                if (g[j][i] != g[j][i - 1]) c++;
            }
        }
        return c;
    }

    private static double largestBodyShare(char[][] g) {
        int h = g.length;
        int w = g[0].length;
        int cells = h * w;
        char[] label = new char[cells];
        java.util.Map<Character, Integer> hist = new java.util.HashMap<>();
        for (int i = 0; i < cells; i++) {
            label[i] = g[i / w][i % w];
            hist.merge(label[i], 1, Integer::sum);
        }
        char dominant = label[0];
        int best = 0;
        for (java.util.Map.Entry<Character, Integer> e : hist.entrySet()) {
            if (e.getValue() > best) {
                best = e.getValue();
                dominant = e.getKey();
            }
        }
        int[] compId = new int[cells];
        java.util.Arrays.fill(compId, -1);
        int[] stack = new int[cells];
        int largest = 0;
        int nonDominant = 0;
        for (int i = 0; i < cells; i++) {
            if (label[i] != dominant) nonDominant++;
        }
        for (int i = 0; i < cells; i++) {
            if (label[i] == dominant || compId[i] >= 0) continue;
            int sp = 0;
            stack[sp++] = i;
            compId[i] = 1;
            int size = 0;
            while (sp > 0) {
                int cur = stack[--sp];
                size++;
                int cx = cur % w;
                int cy = cur / w;
                if (cx > 0 && label[cur - 1] != dominant && compId[cur - 1] < 0) {
                    compId[cur - 1] = 1;
                    stack[sp++] = cur - 1;
                }
                if (cx + 1 < w && label[cur + 1] != dominant && compId[cur + 1] < 0) {
                    compId[cur + 1] = 1;
                    stack[sp++] = cur + 1;
                }
                if (cy > 0 && label[cur - w] != dominant && compId[cur - w] < 0) {
                    compId[cur - w] = 1;
                    stack[sp++] = cur - w;
                }
                if (cy + 1 < h && label[cur + w] != dominant && compId[cur + w] < 0) {
                    compId[cur + w] = 1;
                    stack[sp++] = cur + w;
                }
            }
            largest = Math.max(largest, size);
        }
        return nonDominant == 0 ? 1.0 : largest / (double) nonDominant;
    }
}
