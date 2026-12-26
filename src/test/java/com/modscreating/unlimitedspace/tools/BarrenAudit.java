package com.modscreating.unlimitedspace.tools;

import com.modscreating.unlimitedspace.core.galaxy.CelestialObject;
import com.modscreating.unlimitedspace.core.galaxy.Galaxy;
import com.modscreating.unlimitedspace.core.galaxy.ObjectKind;
import com.modscreating.unlimitedspace.core.planets.Planet;
import com.modscreating.unlimitedspace.core.planets.PlanetType;
import com.modscreating.unlimitedspace.core.worldgen.PlanetWorldgenProfile;
import com.modscreating.unlimitedspace.core.worldgen.biome.V3ColumnSampler;
import com.modscreating.unlimitedspace.core.worldgen.biome.WorldgenColumnSample;
import com.modscreating.unlimitedspace.core.worldgen.materials.MaterialSemantics;
import com.modscreating.unlimitedspace.core.worldgen.materials.MaterialVariantField;
import com.modscreating.unlimitedspace.core.worldgen.materials.PlanetMaterial;
import com.modscreating.unlimitedspace.core.worldgen.profile.PlanetPhysicalProfile;
import com.modscreating.unlimitedspace.core.worldgen.terrain.BarrenPlateField;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

/**
 * WG PASS C — BARREN cracked hardpan plate audit. Measures the reworked Barren surface (plate
 * mosaic of muted hardpan materials + dark crack bottoms) on REAL worlds from the seed -&gt;
 * profile path through the production column sampler and variant tables.
 *
 * <p>Reported per world: palette / theme, plate vs crack share, plate material shares and
 * families, open-surface non-hardpan share (stone / astral basalt must be 0% on open plates),
 * plate cell size statistics (blocks), the terrain relief and the oasis share.
 */
public final class BarrenAudit {

    private static final int GRID = 100;
    private static final int STEP = 160;

    private BarrenAudit() {}

    public static void run(long seed, int maxSystems, int maxWorlds, File out) throws IOException {
        StringBuilder sb = new StringBuilder();
        sb.append("WG PASS C — BARREN HARDPAN PLATE AUDIT — seed ").append(seed)
                .append(", systems 0..").append(maxSystems - 1).append("\n\n");
        Galaxy galaxy = Galaxy.from(seed);
        int found = 0;
        int totalPlanets = 0;
        int audited = 0;
        for (int system = 0; system < maxSystems; system++) {
            if (!galaxy.exists(system)) continue;
            var sys = galaxy.getStarSystem(galaxy.systemId(system));
            for (CelestialObject obj : sys.canonicalCelestialObjects()) {
                if (obj.kind() != ObjectKind.PLANET) continue;
                totalPlanets++;
                Planet planet = obj.planet();
                if (planet.properties().type() != PlanetType.BARREN) continue;
                found++;
                if (audited >= maxWorlds) continue;
                PlanetWorldgenProfile profile = PlanetWorldgenProfile.from(planet.id(), seed);
                if (profile.geology() == null || profile.geology().physical() == null) continue;
                V3ColumnSampler sampler = FinalWorldgenPackage.samplerFor(profile);
                if (sampler == null) continue;
                audited++;
                auditWorld(sb, planet, profile, sampler);
            }
        }
        sb.append("\nBooks: planets scanned=").append(totalPlanets)
                .append(", PlanetType.BARREN found=").append(found)
                .append(", audited=").append(audited).append("\n");
        if (out.getParentFile() != null) out.getParentFile().mkdirs();
        Files.write(out.toPath(), sb.toString().getBytes(StandardCharsets.UTF_8));
    }

    private static void auditWorld(StringBuilder sb, Planet planet, PlanetWorldgenProfile p,
                                   V3ColumnSampler sampler) {
        var geo = p.geology();
        PlanetPhysicalProfile phys = geo.physical();
        WorldgenColumnSample col = new WorldgenColumnSample();
        sb.append("== ").append(planet.id().code()).append(" type=").append(planet.properties().type())
                .append(" surface=").append(planet.properties().surface())
                .append(" mode=").append(com.modscreating.unlimitedspace.core.worldgen.profile
                        .PlanetSurfaceMode.forProfile(p)).append(" ==\n");
        sb.append(String.format(Locale.ROOT,
                "  physical: temp=%.3f(%s) hum=%.3f water=%.3f A=%.1f theme=%s%n",
                phys.temperature(), phys.temperatureBand(), phys.humidity(),
                phys.waterAbundance(),
                geo.relief() == null ? 0.0
                        : geo.relief().macroAmplitudeBlocks(phys.erosion(), phys.surface()),
                geo.colorTheme() == null ? "?" : geo.colorTheme().label()));
        sb.append("  palette: surface=").append(geo.palette().primarySurface() == null ? "null"
                        : geo.palette().primarySurface().id())
                .append(" secondary=").append(geo.palette().secondarySurface() == null ? "null"
                        : geo.palette().secondarySurface().id())
                .append(" mountain=").append(geo.palette().mountain() == null ? "null"
                        : geo.palette().mountain().id())
                .append(" deep=").append(geo.palette().deepStone() == null ? "null"
                        : geo.palette().deepStone().id())
                .append(" sediment=").append(geo.palette().sediment() == null ? "null"
                        : geo.palette().sediment().id()).append("\n");

        MaterialVariantField[] tables = MaterialPreviewChannels.tablesFor(phys, p.planetSeed());
        long plateSeed = BarrenPlateField.seedOf(phys);
        Map<String, Integer> blockCounts = new TreeMap<>();
        Map<String, Integer> crackBlockCounts = new TreeMap<>();
        Map<String, Integer> famCounts = new TreeMap<>();
        Map<String, Integer> roleCounts = new TreeMap<>();
        int n = GRID * GRID;
        int half = GRID / 2;
        int[] heights = new int[n];
        int gi = 0;
        int plates = 0;
        int cracks = 0;
        int depthSum = 0;
        int nonHardpan = 0;
        int stoneOpen = 0;
        int astralOpen = 0;
        for (int iz = 0; iz < GRID; iz++) {
            for (int ix = 0; ix < GRID; ix++) {
                int x = (ix - half) * STEP;
                int z = (iz - half) * STEP;
                sampler.sampleColumn(x, z, col);
                heights[gi++] = col.height;
                if (col.materialRole != null) {
                    roleCounts.merge(col.materialRole.name(), 1, Integer::sum);
                }
                MaterialVariantField field = col.materialRole == null
                        ? null : tables[col.materialRole.ordinal()];
                if (field == null) continue;
                int idx = field.index(col, x, z);
                if (idx < 0) continue;
                PlanetMaterial m = field.at(idx);
                String id = m.id();
                long packed = BarrenPlateField.sample(plateSeed, x, z);
                boolean crack = BarrenPlateField.isCrack(packed);
                if (crack) {
                    cracks++;
                    depthSum += BarrenPlateField.crackDepth(packed);
                    crackBlockCounts.merge(id, 1, Integer::sum);
                    continue;
                }
                plates++;
                blockCounts.merge(id, 1, Integer::sum);
                famCounts.merge(MaterialSemantics.familyOf(MaterialSpecLookup.spec(id)).name(),
                        1, Integer::sum);
                if (!MaterialSemantics.isBarrenHardpanMaterial(id)
                        || MaterialSemantics.isBarrenCrackMaterial(id)) nonHardpan++;
                if (id.equals("van.stone")) stoneOpen++;
                if (id.equals("us.astral_basalt")) astralOpen++;
            }
        }
        int plateCols = Math.max(1, plates);
        sb.append("  plate families: ");
        appendSorted(sb, famCounts, plateCols, 10);
        sb.append("\n  plate roles: ");
        appendSorted(sb, roleCounts, n, 8);
        sb.append("\n  plate blocks: ");
        appendSorted(sb, blockCounts, plateCols, 16);
        sb.append("\n  crack blocks: ");
        appendSorted(sb, crackBlockCounts, Math.max(1, cracks), 6);
        sb.append(String.format(Locale.ROOT,
                "%n  C1 plates vs cracks: plate=%.1f%% crack=%.1f%% meanCrackDepth=%.2f%n",
                100.0 * plates / n, 100.0 * cracks / n,
                cracks == 0 ? 0.0 : depthSum / (double) cracks));
        sb.append(String.format(Locale.ROOT,
                "  C2 open-surface non-sediment: nonHardpan=%.2f%% stone=%.2f%% astral_basalt=%.2f%%%n",
                100.0 * nonHardpan / plateCols, 100.0 * stoneOpen / plateCols,
                100.0 * astralOpen / plateCols));
        sb.append(String.format(Locale.ROOT, "  C3 plateCells%s%n", cellStats(plateSeed)));
        sb.append(String.format(Locale.ROOT, "  C4 reliefStats%s%n", reliefStats(heights)));
        // Rare very deep oases in a 1600x1600 window (step 16).
        long fs = geo.featureSeed();
        int on = 0;
        int cols = 0;
        int maxDepth = 0;
        int minWaterGap = Integer.MAX_VALUE;
        int boulders = 0;
        int scree = 0;
        for (int z = 0; z < 1600; z += 16) {
            for (int x = 0; x < 1600; x += 16) {
                cols++;
                var o = com.modscreating.unlimitedspace.core.worldgen.features.BarrenLandforms
                        .oasisAt(fs, x, z);
                if (o.present()) {
                    on++;
                    maxDepth = Math.max(maxDepth, o.depth());
                    int gap = o.depth() - com.modscreating.unlimitedspace.core.worldgen.features
                            .BarrenLandforms.waterDepth(o.depth());
                    minWaterGap = Math.min(minWaterGap, gap);
                }
                if (com.modscreating.unlimitedspace.core.worldgen.features.BarrenLandforms
                        .boulderHeightAt(fs, x, z) > 0) boulders++;
                if (com.modscreating.unlimitedspace.core.worldgen.features.BarrenLandforms
                        .screeAt(fs, x, z)) scree++;
            }
        }
        sb.append(String.format(Locale.ROOT,
                "  B4 oases(1600x1600, step16): share=%.3f%% maxDepth=%d minWaterBelowRim=%s%n",
                100.0 * on / cols, maxDepth,
                minWaterGap == Integer.MAX_VALUE ? "-" : String.valueOf(minWaterGap)));
        sb.append(String.format(Locale.ROOT,
                "  C5 scatter(1600x1600, step16): boulders=%.2f%% scree=%.2f%%%n",
                100.0 * boulders / cols, 100.0 * scree / cols));
        sb.append("\n");
    }

    /** Plate cell statistics on a 512x512 block window at step 1: cell area and across size. */
    private static String cellStats(long plateSeed) {
        final int size = 512;
        int[] cell = new int[size * size];
        for (int z = 0; z < size; z++) {
            for (int x = 0; x < size; x++) {
                long packed = BarrenPlateField.sample(plateSeed, x, z);
                int h = BarrenPlateField.cellHash(packed);
                cell[z * size + x] = h == 0 ? 1 : h;
            }
        }
        boolean[] seen = new boolean[size * size];
        int[] areas = new int[size * size];
        int count = 0;
        int[] stack = new int[size * size];
        for (int start = 0; start < size * size; start++) {
            int id = cell[start];
            if (seen[start]) continue;
            int sp = 0;
            stack[sp++] = start;
            seen[start] = true;
            int area = 0;
            while (sp > 0) {
                int cur = stack[--sp];
                area++;
                int cx = cur % size;
                int cz = cur / size;
                if (cx > 0 && !seen[cur - 1] && cell[cur - 1] == id) {
                    seen[cur - 1] = true;
                    stack[sp++] = cur - 1;
                }
                if (cx < size - 1 && !seen[cur + 1] && cell[cur + 1] == id) {
                    seen[cur + 1] = true;
                    stack[sp++] = cur + 1;
                }
                if (cz > 0 && !seen[cur - size] && cell[cur - size] == id) {
                    seen[cur - size] = true;
                    stack[sp++] = cur - size;
                }
                if (cz < size - 1 && !seen[cur + size] && cell[cur + size] == id) {
                    seen[cur + size] = true;
                    stack[sp++] = cur + size;
                }
            }
            areas[count++] = area;
        }
        int[] sorted = java.util.Arrays.copyOf(areas, count);
        java.util.Arrays.sort(sorted);
        double mean = 0;
        for (int a : sorted) mean += a;
        mean /= Math.max(1, sorted.length);
        double acrossMean = 0;
        for (int a : sorted) acrossMean += Math.sqrt(a);
        acrossMean /= Math.max(1, sorted.length);
        return String.format(Locale.ROOT,
                "(512x512 step1): cells=%d meanAcross=%.1fblk p10=%.1fblk p50=%.1fblk p90=%.1fblk meanArea=%.0fblk2",
                count, acrossMean,
                Math.sqrt(percentile(sorted, 10)), Math.sqrt(percentile(sorted, 50)),
                Math.sqrt(percentile(sorted, 90)), mean);
    }

    private static String reliefStats(int[] heights) {
        int[] sorted = heights.clone();
        java.util.Arrays.sort(sorted);
        int n = heights.length;
        double mean = 0;
        for (int h : heights) mean += h;
        mean /= n;
        double var = 0;
        for (int h : heights) var += (h - mean) * (h - mean);
        return String.format(Locale.ROOT,
                ": H_P90P10=%d H_DELTA_MAX=%d range=%d..%d std=%.1f",
                sorted[n * 9 / 10] - sorted[n / 10], sorted[n - 1] - sorted[0],
                sorted[0], sorted[n - 1], Math.sqrt(var / n));
    }

    private static double percentile(int[] sorted, int p) {
        if (sorted.length == 0) return 0;
        int idx = (int) Math.round(p / 100.0 * (sorted.length - 1));
        return sorted[Math.max(0, Math.min(sorted.length - 1, idx))];
    }

    private static void appendSorted(StringBuilder sb, Map<String, Integer> counts, int n, int max) {
        java.util.List<Map.Entry<String, Integer>> list = new java.util.ArrayList<>(
                counts.entrySet());
        list.sort((a, b) -> b.getValue() - a.getValue());
        int shown = 0;
        for (Map.Entry<String, Integer> e : list) {
            if (shown++ >= max) break;
            sb.append(e.getKey()).append(' ').append(String.format(Locale.ROOT, "%.1f%% ",
                    100.0 * e.getValue() / n));
        }
    }

    /** Resolve a catalogue spec by id through the production catalogue. */
    private static final class MaterialSpecLookup {
        static com.modscreating.unlimitedspace.core.worldgen.materials.MaterialSpec spec(String id) {
            for (var s : com.modscreating.unlimitedspace.core.worldgen.materials.MaterialCatalog
                    .all()) {
                if (s.id().equals(id)) return s;
            }
            return null;
        }
    }
}
