package com.modscreating.unlimitedspace.tools;

import com.modscreating.unlimitedspace.core.galaxy.Galaxy;
import com.modscreating.unlimitedspace.core.galaxy.ObjectKind;
import com.modscreating.unlimitedspace.core.planets.PlanetSurface;
import com.modscreating.unlimitedspace.core.worldgen.PlanetWorldgenProfile;
import com.modscreating.unlimitedspace.core.worldgen.biome.V3ColumnSampler;
import com.modscreating.unlimitedspace.core.worldgen.biome.WorldgenColumnSample;
import com.modscreating.unlimitedspace.core.worldgen.materials.MaterialSemanticFamily;
import com.modscreating.unlimitedspace.core.worldgen.materials.MaterialSemantics;
import com.modscreating.unlimitedspace.core.worldgen.materials.MaterialVariantField;
import com.modscreating.unlimitedspace.core.worldgen.materials.PlanetMaterial;
import com.modscreating.unlimitedspace.core.worldgen.profile.PlanetPhysicalProfile;
import com.modscreating.unlimitedspace.core.worldgen.profile.PlanetSurfaceMode;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * ACT-N N1 — THE ROCKY IDENTITY CONTRACT, proven on REAL planet ids of REAL world seeds.
 *
 * <p>The defect this locks down: a rocky world was re-labelled {@code DUNE_ARID} and the UI showed
 * "Desert" for it, because a dune / sediment tendency outranked the planet's own geology. The rule
 * is that the geological identity decides the mode and climate only modulates. These assertions
 * read the SAME authority the chunk generator reads ({@code PlanetSurfaceMode.forProfile}) on the
 * ACT-N seeds 19234 and 19251, so a hand-built fixture cannot satisfy them.
 */
@Tag("worldgen")
class RockyIdentityContractTest {

    /** The two ACT-N seeds whose real rocky worlds are asserted. */
    private static final long[] SEEDS = {19234L, 19251L};

    private static final int SYSTEMS = 8;
    private static final int GRID = 24;
    private static final int STEP = 96;

    @Test
    void everyRockyWorldKeepsItsIdentityAndItsLabel() {
        int rocky = 0;
        for (long seed : SEEDS) {
            Galaxy galaxy = Galaxy.from(seed);
            for (var profile : rockyProfiles(seed, galaxy)) {
                rocky++;
                PlanetPhysicalProfile phys = profile.geology().physical();
                PlanetSurfaceMode mode = PlanetSurfaceMode.forProfile(profile);
                // A rocky world is rocky, or crystal (a crystal body is its own geological identity);
                // it may never become a desert, an ice sheet or a volcanic world.
                assertTrue(mode == PlanetSurfaceMode.SOLID_ROCKY
                                || mode == PlanetSurfaceMode.CRYSTAL,
                        profile.planetId() + " is SOLID_ROCKY but resolved to " + mode
                                + " (seed " + seed + ")");
                assertEquals(mode.displayLabel(), PlanetSurfaceMode.labelForProfile(profile),
                        "the UI label and the worldgen mode must be ONE authority");
                assertTrue(!"Desert".equals(mode.displayLabel()),
                        profile.planetId() + " must never be labelled Desert");
                // The identity-free overload must not disagree with the profile call, otherwise a
                // future caller could resurrect the tendency-only rule through the back door.
                assertEquals(mode, PlanetSurfaceMode.of(profile.properties().surface(), false,
                                phys.temperature01(), phys.humidity(), 0.0, 0.0, 0.0,
                                phys.crystalAbundance(), phys.waterAbundance()),
                        "of(...) and forProfile(...) must not disagree on a real rocky world");
            }
        }
        assertTrue(rocky > 0, "the walk must actually reach rocky worlds of the ACT-N seeds");
    }

    @Test
    void redDustNeverLeadsOnARockyWorld() {
        // The material side of the same identity: a rocky world may CARRY red dust as a local tint,
        // but the LEADING surface family must be a rock family (crystal worlds are excluded — a
        // crystal body legitimately leads with CRYSTALLINE). Measured on the real column pipeline.
        Map<PlanetSurfaceMode, Integer> modes = new EnumMap<>(PlanetSurfaceMode.class);
        int sampled = 0;
        for (long seed : SEEDS) {
            Galaxy galaxy = Galaxy.from(seed);
            for (var profile : rockyProfiles(seed, galaxy)) {
                PlanetPhysicalProfile phys = profile.geology().physical();
                if (phys.crystalAbundance() >= 0.60) {
                    continue;
                }
                V3ColumnSampler sampler = FinalWorldgenPackage.samplerFor(profile);
                if (sampler == null) {
                    continue;
                }
                MaterialVariantField[] tables =
                        MaterialPreviewChannels.tablesFor(phys, profile.planetSeed());
                Map<MaterialSemanticFamily, Integer> counts = new TreeMap<>();
                WorldgenColumnSample col = new WorldgenColumnSample();
                int half = GRID / 2;
                for (int iz = 0; iz < GRID; iz++) {
                    for (int ix = 0; ix < GRID; ix++) {
                        int x = (ix - half) * STEP;
                        int z = (iz - half) * STEP;
                        sampler.sampleColumn(x, z, col);
                        if (col.materialRole == null) {
                            continue;
                        }
                        MaterialVariantField field = tables[col.materialRole.ordinal()];
                        int idx = field.index(col, x, z);
                        if (idx < 0) {
                            continue;
                        }
                        PlanetMaterial m = field.at(idx);
                        counts.merge(MaterialSemantics.familyOf(m), 1, Integer::sum);
                    }
                }
                MaterialSemanticFamily leader = counts.entrySet().stream()
                        .max(Map.Entry.comparingByValue())
                        .map(Map.Entry::getKey).orElse(MaterialSemanticFamily.ROCK);
                modes.merge(PlanetSurfaceMode.forProfile(profile), 1, Integer::sum);
                sampled++;
                assertTrue(MaterialSemantics.isRockFamily(leader),
                        profile.planetId() + " is a rocky world (seed " + seed
                                + ") but its leading surface family is " + leader + " " + counts);
            }
        }
        assertTrue(sampled > 0, "the RED_DUST check must reach at least one rocky world");
        System.out.println("ROCKY WORLDS MEASURED, mode counts: " + modes);
    }

    /** All real SOLID_ROCKY profiles of the first {@link #SYSTEMS} systems of a seed. */
    private static List<PlanetWorldgenProfile> rockyProfiles(long seed, Galaxy galaxy) {
        List<PlanetWorldgenProfile> out = new ArrayList<>();
        for (int system = 0; system < SYSTEMS; system++) {
            if (!galaxy.exists(system)) {
                continue;
            }
            var sys = galaxy.getStarSystem(galaxy.systemId(system));
            for (var obj : sys.canonicalCelestialObjects()) {
                if (obj.kind() != ObjectKind.PLANET) {
                    continue;
                }
                var profile = PlanetWorldgenProfile.from(obj.planet().id(), seed);
                if (profile.properties() == null
                        || profile.properties().surface() != PlanetSurface.SOLID_ROCKY
                        || profile.geology() == null || profile.geology().physical() == null) {
                    continue;
                }
                out.add(profile);
            }
        }
        return out;
    }
}