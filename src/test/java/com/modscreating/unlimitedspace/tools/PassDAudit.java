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
import com.modscreating.unlimitedspace.core.worldgen.materials.MaterialCatalog;
import com.modscreating.unlimitedspace.core.worldgen.materials.MaterialRole;
import com.modscreating.unlimitedspace.core.worldgen.materials.MaterialSemanticFamily;
import com.modscreating.unlimitedspace.core.worldgen.materials.MaterialSemantics;
import com.modscreating.unlimitedspace.core.worldgen.materials.MaterialSpec;
import com.modscreating.unlimitedspace.core.worldgen.materials.MaterialVariantField;
import com.modscreating.unlimitedspace.core.worldgen.materials.PlanetMaterial;
import com.modscreating.unlimitedspace.core.worldgen.vegetation.ForestFeatureModel;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

/**
 * WG PASS D headless audit: FOREST tree species / shapes / heights / density / clipping,
 * ICED open-surface shares (snow, snow layer, powder snow, ice, rock) and ROCKY quartz share.
 */
public final class PassDAudit {

    private static final int GRID = 72;
    private static final int STEP = 96;
    private static final int WORLDS_PER_TYPE = 3;

    private PassDAudit() {}

    public static void run(long seed, int maxSystems, File out) throws IOException {
        StringBuilder sb = new StringBuilder();
        sb.append("WG PASS D AUDIT — seed ").append(seed).append(", systems 0..")
                .append(maxSystems - 1).append("\n\n");
        Galaxy galaxy = Galaxy.from(seed);
        Map<PlanetType, Integer> audited = new LinkedHashMap<>();
        for (PlanetType t : new PlanetType[] {PlanetType.FOREST, PlanetType.ICE,
                PlanetType.ROCKY}) {
            audited.put(t, 0);
        }
        Map<String, Integer> aggSpecies = new TreeMap<>();
        Map<String, Integer> aggShapes = new TreeMap<>();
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
                if (type == PlanetType.FOREST) {
                    auditForest(sb, planet, profile, aggSpecies, aggShapes);
                } else {
                    auditSurface(sb, planet, profile, sampler);
                }
            }
        }
        sb.append("\nforestTotals: speciesSeen=").append(aggSpecies.size())
                .append(" shapesSeen=").append(aggShapes.size()).append('\n');
        sb.append("  speciesSeen: ").append(aggSpecies.keySet()).append('\n');
        sb.append("  shapesSeen: ").append(aggShapes.keySet()).append('\n');
        sb.append("\nAudited: ").append(audited).append("\n");
        if (out.getParentFile() != null) out.getParentFile().mkdirs();
        Files.write(out.toPath(), sb.toString().getBytes(StandardCharsets.UTF_8));
    }

    // ====================================================================== FOREST (R1)

    private static void auditForest(StringBuilder sb, Planet planet, PlanetWorldgenProfile p,
                                    Map<String, Integer> aggSpecies,
                                    Map<String, Integer> aggShapes) {
        var phys = p.geology().physical();
        double organic = phys.organicPotential();
        double density = p.properties() == null ? 0.0 : p.properties().vegetationDensity();
        double temp = phys.temperature();
        double hum = phys.humidity();
        long seed = p.vegetationSeed();
        boolean veg = p.life() != null && p.life().vegetationPermitted();
        sb.append("== ").append(planet.id().code()).append(" type=FOREST surface=")
                .append(phys.surface()).append(" ==\n");
        sb.append(String.format(Locale.ROOT,
                "  params: temp=%.3f hum=%.3f organic=%.3f density=%.3f vegetationPermitted=%s%n",
                temp, hum, organic, density, veg));
        Map<String, Integer> species = new TreeMap<>();
        Map<String, Integer> shapes = new TreeMap<>();
        int[] heights = new int[ForestFeatureModel.Shape.values().length];
        int[] hmin = new int[ForestFeatureModel.Shape.values().length];
        int[] hmax = new int[ForestFeatureModel.Shape.values().length];
        Arrays.fill(hmin, Integer.MAX_VALUE);
        Arrays.fill(hmax, Integer.MIN_VALUE);
        int total = 0;
        int minH = Integer.MAX_VALUE;
        int maxH = Integer.MIN_VALUE;
        int window = 512;
        ForestFeatureModel.Tree tree = new ForestFeatureModel.Tree();
        for (int x = 0; x < window; x += ForestFeatureModel.CELL) {
            for (int z = 0; z < window; z += ForestFeatureModel.CELL) {
                int cx = Math.floorDiv(x, ForestFeatureModel.CELL);
                int cz = Math.floorDiv(z, ForestFeatureModel.CELL);
                ForestFeatureModel.resolveInCell(seed, cx, cz, temp, hum, organic, density, tree);
                if (!tree.present()) continue;
                total++;
                species.merge(tree.species.name(), 1, Integer::sum);
                shapes.merge(tree.shape.name(), 1, Integer::sum);
                int o = tree.shape.ordinal();
                heights[o]++;
                hmin[o] = Math.min(hmin[o], tree.height);
                hmax[o] = Math.max(hmax[o], tree.height);
                minH = Math.min(minH, tree.height);
                maxH = Math.max(maxH, tree.height);
            }
        }
        double km2 = (window / 1000.0) * (window / 1000.0);
        sb.append(String.format(Locale.ROOT,
                "  forest512: trees=%d treesPerKm2=%.0f heightMin=%d heightMax=%d distinctSpecies=%d distinctShapes=%d%n",
                total, total / km2, total == 0 ? 0 : minH, total == 0 ? 0 : maxH,
                species.size(), shapes.size()));
        aggSpecies.putAll(species);
        aggShapes.putAll(shapes);
        sb.append("  species: ");
        appendSharesInt(sb, species, total);
        sb.append("\n  shapes: ");
        appendSharesInt(sb, shapes, total);
        sb.append("\n  shapeHeights:");
        for (ForestFeatureModel.Shape s : ForestFeatureModel.Shape.values()) {
            int o = s.ordinal();
            if (heights[o] == 0) continue;
            sb.append(' ').append(s.name()).append('=').append(hmin[o]).append('-').append(hmax[o]);
        }
        sb.append('\n');

        // Clipping proof: rasterise a 4x4-chunk block of the world TWICE - once as the per-chunk
        // writer does (each chunk scans the lattice cells within MAX_REACH of its own border and
        // writes only the blocks that fall inside itself), once as the full union of every tree
        // overlapping the block. If the two maps agree, no block of any tree is cut at a chunk
        // border.
        int chunks = 4;
        int span = chunks * 16;
        int reach = ForestFeatureModel.MAX_REACH;
        Map<Long, String> perChunk = new HashMap<>();
        int reachViolations = 0;
        for (int cxi = 0; cxi < chunks; cxi++) {
            for (int czi = 0; czi < chunks; czi++) {
                int bx0 = cxi * 16;
                int bz0 = czi * 16;
                int cellMinX = Math.floorDiv(bx0 - reach, ForestFeatureModel.CELL);
                int cellMaxX = Math.floorDiv(bx0 + 15 + reach, ForestFeatureModel.CELL);
                int cellMinZ = Math.floorDiv(bz0 - reach, ForestFeatureModel.CELL);
                int cellMaxZ = Math.floorDiv(bz0 + 15 + reach, ForestFeatureModel.CELL);
                for (int cx = cellMinX; cx <= cellMaxX; cx++) {
                    for (int cz = cellMinZ; cz <= cellMaxZ; cz++) {
                        ForestFeatureModel.resolveInCell(seed, cx, cz, temp, hum, organic, density,
                                tree);
                        if (!tree.present()) continue;
                        final int tx = tree.trunkX;
                        final int tz = tree.trunkZ;
                        final int[] reachFlag = new int[1];
                        ForestFeatureModel.emit(tree, (dx, dy, dz, kind) -> {
                            int x = tx + dx;
                            int z = tz + dz;
                            if (Math.abs(dx) > reach || Math.abs(dz) > reach) reachFlag[0]++;
                            if (x < bx0 || x >= bx0 + 16 || z < bz0 || z >= bz0 + 16) return;
                            perChunk.putIfAbsent(key(x, dy + 1000, z), kind.name());
                        });
                        reachViolations += reachFlag[0];
                    }
                }
            }
        }
        Map<Long, String> full = new HashMap<>();
        int cMinX = Math.floorDiv(-reach, ForestFeatureModel.CELL);
        int cMaxX = Math.floorDiv(span - 1 + reach, ForestFeatureModel.CELL);
        for (int cx = cMinX; cx <= cMaxX; cx++) {
            for (int cz = cMinX; cz <= cMaxX; cz++) {
                ForestFeatureModel.resolveInCell(seed, cx, cz, temp, hum, organic, density, tree);
                if (!tree.present()) continue;
                final int tx = tree.trunkX;
                final int tz = tree.trunkZ;
                ForestFeatureModel.emit(tree, (dx, dy, dz, kind) -> {
                    int x = tx + dx;
                    int z = tz + dz;
                    if (x < 0 || x >= span || z < 0 || z >= span) return;
                    full.putIfAbsent(key(x, dy + 1000, z), kind.name());
                });
            }
        }
        int missing = 0;
        int extra = 0;
        for (Map.Entry<Long, String> e : full.entrySet()) {
            if (!e.getValue().equals(perChunk.get(e.getKey()))) missing++;
        }
        for (Map.Entry<Long, String> e : perChunk.entrySet()) {
            if (!full.containsKey(e.getKey())) extra++;
        }
        sb.append(String.format(Locale.ROOT,
                "  clipCheck(64x64=%d chunks): perChunkBlocks=%d fullUnionBlocks=%d clipped=%d extra=%d reachViolations=%d%n",
                chunks * chunks, perChunk.size(), full.size(), missing, extra, reachViolations));
        sb.append('\n');
    }

    private static long key(int x, int y, int z) {
        return ((long) (x & 0xFFFFF) << 44) | ((long) (z & 0xFFFFF) << 24) | (y & 0xFFFFFFL);
    }

    private static void appendSharesInt(StringBuilder sb, Map<String, Integer> counts, int n) {
        List<Map.Entry<String, Integer>> list = new ArrayList<>(counts.entrySet());
        list.sort((a, b) -> b.getValue() - a.getValue());
        for (Map.Entry<String, Integer> e : list) {
            sb.append(e.getKey()).append(' ').append(String.format(Locale.ROOT, "%.1f%% ",
                    n == 0 ? 0.0 : 100.0 * e.getValue() / n));
        }
    }

    // ====================================================================== ICED + ROCKY

    private static void auditSurface(StringBuilder sb, Planet planet, PlanetWorldgenProfile p,
                                     V3ColumnSampler sampler) {
        var geo = p.geology();
        var phys = geo.physical();
        PlanetSurface surface = phys.surface();
        WorldgenColumnSample col = new WorldgenColumnSample();
        int[] coarse = new int[41 * 41];
        int ci = 0;
        for (int iz = 0; iz < 41; iz++) {
            for (int ix = 0; ix < 41; ix++) {
                sampler.sampleColumn((ix - 20) * 160, (iz - 20) * 160, col);
                coarse[ci++] = col.height;
            }
        }
        int sea = com.modscreating.unlimitedspace.core.worldgen.PlanetWaterProfile.effectiveSea(
                coarse, surface, p.seaLevel(), p.properties().waterCoverage());
        MaterialVariantField[] tables = MaterialPreviewChannels.tablesFor(phys, p.materialSeed());
        Map<String, Integer> blocks = new TreeMap<>();
        Map<String, Integer> roles = new TreeMap<>();
        int n = GRID * GRID;
        int land = 0;
        int iceFamily = 0;
        int snow = 0;
        int snowLayer = 0;
        int powder = 0;
        int ice = 0;
        int rock = 0;
        int crystal = 0;
        int flatCols = 0;
        int flatRock = 0;
        int cliffCols = 0;
        Map<String, Integer> flatByRole = new TreeMap<>();
        double[] slopes = new double[n];
        int si = 0;
        for (int iz = 0; iz < GRID; iz++) {
            for (int ix = 0; ix < GRID; ix++) {
                int x = (ix - GRID / 2) * STEP;
                int z = (iz - GRID / 2) * STEP;
                sampler.sampleColumn(x, z, col);
                double sw = col.slopeWide >= 0.0 ? col.slopeWide : col.slope;
                slopes[si++] = sw;
                if (col.height <= sea) continue;
                land++;
                if (col.materialRole == null) continue;
                roles.merge(col.materialRole.name(), 1, Integer::sum);
                MaterialVariantField f = tables[col.materialRole.ordinal()];
                int idx = f.index(col, x, z);
                if (idx < 0) continue;
                PlanetMaterial m = f.at(idx);
                String id = m.id();
                blocks.merge(id, 1, Integer::sum);
                MaterialSemanticFamily fam = MaterialSemantics.familyOf(spec(id));
                boolean isIceFam = fam == MaterialSemanticFamily.FROZEN_ICE
                        || fam == MaterialSemanticFamily.FROZEN_SNOW;
                boolean isRock = fam == MaterialSemanticFamily.ROCK
                        || fam == MaterialSemanticFamily.DARK_ROCK
                        || fam == MaterialSemanticFamily.VOLCANIC_DARK
                        || fam == MaterialSemanticFamily.VOLCANIC_ASH
                        || fam == MaterialSemanticFamily.SEDIMENTARY_ROCK
                        || fam == MaterialSemanticFamily.FROZEN_ROCK;
                boolean isCrystal = fam == MaterialSemanticFamily.CRYSTALLINE;
                if (isIceFam) iceFamily++;
                if (isRock) rock++;
                if (isCrystal) crystal++;
                if (id.equals("van.snow")) snow++;
                if (id.equals("van.snow_layer")) snowLayer++;
                if (id.equals("van.powder_snow")) powder++;
                if (id.equals("van.ice") || id.equals("van.packed_ice")
                        || id.equals("van.blue_ice")) ice++;
                boolean flat = sw < 0.20;
                if (flat) {
                    flatCols++;
                    if (isRock || isCrystal) {
                        flatRock++;
                        flatByRole.merge(col.materialRole.name() + "/" + id, 1, Integer::sum);
                    }
                }
                if (sw >= 0.45) cliffCols++;
            }
        }
        Arrays.sort(slopes);
        sb.append("== ").append(planet.id().code()).append(" type=")
                .append(planet.properties().type()).append(" surface=").append(surface)
                .append(" ==\n");
        sb.append(String.format(Locale.ROOT,
                "  params: temp=%.3f hum=%.3f sea=%d land=%d/%d%n",
                phys.temperature(), phys.humidity(), sea, land, n));
        sb.append("  roles: ");
        appendShares(sb, roles, land);
        sb.append("\n  blocks: ");
        appendShares(sb, blocks, land, 16);
        sb.append("\n");
        double ld = Math.max(1, land);
        int quartz = 0;
        for (Map.Entry<String, Integer> e : blocks.entrySet()) {
            String id = e.getKey();
            if (id.contains("quartz") || id.contains("amethyst") || id.contains("glass")
                    || id.contains("crystalstone") || id.contains("prismstone")) {
                quartz += e.getValue();
            }
        }
        String tag = surface == PlanetSurface.SOLID_ICE ? "  icedSurface: " : "  rockySurface: ";
        sb.append(String.format(Locale.ROOT,
                tag + "iceFamily=%.2f%% snow=%.2f%% snowLayer=%.2f%% powder=%.2f%% ice=%.2f%% rock=%.2f%% crystal=%.2f%% quartzShare=%.2f%% distinctBlocks=%d plainStone=%.2f%%%n",
                100.0 * iceFamily / ld, 100.0 * snow / ld, 100.0 * snowLayer / ld,
                100.0 * powder / ld, 100.0 * ice / ld, 100.0 * rock / ld, 100.0 * crystal / ld,
                100.0 * quartz / ld, blocks.size(),
                100.0 * blocks.getOrDefault("van.stone", 0) / ld));
        if (surface != PlanetSurface.SOLID_ICE) {
            sb.append("  rockyTables:");
            for (MaterialRole role : MaterialRole.values()) {
                MaterialVariantField f = tables[role.ordinal()];
                if (f == null || f.size() == 0 || !roles.containsKey(role.name())) continue;
                sb.append(' ').append(role.name()).append('=').append(f.size()).append('[');
                for (int i = 0; i < f.size(); i++) {
                    if (i > 0) sb.append(',');
                    sb.append(f.at(i).id());
                }
                sb.append(']');
            }
            sb.append('\n');
        }
        sb.append(surface == PlanetSurface.SOLID_ICE ? "  icedSlope: " : "  rockySlope: ");
        sb.append(String.format(Locale.ROOT,
                "p50=%.3f p75=%.3f p90=%.3f p95=%.3f p99=%.3f flat(<0.20)=%d flatRockOrCrystal=%d (%.2f%%) cliff(>=%.2f)=%d (%.1f%%)%n",
                slopes[n / 2], slopes[n * 3 / 4], slopes[n * 9 / 10], slopes[n * 95 / 100],
                slopes[n * 99 / 100], flatCols, flatRock,
                flatCols == 0 ? 0.0 : 100.0 * flatRock / flatCols,
                com.modscreating.unlimitedspace.core.worldgen.materials.SurfaceMaterialField
                        .ICE_CLIFF_SLOPE, cliffCols, 100.0 * cliffCols / n));
        if (!flatByRole.isEmpty() && surface == PlanetSurface.SOLID_ICE) {
            sb.append("  icedFlatRockByRole: ").append(flatByRole).append('\n');
        }
        sb.append('\n');
    }

    private static void appendShares(StringBuilder sb, Map<String, Integer> counts, int n) {
        appendShares(sb, counts, n, 12);
    }

    private static void appendShares(StringBuilder sb, Map<String, Integer> counts, int n,
                                     int max) {
        List<Map.Entry<String, Integer>> list = new ArrayList<>(counts.entrySet());
        list.sort((a, b) -> b.getValue() - a.getValue());
        int shown = 0;
        for (Map.Entry<String, Integer> e : list) {
            if (shown++ >= max) break;
            sb.append(e.getKey()).append(' ').append(String.format(Locale.ROOT, "%.1f%% ",
                    n == 0 ? 0.0 : 100.0 * e.getValue() / n));
        }
    }

    private static MaterialSpec spec(String id) {
        for (MaterialSpec s : MaterialCatalog.all()) {
            if (s.id().equals(id)) return s;
        }
        throw new IllegalStateException("unknown spec " + id);
    }
}
