package com.modscreating.unlimitedspace.core.worldgen.terrain;

import com.modscreating.unlimitedspace.core.galaxy.CelestialObject;
import com.modscreating.unlimitedspace.core.galaxy.Galaxy;
import com.modscreating.unlimitedspace.core.galaxy.ObjectKind;
import com.modscreating.unlimitedspace.core.planets.PlanetId;
import com.modscreating.unlimitedspace.core.planets.PlanetSurface;
import com.modscreating.unlimitedspace.core.seed.Seeds;
import com.modscreating.unlimitedspace.core.worldgen.PlanetWorldgenProfile;
import com.modscreating.unlimitedspace.core.worldgen.profile.PlanetPhysicalProfile;
import com.modscreating.unlimitedspace.core.worldgen.relief.PlanetReliefProfile;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * ACT-O O1 - WHY IS PEAKS20 ZERO: every existing peak-capable producer, measured on real
 * worlds of the four families that have peaks in their specs (production untouched).
 *
 * <p>PEAKS20 counts strict local maxima >= 20 blocks above their 32-block neighbourhood
 * (TransectMetrics#prominentMaxima); it reads 0 on every measured world (ACT-N N0c). For EACH
 * candidate producer this harness reports the four numbers the brief asks for:
 *
 * <ul>
 *   <li><b>strength</b> - member P90-P10 span and max value in blocks;</li>
 *   <li><b>frequency</b> - share of sampled columns where the member is non-zero;</li>
 *   <li><b>gate</b> - mean gate value that decides whether it fires;</li>
 *   <li><b>prominence</b> - peaks >= 20 blocks the member ALONE would give, plus its MAX
 *       prominence (how close it gets).</li>
 * </ul>
 *
 * <p>Producers: V3 LEVEL 1 mountain layer (MOUNTAIN_PEAK_SHARE) + valley cut, crater and
 * crater-chain members (A*1.4 / A*1.1), the caldera member (A*1.6), the LEVEL 2 cone member
 * (volcanicDeform A*1.6), the crystal spire member, the glacial trough member.
 *
 * <p>MEASUREMENT ONLY. Writes docs/diag/acto-O1-producers.txt.
 */
@Tag("audit")
class ActOPeakProducers {

    private static final long[] SEEDS = {19234L, 19251L, 403244903253430305L};
    private static final PlanetSurface[] FAMS = {PlanetSurface.SOLID_DESERT,
            PlanetSurface.SOLID_ICE, PlanetSurface.SOLID_VOLCANIC, PlanetSurface.SOLID_ROCKY};
    /** The PEAKS20 measurement cell of TransectMetrics: 256-block window, step 4, R=32. */
    private static final int WINDOW = 256;
    private static final int STEP = 4;
    private static final int SIDE = WINDOW / STEP;          // 64 cells per side
    private static final int RADIUS_CELLS = 32 / STEP;      // 8 cells = 32 blocks
    private static final int[][] OFFSETS = {{0, 0}, {1024, -512}, {-1536, 768}};
    private static final int MAX_SYSTEMS = 64;

    /** Member indices in the per-window grids. */
    private static final int M_HEIGHT = 0, M_MOUNTAIN = 1, M_VALLEY = 2, M_CRATER = 3,
            M_CHAIN = 4, M_CALDERA = 5, M_CONE = 6, M_SPIRE = 7, M_GLACIER = 8;
    private static final String[] NAMES = {"final_height", "V3_LEVEL1_mountain", "valley_cut",
            "crater", "crater_chain", "caldera", "L2_cone", "spire", "glacier_trough"};

    private static final List<String> LINES = new ArrayList<>();

    private static void out(String s) {
        LINES.add(s);
        System.out.println("[ACTO] " + s);
    }

    private static String f(double v) {
        return String.format(Locale.ROOT, "%.3f", v);
    }

    private static double clamp01(double v) {
        return v < 0 ? 0 : (v > 1 ? 1 : v);
    }
    private static double p(double[] s, double q) {
        double pos = q * (s.length - 1);
        int lo = (int) Math.floor(pos);
        int hi = Math.min(s.length - 1, lo + 1);
        double fr = pos - lo;
        return s[lo] * (1.0 - fr) + s[hi] * fr;
    }

    private static double span(double[] v) {
        double[] s = v.clone();
        java.util.Arrays.sort(s);
        return p(s, 0.90) - p(s, 0.10);
    }

    private static double maxOf(double[] v) {
        double m = -Double.MAX_VALUE;
        for (double d : v) if (d > m) m = d;
        return m;
    }

    private static double minOf(double[] v) {
        double m = Double.MAX_VALUE;
        for (double d : v) if (d < m) m = d;
        return m;
    }

    private static double nonzeroShare(double[] v) {
        int n = 0;
        for (double d : v) if (Math.abs(d) > 1.0e-9) n++;
        return n / (double) v.length;
    }

    /**
     * ACT-O O1: the PEAKS20 test applied to ONE member's grid (not the composed height).
     * Returns [count of peaks with prominence >= 20, max prominence seen].
     * Same rules as TransectMetrics#prominentMaxima: border cells are not candidates,
     * a tie is not a maximum, prominence = value - lowest in the radius.
     */
    private static double[] prominent(double[] g, int radius, double prominence) {
        long count = 0;
        double best = 0.0;
        for (int iz = radius; iz < SIDE - radius; iz++) {
            for (int ix = radius; ix < SIDE - radius; ix++) {
                int i = iz * SIDE + ix;
                double v = g[i];
                boolean max = true;
                double lowest = Double.MAX_VALUE;
                for (int dz = -radius; dz <= radius && max; dz++) {
                    for (int dx = -radius; dx <= radius; dx++) {
                        if (dx == 0 && dz == 0) continue;
                        double nv = g[(iz + dz) * SIDE + (ix + dx)];
                        if (nv >= v) { max = false; break; }
                        if (nv < lowest) lowest = nv;
                    }
                }
                if (max && lowest != Double.MAX_VALUE) {
                    double prom = v - lowest;
                    if (prom > best) best = prom;
                    if (prom >= prominence) count++;
                }
            }
        }
        return new double[]{count, best};
    }

    private record World(PlanetId id, TerrainShaper shaper, ElevationField elevation,
                         PlanetReliefProfile relief, PlanetPhysicalProfile phys,
                         long planetSeed, long fieldSeed, long elevSeed, double A) {
    }

    private static List<World> worlds(long seed, PlanetSurface fam) {
        List<World> out = new ArrayList<>();
        Galaxy galaxy = Galaxy.from(seed);
        for (int system = 0; system < MAX_SYSTEMS && out.size() < 3; system++) {
            if (!galaxy.exists(system)) continue;
            var sys = galaxy.getStarSystem(galaxy.systemId(system));
            for (CelestialObject obj : sys.canonicalCelestialObjects()) {
                if (obj.kind() != ObjectKind.PLANET || out.size() >= 3) continue;
                PlanetWorldgenProfile profile = PlanetWorldgenProfile.from(obj.planet().id(), seed);
                if (profile.geology() == null || profile.geology().physical() == null) continue;
                if (profile.properties().surface() != fam) continue;
                TerrainShaper shaper = TerrainShaper.create(null, profile.planetSeed(),
                        profile.geology().physical(), profile.geology().provinces(),
                        profile.geology().terrainSignature(), profile.baseHeight(),
                        profile.amplitude(), profile.geology().relief(),
                        profile.geology().geography(), profile.geology().climate());
                if (shaper == null) continue;
                out.add(new World(obj.planet().id(), shaper, shaper.elevationField(),
                        profile.geology().relief(), profile.geology().physical(),
                        profile.planetSeed(),
                        Seeds.derive(profile.planetSeed(), "us.terrain.fields"),
                        Seeds.derive(profile.planetSeed(), "us.elevation.field"),
                        shaper.amplitudeBound()));
            }
        }
        return out;
    }

    /** Evaluate every candidate member at one column into grids[]. */
    private static void sampleColumn(World w, int x, int z, double[][] grids, int i,
                                     double[] gates) {
        TerrainShaperScratch sh = new TerrainShaperScratch();
        ElevationScratch el = new ElevationScratch();
        w.shaper().sampleInto(x, z, sh);
        w.elevation().sampleInto(x, z, el);
        grids[M_HEIGHT][i] = sh.height;

        var sig = w.shaper().signature();
        var grammar = w.shaper().archetype().blended();
        var ctx = w.shaper().provinceContext(x, z);
        var ch = w.shaper().character();
        double A = w.A();
        double ero = ch.profile().erosion();

        // --- V3 LEVEL 1 mountain layer + valley cut (production formulas) ---
        MountainSystemField ms = new MountainSystemField(w.planetSeed());
        double mOut = 0, vOut = 0;
        var relief = w.relief();
        if (relief != null) {
            double widthMul = relief.archetype() == null ? 1.2 : relief.archetype().rangeWidthMul();
            var mo = ms.sample(x, z, relief.mountainCoverage(), ch.weights().alpineWeight(),
                    ch.profile().tectonicActivity(), ero, widthMul);
            mOut = mo.peakRelief() * ElevationField.MOUNTAIN_PEAK_SHARE * A
                    + mo.foothillRelief() * ElevationField.MOUNTAIN_FOOTHILL_SHARE * A;
            double valleyNoise = MountainRangeField.valley(w.elevSeed() + 0x33L, widthMul, x, z);
            vOut = -valleyNoise * ElevationField.VALLEY_SHARE * A * (0.6 + 0.4 * ero);
        }
        grids[M_MOUNTAIN][i] = mOut;
        grids[M_VALLEY][i] = vOut;

        // --- crater members (TerrainShaper: cell 640, A*1.4; chain cell 1280, A*1.1) ---
        double rim = sig == null ? 0.28 : sig.rimStrength();
        double peakMul = sig == null ? 0.20 : sig.centralPeakMul();
        double craterDensity = sig == null ? 0.0
                : clamp01(sig.effectiveCraterDensity() * grammar.craterFrequencyMul());
        double crat = 0.0, chain = 0.0;
        if (craterDensity > 0.0) {
            crat = TerrainFields.craterDeform2(w.fieldSeed() + 0x2A, x, z, 640,
                    craterDensity, A * 1.4, rim, peakMul);
            if (craterDensity > 0.22) {
                chain = TerrainFields.craterChainDeform(w.fieldSeed() + 0x6BL, x, z, 1280,
                        craterDensity, A * 1.1, rim, peakMul);
            }
        }
        grids[M_CRATER][i] = crat;
        grids[M_CHAIN][i] = chain;
        gates[0] += craterDensity;

        // --- caldera member (TerrainShaper: cell 512, A*1.6) ---
        double volcStrength = clamp01((sig == null ? 0.0 : sig.effectiveVolcanicStrength())
                * grammar.volcanicStrengthMul());
        volcStrength = clamp01(volcStrength + (0.5 - 0.5 * volcStrength) * ctx.volcanicIntensity());
        grids[M_CALDERA][i] = volcStrength > 0.0
                ? TerrainFields.volcanicCalderaDeform(w.fieldSeed() + 0x3B, x, z, 512,
                        volcStrength, A * 1.6, rim)
                : 0.0;
        gates[1] += volcStrength;

        // --- LEVEL 2 cone member (ElevationField: cell 512, volcanicWeight, A*1.6) ---
        double vw = ch.weights().volcanicWeight();
        grids[M_CONE][i] = vw > 0.1
                ? TerrainFields.volcanicDeform(w.elevSeed() + 0x44L, x, z, 512, vw, A * 1.6)
                : 0.0;
        gates[2] += vw;

        // --- spire member (TerrainShaper: cell 192, 0.6*cryst, amplitude A) ---
        double cryst = ctx == null ? 0.0 : ctx.crystalIntensity();
        grids[M_SPIRE][i] = TerrainFields.spireField(w.fieldSeed() + 0x5D, x, z, 192,
                0.6 * cryst, A);
        gates[3] += cryst;

        // --- glacial trough (ElevationField LEVEL 2, GLACIER_SHARE, always <= 0) ---
        var glacier = new GlacierFlowField(w.planetSeed());
        double glacialWeight = ch.weights().glacialWeight();
        double coreEnv = 0.0;
        if (relief != null) {
            double widthMul = relief.archetype() == null ? 1.2 : relief.archetype().rangeWidthMul();
            coreEnv = new MountainSystemField(w.planetSeed()).sample(x, z, relief.mountainCoverage(),
                    ch.weights().alpineWeight(), ch.profile().tectonicActivity(), ero,
                    widthMul).coreEnvelope();
        }
        double valleyNoise = relief == null ? 0.0
                : MountainRangeField.valley(w.elevSeed() + 0x33L,
                        relief.archetype() == null ? 1.2 : relief.archetype().rangeWidthMul(), x, z);
        grids[M_GLACIER][i] = glacier.sample(x, z, glacialWeight, coreEnv, valleyNoise,
                A * ElevationField.GLACIER_SHARE).troughCarve();
        gates[4] += glacialWeight;
    }

    @Test
    void whyIsPeaks20Zero() throws IOException {
        LINES.clear();
        out("### ACT-O O1 - WHY IS PEAKS20 ZERO (production untouched)");
        out("windows " + WINDOW + "x" + WINDOW + " step " + STEP + " (same as TransectMetrics), "
                + "prominence radius 32 blocks, threshold 20 blocks");
        out("per member: span P90-P10 / max / nonzero-share / mean-GATE / [peaks>=20, maxProm]");
        out("");

        for (PlanetSurface fam : FAMS) {
            out("== " + fam + " ==");
            for (long seed : SEEDS) {
                for (World w : worlds(seed, fam)) {
                    int n = SIDE * SIDE;
                    int total = n * OFFSETS.length;
                    double[][] grids = new double[9][total];
                    double[] gates = new double[5];
                    double[] peakCount = new double[9];
                    double[] maxProm = new double[9];
                    int samples = 0;
                    for (int wi = 0; wi < OFFSETS.length; wi++) {
                        int[] off = OFFSETS[wi];
                        double[][] win = new double[9][n];
                        int i = 0;
                        for (int iz = 0; iz < SIDE; iz++) {
                            for (int ix = 0; ix < SIDE; ix++) {
                                int x = off[0] + ix * STEP;
                                int z = off[1] + iz * STEP;
                                sampleColumn(w, x, z, win, i, gates);
                                i++;
                                samples++;
                            }
                        }
                        for (int m = 0; m < 9; m++) {
                            double[] pr = prominent(win[m], RADIUS_CELLS, 20.0);
                            peakCount[m] += pr[0];
                            maxProm[m] = Math.max(maxProm[m], pr[1]);
                            System.arraycopy(win[m], 0, grids[m], wi * n, n);
                        }
                    }
                    for (int g = 0; g < gates.length; g++) gates[g] /= samples;

                    out(String.format(Locale.ROOT, "%s seed=%d A=%.1f",
                            w.id().code(), seed, w.A()));
                    for (int m = 0; m < 9; m++) {
                        double[] flat = grids[m];
                        out(String.format(Locale.ROOT,
                                "   %-16s span=%7.2f max=%7.2f nonZero=%6.2f%% peaks20=%3.0f maxProm=%6.2f",
                                NAMES[m], span(flat), maxOf(flat), 100.0 * nonzeroShare(flat),
                                peakCount[m], maxProm[m]));
                    }
                    out(String.format(Locale.ROOT,
                            "   gates: craterDensity=%.4f volcStrength=%.4f volcanicWeight=%.3f "
                                    + "crystalIntensity=%.4f glacialWeight=%.3f",
                            gates[0], gates[1], gates[2], gates[3], gates[4]));
                }
            }
            out("");
        }

        File dir = new File("docs", "diag");
        Files.createDirectories(dir.toPath());
        File file = new File(dir, "acto-O1-producers.txt");
        Files.write(file.toPath(), LINES, StandardCharsets.UTF_8);
        System.out.println("[ACTO] WRITTEN " + file.getAbsolutePath());
        assertTrue(file.isFile() && file.length() > 0, "acto-O1-producers.txt must exist");
    }
}
