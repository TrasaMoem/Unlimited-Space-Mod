package com.modscreating.unlimitedspace.tools;

import com.modscreating.unlimitedspace.core.worldgen.biome.BiomeCandidate;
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
 * ACT-3 A2 diagnostic — WHERE the V3.4 erosion actually goes, measured per column.
 *
 * <p>The V3.4 layer displaces a contour by {@code bias / |grad(margin)|} blocks. The erosion
 * guards measure the RESULT (turning per cell, pockets, contacts); this class measures the
 * CAUSE, so the constants can be chosen from data instead of from a sweep:
 * <ul>
 *   <li>the winning score magnitude, which sets the {@code RELATIVE_PERTURBATION} amplitude;</li>
 *   <li>the margin distribution inside the geometry gate, i.e. the band;</li>
 *   <li>the bias actually applied, in margin units and as a fraction of the gate;</li>
 *   <li>the block displacement the flip condition implies.</li>
 * </ul>
 *
 * <p>The displacement fraction is solved from the layer's own flip condition
 * {@code margin <= rawDetail * boundaryWeight * amplitude} by bisection, which is exact for this
 * purpose and does not need a second implementation of the noise.
 */
@Tag("audit")
public class Act3BoundaryLeverage {

    private static final long[] SEEDS = {0xC100L, 0xC101L, 0xC102L, 0xC103L};
    private static final int RES = 96;
    private static final int STEP = 8;
    private static final int ORIGIN = -(RES / 2) * STEP;

    @Test
    void theLeverageIsMeasuredPerColumn() {
        for (long seed : SEEDS) {
            V3ColumnSampler sampler = V3PreviewChannels.samplerFor(seed,
                    new PlanetPhysicalProfile(
                            0.45, null, 0.65, 0.6, null, 0.60, 0.60 * 0.5, 0.5, 0.55, 0.10, 0.30,
                            0.45, 0.2, 0.4, 0.3, 0.2, 0.35, 0.1, 0.2, 0.5, 0.5, null, null),
                    ReliefArchetype.ROLLING);
            BiomeMaskField field = sampler.biomeField();
            BoundaryTransitionField boundary = field.boundaryField();
            WorldgenColumnSample col = new WorldgenColumnSample();

            // Running statistics over the columns that are actually inside the geometry gate.
            int n = 0;
            int clamped = 0;
            double sumBest = 0.0;
            double sumMargin = 0.0;
            double sumBias = 0.0;
            double sumAbsBias = 0.0;
            double maxBias = 0.0;
            double sumWeight = 0.0;
            double sumFrac = 0.0;
            double maxFrac = 0.0;
            // The margin GRADIENT, estimated from the layer's own band: the gate is open while
            // margin < GEOMETRY_MARGIN_FULL, so the band width in blocks is not directly readable
            // here; instead the flip fraction is reported as a fraction of the gate, which is the
            // scale-free quantity the bias is expressed in.
            int flips = 0;
            for (int iz = 0; iz < RES; iz++) {
                for (int ix = 0; ix < RES; ix++) {
                    sampler.sampleColumn(ORIGIN + ix * STEP, ORIGIN + iz * STEP, col);
                    if (!(col.boundaryWeight > 0.0) || col.runnerUp == null) continue;
                    int ia = col.biome.catalogueIndex();
                    int ib = col.runnerUp.catalogueIndex();
                    // The amplitude exactly as production computes it.
                    double amp = BoundaryLeverageProbe.amplitude(col, boundary);
                    double bias = boundary.bias(ia, ib, col.x, col.z, col.boundaryWeight,
                            col.bestScore);
                    n++;
                    sumBest += col.bestScore;
                    sumMargin += col.boundaryMargin;
                    sumWeight += col.boundaryWeight;
                    sumBias += bias;
                    sumAbsBias += Math.abs(bias);
                    maxBias = Math.max(maxBias, Math.abs(bias));
                    if (amp >= BoundaryTransitionField.GEOMETRY_MARGIN_FULL - 1e-12) clamped++;
                    // The fraction of the gate the contour is displaced by, from the flip
                    // condition margin <= bias(margin), solved by bisection on the margin.
                    double frac = BoundaryLeverageProbe.flipFraction(boundary, ia, ib, col);
                    sumFrac += frac;
                    maxFrac = Math.max(maxFrac, frac);
                    if (frac > 1e-6) flips++;
                }
            }
            System.out.println(String.format(Locale.ROOT,
                    "[ACT3-L] seed=0x%s gatedColumns=%d amplitudeClamped=%d(%.0f%%) "
                            + "meanBestScore=%.4f meanMargin=%.4f meanBoundaryWeight=%.3f "
                            + "meanAbsBias=%.5f maxAbsBias=%.5f meanFlipFraction=%.3f "
                            + "maxFlipFraction=%.3f columnsThatMove=%d(%.1f%%)",
                    Long.toHexString(seed), n, clamped, 100.0 * clamped / Math.max(1, n),
                    sumBest / Math.max(1, n), sumMargin / Math.max(1, n),
                    sumWeight / Math.max(1, n), sumAbsBias / Math.max(1, n), maxBias,
                    sumFrac / Math.max(1, n), maxFrac, flips, 100.0 * flips / Math.max(1, n)));
        }
    }

    /** The one expression that is not public: reproduced here so the amplitude can be measured. */
    static final class BoundaryLeverageProbe {
        static double amplitude(WorldgenColumnSample col, BoundaryTransitionField f) {
            double a = BoundaryTransitionField.RELATIVE_PERTURBATION
                    * (col.bestScore > 0.0 ? col.bestScore : 1.0);
            return Math.min(a, BoundaryTransitionField.GEOMETRY_MARGIN_FULL);
        }

        /**
         * The largest {@code m} in {@code [0, GEOMETRY_MARGIN_FULL)} for which the layer's own flip
         * condition holds, as a fraction of the gate. {@code 0} means the column never flips.
         */
        static double flipFraction(BoundaryTransitionField f, int ia, int ib,
                                   WorldgenColumnSample col) {
            double amp = amplitude(col, f);
            double target = Math.abs(f.edgeDetail(ia, ib, col.x, col.z)) * amp;
            if (target <= 0.0) return 0.0;
            double lo = 0.0;
            double hi = BoundaryTransitionField.GEOMETRY_MARGIN_FULL;
            // bias(m) = target * (1 - smoothstep(m / GEOMETRY_MARGIN_FULL)), decreasing in m.
            for (int it = 0; it < 60; it++) {
                double mid = 0.5 * (lo + hi);
                double b = target * (1.0 - smooth(mid / BoundaryTransitionField.GEOMETRY_MARGIN_FULL));
                if (b >= mid) lo = mid;
                else hi = mid;
            }
            return lo / BoundaryTransitionField.GEOMETRY_MARGIN_FULL;
        }

        static double smooth(double t) {
            double c = t < 0.0 ? 0.0 : t > 1.0 ? 1.0 : t;
            return c * c * (3.0 - 2.0 * c);
        }
    }
}
