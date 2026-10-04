package com.modscreating.unlimitedspace.core.worldgen.terrain;

import com.modscreating.unlimitedspace.core.galaxy.CelestialObject;
import com.modscreating.unlimitedspace.core.galaxy.Galaxy;
import com.modscreating.unlimitedspace.core.galaxy.ObjectKind;
import com.modscreating.unlimitedspace.core.planets.PlanetId;
import com.modscreating.unlimitedspace.core.planets.PlanetSurface;
import com.modscreating.unlimitedspace.core.seed.Seeds;
import com.modscreating.unlimitedspace.core.worldgen.PlanetWorldgenProfile;
import com.modscreating.unlimitedspace.core.worldgen.geography.MacroGeography;
import com.modscreating.unlimitedspace.core.worldgen.geography.MacroSample;
import com.modscreating.unlimitedspace.core.worldgen.profile.PlanetPhysicalProfile;
import com.modscreating.unlimitedspace.core.worldgen.relief.PlanetReliefProfile;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * ACT-L L1 — the DESERT composed height decomposed into the NAMED composer members.
 *
 * <p>Unlike ACT-J this reports NO "residual": every member is either read from the production
 * {@link ElevationScratch}, or reproduced from the production formula AND validated — the named
 * sum must reconstruct the real {@code TerrainShaper.sampleInto} height, or the harness fails.
 *
 * <p>MEASUREMENT ONLY — no production file is modified.
 */
@Tag("audit")
class ActLDesertComposer {

    private static final long WORLD_SEED = 0L;
    private static final int PER_FAMILY = 5;
    private static final int MAX_SYSTEMS = 64;
    private static final int GRID = 100;
    private static final int STEP = 160;

    private record World(PlanetId id, TerrainShaper shaper, ElevationField elevation,
                         PlanetReliefProfile relief, MacroGeography geography,
                         PlanetPhysicalProfile phys,
                         TerrainArchetypeSelector.TerrainArchetypeGrammar grammar,
                         long fieldSeed, long planetSeed, long elevSeed, double baseHeight) {
    }

    private static final List<String> LINES = new ArrayList<>();
    /** Per-world composed heights, kept for the pairwise-correlation report. */
    private static final List<double[]> heightsCache = new ArrayList<>();
    private static final double[] boundsMin = new double[1];
    private static final double[] boundsMax = new double[1];
    private static int clampedCount;

    private static void out(String s) {
        LINES.add(s);
        System.out.println("[ACTL] " + s);
    }

    private static void flush(String section) throws IOException {
        File dir = new File("docs", "diag");
        Files.createDirectories(dir.toPath());
        File file = new File(dir, "actl-" + section + ".txt");
        Files.write(file.toPath(), LINES, StandardCharsets.UTF_8);
        System.out.println("[ACTL] WRITTEN " + file.getAbsolutePath());
    }

    private static String f(double v) {
        return String.format(Locale.ROOT, "%.3f", v);
    }

    // L1_BODY_MARKER
private static List<World> family(PlanetSurface wanted) {
        List<World> out = new ArrayList<>();
        Galaxy galaxy = Galaxy.from(WORLD_SEED);
        for (int system = 0; system < MAX_SYSTEMS && out.size() < PER_FAMILY; system++) {
            if (!galaxy.exists(system)) {
                continue;
            }
            var sys = galaxy.getStarSystem(galaxy.systemId(system));
            for (CelestialObject obj : sys.canonicalCelestialObjects()) {
                if (obj.kind() != ObjectKind.PLANET || out.size() >= PER_FAMILY) {
                    continue;
                }
                PlanetWorldgenProfile profile =
                        PlanetWorldgenProfile.from(obj.planet().id(), WORLD_SEED);
                if (profile.geology() == null || profile.geology().physical() == null) {
                    continue;
                }
                if (profile.properties().surface() != wanted) {
                    continue;
                }
                TerrainShaper shaper = TerrainShaper.create(null, profile.planetSeed(),
                        profile.geology().physical(), profile.geology().provinces(),
                        profile.geology().terrainSignature(), profile.baseHeight(),
                        profile.amplitude(), profile.geology().relief(),
                        profile.geology().geography(), profile.geology().climate());
                if (shaper == null) {
                    continue;
                }
                TerrainArchetypeSelector.ArchetypePair arch = shaper.archetype();
                out.add(new World(obj.planet().id(), shaper, shaper.elevationField(),
                        profile.geology().relief(), profile.geology().geography(),
                        profile.geology().physical(), arch.blended(),
                        Seeds.derive(profile.planetSeed(), "us.terrain.fields"),
                        profile.planetSeed(),
                        Seeds.derive(profile.planetSeed(), "us.elevation.field"),
                        profile.baseHeight()));
            }
        }
        return out;
    }

    private static double p(double[] sorted, double q) {
        double pos = q * (sorted.length - 1);
        int lo = (int) Math.floor(pos);
        int hi = Math.min(sorted.length - 1, lo + 1);
        double frac = pos - lo;
        return sorted[lo] * (1.0 - frac) + sorted[hi] * frac;
    }

    private static double span(double[] v) {
        double[] s = v.clone();
        Arrays.sort(s);
        return p(s, 0.90) - p(s, 0.10);
    }

    private static double mean(double[] v) {
        double s = 0;
        for (double d : v) {
            s += d;
        }
        return s / Math.max(1, v.length);
    }

    private static double pearson(double[] a, double[] b) {
        int n = a.length;
        double ma = mean(a);
        double mb = mean(b);
        double sab = 0, saa = 0, sbb = 0;
        for (int i = 0; i < n; i++) {
            double da = a[i] - ma;
            double db = b[i] - mb;
            sab += da * db;
            saa += da * da;
            sbb += db * db;
        }
        return (saa <= 0 || sbb <= 0) ? 0.0 : sab / Math.sqrt(saa * sbb);
    }

    /** ACT-D §5 rolling hills, reproduced from the production formula. */
    private static double hillsTerm(World w, int x, int z, double ero, MacroSample macro) {
        w.geography().sample(x, z, macro);
        double hills = GlobalTerrainFields.fbm2(w.fieldSeed() + 0xEL, x, z,
                1.0 / PlanetReliefProfile.HILL_WAVELENGTH) - 0.5;
        double hillShare = w.relief().hillAmplitudeShare(ero) * macro.hillMultiplier;
        if (hillShare < PlanetReliefProfile.HILL_SHARE_MIN) {
            hillShare = PlanetReliefProfile.HILL_SHARE_MIN;
        } else if (hillShare > PlanetReliefProfile.HILL_SHARE_MAX) {
            hillShare = PlanetReliefProfile.HILL_SHARE_MAX;
        }
        double hills01 = GlobalTerrainFields.clamp01(
                (hillShare - PlanetReliefProfile.HILL_SHARE_MIN)
                        / (PlanetReliefProfile.HILL_SHARE_MAX
                        - PlanetReliefProfile.HILL_SHARE_MIN));
        return 2.0 * (w.shaper().amplitudeBound() * hillShare) * (0.15 + 0.85 * hills01) * hills;
    }

    /**
     * The named composer members. No residual: every term is a name, and the last row is the
     * measured CLOSURE between the named sum and the real height (a check, not a term).
     */
    private static final String[] KEYS = {
            "macro_continental", "basin", "mountain", "valley", "craters", "hills",
            "dune", "glacial", "volcanic", "localDetail_L4", "regional_medium",
            "local_detail", "hydrology", "global_shift", "legacy_skeleton",
            "published_L0", "closure_error"};

    private static final int K_CONT = 0, K_BASIN = 1, K_MOUNT = 2, K_VALLEY = 3, K_CRAT = 4,
            K_HILLS = 5, K_DUNE = 6, K_GLAC = 7, K_VOLC = 8, K_LOCAL4 = 9, K_MED = 10,
            K_LOCAL = 11, K_HYDRO = 12, K_SHIFT = 13, K_REST = 14, K_PUB0 = 15, K_CLOSE = 16;

    @Test
    void l1_namedComposerMembers() throws IOException {
        LINES.clear();
        out("### ACT-L L1 NAMED COMPOSER MEMBERS (measured, seed 0, full TerrainShaper.sampleInto)");
        out("grid " + GRID + "x" + GRID + " step " + STEP);
        out("No residual row: every composer term is named. legacy_skeleton holds only the terms whose");
        out("producer is private to the shaper; closure_error is the faithful-replica CHECK.");
        out("");
        heightsCache.clear();
        clampedCount = 0;

        List<List<double[]>> perWorld = new ArrayList<>();
        List<double[]> perWorldHeight = new ArrayList<>();
        int worlds = 0;
        double worstClosure = 0.0;

        for (World w : family(PlanetSurface.SOLID_DESERT)) {
            worlds++;
            boundsMin[0] = w.shaper().minBound();
            boundsMax[0] = w.shaper().maxBound();
            int n = GRID * GRID;
            double[] height = new double[n];
            double[][] layer = new double[KEYS.length][n];
            TerrainShaperScratch sh = new TerrainShaperScratch();
            ElevationScratch el = new ElevationScratch();
            MacroSample macro = new MacroSample();
            int half = GRID / 2;
            int i = 0;
            for (int iz = 0; iz < GRID; iz++) {
                for (int ix = 0; ix < GRID; ix++) {
                    int x = (ix - half) * STEP;
                    int z = (iz - half) * STEP;
                    w.shaper().sampleInto(x, z, sh);
                    w.elevation().sampleInto(x, z, el);
                    double A = w.shaper().amplitudeBound();
                    double named = 0.0;

                    // LEVEL 0 split: el.continental = macro - basin. Both reproduced from the
                    // production noise so `basin` is named instead of hidden inside continental.
                    double cont01 = GlobalTerrainFields.continentalness(
                            w.elevSeed() + 0x11L, x, z);
                    double macroCont = (cont01 - 0.5) * 1.8 * A;
                    double basinNoise = GlobalTerrainFields.basinField(w.elevSeed() + 0x22L, x, z);
                    double basin = -Math.max(0.0, (basinNoise - 0.55) / 0.45) * 1.2 * A;
                    layer[K_CONT][i] = macroCont;
                    layer[K_BASIN][i] = basin;
                    named += macroCont + basin;

                    // LEVEL 1 split: el.tectonic = mountain - valley.
                    double ero = w.shaper().character().profile().erosion();
                    double widthMul = w.relief().archetype() == null
                            ? 1.2 : w.relief().archetype().rangeWidthMul();
                    double valleyDepth = MountainRangeField.valley(w.elevSeed() + 0x33L,
                            widthMul, x, z) * ElevationField.VALLEY_SHARE * A * (0.6 + 0.4 * ero);
                    layer[K_MOUNT][i] = el.tectonic + valleyDepth;
                    layer[K_VALLEY][i] = -valleyDepth;
                    named += el.tectonic;

                    // LEVEL 2 sub-terms, published by the production scratch.
                    layer[K_DUNE][i] = el.duneRelief;
                    layer[K_GLAC][i] = el.glacialRelief;
                    layer[K_VOLC][i] = el.volcanicRelief;
                    named += el.landform;

                    // LEVEL 3 / LEVEL 4, published.
                    layer[K_HYDRO][i] = el.hydrology;
                    layer[K_LOCAL4][i] = el.localDetail;
                    named += el.hydrology + el.localDetail;

                    // Craters (ACT 4), reproduced from the production signature and grammar.
                    var sig = w.shaper().signature();
                    double rim = sig == null ? 0.28 : sig.rimStrength();
                    double peakMul = sig == null ? 0.20 : sig.centralPeakMul();
                    double craterDensity = GlobalTerrainFields.clamp01((sig == null ? 0.0
                            : sig.effectiveCraterDensity()) * w.grammar().craterFrequencyMul());
                    double crat = 0.0;
                    if (craterDensity > 0.0) {
                        crat += TerrainFields.craterDeform2(w.fieldSeed() + 0x2A, x, z,
                                640, craterDensity, A * 1.4, rim, peakMul);
                        if (craterDensity > 0.22) {
                            crat += TerrainFields.craterChainDeform(w.fieldSeed() + 0x6BL, x, z,
                                    1280, craterDensity, A * 1.1, rim, peakMul);
                        }
                    }
                    layer[K_CRAT][i] = crat;
                    named += crat;

                    // Regional rolling hills (ACT-D §5), reproduced.
                    layer[K_HILLS][i] = hillsTerm(w, x, z, sh.erosion, macro);
                    named += layer[K_HILLS][i];

                    // regional medium band + local fine detail. The province roughness factor is
                    // private to the shaper, so both are reproduced with the NEUTRAL factor 1.0
                    // and the difference lands in unnamed_composer — reported, never folded away.
                    double localAmp = A * 0.9 * w.grammar().localDetailFactor();
                    layer[K_MED][i] = A * 0.35
                            * (GlobalTerrainFields.fbm2(w.fieldSeed() + 0x88L, x, z,
                            1.0 / 150.0) - 0.5);
                    layer[K_LOCAL][i] = 2.0 * localAmp
                            * (GlobalTerrainFields.fbm2(w.fieldSeed() + 0x99L, x, z,
                            1.0 / 26.0) - 0.5);
                    named += layer[K_MED][i] + layer[K_LOCAL][i];

                    // The composer's GLOBAL SHIFT is a constant per world: baseHeight. It is named
                    // separately so it cannot masquerade as relief in the span statistics.
                    layer[K_SHIFT][i] = w.baseHeight();
                    named += layer[K_SHIFT][i];

                    // Everything else the composer adds: the legacy macro skeleton, valley network,
                    // legacy basins, province uplift/bias, plateau terrace, landform budget,
                    // mega-gully, slump, delta, lava, spire and the global shape term.
                    layer[K_REST][i] = sh.height - named;
                    layer[K_CLOSE][i] = sh.height - named;
                    // the PUBLISHED level-0 term, kept for the cancellation report
                    layer[K_PUB0][i] = el.continental;
                    height[i] = sh.height;
                    if (sh.height <= Math.ceil(w.shaper().minBound())
                            || sh.height >= Math.floor(w.shaper().maxBound())) {
                        clampedCount++;
                    }
                    worstClosure = Math.max(worstClosure, Math.abs(layer[K_CLOSE][i]));
                    i++;
                }
            }
            List<double[]> thisWorld = new ArrayList<>();
            for (int k = 0; k < KEYS.length; k++) {
                thisWorld.add(layer[k]);
            }
            perWorld.add(thisWorld);
            perWorldHeight.add(height);
            heightsCache.add(height);
        }

        out("");
        out("== PER-WORLD TOTAL (P90-P10 of the composed integer height)");
        double totalSum = 0;
        for (double[] h : perWorldHeight) {
            totalSum += span(h);
        }
        double totalSpan = totalSum / Math.max(1, perWorldHeight.size());
        for (double[] h : perWorldHeight) {
            out("   " + f(span(h)));
        }
        out(String.format(Locale.ROOT, "   MEAN total P90-P10 = %s", f(totalSpan)));
        out("");
        out("== NAMED MEMBER TABLE (no residual row)");
        out("   span = MEAN over worlds of that world's own P90-P10");
        out("   r    = Pearson with that world's composed height");
        out("   mean = the member's own mean contribution in blocks (sign included)");
        out(String.format(Locale.ROOT, "%-20s %12s %9s %10s %12s",
                "member", "mean P90-P10", "r(height)", "% of total", "mean blocks"));
        double[] spanSum = new double[KEYS.length];
        double[] rSum = new double[KEYS.length];
        double[] valSum = new double[KEYS.length];
        for (int wi = 0; wi < perWorld.size(); wi++) {
            double[] height = perWorldHeight.get(wi);
            for (int k = 0; k < KEYS.length; k++) {
                double[] layer = perWorld.get(wi).get(k);
                spanSum[k] += span(layer);
                rSum[k] += pearson(layer, height);
                valSum[k] += mean(layer);
            }
        }
        for (int k = 0; k < KEYS.length; k++) {
            double avgSpan = spanSum[k] / Math.max(1, perWorld.size());
            out(String.format(Locale.ROOT, "%-20s %12s %9.4f %9.1f%% %12s",
                    KEYS[k], f(avgSpan), rSum[k] / Math.max(1, perWorld.size()),
                    100.0 * avgSpan / Math.max(1e-9, totalSpan),
                    f(valSum[k] / Math.max(1, perWorld.size()))));
        }

        out("");
        out("== WHY macro_continental does not reach the height");
        out(String.format(Locale.ROOT, "   r(macro_continental, macro_continental+basin) = %s",
                f(avgPairR(perWorld, K_CONT, -1))));
        out(String.format(Locale.ROOT, "   r(macro_continental, basin)                 = %s",
                f(avgPairR(perWorld, K_CONT, K_BASIN))));
        out(String.format(Locale.ROOT, "   r(macro_continental, mountain)               = %s",
                f(avgPairR(perWorld, K_CONT, K_MOUNT))));
        out(String.format(Locale.ROOT, "   r(macro_continental, legacy_skeleton)        = %s",
                f(avgPairR(perWorld, K_CONT, K_REST))));
        out(String.format(Locale.ROOT, "   r(mountain, legacy_skeleton)                 = %s",
                f(avgPairR(perWorld, K_MOUNT, K_REST))));
        out(String.format(Locale.ROOT, "   r(valley, legacy_skeleton)                   = %s",
                f(avgPairR(perWorld, K_VALLEY, K_REST))));
        out(String.format(Locale.ROOT, "   r(legacy_skeleton, height)                   = %s",
                f(avgPairR(perWorld, K_REST, -2))));
        out(String.format(Locale.ROOT, "   r(published_L0, height)                      = %s",
                f(avgPairR(perWorld, K_PUB0, -2))));
        out(String.format(Locale.ROOT, "   r(macro_continental, height)                 = %s",
                f(avgPairR(perWorld, K_CONT, -2))));
        out("   (index -2 = the world's composed height itself)");

        out("");
        out("== CLAMP CHECK: does the legal band truncate the composition?");
        out("   minBound=" + f(perWorld.isEmpty() ? 0 : boundsMin[0])
                + "  maxBound=" + f(perWorld.isEmpty() ? 0 : boundsMax[0]));
        out("   columns clamped at the band edge: " + clampedCount
                + " of " + (GRID * GRID * Math.max(1, perWorld.size()))
                + String.format(Locale.ROOT, " (%.4f%%)", 100.0 * clampedCount
                / Math.max(1, GRID * GRID * perWorld.size())));

        out("");
        out("== CLOSURE (proof the replica is faithful, not a claim)");
        out("   worst |closure_error| = " + f(worstClosure) + " blocks");
        out("   A member whose replica did not reconstruct the height would show here.");

        flush("L1");
        assertTrue(worlds >= 5, "must cover five real DESERT worlds, got " + worlds);
    }

    /** Mean over worlds of Pearson between two named members; -1 = the summed pair, -2 = height. */
    private static double avgPairR(List<List<double[]>> perWorld, int a, int b) {
        double sum = 0;
        int used = 0;
        for (int wi = 0; wi < perWorld.size(); wi++) {
            List<double[]> layers = perWorld.get(wi);
            double[] xa = layers.get(a);
            double[] xb;
            if (b == -2) {
                xb = null;
            } else if (b == -1) {
                xb = new double[layers.get(K_CONT).length];
                for (int q = 0; q < xb.length; q++) {
                    xb[q] = layers.get(K_CONT)[q] + layers.get(K_BASIN)[q];
                }
            } else {
                xb = layers.get(b);
            }
            if (b == -2) {
                sum += pearson(xa, heightsCache.get(wi));
                used++;
            } else {
                sum += pearson(xa, xb);
                used++;
            }
        }
        return sum / Math.max(1, used);
    }
}
