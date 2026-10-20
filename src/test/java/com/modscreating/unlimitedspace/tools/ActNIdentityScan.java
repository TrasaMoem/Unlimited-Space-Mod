package com.modscreating.unlimitedspace.tools;

import com.modscreating.unlimitedspace.core.galaxy.Galaxy;
import com.modscreating.unlimitedspace.core.galaxy.ObjectKind;
import com.modscreating.unlimitedspace.core.physics.StellarThermalModel;
import com.modscreating.unlimitedspace.core.planets.Planet;
import com.modscreating.unlimitedspace.core.planets.PlanetId;
import com.modscreating.unlimitedspace.core.planets.PlanetSurface;
import com.modscreating.unlimitedspace.core.planets.PlanetType;
import com.modscreating.unlimitedspace.core.worldgen.PlanetWorldgenProfile;
import com.modscreating.unlimitedspace.core.worldgen.character.PlanetCharacter;
import com.modscreating.unlimitedspace.core.worldgen.profile.PlanetPhysicalProfile;
import com.modscreating.unlimitedspace.core.worldgen.profile.PlanetSurfaceMode;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

/**
 * ACT-N N1 harness — ROCKY IDENTITY MAP (diagnostics only, production untouched).
 *
 * <p>Answers, per world seed, the question "does a planet's own geological identity
 * ({@code PlanetType} -> {@code PlanetSurface}) actually decide its worldgen surface
 * mode ({@code PlanetSurfaceMode})?". For every reachable planet of a seed it prints the
 * FULL identity chain, so a divergence cannot hide behind a threshold:
 *
 * <pre>
 * id | type | surface | kelvin | crystal | glacial | dune | volcanic | of() | forProfile() | label
 * </pre>
 *
 * It also prints the aggregated {@code surface -> mode} table, which IS the full map of
 * divergences (a surface with more than one mode means identity is not the authority).
 */
public final class ActNIdentityScan {

    private ActNIdentityScan() {
    }

    /** The seeds ACT-N asks for, in the order the report lists them. */
    public static final long[] SEEDS = {19234L, 19251L, 0L, 403244903253430305L};

    /** How many star systems each seed walk visits. */
    private static final int SYSTEMS = 48;

    public static void main(String[] args) throws IOException {
        File out = new File("run", "actn-identity.txt");
        Files.writeString(out.toPath(), report(SEEDS, SYSTEMS), StandardCharsets.UTF_8);
        System.out.println("ACT-N IDENTITY SCAN: " + out.getAbsolutePath());
    }

    /** Builds the whole report text for the given seeds. */
    public static String report(long[] seeds, int systems) {
        StringBuilder sb = new StringBuilder();
        sb.append("# ACT-N N1 — ROCKY IDENTITY MAP (PlanetType -> PlanetSurface -> PlanetSurfaceMode)\n");
        sb.append("# authority read: PlanetSurfaceMode.of(...) and forProfile(profile) — the SAME two calls\n");
        sb.append("# PlanetChunkGenerator.resolveSurfaceMode delegates to forProfile, so this IS runtime.\n");
        sb.append("# systems per seed: ").append(systems).append('\n');
        for (long seed : seeds) {
            sb.append(walk(seed, systems));
        }
        return sb.toString();
    }

    private static String walk(long worldSeed, int systems) {
        Galaxy galaxy = Galaxy.from(worldSeed);
        List<String> lines = new ArrayList<>();
        Map<String, Map<String, Integer>> table = new TreeMap<>();
        int planets = 0;
        int divergences = 0;
        for (int system = 0; system < systems; system++) {
            if (!galaxy.exists(system)) {
                continue;
            }
            var sys = galaxy.getStarSystem(galaxy.systemId(system));
            for (var obj : sys.canonicalCelestialObjects()) {
                if (obj.kind() != ObjectKind.PLANET) {
                    continue;
                }
                Planet planet = obj.planet();
                PlanetId pid = planet.id();
                PlanetWorldgenProfile profile = PlanetWorldgenProfile.from(pid, worldSeed);
                PlanetSurface surface = profile.properties() == null
                        ? null : profile.properties().surface();
                PlanetType type = profile.properties() == null
                        ? null : profile.properties().type();
                PlanetPhysicalProfile phys = profile.geology() == null
                        ? null : profile.geology().physical();
                if (phys == null) {
                    continue;
                }
                planets++;
                PlanetCharacter ch = new PlanetCharacter(phys);
                double kelvin = StellarThermalModel.denormalizeKelvin(phys.temperature01());
                PlanetSurfaceMode ofMode = PlanetSurfaceMode.of(surface,
                        surface == PlanetSurface.GASEOUS,
                        phys.temperature01(), phys.humidity(),
                        ch.duneWeight(), ch.glacialWeight(), ch.volcanicWeight(),
                        phys.crystalAbundance(), phys.waterAbundance());
                PlanetSurfaceMode profileMode = PlanetSurfaceMode.forProfile(profile);
                String surfaceName = String.valueOf(surface);
                table.computeIfAbsent(surfaceName, k -> new TreeMap<>())
                        .merge(profileMode.name(), 1, Integer::sum);
                boolean matches = expectedMode(surface, phys.crystalAbundance()) == profileMode;
                if (!matches) {
                    divergences++;
                }
                lines.add(String.format(Locale.ROOT,
                        "%-24s type=%-9s surface=%-14s K=%6.1f crystal=%.3f glacial=%.3f "
                                + "dune=%.3f volcanic=%.3f of=%-11s forProfile=%-11s "
                                + "label=%-8s %s",
                        pid.code(), String.valueOf(type), surfaceName, kelvin,
                        phys.crystalAbundance(), ch.glacialWeight(), ch.duneWeight(),
                        ch.volcanicWeight(), ofMode.name(), profileMode.name(),
                        profileMode.displayLabel(), matches ? "OK" : "*** DIVERGENCE ***"));
            }
        }
        StringBuilder sb = new StringBuilder();
        sb.append("\n## seed ").append(worldSeed)
                .append(" — planets=").append(planets)
                .append(" divergences=").append(divergences).append('\n');
        for (String l : lines) {
            sb.append(l).append('\n');
        }
        sb.append("### surface -> mode table (seed ").append(worldSeed).append(")\n");
        for (Map.Entry<String, Map<String, Integer>> e : table.entrySet()) {
            sb.append(String.format(Locale.ROOT, "  %-16s %s%n", e.getKey(), e.getValue()));
        }
        return sb.toString();
    }

    /**
     * The identity mapping the report compares against: a planet's own geological surface
     * decides the mode. SOLID_ROCKY is the ONLY surface allowed two modes, because a crystal
     * body is a geological identity in its own right (documented in PlanetSurfaceMode).
     */
    public static PlanetSurfaceMode expectedMode(PlanetSurface surface, double crystalAbundance) {
        if (surface == null) {
            return PlanetSurfaceMode.SOLID_ROCKY;
        }
        return switch (surface) {
            case SOLID_VOLCANIC -> PlanetSurfaceMode.VOLCANIC;
            case SOLID_DESERT -> PlanetSurfaceMode.DUNE_ARID;
            case SOLID_ICE -> PlanetSurfaceMode.GLACIAL;
            case OCEANIC -> PlanetSurfaceMode.OCEANIC;
            case GASEOUS -> PlanetSurfaceMode.GAS_GIANT;
            case SOLID_ROCKY -> crystalAbundance >= 0.60
                    ? PlanetSurfaceMode.CRYSTAL : PlanetSurfaceMode.SOLID_ROCKY;
            // ACT-2: the two identities split out of SOLID_ROCKY. The audit's expected mode must
            // follow the same authority, otherwise the scan would report a drift that is not one.
            case SOLID_FOREST -> PlanetSurfaceMode.FOREST;
            case SOLID_BARREN -> PlanetSurfaceMode.BARREN;
        };
    }
}
