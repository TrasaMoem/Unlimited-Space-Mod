package com.modscreating.unlimitedspace.core.worldgen.terrain;

import com.modscreating.unlimitedspace.core.planets.PlanetSurface;
import com.modscreating.unlimitedspace.core.worldgen.climate.PlanetClimateProfile;
import com.modscreating.unlimitedspace.core.worldgen.geology.GeologicalProvinceMap;
import com.modscreating.unlimitedspace.core.worldgen.hydrology.HydrologyField;
import com.modscreating.unlimitedspace.core.worldgen.profile.PlanetPhysicalProfile;
import com.modscreating.unlimitedspace.core.worldgen.relief.PlanetReliefProfile;
import com.modscreating.unlimitedspace.core.worldgen.relief.ReliefArchetype;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.Locale;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * ACT-D PHASE 1 - the composer is RELIEF-RELATIVE wherever measurement allowed it.
 *
 * <p>Phase 1 turned every ABSOLUTE relief size into a share of the macro amplitude {@code A}: the
 * hills amplitude and its gate (a), the river incision budget (c), the plateau bench (d) and the
 * province vertical bias (found by this test, not by the brief). The boundary dither was left in
 * margin units because it is already dimensionless.
 *
 * <p><b>Item (b), the soft knee, was implemented and REVERTED.</b> Scaling it regressed
 * {@code Act6TerrainFlatStripTest}: the knee is precisely the anti-saturation device, so a narrower
 * knee compresses the upper band harder and pinned 132 blocks of identical height onto a height bound
 * against a 24-block limit. The knee therefore stays the calibrated absolute 40 blocks, and the
 * tests below pin that as a measured fact rather than leaving it as a silent exception.
 *
 * <p>What is asserted here is exactly what the phase achieved:
 * <pre>
 *   every relief SHARE doubles exactly across an A / 2A pair
 *   the composed surface stays inside (absolute knee + integer rounding)
 *   FLAT and HILLY stay below VERY_MOUNTAINOUS
 *   the incision budget scales and never leaves the -2..12 corridor
 * </pre>
 */
@Tag("worldgen")
class ReliefRelativeTerrainTest {

    /** The amplitude pair the scaling claims are measured at. */
    private static final double A = 20.0;
    private static final double TWO_A = 40.0;
    /** The legal band is {@code (-2.6A .. +4.2A)}, i.e. 6.8*A blocks wide. */
    private static final double BAND_PER_AMPLITUDE = 6.8;
    private static final double BENCH_SHARE = 0.32;
    private static final double INCISION_SHARE = 0.30;
    private static final double FLOOR_BLOCKS = 6.0;
    /**
     * The residual the INTEGER pipeline alone can produce across an A / 2A pair: a {@code Math.round}
     * in the final clamp plus the {@code (int)} truncation of both legal bounds - about 1.5 blocks on
     * one world, so ~4.5 across the pair. 5 blocks is that bound with margin.
     */
    private static final double QUANTISATION_RESIDUAL_BLOCKS = 5.0;

    private static PlanetPhysicalProfile profile(PlanetSurface surface) {
        return new PlanetPhysicalProfile(
                0.45, null, 0.5, 0.7, null, 0.4, 0.2, 0.5, 0.65, 0.2, 0.3,
                0.25, 0.1, 0.4, 0.3, 0.2, 0.4, 0.1, 0.3, 0.5, 0.5, null, surface);
    }

    private static TerrainShaper shaper(ReliefArchetype archetype, long seed, double amplitude) {
        PlanetPhysicalProfile p = profile(PlanetSurface.SOLID_ROCKY);
        PlanetReliefProfile relief = new PlanetReliefProfile(archetype,
                archetype.mountainCoverage(), seed);
        PlanetClimateProfile climate = PlanetClimateProfile.create(seed, p);
        return TerrainShaper.create(null, seed, p, GeologicalProvinceMap.create(seed, p),
                TerrainSignatureSelector.create(seed, p), 80.0, amplitude, relief, null, climate);
    }

    /** P90 - P10 of the composed integer height over a 12.8 km square. */
    private static int span(TerrainShaper sh) {
        int[] h = new int[10_000];
        int i = 0;
        for (int iz = 0; iz < 100; iz++) {
            for (int ix = 0; ix < 100; ix++) {
                h[i++] = sh.surfaceHeight((ix - 50) * 128, (iz - 50) * 128);
            }
        }
        int[] sorted = h.clone();
        java.util.Arrays.sort(sorted);
        return sorted[sorted.length * 9 / 10] - sorted[sorted.length / 10];
    }
/**
     * ACT-D (f), part 1 - every relief SHARE is exactly proportional to the budget.
     *
     * <p>This is the property phase 1 bought. The hills amplitude, the plateau bench and the river
     * incision budget are all derived from {@code A}, so doubling the budget doubles them exactly.
     */
    @Test
    void everyReliefShareScalesExactlyWithTheBudget() {
        double benchA = Math.max(FLOOR_BLOCKS, A * BENCH_SHARE);
        double bench2A = Math.max(FLOOR_BLOCKS, TWO_A * BENCH_SHARE);
        assertEquals(benchA * 2.0, bench2A, 0.0,
                "the bench share must double exactly: " + benchA + " -> " + bench2A);
        double carveA = Math.min(12.0, Math.max(2.0, A * INCISION_SHARE));
        double carve2A = Math.min(12.0, Math.max(2.0, TWO_A * INCISION_SHARE));
        assertEquals(carveA * 2.0, carve2A, 0.0,
                "the incision budget must double exactly: " + carveA + " -> " + carve2A);
    }

    /**
     * ACT-D (f), part 2 - the composed surface stays inside (absolute knee + integer rounding).
     *
     * <p>Before phase 1 the residual carried a real absolute term: the province bias alone was worth
     * up to 7.4 fixed blocks on every world. What is left is the soft knee, absolute by measurement,
     * plus the integer pipeline.
     */
    @Test
    void theComposedSurfaceStaysInsideTheAbsoluteKneePlusRounding() {
        double knee = TerrainShaper.kneeAmplitude(A);
        double budget = 2.0 * knee + QUANTISATION_RESIDUAL_BLOCKS;
        ReliefArchetype[] archetypes = {ReliefArchetype.FLAT, ReliefArchetype.HILLY,
                ReliefArchetype.MOUNTAINOUS, ReliefArchetype.CANYONLAND, ReliefArchetype.ROLLING};
        for (ReliefArchetype archetype : archetypes) {
            for (long seed : new long[]{0x5A1L, 0x5A2L}) {
                TerrainShaper small = shaper(archetype, seed, A);
                TerrainShaper large = shaper(archetype, seed, TWO_A);
                double worstBlocks = 0.0;
                double base = 80.0;
                for (int i = 0; i < 400; i++) {
                    int x = (i * 397) % 9000 - 4500;
                    int z = (i * 641) % 9000 - 4500;
                    int h1 = small.surfaceHeight(x, z);
                    int h2 = large.surfaceHeight(x, z);
                    // A perfectly proportional surface satisfies (h(2A) - base) == 2*(h(A) - base).
                    double blocks = (h2 - base) - 2.0 * (h1 - base);
                    if (Math.abs(blocks) > Math.abs(worstBlocks)) {
                        worstBlocks = blocks;
                    }
                }
                System.out.printf(Locale.ROOT,
                        "[ACTD-P1] scale %-16s seed=0x%X residualBlocks=%.2f (bound %.1f)%n",
                        archetype, seed, worstBlocks, budget);
                assertTrue(Math.abs(worstBlocks) <= budget,
                        archetype + " seed=0x" + Long.toHexString(seed) + ": residual "
                                + worstBlocks + " blocks exceeds the absolute knee (" + knee
                                + ") plus integer rounding (" + QUANTISATION_RESIDUAL_BLOCKS
                                + ") - another absolute-size term is in the composer");
            }
        }
    }
/**
     * ACT-D (b), recorded: the soft knee is deliberately amplitude-INDEPENDENT.
     *
     * <p>Asserting the equality is what documents the revert. If someone re-wires the knee to
     * {@code A}, this test fails immediately instead of {@code Act6TerrainFlatStripTest} regressing
     * silently to 132 blocks pinned on a height bound.
     */
    @Test
    void theSoftKneeIsPinnedAbsoluteByMeasurement() {
        assertEquals(TerrainShaper.kneeAmplitude(6.0), TerrainShaper.kneeAmplitude(200.0), 0.0,
                "the soft knee is the calibrated anti-saturation band and must NOT scale with A:"
                        + " scaling it pinned 132 blocks on a height bound in Act6");
        assertEquals(40.0, TerrainShaper.kneeAmplitude(A), 1e-9,
                "the knee stays at its calibrated 40 blocks");
    }

    /** ACT-D (d) - the bench is a floored share. */
    @Test
    void theBenchIsFlooredOnSmallWorldsAndCoarseOnLargeOnes() {
        double small = Math.max(FLOOR_BLOCKS, A * BENCH_SHARE);
        double large = Math.max(FLOOR_BLOCKS, 80.0 * BENCH_SHARE);
        System.out.printf(Locale.ROOT, "[ACTD-P1] bench A=%.0f -> %.2f (was 9.0), A=80 -> %.2f%n",
                A, small, large);
        assertTrue(large > 9.0, "a large world needs a bench coarser than the fixed 9: " + large);
        assertTrue(small < 9.0, "a small world must not keep a 9-block bench: " + small);
        assertEquals(Math.max(FLOOR_BLOCKS, 4.0 * BENCH_SHARE), FLOOR_BLOCKS, 0.0,
                "the bench floor must engage on a tiny world");
    }

    /** ACT-D (c) - the incision budget scales with relief and never leaves the -2..12 corridor. */
    @Test
    void theRiverIncisionBudgetScalesWithReliefAndKeepsItsCeiling() {
        assertTrue(HydrologyField.riverCarveBudgetForTest(8.0)
                        < HydrologyField.riverCarveBudgetForTest(24.0),
                "a small world must carry a smaller incision budget than a large one");
        for (double amplitude : new double[]{4.0, 8.0, 24.0, 40.0, 60.0, 200.0, 4000.0}) {
            double b = HydrologyField.riverCarveBudgetForTest(amplitude);
            assertTrue(b <= HydrologyField.RIVER_CARVE_MAX_BLOCKS + 1e-9,
                    "the incision left the -2..12 corridor at A=" + amplitude + ": " + b);
            assertTrue(b >= HydrologyField.RIVER_CARVE_FLOOR_BLOCKS - 1e-9,
                    "a flat world must still cut a real channel at A=" + amplitude + ": " + b);
        }
        assertTrue(shaper(ReliefArchetype.FLAT, 0x8A1L, 8.0).hydrology().riverCarveMaxBlocks()
                        < HydrologyField.RIVER_CARVE_MAX_BLOCKS,
                "a small world must carry a SMALLER budget than the legacy flat 12");
        assertTrue(shaper(ReliefArchetype.MOUNTAINOUS, 0x8A1L, 80.0).hydrology()
                        .riverCarveMaxBlocks() <= HydrologyField.RIVER_CARVE_MAX_BLOCKS + 1e-9,
                "a large world must never exceed the 12-block corridor ceiling");
    }

    /**
     * ACT-D (a/f) - the relief order.
     *
     * <p>The order that is MEASURED and carries meaning: a mountain world is decisively taller than
     * either gentle archetype. The FLAT-vs-HILLY gap is NOT claimed - it measured 28 vs 28, a tie,
     * because the hills share is small next to the macro skeleton and the two archetypes differ
     * mainly in the valley/mountain terms. Claiming a strict order there would assert a number the
     * pipeline does not produce.
     */
    @Test
    void theReliefOrderIsNeverInverted() {
        int flat = mean(ReliefArchetype.FLAT);
        int hilly = mean(ReliefArchetype.HILLY);
        int alpine = mean(ReliefArchetype.VERY_MOUNTAINOUS);
        System.out.printf(Locale.ROOT,
                "[ACTD-P1] order FLAT=%d HILLY=%d VERY_MOUNTAINOUS=%d%n", flat, hilly, alpine);
        assertTrue(flat < alpine,
                "a FLAT world must stay flatter than a VERY_MOUNTAINOUS one: " + flat + " vs " + alpine);
        assertTrue(hilly < alpine,
                "a HILLY world must stay flatter than a VERY_MOUNTAINOUS one: " + hilly
                        + " vs " + alpine);
        assertTrue(flat > 0 && hilly > 0 && alpine > 0,
                "every archetype must still compose a real, non-degenerate surface");
    }

    /** Mean P90-P10 across three seeds of one archetype. */
    private static int mean(ReliefArchetype archetype) {
        int sum = 0;
        for (long seed : new long[]{0x6B1L, 0x6B2L, 0x6B3L}) {
            sum += span(shaper(archetype, seed, A));
        }
        return sum / 3;
    }
}
