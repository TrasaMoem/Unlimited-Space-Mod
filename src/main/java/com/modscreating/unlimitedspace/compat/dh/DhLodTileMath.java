package com.modscreating.unlimitedspace.compat.dh;

import java.util.List;

/**
 * Pure coordinate / vertical-segment math shared by the Distant Horizons planet LOD generator.
 *
 * <p>Kept free of Minecraft and Distant Horizons types so the same code can be verified in
 * headless unit tests.
 *
 * <p>Distant Horizons addresses LOD data sources as "sections". The internal detail level of a
 * section is {@code L = apiDetailLevel + 6}: at {@code L = 6} one data column is one block wide
 * and the section covers 64x64 blocks; every API detail level step doubles the column width.
 * {@code IDhApiWorldGenerator#generateLod} receives the section's X/Z section coordinates (in
 * section-width units), the API detail level ({@code L - 6}) and a data source that always
 * exposes {@value #COLUMNS_PER_TILE} x {@value #COLUMNS_PER_TILE} data columns.
 */
public final class DhLodTileMath {

    /** Data columns per side of one DH API data source. */
    public static final int COLUMNS_PER_TILE = 64;

    /** Segment kinds produced by {@link #appendVerticalSegments}. */
    public static final int SEGMENT_DEEP = 0;
    public static final int SEGMENT_SURFACE = 1;
    public static final int SEGMENT_FLUID = 2;
    public static final int SEGMENT_AIR = 3;

    private static final int MAX_SHIFT = 30;

    private DhLodTileMath() {
    }

    private static int shift(int apiDetailLevel) {
        if (apiDetailLevel <= 0) {
            return 0;
        }
        return Math.min(apiDetailLevel, MAX_SHIFT);
    }

    /** Width in blocks of one data column at the given API detail level (0 = 1 block). */
    public static int columnBlockWidth(int apiDetailLevel) {
        return 1 << shift(apiDetailLevel);
    }

    /** Width in blocks of a whole DH API data source tile at the given API detail level. */
    public static long tileBlockWidth(int apiDetailLevel) {
        return ((long) COLUMNS_PER_TILE) << shift(apiDetailLevel);
    }

    /** Minimum block coordinate (x or z) of the tile addressed by a section coordinate. */
    public static long tileMinBlock(int sectionCoord, int apiDetailLevel) {
        return (long) sectionCoord * tileBlockWidth(apiDetailLevel);
    }

    /** Block coordinate at the centre of data column {@code columnIndex} inside the tile. */
    public static long columnCenterBlock(long tileMinBlock, int columnIndex, int apiDetailLevel) {
        int columnWidth = columnBlockWidth(apiDetailLevel);
        return tileMinBlock + (long) columnIndex * columnWidth + (columnWidth >> 1);
    }

    /**
     * Converts an absolute world Y into the Y that DH's full-data source format stores.
     *
     * <p>{@code FullDataSourceV2.setApiDataPointColumn} packs each data point with
     * {@code bottomY - 0} into a 12-bit field and the renderer adds
     * {@code clientLevel.getMinHeight()} back, so API data points must be expressed relative to
     * the level's minimum build height. Passing absolute Y (negative for a -64 world floor)
     * wraps around the 12-bit field (e.g. -64 becomes 4032), producing overlapping/negative-size
     * render columns.
     */
    public static int dhRelativeY(int absoluteY, int minY) {
        return absoluteY - minY;
    }

    /**
     * Fills {@code out} with the vertical LOD segments of one column, <b>top-down</b>, as
     * {@code [bottomY, topY, kind]} triples in absolute world Y covering {@code [minY, topY)}
     * contiguously with no gaps, no overlaps and no zero-height entries.
     *
     * <p>Order is highest segment first ({@code [.., topY)} air, then fluid, then the one-block
     * surface, then the deep substrate down to {@code minY}), which is the order DH's
     * {@code validateOrThrowApiDataColumn} expects. Use {@link #dhRelativeY} when building
     * {@code DhApiTerrainDataPoint}s.
     *
     * @param emptyColumn     true when the planet has no solid surface at all (gas giant)
     * @param surfaceY        topmost solid block Y (the surface block sits at this Y)
     * @param hasFluid        whether a fluid layer may sit above the surface
     * @param fluidTopYExcl   exclusive top Y of the fluid layer (e.g. sea level + 1)
     */
    public static void appendVerticalSegments(List<int[]> out, int minY, int topY,
                                              int surfaceY, boolean emptyColumn,
                                              boolean hasFluid, int fluidTopYExcl) {
        out.clear();
        if (topY <= minY) {
            return;
        }
        if (emptyColumn || surfaceY < minY) {
            out.add(new int[]{minY, topY, SEGMENT_AIR});
            return;
        }
        int surface = Math.min(surfaceY, topY - 1);
        int above = surface + 1;
        if (hasFluid && fluidTopYExcl > above) {
            int fluidTop = Math.min(fluidTopYExcl, topY);
            if (fluidTop > above) {
                if (fluidTop < topY) {
                    out.add(new int[]{fluidTop, topY, SEGMENT_AIR});
                }
                out.add(new int[]{above, fluidTop, SEGMENT_FLUID});
                out.add(new int[]{surface, surface + 1, SEGMENT_SURFACE});
                if (surface > minY) {
                    out.add(new int[]{minY, surface, SEGMENT_DEEP});
                }
                return;
            }
        }
        if (above < topY) {
            out.add(new int[]{above, topY, SEGMENT_AIR});
        }
        out.add(new int[]{surface, surface + 1, SEGMENT_SURFACE});
        if (surface > minY) {
            out.add(new int[]{minY, surface, SEGMENT_DEEP});
        }
    }
}
