package com.modscreating.unlimitedspace.core.worldgen;

import com.modscreating.unlimitedspace.core.planets.PlanetProperties;
import com.modscreating.unlimitedspace.core.seed.Seeds;

/**
 * Deterministic water/hydrology profile for one planet (R8).
 *
 * <p>Replaces the R7 behavior of pinning {@code seaLevel = baseHeight}.
 * The sea level is derived from {@code waterCoverage} relative to the terrain
 * span, so a 28%-coverage world floods basins instead of becoming a 50% ocean,
 * and a 90% coverage world becomes a true ocean world.
 *
 * <p>Pure domain: no Minecraft types.
 */
public record PlanetWaterProfile(
        double waterCoverage,
        double seaLevel,
        double coastalBias,
        boolean hasRivers,
        FluidProfile fluid
) {

    /**
     * R2: the MAGMA SEA LEVEL of a volcanic world, from a coarse sample of its own terrain.
     *
     * <p>The analytic coverage formula assumes a flat height histogram; a real volcanic world's
     * terrain is centred near its base height, so the same coverage gave a below-sea share from
     * 0.7% to 58% on three worlds. This takes the 15th percentile of the terrain samples: the
     * lowest ~15% of the surface is under molten rock on every volcanic world, whatever its
     * height distribution. Both the chunk generator and the audit call this same function.
     */
    /**
     * WG PASS B: the terrain height at a given quantile of the sampled terrain (0 = lowest).
     * Used as the sea level of a world whose height histogram is not centred on {@code baseHeight}
     * (the analytic formula assumes it is; measured FOREST terrain sits 10-30 blocks below base,
     * which flooded 47-81% of the surface at a 44-49% water coverage).
     */
    public static int terrainPercentile(int[] heights, double fraction) {
        if (heights == null || heights.length == 0) return 0;
        int[] c = heights.clone();
        java.util.Arrays.sort(c);
        double f = Math.max(0.0, Math.min(1.0, fraction));
        int idx = (int) Math.round(f * (c.length - 1));
        return c[Math.max(0, Math.min(c.length - 1, idx))];
    }

    /**
     * WG PASS B: the ONE effective sea level of a world, from a coarse sample of its own terrain.
     *
     * <ul>
     *   <li>VOLCANIC: the 15th percentile (magma sea).</li>
     *   <li>FOREST: the {@code waterCoverage} quantile (clamped 30-42% water) so land really is
     *       58-70% of the surface instead of the 19-53% the analytic formula produced.</li>
     *   <li>ICE: frozen lakes only - the lowest ~7% of the terrain (flat ice sheet is a small
     *       minority; the rest is rugged glacial relief).</li>
     *   <li>everything else: the analytic coverage sea level, unchanged.</li>
     * </ul>
     */
    public static int effectiveSea(int[] heights, com.modscreating.unlimitedspace.core.planets.PlanetSurface surface,
                                   double analyticSea, double coverage) {
        if (heights == null || heights.length == 0) return (int) Math.round(analyticSea);
        if (surface == com.modscreating.unlimitedspace.core.planets.PlanetSurface.SOLID_VOLCANIC) {
            return magmaSeaLevel(heights);
        }
        if (surface == com.modscreating.unlimitedspace.core.planets.PlanetSurface.SOLID_FOREST
                && coverage > 0.01) {
            double target = Math.max(0.30, Math.min(0.42, coverage));
            return terrainPercentile(heights, target);
        }
        if (surface == com.modscreating.unlimitedspace.core.planets.PlanetSurface.SOLID_ICE) {
            return terrainPercentile(heights, 0.07);
        }
        return (int) Math.round(analyticSea);
    }

    public static int magmaSeaLevel(int[] heights) {
        if (heights == null || heights.length == 0) return 0;
        int[] c = heights.clone();
        java.util.Arrays.sort(c);
        int idx = (int) Math.round(0.15 * (c.length - 1));
        return c[Math.max(0, Math.min(c.length - 1, idx))];
    }

    public static PlanetWaterProfile create(long planetSeed, PlanetProperties p,
                                            double baseHeight, double amplitude) {
        double coverage = p.waterCoverage();
        boolean gas = p.surface() == com.modscreating.unlimitedspace.core.planets.PlanetSurface.GASEOUS;
        boolean hasWater = !gas && coverage > 0.01;

        double sea;
        if (!hasWater) {
            sea = baseHeight;
        } else if (p.type() == com.modscreating.unlimitedspace.core.planets.PlanetType.VOLCANIC) {
            // R2: MAGMA SEA level. The uniform-noise formula assumes a flat height histogram; the
            // real volcanic terrain is centred near baseHeight, so a low coverage left the sea
            // almost empty (measured below-sea share 0.7..21% for the same 0.22..0.35 coverage).
            // A lava line at baseHeight - 5% of the amplitude puts the lowest basins (roughly
            // 12..22% of the surface) under molten rock on every volcanic world.
            sea = baseHeight - 0.05 * amplitude;
        } else {
            // waterCoverage is the fraction of terrain below sea level; solving
            // for a uniform noise span gives the basin-flooding model.
            double lo = baseHeight - amplitude;
            double hi = baseHeight + amplitude;
            sea = baseHeight + amplitude * (2.0 * coverage - 1.0);
            if (sea < lo) sea = lo;
            if (sea > hi) sea = hi;
        }

        double coastal = Math.max(0.0, Math.min(1.0, (coverage - 0.3) / 0.7));
        long riverSeed = Seeds.derive(planetSeed, "us.water.rivers");
        boolean rivers = hasWater && riverSeed % 3 != 0 && coverage < 0.95;

        return new PlanetWaterProfile(coverage, sea, coastal, rivers,
                hasWater ? FluidProfile.WATER : FluidProfile.NONE);
    }
}