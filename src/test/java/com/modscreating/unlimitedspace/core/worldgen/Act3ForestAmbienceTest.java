package com.modscreating.unlimitedspace.core.worldgen;

import com.modscreating.unlimitedspace.core.planets.PlanetSurface;
import com.modscreating.unlimitedspace.core.worldgen.admissibility.PlanetAdmissibility;
import com.modscreating.unlimitedspace.core.worldgen.biome.BiomeCandidate;
import com.modscreating.unlimitedspace.core.worldgen.biome.BiomeMaskField;
import com.modscreating.unlimitedspace.core.worldgen.materials.PlanetBiomeIdentity;
import com.modscreating.unlimitedspace.core.worldgen.materials.PlanetColorTheme;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * ACT-3 C2 — a SOLID_FOREST world may only elect GREEN ambiences.
 *
 * <p>The visible defect: on a forest world the classifier elected {@code rocky_highland} for 100%
 * of its columns, and the candidate → ambience table binds that candidate to the ASHEN theme, whose
 * grass colour is {@code 0x8A7A5A}. The menu said "Forest" and the ground was grey-brown.
 *
 * <p>{@link BiomeMaskField#candidatesFor} now filters the FOREST registry by ambience. The filter
 * lives in the {@code biome} package and therefore cannot import
 * {@code PlanetBiomeIdentity.CANDIDATE_THEMES} (the {@code materials} package already depends on
 * {@code biome}; the reverse import would close a package cycle). This test is the guard that keeps
 * the two statements identical: it re-derives the ASHEN + ALIEN_CRYSTAL set from the real table and
 * asserts the FOREST registry contains none of it.
 */
class Act3ForestAmbienceTest {

    /** The themes whose grass/foliage colour is not a living green. */
    private static boolean nonLiving(PlanetColorTheme theme) {
        return theme == PlanetColorTheme.ASHEN_THEME
                || theme == PlanetColorTheme.ALIEN_CRYSTAL_THEME;
    }

    @Test
    void everyCandidateOfAForestWorldHasALivingAmbience() {
        List<BiomeCandidate> forest = BiomeMaskField.candidatesFor(
                PlanetAdmissibility.PERMISSIVE, PlanetSurface.SOLID_FOREST);

        assertFalse(forest.isEmpty(), "a forest world must keep a non-empty candidate registry");
        List<String> offenders = new ArrayList<>();
        for (BiomeCandidate c : forest) {
            PlanetColorTheme theme = PlanetBiomeIdentity.themeForCandidate(c.id());
            assertNotNull(theme, "candidate " + c.id() + " has no ambience theme");
            if (nonLiving(theme)) {
                offenders.add(c.id() + "->" + theme);
            }
        }
        assertEquals(List.of(), offenders,
                "a SOLID_FOREST world elected a non-living ambience: " + offenders);
    }

    @Test
    void aForestWorldKeepsAGreenCandidate() {
        List<BiomeCandidate> forest = BiomeMaskField.candidatesFor(
                PlanetAdmissibility.PERMISSIVE, PlanetSurface.SOLID_FOREST);
        boolean green = false;
        for (BiomeCandidate c : forest) {
            if (PlanetBiomeIdentity.themeForCandidate(c.id()) == PlanetColorTheme.TEMPERATE_THEME) {
                green = true;
                break;
            }
        }
        assertTrue(green, "a SOLID_FOREST world must be able to elect a TEMPERATE (green) biome, "
                + "candidates were " + forest.stream().map(BiomeCandidate::id).toList());
    }

    /**
     * The exclusion must stay narrow: every other surface keeps the candidate it had, otherwise a
     * "green forest" fix would silently rewrite ROCKY / ICE / DESERT / VOLCANIC worlds.
     */
    @Test
    void nonForestSurfacesStillSeeTheAshenCandidates() {
        for (PlanetSurface s : new PlanetSurface[]{PlanetSurface.SOLID_ROCKY,
                PlanetSurface.SOLID_BARREN, PlanetSurface.SOLID_VOLCANIC}) {
            boolean ashen = false;
            for (BiomeCandidate c : BiomeMaskField.candidatesFor(PlanetAdmissibility.PERMISSIVE, s)) {
                if ("rocky_highland".equals(c.id())) {
                    ashen = true;
                    break;
                }
            }
            assertTrue(ashen, "the ASHEN highland candidate must stay available on " + s);
        }
    }
}
