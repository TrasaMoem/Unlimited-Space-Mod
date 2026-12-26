package com.modscreating.unlimitedspace.core.worldgen.features;

import org.junit.jupiter.api.Test;

import java.util.function.IntBinaryOperator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * WG PASS E - pure-domain invariants of the live lava channel model and the structured magma
 * predicates. No Minecraft types: these are the same functions the generator and the audit use.
 */
class LavaChannelModelTest {

    @Test
    void downhillWalkNeverClimbsAndRespectsTheMask() {
        IntBinaryOperator h = (x, z) -> 100 - x;          // slope down toward +x
        LavaChannelModel.ColumnPredicate allowed = (x, z) -> x >= 0;
        LavaChannelModel.Path p = LavaChannelModel.traceDownhill(0, 0, 1, 0, 40, h, allowed);
        assertTrue(p.length >= 10, "slope must produce a real channel, got " + p.length);
        assertEquals(0, p.xs[0]);
        assertEquals(0, p.zs[0]);
        for (int i = 1; i < p.length; i++) {
            assertTrue(p.hs[i] <= p.hs[i - 1], "channel must not climb at step " + i);
            assertTrue(p.xs[i] >= 0, "mask violated");
        }
        assertEquals(1.0, LavaChannelModel.downhillFraction(p), 1e-9);
    }

    @Test
    void flatGroundWalkStopsAfterTheFlatRun() {
        LavaChannelModel.Path p = LavaChannelModel.traceDownhill(0, 0, 1, 0, 60,
                (x, z) -> 64, null);
        assertEquals(LavaChannelModel.MAX_FLAT_RUN + 1, p.length);
    }

    @Test
    void sourcesAreSpacedThreeToSixAndStartAtTheHead() {
        IntBinaryOperator h = (x, z) -> 200 - x;
        LavaChannelModel.Path p = LavaChannelModel.traceDownhill(0, 0, 1, 0, 60, h, null);
        int[] src = LavaChannelModel.sourceSteps(p, 12345L);
        assertTrue(src.length >= 3);
        assertEquals(0, src[0]);
        for (int i = 1; i < src.length; i++) {
            int gap = src[i] - src[i - 1];
            assertTrue(gap >= LavaChannelModel.MIN_SOURCE_SPACING
                            && gap <= LavaChannelModel.MAX_SOURCE_SPACING,
                    "source gap " + gap + " out of 3..6");
            assertTrue(p.hs[src[i]] <= p.hs[src[i - 1]], "a source may never sit uphill");
        }
        assertTrue(p.length - 1 - src[src.length - 1] <= LavaChannelModel.MAX_SOURCE_SPACING,
                "tail must stay within one spacing of the last source");
    }

    @Test
    void gentleSlopeStillGetsEnoughSources() {
        IntBinaryOperator h = (x, z) -> 100 - (x / 3);    // one block drop every three blocks
        LavaChannelModel.Path p = LavaChannelModel.traceDownhill(0, 0, 1, 0, 80, h, null);
        int[] src = LavaChannelModel.sourceSteps(p, 7L);
        assertTrue(src.length >= 5, "sources " + src.length);
        for (int i = 1; i < src.length; i++) {
            int gap = src[i] - src[i - 1];
            assertTrue(gap >= 3 && gap <= 6, "gap " + gap);
        }
    }

    @Test
    void crackNetworksAreCoherentPatchesNotDots() {
        long fs = 19234L * 31 + 7;
        int w = 320;
        boolean[] m = new boolean[w * w];
        int n = 0;
        for (int z = 0; z < w; z++) {
            for (int x = 0; x < w; x++) {
                if (MagmaStructures.crackFieldAt(fs, x, z)) {
                    m[z * w + x] = true;
                    n++;
                }
            }
        }
        assertTrue(n > 100, "expected crack fields in a 320x320 window, got " + n);
        int iso = 0;
        for (int z = 0; z < w; z++) {
            for (int x = 0; x < w; x++) {
                if (!m[z * w + x] || hasNeighbour(m, w, x, z)) continue;
                iso++;
            }
        }
        assertTrue(iso <= Math.max(1, n / 100), "isolated crack cells " + iso + " of " + n);
        // crack cells only exist inside a crack-field cell (no wanderers)
        for (int z = 0; z < w; z++) {
            for (int x = 0; x < w; x++) {
                if (!m[z * w + x]) continue;
                assertTrue(MagmaStructures.crackFieldPresent(fs, Math.floorDiv(x, 128),
                                Math.floorDiv(z, 128))
                                || MagmaStructures.crackFieldPresent(fs, Math.floorDiv(x, 128) - 1,
                                Math.floorDiv(z, 128) - 1)
                                || MagmaStructures.crackFieldPresent(fs, Math.floorDiv(x, 128) + 1,
                                Math.floorDiv(z, 128) + 1));
            }
        }
    }

    @Test
    void seaShoreCrustIsAShorelineNotATerrace() {
        int sea = 50;
        // A flat terrace at sea + 1 everywhere: none of it touches the sea -> no crust.
        IntBinaryOperator terrace = (x, z) -> sea + 1;
        assertFalse(MagmaStructures.seaShoreCrust(terrace, 99L, sea, 10, 10));
        // A real shore: x < 8 is sea floor (<= sea), x >= 8 is land at sea + 1.
        IntBinaryOperator shore = (x, z) -> x < 8 ? sea : sea + 1;
        assertTrue(MagmaStructures.seaShoreCrust(shore, 99L, sea, 8, 10));
        assertFalse(MagmaStructures.seaShoreCrust(shore, 99L, sea, 12, 10));
    }

    @Test
    void craterCrustRingAndCracksAreDeterministicAndStructured() {
        long hash = 0xABCDEF12345L;
        int ring = 0;
        int cracks = 0;
        for (int k = 0; k < 720; k++) {
            double ang = k * Math.PI * 2.0 / 720.0;
            for (double dc = 0.2; dc < 1.0; dc += 0.005) {
                boolean r = MagmaStructures.craterShoreRing(hash, dc, ang, 0.66);
                boolean c = MagmaStructures.craterCrack(hash, dc, ang, 30.0, 0.66);
                if (r) ring++;
                if (c) cracks++;
                assertEquals(r, MagmaStructures.craterShoreRing(hash, dc, ang, 0.66));
            }
        }
        assertTrue(ring > 500, "crater shore ring area " + ring);
        assertTrue(cracks > 500, "radial crater cracks area " + cracks);
    }

    private static boolean hasNeighbour(boolean[] m, int w, int x, int z) {
        for (int dz = -1; dz <= 1; dz++) {
            for (int dx = -1; dx <= 1; dx++) {
                if (dx == 0 && dz == 0) continue;
                int nx = x + dx;
                int nz = z + dz;
                if (nx < 0 || nx >= w || nz < 0 || nz >= w) continue;
                if (m[nz * w + nx]) return true;
            }
        }
        return false;
    }
}
