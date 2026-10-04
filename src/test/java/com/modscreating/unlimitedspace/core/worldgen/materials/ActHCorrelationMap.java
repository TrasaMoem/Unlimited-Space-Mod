package com.modscreating.unlimitedspace.core.worldgen.materials;

import com.modscreating.unlimitedspace.core.planets.PlanetSurface;
import com.modscreating.unlimitedspace.core.worldgen.biome.V3ColumnSampler;
import com.modscreating.unlimitedspace.core.worldgen.biome.WorldgenColumnSample;
import com.modscreating.unlimitedspace.core.worldgen.profile.PlanetPhysicalProfile;
import com.modscreating.unlimitedspace.core.worldgen.relief.ReliefArchetype;
import com.modscreating.unlimitedspace.tools.V3PreviewChannels;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * ACT-H MEASUREMENT HARNESS — the FULL family-correlation map, with no abort.
 *
 * <p>{@code MaterialSemanticDistributionTest.familyLevelCorrelationsHold} stops at its first
 * failing world, so it never reports the rest of the population. This harness replicates its
 * measurement EXACTLY — the same twenty synthetic worlds, the same seeds, the same 6000-column
 * grid, the same median split, the same family predicates and the same SATURATED threshold — and
 * only DIFFERENCE is that it RECORDS every world instead of asserting. The original test is not
 * weakened, modified or bypassed; this is a sibling measurement that can see past the abort.
 *
 * <p>Every world also gets its saturation numbers and the material OUTSIDE the tested family that
 * grows toward the high half, so a ceiling effect can be told apart from a leak by measurement.
 */
@Tag("audit")
class ActHCorrelationMap {

    /** Copied from the test so the harness and the test judge saturation identically. */
    private static final double SATURATED = 0.999;
    private static final int COLUMNS = 6000;

    private record World(String name, double temp, double hum, double water, double tect,
                         double volc, double geo, double ero, double crystal,
                         PlanetSurface surface, ReliefArchetype relief) {
    }

    private static final ReliefArchetype[] RELIEF = {ReliefArchetype.CANYONLAND,
            ReliefArchetype.PLATEAU, ReliefArchetype.FLAT, ReliefArchetype.ROLLING,
            ReliefArchetype.MOUNTAINOUS};

    private static World w(String name, double t, double h, double wa, double tect, double v,
                           double g, double e, double c, PlanetSurface s, ReliefArchetype r) {
        return new World(name, t, h, wa, tect, v, g, e, c, s, r);
    }

    // The twenty worlds, verbatim from MaterialSemanticDistributionTest.
    private static final List<World> DESERTS = List.of(
            w("desert-1", 0.86, 0.06, 0.03, 0.55, 0.20, 0.25, 0.70, 0.02, PlanetSurface.SOLID_DESERT, RELIEF[0]),
            w("desert-2", 0.78, 0.12, 0.05, 0.35, 0.10, 0.15, 0.60, 0.03, PlanetSurface.SOLID_DESERT, RELIEF[1]),
            w("desert-3", 0.92, 0.04, 0.02, 0.65, 0.30, 0.35, 0.80, 0.01, PlanetSurface.SOLID_DESERT, RELIEF[2]),
            w("desert-4", 0.70, 0.20, 0.10, 0.45, 0.15, 0.20, 0.55, 0.05, PlanetSurface.SOLID_DESERT, RELIEF[3]),
            w("desert-5", 0.82, 0.08, 0.04, 0.75, 0.25, 0.30, 0.65, 0.04, PlanetSurface.SOLID_DESERT, RELIEF[4]));

    private static final List<World> VOLCANICS = List.of(
            w("volcanic-1", 0.88, 0.10, 0.05, 0.85, 0.90, 0.70, 0.40, 0.05, PlanetSurface.SOLID_VOLCANIC, RELIEF[0]),
            w("volcanic-2", 0.80, 0.20, 0.08, 0.75, 0.80, 0.60, 0.45, 0.08, PlanetSurface.SOLID_VOLCANIC, RELIEF[1]),
            w("volcanic-3", 0.95, 0.06, 0.03, 0.90, 0.95, 0.80, 0.35, 0.03, PlanetSurface.SOLID_VOLCANIC, RELIEF[4]),
            w("volcanic-4", 0.75, 0.30, 0.12, 0.65, 0.70, 0.55, 0.50, 0.10, PlanetSurface.SOLID_VOLCANIC, RELIEF[3]),
            w("volcanic-5", 0.85, 0.15, 0.06, 0.95, 0.85, 0.75, 0.30, 0.06, PlanetSurface.SOLID_VOLCANIC, ReliefArchetype.VOLCANIC));

    private static final List<World> ICES = List.of(
            w("ice-1", 0.05, 0.55, 0.55, 0.20, 0.10, 0.15, 0.30, 0.10, PlanetSurface.SOLID_ICE, ReliefArchetype.GLACIAL),
            w("ice-2", 0.12, 0.40, 0.45, 0.35, 0.15, 0.25, 0.35, 0.15, PlanetSurface.SOLID_ICE, ReliefArchetype.GLACIAL),
            w("ice-3", 0.20, 0.60, 0.60, 0.10, 0.05, 0.10, 0.25, 0.05, PlanetSurface.SOLID_ICE, RELIEF[4]),
            w("ice-4", 0.08, 0.30, 0.35, 0.55, 0.30, 0.45, 0.50, 0.20, PlanetSurface.SOLID_ICE, ReliefArchetype.MIXED),
            w("ice-5", 0.25, 0.50, 0.50, 0.25, 0.20, 0.30, 0.40, 0.10, PlanetSurface.SOLID_ICE, RELIEF[3]));

    private static final List<World> ROCKIES = List.of(
            w("rocky-1", 0.55, 0.20, 0.10, 0.75, 0.25, 0.30, 0.55, 0.10, PlanetSurface.SOLID_ROCKY, RELIEF[4]),
            w("rocky-2", 0.45, 0.30, 0.15, 0.65, 0.20, 0.25, 0.50, 0.15, PlanetSurface.SOLID_ROCKY, RELIEF[3]),
            w("rocky-3", 0.62, 0.15, 0.08, 0.85, 0.35, 0.40, 0.60, 0.20, PlanetSurface.SOLID_ROCKY, RELIEF[0]),
            w("rocky-4", 0.35, 0.35, 0.20, 0.70, 0.15, 0.20, 0.45, 0.12, PlanetSurface.SOLID_ROCKY, ReliefArchetype.MIXED),
            w("rocky-5", 0.70, 0.10, 0.05, 0.90, 0.45, 0.50, 0.40, 0.08, PlanetSurface.SOLID_ROCKY, RELIEF[1]));

    private static PlanetPhysicalProfile profile(World w) {
        return new PlanetPhysicalProfile(w.temp(), null, w.hum(), 0.6, null, w.water(),
                w.water() * 0.5, 0.5, w.tect(), w.volc(), w.geo(), w.ero(), 0.2, 0.4, 0.3,
                w.crystal(), 0.35, 0.1, 0.2, 0.5, 0.5, null, w.surface());
    }
    // ------------------------------------------------------------------ the four family predicates

    /** Whether a resolved family counts as "the family under test". */
    private interface FamilyTest {
        boolean matches(MaterialSemanticFamily f);
    }

    private static final FamilyTest SAND_OR_SEDIMENT =
            f -> f == MaterialSemanticFamily.SAND || f == MaterialSemanticFamily.SEDIMENT
                    || f == MaterialSemanticFamily.RED_DUST;
    private static final FamilyTest VOLCANIC_FAMILY =
            f -> f == MaterialSemanticFamily.VOLCANIC_DARK || f == MaterialSemanticFamily.VOLCANIC_ASH;
    private static final FamilyTest FROZEN =
            f -> f == MaterialSemanticFamily.FROZEN_ICE || f == MaterialSemanticFamily.FROZEN_SNOW
                    || f == MaterialSemanticFamily.FROZEN_ROCK;
    private static final FamilyTest ROCKY = MaterialSemantics::isRockFamily;

    private static String f(double v) {
        return String.format(Locale.ROOT, "%.4f", v);
    }

    private static String pct(Map<String, Integer> m, int n) {
        List<Map.Entry<String, Integer>> sorted = new ArrayList<>(m.entrySet());
        sorted.sort((a, b) -> Integer.compare(b.getValue(), a.getValue()));
        StringBuilder sb = new StringBuilder();
        int i = 0;
        for (Map.Entry<String, Integer> e : sorted) {
            if (i++ > 0) {
                sb.append(", ");
            }
            sb.append(String.format(Locale.ROOT, "%s %.1f%%", e.getKey(),
                    100.0 * e.getValue() / Math.max(1, n)));
            if (i >= 6) {
                break;
            }
        }
        return sb.toString();
    }

    private static final List<String> LINES = new ArrayList<>();

    private static void out(String s) {
        LINES.add(s);
        System.out.println("[ACTH] " + s);
    }

    private static void flush(String section) throws IOException {
        File dir = new File("docs", "diag");
        Files.createDirectories(dir.toPath());
        File file = new File(dir, "acth-" + section + ".txt");
        Files.write(file.toPath(), LINES, StandardCharsets.UTF_8);
        System.out.println("[ACTH] WRITTEN " + file.getAbsolutePath());
    }
// ------------------------------------------------------------------ H0a the full map

    /** One measured correlation: the numbers plus everything needed to judge it. */
    private record Result(String label, String world, long seed, double low, double high,
                          Map<String, Integer> lowOutside, Map<String, Integer> highOutside,
                          Map<String, Integer> highRoles, Map<String, Integer> highBlocks,
                          int lowN, int highN, int lowMatch, int highMatch) {
    }

    /**
     * H0a — every world of every family, WITHOUT the abort.
     *
     * <p>The measurement is identical to the test's; only the assertion is replaced by a record.
     * For each world it also stores the material OUTSIDE the tested family per half, so H0c can
     * separate a ceiling effect from a leak without re-running anything.
     */
    @Test
    void h0a_fullCorrelationMapWithoutAbort() throws IOException {
        LINES.clear();
        out("### ACT-H H0a FULL CORRELATION MAP (measured, no abort)");
        out("twenty synthetic worlds, seeds and grid identical to "
                + "MaterialSemanticDistributionTest.familyLevelCorrelationsHold");
        out("SATURATED threshold = " + SATURATED + "  columns per world = " + COLUMNS);
        List<Result> results = new ArrayList<>();

        for (int i = 0; i < DESERTS.size(); i++) {
            results.add(measure(DESERTS.get(i), 0x38E100L + i * 7919L,
                    SAND_OR_SEDIMENT, Signal.SEDIMENT, "DESERT sedimentShare -> sand/sediment"));
        }
        for (int i = 0; i < VOLCANICS.size(); i++) {
            results.add(measure(VOLCANICS.get(i), 0x38E200L + i * 7919L,
                    VOLCANIC_FAMILY, Signal.VOLCANIC, "VOLCANIC volcanicIntensity -> dark/ash"));
        }
        for (int i = 0; i < ICES.size(); i++) {
            long seed = 0x38E300L + i * 7919L;
            results.add(measure(ICES.get(i), seed, FROZEN, Signal.SNOW,
                    "ICE snowAccumulation -> snow-family share does not fall"));
            results.add(measure(ICES.get(i), seed, ROCKY, Signal.ROCK_EXPOSURE,
                    "ICE rockExposure -> rock-family share rises"));
        }
        for (int i = 0; i < ROCKIES.size(); i++) {
            results.add(measure(ROCKIES.get(i), 0x38E400L + i * 7919L,
                    ROCKY, Signal.ROCK_EXPOSURE, "ROCKY rockExposure -> rock-family dominance"));
        }

        out("");
        out("== FULL TABLE: every world, in the order the test would have visited them");
        out(String.format(Locale.ROOT, "%-46s %-10s %8s %8s %10s",
                "correlation", "world", "low", "high", "verdict"));
        int red = 0;
        for (Result r : results) {
            boolean saturated = r.low() >= SATURATED;
            boolean pass = saturated ? r.high() >= r.low() - 1e-9 : r.high() > r.low();
            if (!pass) {
                red++;
            }
            out(String.format(Locale.ROOT, "%-46s %-10s %8s %8s %10s",
                    r.label(), r.world(), f(r.low()), f(r.high()),
                    (pass ? "PASS" : "RED") + (saturated ? " (saturated)" : "")));
        }
        out("");
        out("== RED WORLDS: " + red + " of " + results.size());
        for (Result r : results) {
            boolean saturated = r.low() >= SATURATED;
            if (saturated ? r.high() >= r.low() - 1e-9 : r.high() > r.low()) {
                continue;
            }
            out("");
            out("-- RED " + r.label() + "  world=" + r.world() + "  seed=0x"
                    + Long.toHexString(r.seed()));
            out("   low=" + f(r.low()) + " (" + r.lowMatch() + "/" + r.lowN() + ")   high="
                    + f(r.high()) + " (" + r.highMatch() + "/" + r.highN() + ")");
            out("   min(low,high)=" + f(Math.min(r.low(), r.high()))
                    + "   SATURATED=" + SATURATED
                    + "   headroom in low half=" + f(1.0 - r.low()));
            out("   OUTSIDE family, LOW  half = " + pct(r.lowOutside(), r.lowN()));
            out("   OUTSIDE family, HIGH half = " + pct(r.highOutside(), r.highN()));
            out("   HIGH roleShare = " + pct(r.highRoles(), r.highN()));
            out("   HIGH blockShare = " + pct(r.highBlocks(), r.highN()));
        }
        assertTrue(results.size() == 25,
                "the map must cover every correlation the test declares: " + results.size());
        flush("H0a");
    }

    /** The per-column signal each correlation is measured against. */
    private enum Signal {
        SEDIMENT, VOLCANIC, SNOW, ROCK_EXPOSURE;

        double of(WorldgenColumnSample c) {
            return switch (this) {
                case SEDIMENT -> c.sedimentShare;
                case VOLCANIC -> c.volcanicIntensity;
                case SNOW -> SurfaceMaterialField.snowAccumulation(c);
                case ROCK_EXPOSURE -> SurfaceMaterialField.rockExposure(c);
            };
        }
    }
    /**
     * The test's own measurement, recorded instead of asserted.
     *
     * <p>Same tables, same sampler, same grid, same median split as
     * {@code assertSignalCorrelation}; the only difference is that the per-half material OUTSIDE the
     * tested family is captured as well, which is what H0c needs.
     */
    private static Result measure(World world, long seed, FamilyTest test, Signal signal,
                                  String label) {
        PlanetPhysicalProfile phys = profile(world);
        MaterialVariantField[] tables = new MaterialVariantField[MaterialRole.values().length];
        for (MaterialRole role : MaterialRole.values()) {
            tables[role.ordinal()] = MaterialVariantField.forRole(phys, role, seed, null);
        }
        V3ColumnSampler sampler = V3PreviewChannels.samplerFor(seed, phys, world.relief());
        int n = COLUMNS;
        double[] sig = new double[n];
        int[] match = new int[n];
        String[] outside = new String[n];
        String[] roleOf = new String[n];
        String[] blockOf = new String[n];
        WorldgenColumnSample col = new WorldgenColumnSample();
        for (int i = 0; i < n; i++) {
            int x = (int) ((i * 397L) % 9000L) - 4500;
            int z = (int) ((i * 641L) % 9000L) - 4500;
            sampler.sampleColumn(x, z, col);
            sig[i] = signal.of(col);
            MaterialRole role = col.materialRole;
            MaterialVariantField field = role == null ? null : tables[role.ordinal()];
            PlanetMaterial mat = field == null ? null : field.variant(col, x, z);
            MaterialSemanticFamily fam = mat == null ? null : MaterialSemantics.familyOf(mat);
            match[i] = fam != null && test.matches(fam) ? 1 : 0;
            outside[i] = match[i] == 1 ? null : (mat == null ? "(none)" : mat.id() + "[" + fam + "]");
            roleOf[i] = role == null ? "(none)" : role.name();
            blockOf[i] = mat == null ? "(none)" : mat.id() + "[" + fam + "]";
        }
        double[] sorted = sig.clone();
        java.util.Arrays.sort(sorted);
        double median = sorted[sorted.length / 2];
        Map<String, Integer> lowOutside = new TreeMap<>();
        Map<String, Integer> highOutside = new TreeMap<>();
        Map<String, Integer> highRoles = new TreeMap<>();
        Map<String, Integer> highBlocks = new TreeMap<>();
        int lowN = 0, lowM = 0, highN = 0, highM = 0;
        for (int i = 0; i < n; i++) {
            if (sig[i] < median) {
                lowN++;
                lowM += match[i];
                if (outside[i] != null) {
                    lowOutside.merge(outside[i], 1, Integer::sum);
                }
            } else {
                highN++;
                highM += match[i];
                if (outside[i] != null) {
                    highOutside.merge(outside[i], 1, Integer::sum);
                }
                highRoles.merge(roleOf[i], 1, Integer::sum);
                highBlocks.merge(blockOf[i], 1, Integer::sum);
            }
        }
        double low = lowN == 0 ? 0.0 : (double) lowM / lowN;
        double high = highN == 0 ? 0.0 : (double) highM / highN;
        return new Result(label, world.name(), seed, low, high, lowOutside, highOutside,
                highRoles, highBlocks, lowN, highN, lowM, highM);
    }
// ------------------------------------------------------------------ H0b rocky-2 channel decomposition

    /** One sampled column of rocky-2 with everything H0b needs to explain it. */
    private record Cell(boolean rock, String driver, String role, String block, String family,
                        String branch, double snow, double temp, double slope, double glacial) {
    }

    /**
     * H0b — WHY rocky-2 inverts: which channel moves, and where the non-rock blocks come from.
     *
     * <p>Decomposes both halves of rocky-2 by every channel {@code rockExposure} composes, and for
     * each column records WHICH role elected it and WHICH branch of {@code roleAt} that is. The
     * branch is read back from the same predicates the production method tests, in the same order,
     * so the attribution is a measurement of the code rather than a second opinion about it.
     */
    @Test
    void h0b_rocky2ChannelDecomposition() throws IOException {
        LINES.clear();
        World world = ROCKIES.get(1);
        long seed = 0x38E400L + 1L * 7919L;
        PlanetPhysicalProfile phys = profile(world);
        out("### ACT-H H0b rocky-2 CHANNEL DECOMPOSITION (measured)");
        out("world=" + world.name() + "  seed=0x" + Long.toHexString(seed)
                + "  surface=" + world.surface() + "  columns=" + COLUMNS);

        MaterialVariantField[] tables = new MaterialVariantField[MaterialRole.values().length];
        for (MaterialRole role : MaterialRole.values()) {
            tables[role.ordinal()] = MaterialVariantField.forRole(phys, role, seed, null);
        }
        V3ColumnSampler sampler = V3PreviewChannels.samplerFor(seed, phys, world.relief());
        double[] sig = new double[COLUMNS];
        Cell[] cells = new Cell[COLUMNS];
        WorldgenColumnSample col = new WorldgenColumnSample();
        for (int i = 0; i < COLUMNS; i++) {
            int x = (int) ((i * 397L) % 9000L) - 4500;
            int z = (int) ((i * 641L) % 9000L) - 4500;
            sampler.sampleColumn(x, z, col);
            sig[i] = SurfaceMaterialField.rockExposure(col);
            MaterialRole role = col.materialRole;
            MaterialVariantField field = role == null ? null : tables[role.ordinal()];
            PlanetMaterial mat = field == null ? null : field.variant(col, x, z);
            MaterialSemanticFamily fam = mat == null ? null : MaterialSemantics.familyOf(mat);
            cells[i] = new Cell(fam != null && ROCKY.matches(fam), driver(col),
                    role == null ? "(none)" : role.name(),
                    mat == null ? "(none)" : mat.id(),
                    fam == null ? "(none)" : fam.name(),
                    branchOf(col, role, world.surface()),
                    SurfaceMaterialField.snowAccumulation(col), col.temperature01,
                    col.slope, Math.abs(col.glacialRelief));
        }
        double[] sorted = sig.clone();
        java.util.Arrays.sort(sorted);
        double median = sorted[sorted.length / 2];
        out("");
        out("median(rockExposure)=" + f(median));

        Half low = new Half();
        Half high = new Half();
        for (int i = 0; i < COLUMNS; i++) {
            (sig[i] >= median ? high : low).add(cells[i]);
        }
        low.report("LOW");
        high.report("HIGH");

        out("");
        out("== VERDICT INPUT: does 'cold interferes in rocky' hold?");
        out("   snowAccumulation>0.55 share  low=" + f(low.snowBand.getOrDefault("snow>0.55", 0) / (double) low.n)
                + "  high=" + f(high.snowBand.getOrDefault("snow>0.55", 0) / (double) high.n));
        out("   mean snowAccumulation  low=" + f(low.snowSum / low.n)
                + "  high=" + f(high.snowSum / high.n));
        out("   mean temperature01    low=" + f(low.tempSum / low.n)
                + "  high=" + f(high.tempSum / high.n) + "  (profile temp01=" + f(world.temp()) + ")");
        out("   mean slope             low=" + f(low.slopeSum / low.n)
                + "  high=" + f(high.slopeSum / high.n));
        out("   mean |glacialRelief|   low=" + f(low.glacialSum / low.n)
                + "  high=" + f(high.glacialSum / high.n));
        out("");
        out("-- HIGH half: the NON rock-family columns, by material");
        out("   " + pct(high.outsideBlocks, high.n - high.rock));
        out("-- HIGH half: the NON rock-family columns, by role");
        out("   " + pct(high.outsideRoles, high.n - high.rock));
        out("-- HIGH half: the NON rock-family columns, by roleAt branch");
        out("   " + pct(high.outsideBranches, high.n - high.rock));
        out("-- HIGH half: ALL columns by role");
        out("   " + pct(high.roles, high.n));
        flush("H0b");
        assertTrue(high.n == COLUMNS - low.n, "halves must partition the population");
    }

    /** One half of the median split, accumulated. */
    private static final class Half {
        int n, rock;
        double snowSum, tempSum, slopeSum, glacialSum;
        Map<String, Integer> driver = new TreeMap<>();
        Map<String, Integer> snowBand = new TreeMap<>();
        Map<String, Integer> roles = new TreeMap<>();
        Map<String, Integer> outsideBlocks = new TreeMap<>();
        Map<String, Integer> outsideRoles = new TreeMap<>();
        Map<String, Integer> outsideBranches = new TreeMap<>();

        void add(Cell c) {
            n++;
            snowSum += c.snow();
            tempSum += c.temp();
            slopeSum += c.slope();
            glacialSum += c.glacial();
            snowBand.merge(c.snow() > SurfaceMaterialField.SNOW_ACCUMULATION ? "snow>0.55"
                    : c.snow() > 0.30 ? "0.30..0.55" : c.snow() > 0.10 ? "0.10..0.30" : "<=0.10",
                    1, Integer::sum);
            driver.merge(c.driver(), 1, Integer::sum);
            roles.merge(c.role(), 1, Integer::sum);
            if (c.rock()) {
                rock++;
            } else {
                outsideBlocks.merge(c.block(), 1, Integer::sum);
                outsideRoles.merge(c.role(), 1, Integer::sum);
                outsideBranches.merge(c.branch(), 1, Integer::sum);
            }
        }

        void report(String label) {
            out("");
            out(String.format(Locale.ROOT,
                    "-- %s half n=%d  rock-family=%d (%.4f)  nonRock=%d",
                    label, n, rock, rock / (double) n, n - rock));
            out("   dominant rockExposure term = " + pct(driver, n));
            out("   snowAccumulation band       = " + pct(snowBand, n));
            out("   mean snowAccumulation       = " + f(snowSum / n));
            out("   mean temperature01          = " + f(tempSum / n));
        }
    }
/** Which term of {@code rockExposure} dominates this column — the one that sets the max. */
    private static String driver(WorldgenColumnSample c) {
        double steep = clamp(c.slope / SurfaceMaterialField.EXPOSED_SLOPE);
        double glacial = clamp((Math.abs(c.glacialRelief) - SurfaceMaterialField.GLACIAL_EXPOSURE)
                / SurfaceMaterialField.GLACIAL_EXPOSURE_SPAN);
        double volcanic = clamp((Math.abs(c.volcanicRelief) - SurfaceMaterialField.VOLCANIC_EXPOSURE)
                / SurfaceMaterialField.VOLCANIC_EXPOSURE_SPAN);
        double high = clamp((c.elevation01 - SurfaceMaterialField.ELEVATION_EXPOSURE)
                / SurfaceMaterialField.ELEVATION_EXPOSURE_SPAN);
        double mx = Math.max(steep, Math.max(glacial, Math.max(volcanic, high)));
        if (mx == steep) {
            return "slope";
        }
        return mx == glacial ? "glacialRelief" : mx == volcanic ? "volcanicRelief" : "elevation01";
    }

    private static double clamp(double v) {
        return v < 0.0 ? 0.0 : (v > 1.0 ? 1.0 : v);
    }

    /**
     * WHICH branch of {@code roleAt} elected the role — read back from the SAME predicates the
     * production method tests, in the same order, so the attribution is a measurement of the code
     * rather than a second opinion about it.
     */
    private static String branchOf(WorldgenColumnSample c, MaterialRole role, PlanetSurface surface) {
        if (role == null) {
            return "no-role";
        }
        if (SurfaceMaterialField.snowAccumulation(c) > SurfaceMaterialField.SNOW_ACCUMULATION) {
            return "1:snow->PRIMARY_SURFACE";
        }
        if (Math.abs(c.volcanicRelief) > 8.0
                || c.volcanicIntensity > SurfaceMaterialField.GEOTHERMAL_INTENSITY) {
            return "2:geothermal->GEOTHERMAL";
        }
        if (SurfaceMaterialField.rockExposure(c) >= 1.0) {
            return "3:rockExposure>=1->MOUNTAIN";
        }
        if (MaterialSemantics.canHostErg(surface) && Math.abs(c.duneRelief) > 3.0) {
            return "4:erg|duneRelief>3->SEDIMENT";
        }
        if (c.lakeMask > 0.30 || c.riverMask > 0.45) {
            return "5:lake|river->SEDIMENT";
        }
        if (role == MaterialRole.SOIL) {
            return "6:organic->SOIL";
        }
        if (c.spireIntensity >= SurfaceMaterialField.SPIRE_STRUCTURE
                || c.crystalIntensity > SurfaceMaterialField.CRYSTAL_INTENSITY) {
            return "7:crystal->CRYSTAL";
        }
        if (c.elevation01 > 0.70) {
            return "8:elevation>0.70->MOUNTAIN";
        }
        return "9:default->PRIMARY_SURFACE";
    }
// ------------------------------------------------------------------ H0c role pools on the red worlds

    /**
     * H0c — WHICH materials each role may legally resolve to on the two red rocky worlds.
     *
     * <p>H0b measured that the non-rock columns arrive through role SOIL carrying FROZEN_SNOW
     * blocks. This prints the candidate table itself, so it is visible whether that table is
     * legitimately open or whether the snow got in through admission.
     */
    @Test
    void h0c_rolePoolsOnRedRockyWorlds() throws IOException {
        LINES.clear();
        out("### ACT-H H0c ROLE POOLS on the RED rocky worlds (measured)");
        for (int wi : new int[]{1, 2}) {
            World world = ROCKIES.get(wi);
            long seed = 0x38E400L + wi * 7919L;
            PlanetPhysicalProfile phys = profile(world);
            out("");
            out("== world=" + world.name() + "  seed=0x" + Long.toHexString(seed)
                    + "  surface=" + world.surface()
                    + "  temp01=" + f(world.temp()) + "  hum01=" + f(world.hum())
                    + "  water=" + f(world.water()));
            for (MaterialRole role : MaterialRole.values()) {
                MaterialVariantField field = MaterialVariantField.forRole(phys, role, seed, null);
                if (field == null || field.size() == 0) {
                    out("   " + String.format(Locale.ROOT, "%-16s EMPTY", role.name()));
                    continue;
                }
                StringBuilder sb = new StringBuilder();
                for (int i = 0; i < field.size(); i++) {
                    PlanetMaterial m = field.at(i);
                    if (i > 0) {
                        sb.append("  ");
                    }
                    MaterialSemanticFamily fam = MaterialSemantics.familyOf(m);
                    sb.append(m.id()).append('/').append(fam)
                            .append(fam != null && ROCKY.matches(fam) ? " [ROCK]" : "");
                }
                out("   " + String.format(Locale.ROOT, "%-16s n=%d  %s",
                        role.name(), field.size(), sb));
            }
        }
        out("");
        out("== MaterialSemantics.mayLead(FROZEN_SNOW, role, SOLID_ROCKY) — the gate under question");
        for (MaterialRole role : MaterialRole.values()) {
            out("   " + String.format(Locale.ROOT,
                    "%-16s mayLead(FROZEN_SNOW, role, SOLID_ROCKY)=%s   mayLead(SEDIMENT,..)=%s",
                    role.name(),
                    MaterialSemantics.mayLead(MaterialSemanticFamily.FROZEN_SNOW, role,
                            PlanetSurface.SOLID_ROCKY),
                    MaterialSemantics.mayLead(MaterialSemanticFamily.SEDIMENT, role,
                            PlanetSurface.SOLID_ROCKY)));
        }
        flush("H0c");
    }
// ------------------------------------------------------------------ H0d saturation + growing outsider

    /**
     * H0d — for each red world: is the family SATURATED, and which material OUTSIDE it grows
     * toward the high half. This is the ceiling-vs-leak question stated as a measurement.
     */
    @Test
    void h0d_saturationAndGrowingOutsider() throws IOException {
        LINES.clear();
        out("### ACT-H H0d SATURATION and GROWING OUTSIDER per red world (measured)");
        out("SATURATED threshold = " + SATURATED);
        for (int wi : new int[]{1, 2}) {
            World world = ROCKIES.get(wi);
            long seed = 0x38E400L + wi * 7919L;
            Result r = measure(world, seed, ROCKY, Signal.ROCK_EXPOSURE, "ROCKY");
            double min = Math.min(r.low(), r.high());
            out("");
            out("== world=" + world.name() + "  seed=0x" + Long.toHexString(seed));
            out("   low=" + f(r.low()) + "  high=" + f(r.high()) + "  min=" + f(min));
            out("   saturated (low >= " + SATURATED + ")? " + (r.low() >= SATURATED));
            out("   headroom left in the LOW half = " + f(1.0 - r.low()));
            out("   OUTSIDE family LOW  = " + pct(r.lowOutside(), r.lowN()));
            out("   OUTSIDE family HIGH = " + pct(r.highOutside(), r.highN()));
            List<String> growing = new ArrayList<>();
            for (Map.Entry<String, Integer> e : r.highOutside().entrySet()) {
                double hi = e.getValue() / (double) r.highN();
                double lo = r.lowOutside().getOrDefault(e.getKey(), 0) / (double) r.lowN();
                if (hi - lo > 0.002) {
                    growing.add(String.format(Locale.ROOT, "%s %.2f%%->%.2f%% (+%.2f pp)",
                            e.getKey(), 100 * lo, 100 * hi, 100 * (hi - lo)));
                }
            }
            out("   materials OUTSIDE the family that GROW toward the high half: "
                    + (growing.isEmpty() ? "none" : String.join(" | ", growing)));
        }
        flush("H0d");
    }

// ------------------------------------------------------------------ H0e the ICE regression check

    /**
     * H0e — DID the CRYOGENIC ceiling change the ice-shell contract?
     *
     * <p>{@code ActAIcedGateAudit} asserts the frozen family holds >= 40% of every real SOLID_ICE
     * shell. The ACT-H change refuses CRYOGENIC material above temperature01 0.35 on EVERY tier,
     * and an ice world sits near 0.30..0.34 — so this measures each real ice shell's temperature01
     * and its distance to that bound, which is the input that test judges on.
     */
    @Test
    void h0e_iceShellCeilingMargin() throws IOException {
        LINES.clear();
        out("### ACT-H H0e ICE-SHELL COLD-BAND CHECK (measured)");
        out("The ACT-H bound admits a CRYOGENIC material only when profile.isColdWorld()");
        out("is true. Each real SOLID_ICE shell of seed 0, and its distance to that decision.");
        for (int[] id : new int[][]{{0, 1}, {7, 2}, {15, 2}, {0, 2}, {0, 4}, {3, 2}}) {
            var profile =
                    com.modscreating.unlimitedspace.core.worldgen.DiagHMeasurementHarnessAccess
                            .profileOf(id[0], id[1], 0L);
            if (profile.properties().surface() != PlanetSurface.SOLID_ICE) {
                continue;
            }
            var phys = profile.geology().physical();
            out(String.format(Locale.ROOT,
                    "   seed=0 id=%d_%d  temp01=%.4f  band=%s  isColdWorld=%s  cryoAdmissible=%s",
                    id[0], id[1], phys.temperature(), phys.temperatureBand(),
                    phys.isColdWorld(), phys.isColdWorld()));
        }
        flush("H0e");
    }

// ------------------------------------------------------------------ H0f the regressed ice shell

    /**
     * H0f — WHY one real ice shell lost its frozen family.
     *
     * <p>{@code ActAIcedGateAudit} measured {@code SOLID_ICE_system_0003_planet_02} at frozen
     * 0.000 / DARK_ROCK 85.3% after the ACT-H bound. This prints that world's own numbers, so the
     * ceiling is compared against a real ice shell rather than assumed to clear it.
     */
    @Test
    void h0f_regressedIceShellTemperature() throws IOException {
        LINES.clear();
        out("### ACT-H H0f REGRESSED ICE SHELL (measured)");
        out("The first version of the ACT-H bound used the absolute constant 0.35 and this");
        out("shell lost its whole frozen family. Its own numbers:");
        for (int[] id : new int[][]{{3, 2}, {0, 1}, {7, 2}, {15, 2}, {0, 2}, {0, 4}}) {
            var profile =
                    com.modscreating.unlimitedspace.core.worldgen.DiagHMeasurementHarnessAccess
                            .profileOf(id[0], id[1], 0L);
            var phys = profile.geology().physical();
            out(String.format(Locale.ROOT,
                    "   seed=0 id=%d_%d  surface=%s  temp01=%.4f  band=%s  isColdWorld=%s"
                            + "  margin to the 0.35 constant=%+.4f",
                    id[0], id[1], profile.properties().surface(), phys.temperature(),
                    phys.temperatureBand(), phys.isColdWorld(),
                    0.35 - phys.temperature()));
        }
        flush("H0f");
    }

    // ------------------------------------------------------------------ I0 the saturated-branch table

    /** ACT-I: the same tolerance the test's saturated branch now uses. */
    private static final double HEADROOM = 0.005;

    /**
     * I0 — the saturated-branch decision table: every world judged under BOTH tolerances.
     *
     * <p>Prints, for each of the 25 correlations, whether it is saturated, which branch it takes,
     * and whether it passes under the OLD tolerance ({@code 1e-9}) and the NEW one ({@code 0.005}).
     * The point is to see exactly which worlds moved and by how much — a table, not a verdict.
     */
    @Test
    void i0_saturatedBranchDecisionTable() throws IOException {
        LINES.clear();
        out("### ACT-I I0 SATURATED-BRANCH DECISION TABLE (measured)");
        out("OLD tolerance = 1e-9 (exact)      NEW tolerance = HEADROOM = " + HEADROOM);
        out("SATURATED threshold = " + SATURATED);
        List<Result> results = new ArrayList<>();
        results.addAll(familyRuns());
        out("");
        out(String.format(Locale.ROOT, "%-44s %-10s %8s %8s %9s %6s %6s %6s",
                "correlation", "world", "low", "high", "shortfall", "sat", "OLD", "NEW"));
        int moved = 0, redNew = 0, redOld = 0;
        for (Result r : results) {
            boolean saturated = r.low() >= SATURATED;
            boolean oldPass = saturated ? r.high() >= r.low() - 1e-9 : r.high() > r.low();
            boolean newPass = saturated ? r.high() >= r.low() - HEADROOM : r.high() > r.low();
            if (oldPass != newPass) {
                moved++;
            }
            if (!newPass) {
                redNew++;
            }
            if (!oldPass) {
                redOld++;
            }
            out(String.format(Locale.ROOT, "%-44s %-10s %8s %8s %9s %6s %6s %6s",
                    r.label(), r.world(), f(r.low()), f(r.high()),
                    f(Math.max(0.0, r.low() - r.high())),
                    saturated ? "yes" : "no",
                    oldPass ? "PASS" : "RED", newPass ? "PASS" : "RED"));
        }
        out("");
        out("== worlds whose verdict CHANGED with the new tolerance: " + moved);
        out("== RED under OLD: " + redOld + "   RED under NEW: " + redNew);
        flush("I0");
        assertTrue(results.size() == 25, "the table must cover every correlation: " + results.size());
    }

    /** The same 25 measurements the map takes, without writing the map file. */
    private static List<Result> familyRuns() {
        List<Result> results = new ArrayList<>();
        for (int i = 0; i < DESERTS.size(); i++) {
            results.add(measure(DESERTS.get(i), 0x38E100L + i * 7919L,
                    SAND_OR_SEDIMENT, Signal.SEDIMENT, "DESERT sedimentShare -> sand/sediment"));
        }
        for (int i = 0; i < VOLCANICS.size(); i++) {
            results.add(measure(VOLCANICS.get(i), 0x38E200L + i * 7919L,
                    VOLCANIC_FAMILY, Signal.VOLCANIC, "VOLCANIC volcanicIntensity -> dark/ash"));
        }
        for (int i = 0; i < ICES.size(); i++) {
            long seed = 0x38E300L + i * 7919L;
            results.add(measure(ICES.get(i), seed, FROZEN, Signal.SNOW,
                    "ICE snowAccumulation -> snow-family does not fall"));
            results.add(measure(ICES.get(i), seed, ROCKY, Signal.ROCK_EXPOSURE,
                    "ICE rockExposure -> rock-family share rises"));
        }
        for (int i = 0; i < ROCKIES.size(); i++) {
            results.add(measure(ROCKIES.get(i), 0x38E400L + i * 7919L,
                    ROCKY, Signal.ROCK_EXPOSURE, "ROCKY rockExposure -> rock dominance rises"));
        }
        return results;
    }
}