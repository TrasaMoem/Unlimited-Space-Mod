package com.modscreating.unlimitedspace.core.worldgen.materials;

import com.modscreating.unlimitedspace.core.planets.PlanetSurface;
import com.modscreating.unlimitedspace.core.worldgen.terrain.SeabedProfile;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * ACT-2 - the semantic contract of the two new identities and of the two new families.
 *
 * <p>Every assertion here is a DEFECT that was measured on a real world
 * ({@code docs/diag/ACT2-FAMILY.md}) and is now structurally impossible, not a preference.
 */
class Act2SemanticContractTest {

    private static MaterialSpec spec(String id) {
        for (MaterialSpec s : MaterialCatalog.all()) {
            if (s.id().equals(id)) return s;
        }
        throw new IllegalStateException("catalogue has no " + id);
    }

    @Test
    void aCementedBedIsNotTheBedrockOfAnyWorld() {
        // The family split itself: calcite / terracotta / sandstone are DEPOSITS, not bedrock.
        assertEquals(MaterialSemanticFamily.SEDIMENTARY_ROCK,
                MaterialSemantics.familyOf(spec("van.calcite")));
        assertEquals(MaterialSemanticFamily.SEDIMENTARY_ROCK,
                MaterialSemantics.familyOf(spec("van.terracotta")));
        assertEquals(MaterialSemanticFamily.SEDIMENTARY_ROCK,
                MaterialSemantics.familyOf(spec("van.sandstone")));
        // ... and a bed is still competent rock where a bed is the answer.
        assertTrue(MaterialSemantics.isRockFamily(MaterialSemanticFamily.SEDIMENTARY_ROCK));
        assertFalse(MaterialSemantics.isBedrock(MaterialSemanticFamily.SEDIMENTARY_ROCK));
    }

    @Test
    void calciteCanNeverBeTheBlanketOfForestBarrenRockyVolcanicOrIce() {
        MaterialSemanticFamily calcite = MaterialSemantics.familyOf(spec("van.calcite"));
        for (PlanetSurface surface : new PlanetSurface[]{
                PlanetSurface.SOLID_FOREST, PlanetSurface.SOLID_ROCKY,
                PlanetSurface.SOLID_VOLCANIC, PlanetSurface.SOLID_ICE}) {
            assertFalse(MaterialSemantics.mayLeadSurface(calcite, surface),
                    "calcite must not be the blanket of " + surface);
            assertFalse(MaterialSemantics.mayLead(calcite, MaterialRole.CRATER, surface),
                    "calcite must not be the crater rock of " + surface);
        }
        // R2 BARREN BADLANDS: Barren now leads with SEDIMENTARY_ROCK (terracotta / sandstone), so
        // the calcite ban is enforced at the MATERIAL level (coherentForSurface by id) instead of
        // by family; the crater role still refuses the SEDIMENTARY_ROCK family outright.
        assertFalse(MaterialRules.coherentForSurface(spec("van.calcite"),
                MaterialRole.PRIMARY_SURFACE, PlanetSurface.SOLID_BARREN),
                "calcite must not be the blanket of SOLID_BARREN");
        assertTrue(MaterialRules.coherentForSurface(spec("van.terracotta"),
                MaterialRole.PRIMARY_SURFACE, PlanetSurface.SOLID_BARREN));
        assertFalse(MaterialSemantics.mayLead(calcite, MaterialRole.CRATER,
                PlanetSurface.SOLID_BARREN));
        // A desert badland bench is exactly where a cemented bed belongs.
        assertTrue(MaterialSemantics.mayLeadSurface(calcite, PlanetSurface.SOLID_DESERT));
    }

    @Test
    void aForestLeadsWithLivingCoverAndNeverWithStone() {
        assertTrue(MaterialSemantics.mayLeadSurface(MaterialSemanticFamily.ORGANIC,
                PlanetSurface.SOLID_FOREST));
        assertFalse(MaterialSemantics.mayLeadSurface(MaterialSemanticFamily.ROCK,
                PlanetSurface.SOLID_FOREST));
        assertFalse(MaterialSemantics.mayLeadSurface(MaterialSemanticFamily.SEDIMENTARY_ROCK,
                PlanetSurface.SOLID_FOREST));
        // Stone is still what a cliff exposes.
        assertTrue(MaterialSemantics.mayLeadMountain(MaterialSemanticFamily.ROCK,
                PlanetSurface.SOLID_FOREST));
    }

    @Test
    void aBarrenWorldHasNoLifeAndIsBadlandsNotStone() {
        // R2 BARREN BADLANDS REWORK: the reference asks for a vegetation-free badlands (cracked
        // clay, scree/gravel, sand dunes, terracotta beds) - so ORGANIC still never leads, while
        // SAND / RED_DUST / SEDIMENTARY_ROCK / SEDIMENT / MARINE_DEPOSIT do, and plain ROCK /
        // DARK_ROCK (grey stone, astral basalt) no longer lead the surface.
        assertFalse(MaterialSemantics.mayLeadSurface(MaterialSemanticFamily.ORGANIC,
                PlanetSurface.SOLID_BARREN));
        assertTrue(MaterialSemantics.mayLeadSurface(MaterialSemanticFamily.SAND,
                PlanetSurface.SOLID_BARREN));
        assertTrue(MaterialSemantics.mayLeadSurface(MaterialSemanticFamily.RED_DUST,
                PlanetSurface.SOLID_BARREN));
        assertTrue(MaterialSemantics.mayLeadSurface(MaterialSemanticFamily.SEDIMENTARY_ROCK,
                PlanetSurface.SOLID_BARREN));
        assertTrue(MaterialSemantics.canHostErg(PlanetSurface.SOLID_BARREN));
        assertFalse(MaterialSemantics.mayLeadSurface(MaterialSemanticFamily.ROCK,
                PlanetSurface.SOLID_BARREN));
        assertFalse(MaterialSemantics.mayLeadSurface(MaterialSemanticFamily.DARK_ROCK,
                PlanetSurface.SOLID_BARREN));
        assertTrue(MaterialSemantics.mayLeadSurface(MaterialSemanticFamily.SEDIMENT,
                PlanetSurface.SOLID_BARREN));
    }

    @Test
    void terrestrialSoilCanNeverLeadAnOceanFloor() {
        assertEquals(MaterialSemanticFamily.ORGANIC,
                MaterialSemantics.familyOf(spec("van.grass")));
        assertEquals(MaterialSemanticFamily.MARINE_DEPOSIT,
                MaterialSemantics.familyOf(spec("van.mud")));
        assertEquals(MaterialSemanticFamily.MARINE_DEPOSIT,
                MaterialSemantics.familyOf(spec("van.clay")));
        // The reported defect: grass / dirt / mycelium on the sea floor.
        assertFalse(MaterialSemantics.mayLeadSurface(MaterialSemanticFamily.ORGANIC,
                PlanetSurface.OCEANIC));
        assertFalse(MaterialSemantics.mayLead(MaterialSemanticFamily.ORGANIC, MaterialRole.SOIL,
                PlanetSurface.OCEANIC));
        // ... while the sea floor's own ooze stays legal.
        assertTrue(MaterialSemantics.mayLeadSurface(MaterialSemanticFamily.MARINE_DEPOSIT,
                PlanetSurface.OCEANIC));
        assertTrue(MaterialSemantics.mayLead(MaterialSemanticFamily.MARINE_DEPOSIT,
                MaterialRole.SOIL, PlanetSurface.OCEANIC));
    }

    @Test
    void anOceanIsAtLeastFifteenBlocksDeepAndLandIsUntouched() {
        int sea = 62;
        // ACT-3 D: the FIRST blocks of water are a SHELF, not a wall. The old assertion demanded
        // >= 15 blocks of water on the very first submerged column, which is exactly the 14-block
        // cliff the user reported; the contract is now "shelf near the shore, minimum depth from
        // SHELF_TERRAIN_DEPTH outward", and the no-cliff property is asserted directly.
        int previous = 0;
        for (int d = 1; d <= 80; d++) {
            int h = sea - d;
            int floor = SeabedProfile.apply(h, sea, PlanetSurface.OCEANIC);
            int depth = sea - floor;
            assertTrue(floor <= h, "the sea floor may never rise above the terrain at d=" + d);
            assertTrue(depth <= Math.max(SeabedProfile.MIN_OCEAN_DEPTH, d * 2),
                    "water column of " + depth + " blocks at d=" + d + " is a cliff");
            if (d >= SeabedProfile.SHELF_TERRAIN_DEPTH) {
                assertTrue(depth >= SeabedProfile.MIN_OCEAN_DEPTH,
                        "open ocean must be at least " + SeabedProfile.MIN_OCEAN_DEPTH
                                + " blocks deep, got " + depth + " at d=" + d);
            } else {
                assertTrue(depth > previous, "the shelf must deepen monotonically at d=" + d);
                assertTrue(depth < SeabedProfile.MIN_OCEAN_DEPTH,
                        "the shelf is the shallow band before the minimum, got " + depth);
            }
            assertTrue(depth - previous <= 3,
                    "depth jumped " + (depth - previous) + " blocks at d=" + d);
            previous = depth;
        }
        // Land is bit-identical.
        assertEquals(sea + 5, SeabedProfile.apply(sea + 5, sea, PlanetSurface.OCEANIC));
        // Every other family is untouched.
        for (PlanetSurface s : new PlanetSurface[]{PlanetSurface.SOLID_FOREST,
                PlanetSurface.SOLID_BARREN, PlanetSurface.SOLID_ROCKY, PlanetSurface.SOLID_DESERT,
                PlanetSurface.SOLID_VOLCANIC, PlanetSurface.SOLID_ICE}) {
            assertEquals(sea - 3, SeabedProfile.apply(sea - 3, sea, s), "touched " + s);
        }
    }
}
