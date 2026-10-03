package com.modscreating.unlimitedspace.core.worldgen;

import com.modscreating.unlimitedspace.core.planets.PlanetId;
import com.modscreating.unlimitedspace.core.stars.StarSystemId;
import com.modscreating.unlimitedspace.core.worldgen.biome.V3ColumnSampler;

/**
 * ACT-F F2 — a PUBLIC doorway to the existing package-private {@link ActCRealWorlds} harness, so a
 * measurement that lives OUTSIDE this package (the hydrology gate test) can still drive the REAL
 * production sampler of a REAL world instead of re-deriving the wiring.
 *
 * <p>This adds no production path and no new construction: it only re-exports the two existing
 * methods.
 */
public final class DiagHMeasurementHarnessAccess {

    private DiagHMeasurementHarnessAccess() {
    }

    /** The real production sampler of a real world, built exactly as the chunk generator builds it. */
    public static V3ColumnSampler samplerFor(PlanetWorldgenProfile profile) {
        return ActCRealWorlds.samplerFor(profile);
    }

    /** The real world addressed by (system, orbit) on the given seed. */
    public static PlanetWorldgenProfile profileOf(int system, int orbit, long seed) {
        return ActCRealWorlds.profileOf(system, orbit, seed);
    }
}