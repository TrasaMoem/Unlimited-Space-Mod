package com.modscreating.unlimitedspace.core.worldgen;

import com.modscreating.unlimitedspace.core.galaxy.Galaxy;
import com.modscreating.unlimitedspace.core.galaxy.ObjectKind;
import com.modscreating.unlimitedspace.core.planets.PlanetSurface;
import com.modscreating.unlimitedspace.core.worldgen.biome.V3ColumnSampler;
import com.modscreating.unlimitedspace.core.worldgen.biome.WorldgenColumnSample;
import com.modscreating.unlimitedspace.core.worldgen.materials.MaterialRole;
import com.modscreating.unlimitedspace.core.worldgen.materials.MaterialSemanticFamily;
import com.modscreating.unlimitedspace.core.worldgen.materials.MaterialSemantics;
import com.modscreating.unlimitedspace.core.worldgen.materials.MaterialVariantField;
import com.modscreating.unlimitedspace.core.worldgen.materials.PlanetMaterial;
import com.modscreating.unlimitedspace.core.worldgen.materials.SurfaceMaterialField;
import com.modscreating.unlimitedspace.core.worldgen.surface.SurfaceCategory;
import com.modscreating.unlimitedspace.tools.MaterialPreviewChannels;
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

/**
 * ACT-G MEASUREMENT HARNESS — role order and the volcanic / rocky residuals.
 *
 * <p>Every number is produced here against the CURRENT tree on real worlds, keyed by (seed, id).
 * PRODUCER / CONSUMER / FINAL-BLOCK-EFFECT are labelled separately, as in ACT-F.
 */
@Tag("audit")
class ActGRoleOrder {

    static final long SEED = 0L;
    static final int GRID = 100;
    static final int STEP = 160;

    /** The ACT-C volcanic worlds of seed 0, plus the two named residuals. */
    static final int[][] VOLCANIC5 = {{2, 0}, {4, 0}, {6, 1}, {11, 2}, {14, 2}};
    static final int[] ROCKY_RESIDUAL = {1, 0};

    private static final List<String> LINES = new ArrayList<>();

    private static void out(String s) {
        LINES.add(s);
        System.out.println("[ACTG] " + s);
    }

    private static String label() {
        return System.getProperty("actg.label",
                System.getenv().getOrDefault("ACTG_LABEL", "before"));
    }

    private static void flush(String section) throws IOException {
        File dir = new File("docs", "diag");
        Files.createDirectories(dir.toPath());
        File f = new File(dir, "actg-" + label() + "-" + section + ".txt");
        Files.write(f.toPath(), LINES, StandardCharsets.UTF_8);
        System.out.println("[ACTG] WRITTEN " + f.getAbsolutePath());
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

    private static String key(PlanetWorldgenProfile p) {
        return "(seed=" + SEED + ", " + p.planetId().code() + ")";
    }

    private static PlanetWorldgenProfile world(int system, int orbit) {
        return DiagHMeasurementHarnessAccess.profileOf(system, orbit, SEED);
    }

    private static V3ColumnSampler sampler(PlanetWorldgenProfile p) {
        return DiagHMeasurementHarnessAccess.samplerFor(p);
    }
// ------------------------------------------------------------------ G0a

    /**
     * G0a — the volcanic residual {@code system_0002_planet_00}: role and material histograms after
     * ACT-F, plus exactly what occupies the LARGEST connected component (measured at 0.61).
     *
     * <p>A connected component is by definition a set of cells of ONE variant value, so the largest
     * one is identified by that value, and every cell carrying it is labelled: which block, which
     * role elected it, which macro geology owns it, which biome and category it reads as.
     */
    @Test
    void g0a_volcanicResidualComposition() throws IOException {
        LINES.clear();
        out("### ACT-G G0a VOLCANIC RESIDUAL system_0002_planet_00 (measured, label=" + label() + ")");
        PlanetWorldgenProfile p = world(2, 0);
        V3ColumnSampler s = sampler(p);
        out("world " + key(p) + "  surface=" + p.properties().surface());
        if (s == null) {
            out("   sampler == null -> NOT MEASURED");
            flush("G0a");
            return;
        }
        MaterialVariantField[] tables = DiagHMeasurementHarnessAccess.tablesFor(p);
        int n = GRID * GRID;
        int half = GRID / 2;
        Map<String, Integer> roles = new TreeMap<>();
        Map<String, Integer> blocks = new TreeMap<>();
        Map<String, Integer> families = new TreeMap<>();
        int[] variant = new int[n];
        WorldgenColumnSample col = new WorldgenColumnSample();
        for (int iz = 0; iz < GRID; iz++) {
            for (int ix = 0; ix < GRID; ix++) {
                int x = (ix - half) * STEP;
                int z = (iz - half) * STEP;
                s.sampleColumn(x, z, col);
                int idx = iz * GRID + ix;
                MaterialRole role = col.materialRole;
                roles.merge(role == null ? "(none)" : role.name(), 1, Integer::sum);
                MaterialVariantField field = role == null ? null : tables[role.ordinal()];
                int vi = field == null ? -1 : field.index(col, x, z);
                variant[idx] = vi + 1;
                if (vi >= 0) {
                    PlanetMaterial m = field.at(vi);
                    blocks.merge(m.id(), 1, Integer::sum);
                    MaterialSemanticFamily fam = MaterialSemantics.familyOf(m);
                    families.merge(fam == null ? "(none)" : fam.name(), 1, Integer::sum);
                }
            }
        }
        List<Integer> areas = MaterialPreviewChannels.connectedComponents(variant, GRID);
        int total = 0;
        for (int a : areas) {
            total += a;
        }
        double largestShare = areas.isEmpty() ? 0 : areas.get(0) / (double) total;
        out("   CONSUMER roleShare   = " + pct(roles, n));
        out("   FINAL   blockShare  = " + pct(blocks, n));
        out("   FINAL   familyShare = " + pct(families, n));
        out("   FINAL   largestComponentShare = " + f(largestShare)
                + "  components=" + areas.size());
        int bestValue = -1;
        int bestArea = -1;
        for (int[] comp : componentAreasOf(variant)) {
            if (comp[1] > bestArea) {
                bestArea = comp[1];
                bestValue = comp[0];
            }
        }
        out("");
        out("   LARGEST COMPONENT valueIndex=" + bestValue + "  cells=" + bestArea
                + "  (" + f(bestArea / (double) n) + " of the surface)");
        Map<String, Integer> cBlocks = new TreeMap<>();
        Map<String, Integer> cRoles = new TreeMap<>();
        Map<String, Integer> cProvinces = new TreeMap<>();
        Map<String, Integer> cBiomes = new TreeMap<>();
        Map<String, Integer> cCategories = new TreeMap<>();
        int cells = 0;
        for (int iz = 0; iz < GRID; iz++) {
            for (int ix = 0; ix < GRID; ix++) {
                int idx = iz * GRID + ix;
                if (variant[idx] != bestValue) {
                    continue;
                }
                cells++;
                int x = (ix - half) * STEP;
                int z = (iz - half) * STEP;
                s.sampleColumn(x, z, col);
                MaterialRole role = col.materialRole;
                cRoles.merge(role == null ? "(none)" : role.name(), 1, Integer::sum);
                MaterialVariantField field = role == null ? null : tables[role.ordinal()];
                int vi = field == null ? -1 : field.index(col, x, z);
                cBlocks.merge(vi < 0 ? "(none)" : field.at(vi).id(), 1, Integer::sum);
                cProvinces.merge(col.macroPreferredGeology == null ? "(none)"
                        : col.macroPreferredGeology.name(), 1, Integer::sum);
                cBiomes.merge(col.biome == null ? "(none)" : col.biome.id(), 1, Integer::sum);
                cCategories.merge(col.surfaceCategory == null ? "(none)"
                        : col.surfaceCategory.name(), 1, Integer::sum);
            }
        }
        out("   its blockShare    = " + pct(cBlocks, cells));
        out("   its roleShare     = " + pct(cRoles, cells));
        out("   its macroGeology  = " + pct(cProvinces, cells));
        out("   its biomeShare    = " + pct(cBiomes, cells));
        out("   its categoryShare = " + pct(cCategories, cells));
        flush("G0a");
    }
    /** Each entry is {variantValue, area} for one connected component of the variant map. */
    private static List<int[]> componentAreasOf(int[] variant) {
        List<int[]> out = new ArrayList<>();
        boolean[] seen = new boolean[variant.length];
        int[] stack = new int[variant.length];
        for (int start = 0; start < variant.length; start++) {
            if (seen[start]) {
                continue;
            }
            int value = variant[start];
            int top = 0;
            stack[top++] = start;
            seen[start] = true;
            int size = 0;
            while (top > 0) {
                int cur = stack[--top];
                size++;
                int px = cur % GRID;
                int pz = cur / GRID;
                if (px > 0 && !seen[cur - 1] && variant[cur - 1] == value) {
                    seen[cur - 1] = true;
                    stack[top++] = cur - 1;
                }
                if (px < GRID - 1 && !seen[cur + 1] && variant[cur + 1] == value) {
                    seen[cur + 1] = true;
                    stack[top++] = cur + 1;
                }
                if (pz > 0 && !seen[cur - GRID] && variant[cur - GRID] == value) {
                    seen[cur - GRID] = true;
                    stack[top++] = cur - GRID;
                }
                if (pz < GRID - 1 && !seen[cur + GRID] && variant[cur + GRID] == value) {
                    seen[cur + GRID] = true;
                    stack[top++] = cur + GRID;
                }
            }
            out.add(new int[]{value, size});
        }
        return out;
    }

// ------------------------------------------------------------------ G0c

    /**
     * G0c — THE DECIDING MEASUREMENT: on all five volcanic worlds of seed 0, the share of columns
     * where the rock-exposure branch and the geothermal branch of {@code roleAt} BOTH fire.
     *
     * <p>{@code roleAt} tests {@code rockExposure(c) >= 1.0} FIRST (line 108) and only then
     * {@code |volcanicRelief| > 8.0 || volcanicIntensity > GEOTHERMAL_INTENSITY} (line 112). Where
     * both predicates are true, the first one wins and a thermal surface is read as bare bedrock.
     * This counts exactly those columns, per world.
     */
    @Test
    void g0c_rockExposureAndGeothermalOverlap() throws IOException {
        LINES.clear();
        out("### ACT-G G0c rockExposure x geothermal OVERLAP (measured, label=" + label() + ")");
        out("predicate A: rockExposure(c) >= 1.0   (roleAt branch 1 -> MOUNTAIN)");
        out("predicate B: |volcanicRelief| > 8.0 || volcanicIntensity > "
                + SurfaceMaterialField.GEOTHERMAL_INTENSITY + "   (branch 2 -> GEOTHERMAL)");
        out("GEOTHERMAL_INTENSITY = " + SurfaceMaterialField.GEOTHERMAL_INTENSITY);
        for (int[] w : VOLCANIC5) {
            PlanetWorldgenProfile p = world(w[0], w[1]);
            V3ColumnSampler s = sampler(p);
            if (s == null) {
                out("   " + key(p) + "  sampler == null -> NOT MEASURED");
                continue;
            }
            int n = GRID * GRID;
            int half = GRID / 2;
            int a = 0, b = 0, both = 0, aOnly = 0, bOnly = 0, neither = 0;
            int bothMountain = 0, bothGeothermal = 0;
            WorldgenColumnSample col = new WorldgenColumnSample();
            for (int iz = 0; iz < GRID; iz++) {
                for (int ix = 0; ix < GRID; ix++) {
                    s.sampleColumn((ix - half) * STEP, (iz - half) * STEP, col);
                    boolean fireA = SurfaceMaterialField.rockExposure(col) >= 1.0;
                    boolean fireB = Math.abs(col.volcanicRelief) > 8.0
                            || col.volcanicIntensity > SurfaceMaterialField.GEOTHERMAL_INTENSITY;
                    if (fireA) {
                        a++;
                    }
                    if (fireB) {
                        b++;
                    }
                    if (fireA && fireB) {
                        both++;
                        if (col.materialRole == MaterialRole.MOUNTAIN) {
                            bothMountain++;
                        } else if (col.materialRole == MaterialRole.GEOTHERMAL) {
                            bothGeothermal++;
                        }
                    } else if (fireA) {
                        aOnly++;
                    } else if (fireB) {
                        bOnly++;
                    } else {
                        neither++;
                    }
                }
            }
            out("");
            out("== " + key(p) + "  columns=" + n);
            out("   A (rockExposure>=1.0)          = " + a + "  (" + f(a / (double) n) + ")");
            out("   B (volcanicRelief/intensity)    = " + b + "  (" + f(b / (double) n) + ")");
            out("   A AND B  (THE OVERLAP)          = " + both + "  (" + f(both / (double) n) + ")");
            out("   A only                          = " + aOnly);
            out("   B only                          = " + bOnly);
            out("   neither                         = " + neither);
            out("   of the overlap, resolved role: MOUNTAIN=" + bothMountain
                    + "  GEOTHERMAL=" + bothGeothermal
                    + "  other=" + (both - bothMountain - bothGeothermal));
        }
        flush("G0c");
    }
// ------------------------------------------------------------------ G0b

    /**
     * G0b — the rocky residual {@code system_0001_p00}: which branch actually elects SEDIMENT on the
     * columns that read as SANDY, and on the SEDIMENT columns as a whole.
     *
     * <p>The branch predicates are replayed in {@code roleAt}'s own order, so the shares sum to the
     * SEDIMENT share by construction. SANDY columns are attributed by the category layer too,
     * because category and role are elected independently.
     */
    @Test
    void g0b_rockyResidualBranches() throws IOException {
        LINES.clear();
        out("### ACT-G G0b ROCKY RESIDUAL system_0001_p00 (measured, label=" + label() + ")");
        PlanetWorldgenProfile p = world(ROCKY_RESIDUAL[0], ROCKY_RESIDUAL[1]);
        V3ColumnSampler s = sampler(p);
        out("world " + key(p) + "  surface=" + p.properties().surface()
                + "  type=" + p.properties().type());
        if (s == null) {
            out("   sampler == null -> NOT MEASURED");
            flush("G0b");
            return;
        }
        var shaper = com.modscreating.unlimitedspace.core.worldgen.terrain.TerrainShaper.create(null,
                p.planetSeed(), p.geology().physical(), p.geology().provinces(),
                p.geology().terrainSignature(), p.baseHeight(), p.amplitude(), null,
                p.geology().geography(), p.geology().climate());
        var w = shaper == null ? null : shaper.character().weights();
        double erg = w == null ? 0.0 : MaterialSemantics.ergWeight(w.duneWeight(),
                p.properties().surface());
        out("   PRODUCER duneWeight=" + f(w == null ? 0 : w.duneWeight())
                + "  ergWeight=" + f(erg)
                + "  identityFactor="
                + f(MaterialSemantics.duneIdentityFactor(p.properties().surface())));
        int n = GRID * GRID;
        int half = GRID / 2;
        int sediment = 0, sandy = 0;
        int sedBody = 0, sedErg = 0, sedLake = 0, sedRiver = 0, sedOther = 0;
        int sandyFromDuneBody = 0, sandyFromErg = 0, sandyOther = 0;
        Map<String, Integer> sandyRoles = new TreeMap<>();
        Map<String, Integer> sandyProvinces = new TreeMap<>();
        int sandyRoleSediment = 0;
        WorldgenColumnSample col = new WorldgenColumnSample();
        for (int iz = 0; iz < GRID; iz++) {
            for (int ix = 0; ix < GRID; ix++) {
                s.sampleColumn((ix - half) * STEP, (iz - half) * STEP, col);
                boolean bodyBranch = MaterialSemantics.canHostErg(p.properties().surface())
                        && Math.abs(col.duneRelief) > 3.0;
                boolean ergBranch = erg > 0.5 && col.humidity01 < 0.35;
                if (col.materialRole == MaterialRole.SEDIMENT) {
                    sediment++;
                    if (bodyBranch) {
                        sedBody++;
                    } else if (ergBranch) {
                        sedErg++;
                    } else if (col.lakeMask > 0.30) {
                        sedLake++;
                    } else if (col.riverMask > 0.45) {
                        sedRiver++;
                    } else {
                        sedOther++;
                    }
                }
                if (col.surfaceCategory == SurfaceCategory.SANDY) {
                    sandy++;
                    if (bodyBranch) {
                        sandyFromDuneBody++;
                    } else if (ergBranch) {
                        sandyFromErg++;
                    } else {
                        sandyOther++;
                    }
                    sandyRoles.merge(col.materialRole == null ? "(none)"
                            : col.materialRole.name(), 1, Integer::sum);
                    sandyProvinces.merge(col.macroPreferredGeology == null ? "(none)"
                            : col.macroPreferredGeology.name(), 1, Integer::sum);
                    if (col.materialRole == MaterialRole.SEDIMENT) {
                        sandyRoleSediment++;
                    }
                }
            }
        }
        out("");
        out("   CONSUMER SEDIMENT role = " + sediment + "  (" + f(sediment / (double) n) + ")");
        out("   branches: duneBody=" + sedBody + "  erg+dry=" + sedErg + "  lakeMask=" + sedLake
                + "  riverMask=" + sedRiver + "  other=" + sedOther
                + "  sum=" + (sedBody + sedErg + sedLake + sedRiver + sedOther));
        out("");
        out("   CONSUMER SANDY category = " + sandy + "  (" + f(sandy / (double) n) + ")");
        out("   category branches: duneBody=" + sandyFromDuneBody + "  erg+dry=" + sandyFromErg
                + "  other=" + sandyOther);
        out("   of the SANDY columns, roleShare = " + pct(sandyRoles, Math.max(1, sandy)));
        out("   of the SANDY columns, SEDIMENT role = " + sandyRoleSediment
                + "  (" + f(sandyRoleSediment / (double) Math.max(1, sandy)) + ")");
        out("   of the SANDY columns, macroGeology = " + pct(sandyProvinces, Math.max(1, sandy)));
        flush("G0b");
    }
// ------------------------------------------------------------------ role snapshot (before / after)

    /** Two real worlds per family, so a role shift > 3 pp is visible in a single diff. */
    private static final PlanetSurface[] SNAP_FAMILIES = {PlanetSurface.SOLID_ROCKY,
            PlanetSurface.SOLID_DESERT, PlanetSurface.SOLID_ICE, PlanetSurface.OCEANIC};

    /** The first N real worlds of a surface class, in canonical order. */
    private static List<PlanetWorldgenProfile> family(PlanetSurface surface, int n) {
        List<PlanetWorldgenProfile> out = new ArrayList<>();
        Galaxy g = Galaxy.from(SEED);
        for (int system = 0; system < 48 && out.size() < n; system++) {
            if (!g.exists(system)) {
                continue;
            }
            var sys = g.getStarSystem(g.systemId(system));
            for (var obj : sys.canonicalCelestialObjects()) {
                if (out.size() >= n) {
                    break;
                }
                if (obj.kind() != ObjectKind.PLANET) {
                    continue;
                }
                PlanetWorldgenProfile p = PlanetWorldgenProfile.from(obj.planet().id(), SEED);
                if (p.geology() == null || p.properties().surface() != surface) {
                    continue;
                }
                out.add(p);
            }
        }
        return out;
    }

    /**
     * The snapshot G1 requires: two worlds per family, plus the sulfur share on the five volcanic
     * worlds — {@code us.sulfurstone} is reached THROUGH the GEOTHERMAL role that G1 re-orders, so
     * its share is the direct risk of the change.
     */
    @Test
    void g1_roleSnapshotAndSulfur() throws IOException {
        LINES.clear();
        out("### ACT-G G1 ROLE SNAPSHOT + SULFUR (measured, label=" + label() + ")");
        for (PlanetSurface fam : SNAP_FAMILIES) {
            int taken = 0;
            for (PlanetWorldgenProfile p : family(fam, 2)) {
                V3ColumnSampler s = sampler(p);
                if (s == null) {
                    continue;
                }
                MaterialVariantField[] tables = DiagHMeasurementHarnessAccess.tablesFor(p);
                Map<String, Integer> roles = new TreeMap<>();
                Map<String, Integer> sulfur = new TreeMap<>();
                int n = GRID * GRID;
                int half = GRID / 2;
                WorldgenColumnSample col = new WorldgenColumnSample();
                for (int iz = 0; iz < GRID; iz++) {
                    for (int ix = 0; ix < GRID; ix++) {
                        int x = (ix - half) * STEP;
                        int z = (iz - half) * STEP;
                        s.sampleColumn(x, z, col);
                        roles.merge(col.materialRole == null ? "(none)"
                                : col.materialRole.name(), 1, Integer::sum);
                        MaterialVariantField field = col.materialRole == null
                                ? null : tables[col.materialRole.ordinal()];
                        int vi = field == null ? -1 : field.index(col, x, z);
                        if (vi >= 0 && field.at(vi).id().contains("sulfur")) {
                            sulfur.merge(field.at(vi).id() + "@" + col.materialRole.name(),
                                    1, Integer::sum);
                        }
                    }
                }
                out("");
                out("== " + key(p) + "  surface=" + fam + "  columns=" + n);
                out("   roleShare = " + pct(roles, n));
                out("   sulfur    = " + (sulfur.isEmpty() ? "(none)" : pct(sulfur, n)));
                taken++;
            }
            if (taken == 0) {
                out("== " + fam + "  no world of this class -> NOT MEASURED");
            }
        }
        out("");
        out("== SULFUR ON THE FIVE VOLCANIC WORLDS (the GEOTHERMAL path G1 re-orders)");
        for (int[] w : VOLCANIC5) {
            PlanetWorldgenProfile p = world(w[0], w[1]);
            V3ColumnSampler s = sampler(p);
            if (s == null) {
                out("   " + key(p) + "  sampler == null -> NOT MEASURED");
                continue;
            }
            MaterialVariantField[] tables = DiagHMeasurementHarnessAccess.tablesFor(p);
            Map<String, Integer> sulfur = new TreeMap<>();
            Map<String, Integer> roles = new TreeMap<>();
            int n = GRID * GRID;
            int half = GRID / 2;
            int sulfurCols = 0;
            WorldgenColumnSample col = new WorldgenColumnSample();
            for (int iz = 0; iz < GRID; iz++) {
                for (int ix = 0; ix < GRID; ix++) {
                    int x = (ix - half) * STEP;
                    int z = (iz - half) * STEP;
                    s.sampleColumn(x, z, col);
                    roles.merge(col.materialRole == null ? "(none)"
                            : col.materialRole.name(), 1, Integer::sum);
                    MaterialVariantField field = col.materialRole == null
                            ? null : tables[col.materialRole.ordinal()];
                    int vi = field == null ? -1 : field.index(col, x, z);
                    if (vi >= 0 && field.at(vi).id().contains("sulfur")) {
                        sulfurCols++;
                        sulfur.merge(field.at(vi).id() + "@" + col.materialRole.name(),
                                1, Integer::sum);
                    }
                }
            }
            out("   " + key(p) + "  sulfurCols=" + sulfurCols + " ("
                    + f(sulfurCols / (double) n) + ")  " + pct(sulfur, n));
            out("      roleShare = " + pct(roles, n));
        }
        flush("G1");
    }

    /**
     * G1 — sulfur SPATIAL SPARSENESS on the five volcanic worlds.
     *
     * <p>The brief's second sulfur condition: not only must the share stay small, the occurrences
     * must be SPARSE, not a solid patch. Measured as the connected components of the sulfur mask:
     * how many there are, how big the largest one is as a share of all sulfur cells, and how many
     * cells sit in a component of 20 or more.
     */
    @Test
    void g1_sulfurSparseness() throws IOException {
        LINES.clear();
        out("### ACT-G G1 SULFUR SPARSENESS (measured, label=" + label() + ")");
        out("a solid sulfur patch would read as ONE large component; a sparse accent as many small ones");
        for (int[] w : VOLCANIC5) {
            PlanetWorldgenProfile p = world(w[0], w[1]);
            V3ColumnSampler s = sampler(p);
            if (s == null) {
                out("   " + key(p) + "  sampler == null -> NOT MEASURED");
                continue;
            }
            MaterialVariantField[] tables = DiagHMeasurementHarnessAccess.tablesFor(p);
            int n = GRID * GRID;
            int half = GRID / 2;
            int[] mask = new int[n];
            int sulfurCells = 0;
            WorldgenColumnSample col = new WorldgenColumnSample();
            for (int iz = 0; iz < GRID; iz++) {
                for (int ix = 0; ix < GRID; ix++) {
                    int x = (ix - half) * STEP;
                    int z = (iz - half) * STEP;
                    s.sampleColumn(x, z, col);
                    MaterialVariantField field = col.materialRole == null
                            ? null : tables[col.materialRole.ordinal()];
                    int vi = field == null ? -1 : field.index(col, x, z);
                    boolean isSulfur = vi >= 0 && field.at(vi).id().contains("sulfur");
                    mask[iz * GRID + ix] = isSulfur ? 1 : 0;
                    if (isSulfur) {
                        sulfurCells++;
                    }
                }
            }
            if (sulfurCells == 0) {
                out("   " + key(p) + "  sulfurCells=0  -> no sulfur at all, trivially sparse");
                continue;
            }
            // Connected components of the 4-connected sulfur mask.
            boolean[] seen = new boolean[n];
            int[] stack = new int[n];
            List<Integer> areas = new ArrayList<>();
            for (int start = 0; start < n; start++) {
                if (seen[start] || mask[start] == 0) {
                    continue;
                }
                int top = 0;
                stack[top++] = start;
                seen[start] = true;
                int size = 0;
                while (top > 0) {
                    int cur = stack[--top];
                    size++;
                    int px = cur % GRID;
                    int pz = cur / GRID;
                    if (px > 0 && !seen[cur - 1] && mask[cur - 1] == 1) {
                        seen[cur - 1] = true;
                        stack[top++] = cur - 1;
                    }
                    if (px < GRID - 1 && !seen[cur + 1] && mask[cur + 1] == 1) {
                        seen[cur + 1] = true;
                        stack[top++] = cur + 1;
                    }
                    if (pz > 0 && !seen[cur - GRID] && mask[cur - GRID] == 1) {
                        seen[cur - GRID] = true;
                        stack[top++] = cur - GRID;
                    }
                    if (pz < GRID - 1 && !seen[cur + GRID] && mask[cur + GRID] == 1) {
                        seen[cur + GRID] = true;
                        stack[top++] = cur + GRID;
                    }
                }
                areas.add(size);
            }
            areas.sort((a, b) -> Integer.compare(b, a));
            int big = 0;
            for (int a : areas) {
                if (a >= 20) {
                    big++;
                }
            }
            out("   " + key(p) + "  sulfurCells=" + sulfurCells + " ("
                    + f(sulfurCells / (double) n) + ")");
            out("      components=" + areas.size()
                    + "  largest=" + areas.get(0) + " cells ("
                    + f(areas.get(0) / (double) sulfurCells) + " of all sulfur)"
                    + "  components>=20 cells: " + big);
            out("      component sizes (top 10) = "
                    + areas.subList(0, Math.min(10, areas.size())));
        }
        flush("G1sparse");
    }

// ------------------------------------------------------------------ G3 rocky-2 correlation

    /**
     * G3 — the ROCKY half of {@code familyLevelCorrelationsHold} on {@code rocky-2}, measured
     * directly so the after/before question does not depend on where the test aborts.
     *
     * <p>After G1 the VOLCANIC half passes and the test reaches the ROCKY half, where it fails on
     * {@code rocky-2}. Whether that is a G1 regression or a pre-existing defect that the earlier
     * abort simply hid is decided by measuring this world with and without G1 — NOT by guessing.
     * The world and seed mirror {@code MaterialSemanticDistributionTest.rockies()[1]}.
     */
    @Test
    void g3_rocky2RockExposureCorrelation() throws IOException {
        LINES.clear();
        out("### ACT-G G3 rocky-2 rockExposure -> rock family (measured, label=" + label() + ")");
        var phys = new com.modscreating.unlimitedspace.core.worldgen.profile.PlanetPhysicalProfile(
                0.45, null, 0.30, 0.6, null, 0.15, 0.075, 0.5, 0.65, 0.20, 0.25, 0.50, 0.2, 0.4,
                0.3, 0.15, 0.35, 0.1, 0.2, 0.5, 0.5, null, PlanetSurface.SOLID_ROCKY);
        long seed = 0x38E400L + 1 * 7919L;
        out("world=rocky-2  seed=0x" + Long.toHexString(seed)
                + "  relief=ROLLING  (mirrors MaterialSemanticDistributionTest.rockies()[1])");
        MaterialVariantField[] tables = new MaterialVariantField[MaterialRole.values().length];
        for (MaterialRole role : MaterialRole.values()) {
            tables[role.ordinal()] = MaterialVariantField.forRole(phys, role, seed, null);
        }
        V3ColumnSampler sampler = com.modscreating.unlimitedspace.tools.V3PreviewChannels
                .samplerFor(seed, phys,
                        com.modscreating.unlimitedspace.core.worldgen.relief.ReliefArchetype.ROLLING);
        int n = 6000;
        double[] expo = new double[n];
        int[] match = new int[n];
        String[] roleOf = new String[n];
        String[] blockOf = new String[n];
        WorldgenColumnSample col = new WorldgenColumnSample();
        for (int k = 0; k < n; k++) {
            int x = (int) ((k * 397L) % 9000L) - 4500;
            int z = (int) ((k * 641L) % 9000L) - 4500;
            sampler.sampleColumn(x, z, col);
            expo[k] = SurfaceMaterialField.rockExposure(col);
            MaterialRole role = col.materialRole;
            MaterialVariantField field = role == null ? null : tables[role.ordinal()];
            PlanetMaterial mat = field == null ? null : field.variant(col, x, z);
            MaterialSemanticFamily fam = mat == null ? null : MaterialSemantics.familyOf(mat);
            match[k] = MaterialSemantics.isRockFamily(fam) ? 1 : 0;
            roleOf[k] = role == null ? "(none)" : role.name();
            blockOf[k] = mat == null ? "(none)" : mat.id() + "[" + fam + "]";
        }
        double[] sorted = expo.clone();
        java.util.Arrays.sort(sorted);
        double median = sorted[sorted.length / 2];
        Map<String, Integer> lowRoles = new TreeMap<>();
        Map<String, Integer> highRoles = new TreeMap<>();
        Map<String, Integer> lowBlocks = new TreeMap<>();
        Map<String, Integer> highBlocks = new TreeMap<>();
        int lowN = 0, highN = 0, lowM = 0, highM = 0;
        for (int k = 0; k < n; k++) {
            if (expo[k] >= median) {
                highN++;
                highM += match[k];
                highRoles.merge(roleOf[k], 1, Integer::sum);
                highBlocks.merge(blockOf[k], 1, Integer::sum);
            } else {
                lowN++;
                lowM += match[k];
                lowRoles.merge(roleOf[k], 1, Integer::sum);
                lowBlocks.merge(blockOf[k], 1, Integer::sum);
            }
        }
        double low = lowN == 0 ? 0.0 : (double) lowM / lowN;
        double high = highN == 0 ? 0.0 : (double) highM / highN;
        out("   median(rockExposure)=" + f(median));
        out("   LOW  n=" + lowN + "  rockFamilyShare=" + f(low));
        out("   HIGH n=" + highN + "  rockFamilyShare=" + f(high));
        out("   HIGH > LOW ? " + (high > low));
        out("   LOW  roleShare = " + pct(lowRoles, lowN));
        out("   HIGH roleShare = " + pct(highRoles, highN));
        out("   LOW  blockShare = " + pct(lowBlocks, lowN));
        out("   HIGH blockShare = " + pct(highBlocks, highN));
        flush("G3");
    }
}