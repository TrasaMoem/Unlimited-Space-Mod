package com.modscreating.unlimitedspace.tools;

import com.modscreating.unlimitedspace.core.galaxy.CelestialObject;
import com.modscreating.unlimitedspace.core.galaxy.Galaxy;
import com.modscreating.unlimitedspace.core.galaxy.ObjectKind;
import com.modscreating.unlimitedspace.core.planets.Planet;
import com.modscreating.unlimitedspace.core.planets.PlanetSurface;
import com.modscreating.unlimitedspace.core.planets.PlanetType;
import com.modscreating.unlimitedspace.core.worldgen.PlanetWorldgenProfile;
import com.modscreating.unlimitedspace.core.worldgen.biome.V3ColumnSampler;
import com.modscreating.unlimitedspace.core.worldgen.biome.WorldgenColumnSample;
import com.modscreating.unlimitedspace.core.worldgen.materials.MaterialSemanticFamily;
import com.modscreating.unlimitedspace.core.worldgen.materials.MaterialSemantics;
import com.modscreating.unlimitedspace.core.worldgen.materials.MaterialSpec;
import com.modscreating.unlimitedspace.core.worldgen.materials.MaterialVariantField;
import com.modscreating.unlimitedspace.core.worldgen.materials.MaterialCatalog;
import com.modscreating.unlimitedspace.core.worldgen.materials.PlanetMaterial;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

/**
 * WG PASS B headless audit. Measures ROCKY / ICED / DESERT / FOREST on real worlds from the
 * seed -&gt; profile path, through the production column sampler and variant tables.
 */
public final class PassBAudit {

    private static final int GRID = 72;
    private static final int STEP = 96;
    private static final int MAP_GRID = 96;
    private static final int MAP_STEP = 16;
    private static final int WORLDS_PER_TYPE = 3;

    private PassBAudit() {}

    public static void run(long seed, int maxSystems, File out) throws IOException {
        StringBuilder sb = new StringBuilder();
        sb.append("WG PASS B AUDIT — seed ").append(seed).append(", systems 0..")
                .append(maxSystems - 1).append("\n\n");
        Galaxy galaxy = Galaxy.from(seed);
        Map<PlanetType, Integer> audited = new LinkedHashMap<>();
        for (PlanetType t : new PlanetType[] {PlanetType.ROCKY, PlanetType.ICE,
                PlanetType.DESERT, PlanetType.FOREST}) {
            audited.put(t, 0);
        }
        for (int system = 0; system < maxSystems; system++) {
            if (!galaxy.exists(system)) continue;
            var sys = galaxy.getStarSystem(galaxy.systemId(system));
            for (CelestialObject obj : sys.canonicalCelestialObjects()) {
                if (obj.kind() != ObjectKind.PLANET) continue;
                Planet planet = obj.planet();
                PlanetType type = planet.properties().type();
                if (!audited.containsKey(type)) continue;
                if (audited.get(type) >= WORLDS_PER_TYPE) continue;
                PlanetWorldgenProfile profile = PlanetWorldgenProfile.from(planet.id(), seed);
                if (profile.geology() == null || profile.geology().physical() == null) continue;
                V3ColumnSampler sampler = FinalWorldgenPackage.samplerFor(profile);
                if (sampler == null) continue;
                audited.put(type, audited.get(type) + 1);
                auditWorld(sb, planet, profile, sampler);
            }
        }
        sb.append("\nAudited: ").append(audited).append("\n");
        if (out.getParentFile() != null) out.getParentFile().mkdirs();
        Files.write(out.toPath(), sb.toString().getBytes(StandardCharsets.UTF_8));
    }

    private static void auditWorld(StringBuilder sb, Planet planet, PlanetWorldgenProfile p,
                                   V3ColumnSampler sampler) {
        var geo = p.geology();
        var phys = geo.physical();
        PlanetSurface surface = phys.surface();
        WorldgenColumnSample col = new WorldgenColumnSample();
        // effective sea: the SAME pure authority the chunk generator uses (R2 magma sea, R4
        // FOREST real-coverage sea, R2 ICED frozen-lake sea).
        int[] coarse = new int[41 * 41];
        int ci = 0;
        for (int iz = 0; iz < 41; iz++) {
            for (int ix = 0; ix < 41; ix++) {
                sampler.sampleColumn((ix - 20) * 160, (iz - 20) * 160, col);
                coarse[ci++] = col.height;
            }
        }
        double analyticSea = p.seaLevel();
        int sea = com.modscreating.unlimitedspace.core.worldgen.PlanetWaterProfile.effectiveSea(
                coarse, surface, analyticSea, p.properties().waterCoverage());
        // WG POLISH: use the SAME facies seed the chunk generator uses (p.materialSeed()), so the
        // audit measures the surface the game actually paints.
        MaterialVariantField[] tables = MaterialPreviewChannels.tablesFor(phys, p.materialSeed());
        sb.append("== ").append(planet.id().code()).append(" type=")
                .append(planet.properties().type()).append(" surface=").append(surface)
                .append(" ==\n");
        sb.append(String.format(Locale.ROOT,
                "  params: temp=%.3f hum=%.3f waterCov=%.3f waterAbund=%.3f base=%.1f amp=%.1f sea=%.1f hasWater=%s theme=%s%n",
                phys.temperature(), phys.humidity(), p.properties().waterCoverage(),
                phys.waterAbundance(), p.baseHeight(), p.amplitude(), (double) sea, p.hasWater(),
                geo.colorTheme() == null ? "?" : geo.colorTheme().label()));
        var palette = geo.palette();
        var phase = com.modscreating.unlimitedspace.core.worldgen.fluids.WaterPhaseModel
                .ofProfile(phys);
        var fluidFam = geo.fluidEcology() == null ? null : geo.fluidEcology().global();
        var ocean = com.modscreating.unlimitedspace.core.worldgen.fluids.OceanEcology.of(phys);
        sb.append("  fluids: phase=").append(phase).append(" family=").append(fluidFam)
                .append(" ocean=").append(ocean)
                .append(" canHold=").append(phys.canHoldSurfaceLiquid()).append("\n");
        sb.append("  palette: surf=").append(palette.primarySurface() == null ? "-" : palette.primarySurface().id())
                .append(" sec=").append(palette.secondarySurface() == null ? "-" : palette.secondarySurface().id())
                .append(" sed=").append(palette.sediment() == null ? "-" : palette.sediment().id())
                .append(" mtn=").append(palette.mountain() == null ? "-" : palette.mountain().id())
                .append(" deep=").append(palette.deepStone() == null ? "-" : palette.deepStone().id())
                .append("\n");

        Map<String, Integer> blocks = new TreeMap<>();
        Map<String, Integer> fams = new TreeMap<>();
        Map<String, Integer> roles = new TreeMap<>();
        Map<String, Integer> biomes = new TreeMap<>();
        Map<String, Integer> landforms = new TreeMap<>();
        int n = GRID * GRID;
        int half = GRID / 2;
        int[] hs = new int[n];
        int below = 0;
        int gi = 0;
        double slopeSum = 0;
        int[] flat = new int[1];
        int[] rugged = new int[1];
        int[] rockOutcrop = new int[1];
        int[] blueIce = new int[1];
        int[] frozen = new int[1];
        int[] sandFam = new int[1];
        int[] mesaEdge = new int[1];
        int[][] hgrid = new int[GRID][GRID];
        for (int iz = 0; iz < GRID; iz++) {
            for (int ix = 0; ix < GRID; ix++) {
                int x = (ix - half) * STEP;
                int z = (iz - half) * STEP;
                sampler.sampleColumn(x, z, col);
                hs[gi++] = col.height;
                hgrid[iz][ix] = col.height;
                if (col.height < sea) below++;
                slopeSum += col.slope;
                if (col.biome != null) biomes.merge(col.biome.id(), 1, Integer::sum);
                landforms.merge(col.landform.name(), 1, Integer::sum);
                if (col.materialRole != null) {
                    roles.merge(col.materialRole.name(), 1, Integer::sum);
                    MaterialVariantField f = tables[col.materialRole.ordinal()];
                    int idx = f.index(col, x, z);
                    if (idx >= 0) {
                        PlanetMaterial m = f.at(idx);
                        String id = m.id();
                        blocks.merge(id, 1, Integer::sum);
                        MaterialSemanticFamily fam = MaterialSemantics.familyOf(spec(id));
                        fams.merge(fam.name(), 1, Integer::sum);
                        if (fam == MaterialSemanticFamily.FROZEN_ICE
                                || fam == MaterialSemanticFamily.FROZEN_SNOW
                                || fam == MaterialSemanticFamily.FROZEN_ROCK) frozen[0]++;
                        if (fam == MaterialSemanticFamily.SAND
                                || fam == MaterialSemanticFamily.RED_DUST) sandFam[0]++;
                        if (fam == MaterialSemanticFamily.ROCK
                                || fam == MaterialSemanticFamily.DARK_ROCK
                                || fam == MaterialSemanticFamily.VOLCANIC_DARK) rockOutcrop[0]++;
                        if (id.equals("van.blue_ice")) blueIce[0]++;
                        boolean ice = id.equals("van.packed_ice") || id.equals("van.snow")
                                || id.equals("van.blue_ice");
                        // local relief over +-2 cells (192 blocks)
                        int lo = Integer.MAX_VALUE, hi = Integer.MIN_VALUE;
                        for (int dz = -2; dz <= 2; dz++) {
                            for (int dx = -2; dx <= 2; dx++) {
                                int jz = Math.max(0, Math.min(GRID - 1, iz + dz));
                                int jx = Math.max(0, Math.min(GRID - 1, ix + dx));
                                lo = Math.min(lo, hgrid[jz][jx]);
                                hi = Math.max(hi, hgrid[jz][jx]);
                            }
                        }
                        if (ice && hi - lo <= 3) flat[0]++;
                        if (hi - lo >= 16) rugged[0]++;
                    }
                }
            }
        }
        for (int iz = 0; iz < GRID; iz++) {
            for (int ix = 0; ix < GRID; ix++) {
                if (ix + 1 < GRID && Math.abs(hgrid[iz][ix] - hgrid[iz][ix + 1]) >= 6) mesaEdge[0]++;
                if (iz + 1 < GRID && Math.abs(hgrid[iz][ix] - hgrid[iz + 1][ix]) >= 6) mesaEdge[0]++;
            }
        }
        int[] sorted = hs.clone();
        java.util.Arrays.sort(sorted);
        double mean = 0;
        for (int h : hs) mean += h;
        mean /= n;
        double var = 0;
        for (int h : hs) var += (h - mean) * (h - mean);
        double std = Math.sqrt(var / n);
        sb.append(String.format(Locale.ROOT,
                "  terrain: H p10=%d p50=%d p90=%d min=%d max=%d P90P10=%d std=%.1f meanSlope=%.3f cliffEdge=%.1f%%%n",
                sorted[n / 10], sorted[n / 2], sorted[n * 9 / 10], sorted[0], sorted[n - 1],
                sorted[n * 9 / 10] - sorted[n / 10], std, slopeSum / n,
                100.0 * mesaEdge[0] / (2.0 * n)));
        sb.append(String.format(Locale.ROOT,
                "  water: belowSea=%.1f%% land=%.1f%%%n",
                100.0 * below / n, 100.0 - 100.0 * below / n));
        sb.append(String.format(Locale.ROOT,
                "  ice: flatIce=%.1f%% ruggedCells=%.1f%% frozenFam=%.1f%% rockOutcrop=%.1f%% blueIce=%.1f%% sandFam=%.1f%%%n",
                100.0 * flat[0] / n, 100.0 * rugged[0] / n, 100.0 * frozen[0] / n,
                100.0 * rockOutcrop[0] / n, 100.0 * blueIce[0] / n, 100.0 * sandFam[0] / n));
        sb.append("  biomes: ");
        appendShares(sb, biomes, n);
        sb.append("\n  landforms: ");
        appendShares(sb, landforms, n);
        sb.append("\n  roles: ");
        appendShares(sb, roles, n);
        sb.append("\n  families: ");
        appendShares(sb, fams, n);
        sb.append("\n  blocks: ");
        appendShares(sb, blocks, n, 16);
        sb.append("\n");

        if (surface == PlanetSurface.SOLID_DESERT) {
            desertMap(sb, p, sampler, tables);
        }
        if (surface == PlanetSurface.SOLID_ROCKY) {
            int red = 0, grey = 0, ochre = 0, dark = 0;
            for (Map.Entry<String, Integer> e : blocks.entrySet()) {
                String id = e.getKey();
                int c = e.getValue();
                if (id.contains("red") || id.contains("rust") || id.contains("orange")
                        || id.contains("brown")) red += c;
                else if (id.contains("terracotta") || id.contains("sandstone")
                        || id.equals("van.smooth_basalt")) ochre += c;
                else if (id.contains("basalt") || id.contains("blackstone")) dark += c;
                else grey += c;
            }
            sb.append(String.format(Locale.ROOT,
                    "  ROCKY provinces: rust/red=%.1f%% ochre=%.1f%% grey-brown=%.1f%% basalt=%.1f%% "
                            + "distinctBlocks=%d plainStone=%.1f%%%n",
                    100.0 * red / n, 100.0 * ochre / n, 100.0 * grey / n, 100.0 * dark / n,
                    blocks.size(), 100.0 * blocks.getOrDefault("van.stone", 0) / n));
            long fs = p.geology().featureSeed();
            int boulders = 0, basaltPatch = 0, cols = 0;
            for (int z = 0; z < 1600; z += 16) {
                for (int x = 0; x < 1600; x += 16) {
                    cols++;
                    if (com.modscreating.unlimitedspace.core.worldgen.features.RockyLandforms
                            .boulderHeightAt(fs, x, z) > 0) boulders++;
                    if (com.modscreating.unlimitedspace.core.worldgen.features.RockyLandforms
                            .basaltPatchAt(fs, x, z)) basaltPatch++;
                }
            }
            sb.append(String.format(Locale.ROOT,
                    "  ROCKY features(1600x1600 step16): boulders=%.2f%% basaltPatch=%.2f%%%n",
                    100.0 * boulders / cols, 100.0 * basaltPatch / cols));
        }
        sb.append("\n");
    }

    /** Fine material map for DESERT: shade-biome shares, dominance, sand-only proof, quicksand. */
    private static void desertMap(StringBuilder sb, PlanetWorldgenProfile p, V3ColumnSampler sampler,
                                  MaterialVariantField[] tables) {
        WorldgenColumnSample col = new WorldgenColumnSample();
        int n = MAP_GRID * MAP_GRID;
        String[] ids = new String[n];
        String[] biomes = new String[n];
        Map<String, Integer> counts = new TreeMap<>();
        Map<String, Integer> biomeCounts = new TreeMap<>();
        int nonSand = 0;
        int[] heights = new int[n];
        for (int iz = 0; iz < MAP_GRID; iz++) {
            for (int ix = 0; ix < MAP_GRID; ix++) {
                int x = ix * MAP_STEP;
                int z = iz * MAP_STEP;
                sampler.sampleColumn(x, z, col);
                heights[iz * MAP_GRID + ix] = col.height;
                if (col.biome != null) {
                    biomeCounts.merge(col.biome.id(), 1, Integer::sum);
                    biomes[iz * MAP_GRID + ix] = col.biome.id();
                } else {
                    biomes[iz * MAP_GRID + ix] = "-";
                }
                String id = "-";
                if (col.materialRole != null) {
                    MaterialVariantField f = tables[col.materialRole.ordinal()];
                    int idx = f.index(col, x, z);
                    if (idx >= 0) id = f.at(idx).id();
                }
                ids[iz * MAP_GRID + ix] = id;
                counts.merge(id, 1, Integer::sum);
                if (!MaterialSemantics.isDesertSurfaceMaterial(id)) nonSand++;
            }
        }
        sb.append("  DESERT fine map (96x96 step 16 = 1536 blocks):\n    blocks: ");
        appendShares(sb, counts, n, 14);
        sb.append("\n    biomes: ");
        appendShares(sb, biomeCounts, n);
        sb.append("\n");

        var geo = p.geology();
        var phys = geo.physical();
        long shadeSeed = com.modscreating.unlimitedspace.core.worldgen.terrain.DesertShadeField
                .seedOf(phys);
        // Per shade biome: area share, dominant-shade share and sand-family share.
        for (int sh = 0; sh < com.modscreating.unlimitedspace.core.worldgen.terrain
                .DesertShadeField.COUNT; sh++) {
            String duneId = com.modscreating.unlimitedspace.core.worldgen.terrain.DesertShadeField
                    .biomeId(sh, false);
            String plainId = com.modscreating.unlimitedspace.core.worldgen.terrain.DesertShadeField
                    .biomeId(sh, true);
            String matId = com.modscreating.unlimitedspace.core.worldgen.terrain.DesertShadeField
                    .materialId(sh);
            int cols = 0;
            int dom = 0;
            int sandFam = 0;
            for (int i = 0; i < n; i++) {
                String b = biomes[i];
                if (!duneId.equals(b) && !plainId.equals(b)) continue;
                cols++;
                if (matId.equals(ids[i])) dom++;
                if (MaterialSemantics.isDesertSurfaceMaterial(ids[i])) sandFam++;
            }
            sb.append(String.format(Locale.ROOT,
                    "    shadeBiome %s: area=%.1f%% dune=%.1f%% plain=%.1f%% dom=%.1f%% sandFam=%.1f%%%n",
                    com.modscreating.unlimitedspace.core.worldgen.terrain.DesertShadeField.key(sh),
                    100.0 * cols / n,
                    100.0 * biomeCounts.getOrDefault(duneId, 0) / n,
                    100.0 * biomeCounts.getOrDefault(plainId, 0) / n,
                    cols == 0 ? 0.0 : 100.0 * dom / cols,
                    cols == 0 ? 0.0 : 100.0 * sandFam / cols));
        }
        // Average region size per shade on a 4096x4096 block window (pure shade authority, step 16).
        int rg = 256;
        int rstep = 16;
        double cellBlocks = rstep * (double) rstep;
        int[][] label = new int[com.modscreating.unlimitedspace.core.worldgen.terrain
                .DesertShadeField.COUNT][rg * rg];
        int[] next = new int[com.modscreating.unlimitedspace.core.worldgen.terrain
                .DesertShadeField.COUNT];
        int[] rCount = new int[rg * rg];
        StringBuilder regSb = new StringBuilder("    regionStats(4096x4096 step16):");
        for (int sh = 0; sh < com.modscreating.unlimitedspace.core.worldgen.terrain
                .DesertShadeField.COUNT; sh++) {
            java.util.Arrays.fill(rCount, 0);
            int[] lab = label[sh];
            java.util.Arrays.fill(lab, 0);
            int[] stack = new int[rg * rg];
            for (int iz = 0; iz < rg; iz++) {
                for (int ix = 0; ix < rg; ix++) {
                    int idx = iz * rg + ix;
                    if (lab[idx] != 0) continue;
                    int shade = com.modscreating.unlimitedspace.core.worldgen.terrain
                            .DesertShadeField.shadeOf(
                            com.modscreating.unlimitedspace.core.worldgen.terrain.DesertShadeField
                                    .samplePacked(shadeSeed, ix * rstep, iz * rstep));
                    if (shade != sh) continue;
                    int id = ++next[sh];
                    int area = 0;
                    int sp = 0;
                    stack[sp++] = idx;
                    lab[idx] = id;
                    while (sp > 0) {
                        int cur = stack[--sp];
                        area++;
                        int cx = cur % rg;
                        int cz = cur / rg;
                        if (cx > 0 && lab[cur - 1] == 0
                                && shadeAtGrid(shadeSeed, (cx - 1) * rstep, cz * rstep) == sh) {
                            lab[cur - 1] = id;
                            stack[sp++] = cur - 1;
                        }
                        if (cx < rg - 1 && lab[cur + 1] == 0
                                && shadeAtGrid(shadeSeed, (cx + 1) * rstep, cz * rstep) == sh) {
                            lab[cur + 1] = id;
                            stack[sp++] = cur + 1;
                        }
                        if (cz > 0 && lab[cur - rg] == 0
                                && shadeAtGrid(shadeSeed, cx * rstep, (cz - 1) * rstep) == sh) {
                            lab[cur - rg] = id;
                            stack[sp++] = cur - rg;
                        }
                        if (cz < rg - 1 && lab[cur + rg] == 0
                                && shadeAtGrid(shadeSeed, cx * rstep, (cz + 1) * rstep) == sh) {
                            lab[cur + rg] = id;
                            stack[sp++] = cur + rg;
                        }
                    }
                    rCount[id] = area;
                }
            }
            int total = 0;
            int regions = 0;
            double acrossSum = 0.0;
            for (int id = 1; id <= next[sh]; id++) {
                int a = rCount[id];
                if (a < 2) continue;
                total += a;
                regions++;
                acrossSum += Math.sqrt(a * cellBlocks);   // equivalent square side, blocks
            }
            double totalCells = (double) rg * rg;
            if (regions == 0) {
                regSb.append(String.format(Locale.ROOT, " %s[share=0.0%% regions=0 avgAcross=0]",
                        com.modscreating.unlimitedspace.core.worldgen.terrain.DesertShadeField
                                .key(sh)));
            } else {
                double avgArea = total * cellBlocks / regions;
                double avgAcross = acrossSum / regions;
                regSb.append(String.format(Locale.ROOT,
                        " %s[share=%.1f%% regions=%d avgAcross=%.0fblk avgArea=%.0fblk2]",
                        com.modscreating.unlimitedspace.core.worldgen.terrain.DesertShadeField
                                .key(sh), 100.0 * total / totalCells, regions, avgAcross, avgArea));
            }
        }
        sb.append(regSb).append("\n");

        // Flat-dune share (merged dune_plain family): plain variety of every shade.
        int flatCols = 0;
        for (int i = 0; i < n; i++) {
            if (com.modscreating.unlimitedspace.core.worldgen.terrain.DesertShadeField
                    .isPlainBiome(biomes[i])) flatCols++;
        }
        // Quicksand share inside the vanilla-sand biome (the ONLY biome it may appear in).
        long fs = geo.featureSeed();
        int vanillaCols = 0;
        int quickOn = 0;
        int quickOutside = 0;
        for (int z = 0; z < 2048; z += 8) {
            for (int x = 0; x < 2048; x += 8) {
                int packed = com.modscreating.unlimitedspace.core.worldgen.terrain.DesertShadeField
                        .samplePacked(shadeSeed, x, z);
                boolean vanilla = com.modscreating.unlimitedspace.core.worldgen.terrain
                        .DesertShadeField.shadeOf(packed)
                        == com.modscreating.unlimitedspace.core.worldgen.terrain.DesertShadeField
                                .VANILLA;
                boolean on = com.modscreating.unlimitedspace.core.worldgen.features.DesertLandforms
                        .quicksandAt(fs, x, z);
                if (vanilla) {
                    vanillaCols++;
                    if (on) quickOn++;
                } else if (on) {
                    quickOutside++;
                }
            }
        }
        sb.append(String.format(Locale.ROOT, "    nonSandShare=%.2f%%%n", 100.0 * nonSand / n));
        sb.append(String.format(Locale.ROOT, "    flatShare=%.1f%%%n", 100.0 * flatCols / n));
        sb.append(String.format(Locale.ROOT,
                "    quicksandInVanillaBiome(2048x2048 step8): share=%.2f%% (vanillaCols=%d on=%d outside=%d)%n",
                vanillaCols == 0 ? 0.0 : 100.0 * quickOn / vanillaCols, vanillaCols, quickOn,
                quickOutside));
        int flatCells = 0;
        for (int iz = 1; iz < MAP_GRID - 1; iz++) {
            for (int ix = 1; ix < MAP_GRID - 1; ix++) {
                int h = heights[iz * MAP_GRID + ix];
                int lo = h, hi = h;
                for (int dz = -1; dz <= 1; dz++) {
                    for (int dx = -1; dx <= 1; dx++) {
                        int v = heights[(iz + dz) * MAP_GRID + ix + dx];
                        lo = Math.min(lo, v);
                        hi = Math.max(hi, v);
                    }
                }
                if (hi - lo <= 4) flatCells++;
            }
        }
        sb.append(String.format(Locale.ROOT,
                "    lowReliefCells(local range<=4 over 96blk)=%.1f%%%n",
                100.0 * flatCells / ((MAP_GRID - 2) * (MAP_GRID - 2))));
    }

    private static int shadeAtGrid(long seed, int x, int z) {
        return com.modscreating.unlimitedspace.core.worldgen.terrain.DesertShadeField
                .shadeOf(com.modscreating.unlimitedspace.core.worldgen.terrain.DesertShadeField
                        .samplePacked(seed, x, z));
    }

    /** 4-neighbour connected components of cells equal to {@code id}; labels 1..k. */
    private static int[] labels(String[] ids, String id) {
        int n = ids.length;
        int[] label = new int[n];
        int next = 0;
        int[] stack = new int[n];
        for (int start = 0; start < n; start++) {
            if (label[start] != 0 || !id.equals(ids[start])) continue;
            next++;
            int sp = 0;
            stack[sp++] = start;
            label[start] = next;
            while (sp > 0) {
                int i = stack[--sp];
                int ix = i % MAP_GRID;
                int iz = i / MAP_GRID;
                if (ix > 0 && label[i - 1] == 0 && id.equals(ids[i - 1])) {
                    label[i - 1] = next; stack[sp++] = i - 1;
                }
                if (ix < MAP_GRID - 1 && label[i + 1] == 0 && id.equals(ids[i + 1])) {
                    label[i + 1] = next; stack[sp++] = i + 1;
                }
                if (iz > 0 && label[i - MAP_GRID] == 0 && id.equals(ids[i - MAP_GRID])) {
                    label[i - MAP_GRID] = next; stack[sp++] = i - MAP_GRID;
                }
                if (iz < MAP_GRID - 1 && label[i + MAP_GRID] == 0 && id.equals(ids[i + MAP_GRID])) {
                    label[i + MAP_GRID] = next; stack[sp++] = i + MAP_GRID;
                }
            }
        }
        return label;
    }

    private static void appendShares(StringBuilder sb, Map<String, Integer> counts, int n) {
        appendShares(sb, counts, n, 12);
    }

    private static void appendShares(StringBuilder sb, Map<String, Integer> counts, int n, int max) {
        List<Map.Entry<String, Integer>> list = new ArrayList<>(counts.entrySet());
        list.sort((a, b) -> b.getValue() - a.getValue());
        int shown = 0;
        for (Map.Entry<String, Integer> e : list) {
            if (shown++ >= max) break;
            sb.append(e.getKey()).append(' ').append(String.format(Locale.ROOT, "%.1f%% ",
                    100.0 * e.getValue() / n));
        }
    }

    private static MaterialSpec spec(String id) {
        for (MaterialSpec s : MaterialCatalog.all()) {
            if (s.id().equals(id)) return s;
        }
        throw new IllegalStateException("unknown spec " + id);
    }
}
