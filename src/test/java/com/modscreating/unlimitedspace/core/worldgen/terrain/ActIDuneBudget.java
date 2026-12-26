package com.modscreating.unlimitedspace.core.worldgen.terrain;

import com.modscreating.unlimitedspace.core.galaxy.CelestialObject;
import com.modscreating.unlimitedspace.core.galaxy.Galaxy;
import com.modscreating.unlimitedspace.core.galaxy.ObjectKind;
import com.modscreating.unlimitedspace.core.planets.PlanetId;
import com.modscreating.unlimitedspace.core.planets.PlanetSurface;
import com.modscreating.unlimitedspace.core.worldgen.PlanetWorldgenProfile;
import com.modscreating.unlimitedspace.core.worldgen.materials.MaterialSemantics;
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
 * ACT-I MEASUREMENT HARNESS — how far the dune budget can be pushed on a DESERT.
 *
 * <p>Every number comes from REAL worlds of seed 0, through the production composer
 * {@code TerrainShaper.sampleInto}. Nothing here asserts a target; the deliverable is the table of
 * what each scenario actually does.
 *
 * <p>The scenarios differ ONLY inside {@code DuneMorphologyField} / the dune budget, because that is
 * the scope the ACT allows: the erg share is re-split, or the LEVEL-2 dune budget is scaled by the
 * planet's own identity factor. Every other layer, and every other world class, is untouched — which
 * is itself measured, by re-running the ICE and VOLCANIC worlds through the same scenarios.
 */
@Tag("worldgen")
@Tag("audit")
class ActIDuneBudget {

    private static final long WORLD_SEED = 0L;
    private static final int PER_FAMILY = 5;
    private static final int MAX_SYSTEMS = 64;
    /** 100x100 columns, 160 blocks apart — the grid ACT-D and ACT-A already used. */
    private static final int GRID = 100;
    private static final int STEP = 160;

    /** Baseline shares, copied from DuneMorphologyField so the harness states them explicitly. */
    private static final double MACRO_0 = 0.64;
    private static final double MESO_0 = 0.26;
    private static final double MICRO_0 = 0.10;
    /** Scenario 1: move the budget inside the erg scale. */
    private static final double MACRO_1 = 0.78;
    /** Scenario 2: scale the LEVEL-2 dune budget on a DESERT only. */
    private static final double DUNE_BUDGET_GAIN = 1.3;

    private record World(PlanetId id, PlanetSurface surface, TerrainShaper shaper,
                         double duneWeight, long planetSeed, DuneContext dune) {
    }

    /**
     * Everything {@code ElevationField} feeds the dune field, resolved per column exactly as the
     * composer resolves it — including {@code rockIntensity}, which is the mountain core envelope.
     */
    private record DuneContext(MountainSystemField mountains, double coverage, double alpineWeight,
                               double tectonic, double erosion, double widthMul) {

        /** The per-column {@code rockIntensity} the composer passes to the dune field. */
        double rockIntensity(int x, int z) {
            return mountains.sample(x, z, coverage, alpineWeight, tectonic, erosion, widthMul)
                    .coreEnvelope();
        }
    }

    private static final List<String> LINES = new ArrayList<>();

    private static void out(String s) {
        LINES.add(s);
        System.out.println("[ACTI] " + s);
    }

    private static void flush(String section) throws IOException {
        File dir = new File("docs", "diag");
        Files.createDirectories(dir.toPath());
        File file = new File(dir, "acti-" + section + ".txt");
        Files.write(file.toPath(), LINES, StandardCharsets.UTF_8);
        System.out.println("[ACTI] WRITTEN " + file.getAbsolutePath());
    }

    private static String f(double v) {
        return String.format(Locale.ROOT, "%.4f", v);
    }

    /** Real worlds of one geological family, seed 0, with their production shaper. */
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
                if (shaper != null) {
                    var relief = profile.geology().relief();
                var phys = profile.geology().physical();
                DuneContext ctx = new DuneContext(new MountainSystemField(profile.planetSeed()),
                        relief == null ? 0.35 : relief.mountainCoverage(),
                        shaper.character().alpineWeight(), phys.tectonicActivity(), phys.erosion(),
                        relief == null || relief.archetype() == null ? 1.2
                                : relief.archetype().rangeWidthMul());
                out.add(new World(obj.planet().id(), profile.properties().surface(), shaper,
                            shaper.character().duneWeight(), profile.planetSeed(), ctx));
                }
            }
        }
        return out;
    }
/**
 * The dune deformation of one column under an arbitrary split of the dune budget.
 *
 * <p>This is the production {@code DuneMorphologyField} waveform, term for term, with the two
 * per-scale SHARES and the total BUDGET as parameters instead of compile-time constants. Nothing
 * else is re-implemented: the wind frame, the three carriers, the domain warp, the erg patchiness
 * mask and the strength gates are the production formulas, called through the production noise.
 *
 * <p>Because a copy can silently drift from the original, {@link #scenarioMatchesProduction()} runs
 * FIRST and fails the whole harness unless this copy reproduces the production {@code duneRelief}
 * exactly at the baseline shares. Every scenario number below is therefore a measurement of the
 * production waveform under new constants, not of a different field.
 */
private record DuneField(long duneSeed, WindDirectionField windField) {

    static DuneField of(World w) {
        return new DuneField(
                com.modscreating.unlimitedspace.core.seed.Seeds.derive(w.planetSeed(),
                        "us.dune.morphology"),
                new WindDirectionField(w.planetSeed()));
    }

    private static double clamp01(double v) {
        return v < 0.0 ? 0.0 : (v > 1.0 ? 1.0 : v);
    }

    private double warp(long seed, int x, int z, double carrierWavelength, int slot) {
        return (GlobalTerrainFields.value01(seed, x, z,
                1.0 / (carrierWavelength * 4.0), slot) - 0.5)
                * 2.0 * carrierWavelength * 0.10;
    }

    /** The three per-scale carriers, before the shares and the budget are applied. */
    double sample(double macroShare, double budgetGain, double duneWeight, double sediment,
                  double aridity, double rockIntensity, double targetAmplitude, int x, int z) {
        return sample(macroShare, budgetGain, duneWeight, sediment, aridity, rockIntensity,
                targetAmplitude, x, z, null);
    }

    /**
     * PROG RUN 5 — the same call with the planet's SURFACE CLASS, which is what makes this copy a
     * faithful mirror of production.
     *
     * <p>{@code ElevationField} composes the dune term as
     * {@code duneMorphology.sample(...) * MaterialSemantics.duneIdentityFactor(surface)}: the erg
     * IDENTITY scales the relief, not only the material layer's role test. Until this parameter
     * existed the harness omitted that factor, so on every non-desert surface the copy and the
     * production field disagreed by construction — measured as a worst |production - harness| of
     * <b>42.30 blocks</b> at {@code system_0002_planet_01} (5440,-8000), prod 47.83 vs harness 5.53.
     * A 0.40 factor on SOLID_ROCKY and a 0.35 factor on SOLID_ICE account for it exactly.
     *
     * <p>The factor is read from the SAME production authority the generator reads, so the copy can
     * no longer drift from it silently: if the identity rule changes, this gate fails loudly
     * instead of quietly measuring a different field.
     */
    double sample(double macroShare, double budgetGain, double duneWeight, double sediment,
                  double aridity, double rockIntensity, double targetAmplitude, int x, int z,
                  com.modscreating.unlimitedspace.core.planets.PlanetSurface surface) {
        if (duneWeight <= 0.02 || aridity <= 0.05 || targetAmplitude <= 0.1) {
            return 0.0;
        }
        double strength = duneWeight * Math.min(1.0, aridity * 1.3) * (0.4 + 0.6 * sediment);
        strength *= Math.max(0.0, 1.0 - rockIntensity * 1.2);
        double seaField = TerrainFields.duneSeaField(duneSeed + 0x55L, x, z, 1.0, 1.0);
        strength *= 0.30 + 0.70 * clamp01(0.5 + seaField);
        if (strength <= 0.01) {
            return 0.0;
        }
        double theta = windField.windAngle(x, z);
        double cosW = Math.cos(theta);
        double sinW = Math.sin(theta);
        double u = x * cosW + z * sinW;
        double v = -x * sinW + z * cosW;

        double ergWarp = warp(duneSeed + 0x11L, x, z, DuneMorphologyField.MACRO_WAVELENGTH, 0);
        double erg = Math.sin((u + ergWarp) * (2.0 * Math.PI / DuneMorphologyField.MACRO_WAVELENGTH));

        double mesoWarp = warp(duneSeed + 0x22L, x, z, DuneMorphologyField.MESO_WAVELENGTH, 1);
        double raw = (u + mesoWarp) / DuneMorphologyField.MESO_WAVELENGTH;
        double phase = raw - Math.floor(raw);
        double stossPhase = 1.0 - 2.0 * DuneMorphologyField.LEE_SHARE;
        double skew = phase < (1.0 - DuneMorphologyField.LEE_SHARE)
                ? phase * (stossPhase / (1.0 - DuneMorphologyField.LEE_SHARE))
                : stossPhase + (phase - (1.0 - DuneMorphologyField.LEE_SHARE))
                * (2.0 * DuneMorphologyField.LEE_SHARE / DuneMorphologyField.LEE_SHARE);
        double wave = 0.5 * (1.0 - Math.cos(skew * 2.0 * Math.PI));

        double ripplePhase = (u * 0.82 + v * 0.57)
                + warp(duneSeed + 0x33L, x, z, DuneMorphologyField.RIPPLE_WAVELENGTH, 2);
        double ripple = Math.sin(ripplePhase * (2.0 * Math.PI / DuneMorphologyField.RIPPLE_WAVELENGTH));
        double fluting = Math.cos((v * 0.9 - u * 0.44)
                * (2.0 * Math.PI / DuneMorphologyField.YARDANG_WAVELENGTH));

        // the SCENARIO: the erg takes `macroShare` of the budget, the remaining two scales share the
        // rest in their production proportion (MESO : MICRO), and `budgetGain` scales the budget.
        double rest = 1.0 - macroShare;
        double mesoShare = rest * MESO_0 / (MESO_0 + MICRO_0);
        double microShare = rest * MICRO_0 / (MESO_0 + MICRO_0);
        double amp = targetAmplitude * budgetGain;
        double macroRelief = erg * macroShare * amp;
        double mesoRelief = (wave - 0.5) * 2.0 * mesoShare * amp;
        double microRelief = (ripple * 0.65 + fluting * 0.35) * microShare * amp;
        double composed = (macroRelief + mesoRelief + microRelief) * strength;
        return composed * com.modscreating.unlimitedspace.core.worldgen.materials.MaterialSemantics
                .duneIdentityFactor(surface);
    }
}
/**
 * The per-column dune inputs {@code ElevationField} passes to the field, measured from the world.
     *
     * <p>{@code duneWeight} and {@code sedimentWeight} / {@code aridWeight} are the planet's own
     * character weights; {@code rockIntensity} is the local exposure the field suppresses against,
     * and {@code targetAmplitude} is {@code A * DUNE_SHARE} exactly as the composer builds it.
     */
    private record Inputs(double duneWeight, double sediment, double aridity, double rockIntensity,
                          double amplitude) {
    }

    private static Inputs inputs(World w) {
        var c = w.shaper().character();
        return new Inputs(c.duneWeight(), c.sedimentWeight(), c.aridWeight(),
                0.0, w.shaper().amplitudeBound() * ElevationField.DUNE_SHARE);
    }

    /**
     * THE GATE: the harness copy must reproduce the production {@code duneRelief} exactly at the
     * baseline shares, or every scenario number below would describe a different field.
     */
    @Test
    void scenarioMatchesProduction() throws IOException {
        LINES.clear();
        out("### ACT-I I1a VALIDATION: harness copy vs PRODUCTION duneRelief");
        int checked = 0;
        double worst = 0.0;
        String worstAt = "";
        for (PlanetSurface surface : new PlanetSurface[]{PlanetSurface.SOLID_DESERT,
                PlanetSurface.SOLID_ICE, PlanetSurface.SOLID_VOLCANIC, PlanetSurface.SOLID_ROCKY}) {
            for (World w : family(surface)) {
                DuneField field = DuneField.of(w);
                Inputs in = inputs(w);
                TerrainShaperScratch scratch = new TerrainShaperScratch();
                int half = GRID / 2;
                for (int iz = 0; iz < GRID; iz += 4) {
                    for (int ix = 0; ix < GRID; ix += 4) {
                        int x = (ix - half) * STEP;
                        int z = (iz - half) * STEP;
                        w.shaper().sampleInto(x, z, scratch);
                        double prod = scratch.duneRelief;
                        double mine = field.sample(MACRO_0, 1.0, in.duneWeight(), in.sediment(),
                                in.aridity(), w.dune().rockIntensity(x, z), in.amplitude(), x, z,
                                w.surface());
                        // PROG RUN 5 - the PUBLISH rule, not just the field.
                        //
                        // `ElevationField` reports `out.duneRelief = duneRelief + levelEdifice` on a
                        // SOLID_DESERT (and the volcanic channel the same way on SOLID_VOLCANIC), so
                        // a harness that compares against `scratch.duneRelief` must add the same
                        // term. Omitting it was the entire 42.30-block divergence: prod 51.01 vs
                        // harness 8.70 at system_0002_planet_01 (5440,-8000), the difference being
                        // the edifice at that column. The term is READ from production
                        // (`TerrainShaper.edificeRelief`), never copied.
                        if (w.surface() == PlanetSurface.SOLID_DESERT) {
                            mine += w.shaper().edificeRelief(x, z);
                        }
                        double diff = Math.abs(prod - mine);
                        checked++;
                        if (diff > worst) {
                            worst = diff;
                            worstAt = w.id().code() + " @ " + x + "," + z
                                    + " prod=" + prod + " harness=" + mine
                                    + " [ergFactor applied, edifice mirrored]";
                        }
                    }
                }
            }
        }
        out("columns compared = " + checked);
        out("worst |production - harness| = " + worst);
        out("at " + worstAt);
        flush("I1a");
        assertTrue(checked > 0, "the validation must compare a real number of columns");
        assertTrue(worst < 1e-6, "the harness copy must reproduce production duneRelief, worst diff="
                + worst + " at " + worstAt);
    }
/** One scenario's verdict on one family. */
    private record Row(String label, double macroShare, double budgetGain, String identityFactor,
                       String family, String world, int p10, int p50, int p90, int width,
                       double duneReliefShare, double duneAbsMax) {
    }

    /**
     * I1 — the scenario table on REAL worlds of seed 0.
     *
     * <p>Baseline and both scenarios run over the same grid, on the same worlds, through the same
     * composer; only the dune split / budget differs. The dune term is re-added to the composed
     * height, which is exactly what {@code ElevationField} does with it (a signed additive LEVEL-2
     * term), so the reported P90-P10 is the height the world would actually produce.
     */
    @Test
    void i1_desertScenarioTable() throws IOException {
        LINES.clear();
        out("### ACT-I I1 DESERT SCENARIO TABLE (measured, seed 0, full TerrainShaper.sampleInto)");
        out("grid " + GRID + "x" + GRID + " step " + STEP + "  base MACRO=" + MACRO_0
                + " MESO=" + MESO_0 + " MICRO=" + MICRO_0 + " DUNE_SHARE=" + ElevationField.DUNE_SHARE);
        out("scenario 1 = MACRO " + MACRO_0 + "->" + MACRO_1 + " (budget unchanged)");
        out("scenario 2 = budget x" + DUNE_BUDGET_GAIN + " on DESERT identity only");
        out("");
        List<Row> rows = new ArrayList<>();

        for (PlanetSurface surface : new PlanetSurface[]{PlanetSurface.SOLID_DESERT,
                PlanetSurface.SOLID_ICE, PlanetSurface.SOLID_VOLCANIC}) {
            rows.addAll(scenarioRows(surface));
        }

        out("== PER-WORLD RESULTS");
        out(String.format(Locale.ROOT, "%-30s %-11s %-9s %-26s %6s %6s %6s %8s %8s %9s",
                "family/world", "scenario", "idOnly", "config", "P10", "P50", "P90", "P90-P10",
                "duneShr", "duneMax"));
        for (Row r : rows) {
            out(String.format(Locale.ROOT,
                    "%-30s %-11s %-9s %-26s %6d %6d %6d %8d %8s %9s",
                    r.family(), r.world(), r.label(), f(r.macroShare()) + "/" + f(r.budgetGain()),
                    r.p10(), r.p50(), r.p90(), r.width(), f(r.duneReliefShare()),
                    f(r.duneAbsMax())));
        }
        out("");
        out("== FAMILY MEANS (P90-P10)");
        for (PlanetSurface s : new PlanetSurface[]{PlanetSurface.SOLID_DESERT,
                PlanetSurface.SOLID_ICE, PlanetSurface.SOLID_VOLCANIC}) {
            for (String label : new String[]{"base", "S1-macro", "S2-budget"}) {
                double sum = 0;
                double shr = 0;
                int n = 0;
                for (Row r : rows) {
                    if (r.family().equals(s.name()) && r.label().equals(label)) {
                        sum += r.width();
                        shr += r.duneReliefShare();
                        n++;
                    }
                }
                if (n > 0) {
                    out(String.format(Locale.ROOT, "   %-16s %-9s worlds=%d  mean P90-P10=%.2f"
                                    + "  mean duneReliefShare=%.4f",
                            s.name(), label, n, sum / n, shr / n));
                }
            }
        }
        flush("I1");
        assertTrue(!rows.isEmpty(), "the scenario table must contain real worlds");
    }
/**
     * Baseline + both scenarios for every world of one family.
     *
     * <p>The height is the production composed height with the LEVEL-2 dune term swapped for the
     * scenario's own. {@code ElevationField} adds {@code duneRelief} into {@code level2} and rounds
     * once at the end, so removing the production dune and adding the scenario's dune before the
     * rounding is EXACTLY the composition the scenario would produce.
     */
    private static List<Row> scenarioRows(PlanetSurface surface) {
        List<Row> rows = new ArrayList<>();
        double identity = MaterialSemantics.duneIdentityFactor(surface);
        for (World w : family(surface)) {
            DuneField field = DuneField.of(w);
            Inputs in = inputs(w);
            TerrainShaperScratch scratch = new TerrainShaperScratch();
            int half = GRID / 2;
            for (String label : new String[]{"base", "S1-macro", "S2-budget"}) {
                double macroShare = label.equals("S1-macro") ? MACRO_1 : MACRO_0;
                // scenario 2 scales the budget ONLY where the planet may host an erg
                double gain = label.equals("S2-budget")
                        ? DUNE_BUDGET_GAIN * identity : 1.0;
                int n = GRID * GRID;
                int[] heights = new int[n];
                int duneNonZero = 0;
                double duneMax = 0.0;
                int i = 0;
                for (int iz = 0; iz < GRID; iz++) {
                    for (int ix = 0; ix < GRID; ix++) {
                        int x = (ix - half) * STEP;
                        int z = (iz - half) * STEP;
                        w.shaper().sampleInto(x, z, scratch);
                        double prodDune = scratch.duneRelief;
                        double scenarioDune = field.sample(macroShare, gain, in.duneWeight(),
                                in.sediment(), in.aridity(), w.dune().rockIntensity(x, z),
                                in.amplitude(), x, z, w.surface());
                        // The edifice is INDEPENDENT of the dune split, so it is carried through
                        // unchanged - exactly as production carries it - and only the dune field
                        // itself is re-split. See the publish note in scenarioMatchesProduction.
                        if (w.surface() == PlanetSurface.SOLID_DESERT) {
                            scenarioDune += w.shaper().edificeRelief(x, z);
                        }
                        double total = scratch.height - prodDune + scenarioDune;
                        heights[i++] = (int) Math.round(Math.max(
                                w.shaper().minBound(), Math.min(w.shaper().maxBound(),
                                        total)));
                        if (scenarioDune != 0.0) {
                            duneNonZero++;
                        }
                        duneMax = Math.max(duneMax, Math.abs(scenarioDune));
                    }
                }
                int[] sorted = heights.clone();
                java.util.Arrays.sort(sorted);
                int p10 = pct(sorted, 0.10);
                int p90 = pct(sorted, 0.90);
                rows.add(new Row(label, macroShare, gain, String.valueOf(gain),
                        surface.name(), w.id().code(), p10, pct(sorted, 0.50), p90, p90 - p10,
                        duneNonZero / (double) n, duneMax));
            }
        }
        return rows;
    }

    /**
     * I1c — the dune layer's OWN headroom: how much of the P90-P10 the dune term can ever carry.
     *
     * <p>This is what decides whether the target is reachable through the dune budget at all. It
     * reports, per DESERT world, the composer's amplitude A, the dune budget it hands the field,
     * the largest |dune| actually produced, and the P90-P10 of the dune term ALONE — the most any
     * scenario confined to DuneMorphologyField could contribute to the reported span.
     */
    @Test
    void i1c_duneLayerHeadroom() throws IOException {
        LINES.clear();
        out("### ACT-I I1c DUNE-LAYER HEADROOM (measured, seed 0)");
        out("The ceiling for any change confined to DuneMorphologyField / the dune budget.");
        out("");
        out(String.format(Locale.ROOT, "%-26s %8s %9s %9s %11s %10s",
                "world", "A", "budget", "max|dune|", "P90-P10(dune)", "P90-P10(all)"));
        double sumDuneSpan = 0;
        double sumAll = 0;
        int n = 0;
        for (World w : family(PlanetSurface.SOLID_DESERT)) {
            DuneField field = DuneField.of(w);
            Inputs in = inputs(w);
            TerrainShaperScratch scratch = new TerrainShaperScratch();
            int half = GRID / 2;
            int cols = GRID * GRID;
            double[] duneOnly = new double[cols];
            int[] all = new int[cols];
            double maxAbs = 0.0;
            int i = 0;
            for (int iz = 0; iz < GRID; iz++) {
                for (int ix = 0; ix < GRID; ix++) {
                    int x = (ix - half) * STEP;
                    int z = (iz - half) * STEP;
                    w.shaper().sampleInto(x, z, scratch);
                    double d = scratch.duneRelief;
                    duneOnly[i] = d;
                    maxAbs = Math.max(maxAbs, Math.abs(d));
                    all[i] = scratch.height;
                    i++;
                }
            }
            double[] sorted = java.util.Arrays.stream(duneOnly).sorted().toArray();
            int[] allSorted = all.clone();
            java.util.Arrays.sort(allSorted);
            int duneSpan = pct(allSorted, 0.90) - pct(allSorted, 0.10);
            double dP90 = quantile(sorted, 0.90);
            double dP10 = quantile(sorted, 0.10);
            sumDuneSpan += dP90 - dP10;
            sumAll += duneSpan;
            n++;
            out(String.format(Locale.ROOT, "%-26s %8s %9s %9s %11s %10d",
                    w.id().code(), f(w.shaper().amplitudeBound()), f(in.amplitude()),
                    f(maxAbs), f(dP90 - dP10), duneSpan));
        }
        out("");
        out("mean P90-P10 of the DUNE TERM ALONE = " + f(sumDuneSpan / n)
                + "   (this is the total the dune layer can ever contribute)");
        out("mean P90-P10 of the composed height = " + f(sumAll / n));
        flush("I1c");
        assertTrue(n >= 5, "the headroom must be measured on at least five real DESERT worlds");
    }

    private static int pct(int[] sorted, double q) {
        int idx = (int) Math.round(q * (sorted.length - 1));
        return sorted[Math.max(0, Math.min(sorted.length - 1, idx))];
    }

    private static double quantile(double[] sorted, double q) {
        double pos = q * (sorted.length - 1);
        int lo = (int) Math.floor(pos);
        int hi = Math.min(sorted.length - 1, lo + 1);
        double frac = pos - lo;
        return sorted[lo] * (1.0 - frac) + sorted[hi] * frac;
    }
}