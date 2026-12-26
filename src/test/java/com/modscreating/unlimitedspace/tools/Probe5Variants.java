package com.modscreating.unlimitedspace.tools;

import com.modscreating.unlimitedspace.core.galaxy.CelestialObject;
import com.modscreating.unlimitedspace.core.galaxy.Galaxy;
import com.modscreating.unlimitedspace.core.galaxy.ObjectKind;
import com.modscreating.unlimitedspace.core.planets.Planet;
import com.modscreating.unlimitedspace.core.planets.PlanetId;
import com.modscreating.unlimitedspace.core.worldgen.PlanetWorldgenProfile;
import com.modscreating.unlimitedspace.core.worldgen.geology.PlanetGeologyProfile;
import com.modscreating.unlimitedspace.core.worldgen.materials.MaterialCatalog;
import com.modscreating.unlimitedspace.core.worldgen.materials.MaterialRole;
import com.modscreating.unlimitedspace.core.worldgen.materials.MaterialSemantics;
import com.modscreating.unlimitedspace.core.worldgen.materials.MaterialVariantField;
import com.modscreating.unlimitedspace.core.worldgen.materials.MaterialVisualRole;
import com.modscreating.unlimitedspace.core.worldgen.materials.PlanetMaterial;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/**
 * PROG RUN 4 - VARIANT TABLE PROBE.
 *
 * <p>{@code FamilyAudit} measures the RESULT (which block each column ended up with). This probe
 * measures the INPUT to that result: for one real world it prints the physical profile and, per
 * material role, the exact candidate table {@link MaterialVariantField} was built from.
 *
 * <p>It exists because "the world paints only 3 materials" has two completely different causes:
 * a table that collapsed to ONE candidate (no spatial choice is possible by construction), or a
 * table with several candidates whose weights are so lopsided that one always wins. The fix is
 * different in each case, so the number has to be read rather than guessed.
 *
 * <p>Tagged {@code audit}. Output is stdout only.
 */
@Tag("audit")
public final class Probe5Variants {

    private static final long SEED = 19234L;

    /** system/planet pairs, exactly as the visual panels name them. */
    private static final String[][] TARGETS = {
            {"FOREST", "system_0013_planet_01"},
            {"ICE", "system_0000_planet_03"},
            {"OCEANIC", "system_0001_planet_01"},
            {"ROCKY", "system_0002_planet_01"},
            {"VOLCANIC", "system_0000_planet_00"},
            {"DESERT", "system_0005_planet_01"},
    };

    private static final MaterialRole[] ROLES = {
            MaterialRole.PRIMARY_SURFACE, MaterialRole.SECONDARY_SURFACE, MaterialRole.MOUNTAIN,
            MaterialRole.SOIL, MaterialRole.SEDIMENT, MaterialRole.ACCENT, MaterialRole.DEEP_STONE,
            MaterialRole.CRYSTAL, MaterialRole.GEOTHERMAL, MaterialRole.CRATER, MaterialRole.RARE,
    };

    @Test
    void printVariantTables() {
        main(new String[0]);
    }
    public static void main(String[] args) {
        Galaxy galaxy = Galaxy.from(SEED);
        Map<String, Planet> planets = index(galaxy);
        for (String[] t : TARGETS) {
            Planet planet = planets.get(t[1]);
            if (planet == null) {
                System.out.println("MISSING " + t[1]);
                continue;
            }
            PlanetWorldgenProfile profile = PlanetWorldgenProfile.from(planet.id(), SEED);
            PlanetGeologyProfile g = profile.geology();
            System.out.println("=== " + t[0] + " " + t[1] + " ===");
            System.out.println(String.format(Locale.ROOT,
                    "surface=%s band=%s temp01=%.4f humidity=%.4f organic=%.4f crystal=%.4f",
                    g.physical().surface(), g.physical().temperatureBand(),
                    g.physical().temperature01(), g.physical().humidity(),
                    g.physical().organicPotential(), g.physical().crystalAbundance()));
            System.out.println("  palette: " + paletteLine(g));
            if (g.colorTheme() != null) {
                StringBuilder th = new StringBuilder();
                th.append("  theme: ").append(g.colorTheme()).append(" dominant=")
                        .append(g.colorTheme().dominantRole()).append(" weights=");
                for (MaterialVisualRole vr : MaterialVisualRole.values()) {
                    th.append(vr).append('=')
                            .append(String.format(Locale.ROOT, "%.2f",
                                    g.colorTheme().weightFor(vr)))
                            .append(g.colorTheme().admits(vr) ? "(ok) " : "(no) ");
                }
                System.out.println(th);
            }
            for (MaterialRole role : ROLES) {
                PlanetMaterial own = g.palette().materialFor(role);
                MaterialVariantField field = MaterialVariantField.forRole(
                        g.physical(), role, profile.materialSeed(), own);
                StringBuilder sb = new StringBuilder();
                sb.append("  ").append(role).append(" own=").append(id(own))
                        .append(" n=").append(field.size()).append(" [");
                for (int i = 0; i < field.size(); i++) {
                    PlanetMaterial m = field.at(i);
                    if (i > 0) sb.append(", ");
                    sb.append(m == null ? "null" : m.id());
                    if (m != null) {
                        sb.append('(').append(MaterialSemantics.familyOf(m)).append(')');
                    }
                }
                sb.append(']');
                System.out.println(sb);
            }
            System.out.println("  visual roles of palette + variants:");
            StringBuilder vr = new StringBuilder();
            for (MaterialRole role : ROLES) {
                PlanetMaterial own = g.palette().materialFor(role);
                if (own == null) continue;
                MaterialVariantField field = MaterialVariantField.forRole(
                        g.physical(), role, profile.materialSeed(), own);
                vr.append("    ").append(role).append(": ");
                for (int i = 0; i < field.size(); i++) {
                    PlanetMaterial m = field.at(i);
                    if (m == null) continue;
                    MaterialVisualRole v = MaterialCatalog.visualRoleOf(m);
                    vr.append(m.id()).append('=').append(v)
                            .append(g.colorTheme() != null && g.colorTheme().admits(v)
                                    ? "+" : "-").append(' ');
                }
                vr.append('\n');
            }
            System.out.print(vr);
            System.out.println();
        }
    }

    private static String paletteLine(PlanetGeologyProfile g) {
        return "primary=" + id(g.palette().primarySurface())
                + " variant=" + id(g.palette().primaryVariant())
                + " secondary=" + id(g.palette().secondarySurface())
                + " mountain=" + id(g.palette().mountain())
                + " accent=" + id(g.palette().accent())
                + " deep=" + id(g.palette().deepStone())
                + " sediment=" + id(g.palette().sediment())
                + " crystal=" + id(g.palette().crystal());
    }

    private static String id(PlanetMaterial m) {
        return m == null ? "-" : m.id();
    }

    private static Map<String, Planet> index(Galaxy galaxy) {
        Map<String, Planet> out = new LinkedHashMap<>();
        for (int system = 0; system < 64; system++) {
            if (!galaxy.exists(system)) continue;
            var sys = galaxy.getStarSystem(galaxy.systemId(system));
            for (CelestialObject obj : sys.canonicalCelestialObjects()) {
                if (obj.kind() != ObjectKind.PLANET) continue;
                Planet p = obj.planet();
                out.put(p.id().code(), p);
            }
        }
        return out;
    }
}
