package com.modscreating.unlimitedspace.core.nav;

import com.modscreating.unlimitedspace.core.galaxy.CelestialObject;
import com.modscreating.unlimitedspace.core.galaxy.Galaxy;
import com.modscreating.unlimitedspace.core.galaxy.ObjectKind;
import com.modscreating.unlimitedspace.core.planets.PlanetType;
import com.modscreating.unlimitedspace.core.stars.StarSystem;
import com.modscreating.unlimitedspace.core.stars.StarSystemId;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * {@code /usp typetest <type>} selection: repeated calls for the same type must cycle through
 * distinct planets of that exact type, and the returned (system, object) pair must address the
 * planet through the canonical celestial-object list the navigation pipeline resolves.
 */
class PlanetTypeLocatorTest {

    private static final long SEED = 42424242L;

    @Test
    void repeatedCallsReturnDistinctPlanetsOfTheRequestedType() {
        Galaxy galaxy = Galaxy.from(SEED);
        Set<String> seen = new HashSet<>();
        for (int i = 0; i < 6; i++) {
            PlanetTypeLocator.PlanetRef ref = PlanetTypeLocator.next(galaxy, PlanetType.ROCKY).orElseThrow();
            assertTrue(seen.add(ref.systemIndex() + "#" + ref.objectIndex()),
                    "repeated typetest calls must not repeat a planet before the visited set resets");
            StarSystem system = galaxy.getStarSystem(StarSystemId.of(ref.systemIndex()));
            CelestialObject object = system.canonicalCelestialObjects().get(ref.objectIndex());
            assertEquals(ObjectKind.PLANET, object.kind());
            assertEquals(PlanetType.ROCKY, object.planet().properties().type());
            assertEquals(object.planet().id().code(), ref.planetId());
        }
    }

    @Test
    void gasGiantLocatorReturnsGasGiantsAndDifferentTypesUseDifferentPools() {
        Galaxy galaxy = Galaxy.from(SEED + 1);
        PlanetTypeLocator.PlanetRef gas = PlanetTypeLocator.next(galaxy, PlanetType.GAS_GIANT).orElseThrow();
        StarSystem gasSystem = galaxy.getStarSystem(StarSystemId.of(gas.systemIndex()));
        CelestialObject gasObject = gasSystem.canonicalCelestialObjects().get(gas.objectIndex());
        assertEquals(PlanetType.GAS_GIANT, gasObject.planet().properties().type());
        assertTrue(gasObject.planet().properties().isGasGiant());

        PlanetTypeLocator.PlanetRef barren = PlanetTypeLocator.next(galaxy, PlanetType.BARREN).orElseThrow();
        StarSystem barrenSystem = galaxy.getStarSystem(StarSystemId.of(barren.systemIndex()));
        CelestialObject barrenObject = barrenSystem.canonicalCelestialObjects().get(barren.objectIndex());
        assertEquals(PlanetType.BARREN, barrenObject.planet().properties().type());
        assertNotEquals(gas.planetId(), barren.planetId());
    }
}
