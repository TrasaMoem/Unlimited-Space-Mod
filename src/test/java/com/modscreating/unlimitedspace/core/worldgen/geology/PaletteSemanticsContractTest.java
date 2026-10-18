package com.modscreating.unlimitedspace.core.worldgen.geology;

import com.modscreating.unlimitedspace.core.galaxy.CelestialObject;
import com.modscreating.unlimitedspace.core.galaxy.Galaxy;
import com.modscreating.unlimitedspace.core.galaxy.ObjectKind;
import com.modscreating.unlimitedspace.core.planets.Planet;
import com.modscreating.unlimitedspace.core.planets.PlanetId;
import com.modscreating.unlimitedspace.core.planets.PlanetSurface;
import com.modscreating.unlimitedspace.core.worldgen.PlanetWorldgenProfile;
import com.modscreating.unlimitedspace.core.worldgen.materials.MaterialRole;
import com.modscreating.unlimitedspace.core.worldgen.materials.MaterialSemantics;
import com.modscreating.unlimitedspace.core.worldgen.materials.PlanetMaterial;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * ACT-Q PHASE B contract: the geological palette may never emit a material its own semantic
 * authority refuses.
 *
 * <p>Measured before the fix ({@code docs/diag/PALETTE-PATHS.md}, seed 19234): a volcanic world's
 * CANYON province resolved to {@code van.calcite}, its PLAINS to {@code us.red_dust}; an ice shell's
 * GLACIAL province to {@code van.calcite} and its PLAINS to {@code van.sand}. The palette was
 * resolved by physical admissibility alone, so the dominant surface of a province could contradict
 * the planet's own language - which is exactly what a player sees.
 *
 * <p>This test is the guard, not the fix: it walks real planets of every family and asserts
 * {@link MaterialSemantics#mayLead} for every role the palette resolves.
 */
@Tag("worldgen")
class PaletteSemanticsContractTest {

    private static final long SEED = 19234L;

    @Test
    void everyResolvedRoleMaterialIsSemanticallyAdmissible() {
        Galaxy galaxy = Galaxy.from(SEED);
        List<String> violations = new ArrayList<>();
        int worlds = 0;
        for (int system = 0; system < 24; system++) {
            if (!galaxy.exists(system)) {
                continue;
            }
            var sys = galaxy.getStarSystem(galaxy.systemId(system));
            for (CelestialObject obj : sys.canonicalCelestialObjects()) {
                if (obj.kind() != ObjectKind.PLANET) {
                    continue;
                }
                Planet planet = obj.planet();
                PlanetId pid = planet.id();
                PlanetWorldgenProfile p = PlanetWorldgenProfile.from(pid, SEED);
                if (p.geology() == null || p.geology().physical() == null) {
                    continue;
                }
                worlds++;
                PlanetSurface surface = p.properties().surface();
                PlanetGeologyPalette pal = p.geology().palette();
                for (MaterialRole role : new MaterialRole[]{
                        MaterialRole.PRIMARY_SURFACE, MaterialRole.SECONDARY_SURFACE,
                        MaterialRole.SOIL, MaterialRole.SEDIMENT, MaterialRole.MOUNTAIN,
                        MaterialRole.GEOTHERMAL, MaterialRole.CRYSTAL}) {
                    PlanetMaterial m = pal.materialFor(role);
                    if (m == null) {
                        continue;
                    }
                    if (!MaterialSemantics.mayLead(MaterialSemantics.familyOf(m), role, surface,
                            p.geology().physical())) {
                        violations.add(pid.code() + " " + surface + " " + role + " -> " + m.id());
                    }
                }
                for (GeologicalProvince province : p.geology().provinces().provinces()) {
                    PlanetMaterial m = pal.surfaceFor(province);
                    if (m == null) {
                        continue;
                    }
                    MaterialRole role = provinceRole(province);
                    if (!MaterialSemantics.mayLead(MaterialSemantics.familyOf(m), role, surface,
                            p.geology().physical())) {
                        violations.add(pid.code() + " " + surface + " province " + province
                                + " -> " + m.id());
                    }
                }
            }
        }
        assertTrue(worlds >= 30, "the scan must cover real worlds, got " + worlds);
        assertTrue(violations.isEmpty(),
                "palette materials outside MaterialSemantics:\n" + String.join("\n", violations));
    }

    /** Mirrors {@link PlanetGeologyPalette} - the role a province's blanket means. */
    private static MaterialRole provinceRole(GeologicalProvince province) {
        return switch (province) {
            case MOUNTAIN -> MaterialRole.MOUNTAIN;
            case CRATER -> MaterialRole.CRATER;
            case CRYSTAL -> MaterialRole.CRYSTAL;
            case GEOTHERMAL -> MaterialRole.GEOTHERMAL;
            case SALT -> MaterialRole.SEDIMENT;
            case CANYON, BASIN -> MaterialRole.SECONDARY_SURFACE;
            case VOLCANIC, GLACIAL, PLAINS -> MaterialRole.PRIMARY_SURFACE;
        };
    }
}
