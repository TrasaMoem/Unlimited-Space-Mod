package com.modscreating.unlimitedspace.tools;

import com.modscreating.unlimitedspace.core.galaxy.CelestialObject;
import com.modscreating.unlimitedspace.core.galaxy.Galaxy;
import com.modscreating.unlimitedspace.core.galaxy.ObjectKind;
import com.modscreating.unlimitedspace.core.planets.Planet;
import com.modscreating.unlimitedspace.core.worldgen.PlanetWorldgenProfile;
import com.modscreating.unlimitedspace.core.worldgen.biome.V3ColumnSampler;
import com.modscreating.unlimitedspace.core.worldgen.biome.WorldgenColumnSample;
import com.modscreating.unlimitedspace.core.worldgen.geology.PlanetGeologyProfile;
import com.modscreating.unlimitedspace.core.worldgen.geology.GeologicalProvince;
import com.modscreating.unlimitedspace.core.worldgen.geology.GeologicalProvinceContext;
import com.modscreating.unlimitedspace.core.worldgen.geography.MacroSample;
import com.modscreating.unlimitedspace.core.worldgen.materials.MaterialRole;
import com.modscreating.unlimitedspace.core.worldgen.materials.MaterialVariantField;
import com.modscreating.unlimitedspace.core.worldgen.materials.MaterialZoneMap;
import com.modscreating.unlimitedspace.core.worldgen.materials.PlanetMaterial;
import com.modscreating.unlimitedspace.core.worldgen.materials.PlanetMaterialRoleSelector;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * ACT-3 B2 - THE CAUSE OF THE MOTTLE, printed as numbers.
 *
 * <p>The brief's hypothesis was "col.materialRole alternates on neighbouring columns". The mottle
 * audit (FamilyAudit, 1-block transects) showed the WORST real windows have a CONSTANT role: the
 * alternating pair shares one role (VOLCANIC blackstone/tuff, DESERT red_sand/sand, OCEANIC
 * clay/gravel). This diagnostic prints, for those exact windows, the channel values and the
 * per-candidate weights the decision is made from - through {@link MaterialVariantField#explain},
 * which calls the same code the hot path calls. No threshold is guessed from the outside.
 */
@Tag("audit")
class Act3MottleCause {

    private static final long SEED = 19234L;

    /**
     * ACT-3 (second pass): the worst windows AFTER the V3.4 warp fix, re-measured by FamilyAudit
     * with {@code WARP_DEPTH_FRACTION = 8.0}. Both currently exceed the <= 10% acceptance, and they
     * do NOT share a cause: the VOLCANIC one is {@code boundaryDither} tongues of ONE block, the
     * ROCKY one alternates between {@code zone.slot} and {@code materialVariant} with no dither
     * entry at all. This diagnostic prints the decision chain for both.
     */
    private static final String[][] WINDOWS = {
            {"VOLCANIC_system_0000_planet_00", "-900", "148"},
            {"ROCKY_system_0002_planet_01", "-300", "20"},
    };

    @Test
    void theCauseOfTheWorstWindowsIsPrinted() {
        Map<String, PlanetWorldgenProfile> profiles = profiles();
        for (String[] w : WINDOWS) {
            PlanetWorldgenProfile profile = profiles.get(w[0]);
            if (profile == null) {
                System.out.println("[CAUSE] " + w[0] + " not found in 24 systems");
                continue;
            }
            V3ColumnSampler sampler = FinalWorldgenPackage.samplerFor(profile);
            PlanetGeologyProfile g = profile.geology();
            Map<MaterialRole, MaterialVariantField> variants = new LinkedHashMap<>();
            for (MaterialRole role : MaterialRole.values()) {
                MaterialVariantField f = MaterialVariantField.forRole(g.physical(), role,
                        profile.materialSeed(), g.palette().materialFor(role));
                if (f != null && f.size() > 0) variants.put(role, f);
            }
            int z = Integer.parseInt(w[1]);
            int x0 = Integer.parseInt(w[2]);
            WorldgenColumnSample col = new WorldgenColumnSample();
            System.out.println("[CAUSE] === " + w[0] + " z=" + z + " x=" + x0 + ".." + (x0 + 20));
            for (int x = x0; x <= x0 + 20; x++) {
                sampler.sampleColumn(x, z, col);
                MaterialRole role = col.materialRole;
                MaterialVariantField field = variants.get(role);
                String mat = "?";
                if (field != null) {
                    PlanetMaterial m = field.variant(col, x, z);
                    mat = m == null ? "null" : m.id();
                }
                // ---- the FULL chain, in the generator's own order, with the branch each stage took
                GeologicalProvinceContext ctx = provinceContextOf(g, x, z);
                GeologicalProvince prov = ctx == null ? GeologicalProvince.PLAINS : ctx.province();
                int zone = PlanetMaterialRoleSelector.zoneAt(g.colorTheme(),
                        ctx == null ? 0.0 : ctx.confidence(), col.surfaceCategory,
                        profile.materialSeed(), x, z, 1.0 - macroAt(g, x, z));
                boolean ditherFires = col.runnerUpShare01 > 0.0 && col.runnerUpMaterialRole != null
                        && col.dither01 < col.runnerUpShare01;
                System.out.println("[CAUSE] x=" + x + " prov=" + prov
                        + " zone=" + zone
                        + " role=" + role
                        + " mat=" + mat
                        + " microFacies=" + f(MaterialZoneMap.microFacies01(profile.materialSeed(), x, z))
                        + " dither=" + f(col.dither01)
                        + " ruShare=" + f(col.runnerUpShare01)
                        + " ruRole=" + col.runnerUpMaterialRole
                        + " ditherFires=" + ditherFires
                        + " | " + (field == null ? "-" : field.explain(col, x, z)));
            }
        }
    }

    private static String f(double v) {
        return String.format(java.util.Locale.ROOT, "%.3f", v);
    }

    /** The same province pick FamilyAudit / the generator make: the heaviest weight wins. */
    private static GeologicalProvinceContext provinceContextOf(PlanetGeologyProfile g, int x, int z) {
        double[] w = g.provinces().weightsAt(x, z, new double[g.provinces().weights().size()]);
        int best = 0;
        for (int i = 1; i < w.length; i++) {
            if (w[i] > w[best]) best = i;
        }
        return new GeologicalProvinceContext(g.provinces().weights().get(best).province(),
                w, g.provinces().weights(), g.physical());
    }

    /** The macro boundary proximity, exactly as the generator's own call passes it. */
    private static double macroAt(PlanetGeologyProfile g, int x, int z) {
        MacroSample macro = new MacroSample();
        g.geography().sample(x, z, macro);
        return macro.transitionWeight;
    }

    private static Map<String, PlanetWorldgenProfile> profiles() {
        Galaxy galaxy = Galaxy.from(SEED);
        Map<String, PlanetWorldgenProfile> out = new LinkedHashMap<>();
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
                PlanetWorldgenProfile profile = PlanetWorldgenProfile.from(planet.id(), SEED);
                if (profile.geology() == null || profile.geology().physical() == null) {
                    continue;
                }
                V3ColumnSampler sampler = FinalWorldgenPackage.samplerFor(profile);
                if (sampler == null) {
                    continue;
                }
                Map<String, Integer> counts = new java.util.TreeMap<>();
                WorldgenColumnSample col = new WorldgenColumnSample();
                for (int iz = -10; iz < 10; iz++) {
                    for (int ix = -10; ix < 10; ix++) {
                        sampler.sampleColumn(ix * 96, iz * 96, col);
                        if (col.biome != null) {
                            counts.merge(col.biome.id(), 1, Integer::sum);
                        }
                    }
                }
                String family = FinalWorldgenPackage.familyFor(profile, dominant(counts));
                if (family != null) {
                    out.putIfAbsent(family + "_" + planet.id().code(), profile);
                }
            }
        }
        return out;
    }

    private static String dominant(Map<String, Integer> counts) {
        String best = null;
        int bestN = 0;
        for (Map.Entry<String, Integer> e : counts.entrySet()) {
            if (e.getValue() > bestN) {
                bestN = e.getValue();
                best = e.getKey();
            }
        }
        return best;
    }
}
