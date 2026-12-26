package com.modscreating.unlimitedspace.tools;

import com.modscreating.unlimitedspace.core.galaxy.CelestialObject;
import com.modscreating.unlimitedspace.core.galaxy.Galaxy;
import com.modscreating.unlimitedspace.core.galaxy.ObjectKind;
import com.modscreating.unlimitedspace.core.planets.PlanetId;
import com.modscreating.unlimitedspace.core.planets.PlanetSurface;
import com.modscreating.unlimitedspace.core.worldgen.PlanetWorldgenProfile;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/** PROG RUN 5 - what is system_0000_planet_01 at seed 19234, and where are the ROCKY worlds? */
@Tag("audit")
public class Probe9ActNWorld {

    @Test
    void whereIsTheRockyOutlier() {
        long seed = 19234L;
        Galaxy galaxy = Galaxy.from(seed);
        System.out.println("== seed " + seed);
        int rocky = 0;
        for (int system = 0; system < 64; system++) {
            if (!galaxy.exists(system)) continue;
            var sys = galaxy.getStarSystem(galaxy.systemId(system));
            for (CelestialObject obj : sys.canonicalCelestialObjects()) {
                if (obj.kind() != ObjectKind.PLANET) continue;
                PlanetId pid = obj.planet().id();
                PlanetWorldgenProfile profile = PlanetWorldgenProfile.from(pid, seed);
                PlanetSurface s = profile.properties().surface();
                if (pid.code().equals("system_0000_planet_01")) {
                    System.out.println("TARGET " + pid.code() + " surface=" + s);
                }
                if (s == PlanetSurface.SOLID_ROCKY || s == PlanetSurface.SOLID_FOREST) {
                    if (rocky < 12) {
                        System.out.println("  " + pid.code() + " surface=" + s);
                    }
                    rocky++;
                }
            }
        }
        System.out.println("total ROCKY/FOREST planets at seed 19234 = " + rocky);
    }
}
