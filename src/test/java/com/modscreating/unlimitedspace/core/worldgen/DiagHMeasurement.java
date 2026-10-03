package com.modscreating.unlimitedspace.core.worldgen;

import com.modscreating.unlimitedspace.core.galaxy.CelestialObject;
import com.modscreating.unlimitedspace.core.galaxy.Galaxy;
import com.modscreating.unlimitedspace.core.galaxy.ObjectKind;
import com.modscreating.unlimitedspace.core.planets.PlanetId;
import com.modscreating.unlimitedspace.core.planets.PlanetSurface;
import com.modscreating.unlimitedspace.core.planets.PlanetType;
import com.modscreating.unlimitedspace.core.worldgen.admissibility.PlanetAdmissibility;
import com.modscreating.unlimitedspace.core.worldgen.biome.V3ColumnSampler;
import com.modscreating.unlimitedspace.core.worldgen.biome.WorldgenColumnSample;
import com.modscreating.unlimitedspace.core.worldgen.fluids.WaterPhaseModel;
import com.modscreating.unlimitedspace.core.worldgen.hydrology.HydrologyField;
import com.modscreating.unlimitedspace.core.worldgen.materials.MaterialRole;
import com.modscreating.unlimitedspace.core.worldgen.materials.MaterialSemanticFamily;
import com.modscreating.unlimitedspace.core.worldgen.materials.MaterialSemantics;
import com.modscreating.unlimitedspace.core.worldgen.materials.MaterialVariantField;
import com.modscreating.unlimitedspace.core.worldgen.materials.PlanetMaterial;
import com.modscreating.unlimitedspace.core.worldgen.profile.PlanetPhysicalProfile;
import com.modscreating.unlimitedspace.core.worldgen.surface.SurfaceCategory;
import com.modscreating.unlimitedspace.core.worldgen.terrain.TerrainShaper;
import com.modscreating.unlimitedspace.tools.MaterialPreviewChannels;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

/**
 * DIAG-H MEASUREMENT HARNESS — test tree only, production code untouched.
 *
 * <p>Every number this class prints is produced by THIS code against the CURRENT tree, in this
 * JVM run. Nothing is read from a previous preview or a previous log. Anything the harness cannot
 * measure is reported as NOT MEASURED together with the reason, never estimated.
 */
@Tag("audit")
class DiagHMeasurement {

    // ------------------------------------------------------------------ configuration

    static final long SEED_A = 0L;
    static final long SEED_B = 403244903253430305L;
    /** Systems scanned per seed for the population table. */
    static final int SYSTEMS = 48;
    /** The exact grid FinalWorldgenPackage used, so its audit files are comparable. */
    static final int GRID = 100;
    static final int STEP = 160;
    /** The three gates p.2 asks for, applied to the SAME production column channel. */
    static final double[] GATES = {0.0, 0.02, 0.05};

    static final int[][] SEED_B_WORLDS = {{14, 1}, {34, 0}};
    static final int[][] VOLCANIC_WORLDS = {{2, 0}, {4, 0}, {6, 1}, {11, 2}, {14, 2}};
    static final int[][] ICE_WORLIDS = {{0, 1}, {7, 2}, {15, 2}, {0, 2}, {0, 4}};

    private static final List<String> LINES = new ArrayList<>();

    private static void out(String s) {
        LINES.add(s);
        System.out.println("[DIAGH] " + s);
    }

    private static String label() {
        return System.getProperty("diagh.label", System.getenv().getOrDefault("DIAGH_LABEL", "run"));
    }

    private static void flush() throws IOException {
        File dir = new File("docs", "diag");
        Files.createDirectories(dir.toPath());
        File f = new File(dir, "raw-" + label() + ".txt");
        Files.write(f.toPath(), LINES, StandardCharsets.UTF_8);
        System.out.println("[DIAGH] WRITTEN " + f.getAbsolutePath());
    }

    private static String key(PlanetWorldgenProfile p, long seed) {
        return "(seed=" + seed + ", " + p.planetId().code() + ")";
    }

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
            if (i >= 10) {
                break;
            }
        }
        return sb.toString();
    }
// ------------------------------------------------------------------ production wiring

    private static TerrainShaper shaperOf(PlanetWorldgenProfile p) {
        return TerrainShaper.create(null, p.planetSeed(), p.geology().physical(),
                p.geology().provinces(), p.geology().terrainSignature(),
                p.baseHeight(), p.amplitude(), null, p.geology().geography(),
                p.geology().climate());
    }

    /** The world addressed by (system, orbit) on the given seed, exactly as production resolves it. */
    private static PlanetWorldgenProfile profileOf(int system, int orbit, long seed) {
        return ActCRealWorlds.profileOf(system, orbit, seed);
    }

    private static V3ColumnSampler samplerOf(PlanetWorldgenProfile p) {
        return ActCRealWorlds.samplerFor(p);
    }

    private static MaterialVariantField[] tablesOf(PlanetWorldgenProfile p) {
        return ActCRealWorlds.tablesFor(p);
    }

    /** Iterate every planet of the first {@link #SYSTEMS} systems, in canonical order. */
    private static List<PlanetWorldgenProfile> population(long seed) {
        List<PlanetWorldgenProfile> out = new ArrayList<>();
        Galaxy galaxy = Galaxy.from(seed);
        for (int system = 0; system < SYSTEMS; system++) {
            if (!galaxy.exists(system)) {
                continue;
            }
            var sys = galaxy.getStarSystem(galaxy.systemId(system));
            for (CelestialObject obj : sys.canonicalCelestialObjects()) {
                if (obj.kind() != ObjectKind.PLANET) {
                    continue;
                }
                PlanetId pid = obj.planet().id();
                PlanetWorldgenProfile p = PlanetWorldgenProfile.from(pid, seed);
                if (p.geology() == null || p.geology().physical() == null) {
                    continue;
                }
                out.add(p);
            }
        }
        return out;
    }
// ------------------------------------------------------------------ p.1 population

    /**
     * p.1 — the population of both seeds, grouped by {@link PlanetType}.
     *
     * <p>waterPhase / organicPossible / liquidWaterPossible are read from the production
     * authorities ({@link WaterPhaseModel}, {@link PlanetAdmissibility}); allowsLiquidRivers is
     * the REAL method call on the world's own production HydrologyField, never a restatement.
     */
    @Test
    void p1_populationOfBothSeedsByPlanetType() throws IOException {
        LINES.clear();
        out("### P1 POPULATION (measured, current tree)");
        out("systems scanned per seed = " + SYSTEMS);
        for (long seed : new long[]{SEED_A, SEED_B}) {
            List<PlanetWorldgenProfile> worlds = population(seed);
            Map<PlanetType, Integer> byType = new EnumMap<>(PlanetType.class);
            Map<PlanetType, Map<String, Integer>> phaseByType = new EnumMap<>(PlanetType.class);
            Map<PlanetType, int[]> gates = new EnumMap<>(PlanetType.class);
            int forest = 0;
            int liquidNonOceanic = 0;
            int oceans = 0;
            for (PlanetWorldgenProfile p : worlds) {
                PlanetType type = p.properties().type();
                PlanetSurface surface = p.properties().surface();
                PlanetPhysicalProfile phys = p.geology().physical();
                PlanetAdmissibility adm = PlanetAdmissibility.of(phys, surface);
                WaterPhaseModel.Phase phase = WaterPhaseModel.ofProfile(phys);
                // the REAL production method, called on the REAL world hydrology
                boolean allowsRivers = false;
                boolean shaperOk = false;
                TerrainShaper sh = shaperOf(p);
                if (sh != null && sh.hydrology() != null) {
                    shaperOk = true;
                    allowsRivers = sh.hydrology().allowsLiquidRivers();
                }
                byType.merge(type, 1, Integer::sum);
                phaseByType.computeIfAbsent(type, k -> new TreeMap<>())
                        .merge(phase == null ? "null" : phase.name(), 1, Integer::sum);
                int[] g = gates.computeIfAbsent(type, k -> new int[4]);
                if (adm.organicPossible()) {
                    g[0]++;
                }
                if (adm.liquidWaterPossible()) {
                    g[1]++;
                }
                if (allowsRivers) {
                    g[2]++;
                }
                if (!shaperOk) {
                    g[3]++;
                }
                if (type == PlanetType.FOREST) {
                    forest++;
                }
                if (phase != null && phase.allowsLiquid() && surface != PlanetSurface.OCEANIC) {
                    liquidNonOceanic++;
                }
                if (surface == PlanetSurface.OCEANIC) {
                    oceans++;
                }
            }
            out("");
            out("== seed " + seed + "  worlds=" + worlds.size());
            out(String.format(Locale.ROOT,
                    "%-10s %6s %-34s %8s %8s %8s %6s",
                    "PlanetType", "n", "waterPhase", "organic", "liquidW", "rivals", "noShpr"));
            for (PlanetType type : PlanetType.values()) {
                Integer n = byType.get(type);
                if (n == null) {
                    continue;
                }
                StringBuilder phases = new StringBuilder();
                for (Map.Entry<String, Integer> e : phaseByType.get(type).entrySet()) {
                    if (phases.length() > 0) {
                        phases.append("/");
                    }
                    phases.append(e.getKey()).append("=").append(e.getValue());
                }
                int[] g = gates.get(type);
                out(String.format(Locale.ROOT,
                        "%-10s %6d %-34s %8d %8d %8d %6d",
                        type.name(), n, phases.toString(), g[0], g[1], g[2], g[3]));
            }
            out("COUNTERS FOREST(PlanetType) = " + forest);
            out("COUNTERS LIQUID && non-OCEANIC = " + liquidNonOceanic);
            out("COUNTERS surface==OCEANIC = " + oceans);
        }
        flush();
    }
// ------------------------------------------------------------------ p.2 river / lake masks

    /**
     * p.2 — riverMaskShare / lakeMaskShare on the two named worlds of seed B, at the three gates.
     *
     * <p>grid = 100x100, step 160 blocks, identical to FinalWorldgenPackage, so the numbers are
     * directly comparable with the quoted feature-audit.txt lines.
     */
    @Test
    void p2_riverLakeMaskSharesOnSeedB() throws IOException {
        LINES.clear();
        out("### P2 RIVER / LAKE MASK SHARES (measured, current tree)");
        out("grid " + GRID + "x" + GRID + " step " + STEP + "  gates = >0, >=0.02, >=0.05");
        for (int[] w : SEED_B_WORLDS) {
            PlanetWorldgenProfile p = profileOf(w[0], w[1], SEED_B);
            V3ColumnSampler sampler = samplerOf(p);
            if (sampler == null) {
                out(key(p, SEED_B) + "  sampler == null -> NOT MEASURED");
                continue;
            }
            int n = GRID * GRID;
            int[] river = new int[GATES.length];
            int[] lake = new int[GATES.length];
            int[] either = new int[GATES.length];
            int[] bothZero = new int[GATES.length];
            int half = GRID / 2;
            WorldgenColumnSample col = new WorldgenColumnSample();
            for (int iz = 0; iz < GRID; iz++) {
                for (int ix = 0; ix < GRID; ix++) {
                    sampler.sampleColumn((ix - half) * STEP, (iz - half) * STEP, col);
                    for (int g = 0; g < GATES.length; g++) {
                        boolean r = col.riverMask > GATES[g];
                        boolean l = col.lakeMask > GATES[g];
                        if (r) {
                            river[g]++;
                        }
                        if (l) {
                            lake[g]++;
                        }
                        if (r || l) {
                            either[g]++;
                        }
                        if (!r && !l) {
                            bothZero[g]++;
                        }
                    }
                }
            }
            out("");
            out("== " + key(p, SEED_B) + "  surface=" + p.properties().surface()
                    + "  type=" + p.properties().type()
                    + "  amplitude=" + f(p.amplitude()));
            for (int g = 0; g < GATES.length; g++) {
                out(String.format(Locale.ROOT,
                        "   gate>%s  riverMaskShare=%s lakeMaskShare=%s max(r,l)>=gate=%s bothZero=%s",
                        f(GATES[g]), f(river[g] / (double) n), f(lake[g] / (double) n),
                        f(either[g] / (double) n), f(bothZero[g] / (double) n)));
            }
        }
        flush();
    }
// ------------------------------------------------------------------ p.3 water ablation

    /** The production gate constant, restated here only so the harness needs no Minecraft class. */
    private static final double PROD_HYDROLOGY_MASK_GATE = 0.02;

    /**
     * p.3a — the water ablation on the two named worlds of seed B.
     *
     * <p>MEASURED is the column-level decision the production gate makes, read from the production
     * column channel: {@code mask = max(riverMask, lakeMask)}, the mask gate and {@code h > sea}.
     * The {@code setBlockState} stage is NOT MEASURED; the probe below prints the actual
     * reachability failure so the reason is evidence rather than an assertion.
     */
    @Test
    void p3a_waterAblationOnSeedBWorlds() throws IOException {
        LINES.clear();
        out("### P3A WATER ABLATION (measured, current tree)");
        out("REACHABILITY PROBE of production PlanetFeaturePlacer.applyHydrologyWater:");
        try {
            Class<?> c = Class.forName(
                    "com.modscreating.unlimitedspace.worldgen.planet.PlanetFeaturePlacer");
            out("   production class loaded: " + c.getName());
            out("   its declared methods include applyHydrologyWater: "
                    + java.util.Arrays.stream(c.getDeclaredMethods())
                    .anyMatch(m -> m.getName().equals("applyHydrologyWater")));
            out("   invocation: NOT ATTEMPTED - it needs a live ChunkAccess and a bootstrapped"
                    + " Minecraft registry, absent from the plain JUnit lane");
        } catch (Throwable t) {
            out("   NOT REACHABLE from the JUnit lane: " + t.getClass().getName()
                    + ": " + t.getMessage());
            out("   cause: " + (t.getCause() == null ? "(none)"
                    : t.getCause().getClass().getName() + ": " + t.getCause().getMessage()));
            out("   => the setBlockState stage is NOT MEASURED, reason printed above");
        }
        out("");
        out("column-level decision of the production gate, gate = " + PROD_HYDROLOGY_MASK_GATE);
        for (int[] w : SEED_B_WORLDS) {
            PlanetWorldgenProfile p = profileOf(w[0], w[1], SEED_B);
            V3ColumnSampler sampler = samplerOf(p);
            if (sampler == null) {
                out(key(p, SEED_B) + "  sampler == null -> NOT MEASURED");
                continue;
            }
            int sea = (int) Math.round(p.seaLevel());
            int n = GRID * GRID;
            int half = GRID / 2;
            int colsAbove = 0, colsZero = 0, colsBetween = 0, colsBelowSea = 0;
            WorldgenColumnSample col = new WorldgenColumnSample();
            for (int iz = 0; iz < GRID; iz++) {
                for (int ix = 0; ix < GRID; ix++) {
                    sampler.sampleColumn((ix - half) * STEP, (iz - half) * STEP, col);
                    double mask = Math.max(col.riverMask, col.lakeMask);
                    if (mask == 0.0) {
                        colsZero++;
                        continue;
                    }
                    if (mask < PROD_HYDROLOGY_MASK_GATE) {
                        colsBetween++;
                        continue;
                    }
                    if (col.height <= sea) {
                        colsBelowSea++;
                        continue;
                    }
                    colsAbove++;
                }
            }
            out("");
            out("== " + key(p, SEED_B) + "  sea=" + sea + "  columns=" + n);
            out("   max(river,lake) >= gate AND height > sea : " + colsAbove
                    + "   (" + f(colsAbove / (double) n) + ")  <- standing-liquid candidates");
            out("   max(river,lake) == 0                      : " + colsZero
                    + "   (" + f(colsZero / (double) n) + ")  -> 0 standing liquid by the gate");
            out("   0 < max(river,lake) < gate (not a channel) : " + colsBetween
                    + "   (" + f(colsBetween / (double) n) + ")");
            out("   mask >= gate but height <= sea (sea owns) : " + colsBelowSea
                    + "   (" + f(colsBelowSea / (double) n) + ")");
        }
        flush();
    }
/**
 * p.3b — the river incision depth before / after ACT-D (c) on three REAL worlds with A &lt; 40.
 *
 * <p>"after" is the production call {@code HydrologyField.riverCarve(x,z,valley)} read over the
 * standard grid. "before" recomputes the same MEASURED channels (riverStrength, valley envelope)
 * with the pre-ACT-D constant budget {@code HydrologyField.RIVER_CARVE_MAX_BLOCKS}, which is the
 * factor that revision multiplied by (verified in the f87fe43 blob of the same file).
 */
    @Test
    void p3b_riverIncisionDepthBeforeAndAfterActD() throws IOException {
        LINES.clear();
        out("### P3B RIVER INCISION DEPTH before/after ACT-D(c) (measured, current tree)");
        out("real worlds with amplitude < 40, first three that the PRODUCTION hydrology actually"
                + " allows rivers on, in canonical order, seed 0");
        out("legacy budget constant RIVER_CARVE_MAX_BLOCKS = " + HydrologyField.RIVER_CARVE_MAX_BLOCKS);
        out("");
        out("PHASE 1 - amplitude < 40 population and the real allowsLiquidRivers() gate:");
        List<PlanetWorldgenProfile> candidates = new ArrayList<>();
        for (PlanetWorldgenProfile p : population(SEED_A)) {
            if (p.amplitude() >= 40.0) {
                continue;
            }
            TerrainShaper sh = shaperOf(p);
            boolean rivers = sh != null && sh.hydrology() != null
                    && sh.hydrology().allowsLiquidRivers();
            out("   " + key(p, SEED_A) + "  amplitude=" + f(p.amplitude())
                    + "  budget=" + f(sh == null || sh.hydrology() == null
                    ? 0.0 : sh.hydrology().riverCarveMaxBlocks())
                    + "  allowsLiquidRivers=" + rivers);
            if (rivers) {
                candidates.add(p);
            }
        }
        out("   worlds with amplitude < 40 AND allowsLiquidRivers = " + candidates.size());
        int found = 0;
        for (PlanetWorldgenProfile p : candidates) {
            if (found >= 3) {
                break;
            }
            V3ColumnSampler sampler = samplerOf(p);
            TerrainShaper sh = shaperOf(p);
            if (sampler == null || sh == null || sh.hydrology() == null) {
                continue;
            }
            double legacy = HydrologyField.RIVER_CARVE_MAX_BLOCKS;
            double maxAfter = 0.0;
            double maxBefore = 0.0;
            double sumAfter = 0.0;
            double sumBefore = 0.0;
            int cells = 0;
            int half = GRID / 2;
            WorldgenColumnSample col = new WorldgenColumnSample();
            for (int iz = 0; iz < GRID; iz++) {
                for (int ix = 0; ix < GRID; ix++) {
                    int x = (ix - half) * STEP;
                    int z = (iz - half) * STEP;
                    sampler.sampleColumn(x, z, col);
                    double valley = col.valleyEnvelope;
                    double strength = sh.hydrology().riverStrength(x, z);
                    if (strength <= 0.0) {
                        continue;
                    }
                    double after = sh.hydrology().riverCarve(x, z, valley);
                    double before = strength * (0.5 + 0.5 * valley) * legacy;
                    maxAfter = Math.max(maxAfter, after);
                    maxBefore = Math.max(maxBefore, before);
                    sumAfter += after;
                    sumBefore += before;
                    cells++;
                }
            }
            out("");
            out("== " + key(p, SEED_A) + "  amplitude=" + f(p.amplitude())
                    + "  riverCells=" + cells
                    + "  budget(after)=" + f(sh.hydrology().riverCarveMaxBlocks()));
            out("   max incision BEFORE (legacy constant budget) = " + f(maxBefore));
            out("   max incision AFTER  (production riverCarve)   = " + f(maxAfter));
            out("   mean incision BEFORE = " + f(cells == 0 ? 0 : sumBefore / cells));
            out("   mean incision AFTER  = " + f(cells == 0 ? 0 : sumAfter / cells));
            if (cells > 0) {
                found++;
            } else {
                out("   (no river cells on this world - skipped as a measurement subject)");
            }
        }
        out("");
        out("worlds measured: " + found);
        flush();
    }
// ------------------------------------------------------------------ p.4 / p.5 / p.6 family scans

    /** One real world's measured surface composition on the standard grid. */
    private static void scan(PlanetWorldgenProfile p, long seed, String header) {
        V3ColumnSampler sampler = samplerOf(p);
        if (sampler == null) {
            out(key(p, seed) + "  sampler == null -> NOT MEASURED");
            return;
        }
        MaterialVariantField[] tables = tablesOf(p);
        int n = GRID * GRID;
        int half = GRID / 2;
        Map<String, Integer> blocks = new TreeMap<>();
        Map<String, Integer> families = new TreeMap<>();
        Map<String, Integer> roles = new TreeMap<>();
        Map<String, Integer> categories = new TreeMap<>();
        int[] variant = new int[GRID * GRID];
        WorldgenColumnSample col = new WorldgenColumnSample();
        for (int iz = 0; iz < GRID; iz++) {
            for (int ix = 0; ix < GRID; ix++) {
                int x = (ix - half) * STEP;
                int z = (iz - half) * STEP;
                sampler.sampleColumn(x, z, col);
                int pIdx = iz * GRID + ix;
                categories.merge(col.surfaceCategory == null ? "(none)"
                        : col.surfaceCategory.name(), 1, Integer::sum);
                MaterialVariantField field = col.materialRole == null
                        ? null : tables[col.materialRole.ordinal()];
                int idx = field == null ? -1 : field.index(col, x, z);
                variant[pIdx] = idx + 1;
                if (idx < 0) {
                    blocks.merge("(none)", 1, Integer::sum);
                    roles.merge(col.materialRole == null ? "(none)"
                            : col.materialRole.name(), 1, Integer::sum);
                    continue;
                }
                PlanetMaterial m = field.at(idx);
                blocks.merge(m.id(), 1, Integer::sum);
                MaterialSemanticFamily fam = MaterialSemantics.familyOf(m);
                families.merge(fam == null ? "(none)" : fam.name(), 1, Integer::sum);
                roles.merge(col.materialRole.name(), 1, Integer::sum);
            }
        }
        List<Integer> areas = MaterialPreviewChannels.connectedComponents(variant, GRID);
        int totalArea = 0;
        for (int a : areas) {
            totalArea += a;
        }
        double largest = totalArea == 0 ? 0.0 : areas.get(0) / (double) totalArea;
        out("");
        out("== " + header + "  " + key(p, seed)
                + "  surface=" + p.properties().surface()
                + "  type=" + p.properties().type());
        out("   surfaceCategoryShare = " + pct(categories, n));
        out("   blockShare          = " + pct(blocks, n));
        out("   familyShare         = " + pct(families, n));
        out("   roleShare           = " + pct(roles, n));
        out("   largestComponentShare = " + f(largest)
                + "  (components=" + areas.size() + ", distinctVariants="
                + new java.util.HashSet<>(java.util.Arrays.stream(variant).boxed().toList()).size() + ")");
    }

    /**
     * p.4 — the five ACT-C VOLCANIC worlds of seed 0: surfaceCategory shares (SANDY), the material
     * axis and largestComponentShare.
     */
    @Test
    void p4_volcanicWorldsOfSeedZero() throws IOException {
        LINES.clear();
        out("### P4 VOLCANIC WORLDS (measured, current tree, seed 0)");
        for (int[] w : VOLCANIC_WORLDS) {
            PlanetWorldgenProfile p = profileOf(w[0], w[1], SEED_A);
            if (p.properties().surface() != PlanetSurface.SOLID_VOLCANIC) {
                out("== " + key(p, SEED_A) + "  surface=" + p.properties().surface()
                        + "  NOT SOLID_VOLCANIC -> listed but not a volcanic world");
            }
            scan(p, SEED_A, "VOLCANIC");
        }
        flush();
    }
/**
     * p.5 — the five ICED worlds: largestComponentShare plus the dark rock / stone, calcite and
     * gravel blocks the brief names, read from the measured block histogram.
     */
    @Test
    void p5_icedWorldsOfSeedZero() throws IOException {
        LINES.clear();
        out("### P5 ICED WORLDS (measured, current tree, seed 0)");
        for (int[] w : ICE_WORLIDS) {
            PlanetWorldgenProfile p = profileOf(w[0], w[1], SEED_A);
            if (p.properties().surface() != PlanetSurface.SOLID_ICE) {
                out("== " + key(p, SEED_A) + "  surface=" + p.properties().surface()
                        + "  NOT SOLID_ICE -> listed but not an ice world");
            }
            scan(p, SEED_A, "ICED");
        }
        flush();
    }

    /**
     * p.6 — the rocky world system_0001_p00 of seed 0: its surfaceCategory shares, plus the exact
     * block / family / biome composition of the SANDY columns so the share can be attributed.
     */
    @Test
    void p6_rockySystem0001P00() throws IOException {
        LINES.clear();
        PlanetWorldgenProfile p = profileOf(1, 0, SEED_A);
        out("### P6 ROCKY system_0001_p00 seed 0 (measured, current tree)");
        out("surface=" + p.properties().surface() + "  type=" + p.properties().type()
                + "  amplitude=" + f(p.amplitude()) + "  baseHeight=" + f(p.baseHeight())
                + "  seaLevel=" + f(p.seaLevel()));
        scan(p, SEED_A, "ROCKY");

        // The SANDY columns specifically: which material, which biome, which role.
        V3ColumnSampler sampler = samplerOf(p);
        if (sampler == null) {
            out("sampler == null -> SANDY attribution NOT MEASURED");
            flush();
            return;
        }
        MaterialVariantField[] tables = tablesOf(p);
        Map<String, Integer> sandyBlocks = new TreeMap<>();
        Map<String, Integer> sandyBiomes = new TreeMap<>();
        Map<String, Integer> sandyRoles = new TreeMap<>();
        Map<String, Integer> sandyProvinces = new TreeMap<>();
        int sandy = 0;
        int half = GRID / 2;
        WorldgenColumnSample col = new WorldgenColumnSample();
        for (int iz = 0; iz < GRID; iz++) {
            for (int ix = 0; ix < GRID; ix++) {
                int x = (ix - half) * STEP;
                int z = (iz - half) * STEP;
                sampler.sampleColumn(x, z, col);
                if (col.surfaceCategory != SurfaceCategory.SANDY) {
                    continue;
                }
                sandy++;
                MaterialVariantField field = col.materialRole == null
                        ? null : tables[col.materialRole.ordinal()];
                int idx = field == null ? -1 : field.index(col, x, z);
                sandyBlocks.merge(idx < 0 ? "(none)" : field.at(idx).id(), 1, Integer::sum);
                sandyRoles.merge(col.materialRole == null ? "(none)"
                        : col.materialRole.name(), 1, Integer::sum);
                sandyBiomes.merge(col.biome == null ? "(none)" : col.biome.id(), 1, Integer::sum);
                sandyProvinces.merge(col.macroPreferredGeology == null ? "(none)"
                        : col.macroPreferredGeology.name(), 1, Integer::sum);
            }
        }
        out("");
        out("   SANDY columns = " + sandy + "  (" + f(sandy / (double) (GRID * GRID)) + ")");
        out("   SANDY blockShare    = " + pct(sandyBlocks, Math.max(1, sandy)));
        out("   SANDY roleShare     = " + pct(sandyRoles, Math.max(1, sandy)));
        out("   SANDY biomeShare    = " + pct(sandyBiomes, Math.max(1, sandy)));
        out("   SANDY macroGeology  = " + pct(sandyProvinces, Math.max(1, sandy)));
        flush();
    }
// ------------------------------------------------------------------ p.7 contextExcluded regression

    /** Two real worlds per family, resolved by index into the family's own surface class. */
    private static final PlanetSurface[] P7_FAMILIES = {PlanetSurface.SOLID_ROCKY,
            PlanetSurface.SOLID_DESERT, PlanetSurface.SOLID_ICE, PlanetSurface.OCEANIC};

    /**
     * p.7 — the material histograms of two worlds per family, printed as raw counts and shares.
     *
     * <p>This test ASSERTS NOTHING. Its whole purpose is to be run twice: once on the current tree
     * and once with {@code MaterialVariantField} reverted to f87fe43, so the two files can be
     * diffed. The label (before / after) is passed as {@code -Ddiagh.label} so the two runs land in
     * two different files.
     */
    @Test
    void p7_materialHistogramsForFourFamilies() throws IOException {
        LINES.clear();
        out("### P7 MATERIAL HISTOGRAMS (measured, current tree)");
        out("label = " + label());
        out("2 worlds per family, first two by canonical order, seed 0, grid "
                + GRID + "x" + GRID + " step " + STEP);
        for (PlanetSurface family : P7_FAMILIES) {
            int taken = 0;
            for (PlanetWorldgenProfile p : population(SEED_A)) {
                if (taken >= 2) {
                    break;
                }
                if (p.properties().surface() != family) {
                    continue;
                }
                scan(p, SEED_A, "P7/" + family.name());
                taken++;
            }
            if (taken == 0) {
                out("== P7/" + family.name() + "  NO WORLD of this surface class in the scanned"
                        + " population -> NOT MEASURED");
            }
        }
        flush();
    }

// ------------------------------------------------------------------ p.8 family correlations

    /** One synthetic VOLCANIC world, mirroring MaterialSemanticDistributionTest.volcanics(). */
    private record Synth(String name, double temp, double hum, double water, double tect,
                         double volc, double geo, double ero, double crystal,
                         com.modscreating.unlimitedspace.core.worldgen.relief.ReliefArchetype relief) {
    }

    private static final Synth[] P8_VOLCANICS = {
            new Synth("volcanic-1", 0.88, 0.10, 0.05, 0.85, 0.90, 0.70, 0.40, 0.05,
                    com.modscreating.unlimitedspace.core.worldgen.relief.ReliefArchetype.CANYONLAND),
            new Synth("volcanic-2", 0.80, 0.20, 0.08, 0.75, 0.80, 0.60, 0.45, 0.08,
                    com.modscreating.unlimitedspace.core.worldgen.relief.ReliefArchetype.PLATEAU),
            new Synth("volcanic-3", 0.95, 0.06, 0.03, 0.90, 0.95, 0.80, 0.35, 0.03,
                    com.modscreating.unlimitedspace.core.worldgen.relief.ReliefArchetype.MOUNTAINOUS),
            new Synth("volcanic-4", 0.75, 0.30, 0.12, 0.65, 0.70, 0.55, 0.50, 0.10,
                    com.modscreating.unlimitedspace.core.worldgen.relief.ReliefArchetype.ROLLING),
            new Synth("volcanic-5", 0.85, 0.15, 0.06, 0.95, 0.85, 0.75, 0.30, 0.06,
                    com.modscreating.unlimitedspace.core.worldgen.relief.ReliefArchetype.VOLCANIC)};

    private static PlanetPhysicalProfile synthProfile(Synth s) {
        return new PlanetPhysicalProfile(
                s.temp(), null, s.hum(), 0.6, null, s.water(), s.water() * 0.5, 0.5,
                s.tect(), s.volc(), s.geo(), s.ero(), 0.2, 0.4, 0.3, s.crystal(),
                0.35, 0.1, 0.2, 0.5, 0.5, null, PlanetSurface.SOLID_VOLCANIC);
    }
/**
     * p.8 — the family correlation on the five VOLCANIC worlds: the low / high halves of the
     * volcanicIntensity signal, and WHICH materials sit outside the volcanic family.
     *
     * <p>This replicates the measurement {@code MaterialSemanticDistributionTest} performs, with the
     * same seeds and the same 6000-column grid, so the printed low/high is directly comparable. It
     * also names every material that is NOT {@code VOLCANIC_DARK} / {@code VOLCANIC_ASH}, which is
     * what decides whether the shortfall is a legitimate mix or a family leak.
     */
    @Test
    void p8_volcanicFamilyCorrelationAndOutsideMaterials() throws IOException {
        LINES.clear();
        out("### P8 VOLCANIC FAMILY CORRELATION (measured, current tree)");
        out("seeds and grid identical to MaterialSemanticDistributionTest.familyLevelCorrelationsHold");
        int n = 6000;
        for (int i = 0; i < P8_VOLCANICS.length; i++) {
            Synth s = P8_VOLCANICS[i];
            long seed = 0x38E200L + i * 7919L;
            PlanetPhysicalProfile phys = synthProfile(s);
            MaterialVariantField[] tables = new MaterialVariantField[MaterialRole.values().length];
            for (MaterialRole role : MaterialRole.values()) {
                tables[role.ordinal()] = MaterialVariantField.forRole(phys, role, seed, null);
            }
            V3ColumnSampler sampler =
                    com.modscreating.unlimitedspace.tools.V3PreviewChannels.samplerFor(
                            seed, phys, s.relief());
            double[] sig = new double[n];
            int[] match = new int[n];
            String[] outside = new String[n];
            WorldgenColumnSample col = new WorldgenColumnSample();
            for (int k = 0; k < n; k++) {
                int x = (int) ((k * 397L) % 9000L) - 4500;
                int z = (int) ((k * 641L) % 9000L) - 4500;
                sampler.sampleColumn(x, z, col);
                sig[k] = col.volcanicIntensity;
                MaterialRole role = col.materialRole;
                MaterialVariantField field = role == null ? null : tables[role.ordinal()];
                PlanetMaterial mat = field == null ? null : field.variant(col, x, z);
                MaterialSemanticFamily fam = mat == null ? null : MaterialSemantics.familyOf(mat);
                boolean inFamily = fam == MaterialSemanticFamily.VOLCANIC_DARK
                        || fam == MaterialSemanticFamily.VOLCANIC_ASH;
                match[k] = inFamily ? 1 : 0;
                outside[k] = mat == null ? "(none)" : mat.id() + "[" + fam + "]";
            }
            double[] sorted = sig.clone();
            java.util.Arrays.sort(sorted);
            double median = sorted[sorted.length / 2];
            int lowN = 0, lowM = 0, highN = 0, highM = 0;
            Map<String, Integer> lowOutside = new TreeMap<>();
            Map<String, Integer> highOutside = new TreeMap<>();
            for (int k = 0; k < n; k++) {
                if (sig[k] < median) {
                    lowN++;
                    lowM += match[k];
                    if (match[k] == 0) {
                        lowOutside.merge(outside[k], 1, Integer::sum);
                    }
                } else {
                    highN++;
                    highM += match[k];
                    if (match[k] == 0) {
                        highOutside.merge(outside[k], 1, Integer::sum);
                    }
                }
            }
            double low = lowN == 0 ? 0.0 : (double) lowM / lowN;
            double high = highN == 0 ? 0.0 : (double) highM / highN;
            out("");
            out("== " + s.name() + "  seed=0x" + Long.toHexString(seed)
                    + "  low=" + f(low) + "  high=" + f(high)
                    + "  min(low,high)=" + f(Math.min(low, high))
                    + "  median(volcanicIntensity)=" + f(median));
            out("   low  half columns=" + lowN + "  in-volcanic-family=" + lowM);
            out("   high half columns=" + highN + "  in-volcanic-family=" + highM);
            out("   OUTSIDE volcanic family, LOW  half: " + pct(lowOutside, lowN));
            out("   OUTSIDE volcanic family, HIGH half: " + pct(highOutside, highN));
        }
        flush();
    }
//__NEXT__
}