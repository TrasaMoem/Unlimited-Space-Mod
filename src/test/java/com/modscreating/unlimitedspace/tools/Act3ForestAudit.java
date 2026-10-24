package com.modscreating.unlimitedspace.tools;

import com.modscreating.unlimitedspace.core.galaxy.CelestialObject;
import com.modscreating.unlimitedspace.core.galaxy.Galaxy;
import com.modscreating.unlimitedspace.core.galaxy.ObjectKind;
import com.modscreating.unlimitedspace.core.habitability.HabitabilityAnswer;
import com.modscreating.unlimitedspace.core.habitability.HabitabilityProfile;
import com.modscreating.unlimitedspace.core.habitability.HabitabilityValidator;
import com.modscreating.unlimitedspace.core.habitability.SystemHabitability;
import com.modscreating.unlimitedspace.core.planets.Planet;
import com.modscreating.unlimitedspace.core.planets.PlanetType;
import com.modscreating.unlimitedspace.core.worldgen.PlanetWorldgenProfile;
import com.modscreating.unlimitedspace.core.worldgen.biome.V3ColumnSampler;
import com.modscreating.unlimitedspace.core.worldgen.biome.WorldgenColumnSample;
import com.modscreating.unlimitedspace.core.worldgen.materials.PlanetBiomeIdentity;
import com.modscreating.unlimitedspace.core.worldgen.materials.PlanetColorTheme;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * ACT-3 C - FOREST: does a forest world actually get life, and a GREEN ambience?
 *
 * <p>Two facts have to be separated, because ACT-2 found them to be different authorities:
 * <ol>
 *   <li>{@code LifeState.vegetationPermitted} - the system habitability verdict. Measured before
 *       the fix: a PlanetType.FOREST world that the system pattern did not select was canonically
 *       sterile, so no tree could ever be placed;</li>
 *   <li>the elected BIOME IDENTITY - {@code BiomeMaskField} candidate -> {@code PlanetColorTheme}.
 *       Measured in game: a forest world's ambience was {@code planet_ashen_a} (grey-brown grass),
 *       i.e. the ashen theme, because {@code rocky_highland} won the argmax.</li>
 * </ol>
 *
 * <p>Writes {@code docs/diag/ACT3-FOREST.md}. Tagged {@code audit}.
 */
@Tag("audit")
class Act3ForestAudit {

    private static final long SEED = 19234L;
    private static final int SYSTEMS = 30;

    @Test
    void forestWorldsGetLifeAndAGreenBiome() throws Exception {
        Galaxy galaxy = Galaxy.from(SEED);
        List<String> out = new ArrayList<>();
        List<String> details = new ArrayList<>();
        out.add("# ACT-3 C - FOREST: PlanetType.FOREST worlds over " + SYSTEMS + " systems, seed "
                + SEED);
        out.add("");
        out.add("| system | planet | type | surface | vegetation | dominant biome | theme | "
                + "ambience | biome shares |");
        out.add("|---|---|---|---|---|---|---|---|---|");
        details.add("");
        details.add("## C1 evidence: the physical verdict behind each `vegetation` flag");
        details.add("");
        details.add("| system | planet | T | water | gravity | radiation | atmosphere | pattern "
                + "| selected orbits | physical |");
        details.add("|---|---|---|---|---|---|---|---|---|---|");

        int forestPlanets = 0;
        int forestWithVegetation = 0;
        int forestGreen = 0;
        for (int s = 0; s < SYSTEMS; s++) {
            if (!galaxy.exists(s)) {
                continue;
            }
            var sys = galaxy.getStarSystem(galaxy.systemId(s));
            for (CelestialObject obj : sys.canonicalCelestialObjects()) {
                if (obj.kind() != ObjectKind.PLANET) {
                    continue;
                }
                Planet planet = obj.planet();
                PlanetWorldgenProfile profile = PlanetWorldgenProfile.from(planet.id(), SEED);
                if (profile.properties().type() != PlanetType.FOREST) {
                    continue;
                }
                forestPlanets++;
                boolean veg = profile.life() != null && profile.life().vegetationPermitted();
                if (veg) {
                    forestWithVegetation++;
                }
                V3ColumnSampler sampler = FinalWorldgenPackage.samplerFor(profile);
                Map<String, Integer> counts = new TreeMap<>();
                WorldgenColumnSample col = new WorldgenColumnSample();
                int n = 0;
                if (sampler != null) {
                    for (int iz = -10; iz < 10; iz++) {
                        for (int ix = -10; ix < 10; ix++) {
                            sampler.sampleColumn(ix * 96, iz * 96, col);
                            if (col.biome != null) {
                                counts.merge(col.biome.id(), 1, Integer::sum);
                                n++;
                            }
                        }
                    }
                }
                String dominant = top(counts);
                // The production binding is candidate id -> theme -> identity (PlanetBiomeSource
                // .holderFor). It is reproduced here through the SAME two public calls, so the
                // audit cannot invent a theme the game would not use.
                PlanetColorTheme dominantTheme = PlanetBiomeIdentity.themeForCandidate(dominant);
                PlanetBiomeIdentity identity = dominantTheme == null ? null
                        : PlanetBiomeIdentity.of(dominantTheme, profile.planetSeed());
                String theme = identity == null ? "-" : String.valueOf(identity.theme());
                boolean green = "TEMPERATE_THEME".equals(theme);
                if (green) {
                    forestGreen++;
                }
                StringBuilder shares = new StringBuilder();
                for (Map.Entry<String, Integer> e : sorted(counts)) {
                    if (shares.length() > 0) {
                        shares.append(", ");
                    }
                    shares.append(e.getKey()).append(' ')
                            .append(String.format(Locale.ROOT, "%.0f%%",
                                    100.0 * e.getValue() / Math.max(1, n)));
                }
                out.add("| " + s + " | " + planet.id().code() + " | "
                        + profile.properties().type() + " | " + profile.properties().surface()
                        + " | " + (veg ? "YES" : "no") + " | " + dominant + " | " + theme
                        + " | " + (identity == null ? "-" : identity.path())
                        + " | " + shares + " |");

                // ---- C1 evidence: WHY the verdict is what it is --------------------------------
                // The vegetation flag is `actual` of LifeState, i.e. "the FOREST world won the
                // habitable slot AND passed the canonical physical validation". Printing both
                // halves is the only way to tell a C1 failure from a physics rejection.
                HabitabilityProfile hp = HabitabilityProfile.ofPlanet(profile.properties());
                HabitabilityAnswer answer = HabitabilityValidator.validate(hp);
                var habitability = SystemHabitability.of(sys);
                details.add("| " + s + " | " + planet.id().code()
                        + " | " + String.format(Locale.ROOT, "%.1f", hp.temperatureK()) + " K"
                        + " | " + String.format(Locale.ROOT, "%.3f", hp.waterAvailability())
                        + " | " + String.format(Locale.ROOT, "%.2f", hp.gravityEarthG())
                        + " | " + (hp.radiation01() == null ? "-"
                                : String.format(Locale.ROOT, "%.2f", hp.radiation01()))
                        + " | " + hp.atmosphere()
                        + " | " + habitability.pattern()
                        + " | " + habitability.candidateOrbitIndexes()
                        + " | " + (answer.physicallyHabitable() ? "PASS"
                                : answer.rejections().toString())
                        + " |");
            }
        }
        out.add("");
        out.add("FOREST worlds: " + forestPlanets + "; with vegetation: " + forestWithVegetation
                + "; with a GREEN (temperate) ambience: " + forestGreen);
        out.addAll(details);
        File f = new File("docs/diag/ACT3-FOREST.md");
        Files.createDirectories(f.getParentFile().toPath());
        Files.write(f.toPath(), out, StandardCharsets.UTF_8);
        for (String line : out) {
            System.out.println("[FOREST] " + line);
        }
        assertTrue(f.isFile(), "the forest audit must be written");
    }

    private static List<Map.Entry<String, Integer>> sorted(Map<String, Integer> m) {
        List<Map.Entry<String, Integer>> l = new ArrayList<>(m.entrySet());
        l.sort((a, b) -> b.getValue() - a.getValue());
        return l;
    }

    private static String top(Map<String, Integer> m) {
        List<Map.Entry<String, Integer>> l = sorted(m);
        return l.isEmpty() ? null : l.get(0).getKey();
    }
}
