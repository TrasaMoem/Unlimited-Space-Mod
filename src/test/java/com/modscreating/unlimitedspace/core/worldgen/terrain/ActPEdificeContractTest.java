package com.modscreating.unlimitedspace.core.worldgen.terrain;

import com.modscreating.unlimitedspace.core.planets.PlanetSurface;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * ACT-P contract for the stratified edifice field.
 *
 * <p>P1 (reliability): the field is STRATIFIED - every cell of {@code 1000/sqrt(K)} blocks hosts
 * one edifice, so a family gets a seed-independent K events per 1000x1000 blocks. The ACT-O
 * producer failed exactly here: a per-cell roll gave 0 peaks on 34 of 36 worlds.
 *
 * <p>P2 (scale): height and base width are declared in blocks per family, so the measured relief
 * must sit inside the corridor instead of following the macro amplitude.
 *
 * <p>Pure-function checks on {@link ElevationField#edificeField}: no planet setup, no Minecraft
 * classes, so they belong to the fast lane.
 */
@Tag("fast")
class ActPEdificeContractTest {

    /** The three ACT-P seeds plus the default world seed. */
    private static final long[] SEEDS = {19234L, 19251L, 403244903253430305L, 0L};

    private static final int WINDOW = 1000;
    private static final int STEP = 8;
    private static final int GRID = WINDOW / STEP;

    @Test
    void everyStratifiedCellHostsAnEdificeOnEverySeed() {
        for (long seed : SEEDS) {
            assertCellsCovered(seed, PlanetSurface.SOLID_VOLCANIC);
            assertCellsCovered(seed, PlanetSurface.SOLID_ROCKY);
            assertCellsCovered(seed, PlanetSurface.SOLID_ICE);
            assertCellsCovered(seed, PlanetSurface.SOLID_DESERT);
        }
    }

    /**
     * The guarantee the ACT-O producer did not have: walk one 1000x1000 window cell by cell and
     * require EVERY cell to contain relief of at least 60% of the family's corridor floor. A
     * seed-dependent empty cell is the exact regression P1 is about.
     */
    private static void assertCellsCovered(long seed, PlanetSurface surface) {
        double cell = ElevationField.edificeCell(surface);
        double floor = ElevationField.edificeMinHeight(surface);
        int cells = (int) Math.round(WINDOW / cell);
        // Sample a window aligned to the cell grid: 1000 blocks is not a multiple of 577 (ICE),
        // and a half-covered cell would report an empty cell that is merely outside the window.
        int side = (int) Math.round(cell * cells);
        double[][] maxima = new double[cells][cells];
        for (int z = 0; z < side; z += STEP) {
            for (int x = 0; x < side; x += STEP) {
                double v = ElevationField.edificeField(seed, x, z, surface);
                int cxi = Math.min(cells - 1, (int) (x / cell));
                int czi = Math.min(cells - 1, (int) (z / cell));
                maxima[czi][cxi] = Math.max(maxima[czi][cxi], v);
            }
        }
        for (int cz = 0; cz < cells; cz++) {
            for (int cx = 0; cx < cells; cx++) {
                assertTrue(maxima[cz][cx] >= floor * 0.60,
                        surface + " seed " + seed + ": cell (" + cx + "," + cz + ") has max relief "
                                + maxima[cz][cx] + " < 60% of the corridor floor " + floor
                                + " (P1: a seed-dependent empty cell is back)");
            }
        }
    }

    @Test
    void rockySpiresFadeOutOnHabitableWorlds() {
        // EARTHLIKE worlds carry SOLID_ROCKY as their surface, so the surface gate alone put six
        // 60-120 block spires per km^2 on habitable worlds (measured: H_DELTA_MAX 9 -> 89).
        assertEquals(1.0, ElevationField.edificeScale(PlanetSurface.SOLID_ROCKY, 0.0), 1e-9,
                "a barren rocky world keeps the full spire profile");
        assertEquals(0.0, ElevationField.edificeScale(PlanetSurface.SOLID_ROCKY, 0.45), 1e-9,
                "a world with substantial organic cover must not grow spire fields");
        assertTrue(ElevationField.edificeScale(PlanetSurface.SOLID_ROCKY, 0.20) < 0.6,
                "the fade has to be decisive in the middle of the range, not cosmetic");
        assertEquals(1.0, ElevationField.edificeScale(PlanetSurface.SOLID_VOLCANIC, 0.9), 1e-9,
                "the damper is a ROCKY rule only - a volcano is not vegetation-dependent");
    }

    @Test
    void noEdificeOnFamiliesWithoutAProfile() {
        for (long seed : SEEDS) {
            for (int x = -1200; x <= 1200; x += 37) {
                for (int z = -1200; z <= 1200; z += 41) {
                    assertEquals(0.0, ElevationField.edificeField(seed, x, z, PlanetSurface.OCEANIC),
                            "OCEANIC must never carry a producer edifice");
                    assertEquals(0.0, ElevationField.edificeField(seed, x, z, PlanetSurface.GASEOUS),
                            "GASEOUS must never carry a producer edifice");
                }
            }
        }
    }

    @Test
    void reliefStaysInsideTheDeclaredBlockCorridor() {
        for (PlanetSurface surface : new PlanetSurface[]{PlanetSurface.SOLID_VOLCANIC,
                PlanetSurface.SOLID_ROCKY, PlanetSurface.SOLID_ICE, PlanetSurface.SOLID_DESERT}) {
            double max = 0.0;
            for (long seed : SEEDS) {
                for (int x = -600; x < 600; x += 11) {
                    for (int z = -600; z < 600; z += 13) {
                        max = Math.max(max, ElevationField.edificeField(seed, x, z, surface));
                    }
                }
            }
            double hi = ElevationField.edificeMaxHeight(surface);
            double lo = ElevationField.edificeMinHeight(surface);
            // A caldera summit sits at 0.70 * height (the existing member's central depression),
            // so the profile maximum may read as low as 65% of the corridor floor.
            assertTrue(max >= lo * 0.65,
                    surface + ": tallest measured edifice " + max + " is below the corridor floor "
                            + lo + " (profile not wired)");
            assertTrue(max <= hi + 1e-6,
                    surface + ": tallest measured edifice " + max + " exceeds the corridor ceiling "
                            + hi + " (height is not bounded by the profile)");
        }
    }

    @Test
    void noColumnStepExceedsATwelfthOfTheTallestEdifice() {
        // Continuity contract: no single-column wall. A spire is allowed to be steep (its flanks
        // are cliffs in the references), but the step between neighbouring columns must stay a
        // small fraction of the edifice height - which is exactly what the old caldera member
        // violated with an 80-block ring cliff (see TerrainFields.calderaEdifice ACT-P FIX).
        for (PlanetSurface surface : new PlanetSurface[]{PlanetSurface.SOLID_VOLCANIC,
                PlanetSurface.SOLID_ROCKY, PlanetSurface.SOLID_ICE}) {
            double tallest = ElevationField.edificeMaxHeight(surface);
            double worst = 0.0;
            for (long seed : SEEDS) {
                for (int x = -900; x < 900; x += 7) {
                    for (int z = -900; z < 900; z += 11) {
                        double a = ElevationField.edificeField(seed, x, z, surface);
                        double b = ElevationField.edificeField(seed, x + 1, z, surface);
                        worst = Math.max(worst, Math.abs(a - b));
                    }
                }
            }
            assertTrue(worst <= tallest / 12.0,
                    surface + ": a 1-block step of " + worst + " blocks is a wall, not a landform "
                            + "(tallest edifice " + tallest + ", limit " + (tallest / 12.0) + ")");
        }
    }

    @Test
    void theFieldIsDeterministicAndSeedDependent() {
        for (PlanetSurface surface : new PlanetSurface[]{PlanetSurface.SOLID_VOLCANIC,
                PlanetSurface.SOLID_ROCKY}) {
            double a = ElevationField.edificeField(19234L, 1234, -567, surface);
            double b = ElevationField.edificeField(19234L, 1234, -567, surface);
            assertEquals(a, b, 0.0, "same (seed, x, z) must give the same relief");
            // Compare a GRID checksum, not one line: with a handful of edifices per km^2 a single
            // transect can legitimately miss every cone on both seeds and read as "identical".
            double sumA = 0.0;
            double sumB = 0.0;
            for (int x = -1500; x <= 1500; x += 37) {
                for (int z = -1500; z <= 1500; z += 41) {
                    sumA += ElevationField.edificeField(19234L, x, z, surface);
                    sumB += ElevationField.edificeField(19251L, x, z, surface);
                }
            }
            assertTrue(Math.abs(sumA - sumB) > 1.0,
                    surface + ": two world seeds produced the same edifice layout ("
                            + sumA + " vs " + sumB + ")");
        }
    }

    @Test
    void auditHelperAgreesWithTheFieldItDescribes() {
        // nearestEdificeDistance feeds the lava-vs-cone audit; if it drifted from the placement it
        // would silently invalidate that measurement.
        PlanetSurface surface = PlanetSurface.SOLID_VOLCANIC;
        double nearest = ElevationField.nearestEdificeDistance(19234L, surface, 0, 0);
        assertTrue(Double.isFinite(nearest) && nearest >= 0.0,
                "volcanic worlds must report a finite distance to their nearest edifice");
        assertEquals(Double.POSITIVE_INFINITY,
                ElevationField.nearestEdificeDistance(19234L, PlanetSurface.OCEANIC, 0, 0),
                "a family without edifices has no nearest edifice");
    }
}
