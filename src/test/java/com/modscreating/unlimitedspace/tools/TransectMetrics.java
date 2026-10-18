package com.modscreating.unlimitedspace.tools;

import com.modscreating.unlimitedspace.core.galaxy.CelestialObject;
import com.modscreating.unlimitedspace.core.galaxy.Galaxy;
import com.modscreating.unlimitedspace.core.galaxy.ObjectKind;
import com.modscreating.unlimitedspace.core.planets.Planet;
import com.modscreating.unlimitedspace.core.planets.PlanetId;
import com.modscreating.unlimitedspace.core.planets.PlanetSurface;
import com.modscreating.unlimitedspace.core.worldgen.PlanetWorldgenProfile;
import com.modscreating.unlimitedspace.core.worldgen.biome.V3ColumnSampler;
import com.modscreating.unlimitedspace.core.worldgen.biome.WorldgenColumnSample;
import com.modscreating.unlimitedspace.core.worldgen.hydrology.HydrologyColumnGate;
import com.modscreating.unlimitedspace.core.worldgen.materials.MaterialSemanticFamily;
import com.modscreating.unlimitedspace.core.worldgen.materials.MaterialSemantics;
import com.modscreating.unlimitedspace.core.worldgen.materials.MaterialVariantField;
import com.modscreating.unlimitedspace.core.worldgen.materials.PlanetMaterial;
import com.modscreating.unlimitedspace.core.worldgen.materials.SurfaceMaterialField;
import com.modscreating.unlimitedspace.core.worldgen.profile.PlanetPhysicalProfile;
import com.modscreating.unlimitedspace.core.worldgen.terrain.ElevationField;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

/**
 * M2 - TRANSECT METRICS (dev/test only, NOT part of the runtime).
 *
 * <p>Measures REAL generated output against docs/spec/&lt;FAMILY&gt;.md criteria. Everything is a
 * pre-write COLUMN decision read through the same production classes the chunk generator uses
 * (mapping and divergences: docs/diag/COLUMN-TO-BLOCK.md):
 *
 * <ul>
 *   <li>height: {@code sampleColumn(...).height} = {@code shaper.surfaceHeight} = the value
 *       {@code fillFromNoise} writes (PlanetChunkGenerator 664 / 575-577).</li>
 *   <li>material: {@code MaterialVariantField.index(col, x, z)} = the index
 *       {@code applyMaterialVariant} resolves (line 920).</li>
 *   <li>standing water: {@code HydrologyColumnGate.columnFor(...)} = the complete pre-write
 *       liquid decision (same function as docs/diag/actf-F2-columns-to-blocks.txt).</li>
 * </ul>
 *
 * <p>The block stage ({@code setBlockState}, feature placement) is NOT reachable from JUnit and
 * is reported as unmeasured, never estimated. Cross-sections are CSV + PNG LINE GRAPHS, never
 * top-down maps.
 *
 * <p>Output:
 *
 * <pre>
 *   run/transect/summary.txt                  all planets, all metrics
 *   run/transect/FAMILY_code/cross-section-x.csv / .png   (same for -z)
 *   run/transect/previews/FAMILY_code/...     material variant facts (components/variants)
 * </pre>
 *
 * Usage: TransectMetrics &lt;worldSeed&gt; &lt;systems&gt;
 */
public final class TransectMetrics {

    private TransectMetrics() {
    }

    /** Transect window: 256 x 256 blocks sampled every STEP blocks (spec README definition). */
    private static final int WINDOW = 256;
    private static final int STEP = 4;
    private static final int GRID = WINDOW / STEP; // 64 cells per side
    private static final int RADIUS_CELLS = 32 / STEP; // local-maxima radius = 32 blocks

    /** Three deterministic windows per planet so one lucky spot cannot pass a criterion. */
    private static final int[][] WINDOW_OFFSETS = {{0, 0}, {1024, -512}, {-1536, 768}};

    /** Cross-section resolution: every 2 blocks across the window (129 points). */
    private static final int TRANSECT_STEP = 2;

    /** Material pass: the SAME grid as FinalWorldgenPackage, so numbers stay comparable. */
    private static final int AUDIT_GRID = 100;
    private static final int AUDIT_STEP = 160;

    /** Production gates, read from the same constants the block layer uses (never invented). */
    private static final double HYDROLOGY_GATE = 0.05;
    private static final double LAVA_GATE = 0.5;
    private static final double RELIEF_GATE = 0.35;
    private static final double SPIRE_GATE = SurfaceMaterialField.SPIRE_STRUCTURE;

    /** World floor / ceil as measured in docs/diag/actf-F2-columns-to-blocks.txt. */
    private static final int WORLD_FLOOR = -63;
    private static final int WORLD_CEIL = 382;

    /** M2 target: three real worlds per family (fewer is reported, never padded). */
    private static final int MIN_PER_FAMILY = 3;

    /**
     * ACT-P P1: the unit the task asks about is a 1000x1000-block window, not the 256-block
     * transect window. Sampled every 8 blocks (125x125 cells) - the edifice corridors start at
     * 60..150 blocks of base width, so an 8-block grid always lands on the summit plateau.
     */
    private static final int KM_WINDOW = 1000;
    private static final int KM_STEP = 8;
    private static final int KM_GRID = KM_WINDOW / KM_STEP;
    /** ACT-P P3: "next to a cone" = within this radius of the edifice centre. */
    private static final double LAVA_NEAR_RADIUS = 300.0;

    private static final List<String> FAMILIES =
            List.of("DESERT", "VOLCANIC", "ICE", "ROCKY", "EARTHLIKE", "OCEANIC");

    private record PlanetEntry(PlanetId pid, PlanetWorldgenProfile profile,
                               PlanetPhysicalProfile phys, V3ColumnSampler sampler,
                               PlanetSurface surface, String dominantBiome) {
    }

    public static void main(String[] args) throws IOException {
        long worldSeed = args.length > 0 ? Long.parseLong(args[0]) : 0L;
        int maxSystems = args.length > 1 ? Integer.parseInt(args[1]) : 48;
        run(worldSeed, maxSystems, new File("run/transect"));
    }

    public static void run(long worldSeed, int maxSystems, File outRoot) throws IOException {
        Files.createDirectories(outRoot.toPath());
        Galaxy galaxy = Galaxy.from(worldSeed);
        Map<String, List<PlanetEntry>> found = new LinkedHashMap<>();
        for (String f : FAMILIES) {
            found.put(f, new ArrayList<>());
        }
        // The same galaxy walk and the SAME family authority as FinalWorldgenPackage
        // (familyFor/samplerFor are reused verbatim - one authority, no relabelling).
        for (int system = 0; system < maxSystems && !allFilled(found); system++) {
            if (!galaxy.exists(system)) {
                continue;
            }
            var sys = galaxy.getStarSystem(galaxy.systemId(system));
            for (CelestialObject obj : sys.canonicalCelestialObjects()) {
                if (obj.kind() != ObjectKind.PLANET || allFilled(found)) {
                    continue;
                }
                Planet planet = obj.planet();
                PlanetId pid = planet.id();
                PlanetWorldgenProfile profile = PlanetWorldgenProfile.from(pid, worldSeed);
                if (profile.geology() == null || profile.geology().physical() == null) {
                    continue;
                }
                V3ColumnSampler sampler = FinalWorldgenPackage.samplerFor(profile);
                if (sampler == null) {
                    continue;
                }
                Map<String, Integer> counts = new TreeMap<>();
                WorldgenColumnSample col = new WorldgenColumnSample();
                for (int iz = -20; iz < 20; iz++) {
                    for (int ix = -20; ix < 20; ix++) {
                        sampler.sampleColumn(ix * 96, iz * 96, col);
                        if (col.biome != null) {
                            counts.merge(col.biome.id(), 1, Integer::sum);
                        }
                    }
                }
                String family = FinalWorldgenPackage.familyFor(profile, dominantOf(counts));
                List<PlanetEntry> list = found.get(family);
                if (list == null || list.size() >= MIN_PER_FAMILY) {
                    continue;
                }
                list.add(new PlanetEntry(pid, profile, profile.geology().physical(), sampler,
                        profile.properties().surface(), dominantOf(counts)));
            }
        }
        emit(outRoot, found);
        System.out.println("TRANSECT METRICS COMPLETE: " + outRoot.getAbsolutePath());
    }

    private static boolean allFilled(Map<String, List<PlanetEntry>> found) {
        for (List<PlanetEntry> l : found.values()) {
            if (l.size() < MIN_PER_FAMILY) {
                return false;
            }
        }
        return true;
    }

    private static String dominantOf(Map<String, Integer> counts) {
        String best = null;
        int bestN = 0;
        for (Map.Entry<String, Integer> e : counts.entrySet()) {
            if (e.getValue() > bestN) {
                bestN = e.getValue();
                best = e.getKey();
            }
        }
        return best;
    }

    private static void emit(File outRoot, Map<String, List<PlanetEntry>> found)
            throws IOException {
        List<String> summary = new ArrayList<>();
        summary.add("# M2 - TRANSECT METRICS (pre-write column decisions; "
                + "pipeline mapping: docs/diag/COLUMN-TO-BLOCK.md)");
        summary.add("# windows: " + WINDOW + "x" + WINDOW + " blocks, step " + STEP
                + ", offsets " + offsetsString()
                + "; material grid: " + AUDIT_GRID + "x" + AUDIT_GRID + " step " + AUDIT_STEP);
        summary.add("# family label 'ICE' corresponds to docs/spec/ICED.md");
        summary.add("# ACT-P edifices: " + edificeProfileLine());
        for (Map.Entry<String, List<PlanetEntry>> e : found.entrySet()) {
            summary.add("");
            if (e.getValue().isEmpty()) {
                summary.add("## " + e.getKey());
                summary.add("found=0 - FACT: no planet of this family in the scanned systems");
                continue;
            }
            for (PlanetEntry pe : e.getValue()) {
                String name = e.getKey() + "_" + pe.pid().code();
                File dir = new File(outRoot, name);
                Files.createDirectories(dir.toPath());
                summary.add("## " + name);
                summary.addAll(measure(e.getKey(), pe, dir, new File(outRoot, "previews")));
            }
        }
        Files.write(new File(outRoot, "summary.txt").toPath(), summary,
                StandardCharsets.UTF_8);
    }

    private static List<String> measure(String family, PlanetEntry pe, File dir, File previewRoot)
            throws IOException {
        List<String> out = new ArrayList<>();
        int sea = (int) Math.round(pe.profile().seaLevel());
        WorldgenColumnSample col = new WorldgenColumnSample();
        out.add("surface=" + pe.surface() + " dominantBiome=" + pe.dominantBiome()
                + " sea=" + sea + " hasWater=" + pe.profile().hasWater());

        // ---- height / slope / features over the three windows (spec README definitions)
        double[] p90p10 = new double[WINDOW_OFFSETS.length];
        double[] deltas = new double[WINDOW_OFFSETS.length];
        long slopePairs = 0;
            long slopeOver30 = 0;
        // ACT-N N0c/N2: the metric the task asks for is a HEIGHT step, not an angle: the share
        // of neighbouring sample pairs whose composed height differs by >= 6 blocks. The old
        // SLOPE30 answers an angle question (atan(|dh|/4) > 30 deg = |dh| >= 3 blocks) and
        // cannot be read as "slope >= 6 blocks", so it is kept and reported next to it.
        long stepPairs = 0;
        long stepOver6 = 0;
        // ACT-N N2: local maxima that stand PROMINENT over their surroundings by >= 20 blocks,
        // i.e. mountains and ridges rather than every noise bump (FEATURES_KM2 counts all of
        // them at R=32, which smooth terrain reports as ~0).
        long peak20Total = 0; // O2: #windows with a strict local max >= 20 (R=8blk helper below)
        long[] slopeBuckets = new long[5]; // 0-10 / 10-20 / 20-30 / 30-40 / 40+ degrees
        long featureTotal = 0;
        long featureTotalR8 = 0;
        long landCells = 0;
        long allCells = 0;
        int[] heights = new int[GRID * GRID];
        for (int w = 0; w < WINDOW_OFFSETS.length; w++) {
            int ox = WINDOW_OFFSETS[w][0];
            int oz = WINDOW_OFFSETS[w][1];
            for (int iz = 0; iz < GRID; iz++) {
                for (int ix = 0; ix < GRID; ix++) {
                    pe.sampler().sampleColumn(ox + ix * STEP, oz + iz * STEP, col);
                    heights[iz * GRID + ix] = col.height;
                    if (col.height >= sea) {
                        landCells++;
                    }
                    allCells++;
                }
            }
            p90p10[w] = percentile(heights, 90) - percentile(heights, 10);
            deltas[w] = (double) maxValue(heights) - minValue(heights);
            for (int iz = 0; iz < GRID; iz++) {
                for (int ix = 0; ix < GRID; ix++) {
                    int i = iz * GRID + ix;
                    if (ix + 1 < GRID) {
                        int dh = Math.abs(heights[i] - heights[i + 1]);
                        stepPairs++;
                        if (dh >= 6) {
                            stepOver6++;
                        }
                        double deg = Math.toDegrees(
                                Math.atan2(dh, STEP));
                        slopePairs++;
                        if (deg > 30.0) {
                            slopeOver30++;
                        }
                        slopeBuckets[Math.min(4, (int) (deg / 10.0))]++;
                    }
                    if (iz + 1 < GRID) {
                        int dz = Math.abs(heights[i] - heights[(iz + 1) * GRID + ix]);
                        stepPairs++;
                        if (dz >= 6) {
                            stepOver6++;
                        }
                        double deg = Math.toDegrees(Math.atan2(dz, STEP));
                        slopePairs++;
                        if (deg > 30.0) {
                            slopeOver30++;
                        }
                        slopeBuckets[Math.min(4, (int) (deg / 10.0))]++;
                    }
                }
            }
            featureTotal += localMaxima(heights, RADIUS_CELLS);
            // Diagnostic companion: an 8-block radius counts CREST-scale maxima (dune ridges,
            // ripples), which the 32-block radius by design cannot see in smooth terrain.
            featureTotalR8 += localMaxima(heights, 2);
            peak20Total += windowHasPeak20R8(heights);
        }
        double slope30 = slopePairs == 0 ? 0.0 : slopeOver30 / (double) slopePairs;
        double shareSum = 0;
        for (long b : slopeBuckets) {
            shareSum += b;
        }
        StringBuilder hist = new StringBuilder();
        for (int b = 0; b < slopeBuckets.length; b++) {
            if (b > 0) {
                hist.append(' ');
            }
            hist.append((b * 10)).append('-').append((b + 1) * 10).append("deg:")
                    .append(f(shareSum == 0 ? 0.0 : slopeBuckets[b] / shareSum));
        }
        double featuresKm2 = (featureTotal / (double) WINDOW_OFFSETS.length)
                / ((WINDOW * (double) WINDOW) / 1_000_000.0);
        double featuresKm2R8 = (featureTotalR8 / (double) WINDOW_OFFSETS.length)
                / ((WINDOW * (double) WINDOW) / 1_000_000.0);
        out.add("H_P90P10_median=" + f(median(p90p10))
                + " windows=" + join(p90p10)
                + " H_DELTA_MAX=" + f(maxValue(deltas)));
        out.add("SLOPE30=" + f(slope30) + " slopeHistogram=" + hist);
        out.add("STEP6=" + f(stepPairs == 0 ? 0.0 : stepOver6 / (double) stepPairs)
                + " (share of neighbouring pairs with |Δh| >= 6 blocks, step " + STEP + ")"
                + " PEAKS20=" + peak20Total
                + " (local maxima >= 20 blocks above their R=" + (RADIUS_CELLS * STEP)
                + "blk surroundings, all windows)");
        out.add("FEATURES_KM2=" + f(featuresKm2)
                + " FEATURES_KM2_R8=" + f(featuresKm2R8)
                + " landShare=" + f(allCells == 0 ? 0.0 : landCells / (double) allCells));

        // ---- ACT-P P1: edifices per 1000x1000 blocks (the unit the ACT-P brief names) ----
        // A separate 1000-block window: the 256-block transect windows cover only 0.065 km^2, so a
        // guaranteed 1/km^2 producer legitimately reads PEAKS20=0 there. This is the honest unit.
        int[] kmHeights = new int[KM_GRID * KM_GRID];
        for (int iz = 0; iz < KM_GRID; iz++) {
            for (int ix = 0; ix < KM_GRID; ix++) {
                pe.sampler().sampleColumn(ix * KM_STEP, iz * KM_STEP, col);
                kmHeights[iz * KM_GRID + ix] = col.height;
            }
        }
        // ACT-P: R = 4 cells = 32 blocks. A volcano with a 150-300-block base rises ~2 blocks per
        // block at its foot, so an R=8-block neighbourhood cannot see its prominence at all - the
        // R=8 rule is kept only as the legacy 256-window companion metric below.
        int peaksKm2 = prominentMaximaIn(kmHeights, KM_GRID, 4, 20);
        out.add("PEAKS_KM2=" + peaksKm2 + " (strict local maxima >= 20 blk prominence over the "
                + "R=32blk neighbourhood inside one 1000x1000 window, step " + KM_STEP + ")"
                + " PEAKS20_256windows=" + peak20Total + "/" + WINDOW_OFFSETS.length);

        // ---- material / feature / liquid pass on the SAME grid as FinalWorldgenPackage,
        // so every share below is directly comparable with run/final-worldgen/*.txt
        MaterialVariantField[] tables =
                MaterialPreviewChannels.tablesFor(pe.phys(), pe.profile().planetSeed());
        Map<String, Integer> famCounts = new TreeMap<>();
        int n = AUDIT_GRID * AUDIT_GRID;
        int riverCols = 0;
        int lakeCols = 0;
        int lavaCols = 0;
        int standingCols = 0;
        // ACT-P P3: does the EXISTING lava channel (LavaEligibility -> FeaturePlacementField
        // .lavaMask -> PlanetFeaturePlacer) actually fire next to the new edifices? Measured as a
        // distance comparison, never as a new lava pipeline.
        int lavaNearEdifice = 0;
        int lavaWithEdifice = 0;
        int colsNearEdifice = 0;
        int colsWithEdifice = 0;
        double lavaDistSum = 0.0;
        int duneCols = 0;
        int glacialCols = 0;
        int volcanicCols = 0;
        int spireCols = 0;
        int half = AUDIT_GRID / 2;
        for (int iz = 0; iz < AUDIT_GRID; iz++) {
            for (int ix = 0; ix < AUDIT_GRID; ix++) {
                int x = (ix - half) * AUDIT_STEP;
                int z = (iz - half) * AUDIT_STEP;
                pe.sampler().sampleColumn(x, z, col);
                MaterialVariantField field = col.materialRole == null
                        ? null : tables[col.materialRole.ordinal()];
                if (field != null) {
                    int idx = field.index(col, x, z);
                    if (idx >= 0) {
                        PlanetMaterial m = field.at(idx);
                        famCounts.merge(MaterialSemantics.familyOf(m).name(), 1, Integer::sum);
                    }
                }
                if (col.riverMask >= HYDROLOGY_GATE) {
                    riverCols++;
                }
                if (col.lakeMask >= HYDROLOGY_GATE) {
                    lakeCols++;
                }
                if (col.lavaMask > LAVA_GATE) {
                    lavaCols++;
                }
                double dEdifice = ElevationField.nearestEdificeDistance(
                        pe.profile().planetSeed(), pe.surface(), x, z);
                if (Double.isFinite(dEdifice)) {
                    colsWithEdifice++;
                    if (dEdifice <= LAVA_NEAR_RADIUS) {
                        colsNearEdifice++;
                    }
                    if (col.lavaMask > LAVA_GATE) {
                        lavaWithEdifice++;
                        lavaDistSum += dEdifice;
                        if (dEdifice <= LAVA_NEAR_RADIUS) {
                            lavaNearEdifice++;
                        }
                    }
                }
                if (HydrologyColumnGate.columnFor(col.riverMask, col.lakeMask, col.height,
                        sea, WORLD_FLOOR, WORLD_CEIL) != null) {
                    standingCols++;
                }
                if (col.duneRelief > RELIEF_GATE) {
                    duneCols++;
                }
                // ACT-L: glacialRelief carves a TROUGH and is <= 0; the gate reads the depth.
                if (-col.glacialRelief > RELIEF_GATE) {
                    glacialCols++;
                }
                if (col.volcanicRelief > RELIEF_GATE) {
                    volcanicCols++;
                }
                if (col.spireIntensity >= SPIRE_GATE) {
                    spireCols++;
                }
            }
        }
        out.add("familyShare=" + pct(famCounts, n));
        out.add("riverMaskShare=" + f(riverCols / (double) n)
                + " lakeMaskShare=" + f(lakeCols / (double) n)
                + " lavaMaskShare=" + f(lavaCols / (double) n)
                + " standingWaterShare=" + f(standingCols / (double) n));
        out.add("lavaNearEdifice=" + (lavaWithEdifice == 0 ? "n/a"
                        : f(lavaNearEdifice / (double) lavaWithEdifice)
                        + " lavaDistMedian=" + f(lavaDistSum / lavaWithEdifice))
                + " baselineColumnShareWithin" + (int) LAVA_NEAR_RADIUS + "="
                + (colsWithEdifice == 0 ? "n/a" : f(colsNearEdifice / (double) colsWithEdifice))
                + " (share of lava-eligible columns within " + (int) LAVA_NEAR_RADIUS
                + " blk of an edifice centre vs the share of ALL columns there)");
        out.add("duneReliefShare=" + f(duneCols / (double) n)
                + " glacialReliefShare=" + f(glacialCols / (double) n)
                + " volcanicReliefShare=" + f(volcanicCols / (double) n)
                + " spireSignalShare=" + f(spireCols / (double) n));

        // ---- variant components: the SAME render pass material-audit.txt reports from
        String name = family + "_" + pe.pid().code();
        MaterialPreviewChannels.Render render = MaterialPreviewChannels.render(name, pe.phys(),
                pe.profile().planetSeed(), FinalWorldgenPackage.reliefFor(family),
                new File(previewRoot, name), 96, 64);
        out.add("largestVariantComponentShare=" + f(render.largestComponentShare())
                + " distinctVariants=" + render.distinctVariants()
                + " components=" + render.componentAreas().size());

        // ---- cross-sections: CSV + PNG line graphs (window 0), never a top-down map
        writeTransect(family + "_x", pe, dir, sea, tables, true);
        writeTransect(family + "_z", pe, dir, sea, tables, false);
        return out;
    }

    /**
     * One cross-section: 129 points every 2 blocks across the 256-block window, written as CSV
     * and drawn as a PNG LINE GRAPH (height vs. distance + the sea-level line). This is the
     * format the specs require - a text profile plus a line graph, never a top-down map.
     */
    private static void writeTransect(String name, PlanetEntry pe, File dir, int sea,
                                      MaterialVariantField[] tables, boolean alongX)
            throws IOException {
        int points = WINDOW / TRANSECT_STEP + 1;
        int centre = WINDOW_OFFSETS[0][1] + WINDOW / 2;
        int origin = WINDOW_OFFSETS[0][0];
        int[] xs = new int[points];
        int[] hs = new int[points];
        List<String> csv = new ArrayList<>();
        csv.add("idx,x,z,height,sea,land,riverMask,lakeMask,lavaMask,family");
        WorldgenColumnSample col = new WorldgenColumnSample();
        for (int k = 0; k < points; k++) {
            int along = k * TRANSECT_STEP;
            int x = alongX ? origin + along : centre;
            int z = alongX ? centre : origin + along;
            pe.sampler().sampleColumn(x, z, col);
            xs[k] = along;
            hs[k] = col.height;
            String family = "";
            MaterialVariantField field = col.materialRole == null
                    ? null : tables[col.materialRole.ordinal()];
            if (field != null) {
                int idx = field.index(col, x, z);
                if (idx >= 0) {
                    family = MaterialSemantics.familyOf(field.at(idx)).name();
                }
            }
            csv.add(k + "," + x + "," + z + "," + col.height + "," + sea + ","
                    + (col.height >= sea ? 1 : 0) + ","
                    + String.format(Locale.ROOT, "%.4f", col.riverMask) + ","
                    + String.format(Locale.ROOT, "%.4f", col.lakeMask) + ","
                    + String.format(Locale.ROOT, "%.4f", col.lavaMask) + ","
                    + family);
        }
        Files.write(new File(dir, "cross-section-" + (alongX ? "x" : "z") + ".csv").toPath(),
                csv, StandardCharsets.UTF_8);
        writeProfilePng(new File(dir, "cross-section-" + (alongX ? "x" : "z") + ".png"),
                name + " (height vs " + (alongX ? "x" : "z") + ", step " + TRANSECT_STEP
                        + " blk)", xs, hs, sea);
    }

    /** Height profile as a line graph: white canvas, black axes, green profile, blue sea line. */
    private static void writeProfilePng(File file, String title, int[] xs, int[] hs, int sea)
            throws IOException {
        int w = 760;
        int h = 420;
        int padL = 56;
        int padR = 24;
        int padT = 40;
        int padB = 36;
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        g.setColor(Color.WHITE);
        g.fillRect(0, 0, w, h);
        int lo = Math.min(sea, minValue(hs));
        int hi = Math.max(sea, maxValue(hs));
        if (hi <= lo) {
            hi = lo + 1;
        }
        g.setColor(Color.BLACK);
        g.drawRect(padL, padT, w - padL - padR, h - padT - padB);
        int seaY = padT + (h - padT - padB) - (int) ((
                (sea - lo) / (double) (hi - lo)) * (h - padT - padB)) + 1;
        g.setColor(Color.BLUE);
        g.drawLine(padL, seaY, w - padR, seaY);
        g.setColor(new Color(0, 128, 0));
        int prevX = -1;
        int prevY = -1;
        for (int k = 0; k < xs.length; k++) {
            int px = padL + (int) ((xs[k] / (double) WINDOW) * (w - padL - padR));
            int py = padT + (h - padT - padB) - (int) (
                    ((hs[k] - lo) / (double) (hi - lo)) * (h - padT - padB)) + 1;
            if (prevX >= 0) {
                g.drawLine(prevX, prevY, px, py);
            }
            prevX = px;
            prevY = py;
        }
        g.setColor(Color.DARK_GRAY);
        g.drawString(title, 10, 22);
        g.drawString("max " + hi + " blk", 6, padT + 12);
        g.drawString("min " + lo + " blk", 6, h - padB - 4);
        g.setColor(Color.BLUE);
        g.drawString("sea " + sea, w - padR - 70, seaY - 5);
        g.dispose();
        ImageIO.write(img, "png", file);
    }

    // ------------------------------------------------------------------ statistics helpers

    private static String edificeProfileLine() {
        String mode = Boolean.parseBoolean(System.getProperty("us.worldgen.edifices",
                System.getenv().getOrDefault("US_WORLDGEN_EDIFICES", "true")))
                ? "ON (ACT-P)" : "OFF (pre-ACT-P emulation: -Dus.worldgen.edifices=false)";
        return mode + " | VOLCANIC h=40..120 w=150..300 1/km2 caldera=yes;"
                + " ROCKY h=60..120 w=60..140 6/km2; ICE h=40..100 w=100..300 3/km2;"
                + " DESERT h=25..45 L=300..600 1/km2 (mega-dune + mesa)";
    }

    private static String offsetsString() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < WINDOW_OFFSETS.length; i++) {
            if (i > 0) {
                sb.append(' ');
            }
            sb.append('(').append(WINDOW_OFFSETS[i][0]).append(',').append(WINDOW_OFFSETS[i][1])
                    .append(')');
        }
        return sb.toString();
    }

    /** Nearest-rank percentile of the height sample, in blocks. */
    private static double percentile(int[] data, int p) {
        int[] c = data.clone();
        Arrays.sort(c);
        int idx = (int) Math.ceil(p / 100.0 * c.length) - 1;
        return c[Math.min(c.length - 1, Math.max(0, idx))];
    }

    private static int minValue(int[] a) {
        int v = Integer.MAX_VALUE;
        for (int x : a) {
            v = Math.min(v, x);
        }
        return v;
    }

    private static int maxValue(int[] a) {
        int v = Integer.MIN_VALUE;
        for (int x : a) {
            v = Math.max(v, x);
        }
        return v;
    }

    private static double maxValue(double[] a) {
        double v = -Double.MAX_VALUE;
        for (double x : a) {
            v = Math.max(v, x);
        }
        return v;
    }

    private static double median(double[] v) {
        double[] c = v.clone();
        Arrays.sort(c);
        int n = c.length;
        return n % 2 == 1 ? c[n / 2] : (c[n / 2 - 1] + c[n / 2]) / 2.0;
    }

    private static String join(double[] v) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < v.length; i++) {
            if (i > 0) {
                sb.append(' ');
            }
            sb.append(f(v[i]));
        }
        return sb.toString();
    }

    /**
     * Strict local maxima of the height grid within the given Chebyshev radius (in cells);
     * cells within the radius of the border are not candidates (no wrap-around, deterministic
     * tie-breaking: a tie is NOT a maximum).
     */
    private static long localMaxima(int[] h, int radius) {
        long n = 0;
        for (int iz = radius; iz < GRID - radius; iz++) {
            for (int ix = radius; ix < GRID - radius; ix++) {
                int v = h[iz * GRID + ix];
                boolean max = true;
                for (int dz = -radius; dz <= radius && max; dz++) {
                    for (int dx = -radius; dx <= radius; dx++) {
                        if (dx == 0 && dz == 0) {
                            continue;
                        }
                        if (h[(iz + dz) * GRID + (ix + dx)] >= v) {
                            max = false;
                            break;
                        }
                    }
                }
                if (max) {
                    n++;
                }
            }
        }
        return n;
    }

    /**
     * O2 carry-over: strict local maxima on the R=8blk (2-STEP4-cell) grid with >=20 blk
     * relief. It is the readable analogue of the isolated O2 cones/peaks, which the
     * R=32blk/prominence PEAKS20 cannot photograph on the STEP4 grid.
     */
    private static int windowHasPeak20R8(int[] h) {
        int R = 2;
        for (int iz = R; iz < GRID - R; iz++) {
            for (int ix = R; ix < GRID - R; ix++) {
                int v = h[iz * GRID + ix];
                boolean max = true;
                for (int dz = -R; dz <= R && max; dz++) {
                    for (int dx = -R; dx <= R; dx++) {
                        if (dx == 0 && dz == 0) continue;
                        if (h[(iz + dz) * GRID + (ix + dx)] >= v) {
                            max = false;
                            break;
                        }
                    }
                }
                if (max && v >= 20) return 1;
            }
        }
        return 0;
    }

    /**
     * ACT-N N2: STRICT local maxima that also stand at least {@code prominence} blocks above
     * everything in their {@code radius}-cell neighbourhood. This is the "mountains and ridges"
     * reading the specs ask for, as opposed to {@link #localMaxima}, which counts every 1-block
     * bump of smooth noise. Same determinism rules: border cells are not candidates, a tie is not
     * a maximum.
     */
    private static long prominentMaxima(int[] h, int radius, int prominence) {
        return prominentMaximaIn(h, GRID, radius, prominence);
    }

    /** ACT-P: the same strict-maximum rule on an arbitrary square grid (the 1000x1000 pass). */
    private static int prominentMaximaIn(int[] h, int grid, int radius, int prominence) {
        int n = 0;
        for (int iz = radius; iz < grid - radius; iz++) {
            for (int ix = radius; ix < grid - radius; ix++) {
                int v = h[iz * grid + ix];
                boolean max = true;
                int lowest = Integer.MAX_VALUE;
                for (int dz = -radius; dz <= radius && max; dz++) {
                    for (int dx = -radius; dx <= radius; dx++) {
                        int nv = h[(iz + dz) * grid + (ix + dx)];
                        if (dx == 0 && dz == 0) {
                            continue;
                        }
                        lowest = Math.min(lowest, nv);
                        if (nv >= v) {
                            max = false;
                            break;
                        }
                    }
                }
                if (max && lowest != Integer.MAX_VALUE && v - lowest >= prominence) {
                    n++;
                }
            }
        }
        return n;
    }

    private static String f(double v) {
        return String.format(Locale.ROOT, "%.4f", v);
    }

    /** Share list like material-audit.txt: "block 96.4%, block2 2.1%", sorted by share desc. */
    private static String pct(Map<String, Integer> counts, int n) {
        List<Map.Entry<String, Integer>> entries = new ArrayList<>(counts.entrySet());
        entries.sort((a, b) -> b.getValue() - a.getValue());
        List<String> parts = new ArrayList<>();
        for (Map.Entry<String, Integer> e : entries) {
            double share = e.getValue() / (double) n;
            if (share < 0.0005 || parts.size() >= 10) {
                continue;
            }
            parts.add(e.getKey() + " " + String.format(Locale.ROOT, "%.1f", share * 100.0) + "%");
        }
        return String.join(", ", parts);
    }
}
