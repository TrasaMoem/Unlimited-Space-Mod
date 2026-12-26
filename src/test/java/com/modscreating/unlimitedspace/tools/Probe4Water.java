package com.modscreating.unlimitedspace.tools;

import com.modscreating.unlimitedspace.core.galaxy.CelestialObject;
import com.modscreating.unlimitedspace.core.galaxy.Galaxy;
import com.modscreating.unlimitedspace.core.galaxy.ObjectKind;
import com.modscreating.unlimitedspace.core.planets.Planet;
import com.modscreating.unlimitedspace.core.planets.PlanetId;
import com.modscreating.unlimitedspace.core.worldgen.PlanetWorldgenProfile;
import com.modscreating.unlimitedspace.core.worldgen.fluids.FluidFamily;
import com.modscreating.unlimitedspace.core.worldgen.fluids.OceanEcology;
import com.modscreating.unlimitedspace.core.worldgen.fluids.WaterPhaseModel;
import com.modscreating.unlimitedspace.core.worldgen.geology.GeologicalProvince;
import com.modscreating.unlimitedspace.core.worldgen.geology.PlanetGeologyProfile;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.Locale;

/**
 * PROG RUN 4 - THE WATER GATE PROBE.
 *
 * <p>Prints the exact chain {@code PlanetChunkGenerator.ensureProfile()} walks to decide whether an
 * ocean world is actually WET: the profile's own {@code hasWater}, the planet-scale
 * {@link WaterPhaseModel.Phase}, the fluid ecology's global family, and the
 * {@link OceanEcology#hasLiquid()} gate. The point is to separate "the terrain is below sea level"
 * (which every previous report measured) from "a water block was actually written".
 */
@Tag("audit")
class Probe4Water {

    private static final long SEED = 19234L;

    @Test
    void printWaterGates() {
        Galaxy galaxy = Galaxy.from(SEED);
        for (int system = 0; system < 20; system++) {
            if (!galaxy.exists(system)) continue;
            var sys = galaxy.getStarSystem(galaxy.systemId(system));
            for (CelestialObject obj : sys.canonicalCelestialObjects()) {
                if (obj.kind() != ObjectKind.PLANET) continue;
                Planet planet = obj.planet();
                PlanetId pid = planet.id();
                PlanetWorldgenProfile p = PlanetWorldgenProfile.from(pid, SEED);
                PlanetGeologyProfile g = p.geology();
                if (g == null || g.physical() == null) continue;
                String code = pid.code();
                if (!code.equals("system_0001_planet_01") && !code.equals("system_0002_planet_00")
                        && !code.equals("system_0013_planet_01")) {
                    continue;
                }
                WaterPhaseModel.Phase phase = WaterPhaseModel.ofProfile(g.physical());
                FluidFamily global = g.fluidEcology() == null
                        ? FluidFamily.NONE : g.fluidEcology().global();
                boolean liquid = OceanEcology.of(g.physical()).hasLiquid();
                boolean hasWater = p.hasWater();
                if (phase.isDry()) hasWater = false;
                if (g.fluidEcology() != null) {
                    if (global == FluidFamily.NONE || phase.isDry()
                            || (!liquid && !phase.isSolid())) {
                        hasWater = false;
                    }
                }
                System.out.println("WATER " + code + " surface=" + g.physical().surface()
                        + " t01=" + String.format(Locale.ROOT, "%.3f", g.physical().temperature())
                        + " hum=" + String.format(Locale.ROOT, "%.3f", g.physical().humidity())
                        + " profile.hasWater=" + p.hasWater()
                        + " phase=" + phase
                        + " globalFamily=" + global
                        + " oceanEcologyHasLiquid=" + liquid
                        + " FINAL_hasWater=" + hasWater
                        + " seaLevel=" + String.format(Locale.ROOT, "%.1f", p.seaLevel())
                        + " waterCoverage=" + String.format(Locale.ROOT, "%.3f",
                                p.properties().waterCoverage()));
                if (g.fluidEcology() != null) {
                    StringBuilder sb = new StringBuilder("  provinces:");
                    for (GeologicalProvince prov : g.provinces().provinces()) {
                        sb.append(' ').append(prov).append('=')
                                .append(g.fluidEcology().familyAt(prov));
                    }
                    System.out.println(sb);
                }
            }
        }
        System.out.println("WATER PROBE DONE");
    }
}
