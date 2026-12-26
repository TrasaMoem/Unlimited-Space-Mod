package com.modscreating.unlimitedspace.core.worldgen.terrain;

import com.modscreating.unlimitedspace.core.planets.PlanetSurface;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** WG PASS F: pure-domain invariants of the 3D cave field. */
class CaveFieldInvariantsTest {

    private static final int MIN_Y = -64;
    private static final int MAX_Y = 319;
    private static final PlanetSurface[] SOLID = {
            PlanetSurface.SOLID_ROCKY, PlanetSurface.SOLID_DESERT, PlanetSurface.SOLID_BARREN,
            PlanetSurface.SOLID_VOLCANIC, PlanetSurface.SOLID_ICE, PlanetSurface.SOLID_FOREST
    };

    @Test
    void solidSurfacesCarryCavesAndGasOrOceanDoNot() {
        for (PlanetSurface s : SOLID) assertTrue(CaveField.enabled(s), s + " must carry caves");
        assertFalse(CaveField.enabled(PlanetSurface.OCEANIC), "ocean floor stays untouched");
        assertFalse(CaveField.enabled(PlanetSurface.GASEOUS), "gas giants stay untouched");
        assertFalse(CaveField.enabled(null));
    }

    @Test
    void deepLavaOnlyOnVolcanic() {
        assertEquals(MIN_Y + CaveField.DEEP_LAVA_DEPTH,
                CaveField.deepLavaY(MIN_Y, PlanetSurface.SOLID_VOLCANIC));
        assertEquals(Integer.MIN_VALUE, CaveField.deepLavaY(MIN_Y, PlanetSurface.SOLID_ROCKY));
        assertEquals(Integer.MIN_VALUE, CaveField.deepLavaY(MIN_Y, PlanetSurface.SOLID_ICE));
    }

    @Test
    void roofFloorAndDeterminismHoldOnEverySolidType() {
        int h = 80;
        for (PlanetSurface s : SOLID) {
            CaveField.Scratch a = new CaveField.Scratch();
            CaveField.Scratch b = new CaveField.Scratch();
            a.prepare(19234L, s, 0, 0, MIN_Y, MAX_Y);
            b.prepare(19234L, s, 0, 0, MIN_Y, MAX_Y);
            int checked = 0;
            for (int lx = 0; lx < 16; lx++) {
                for (int lz = 0; lz < 16; lz++) {
                    a.beginColumn(lx, lz, lx, lz, h);
                    b.beginColumn(lx, lz, lx, lz, h);
                    boolean entrance = a.carvedAt(h);
                    for (int y = MIN_Y; y <= h + 8; y++) {
                        boolean ca = a.carvedAt(y);
                        assertEquals(ca, b.carvedAt(y), "cave field must be deterministic");
                        if (y > h) assertFalse(ca, "nothing is carved above the surface");
                        if (y < MIN_Y + CaveField.FLOOR_MARGIN) {
                            assertFalse(ca, "world floor must stay solid");
                        }
                        if (!entrance && y > h - CaveField.ROOF_THICKNESS) {
                            assertFalse(ca, "solid roof must stay when there is no entrance");
                        }
                        checked++;
                    }
                }
            }
            assertTrue(checked > 0);
        }
    }

    @Test
    void densityAndEntrancesAreInTheTargetBandOnEverySolidType() {
        int n = 256;
        int h = 80;
        for (PlanetSurface s : SOLID) {
            CaveField.Scratch sc = new CaveField.Scratch();
            long carved = 0;
            long total = 0;
            long open = 0;
            int maxRun = 0;
            for (int cz = 0; cz < n / 16; cz++) {
                for (int cx = 0; cx < n / 16; cx++) {
                    int bx0 = cx * 16;
                    int bz0 = cz * 16;
                    sc.prepare(19234L, s, bx0, bz0, MIN_Y, MAX_Y);
                    for (int lz = 0; lz < 16; lz++) {
                        for (int lx = 0; lx < 16; lx++) {
                            sc.beginColumn(lx, lz, bx0 + lx, bz0 + lz, h);
                            int run = 0;
                            for (int y = MIN_Y + CaveField.FLOOR_MARGIN; y <= h; y++) {
                                total++;
                                if (sc.carvedAt(y)) {
                                    carved++;
                                    run++;
                                    if (run > maxRun) maxRun = run;
                                } else {
                                    run = 0;
                                }
                            }
                            if (sc.carvedAt(h)) open++;
                        }
                    }
                }
            }
            double share = 100.0 * carved / total;
            double openShare = 100.0 * open / ((long) n * n);
            assertTrue(share >= 2.5 && share <= 7.5,
                    s + " carved share must sit in the 3-8% target band, got " + share + "%");
            assertTrue(openShare >= 0.2 && openShare <= 2.0,
                    s + " surface opening share must stay a small fraction, got " + openShare + "%");
            assertTrue(maxRun >= 10, s + " must carve real cave spans, got " + maxRun);
        }
    }
}
