package com.modscreating.unlimitedspace.core.worldgen.terrain;

import com.modscreating.unlimitedspace.core.galaxy.CelestialObject;
import com.modscreating.unlimitedspace.core.galaxy.Galaxy;
import com.modscreating.unlimitedspace.core.galaxy.ObjectKind;
import com.modscreating.unlimitedspace.core.planets.PlanetId;
import com.modscreating.unlimitedspace.core.planets.PlanetSurface;
import com.modscreating.unlimitedspace.core.worldgen.profile.PlanetPhysicalProfile;
import com.modscreating.unlimitedspace.core.seed.Seeds;
import com.modscreating.unlimitedspace.core.worldgen.PlanetWorldgenProfile;
import com.modscreating.unlimitedspace.core.worldgen.geography.MacroGeography;
import com.modscreating.unlimitedspace.core.worldgen.geography.MacroSample;
import com.modscreating.unlimitedspace.core.worldgen.relief.PlanetReliefProfile;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * ACT-J MEASUREMENT HARNESS — where a DESERT's relief actually goes.
 *
 * <p>Read-only: it changes no production constant and re-implements no terrain engine. The layers
 * are taken from the production decomposition itself — {@code ElevationField.sampleInto} publishes
 * every V3 level into {@link ElevationScratch} — and the one term the composer keeps to itself
 * (the ROLLING HILLS band) is reproduced from the planet's own SINGLE {@code MacroGeography}
 * instance and the production noise, then validated against the residual rather than assumed.
 *
 * <p>The deliverable is a table: P90-P10 of each layer and its correlation with the composed
 * height, on at least five real DESERT worlds of seed 0.
 */
@Tag("worldgen")
@Tag("audit")
class ActJDesertRelief {

    private static final long WORLD_SEED = 0L;
    private static final int PER_FAMILY = 5;
    private static final int MAX_SYSTEMS = 64;
    private static final int GRID = 100;
    private static final int STEP = 160;

    private record World(PlanetId id, TerrainShaper shaper, ElevationField elevation,
                         PlanetReliefProfile relief, MacroGeography geography,
                         PlanetPhysicalProfile phys,
                         long fieldSeed, long planetSeed) {
    }

    private static final List<String> LINES = new ArrayList<>();

    private static void out(String s) {
        LINES.add(s);
        System.out.println("[ACTJ] " + s);
    }

    private static void flush(String section) throws IOException {
        File dir = new File("docs", "diag");
        Files.createDirectories(dir.toPath());
        File file = new File(dir, "actj-" + section + ".txt");
        Files.write(file.toPath(), LINES, StandardCharsets.UTF_8);
        System.out.println("[ACTJ] WRITTEN " + file.getAbsolutePath());
    }

    private static String f(double v) {
        return String.format(Locale.ROOT, "%.3f", v);
    }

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
                out.add(new World(obj.planet().id(), shaper, shaper.elevationField(),
                        profile.geology().relief(), profile.geology().geography(),
                        profile.geology().physical(),
                        Seeds.derive(profile.planetSeed(), "us.terrain.fields"),
                        profile.planetSeed()));
            }
        }
        return out;
    }
// ------------------------------------------------------------------ statistics

    private static double p(double[] sorted, double q) {
        double pos = q * (sorted.length - 1);
        int lo = (int) Math.floor(pos);
        int hi = Math.min(sorted.length - 1, lo + 1);
        double frac = pos - lo;
        return sorted[lo] * (1.0 - frac) + sorted[hi] * frac;
    }

    /** P90-P10 of a sample, without sorting the caller's array. */
    private static double span(double[] v) {
        double[] s = v.clone();
        java.util.Arrays.sort(s);
        return p(s, 0.90) - p(s, 0.10);
    }

    /** Pearson correlation, or 0 when either series is constant. */
    private static double pearson(double[] a, double[] b) {
        int n = a.length;
        double ma = 0;
        double mb = 0;
        for (int i = 0; i < n; i++) {
            ma += a[i];
            mb += b[i];
        }
        ma /= n;
        mb /= n;
        double sab = 0;
        double saa = 0;
        double sbb = 0;
        for (int i = 0; i < n; i++) {
            double da = a[i] - ma;
            double db = b[i] - mb;
            sab += da * db;
            saa += da * da;
            sbb += db * db;
        }
        if (saa <= 0 || sbb <= 0) {
            return 0.0;
        }
        return sab / Math.sqrt(saa * sbb);
    }
// ------------------------------------------------------------------ J0a layer decomposition

    private static final String[] KEYS = {"continental_L0", "tectonic_L1", "landform_L2",
            "hydrology_L3", "localDetail_L4", "dune", "glacial", "volcanic", "hills", "residual"};

    /**
     * J0a — the per-layer decomposition of the composed height on real DESERT worlds.
     *
     * <p>Every V3 level is read from the production {@link ElevationScratch}. The composer's own
     * ROLLING HILLS band is reproduced from the production noise and the planet's SINGLE
     * {@code MacroGeography}; whatever remains after every published and reproduced term is
     * reported as an explicit RESIDUAL rather than folded into a neighbour.
     */
    @Test
    void j0a_layerDecomposition() throws IOException {
        LINES.clear();
        out("### ACT-J J0a LAYER DECOMPOSITION (measured, seed 0, full TerrainShaper.sampleInto)");
        out("grid " + GRID + "x" + GRID + " step " + STEP);
        List<double[]> heights = new ArrayList<>();
        List<List<double[]>> perWorld = new ArrayList<>();
        List<double[]> perWorldHeight = new ArrayList<>();
        int worlds = 0;

        for (World w : family(PlanetSurface.SOLID_DESERT)) {
            worlds++;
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
                    double published = el.continental + el.tectonic + el.landform
                            + el.hydrology + el.localDetail;
                    double hills = hillsTerm(w, x, z, sh.erosion, macro);
                    height[i] = sh.height;
                    layer[0][i] = el.continental;
                    layer[1][i] = el.tectonic;
                    layer[2][i] = el.landform;
                    layer[3][i] = el.hydrology;
                    layer[4][i] = el.localDetail;
                    layer[5][i] = el.duneRelief;
                    layer[6][i] = el.glacialRelief;
                    layer[7][i] = el.volcanicRelief;
                    layer[8][i] = hills;
                    layer[9][i] = sh.height - published - hills;
                    i++;
                }
            }
            heights.add(height);
            List<double[]> thisWorld = new ArrayList<>();
            for (int k = 0; k < KEYS.length; k++) {
                thisWorld.add(layer[k]);
            }
            perWorld.add(thisWorld);
            perWorldHeight.add(height);
        }

        out("");
        out("== PER-WORLD TOTAL (P90-P10 of the composed height)");
        double totalSum = 0;
        for (double[] h : heights) {
            double s = span(h);
            totalSum += s;
            out("   P90-P10=" + f(s));
        }
        double totalSpan = totalSum / Math.max(1, heights.size());
        out(String.format(Locale.ROOT, "   MEAN total P90-P10 = %s", f(totalSpan)));
        int n = GRID * GRID;
        double[] heightMean = new double[n];
        for (double[] h : heights) {
            for (int q = 0; q < n; q++) {
                heightMean[q] += h[q];
            }
        }
        for (int q = 0; q < n; q++) {
            heightMean[q] /= Math.max(1, heights.size());
        }
        out("");
        out("== LAYER TABLE");
        out("   span = MEAN over worlds of that world's own P90-P10 (the same statistic as the");
        out("   total, so the rows are directly comparable). r = Pearson with that world's");
        out("   composed height, averaged over worlds.");
        out(String.format(Locale.ROOT, "%-16s %14s %10s %12s",
                "layer", "mean P90-P10", "r(height)", "% of total"));
        double[] spanSum = new double[KEYS.length];
        double[] rSum = new double[KEYS.length];
        for (int wi = 0; wi < perWorld.size(); wi++) {
            double[] height = perWorldHeight.get(wi);
            for (int k = 0; k < KEYS.length; k++) {
                double[] layer = perWorld.get(wi).get(k);
                spanSum[k] += span(layer);
                rSum[k] += pearson(layer, height);
            }
        }
        for (int k = 0; k < KEYS.length; k++) {
            double s = spanSum[k] / Math.max(1, perWorld.size());
            double r = rSum[k] / Math.max(1, perWorld.size());
            out(String.format(Locale.ROOT, "%-16s %14s %10.4f %11.1f%%",
                    KEYS[k], f(s), r, 100.0 * s / Math.max(1e-9, totalSpan)));
        }
        flush("J0a");
        assertTrue(worlds >= 5, "the decomposition must cover five real DESERT worlds: " + worlds);
    }

    /** The composer's ROLLING HILLS band, reproduced from the production formula. */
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
        double hillAmp = w.shaper().amplitudeBound() * hillShare;
        return 2.0 * hillAmp * (0.15 + 0.85 * hills01) * hills;
    }
// ------------------------------------------------------------------ J0b dune strength gates

    /**
     * J0b — where the dune budget is lost: the five {@code strength} gates, measured per column.
     *
     * <p>Reports, for every gate, the share of columns it suppresses and the mean factor it
     * applies, plus how much of the budget {@code A * DUNE_SHARE} actually reaches the height.
     */
    @Test
    void j0b_duneGateLoss() throws IOException {
        LINES.clear();
        out("### ACT-J J0b DUNE STRENGTH GATES (measured, seed 0)");
        out("budget = A * DUNE_SHARE; every factor below multiplies it before the height sees it.");
        out("");
        out(String.format(Locale.ROOT, "%-26s %8s %9s %10s %10s %10s %10s %10s",
                "world", "A", "budget", "killDW", "killArid", "meanS", "meanSea", "used"));
        double totBudget = 0;
        double totUsed = 0;
        int worlds = 0;
        for (World w : family(PlanetSurface.SOLID_DESERT)) {
            worlds++;
            int n = GRID * GRID;
            long killDW = 0;
            long killArid = 0;
            long killStrength = 0;
            double sumStrength = 0;
            double sumSea = 0;
            double sumAbs = 0;
            TerrainShaperScratch sh = new TerrainShaperScratch();
            ElevationScratch el = new ElevationScratch();
            MacroSample macro = new MacroSample();
            var c = w.shaper().character();
            int half = GRID / 2;
            for (int iz = 0; iz < GRID; iz++) {
                for (int ix = 0; ix < GRID; ix++) {
                    int x = (ix - half) * STEP;
                    int z = (iz - half) * STEP;
                    w.shaper().sampleInto(x, z, sh);
                    double duneWeight = c.duneWeight();
                    double aridity = c.aridWeight();
                    if (duneWeight <= 0.02) {
                        killDW++;
                        sumStrength += 0;
                        sumSea += 0;
                        continue;
                    }
                    if (aridity <= 0.05) {
                        killArid++;
                        sumStrength += 0;
                        sumSea += 0;
                        continue;
                    }
                    w.elevation().sampleInto(x, z, el);
                    double rock = rockIntensity(w, x, z);
                    double seaMask = seaMask(w, x, z);
                    double strength = duneWeight * Math.min(1.0, aridity * 1.3)
                            * (0.4 + 0.6 * c.sedimentWeight());
                    strength *= Math.max(0.0, 1.0 - rock * 1.2);
                    strength *= 0.30 + 0.70 * seaMask;
                    if (strength <= 0.01) {
                        killStrength++;
                    }
                    sumStrength += strength;
                    sumSea += seaMask;
                    sumAbs += Math.abs(sh.duneRelief);
                }
            }
            double budget = w.shaper().amplitudeBound() * ElevationField.DUNE_SHARE;
            double used = sumAbs / n;
            totBudget += budget;
            totUsed += used;
            out(String.format(Locale.ROOT,
                    "%-26s %8s %9s %10s %10s %10s %10s %10s",
                    w.id().code(), f(w.shaper().amplitudeBound()), f(budget),
                    pct(killDW, n), pct(killArid, n), f(sumStrength / n),
                    f(sumSea / n), f(100.0 * used / Math.max(1e-9, budget)) + "%"));
        }
        out("");
        out(String.format(Locale.ROOT,
                "WORLD-MEAN budget utilisation of A*DUNE_SHARE = %s",
                f(100.0 * (totUsed / Math.max(1, worlds)) / (totBudget / Math.max(1, worlds))) + "%"));
        flush("J0b");
        assertTrue(worlds >= 5, "the gates must be measured on five real DESERT worlds");
    }

    private static String pct(long v, int n) {
        return String.format(Locale.ROOT, "%.2f%%", 100.0 * v / Math.max(1, n));
    }

    private static double rockIntensity(World w, int x, int z) {
        return new MountainSystemField(w.planetSeed()).sample(x, z,
                w.relief().mountainCoverage(), w.shaper().character().alpineWeight(),
                w.phys().tectonicActivity(), w.phys().erosion(),
                w.relief().archetype() == null ? 1.2 : w.relief().archetype().rangeWidthMul())
                .coreEnvelope();
    }

    private static double seaMask(World w, int x, int z) {
        long duneSeed = Seeds.derive(w.planetSeed(), "us.dune.morphology");
        double seaField = TerrainFields.duneSeaField(duneSeed + 0x55L, x, z, 1.0, 1.0);
        return GlobalTerrainFields.clamp01(0.5 + seaField);
    }
// ------------------------------------------------------------------ J0c bound loss

    /**
     * J0c — how much span the final soft-bound / integer clamp costs a DESERT.
     *
     * <p>Counts the columns that sit exactly on {@code minBound} or {@code maxBound} — those are the
     * ones the clamp actually flattened — and reports the band width against the observed span.
     */
    @Test
    void j0c_boundLoss() throws IOException {
        LINES.clear();
        out("### ACT-J J0c FINAL CLAMP / SOFT-BOUND LOSS (measured, seed 0)");
        out("Columns sitting exactly on a bound are the ones the clamp flattened.");
        out("");
        out(String.format(Locale.ROOT, "%-26s %10s %10s %12s %10s %12s",
                "world", "minBound", "maxBound", "onLow", "onHigh", "P90-P10"));
        int worlds = 0;
        long totLow = 0;
        long totHigh = 0;
        long totCols = 0;
        for (World w : family(PlanetSurface.SOLID_DESERT)) {
            worlds++;
            int n = GRID * GRID;
            double[] h = new double[n];
            TerrainShaperScratch sh = new TerrainShaperScratch();
            int lo = (int) w.shaper().minBound();
            int hi = (int) w.shaper().maxBound();
            long onLow = 0;
            long onHigh = 0;
            int half = GRID / 2;
            int i = 0;
            for (int iz = 0; iz < GRID; iz++) {
                for (int ix = 0; ix < GRID; ix++) {
                    w.shaper().sampleInto((ix - half) * STEP, (iz - half) * STEP, sh);
                    h[i++] = sh.height;
                    if (sh.height == lo) {
                        onLow++;
                    }
                    if (sh.height == hi) {
                        onHigh++;
                    }
                }
            }
            totLow += onLow;
            totHigh += onHigh;
            totCols += n;
            out(String.format(Locale.ROOT, "%-26s %10d %10d %12s %10s %12s",
                    w.id().code(), lo, hi, pct(onLow, n), pct(onHigh, n), f(span(h))));
        }
        out("");
        out("WORLD-MEAN share of DESERT columns flattened by the clamp: low "
                + pct(totLow, (int) totCols) + ", high " + pct(totHigh, (int) totCols));
        flush("J0c");
        assertTrue(worlds >= 5, "the clamp loss must be measured on five real DESERT worlds");
    }
}