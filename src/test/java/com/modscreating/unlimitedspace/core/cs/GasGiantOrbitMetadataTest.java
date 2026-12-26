package com.modscreating.unlimitedspace.core.cs;

import com.modscreating.unlimitedspace.core.galaxy.Galaxy;
import com.modscreating.unlimitedspace.core.nav.DestinationKind;
import com.modscreating.unlimitedspace.core.nav.DestinationResolver;
import com.modscreating.unlimitedspace.core.nav.ResolvedDestination;
import com.modscreating.unlimitedspace.core.planets.Planet;
import com.modscreating.unlimitedspace.core.stars.StarSystem;
import com.modscreating.unlimitedspace.core.stars.StarSystemId;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Gas giant landing is disabled: the orbit metadata for a gaseous planet must have no edge to
 * a surface destination and must fall back to the real, always-loaded overworld dimension instead
 * of a surface world that is never created. Solid planets keep the existing orbit -> surface
 * contract. Pure domain only.
 */
class GasGiantOrbitMetadataTest {

    private static final long SEED = 777L;
    private static final String NS = "unlimitedspace";

    private record Found(Planet planet, int systemIndex, int objectIndex) {
    }

    private static Found find(boolean gasGiant) {
        Galaxy galaxy = Galaxy.from(SEED);
        for (int s = 0; s < 64; s++) {
            StarSystem system = galaxy.getStarSystem(StarSystemId.of(s));
            int stars = system.stars().size();
            for (int orbit = 0; orbit < system.planetCount(); orbit++) {
                Planet planet = system.getPlanet(orbit);
                if (planet.properties().isGasGiant() == gasGiant) {
                    return new Found(planet, s, stars + orbit);
                }
            }
        }
        throw new AssertionError("no planet with gasGiant=" + gasGiant + " found for seed " + SEED);
    }

    @Test
    void gasGiantOrbitHasNoSurfaceEdgeAndFallsBackToOverworld() {
        Found gas = find(true);
        ProceduralRocketAccessibleDimension orbit =
                ProceduralRocketAccessibleDimensionFactory.planetOrbit(gas.planet(), NS);
        String surfaceKey = NS + ":planet/" + gas.planet().id().code() + "/surface";
        assertEquals(NS + ":planet/" + gas.planet().id().code() + "/orbit", orbit.key());
        assertEquals(0.0, orbit.gravity(), 1e-9, "gas giant orbit stays zero-gravity");
        assertEquals(64, orbit.arrivalHeight(), "gas giant orbit keeps CS orbit arrival");
        assertEquals("minecraft:overworld", orbit.orbitedBody(),
                "gas giant orbit falls back to the always-loaded overworld, never a non-existent surface");
        assertFalse(orbit.adjacentDimensions().containsKey(surfaceKey),
                "gas giant orbit must not offer a landing edge to its surface");
        assertTrue(orbit.adjacentDimensions().containsKey("minecraft:overworld"),
                "gas giant orbit keeps a route back to the overworld");
    }

    @Test
    void solidPlanetOrbitStillFallsToItsOwnSurface() {
        Found solid = find(false);
        ProceduralRocketAccessibleDimension orbit =
                ProceduralRocketAccessibleDimensionFactory.planetOrbit(solid.planet(), NS);
        String surfaceKey = NS + ":planet/" + solid.planet().id().code() + "/surface";
        assertEquals(surfaceKey, orbit.orbitedBody(), "solid planet orbit still falls to its surface");
        assertTrue(orbit.adjacentDimensions().containsKey(surfaceKey),
                "solid planet orbit still links to its own surface");
    }

    @Test
    void gasGiantSurfaceAndOrbitStillResolveInTheDomain() {
        Found gas = find(true);
        Galaxy galaxy = Galaxy.from(SEED);
        ResolvedDestination surface =
                DestinationResolver.resolve(galaxy, gas.systemIndex(), gas.objectIndex(), 0);
        ResolvedDestination orbit =
                DestinationResolver.resolve(galaxy, gas.systemIndex(), gas.objectIndex(), 1);
        assertTrue(surface.ok(), "surface destination still resolves in the pure domain");
        assertEquals(DestinationKind.PLANET_SURFACE, surface.destinationKind());
        assertNotNull(surface.planet());
        assertTrue(surface.planet().properties().isGasGiant(), "surface target is gaseous");
        assertTrue(orbit.ok(), "orbit destination resolves");
        assertEquals(DestinationKind.PLANET_ORBIT, orbit.destinationKind(),
                "orbiting a gas giant stays a valid destination");
    }
}
