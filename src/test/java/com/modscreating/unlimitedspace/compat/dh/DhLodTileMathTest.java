package com.modscreating.unlimitedspace.compat.dh;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Headless checks for the pure DH tile/column coordinate math and vertical segment builder. */
class DhLodTileMathTest {

    @Test
    void columnAndTileWidthsMatchDhSectionLayout() {
        assertEquals(1, DhLodTileMath.columnBlockWidth(0));
        assertEquals(2, DhLodTileMath.columnBlockWidth(1));
        assertEquals(16, DhLodTileMath.columnBlockWidth(4));
        assertEquals(64L, DhLodTileMath.tileBlockWidth(0));
        assertEquals(128L, DhLodTileMath.tileBlockWidth(1));
        assertEquals(64L * 16, DhLodTileMath.tileBlockWidth(4));
    }

    @Test
    void tileOriginIsSectionCoordinateTimesTileWidth() {
        assertEquals(192L, DhLodTileMath.tileMinBlock(3, 0));
        assertEquals(-256L, DhLodTileMath.tileMinBlock(-2, 1));
        assertEquals(256L, DhLodTileMath.tileMinBlock(1, 2));
    }

    @Test
    void columnCentresStayInsideTheirCell() {
        // API detail 0 (1-block columns): centre == block coordinate.
        assertEquals(100L, DhLodTileMath.columnCenterBlock(100L, 0, 0));
        assertEquals(163L, DhLodTileMath.columnCenterBlock(100L, 63, 0));
        // API detail 1 (2-block columns): centres are odd offsets 1, 3, ..., 127.
        assertEquals(101L, DhLodTileMath.columnCenterBlock(100L, 0, 1));
        assertEquals(227L, DhLodTileMath.columnCenterBlock(100L, 63, 1));
        // API detail 3 (8-block columns): centre of first and last column within 512 blocks.
        assertEquals(104L, DhLodTileMath.columnCenterBlock(100L, 0, 3));
        assertEquals(100L + 63 * 8 + 4, DhLodTileMath.columnCenterBlock(100L, 63, 3));
        assertTrue(DhLodTileMath.columnCenterBlock(100L, 63, 3) < 100L + DhLodTileMath.tileBlockWidth(3));
    }

    @Test
    void dryColumnSegmentsCoverFullHeightContiguouslyTopDown() {
        List<int[]> segments = new ArrayList<>();
        DhLodTileMath.appendVerticalSegments(segments, -64, 320, 85, false, false, 0);
        assertEquals(3, segments.size());
        assertSegment(segments.get(0), 86, 320, DhLodTileMath.SEGMENT_AIR);
        assertSegment(segments.get(1), 85, 86, DhLodTileMath.SEGMENT_SURFACE);
        assertSegment(segments.get(2), -64, 85, DhLodTileMath.SEGMENT_DEEP);
        assertContiguous(segments, -64, 320);
        assertNoOverlaps(segments);
    }

    @Test
    void waterColumnHasFluidLayerBetweenSurfaceAndAir() {
        List<int[]> segments = new ArrayList<>();
        // surface at 85, sea level 90 -> fluid top exclusive 91
        DhLodTileMath.appendVerticalSegments(segments, -64, 320, 85, false, true, 91);
        assertEquals(4, segments.size());
        assertSegment(segments.get(0), 91, 320, DhLodTileMath.SEGMENT_AIR);
        assertSegment(segments.get(1), 86, 91, DhLodTileMath.SEGMENT_FLUID);
        assertSegment(segments.get(2), 85, 86, DhLodTileMath.SEGMENT_SURFACE);
        assertSegment(segments.get(3), -64, 85, DhLodTileMath.SEGMENT_DEEP);
        assertContiguous(segments, -64, 320);
        assertNoOverlaps(segments);
    }

    @Test
    void fluidReachingCeilingHasNoAirSegment() {
        List<int[]> segments = new ArrayList<>();
        DhLodTileMath.appendVerticalSegments(segments, -64, 320, 85, false, true, 400);
        assertEquals(3, segments.size());
        assertSegment(segments.get(0), 86, 320, DhLodTileMath.SEGMENT_FLUID);
        assertSegment(segments.get(1), 85, 86, DhLodTileMath.SEGMENT_SURFACE);
        assertSegment(segments.get(2), -64, 85, DhLodTileMath.SEGMENT_DEEP);
        assertContiguous(segments, -64, 320);
        assertNoOverlaps(segments);
    }

    @Test
    void submergedSurfaceGetsNoFluidWhenSeaBelowSurface() {
        List<int[]> segments = new ArrayList<>();
        DhLodTileMath.appendVerticalSegments(segments, -64, 320, 95, false, true, 91);
        assertEquals(3, segments.size());
        assertSegment(segments.get(0), 96, 320, DhLodTileMath.SEGMENT_AIR);
        assertSegment(segments.get(1), 95, 96, DhLodTileMath.SEGMENT_SURFACE);
        assertSegment(segments.get(2), -64, 95, DhLodTileMath.SEGMENT_DEEP);
        assertContiguous(segments, -64, 320);
        assertNoOverlaps(segments);
    }

    @Test
    void surfaceAtFloorHasNoDeepSegment() {
        List<int[]> segments = new ArrayList<>();
        DhLodTileMath.appendVerticalSegments(segments, -64, 320, -64, false, false, 0);
        assertEquals(2, segments.size());
        assertSegment(segments.get(0), -63, 320, DhLodTileMath.SEGMENT_AIR);
        assertSegment(segments.get(1), -64, -63, DhLodTileMath.SEGMENT_SURFACE);
        assertContiguous(segments, -64, 320);
        assertNoOverlaps(segments);
    }

    @Test
    void surfaceAtCeilingHasNoAirSegment() {
        List<int[]> segments = new ArrayList<>();
        DhLodTileMath.appendVerticalSegments(segments, -64, 320, 319, false, false, 0);
        assertEquals(2, segments.size());
        assertSegment(segments.get(0), 319, 320, DhLodTileMath.SEGMENT_SURFACE);
        assertSegment(segments.get(1), -64, 319, DhLodTileMath.SEGMENT_DEEP);
        assertContiguous(segments, -64, 320);
        assertNoOverlaps(segments);
    }

    @Test
    void surfaceAboveCeilingIsClamped() {
        List<int[]> segments = new ArrayList<>();
        DhLodTileMath.appendVerticalSegments(segments, -64, 320, 400, false, false, 0);
        assertEquals(2, segments.size());
        assertSegment(segments.get(0), 319, 320, DhLodTileMath.SEGMENT_SURFACE);
        assertSegment(segments.get(1), -64, 319, DhLodTileMath.SEGMENT_DEEP);
        assertContiguous(segments, -64, 320);
        assertNoOverlaps(segments);
    }

    @Test
    void gasGiantProducesSingleAirSegment() {
        List<int[]> segments = new ArrayList<>();
        DhLodTileMath.appendVerticalSegments(segments, -64, 320, -64, true, false, 0);
        assertEquals(1, segments.size());
        assertSegment(segments.get(0), -64, 320, DhLodTileMath.SEGMENT_AIR);
        assertContiguous(segments, -64, 320);
        assertNoOverlaps(segments);
    }

    @Test
    void everySurfaceInRangeProducesDisjointContiguousTopDownSegments() {
        List<int[]> segments = new ArrayList<>();
        for (int surface = -64; surface < 320; surface++) {
            for (boolean fluid : new boolean[]{false, true}) {
                DhLodTileMath.appendVerticalSegments(segments, -64, 320, surface, false, fluid, 91);
                assertContiguous(segments, -64, 320);
                assertNoOverlaps(segments);
                assertEquals(1, countKind(segments, DhLodTileMath.SEGMENT_SURFACE),
                        "exactly one surface segment at surfaceY=" + surface);
                assertEquals(surface > -64 ? 1 : 0, countKind(segments, DhLodTileMath.SEGMENT_DEEP),
                        "deep segment present exactly when surface is above the floor at surfaceY=" + surface);
            }
        }
    }

    @Test
    void relativeYIsNonNegativeAndFitsDhPackedRange() {
        // A -64 world floor: DH full data stores Y relative to level min height.
        assertEquals(0, DhLodTileMath.dhRelativeY(-64, -64));
        assertEquals(81, DhLodTileMath.dhRelativeY(17, -64));
        assertEquals(384, DhLodTileMath.dhRelativeY(320, -64));

        List<int[]> segments = new ArrayList<>();
        DhLodTileMath.appendVerticalSegments(segments, -64, 320, 17, false, true, 60);
        List<int[]> relative = new ArrayList<>();
        for (int[] seg : segments) {
            int bottom = DhLodTileMath.dhRelativeY(seg[0], -64);
            int top = DhLodTileMath.dhRelativeY(seg[1], -64);
            assertTrue(bottom >= 0, "relative bottom must be non-negative (12-bit DH field)");
            assertTrue(top <= 6095, "relative top must fit DH's 12-bit height range");
            assertTrue(top - bottom >= 1 && top - bottom < 6095, "valid DH data point height");
            relative.add(new int[]{bottom, top, seg[2]});
        }
        assertContiguous(relative, 0, 384);
        assertNoOverlaps(relative);
    }

    private static int countKind(List<int[]> segments, int kind) {
        int count = 0;
        for (int[] seg : segments) {
            if (seg[2] == kind) {
                count++;
            }
        }
        return count;
    }

    private static void assertSegment(int[] segment, int bottom, int top, int kind) {
        assertEquals(bottom, segment[0], "bottom");
        assertEquals(top, segment[1], "top");
        assertEquals(kind, segment[2], "kind");
    }

    private static void assertContiguous(List<int[]> segments, int minY, int topY) {
        assertTrue(!segments.isEmpty());
        assertEquals(topY, segments.get(0)[1], "first (top-down) segment must end at topY");
        assertEquals(minY, segments.get(segments.size() - 1)[0], "last segment must start at minY");
        for (int i = 0; i < segments.size(); i++) {
            int[] seg = segments.get(i);
            assertTrue(seg[1] > seg[0], "segment heights must be positive");
            assertTrue(seg[1] - seg[0] < 6095, "DH datapoint height limit");
            if (i > 0) {
                assertEquals(segments.get(i - 1)[0], seg[1], "segments must be contiguous and top-down");
            }
        }
    }

    private static void assertNoOverlaps(List<int[]> segments) {
        for (int i = 0; i < segments.size(); i++) {
            int[] a = segments.get(i);
            for (int j = i + 1; j < segments.size(); j++) {
                int[] b = segments.get(j);
                boolean overlaps = a[0] < b[1] && b[0] < a[1];
                assertTrue(!overlaps, "segments must not overlap: [" + a[0] + "," + a[1] + ") vs ["
                        + b[0] + "," + b[1] + ")");
            }
        }
    }
}
