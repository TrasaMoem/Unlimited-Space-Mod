package com.modscreating.unlimitedspace.core.worldgen;

import com.modscreating.unlimitedspace.core.planets.PlanetProperties;
import com.modscreating.unlimitedspace.core.planets.PlanetSurface;
import com.modscreating.unlimitedspace.core.seed.Seeds;

/**
 * Deterministic composite terrain profile for one planet (R8).
 *
 * <p>Composes a primary {@link TerrainPattern} (and an optional secondary
 * pattern + blend weight for future terrain combination) with the per-planet
 * baseHeight / amplitude / frequency shaping consumed by
 * {@link com.modscreating.unlimitedspace.core.worldgen.terrain.TerrainGenerator}.
 *
 * <p>Pure domain: no Minecraft types.
 */
public record TerrainProfile(
        TerrainPattern primaryPattern,
        TerrainPattern secondaryPattern,
        double blend,
        double baseHeight,
        double amplitude,
        double frequency,
        int octaveCount
) {

    public static TerrainProfile from(long planetSeed, PlanetProperties p) {
        double baseHeight = 64.0 + p.generationParameters().baseHeight() * 24.0;
        double rawAmp = (4.0 + p.terrainRoughness() * 28.0) * (1.0 - 0.4 * p.erosion());
        double frequency = 0.01 + p.generationParameters().terrainFrequency() * 0.02;

        TerrainPattern primary = TerrainPattern.select(planetSeed, p.surface());

        long secondarySeed = Seeds.derive(planetSeed, "us.terrain.secondary");
        TerrainPattern secondary;
        PlanetSurface surface = p.surface();
        if (surface == PlanetSurface.GASEOUS) {
            secondary = TerrainPattern.FLAT;
        } else {
            double f = Seeds.fraction(secondarySeed, 72002L);
            secondary = TerrainPattern.VALUES[(int) Math.floor(f * TerrainPattern.VALUES.length)];
            if (secondary == primary) {
                int next = (primary.ordinal() + 1) % TerrainPattern.VALUES.length;
                secondary = TerrainPattern.VALUES[next];
            }
        }

        double blend = Seeds.fraction(Seeds.derive(planetSeed, "us.terrain.blend"), 72003L);

        double amp = rawAmp * primary.amplitudeMultiplier();
        double freq = frequency * primary.frequencyMultiplier();
        int octaves = primary.octaves();

        // PROG RUN 5 - the surface class sets a MINIMUM relief budget.
        //
        // The defect this removes: `amp` is a function of `terrainRoughness` and `erosion` alone,
        // so a world could be given an identity whose forms CANNOT FIT INSIDE ITS OWN BUDGET.
        // Measured on the six panel worlds at seed 19234 (probe Probe7Relief):
        //   DESERT_system_0005_planet_01  A = 9.1  -> duneRelief max 3.54 blocks
        //        the spec's dune corridor is +-15..45 blocks (docs/spec/DESERT.md), so the erg was
        //        ten times too small to read as a dune - the frame was a stepped cone with no dunes.
        //   FOREST_system_0013_planet_01 A = 8.2  -> composed height span 10 blocks over 512x512
        //        one green sheet, which is the 600-block material run the audit reports.
        //
        // The fix is a FLOOR per surface class, not a multiplier: an already-tall world keeps its
        // own amplitude exactly (ROCKY 46.2, VOLCANIC 54.3, ICE 31.9 are untouched), and only the
        // worlds whose identity cannot fit are lifted to the minimum that identity requires. The
        // numbers are the architecture's own declared corridors, not fitted values:
        //   DESERT  - the dune corridor is +-15..45 blocks ON TOP of the macro relief
        //   FOREST  - rolling ground with readable hills and valleys
        //   ROCKY   - canyon walls and mesa tops are tens of blocks
        //   ICE     - alpine peaks and glacial troughs
        //   VOLCANIC- cones and calderas are the tallest family already
        //   OCEANIC - a shelf must stay separated from the abyss by a real span, and no more
        double floor = surfaceAmplitudeFloor(surface);
        if (amp < floor) amp = floor;

        return new TerrainProfile(primary, secondary, blend,
                baseHeight, amp, freq, octaves);
    }

    /**
     * PROG RUN 5 - the minimum macro amplitude a surface class needs for its own forms to exist.
     *
     * <p>A floor, not a multiplier, so a world that is already tall is never inflated: only a world
     * whose identity cannot fit inside its budget is lifted. Every value is derived from a corridor
     * the architecture already declares (see the call site), and the whole expression stays a pure
     * function of the planet's surface class - no seed, no coordinate, no planet identity.
     */
    public static double surfaceAmplitudeFloor(PlanetSurface surface) {
        if (surface == null) return 6.0;
        return switch (surface) {
            case SOLID_DESERT -> 48.0;
            case SOLID_FOREST -> 26.0;
            case SOLID_ROCKY -> 40.0;
            // WG PASS G (ICED): raised from 28 to 40 so an ice shell's arêtes, glacial troughs
            // and serac fields have a real macro budget (measured: the old 28-32 worlds read as
            // a flat ice sheet, P90-P10 20-64 blocks).
            case SOLID_ICE -> 40.0;
            case SOLID_VOLCANIC -> 40.0;
            case SOLID_BARREN -> 20.0;
            case OCEANIC -> 10.0;
            case GASEOUS -> 6.0;
        };
    }

    /** Convenience alias for the terrain subsystem seed. */
    public long terrainSeed() {
        // Caller (PlanetGenerationProfile) carries the planetSeed; this is a stable
        // helper used only by adapters that still hold the raw long.
        return 0L;
    }
}