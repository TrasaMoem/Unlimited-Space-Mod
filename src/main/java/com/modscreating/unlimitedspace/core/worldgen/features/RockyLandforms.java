package com.modscreating.unlimitedspace.core.worldgen.features;

import com.modscreating.unlimitedspace.core.seed.Seeds;
import com.modscreating.unlimitedspace.core.worldgen.terrain.GlobalTerrainFields;

/**
 * WG PASS B (R1 ROCKY) — deterministic boulder fields and basalt patches on a rocky world.
 *
 * <p>Boulders: one cluster per 44-block cell (16% of cells), 1-3 blocks tall, radius 1-3.2 with a
 * noise-warped rim, so a rocky world is dotted with scattered rock piles. Basalt patches: one
 * irregular dark patch (radius 6-16, 40% of 144-block cells) replacing the surface cover.
 * Pure function of {@code (featureSeed, x, z)}; the feature placer writes only its own chunk.
 */
public final class RockyLandforms {

    private static final int BOULDER_CELL = 44;
    private static final double BOULDER_PROB = 0.16;
    private static final int BASALT_CELL = 144;
    private static final double BASALT_PROB = 0.40;

    private RockyLandforms() {}

    /** Height of the boulder at (x, z) in blocks (0 = none). */
    public static int boulderHeightAt(long featureSeed, int x, int z) {
        int cx0 = Math.floorDiv(x, BOULDER_CELL);
        int cz0 = Math.floorDiv(z, BOULDER_CELL);
        int best = 0;
        for (int dz = -1; dz <= 1; dz++) {
            for (int dx = -1; dx <= 1; dx++) {
                int cx = cx0 + dx;
                int cz = cz0 + dz;
                long h = Seeds.derive(featureSeed, "us.rocky.boulder", cx, cz);
                if (Seeds.fraction(h, 1L) >= BOULDER_PROB) continue;
                double centerX = (cx + 0.2 + 0.6 * Seeds.fraction(h, 2L)) * BOULDER_CELL;
                double centerZ = (cz + 0.2 + 0.6 * Seeds.fraction(h, 3L)) * BOULDER_CELL;
                double radius = 1.0 + 2.2 * Seeds.fraction(h, 4L);
                double dist = Math.hypot(x + 0.5 - centerX, z + 0.5 - centerZ);
                if (dist > radius * 1.35) continue;
                double warp = 0.78 + 0.44 * GlobalTerrainFields.value01d(h + 0x17L, x, z,
                        1.0 / 3.0, 0);
                double rEff = radius * warp;
                if (dist >= rEff) continue;
                double dome = 1.0 - (dist / rEff) * (dist / rEff);
                int height = (int) Math.max(1, Math.round((1.0 + 2.0 * Seeds.fraction(h, 5L)) * dome));
                best = Math.max(best, height);
            }
        }
        return best;
    }

    /** True when (x, z) is inside a dark basalt patch. */
    public static boolean basaltPatchAt(long featureSeed, int x, int z) {
        int cx0 = Math.floorDiv(x, BASALT_CELL);
        int cz0 = Math.floorDiv(z, BASALT_CELL);
        for (int dz = -1; dz <= 1; dz++) {
            for (int dx = -1; dx <= 1; dx++) {
                int cx = cx0 + dx;
                int cz = cz0 + dz;
                long h = Seeds.derive(featureSeed, "us.rocky.basalt", cx, cz);
                if (Seeds.fraction(h, 1L) >= BASALT_PROB) continue;
                double centerX = (cx + 0.15 + 0.7 * Seeds.fraction(h, 2L)) * BASALT_CELL;
                double centerZ = (cz + 0.15 + 0.7 * Seeds.fraction(h, 3L)) * BASALT_CELL;
                double radius = 6.0 + 10.0 * Seeds.fraction(h, 4L);
                double dist = Math.hypot(x + 0.5 - centerX, z + 0.5 - centerZ);
                if (dist > radius * 1.35) continue;
                double warp = 0.72 + 0.56 * GlobalTerrainFields.value01d(h + 0x29L, x, z,
                        1.0 / 18.0, 0);
                if (dist < radius * warp) return true;
            }
        }
        return false;
    }

    /** Stable hash of the patch containing (x, z) for choosing a block variant. */
    public static long hashAt(long featureSeed, int x, int z) {
        return Seeds.derive(featureSeed, "us.rocky.basalt", Math.floorDiv(x, BASALT_CELL),
                Math.floorDiv(z, BASALT_CELL));
    }
}
