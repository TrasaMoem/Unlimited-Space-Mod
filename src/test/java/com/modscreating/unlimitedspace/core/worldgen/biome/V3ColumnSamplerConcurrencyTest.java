package com.modscreating.unlimitedspace.core.worldgen.biome;

import com.modscreating.unlimitedspace.core.galaxy.CelestialObject;
import com.modscreating.unlimitedspace.core.galaxy.Galaxy;
import com.modscreating.unlimitedspace.core.galaxy.ObjectKind;
import com.modscreating.unlimitedspace.core.planets.Planet;
import com.modscreating.unlimitedspace.core.worldgen.PlanetWorldgenProfile;
import com.modscreating.unlimitedspace.core.worldgen.admissibility.PlanetAdmissibility;
import com.modscreating.unlimitedspace.core.worldgen.climate.ClimateField;
import com.modscreating.unlimitedspace.core.worldgen.materials.MaterialRole;
import com.modscreating.unlimitedspace.core.worldgen.materials.MaterialVariantField;
import com.modscreating.unlimitedspace.core.worldgen.terrain.TerrainShaper;
import com.modscreating.unlimitedspace.core.worldgen.terrain.WindDirectionField;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Regression test for the worldgen chunk-generation crash:
 * {@code NullPointerException: Cannot store to double array because "out.provinceShares" is null}
 * at {@code V3ColumnSampler.sampleGeology}.
 *
 * <p>One {@link V3ColumnSampler} (and its {@link TerrainShaper}) is shared by every chunk
 * generation worker thread. Before the fix the sampler's scratch buffers (macro sample, shaper
 * scratch, province weights, height memo) were plain instance fields, so concurrent
 * {@code sampleColumn} calls overwrote each other mid-column. The test drives ONE shared sampler
 * from several threads, each with its own {@link WorldgenColumnSample}, and asserts that every
 * result is identical to the single-threaded baseline and that no worker throws.
 *
 * <p>Pure domain: no Minecraft types, so it runs in the fast lane.
 */
class V3ColumnSamplerConcurrencyTest {

    private static final long WORLD_SEED = 19234L;
    private static final int THREADS = 4;
    private static final int ROUNDS = 6;
    private static final int REGION = 8; // 8 x 8 columns per round

    private record Probe(V3ColumnSampler sampler, TerrainShaper shaper, PlanetWorldgenProfile profile) {
    }

    private record Key(int height, double elevation01, double temperature01, double humidity01,
                       double wetness01, double slope, double slopeWide,
                       SurfaceCategoryView surfaceCategory, MaterialRole materialRole,
                       SubBiome subBiome, String biome, int provinceSharesLength,
                       double volcanicShare, double runnerUpShare01, double dither01) {
    }

    private record SurfaceCategoryView(String name) {
    }

    private static Key key(WorldgenColumnSample c) {
        return new Key(c.height, c.elevation01, c.temperature01, c.humidity01, c.wetness01,
                c.slope, c.slopeWide, new SurfaceCategoryView(String.valueOf(c.surfaceCategory)),
                c.materialRole, c.subBiome, c.biome == null ? null : c.biome.id(),
                c.provinceShares == null ? -1 : c.provinceShares.length,
                c.volcanicShare, c.runnerUpShare01, c.dither01);
    }

    @Test
    void concurrentSampleColumnOnSharedSamplerIsThreadSafeAndDeterministic() throws Exception {
        Probe probe = probe();
        assertNotNull(probe, "no planet with geology found for probe");
        V3ColumnSampler sampler = probe.sampler();

        // 1. Single-threaded baseline for a small region.
        Key[][] baseline = new Key[REGION][REGION];
        WorldgenColumnSample one = new WorldgenColumnSample();
        for (int i = 0; i < REGION; i++) {
            for (int j = 0; j < REGION; j++) {
                int x = -320 + i;
                int z = j;
                sampler.sampleColumn(x, z, one);
                assertNotNull(one.provinceShares, "baseline must populate provinceShares");
                baseline[i][j] = key(one);
            }
        }

        // 2. Hammer the SAME sampler from several threads, each with its own sample.
        CountDownLatch start = new CountDownLatch(1);
        AtomicReference<Throwable> failure = new AtomicReference<>();
        List<Thread> threads = new ArrayList<>();
        for (int t = 0; t < THREADS; t++) {
            final int tid = t;
            Thread worker = new Thread(() -> {
                WorldgenColumnSample mine = new WorldgenColumnSample();
                try {
                    start.await();
                    for (int round = 0; round < ROUNDS; round++) {
                        for (int i = 0; i < REGION; i++) {
                            for (int j = 0; j < REGION; j++) {
                                int x = -320 + i;
                                int z = j;
                                sampler.sampleColumn(x, z, mine);
                                if (mine.provinceShares == null) {
                                    throw new AssertionError("worker " + tid
                                            + " observed null provinceShares at " + x + "," + z);
                                }
                                Key expected = baseline[i][j];
                                Key actual = key(mine);
                                if (!expected.equals(actual)) {
                                    throw new AssertionError("worker " + tid
                                            + " diverged at " + x + "," + z
                                            + ": expected " + expected + " got " + actual);
                                }
                            }
                        }
                    }
                } catch (Throwable e) {
                    failure.compareAndSet(null, e);
                }
            }, "wg-sampler-probe-" + tid);
            worker.setDaemon(true);
            threads.add(worker);
            worker.start();
        }
        start.countDown();
        for (Thread worker : threads) {
            worker.join(60_000);
            assertTrue(!worker.isAlive(), "worker did not finish in time");
        }
        assertNull(failure.get(), "concurrent sampling failed: " + failure.get());
    }

    @Test
    void concurrentMaterialVariantIndexOnSharedTableIsDeterministic() throws Exception {
        Probe probe = probe();
        assertNotNull(probe, "no planet with geology found for probe");
        V3ColumnSampler sampler = probe.sampler();
        PlanetWorldgenProfile profile = probe.profile();
        MaterialVariantField field = null;
        for (MaterialRole role : MaterialRole.values()) {
            var mat = profile.geology().palette().materialFor(role);
            if (mat == null) continue;
            MaterialVariantField f = MaterialVariantField.forRole(profile.geology().physical(), role,
                    profile.materialSeed(), mat);
            if (f.size() > 1) {
                field = f;
                break;
            }
        }
        assertNotNull(field, "no multi-variant role found for probe");
        final MaterialVariantField table = field;

        int[][] baseline = new int[REGION][REGION];
        WorldgenColumnSample one = new WorldgenColumnSample();
        for (int i = 0; i < REGION; i++) {
            for (int j = 0; j < REGION; j++) {
                sampler.sampleColumn(-320 + i, j, one);
                baseline[i][j] = table.index(one, -320 + i, j);
            }
        }

        CountDownLatch start = new CountDownLatch(1);
        AtomicReference<Throwable> failure = new AtomicReference<>();
        List<Thread> threads = new ArrayList<>();
        for (int t = 0; t < THREADS; t++) {
            final int tid = t;
            Thread worker = new Thread(() -> {
                WorldgenColumnSample mine = new WorldgenColumnSample();
                try {
                    start.await();
                    for (int round = 0; round < ROUNDS; round++) {
                        for (int i = 0; i < REGION; i++) {
                            for (int j = 0; j < REGION; j++) {
                                sampler.sampleColumn(-320 + i, j, mine);
                                int actual = table.index(mine, -320 + i, j);
                                if (actual != baseline[i][j]) {
                                    throw new AssertionError("worker " + tid + " variant diverged at "
                                            + (-320 + i) + "," + j + ": expected "
                                            + baseline[i][j] + " got " + actual);
                                }
                            }
                        }
                    }
                } catch (Throwable e) {
                    failure.compareAndSet(null, e);
                }
            }, "wg-variant-probe-" + tid);
            worker.setDaemon(true);
            threads.add(worker);
            worker.start();
        }
        start.countDown();
        for (Thread worker : threads) {
            worker.join(60_000);
            assertTrue(!worker.isAlive(), "worker did not finish in time");
        }
        assertNull(failure.get(), "concurrent variant selection failed: " + failure.get());
    }

    private static Probe probe() {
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
                return new Probe(new V3ColumnSampler(shaper, climateField, biomeField, provinces),
                        shaper, profile);
            }
        }
        return null;
    }
}
