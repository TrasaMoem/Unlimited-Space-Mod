package com.modscreating.unlimitedspace.tools;

import com.modscreating.unlimitedspace.core.galaxy.CelestialObject;
import com.modscreating.unlimitedspace.core.galaxy.Galaxy;
import com.modscreating.unlimitedspace.core.galaxy.ObjectKind;
import com.modscreating.unlimitedspace.core.planets.Planet;
import com.modscreating.unlimitedspace.core.planets.PlanetId;
import com.modscreating.unlimitedspace.core.planets.PlanetSurface;
import com.modscreating.unlimitedspace.core.worldgen.PlanetWorldgenProfile;
import com.modscreating.unlimitedspace.core.worldgen.biome.SubBiome;
import com.modscreating.unlimitedspace.core.worldgen.biome.V3ColumnSampler;
import com.modscreating.unlimitedspace.core.worldgen.biome.WorldgenColumnSample;
import com.modscreating.unlimitedspace.core.worldgen.geography.MacroSample;
import com.modscreating.unlimitedspace.core.worldgen.geology.GeologicalProvince;
import com.modscreating.unlimitedspace.core.worldgen.geology.GeologicalProvinceContext;
import com.modscreating.unlimitedspace.core.worldgen.geology.GeologyColumns;
import com.modscreating.unlimitedspace.core.worldgen.geology.PlanetGeologyProfile;
import com.modscreating.unlimitedspace.core.worldgen.materials.MaterialCatalog;
import com.modscreating.unlimitedspace.core.worldgen.materials.MaterialRole;
import com.modscreating.unlimitedspace.core.worldgen.materials.MaterialSemanticFamily;
import com.modscreating.unlimitedspace.core.worldgen.materials.MaterialSemantics;
import com.modscreating.unlimitedspace.core.worldgen.materials.MaterialVariantField;
import com.modscreating.unlimitedspace.core.worldgen.materials.MaterialZoneMap;
import com.modscreating.unlimitedspace.core.worldgen.materials.PlanetMaterial;
import com.modscreating.unlimitedspace.core.worldgen.materials.PlanetMaterialRoleSelector;
import com.modscreating.unlimitedspace.core.worldgen.terrain.LandformIdentity;
import com.modscreating.unlimitedspace.core.worldgen.terrain.SeabedProfile;
import com.modscreating.unlimitedspace.core.worldgen.terrain.TerrainShaper;
import com.modscreating.unlimitedspace.core.worldgen.TerrainGenerators;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

/**
 * ACT-2 - FAMILY AUDIT: the number behind every claim in {@code MORNING-REPORT-2.md}.
 *
 * <p>Reproduces the generator's column chain at MATERIAL level (the same call sequence as
 * {@code PlanetChunkGenerator.fillFromNoise}) and measures, per family and per world:
 *
 * <ul>
 *   <li>top-block material shares, organic share, calcite share, vanilla-sand share;</li>
 *   <li>how many DISTINCT materials the world actually paints (the "everything is mixed" number);</li>
 *   <li>the median RUN LENGTH of one material along a transect - the "biomes are 20 blocks" number;</li>
 *   <li>for an ocean world: how many columns are under water, how many of those carry terrestrial
 *       organics (the defect), and the depth distribution of the water column;</li>
 *   <li>the family's own identity metrics (crater share for BARREN, lava-adjacent share, ...).</li>
 * </ul>
 *
 * <p>What it does NOT measure: the block stage and the feature stage ({@code setBlockState} needs a
 * live registry). Ore depth and tree placement are therefore verified by a pure gate test and by
 * code, never claimed from this table.
 *
 * <p>Writes {@code docs/diag/ACT2-FAMILY.md}. Tagged {@code audit}.
 */
public final class FamilyAudit {

    private static final int GRID = 48;
    private static final int STEP = 160;
    private static final int TRANSECT_LEN = 600;
    private static final int TRANSECT_STEP = 1;

    /** Path labels, in the order the generator applies them (last one wins). */
    static final String[] PATHS = {"palette.surfaceFor", "zone.slot", "zone.microFacies",
            "zone.subBiomeRetint", "boundaryDither", "materialVariant", "duneSandState",
            "landformExposure"};
    private static final int P_PALETTE = 0, P_ZONE = 1, P_MICRO = 2, P_RETINT = 3, P_DITHER = 4,
            P_VARIANT = 5, P_DUNE = 6, P_EXPOSURE = 7;

    private static final List<String> FAMILIES =
            List.of("FOREST", "BARREN", "ROCKY", "OCEANIC", "VOLCANIC", "ICE", "DESERT");

    private FamilyAudit() {}

    private static final class Stats {
        final String family;
        final String world;
        final PlanetSurface surface;
        final Map<String, Integer> material = new TreeMap<>();
        final Map<String, String> familyOf = new TreeMap<>();
        final Map<String, Integer> calciteByPath = new TreeMap<>();
        String paletteLine;
        int total;
        int organic;
        int calcite;
        int vanillaSand;
        int oceanColumns;
        int organicUnderwater;
        int minDepth = Integer.MAX_VALUE;
        final List<Integer> depths = new ArrayList<>();
        final List<Integer> runs = new ArrayList<>();
        final List<Integer> provinceRuns = new ArrayList<>();
        // ACT-3 B1: the acceptance metric. "Mottle" = the share of NEIGHBOURING columns one block
        // apart whose visible top material differs. It is measured on the same 600-block transects
        // as the run lengths, so the two numbers describe the same walk.
        int mottlePairs;
        int mottleChanges;
        int mottleInteriorPairs;
        int mottleInteriorChanges;
        int roleFlips;
        final List<Integer> roleRuns = new ArrayList<>();
        /**
         * ACT-3 B1: the LOCAL reading. A transect average hides a speckled patch inside a long
         * clean walk, so the share is also measured in 64-block windows (stride 32) and the WORST
         * window is reported. "<= 0.10 inside a zone" is a statement about a window the player
         * can stand in, not about a 2400-pair average.
         */
        final List<Double> windowMottle = new ArrayList<>();
        /** The raw sequence of the worst window: material + role, so the cause is readable. */
        String worstWindowTrace = "";
        /** Longest run of ONE material on any transect, for the "worst line" reading. */
        int longestMaterialRun;
        final Map<String, Integer> paths = new TreeMap<>();
        int zonesPerKm2;

        Stats(String family, String world, PlanetSurface surface) {
            this.family = family;
            this.world = world;
            this.surface = surface;
        }

        int distinct() {
            return material.size();
        }

        String share(int n) {
            return total == 0 ? "n/a" : String.format(Locale.ROOT, "%.1f%%", 100.0 * n / total);
        }

        /** ACT-3 B1: share of 1-block neighbours whose visible top material differs. */
        double mottle() {
            return mottlePairs == 0 ? 0.0 : mottleChanges / (double) mottlePairs;
        }

        /** The same, but only where both columns are >= 16 blocks from a ROLE change. */
        double mottleInterior() {
            return mottleInteriorPairs == 0 ? 0.0
                    : mottleInteriorChanges / (double) mottleInteriorPairs;
        }

        double roleFlip() {
            return mottlePairs == 0 ? 0.0 : roleFlips / (double) mottlePairs;
        }

        /** ACT-3 B1: the WORST 64-block window - the patch the player would actually call "мазня". */
        double mottleWorstWindow() {
            double worst = 0.0;
            for (double v : windowMottle) {
                if (v > worst) worst = v;
            }
            return worst;
        }

        /** The window share that 90% of windows stay below. */
        double mottleWindowP90() {
            if (windowMottle.isEmpty()) return 0.0;
            List<Double> copy = new ArrayList<>(windowMottle);
            copy.sort(Double::compareTo);
            int idx = (int) Math.round(0.90 * (copy.size() - 1));
            return copy.get(Math.max(0, Math.min(copy.size() - 1, idx)));
        }

        String topMaterial() {
            String best = "-";
            int n = 0;
            for (Map.Entry<String, Integer> e : material.entrySet()) {
                if (e.getValue() > n) { n = e.getValue(); best = e.getKey(); }
            }
            return best;
        }
    }

    public static void run(long seed, int maxSystems, File out) throws IOException {
        Galaxy galaxy = Galaxy.from(seed);
        Map<String, List<Stats>> byFamily = new LinkedHashMap<>();
        for (String f : FAMILIES) byFamily.put(f, new ArrayList<>());

        for (int system = 0; system < maxSystems && !allFilled(byFamily); system++) {
            if (!galaxy.exists(system)) continue;
            var sys = galaxy.getStarSystem(galaxy.systemId(system));
            for (CelestialObject obj : sys.canonicalCelestialObjects()) {
                if (obj.kind() != ObjectKind.PLANET || allFilled(byFamily)) continue;
                Planet planet = obj.planet();
                PlanetId pid = planet.id();
                PlanetWorldgenProfile profile = PlanetWorldgenProfile.from(pid, seed);
                if (profile.geology() == null || profile.geology().physical() == null) continue;
                V3ColumnSampler sampler = FinalWorldgenPackage.samplerFor(profile);
                if (sampler == null) continue;
                PlanetSurface surface = profile.properties().surface();
                String family = familyOf(surface, profile);
                List<Stats> list = byFamily.get(family);
                if (list == null || list.size() >= 2) continue;
                Stats stats = new Stats(family, family + "_" + pid.code(), surface);
                measure(profile, sampler, stats);
                list.add(stats);
            }
        }

        StringBuilder md = new StringBuilder();
        md.append("# ACT-2 FAMILY AUDIT — число под каждым утверждением\n\n");
        md.append("Seed ").append(seed).append(", сетка ").append(GRID).append("x").append(GRID)
                .append(" шаг ").append(STEP).append(" бл.; трансекты ").append(TRANSECT_LEN)
                .append(" бл. по 1 бл. (4 шт. на мир).\n\n");
        md.append("Колоночная цепочка воспроизведена как в `PlanetChunkGenerator.fillFromNoise`: ")
                .append("палитра провинции → zone.slot → microFacies → subBiome retint → boundary ")
                .append("dither → materialVariant → dune → exposure. Легальность — ")
                .append("`MaterialSemantics`. Блок-стадия и features не измеряются (нет реестра).\n\n");

        md.append("## 1. Сводка\n\n");
        md.append("| family | мир | surface | top | органика | кальцит | ваниль.песок | материалов | зон/км² | run медиана | мазня (1 бл) | мазня внутри зоны | худшее окно 64 бл | P90 окна | role flip |\n");
        md.append("|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|\n");
        for (String f : FAMILIES) {
            for (Stats s : byFamily.get(f)) {
                md.append("| ").append(f).append(" | ").append(s.world).append(" | ")
                        .append(s.surface).append(" | ").append(s.topMaterial()).append(" | ")
                        .append(s.share(s.organic)).append(" | ")
                        .append(s.share(s.calcite)).append(" | ")
                        .append(s.share(s.vanillaSand)).append(" | ")
                        .append(s.distinct()).append(" | ")
                        .append(s.zonesPerKm2).append(" | ")
                        .append(median(s.runs)).append(" бл | ")
                        .append(pct(s.mottle())).append(" | ")
                        .append(pct(s.mottleInterior())).append(" | ")
                        .append(pct(s.mottleWorstWindow())).append(" | ")
                        .append(pct(s.mottleWindowP90())).append(" | ")
                        .append(pct(s.roleFlip())).append(" |\n");
            }
        }
        md.append('\n');
        md.append("Мазня = доля соседних колонок (шаг 1 блок) с РАЗНЫМ верхним материалом на ")
                .append("трансектах 600 бл (4 шт. на мир). «Внутри зоны» = обе колонки дальше 16 бл ")
                .append("от смены роли. «Худшее окно 64 бл» = максимум по окнам 64 бл (шаг 32) — ")
                .append("именно это видит игрок, стоя в пятне. Приёмка B1: худшее окно <= 10.0%.\n\n");
        md.append("«Зон/км²» = число СВЯЗНЫХ пятен одного верхнего материала на площади ")
                .append("1000x1000 бл (сетка 16 бл, пятно >= 6 клеток). Приёмка B3: 3-12 зон ")
                .append("на 1000x1000.\n\n");

        md.append("## 2. OCEANIC — вода и дно\n\n");
        md.append("| мир | колонок под водой | органика на дне | мин. глубина | P10 | медиана |\n");
        md.append("|---|---|---|---|---|---|\n");
        for (Stats s : byFamily.get("OCEANIC")) {
            md.append("| ").append(s.world).append(" | ").append(s.oceanColumns).append(" | ")
                    .append(s.organicUnderwater).append(" | ")
                    .append(s.depths.isEmpty() ? "n/a" : s.minDepth).append(" | ")
                    .append(percentile(s.depths, 0.10)).append(" | ")
                    .append(percentile(s.depths, 0.50)).append(" |\n");
        }
        md.append('\n');

        md.append("## 3. Материалы по мирам\n\n");
        for (String f : FAMILIES) {
            for (Stats s : byFamily.get(f)) {
                md.append("### ").append(s.world).append(" (").append(s.surface).append(")\n\n");
                if (s.paletteLine != null) {
                    md.append("Палитра: ").append(s.paletteLine).append("\n\n");
                }
                md.append("| материал | доля | семейство |\n|---|---|---|\n");
                List<Map.Entry<String, Integer>> mats = new ArrayList<>(s.material.entrySet());
                mats.sort((a, b) -> Integer.compare(b.getValue(), a.getValue()));
                for (Map.Entry<String, Integer> e : mats) {
                    md.append("| ").append(e.getKey()).append(" | ")
                            .append(s.share(e.getValue())).append(" | ")
                            .append(s.familyOf.getOrDefault(e.getKey(), "")).append(" |\n");
                }
                if (!s.calciteByPath.isEmpty()) {
                    md.append("Кальцит по путям: ").append(s.calciteByPath).append("\n\n");
                }
                md.append("Провинция: run медиана ").append(median(s.provinceRuns))
                        .append(" бл; пути ").append(s.paths).append("\n\n");
                md.append("\nRun-длины (медиана ").append(median(s.runs))
                        .append(" бл, P10 ").append(percentile(s.runs, 0.10))
                        .append(", P90 ").append(percentile(s.runs, 0.90)).append(")\n\n");
                if (!s.worstWindowTrace.isEmpty()) {
                    md.append("Худшее окно: `").append(s.worstWindowTrace).append("`\n\n");
                }
            }
        }

        Files.createDirectories(out.getParentFile().toPath());
        Files.write(out.toPath(), md.toString().getBytes(StandardCharsets.UTF_8));
        System.out.println("ACT2-FAMILY written: " + out.getAbsolutePath());
        for (String f : FAMILIES) {
            for (Stats s : byFamily.get(f)) {
                System.out.println(s.world + " surface=" + s.surface
                        + " top=" + s.topMaterial()
                        + " organic=" + s.share(s.organic)
                        + " calcite=" + s.share(s.calcite)
                        + " distinct=" + s.distinct()
                        + " runMed=" + median(s.runs)
                        + " mottle=" + pct(s.mottle())
                        + " mottleInterior=" + pct(s.mottleInterior())
                        + " worstWindow64=" + pct(s.mottleWorstWindow())
                        + " windowP90=" + pct(s.mottleWindowP90())
                        + " oceanCols=" + s.oceanColumns
                        + " organicUnderwater=" + s.organicUnderwater
                        + " depthMin=" + (s.depths.isEmpty() ? -1 : s.minDepth));
            }
        }
    }

    /** ACT-2 family label from the world's OWN identity (not from a biome name). */
    static String familyOf(PlanetSurface surface, PlanetWorldgenProfile profile) {
        if (surface == null) return null;
        return switch (surface) {
            case SOLID_FOREST -> "FOREST";
            case SOLID_BARREN -> "BARREN";
            case SOLID_ROCKY -> "ROCKY";
            case OCEANIC -> "OCEANIC";
            case SOLID_VOLCANIC -> "VOLCANIC";
            case SOLID_ICE -> "ICE";
            case SOLID_DESERT -> "DESERT";
            case GASEOUS -> null;
        };
    }

    private static void measure(PlanetWorldgenProfile profile, V3ColumnSampler sampler, Stats stats) {
        PlanetGeologyProfile g = profile.geology();
        PlanetSurface surface = profile.properties().surface();
        GeologyColumns columns = new GeologyColumns(g);
        TerrainShaper shaper = TerrainShaper.create(TerrainGenerators.from(profile),
                profile.planetSeed(), g.physical(), g.provinces(), g.terrainSignature(),
                profile.baseHeight(), profile.amplitude(), null, g.geography(), g.climate());
        int sea = (int) Math.round(profile.seaLevel());

        boolean duneSandAllowed = MaterialSemantics.mayLeadSurface(MaterialSemanticFamily.SAND, surface);
        PlanetMaterial duneSand = null;
        if (duneSandAllowed && g.palette().sediment() != null
                && g.palette().sediment().family() != null
                && g.palette().sediment().family().superFamily()
                        == com.modscreating.unlimitedspace.core.worldgen.materials
                                .MaterialFamily.MaterialSuperFamily.GRANULAR) {
            duneSand = g.palette().sediment();
        }

        Map<MaterialRole, MaterialVariantField> variants = new EnumMap<>(MaterialRole.class);
        for (MaterialRole role : MaterialRole.values()) {
            MaterialVariantField field = MaterialVariantField.forRole(g.physical(), role,
                    profile.materialSeed(), g.palette().materialFor(role));
            if (field != null && field.size() > 0) variants.put(role, field);
        }

        stats.paletteLine = "primary=" + id(g.palette().primarySurface())
                + " variant=" + id(g.palette().primaryVariant())
                + " secondary=" + id(g.palette().secondarySurface())
                + " mountain=" + id(g.palette().mountain())
                + " accent=" + id(g.palette().accent())
                + " deep=" + id(g.palette().deepStone())
                + " sediment=" + id(g.palette().sediment())
                + " | physical.surface=" + (g.physical() == null ? "null" : g.physical().surface())
                + " props.surface=" + profile.properties().surface();
        StringBuilder prov = new StringBuilder();
        for (GeologicalProvince gp : g.provinces().provinces()) {
            prov.append(gp).append("=[s:").append(id(g.palette().surfaceFor(gp)))
                    .append(",a:").append(id(g.palette().accentFor(gp))).append("] ");
        }
        stats.paletteLine = stats.paletteLine + " || " + prov;

        WorldgenColumnSample col = new WorldgenColumnSample();
        MacroSample macro = new MacroSample();
        int[] path = new int[1];

        // ---- grid pass: shares
        for (int iz = 0; iz < GRID; iz++) {
            for (int ix = 0; ix < GRID; ix++) {
                int x = ix * STEP;
                int z = iz * STEP;
                PlanetMaterial top = resolveTop(profile, g, columns, shaper, sampler, variants,
                        duneSand, x, z, col, macro, sea, stats, path);
                if (top == null) continue;
                stats.total++;
                String id = top.id();
                stats.material.merge(id, 1, Integer::sum);
                stats.paths.merge(PATHS[path[0]], 1, Integer::sum);
                MaterialSemanticFamily fam = MaterialSemantics.familyOf(top);
                stats.familyOf.put(id, fam.name());
                if (fam == MaterialSemanticFamily.ORGANIC) stats.organic++;
                if ("van.calcite".equals(id)) {
                    stats.calcite++;
                    stats.calciteByPath.merge(PATHS[path[0]], 1, Integer::sum);
                }
                if ("van.sand".equals(id)) stats.vanillaSand++;
            }
        }

        // ---- transect pass: run lengths + zones per km^2
        final int interiorMargin = 16;
        for (int t = 0; t < 4; t++) {
            int z0 = -900 + t * 600;
            String prev = null;
            String prevProv = null;
            int run = 0;
            int provRun = 0;
            int n = TRANSECT_LEN / TRANSECT_STEP;
            String[] mats = new String[n];
            MaterialRole[] roles = new MaterialRole[n];
            int[] pathOf = new int[n];
            for (int i = 0; i < n; i += TRANSECT_STEP) {
                int x = -300 + i;
                GeologicalProvinceContext pc = provinceContextOf(g, x, z0);
                String pn = pc == null ? "null" : pc.province().name();
                if (pn.equals(prevProv)) { provRun++; }
                else { if (prevProv != null) stats.provinceRuns.add(provRun); prevProv = pn; provRun = 1; }
                PlanetMaterial top = resolveTop(profile, g, columns, shaper, sampler, variants,
                        duneSand, x, z0, col, macro, sea, null, path);
                String id = top == null ? "null" : top.id();
                int k = i / TRANSECT_STEP;
                mats[k] = id;
                roles[k] = col.materialRole;
                pathOf[k] = path[0];
                if (id.equals(prev)) {
                    run++;
                } else {
                    if (prev != null && run > 0) stats.runs.add(run);
                    prev = id;
                    run = 1;
                }
            }
            if (run > 0) stats.runs.add(run);
            if (provRun > 0) stats.provinceRuns.add(provRun);

            // ---- ACT-3 B1: mottle on this exact walk (1-block neighbours) ----
            int[] dist = new int[n];
            int last = -10_000;
            for (int k = 0; k < n; k++) {
                if (k > 0 && roles[k] != roles[k - 1]) last = k;
                dist[k] = k - last;
            }
            last = 10_000;
            for (int k = n - 1; k >= 0; k--) {
                if (k < n - 1 && roles[k] != roles[k + 1]) last = k;
                dist[k] = Math.min(dist[k], last - k);
            }
            int roleRun = 1;
            for (int k = 1; k < n; k++) {
                stats.mottlePairs++;
                if (!mats[k].equals(mats[k - 1])) stats.mottleChanges++;
                if (roles[k] != roles[k - 1]) {
                    stats.roleFlips++;
                    stats.roleRuns.add(roleRun);
                    roleRun = 1;
                } else {
                    roleRun++;
                }
                if (dist[k] >= interiorMargin && dist[k - 1] >= interiorMargin) {
                    stats.mottleInteriorPairs++;
                    if (!mats[k].equals(mats[k - 1])) stats.mottleInteriorChanges++;
                }
            }
            stats.roleRuns.add(roleRun);

            // ---- ACT-3 B1: 64-block windows, stride 32 ----
            final int win = 64;
            for (int start = 0; start + win < n; start += win / 2) {
                int ch = 0;
                for (int k = start + 1; k <= start + win; k++) {
                    if (!mats[k].equals(mats[k - 1])) ch++;
                }
                double share = ch / (double) win;
                double previousWorst = stats.mottleWorstWindow();
                stats.windowMottle.add(share);
                if (share > previousWorst) {
                    StringBuilder tr = new StringBuilder();
                    tr.append("z=").append(z0).append(" x0=").append(-300 + start * TRANSECT_STEP)
                            .append(" share=").append(pct(share)).append(" seq=");
                    for (int k = start; k <= start + win; k++) {
                        if (k > start) tr.append(',');
                        tr.append(mats[k]).append('/')
                                .append(roles[k] == null ? "-" : roles[k].name())
                                .append('@').append(PATHS[pathOf[k]]);
                    }
                    stats.worstWindowTrace = tr.toString();
                }
            }

            int lineRun = 1;
            for (int k = 1; k < n; k++) {
                if (mats[k].equals(mats[k - 1])) {
                    lineRun++;
                } else {
                    stats.longestMaterialRun = Math.max(stats.longestMaterialRun, lineRun);
                    lineRun = 1;
                }
            }
            stats.longestMaterialRun = Math.max(stats.longestMaterialRun, lineRun);
        }
        // ---- ACT-3 B3: material ZONES per 1000x1000 blocks.
        // A "zone" is a CONNECTED patch of one top material, not a distinct-material count: the
        // brief's "3-12 zones per km^2" is a statement about how many patches a player crosses, and
        // a material appearing in ten disconnected slivers is ten zones, not one.
        final int zn = 1000 / 16;                       // 62 cells, 16 blocks each
        String[] cell = new String[zn * zn];
        for (int iz = 0; iz < zn; iz++) {
            for (int ix = 0; ix < zn; ix++) {
                PlanetMaterial top = resolveTop(profile, g, columns, shaper, sampler, variants,
                        duneSand, -500 + ix * 16, -500 + iz * 16, col, macro, sea, null, path);
                cell[iz * zn + ix] = top == null ? "null" : top.id();
            }
        }
        boolean[] seen = new boolean[cell.length];
        int zones = 0;
        for (int start = 0; start < cell.length; start++) {
            if (seen[start]) continue;
            String id = cell[start];
            int area = 0;
            java.util.ArrayDeque<Integer> stack = new java.util.ArrayDeque<>();
            stack.push(start);
            seen[start] = true;
            while (!stack.isEmpty()) {
                int c = stack.pop();
                area++;
                int cx = c % zn;
                int cz = c / zn;
                if (cx > 0 && !seen[c - 1] && id.equals(cell[c - 1])) {
                    seen[c - 1] = true;
                    stack.push(c - 1);
                }
                if (cx + 1 < zn && !seen[c + 1] && id.equals(cell[c + 1])) {
                    seen[c + 1] = true;
                    stack.push(c + 1);
                }
                if (cz > 0 && !seen[c - zn] && id.equals(cell[c - zn])) {
                    seen[c - zn] = true;
                    stack.push(c - zn);
                }
                if (cz + 1 < zn && !seen[c + zn] && id.equals(cell[c + zn])) {
                    seen[c + zn] = true;
                    stack.push(c + zn);
                }
            }
            // >= 6 cells (>= 1536 blocks^2) is a patch you can see, not a one-cell sliver.
            if (area >= 6) zones++;
        }
        stats.zonesPerKm2 = zones;
    }

    /**
     * The generator's own column resolution, at material level. Returns the visible top material and
     * (when {@code stats} is non-null) accumulates the ocean metrics for the column.
     */
    private static PlanetMaterial resolveTop(PlanetWorldgenProfile profile, PlanetGeologyProfile g,
                                             GeologyColumns columns, TerrainShaper shaper,
                                             V3ColumnSampler sampler,
                                             Map<MaterialRole, MaterialVariantField> variants,
                                             PlanetMaterial duneSand, int x, int z,
                                             WorldgenColumnSample col, MacroSample macro,
                                             int sea, Stats stats, int[] path) {
        sampler.sampleColumn(x, z, col);
        GeologicalProvinceContext ctx = provinceContextOf(g, x, z);
        GeologicalProvince province = ctx == null ? GeologicalProvince.PLAINS : ctx.province();
        g.geography().sample(x, z, macro);

        PlanetSurface surface = profile.properties().surface();
        int h = col.height;
        int rawHeight = h;
        // ACT-2: the same seabed transform the generator applies, so the depth numbers here are the
        // numbers the world has.
        h = SeabedProfile.apply(h, sea, surface);
        col.height = h;
        if (stats != null && surface == PlanetSurface.OCEANIC && h < sea) {
            stats.oceanColumns++;
            int depth = sea - h;
            stats.depths.add(depth);
            if (depth < stats.minDepth) stats.minDepth = depth;
        }
        boolean underwater = h < sea;

        PlanetMaterial primary = g.palette().surfaceFor(province);
        PlanetMaterial secondary = g.palette().secondarySurface() != null
                ? g.palette().secondarySurface() : g.palette().primarySurface();
        PlanetMaterial mountain = g.palette().mountain() != null
                ? g.palette().mountain() : secondary;
        PlanetMaterial accent = g.palette().accentFor(province) != null
                ? g.palette().accentFor(province) : primary;
        PlanetMaterial crystal = province == GeologicalProvince.CRYSTAL
                && g.palette().crystal() != null ? g.palette().crystal() : mountain;
        PlanetMaterial geologic = switch (province) {
            case MOUNTAIN, VOLCANIC, GEOTHERMAL, CRYSTAL -> crystal;
            default -> primary;
        };
        PlanetMaterial micro = g.palette().primaryVariant() != null
                ? g.palette().primaryVariant() : primary;

        PlanetMaterial current = primary;
        path[0] = P_PALETTE;
        int zone = PlanetMaterialRoleSelector.zoneAt(g.colorTheme(),
                ctx == null ? 0.0 : ctx.confidence(), col.surfaceCategory,
                profile.materialSeed(), x, z, 1.0 - macro.transitionWeight);
        current = switch (zone) {
            case PlanetMaterialRoleSelector.SECONDARY -> secondary;
            case PlanetMaterialRoleSelector.GEOLOGIC -> geologic;
            case PlanetMaterialRoleSelector.ACCENT -> accent;
            default -> primary;
        };
        path[0] = P_ZONE;
        if (zone == 0 && micro != null && !micro.equals(primary)
                && MaterialZoneMap.microFacies01(profile.materialSeed(), x, z) < 0.35) {
            current = micro;
            path[0] = P_MICRO;
        }
        if (zone == 1) {
            double span = Math.max(1.0, 2.0 * profile.amplitude());
            double elev01 = Math.max(0.0, Math.min(1.0,
                    (h - (profile.baseHeight() - profile.amplitude())) / span));
            SubBiome sub = columns.subBiomeAt(x, z, elev01);
            PlanetMaterial eco = sub.preferredRole() == null ? null
                    : g.palette().materialFor(sub.preferredRole());
            if (eco != null && g.colorTheme() != null && g.colorTheme().admits(
                    MaterialCatalog.visualRoleOf(eco))) {
                current = eco;
                path[0] = P_RETINT;
            }
        }
        if (col.runnerUpShare01 > 0.0 && col.runnerUpMaterialRole != null
                && col.dither01 < col.runnerUpShare01) {
            PlanetMaterial neighbour = g.palette().materialFor(col.runnerUpMaterialRole);
            if (neighbour != null && (g.colorTheme() == null || g.colorTheme().admits(
                    MaterialCatalog.visualRoleOf(neighbour)))) {
                current = neighbour;
                path[0] = P_DITHER;
            }
        }
        MaterialVariantField field = variants.get(col.materialRole);
        if (field != null) {
            int index = field.index(col, x, z);
            if (index >= 0 && index < field.size()) {
                PlanetMaterial variant = field.at(index);
                if (variant != null && (g.colorTheme() == null || g.colorTheme().admits(
                        MaterialCatalog.visualRoleOf(variant)))) {
                    current = variant;
                    path[0] = P_VARIANT;
                }
            }
        }
        if (duneSand != null && shaper.landformIdentity(x, z) == LandformIdentity.DUNE
                && shaper.landformStrength(x, z) >= 0.22) {
            current = duneSand;
            path[0] = P_DUNE;
        }
        if (shaper.landformExposure(x, z) > 0.60 && g.palette().deepStone() != null) {
            current = g.palette().deepStone();
            path[0] = P_EXPOSURE;
        }
        if (stats != null && underwater) {
            MaterialSemanticFamily fam = MaterialSemantics.familyOf(current);
            // The DEFECT is terrestrial organic matter under water: soil, grass, mycelium.
            if (fam == MaterialSemanticFamily.ORGANIC) stats.organicUnderwater++;
        }
        // restore, the sample is reused by the caller
        col.height = rawHeight;
        return current;
    }

    private static String id(PlanetMaterial m) {
        return m == null ? "null" : m.id();
    }

    private static GeologicalProvinceContext provinceContextOf(PlanetGeologyProfile g, int x, int z) {
        double[] w = g.provinces().weightsAt(x, z, new double[g.provinces().weights().size()]);
        int best = 0;
        for (int i = 1; i < w.length; i++) {
            if (w[i] > w[best]) best = i;
        }
        return new GeologicalProvinceContext(g.provinces().weights().get(best).province(),
                w, g.provinces().weights(), g.physical());
    }

    private static boolean allFilled(Map<String, List<Stats>> byFamily) {
        for (List<Stats> l : byFamily.values()) {
            if (l.isEmpty()) return false;
        }
        return true;
    }

    /** ACT-3: a 0..1 share as a percentage with one decimal, for the mottle table. */
    private static String pct(double share) {
        return String.format(Locale.ROOT, "%.1f%%", 100.0 * share);
    }

    private static String median(List<Integer> values) {
        if (values.isEmpty()) return "n/a";
        List<Integer> copy = new ArrayList<>(values);
        copy.sort(Integer::compareTo);
        return String.valueOf(copy.get(copy.size() / 2));
    }

    private static String percentile(List<Integer> values, double p) {
        if (values.isEmpty()) return "n/a";
        List<Integer> copy = new ArrayList<>(values);
        copy.sort(Integer::compareTo);
        int idx = (int) Math.round(p * (copy.size() - 1));
        return String.valueOf(copy.get(Math.max(0, Math.min(copy.size() - 1, idx))));
    }
}
