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
import com.modscreating.unlimitedspace.core.seed.Seeds;
import com.modscreating.unlimitedspace.core.worldgen.features.LavaChannelModel;
import com.modscreating.unlimitedspace.core.worldgen.features.LavaFieldSites;
import com.modscreating.unlimitedspace.core.worldgen.features.LavaPoolMorphology;
import com.modscreating.unlimitedspace.core.worldgen.features.MagmaStructures;
import com.modscreating.unlimitedspace.core.worldgen.features.VolcanicLandforms;
import com.modscreating.unlimitedspace.core.worldgen.materials.MaterialSemanticFamily;
import com.modscreating.unlimitedspace.core.worldgen.materials.MaterialSemantics;
import com.modscreating.unlimitedspace.core.worldgen.materials.MaterialVariantField;
import com.modscreating.unlimitedspace.core.worldgen.materials.PlanetMaterial;
import com.modscreating.unlimitedspace.core.worldgen.profile.PlanetPhysicalProfile;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

/**
 * R2 - VOLCANIC headless audit. Measures the V1..V8 acceptance criteria of
 * {@code docs/spec/VOLCANIC.md} on REAL worlds from the seed -&gt; profile path, using the same
 * production column sampler as {@link TransectMetrics}:
 * <ul>
 *   <li>V1 family share VOLCANIC_DARK + VOLCANIC_ASH (target 80..95%);</li>
 *   <li>V2 SAND + RED_DUST share (= 0%);</li>
 *   <li>V3 lavaMaskShare (0.05..0.25);</li>
 *   <li>V4 volcanicReliefShare (&gt;= 0.10);</li>
 *   <li>V5 cone height: prominence around the strongest edifice in a 1000x1000 window;</li>
 *   <li>V6 prominent peaks per km^2 (0.2..2);</li>
 *   <li>V7 SLOPE30 (5..20%);</li>
 *   <li>V8 sulfurstone share (&lt; 5%).</li>
 * </ul>
 * Writes {@code docs/diag/R2-VOLCANIC.txt}.
 */
public final class VolcanicAudit {

    private static final int GRID = 100;
    private static final int STEP = 160;
    private static final int WINDOW = 256;
    private static final int WIN_STEP = 4;
    private static final int WIN_GRID = WINDOW / WIN_STEP;
    private static final int KM_WINDOW = 1600;
    private static final int KM_STEP = 10;
    private static final int KM_GRID = KM_WINDOW / KM_STEP;
    /** Interior margin (blocks) excluded from the peak density count to avoid edge inflation. */
    private static final int KM_EDGE = 250;
    private static final double LAVA_GATE = 0.5;
    private static final double RELIEF_GATE = 0.35;
    private static final int[][] WINDOW_OFFSETS = {{0, 0}, {1024, -512}, {-1536, 768}};

    private VolcanicAudit() {}

    public static void run(long seed, int maxSystems, int maxWorlds, File out) throws IOException {
        StringBuilder sb = new StringBuilder();
        sb.append("R2 VOLCANIC AUDIT — seed ").append(seed).append(", systems 0..")
                .append(maxSystems - 1).append("\n\n");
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
                if (planet.properties().type() != PlanetType.VOLCANIC) continue;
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
                .append(", PlanetType.VOLCANIC found=").append(found)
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
                "  physical: temp=%.3f(%s) hum=%.3f water=%.3f volcanic=%.3f geo=%.3f"
                        + " fluid=%s hasWater=%s sea=%d cover=%.3f A=%.1f theme=%s%n",
                phys.temperature(), phys.temperatureBand(), phys.humidity(), phys.waterAbundance(),
                phys.volcanicActivity(), phys.geothermalActivity(),
                geo.fluidEcology() == null ? "?" : geo.fluidEcology().summary(),
                p.hasWater(), Math.round(p.seaLevel()), p.properties().waterCoverage(),
                geo.relief() == null ? 0.0
                        : geo.relief().macroAmplitudeBlocks(phys.erosion(), phys.surface()),
                geo.colorTheme() == null ? "?" : geo.colorTheme().label()));
        sb.append("  palette: primary=").append(paletteId(geo.palette().primarySurface()))
                .append(" secondary=").append(paletteId(geo.palette().secondarySurface()))
                .append(" mountain=").append(paletteId(geo.palette().mountain()))
                .append(" accent=").append(paletteId(geo.palette().accent()))
                .append(" deep=").append(paletteId(geo.palette().deepStone()))
                .append(" sediment=").append(paletteId(geo.palette().sediment())).append("\n");

        // ---- V1/V2/V3/V4/V8: column grid (same as TransectMetrics material pass) ----
        MaterialVariantField[] tables = MaterialPreviewChannels.tablesFor(phys, p.planetSeed());
        Map<String, Integer> famCounts = new TreeMap<>();
        int lavaCols = 0;
        int reliefCols = 0;
        int sulfur = 0;
        int n = GRID * GRID;
        int[] gridHeights = new int[n];
        int gi = 0;
        int half = GRID / 2;
        for (int iz = 0; iz < GRID; iz++) {
            for (int ix = 0; ix < GRID; ix++) {
                int x = (ix - half) * STEP;
                int z = (iz - half) * STEP;
                sampler.sampleColumn(x, z, col);
                gridHeights[gi++] = col.height;
                MaterialVariantField field = col.materialRole == null
                        ? null : tables[col.materialRole.ordinal()];
                if (field != null) {
                    int idx = field.index(col, x, z);
                    if (idx >= 0) {
                        PlanetMaterial m = field.at(idx);
                        famCounts.merge(MaterialSemantics.familyOf(m).name(), 1, Integer::sum);
                        if (m.id().equals("us.sulfurstone")) sulfur++;
                    }
                }
                if (col.lavaMask > LAVA_GATE) lavaCols++;
                if (col.volcanicRelief > RELIEF_GATE) reliefCols++;
            }
        }
        // R2 magma sea level = 15th percentile of the terrain (same function the generator uses).
        int seaLevel = com.modscreating.unlimitedspace.core.worldgen.PlanetWaterProfile
                .magmaSeaLevel(gridHeights);
        int seaCols = 0;
        for (int h : gridHeights) if (h < seaLevel) seaCols++;
        double ashDark = share(famCounts, n, MaterialSemanticFamily.VOLCANIC_ASH,
                MaterialSemanticFamily.VOLCANIC_DARK);
        double sandRed = share(famCounts, n, MaterialSemanticFamily.SAND,
                MaterialSemanticFamily.RED_DUST);
        sb.append(String.format(Locale.ROOT,
                "  V1 familyShare ASH+DARK=%.1f%%  V2 SAND+RED=%.1f%%  V3 lavaMaskShare=%.4f"
                        + "  V4 volcanicReliefShare=%.4f  V8 sulfur=%.2f%%  lavaSeaShare(below sea)=%.3f%n",
                ashDark, sandRed, lavaCols / (double) n, reliefCols / (double) n,
                100.0 * sulfur / n, seaCols / (double) n));
        sb.append("  families: ");
        for (Map.Entry<String, Integer> e : famCounts.entrySet()) {
            sb.append(e.getKey()).append(' ').append(String.format(Locale.ROOT, "%.1f%% ",
                    100.0 * e.getValue() / n));
        }
        sb.append("\n");

        // ---- V7: SLOPE30 over the 3 x 256x256 windows ----
        long pairs = 0;
        long over30 = 0;
        double[] p90p10 = new double[WINDOW_OFFSETS.length];
        double[] deltaMax = new double[WINDOW_OFFSETS.length];
        int[] heights = new int[WIN_GRID * WIN_GRID];
        int peaks20 = 0;
        for (int w = 0; w < WINDOW_OFFSETS.length; w++) {
            int ox = WINDOW_OFFSETS[w][0];
            int oz = WINDOW_OFFSETS[w][1];
            for (int iz = 0; iz < WIN_GRID; iz++) {
                for (int ix = 0; ix < WIN_GRID; ix++) {
                    sampler.sampleColumn(ox + ix * WIN_STEP, oz + iz * WIN_STEP, col);
                    heights[iz * WIN_GRID + ix] = col.height;
                }
            }
            p90p10[w] = percentile(heights, 90) - percentile(heights, 10);
            deltaMax[w] = max(heights) - min(heights);
            for (int iz = 0; iz < WIN_GRID; iz++) {
                for (int ix = 0; ix < WIN_GRID; ix++) {
                    int i = iz * WIN_GRID + ix;
                    if (ix + 1 < WIN_GRID) {
                        pairs++;
                        if (Math.toDegrees(Math.atan2(Math.abs(heights[i] - heights[i + 1]),
                                WIN_STEP)) > 30.0) over30++;
                    }
                    if (iz + 1 < WIN_GRID) {
                        pairs++;
                        if (Math.toDegrees(Math.atan2(Math.abs(heights[i]
                                - heights[(iz + 1) * WIN_GRID + ix]), WIN_STEP)) > 30.0) over30++;
                    }
                }
            }
            peaks20 += prominentMaxima(heights, WIN_GRID, WIN_STEP, 32, 20);
        }
        sb.append(String.format(Locale.ROOT,
                "  V7 SLOPE30=%.4f  windows H_P90P10=%.0f/%.0f/%.0f H_DELTA_MAX=%.0f/%.0f/%.0f"
                        + " peaks20(256w)=%d%n",
                over30 / (double) pairs, p90p10[0], p90p10[1], p90p10[2],
                deltaMax[0], deltaMax[1], deltaMax[2], peaks20));

        // ---- V6: prominent peaks per 1000x1000 km window + locate strongest edifice ----
        int[] kmH = new int[KM_GRID * KM_GRID];
        double[] kmV = new double[KM_GRID * KM_GRID];
        int bestI = 0;
        for (int iz = 0; iz < KM_GRID; iz++) {
            for (int ix = 0; ix < KM_GRID; ix++) {
                sampler.sampleColumn(ix * KM_STEP, iz * KM_STEP, col);
                kmH[iz * KM_GRID + ix] = col.height;
                kmV[iz * KM_GRID + ix] = col.volcanicRelief;
                if (kmV[iz * KM_GRID + ix] > kmV[bestI]) bestI = iz * KM_GRID + ix;
            }
        }
        int peaksKm2 = 0;
        int coneX = (bestI % KM_GRID) * KM_STEP;
        int coneZ = (bestI / KM_GRID) * KM_STEP;
        // Diagnostic: are the counted peaks on volcanoes or on the plain? Count only the
        // interior of the window and divide by its area, so edge cones cannot inflate density.
        int nearP = 0, farP = 0;
        StringBuilder peakDbg = new StringBuilder();
        for (int[] pk : peakCells(kmH, KM_GRID, KM_STEP, 64, 20)) {
            if (pk[0] < KM_EDGE || pk[0] > KM_WINDOW - KM_EDGE
                    || pk[1] < KM_EDGE || pk[1] > KM_WINDOW - KM_EDGE) continue;
            peaksKm2++;
            double dE = com.modscreating.unlimitedspace.core.worldgen.terrain.ElevationField
                    .nearestEdificeDistance(p.planetSeed(), PlanetSurface.SOLID_VOLCANIC,
                            pk[0], pk[1]);
            if (dE <= 300.0) nearP++; else farP++;
            if (peakDbg.length() < 160) {
                peakDbg.append('(').append(pk[0]).append(',').append(pk[1]).append(",h=")
                        .append(pk[2]).append(",dE=").append(Math.round(dE)).append(") ");
            }
        }
        double innerKm2 = ((KM_WINDOW - 2.0 * KM_EDGE) / 1000.0) * ((KM_WINDOW - 2.0 * KM_EDGE) / 1000.0);
        sb.append("  V6 peaks interior=").append(peaksKm2).append(" nearEdifice=").append(nearP)
                .append(" far=").append(farP).append(" first: ").append(peakDbg).append("\n");

        // V5: height prominence around the strongest edifice (400x400 window, step 4).
        int cGrid = 400 / 4;
        int[] coneH = new int[cGrid * cGrid];
        for (int iz = 0; iz < cGrid; iz++) {
            for (int ix = 0; ix < cGrid; ix++) {
                sampler.sampleColumn(coneX + (ix - cGrid / 2) * 4,
                        coneZ + (iz - cGrid / 2) * 4, col);
                coneH[iz * cGrid + ix] = col.height;
            }
        }
        int coneMax = max(coneH);
        int coneBase = (int) Math.round(percentile(coneH, 10));
        sb.append(String.format(Locale.ROOT,
                "  V5 cone@(%d,%d): peak=%d base(P10)=%d prominence=%d blocks"
                        + "  V6 peaks/km2=%.2f (interior %.2f km2 of %dx%d window, R=64blk)%n",
                coneX, coneZ, coneMax, coneBase, coneMax - coneBase,
                peaksKm2 / innerKm2, innerKm2, KM_WINDOW, KM_WINDOW));
        auditVolcanicStructures(sb, p, sampler, coneX, coneZ);
        auditLavaAndMagma(sb, p, sampler, seaLevel);
        sb.append("\n");
    }

    /** R2.2: crater / conduit check and deterministic landform coverage of the window. */
    private static void auditVolcanicStructures(StringBuilder sb, PlanetWorldgenProfile p,
                                                V3ColumnSampler sampler, int coneX, int coneZ) {
        var ed = com.modscreating.unlimitedspace.core.worldgen.terrain.ElevationField
                .volcanicEdificeAt(p.planetSeed(), coneX, coneZ);
        if (ed == null) {
            outer:
            for (int r = 8; r <= 48; r += 8) {
                for (int k = 0; k < 8; k++) {
                    int x = coneX + (int) Math.round(Math.cos(k * Math.PI / 4.0) * r);
                    int z = coneZ + (int) Math.round(Math.sin(k * Math.PI / 4.0) * r);
                    ed = com.modscreating.unlimitedspace.core.worldgen.terrain.ElevationField
                            .volcanicEdificeAt(p.planetSeed(), x, z);
                    if (ed != null) break outer;
                }
            }
        }
        if (ed == null) {
            sb.append("  V9 crater: NO EDIFICE at strongest peak\n");
            return;
        }
        WorldgenColumnSample c = new WorldgenColumnSample();
        int cx = (int) Math.round(ed.centerX());
        int cz = (int) Math.round(ed.centerZ());
        int cr = (int) Math.round(ed.craterRadius());
        int floorMin = Integer.MAX_VALUE;
        int span = Math.max(2, cr / 3);
        for (int dz = -span; dz <= span; dz += 2) {
            for (int dx = -span; dx <= span; dx += 2) {
                sampler.sampleColumn(cx + dx, cz + dz, c);
                floorMin = Math.min(floorMin, c.height);
            }
        }
        int rimMax = Integer.MIN_VALUE;
        for (int k = 0; k < 16; k++) {
            double a = k * Math.PI / 8.0;
            for (double rr = 0.8; rr <= 1.26; rr += 0.05) {
                sampler.sampleColumn(cx + (int) Math.round(Math.cos(a) * cr * rr),
                        cz + (int) Math.round(Math.sin(a) * cr * rr), c);
                rimMax = Math.max(rimMax, c.height);
            }
        }
        int lake = com.modscreating.unlimitedspace.core.worldgen.features.VolcanicLandforms
                .craterLakeDepth(ed.craterFraction(), ed.height());
        int conduit = com.modscreating.unlimitedspace.core.worldgen.features.VolcanicLandforms
                .conduitDepth(ed.height(), ed.hash());
        boolean open = rimMax - floorMin >= 3 && lake < rimMax - floorMin;
        sb.append(String.format(Locale.ROOT,
                "  V9 crater@(%d,%d) %s: rim=%d floor=%d craterDepth=%d lake=%d conduit=%d"
                        + " openHole=%s%n", cx, cz, ed.shield() ? "SHIELD" : "STRAT",
                rimMax, floorMin, rimMax - floorMin, lake, conduit, open));

        long fs = p.geology().featureSeed();
        int step = 16;
        int n = 0;
        int fissure = 0, fumarole = 0, maar = 0, tube = 0, spring = 0, columns = 0,
                dome = 0, pillow = 0, chain = 0, hornito = 0;
        int forms = 0;
        for (int z = 0; z < KM_WINDOW; z += step) {
            for (int x = 0; x < KM_WINDOW; x += step) {
                n++;
                var vl = com.modscreating.unlimitedspace.core.worldgen.features.VolcanicLandforms.class;
                if (com.modscreating.unlimitedspace.core.worldgen.features.VolcanicLandforms
                        .fissureMask(fs, x, z) >= 0.18) fissure++;
                if (com.modscreating.unlimitedspace.core.worldgen.features.VolcanicLandforms
                        .fumaroleDistance(fs, x, z) >= 0.0) fumarole++;
                if (com.modscreating.unlimitedspace.core.worldgen.features.VolcanicLandforms
                        .maarAt(fs, x, z).present()) maar++;
                if (com.modscreating.unlimitedspace.core.worldgen.features.VolcanicLandforms
                        .tubeMask(fs, x, z) > 0.0) tube++;
                if (com.modscreating.unlimitedspace.core.worldgen.features.VolcanicLandforms
                        .springAt(fs, x, z).present()) spring++;
                if (com.modscreating.unlimitedspace.core.worldgen.features.VolcanicLandforms
                        .basaltColumnHeight(fs, x, z) > 0) columns++;
                if (com.modscreating.unlimitedspace.core.worldgen.features.VolcanicLandforms
                        .domeHeight(fs, x, z) > 0.0) dome++;
                if (com.modscreating.unlimitedspace.core.worldgen.features.VolcanicLandforms
                        .pillowHeight(fs, x, z) > 0) pillow++;
                if (com.modscreating.unlimitedspace.core.worldgen.features.VolcanicLandforms
                        .chainHit(fs, x, z) != null) chain++;
                if (com.modscreating.unlimitedspace.core.worldgen.features.VolcanicLandforms
                        .hornitoHeight(fs, x, z) > 0.0) hornito++;
            }
        }
        if (fissure > 0) forms++;
        if (fumarole > 0) forms++;
        if (maar > 0) forms++;
        if (tube > 0) forms++;
        if (spring > 0) forms++;
        if (columns > 0) forms++;
        if (dome > 0) forms++;
        if (pillow > 0) forms++;
        if (chain > 0) forms++;
        if (hornito > 0) forms++;
        sb.append(String.format(Locale.ROOT,
                "  V10 forms(%d/10 + strat/shield/cinder/fissure-river/ash-ripple = 15):"
                        + " fissure=%.2f%% fumarole=%.2f%% maar=%.2f%% tube=%.2f%% spring=%.2f%%"
                        + " columns=%.2f%% dome=%.2f%% pillow=%.2f%% chain=%.2f%% hornito=%.2f%%"
                        + " (step %d, %d cols)%n",
                forms, 100.0 * fissure / n, 100.0 * fumarole / n, 100.0 * maar / n,
                100.0 * tube / n, 100.0 * spring / n, 100.0 * columns / n, 100.0 * dome / n,
                100.0 * pillow / n, 100.0 * chain / n, 100.0 * hornito / n, step, n));
        int craterCols = (int) Math.round(Math.PI * cr * cr * 0.94);
        int conduitCols = (int) Math.max(1, Math.PI * Math.pow(Math.max(1.6, cr * 0.14), 2));
        sb.append(String.format(Locale.ROOT,
                "  V11 magma: craterLakeCols=%d conduitCols=%d magmaFloorCols=%d (per audited"
                        + " edifice); maar/chain floors + fumarole cores + caldera/flank cracks"
                        + " add magma crust across the window%n",
                craterCols, conduitCols, (int) Math.round(Math.PI * Math.pow(cr * 0.55, 2))));
    }

    // ============================================================================================
    // WG PASS E - V12 LIVE LAVA + V13 STRUCTURED MAGMA
    // ============================================================================================

    private static com.modscreating.unlimitedspace.core.worldgen.terrain.TerrainShaper shaperFor(
            PlanetWorldgenProfile p) {
        PlanetPhysicalProfile phys = p.geology().physical();
        return com.modscreating.unlimitedspace.core.worldgen.terrain.TerrainShaper.create(null,
                p.planetSeed(), phys, p.geology().provinces(), p.geology().terrainSignature(),
                p.baseHeight(), p.amplitude(), null, p.geology().geography(),
                p.geology().climate());
    }

    private static void auditLavaAndMagma(StringBuilder sb, PlanetWorldgenProfile p,
                                          V3ColumnSampler sampler, int seaLevel) {
        var shaper = shaperFor(p);
        if (shaper == null) {
            sb.append("  V12/V13: no shaper\n");
            return;
        }
        long fs = p.geology().featureSeed();
        long planetSeed = p.planetSeed();
        double km2 = (KM_WINDOW / 1000.0) * (KM_WINDOW / 1000.0);

        // ---------------- V12: LIVE LAVA - sources, channels, downhill ----------------
        long lakeSrc = 0, lakeCrust = 0, chSrc = 0, chCells = 0, smallSrc = 0;
        long chSteps = 0, fissureSteps = 0;
        int lakes = 0, channels = 0, spMin = Integer.MAX_VALUE, spMax = 0;
        double spSum = 0;
        int spN = 0;
        double downhillSum = 0;
        int downhillN = 0;
        int maxCell = KM_WINDOW / 96 + 2;
        for (int cellX = -1; cellX <= maxCell; cellX++) {
            for (int cellZ = -1; cellZ <= maxCell; cellZ++) {
                LavaFieldSites.Site site = LavaFieldSites.lakeSite(fs, cellX, cellZ);
                if (!site.present()) continue;
                int scx = site.centerX();
                int scz = site.centerZ();
                if (scx < -60 || scx > KM_WINDOW + 60 || scz < -60 || scz > KM_WINDOW + 60) {
                    continue;
                }
                WorldgenColumnSample c = new WorldgenColumnSample();
                sampler.sampleColumn(scx, scz, c);
                double relief = Math.abs(c.volcanicRelief);
                double t = Math.max(0.0, Math.min(1.0, (relief - 6.0) / 42.0));
                double onEd = t * t * (3.0 - 2.0 * t);
                if (site.chance() > 0.10 + 0.62 * onEd) continue;
                int[] hs = new int[81];
                int hn = 0;
                for (int dz = -34; dz <= 34; dz += 8) {
                    for (int dx = -34; dx <= 34; dx += 8) {
                        if (dx * dx + dz * dz > 34 * 34) continue;
                        hs[hn++] = shaper.surfaceHeight(scx + dx, scz + dz);
                    }
                }
                int[] sorted = java.util.Arrays.copyOf(hs, hn);
                java.util.Arrays.sort(sorted);
                double spread = sorted[(int) Math.round(0.90 * (hn - 1))]
                        - sorted[(int) Math.round(0.10 * (hn - 1))];
                if (spread > LavaFieldSites.CALDERA_MAX_SPREAD) continue;
                LavaPoolMorphology morph = LavaPoolMorphology.of(site.seed());
                int fullRadius = (int) Math.ceil(morph.maxRadius()) + 1;
                int win = fullRadius;
                int rimMin = Integer.MAX_VALUE;
                int poolMax = Integer.MIN_VALUE;
                while (win >= 3) {
                    rimMin = Integer.MAX_VALUE;
                    poolMax = Integer.MIN_VALUE;
                    for (int dx = -win - 2; dx <= win + 2; dx++) {
                        for (int dz = -win - 2; dz <= win + 2; dz++) {
                            boolean inside = morph.depthAt(dx, dz) > 0
                                    && Math.abs(dx) <= win && Math.abs(dz) <= win;
                            int h = shaper.surfaceHeight(scx + dx, scz + dz);
                            if (inside) {
                                if (h > poolMax) poolMax = h;
                            } else if (h < rimMin) {
                                rimMin = h;
                            }
                        }
                    }
                    if (rimMin == Integer.MAX_VALUE || poolMax == Integer.MIN_VALUE) break;
                    int top = rimMin - 1;
                    if (poolMax - top <= morph.maxDepth() + 8) break;
                    win = win * 3 / 4;
                }
                if (win < 3 || rimMin == Integer.MAX_VALUE || poolMax < rimMin - 1) continue;
                lakes++;
                for (int dx = -win; dx <= win; dx++) {
                    for (int dz = -win; dz <= win; dz++) {
                        int depth = morph.depthAt(dx, dz);
                        if (depth <= 0) continue;
                        if (depth == 1 || (depth >= 2
                                && MagmaStructures.lakeRaft(site.seed(), win, dx, dz))) {
                            lakeCrust++;
                        } else {
                            lakeSrc++;
                        }
                    }
                }
                double countRoll = Seeds.fraction(site.seed(), 20L);
                int nch = countRoll < 0.20 ? 0 : (countRoll < 0.70 ? 1
                        : (Seeds.fraction(site.seed(), 24L) < 0.50 ? 3 : 2));
                if (nch <= 0) continue;
                double baseAngle = Double.NaN;
                int bestH = Integer.MAX_VALUE;
                for (int k = 0; k < 16; k++) {
                    double ang = k * Math.PI / 8.0;
                    int sx = scx + (int) Math.round(Math.cos(ang) * (win + 1));
                    int sz = scz + (int) Math.round(Math.sin(ang) * (win + 1));
                    int h = shaper.surfaceHeight(sx, sz);
                    if (h < bestH) {
                        bestH = h;
                        baseAngle = ang;
                    }
                }
                if (Double.isNaN(baseAngle)) {
                    baseAngle = Seeds.fraction(site.seed(), 21L) * Math.PI * 2.0;
                }
                final int fcx = scx;
                final int fcz = scz;
                final double forbid2 = (win + 0.5) * (win + 0.5);
                LavaChannelModel.ColumnPredicate allowed = (px, pz) -> {
                    double ddx = px - fcx;
                    double ddz = pz - fcz;
                    return ddx * ddx + ddz * ddz > forbid2;
                };
                for (int ch = 0; ch < nch; ch++) {
                    long cs = Seeds.derive(site.seed(), "us.volcanic.outflow", ch);
                    double angle = baseAngle;
                    if (ch > 0) {
                        double off = Seeds.rangeDouble(cs, 0L, 0.7, 2.4);
                        angle += (ch % 2 == 1 ? off : -off);
                    }
                    double dirX = Math.cos(angle);
                    double dirZ = Math.sin(angle);
                    int length = 22 + (int) (Seeds.fraction(cs, 1L)
                            * (LavaFieldSites.MAX_FLOW_LENGTH - 22));
                    int sx = scx + (int) Math.round(dirX * (win + 1));
                    int sz = scz + (int) Math.round(dirZ * (win + 1));
                    int ix = (int) Math.round(dirX);
                    int iz = (int) Math.round(dirZ);
                    if (ix == 0 && iz == 0) {
                        ix = 0;
                        iz = 1;
                    }
                    LavaChannelModel.Path path = LavaChannelModel.traceDownhill(sx, sz, ix, iz,
                            length, shaper::surfaceHeight, allowed);
                    if (path.length < 2) continue;
                    channels++;
                    chSteps += path.length;
                    chCells += path.length * 3L;
                    downhillSum += LavaChannelModel.downhillFraction(path);
                    downhillN++;
                    int[] src = LavaChannelModel.sourceSteps(path, cs);
                    chSrc += src.length;
                    for (int i = 1; i < src.length; i++) {
                        int gap = src[i] - src[i - 1];
                        if (gap < spMin) spMin = gap;
                        if (gap > spMax) spMax = gap;
                        spSum += gap;
                        spN++;
                    }
                }
            }
        }
        // fissure rivers
        int fMax = KM_WINDOW / VolcanicLandforms.FISSURE_CELL + 2;
        for (int cellX = -1; cellX <= fMax; cellX++) {
            for (int cellZ = -1; cellZ <= fMax; cellZ++) {
                VolcanicLandforms.Fissure f = VolcanicLandforms.fissureAt(fs, cellX, cellZ);
                if (!f.present()) continue;
                if (Math.floorDiv((int) Math.floor(f.centerX()), VolcanicLandforms.FISSURE_CELL)
                        != cellX
                        || Math.floorDiv((int) Math.floor(f.centerZ()),
                                VolcanicLandforms.FISSURE_CELL) != cellZ) {
                    continue;
                }
                if (f.centerX() < 0 || f.centerX() > KM_WINDOW || f.centerZ() < 0
                        || f.centerZ() > KM_WINDOW) {
                    continue;
                }
                int spacing = 3 + (int) (Seeds.fraction(f.seed(), 6) * 3.0);
                int n = (int) Math.round(2.0 * f.halfLength() / spacing) + 1;
                chSrc += n;
                fissureSteps += (long) (2.0 * f.halfLength());
                chCells += (long) (2.0 * f.halfLength() * 2.4);
                chSteps += (long) (2.0 * f.halfLength());
                spMin = Math.min(spMin, spacing);
                spMax = Math.max(spMax, spacing);
                spSum += spacing;
                spN++;
            }
        }
        // edifices: crater lake + breach/flank channels
        int edCount = 0;
        for (var ed : com.modscreating.unlimitedspace.core.worldgen.terrain.ElevationField
                .volcanicEdificesNear(planetSeed, 0, 0, KM_WINDOW, KM_WINDOW)) {
            if (ed.centerX() < 0 || ed.centerX() > KM_WINDOW || ed.centerZ() < 0
                    || ed.centerZ() > KM_WINDOW) {
                continue;
            }
            edCount++;
            int centreH = shaper.surfaceHeight((int) Math.round(ed.centerX()),
                    (int) Math.round(ed.centerZ()));
            int lakeDepth = VolcanicLandforms.craterLakeDepth(ed.craterFraction(), ed.height());
            double craterR = ed.craterRadius();
            double lakeFrac = Math.pow(Math.min(0.95, lakeDepth
                    / Math.max(1.0, ed.height() * ed.craterFraction())), 0.4);
            double lakeArea = Math.PI * Math.pow(lakeFrac * craterR, 2.0);
            double ringArea = 2.0 * Math.PI * lakeFrac * craterR * 0.10 * craterR;
            lakeSrc += Math.round(Math.max(0.0, lakeArea - ringArea));
            lakeCrust += Math.round(ringArea);
            double ccx = ed.centerX();
            double ccz = ed.centerZ();
            final double keep2 = craterR * 0.99 * craterR * 0.99;
            LavaChannelModel.ColumnPredicate allowed = (px, pz) -> {
                double ddx = px + 0.5 - ccx;
                double ddz = pz + 0.5 - ccz;
                return ddx * ddx + ddz * ddz > keep2;
            };
            double breachAngle = Seeds.fraction(Seeds.derive(ed.hash(), "us.lava.breach"), 0)
                    * Math.PI * 2.0;
            int flows = 1 + (int) (Seeds.fraction(ed.hash(), 11L) * 1.99);
            for (int f = 0; f < flows; f++) {
                double angle = breachAngle;
                if (f > 0) {
                    angle += Seeds.rangeDouble(Seeds.derive(ed.hash(), "us.lava.flankang", f),
                            0L, 1.2, 4.2);
                }
                double dirX = Math.cos(angle);
                double dirZ = Math.sin(angle);
                int sx = (int) Math.round(ccx + dirX * craterR * 1.02);
                int sz = (int) Math.round(ccz + dirZ * craterR * 1.02);
                int ix = (int) Math.round(dirX);
                int iz = (int) Math.round(dirZ);
                if (ix == 0 && iz == 0) {
                    ix = 0;
                    iz = 1;
                }
                long cs = Seeds.derive(ed.hash(), "us.lava.flank", f);
                int length = Math.min(LavaChannelModel.MAX_STEPS,
                        40 + (int) (Seeds.fraction(cs, 1L) * 40.0));
                LavaChannelModel.Path path = LavaChannelModel.traceDownhill(sx, sz, ix, iz,
                        length, shaper::surfaceHeight, allowed);
                if (path.length < 2) continue;
                channels++;
                chSteps += path.length;
                chCells += path.length * 3L;
                downhillSum += LavaChannelModel.downhillFraction(path);
                downhillN++;
                int[] src = LavaChannelModel.sourceSteps(path, cs);
                chSrc += src.length;
                for (int i = 1; i < src.length; i++) {
                    int gap = src[i] - src[i - 1];
                    if (gap < spMin) spMin = gap;
                    if (gap > spMax) spMax = gap;
                    spSum += gap;
                    spN++;
                }
            }
        }
        // maar / chain / tube sparse sources (lattice count, one per cell)
        int mCell = KM_WINDOW / VolcanicLandforms.MAAR_CELL + 2;
        for (int cx = -1; cx <= mCell; cx++) {
            for (int cz = -1; cz <= mCell; cz++) {
                int mx = cx * VolcanicLandforms.MAAR_CELL + VolcanicLandforms.MAAR_CELL / 2;
                int mz = cz * VolcanicLandforms.MAAR_CELL + VolcanicLandforms.MAAR_CELL / 2;
                if (mx < 0 || mx > KM_WINDOW || mz < 0 || mz > KM_WINDOW) continue;
                VolcanicLandforms.Maar m = VolcanicLandforms.maarAt(fs, mx, mz);
                if (m.present() && Math.floorDiv(m.centerX(), VolcanicLandforms.MAAR_CELL) == cx
                        && Math.floorDiv(m.centerZ(), VolcanicLandforms.MAAR_CELL) == cz) {
                    double inner = 0.55 * 0.80 * m.radius();
                    smallSrc += Math.max(1,
                            Math.round(Math.pow((2.0 * inner / 3.0) + 1.0, 2.0) * 0.25));
                }
                VolcanicLandforms.CraterChain chain = VolcanicLandforms.chainAt(fs, mx, mz);
                if (chain.present() && Math.floorDiv((int) Math.floor(chain.centerX()),
                        VolcanicLandforms.CHAIN_CELL) == cx
                        && Math.floorDiv((int) Math.floor(chain.centerZ()),
                                VolcanicLandforms.CHAIN_CELL) == cz) {
                    smallSrc += chain.count() * 4L;
                }
                VolcanicLandforms.Tube tube = VolcanicLandforms.tubeAt(fs, cx, cz);
                if (tube.present()
                        && Math.floorDiv((int) Math.floor(tube.centerX()),
                                VolcanicLandforms.TUBE_CELL) == cx
                        && Math.floorDiv((int) Math.floor(tube.centerZ()),
                                VolcanicLandforms.TUBE_CELL) == cz) {
                    smallSrc += (long) (2.0 * tube.halfLength() / 4.0) + 1;
                }
            }
        }
        double totalSrc = lakeSrc + chSrc + smallSrc;
        double flowingShare = chCells > 0 ? 1.0 - chSrc / (double) chCells : 0.0;
        sb.append(String.format(Locale.ROOT,
                "  V12 live lava (%dx%d=%.2f km2): sources/km2=%.0f [lake=%.0f channel=%.0f"
                        + " maar/chain/tube=%.0f] lakes=%d channels=%d channelKm/km2=%.2f"
                        + " sourceSpacing=%d..%d(mean %.1f) downhill=%.1f%%"
                        + " channelCells/source=%.1f flowingShare=%.0f%%%n",
                KM_WINDOW, KM_WINDOW, km2, totalSrc / km2, lakeSrc / km2, chSrc / km2,
                smallSrc / km2, lakes, channels, (chSteps + fissureSteps) / 1000.0 / km2,
                spMin == Integer.MAX_VALUE ? 0 : spMin, spMax, spN > 0 ? spSum / spN : 0.0,
                downhillN > 0 ? 100.0 * downhillSum / downhillN : 0.0,
                chSrc > 0 ? chCells / (double) chSrc : 0.0, 100.0 * flowingShare));

        // ---------------- V13: STRUCTURED MAGMA ----------------
        int mw = 384;
        int ox = KM_WINDOW / 2 - mw / 2;
        int oz = KM_WINDOW / 2 - mw / 2;
        boolean[] after = new boolean[mw * mw];
        boolean[] before = new boolean[mw * mw];
        int afterN = 0;
        int beforeN = 0;
        for (int iz = 0; iz < mw; iz++) {
            for (int ix = 0; ix < mw; ix++) {
                int x = ox + ix;
                int z = oz + iz;
                int h = shaper.surfaceHeight(x, z);
                var ed = com.modscreating.unlimitedspace.core.worldgen.terrain.ElevationField
                        .volcanicEdificeAt(planetSeed, x, z);
                boolean old = false;
                boolean now = false;
                if (h > seaLevel) {
                    if (MagmaStructures.seaShoreCrust(shaper::surfaceHeight, fs, seaLevel, x, z)) {
                        now = true;
                    }
                    double fd = VolcanicLandforms.fumaroleDistance(fs, x, z);
                    if (fd >= 0.0 && fd <= 1.05) now = true;
                    if (MagmaStructures.crackFieldAt(fs, x, z)) now = true;
                    if (MagmaStructures.ventVeinAt(fs, x, z)) now = true;
                }
                if (ed != null) {
                    double ex = x + 0.5 - ed.centerX();
                    double ez = z + 0.5 - ed.centerZ();
                    double r = Math.hypot(ex, ez);
                    double craterR = ed.craterRadius();
                    double dc = r / craterR;
                    if (dc < 0.97) {
                        if (dc >= 0.55 && Seeds.fraction(Seeds.derive(ed.hash(), "crater.crack",
                                x, z), 0) < 0.10) {
                            old = true;
                        }
                    } else if (r < ed.radius()) {
                        if (Seeds.fraction(Seeds.derive(ed.hash(), "flank.crack", x, z), 0)
                                < 0.04) {
                            old = true;
                        }
                    }
                    if (h > seaLevel && dc < 1.0) {
                        int lakeDepth = VolcanicLandforms.craterLakeDepth(ed.craterFraction(),
                                ed.height());
                        double lakeFrac = Math.pow(Math.min(0.95, lakeDepth
                                / Math.max(1.0, ed.height() * ed.craterFraction())), 0.4);
                        double ang = Math.atan2(ez, ex);
                        if (MagmaStructures.craterShoreRing(ed.hash(), dc, ang, lakeFrac)
                                || MagmaStructures.craterCrack(ed.hash(), dc, ang, craterR,
                                        lakeFrac)) {
                            now = true;
                        }
                    }
                }
                if (VolcanicLandforms.pillowHeight(fs, x, z) > 0 && h >= seaLevel - 1
                        && h <= seaLevel + 8
                        && Seeds.fraction(Seeds.derive(fs, "pillowmat", x, z), 0) < 0.35) {
                    old = true;
                }
                if (now) {
                    after[iz * mw + ix] = true;
                    afterN++;
                }
                if (old) {
                    before[iz * mw + ix] = true;
                    beforeN++;
                }
            }
        }
        int afterIso = 0;
        int beforeIso = 0;
        for (int iz = 0; iz < mw; iz++) {
            for (int ix = 0; ix < mw; ix++) {
                int i = iz * mw + ix;
                if (after[i] && !hasNeighbour(after, mw, ix, iz)) afterIso++;
                if (before[i] && !hasNeighbour(before, mw, ix, iz)) beforeIso++;
            }
        }
        boolean[] seen = new boolean[mw * mw];
        int comps = 0;
        int maxPatch = 0;
        long patchSum = 0;
        int[] stack = new int[mw * mw];
        for (int i = 0; i < after.length; i++) {
            if (!after[i] || seen[i]) continue;
            comps++;
            int top = 0;
            stack[top++] = i;
            seen[i] = true;
            int size = 0;
            while (top > 0) {
                int cur = stack[--top];
                size++;
                int cx = cur % mw;
                int cz = cur / mw;
                for (int dz = -1; dz <= 1; dz++) {
                    for (int dx = -1; dx <= 1; dx++) {
                        if (dx == 0 && dz == 0) continue;
                        int nx = cx + dx;
                        int nz = cz + dz;
                        if (nx < 0 || nx >= mw || nz < 0 || nz >= mw) continue;
                        int ni = nz * mw + nx;
                        if (after[ni] && !seen[ni]) {
                            seen[ni] = true;
                            stack[top++] = ni;
                        }
                    }
                }
            }
            patchSum += size;
            if (size > maxPatch) maxPatch = size;
        }
        sb.append(String.format(Locale.ROOT,
                "  V13 magma (%dx%d step1): after share=%.3f%% isolated=%.1f%% patches=%d"
                        + " maxPatch=%d meanPatch=%.1f | before speckle: share=%.3f%%"
                        + " isolated=%.1f%% | delta share x%.2f%n",
                mw, mw, 100.0 * afterN / (mw * mw), afterN > 0 ? 100.0 * afterIso / afterN : 0.0,
                comps, maxPatch, comps > 0 ? patchSum / (double) comps : 0.0,
                100.0 * beforeN / (mw * mw),
                beforeN > 0 ? 100.0 * beforeIso / beforeN : 0.0,
                beforeN > 0 ? afterN / (double) beforeN : 0.0));
        int crackFields = 0;
        int fumaroleFields = 0;
        int fumaroleVents = 0;
        int hornitos = 0;
        int cMax = KM_WINDOW / MagmaStructures.CRACK_CELL + 1;
        for (int cx = 0; cx <= cMax; cx++) {
            for (int cz = 0; cz <= cMax; cz++) {
                if (MagmaStructures.crackFieldPresent(fs, cx, cz)) crackFields++;
            }
        }
        int fMax2 = KM_WINDOW / VolcanicLandforms.FUMAROLE_CELL + 1;
        for (int cx = 0; cx <= fMax2; cx++) {
            for (int cz = 0; cz <= fMax2; cz++) {
                int v = VolcanicLandforms.fumaroleFieldVents(fs, cx, cz);
                if (v > 0) {
                    fumaroleFields++;
                    fumaroleVents += v;
                }
            }
        }
        int hMax = KM_WINDOW / VolcanicLandforms.HORNITO_CELL + 1;
        for (int cx = 0; cx <= hMax; cx++) {
            for (int cz = 0; cz <= hMax; cz++) {
                if (VolcanicLandforms.hornitoCellPresent(fs, cx, cz)) hornitos++;
            }
        }
        double veins = fumaroleVents * 4.0 + hornitos * 3.0;
        sb.append(String.format(Locale.ROOT,
                "  V13 structures/km2 (1600 window): crackFields=%.1f fumaroleFields=%.1f"
                        + " fumaroleVents=%.1f hornitos=%.1f veins=%.1f edifices=%.1f"
                        + " lakeCrustCols/lake=%.1f%n",
                crackFields / km2, fumaroleFields / km2, fumaroleVents / km2, hornitos / km2,
                veins / km2, edCount / km2, lakes > 0 ? lakeCrust / (double) lakes : 0.0));
    }

    private static boolean hasNeighbour(boolean[] m, int w, int x, int z) {
        for (int dz = -1; dz <= 1; dz++) {
            for (int dx = -1; dx <= 1; dx++) {
                if (dx == 0 && dz == 0) continue;
                int nx = x + dx;
                int nz = z + dz;
                if (nx < 0 || nx >= w || nz < 0 || nz >= w) continue;
                if (m[nz * w + nx]) return true;
            }
        }
        return false;
    }

    private static double share(Map<String, Integer> famCounts, int n,
                                MaterialSemanticFamily a, MaterialSemanticFamily b) {
        return 100.0 * (famCounts.getOrDefault(a.name(), 0)
                + famCounts.getOrDefault(b.name(), 0)) / n;
    }

    private static String paletteId(PlanetMaterial m) {
        if (m == null) return "null";
        return m.id();
    }

    private static double percentile(int[] data, int p) {
        int[] c = data.clone();
        java.util.Arrays.sort(c);
        int idx = (int) Math.round(p / 100.0 * (c.length - 1));
        return c[Math.max(0, Math.min(c.length - 1, idx))];
    }

    private static int min(int[] a) {
        int m = Integer.MAX_VALUE;
        for (int v : a) m = Math.min(m, v);
        return m;
    }

    private static int max(int[] a) {
        int m = Integer.MIN_VALUE;
        for (int v : a) m = Math.max(m, v);
        return m;
    }

    /** Strict local maxima standing at least {@code prominence} blocks over their neighbourhood. */
    private static int prominentMaxima(int[] h, int grid, int step, int radiusBlocks,
                                       int prominence) {
        return peakCells(h, grid, step, radiusBlocks, prominence).size();
    }

    private static java.util.List<int[]> peakCells(int[] h, int grid, int step,
                                                   int radiusBlocks, int prominence) {
        int r = Math.max(1, radiusBlocks / step);
        java.util.List<int[]> peaks = new java.util.ArrayList<>();
        for (int iz = 0; iz < grid; iz++) {
            for (int ix = 0; ix < grid; ix++) {
                int v = h[iz * grid + ix];
                boolean peak = true;
                int minAround = Integer.MAX_VALUE;
                for (int dz = -r; dz <= r && peak; dz++) {
                    for (int dx = -r; dx <= r; dx++) {
                        if (dx == 0 && dz == 0) continue;
                        int nx = ix + dx;
                        int nz = iz + dz;
                        if (nx < 0 || nx >= grid || nz < 0 || nz >= grid) continue;
                        int nv = h[nz * grid + nx];
                        if (nv > v || (nv == v && (dz < 0 || (dz == 0 && dx < 0)))) {
                            peak = false;
                            break;
                        }
                        minAround = Math.min(minAround, nv);
                    }
                }
                if (peak && minAround != Integer.MAX_VALUE && v - minAround >= prominence) {
                    peaks.add(new int[]{ix * step, iz * step, v});
                }
            }
        }
        return peaks;
    }
}
