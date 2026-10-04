package com.modscreating.unlimitedspace.core.worldgen;

import com.modscreating.unlimitedspace.core.planets.PlanetSurface;
import com.modscreating.unlimitedspace.core.worldgen.biome.V3ColumnSampler;
import com.modscreating.unlimitedspace.core.worldgen.biome.WorldgenColumnSample;
import com.modscreating.unlimitedspace.core.worldgen.terrain.TerrainShaper;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * ACT-K K1/ICED: why is glacialRelief identically zero?
 *
 * <p>MEASUREMENT ONLY - touches no production code. Prints, per real ICED world, the planet-level
 * character weights that {@code ElevationField} feeds into {@code GlacierFlowField.sample}, plus the
 * measured share of columns whose {@code glacialRelief} is non-zero. The two gates inside
 * {@code GlacierFlowField} are {@code glacialWeight <= 0.05} and
 * {@code valleyAlign = baseValley * (0.4 + 0.6 * mountainEnv) <= 0.05}; this harness measures the
 * first directly and reports whether the second is the surviving explanation.
 */
@Tag("audit")
class ActKIcedGlacier {

    static final long SEED = 0L;
    static final int GRID = 100;
    static final int STEP = 160;

    private static final List<String> LINES = new ArrayList<>();

    private static void out(String s) {
        LINES.add(s);
        System.out.println("[ACTK] " + s);
    }

    private static String f(double v) {
        return String.format(Locale.ROOT, "%.4f", v);
    }

    @Test
    void icedGlacialChannel() throws IOException {
        LINES.clear();
        out("### ACT-K K1/ICED GLACIAL CHANNEL (measured, seed " + SEED + ")");
        out("grid " + GRID + "x" + GRID + " step " + STEP);
        out("gates in GlacierFlowField.sample: glacialWeight<=0.05 -> 0 ; valleyAlign<=0.05 -> 0");
        out("");

        List<PlanetWorldgenProfile> worlds = new ArrayList<>();
        com.modscreating.unlimitedspace.core.galaxy.Galaxy g =
                com.modscreating.unlimitedspace.core.galaxy.Galaxy.from(SEED);
        for (int system = 0; system < 48 && worlds.size() < 5; system++) {
            if (!g.exists(system)) {
                continue;
            }
            var sys = g.getStarSystem(g.systemId(system));
            for (var obj : sys.canonicalCelestialObjects()) {
                if (worlds.size() >= 5) {
                    break;
                }
                if (obj.kind() != com.modscreating.unlimitedspace.core.galaxy.ObjectKind.PLANET) {
                    continue;
                }
                PlanetWorldgenProfile p = PlanetWorldgenProfile.from(obj.planet().id(), SEED);
                if (p.geology() == null || p.geology().physical() == null) {
                    continue;
                }
                if (p.properties().surface() != PlanetSurface.SOLID_ICE) {
                    continue;
                }
                worlds.add(p);
            }
        }

        for (PlanetWorldgenProfile p : worlds) {
            scan(p);
        }
        flush();
    }

    private static void scan(PlanetWorldgenProfile p) {
        V3ColumnSampler sampler = ActCRealWorlds.samplerFor(p);
        if (sampler == null) {
            out("(seed=" + SEED + ", " + p.planetId().code() + ")  sampler == null -> NOT MEASURED");
            return;
        }
        TerrainShaper sh = TerrainShaper.create(null, p.planetSeed(), p.geology().physical(),
                p.geology().provinces(), p.geology().terrainSignature(), p.baseHeight(),
                p.amplitude(), null, p.geology().geography(), p.geology().climate());
        var w = sh == null ? null : sh.character().weights();

        int n = GRID * GRID;
        int half = GRID / 2;
        int glacialNonZero = 0, glacialGt3 = 0, glacialShareGt0 = 0;
        WorldgenColumnSample col = new WorldgenColumnSample();
        for (int iz = 0; iz < GRID; iz++) {
            for (int ix = 0; ix < GRID; ix++) {
                sampler.sampleColumn((ix - half) * STEP, (iz - half) * STEP, col);
                if (col.glacialRelief != 0.0) {
                    glacialNonZero++;
                }
                if (Math.abs(col.glacialRelief) > 3.0) {
                    glacialGt3++;
                }
                if (col.glacialShare > 0.0) {
                    glacialShareGt0++;
                }
            }
        }
        out("(seed=" + SEED + ", " + p.planetId().code() + ")  surface=" + p.properties().surface());
        out("   PRODUCER  glacialWeight=" + f(w == null ? -1 : w.glacialWeight())
                + "  duneWeight=" + f(w == null ? -1 : w.duneWeight())
                + "  volcanicWeight=" + f(w == null ? -1 : w.volcanicWeight())
                + "  amplitude=" + f(p.amplitude()));
        out("   MEASURED glacialRelief!=0 " + f(100.0 * glacialNonZero / n) + "%"
                + "   |glacialRelief|>3 " + f(100.0 * glacialGt3 / n) + "%"
                + "   glacialShare>0 " + f(100.0 * glacialShareGt0 / n) + "%");
        boolean firstGateKills = w == null || w.glacialWeight() <= 0.05;
        out("   VERDICT   glacialWeight gate " + (firstGateKills ? "KILLS (weight <= 0.05)"
                : "PASSES -> valleyAlign gate is the remaining explanation"));
        out("");
    }

    private static void flush() throws IOException {
        File dir = new File("docs", "diag");
        Files.createDirectories(dir.toPath());
        File f = new File(dir, "actk-K1-iced-glacier.txt");
        Files.write(f.toPath(), LINES, StandardCharsets.UTF_8);
        System.out.println("[ACTK] WRITTEN " + f.getAbsolutePath());
    }
}