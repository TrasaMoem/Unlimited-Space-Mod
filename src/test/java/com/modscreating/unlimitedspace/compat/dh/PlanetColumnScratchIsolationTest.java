package com.modscreating.unlimitedspace.compat.dh;

import com.modscreating.unlimitedspace.core.galaxy.CelestialObject;
import com.modscreating.unlimitedspace.core.galaxy.Galaxy;
import com.modscreating.unlimitedspace.core.galaxy.ObjectKind;
import com.modscreating.unlimitedspace.core.planets.Planet;
import com.modscreating.unlimitedspace.core.worldgen.PlanetWorldgenProfile;
import com.modscreating.unlimitedspace.core.worldgen.admissibility.PlanetAdmissibility;
import com.modscreating.unlimitedspace.core.worldgen.biome.BiomeMaskField;
import com.modscreating.unlimitedspace.core.worldgen.biome.V3ColumnSampler;
import com.modscreating.unlimitedspace.core.worldgen.biome.WorldgenColumnSample;
import com.modscreating.unlimitedspace.core.worldgen.climate.ClimateField;
import com.modscreating.unlimitedspace.core.worldgen.terrain.TerrainShaper;
import com.modscreating.unlimitedspace.core.worldgen.terrain.WindDirectionField;
import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Pure-domain probe for the Distant Horizons "out.provinceShares is null" failure.
 *
 * <p>Root cause: {@code PlanetColumnResolver} sampled into {@code PlanetChunkGenerator.columnSample},
 * the generator's shared scratch. Chunk-generation threads reuse that instance and call
 * {@code reset()} concurrently, which nulls {@code provinceShares} between the null check and the
 * {@code .length} read in {@code V3ColumnSampler.sampleGeology}. This test reproduces the failure
 * on a shared scratch and verifies that a resolver-owned {@link WorldgenColumnSample} is immune.
 */
class PlanetColumnScratchIsolationTest {

    private static final long WORLD_SEED = 19234L;

    @Test
    void sharedColumnScratchRacesButDedicatedScratchIsImmune() throws Exception {
        V3ColumnSampler sampler = buildSampler();
        assertNotNull(sampler, "no planet with geology found for probe");

        // 1. Shared scratch: another thread resetting the shared sample reproduces the NPE.
        WorldgenColumnSample shared = new WorldgenColumnSample();
        AtomicBoolean stop = new AtomicBoolean(false);
        Thread resetter = new Thread(() -> {
            int n = 0;
            while (!stop.get()) {
                shared.reset(1000 + n, -1000 - n);
                n++;
            }
        }, "probe-shared-reset");
        resetter.setDaemon(true);
        resetter.start();
        Throwable raceFailure = null;
        try {
            for (int i = 0; i < 200_000 && raceFailure == null; i++) {
                try {
                    sampler.sampleColumn(-320 + (i & 7), i & 7, shared);
                } catch (Throwable t) {
                    raceFailure = t;
                }
            }
        } finally {
            stop.set(true);
            resetter.join(2000);
        }
        assertNotNull(raceFailure, "expected the shared-scratch race to reproduce");
        assertTrue(String.valueOf(raceFailure).contains("provinceShares"),
                "expected the provinceShares NPE, got: " + raceFailure);

        // 2. Dedicated scratch (what PlanetColumnResolver now owns): immune to the shared reset.
        WorldgenColumnSample dedicated = new WorldgenColumnSample();
        AtomicBoolean stop2 = new AtomicBoolean(false);
        AtomicReference<Throwable> hammerError = new AtomicReference<>();
        Thread sharedResetter = new Thread(() -> {
            try {
                int n = 0;
                while (!stop2.get()) {
                    shared.reset(2000 + n, -2000 - n);
                    n++;
                }
            } catch (Throwable t) {
                hammerError.set(t);
            }
        }, "probe-shared-reset-2");
        sharedResetter.setDaemon(true);
        sharedResetter.start();
        try {
            for (int i = 0; i < 20_000; i++) {
                sampler.sampleColumn(-320 + (i & 7), i & 7, dedicated);
                assertNotNull(dedicated.provinceShares);
            }
        } finally {
            stop2.set(true);
            sharedResetter.join(2000);
        }
        assertFalse(hammerError.get() != null, "shared resetter failed: " + hammerError.get());
    }

    private static V3ColumnSampler buildSampler() {
        Galaxy galaxy = Galaxy.from(WORLD_SEED);
        for (int system = 0; system < 12; system++) {
            if (!galaxy.exists(system)) {
                continue;
            }
            var sys = galaxy.getStarSystem(galaxy.systemId(system));
            for (CelestialObject obj : sys.canonicalCelestialObjects()) {
                if (obj.kind() != ObjectKind.PLANET) {
                    continue;
                }
                Planet planet = obj.planet();
                PlanetWorldgenProfile profile = PlanetWorldgenProfile.from(planet.id(), WORLD_SEED);
                if (profile.geology() == null || profile.geology().physical() == null) {
                    continue;
                }
                var phys = profile.geology().physical();
                var provinces = profile.geology().provinces();
                var climate = profile.geology().climate();
                TerrainShaper shaper = TerrainShaper.create(null, profile.planetSeed(), phys, provinces,
                        profile.geology().terrainSignature(), profile.baseHeight(), profile.amplitude(),
                        null, profile.geology().geography(), climate);
                if (shaper == null) {
                    continue;
                }
                var character = shaper.character();
                ClimateField climateField = new ClimateField(climate, character,
                        new WindDirectionField(profile.planetSeed()));
                BiomeMaskField biomeField = new BiomeMaskField(character, climateField,
                        BiomeMaskField.candidatesFor(
                                PlanetAdmissibility.of(phys, profile.properties().surface()),
                                profile.properties().surface()));
                return new V3ColumnSampler(shaper, climateField, biomeField, provinces);
            }
        }
        return null;
    }
}
