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
import com.modscreating.unlimitedspace.core.worldgen.terrain.CaveField;
import com.modscreating.unlimitedspace.core.worldgen.terrain.TerrainShaper;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * WG PASS F audit: cave systems (carved share, entrances, surface openings, untouched surface,
 * max span) per solid planet type + chunk-gen column-path timing (ms/chunk per type).
 */
public final class CaveAudit {

    public static final int MIN_Y = -64;
    public static final int MAX_Y = 319;
    private static final int WINDOW = 384; // 24x24 chunks
    private static final int WORLDS_PER_TYPE = 2;
    private static final int CANDIDATES_PER_TYPE = 12;
    private static final PlanetType[] TYPES = {
            PlanetType.ROCKY, PlanetType.DESERT, PlanetType.BARREN,
            PlanetType.VOLCANIC, PlanetType.ICE, PlanetType.FOREST
    };

    private CaveAudit() {}

    public static void run(long seed, int maxSystems, File out) throws IOException {
        StringBuilder sb = new StringBuilder();
        sb.append("WG PASS F AUDIT — seed ").append(seed).append(", window ")
                .append(WINDOW).append('x').append(WINDOW).append(" blocks (")
                .append(WINDOW / 16).append('x').append(WINDOW / 16).append(" chunks)\n\n");

        Galaxy galaxy = Galaxy.from(seed);
        Map<PlanetType, List<WorldEntry>> candidates = new LinkedHashMap<>();
        for (PlanetType t : TYPES) candidates.put(t, new ArrayList<>());
        boolean oceanChecked = false;
        boolean gasChecked = false;
        for (int system = 0; system < maxSystems; system++) {
            if (!galaxy.exists(system)) continue;
            var sys = galaxy.getStarSystem(galaxy.systemId(system));
            for (CelestialObject obj : sys.canonicalCelestialObjects()) {
                if (obj.kind() != ObjectKind.PLANET) continue;
                Planet planet = obj.planet();
                PlanetType type = planet.properties().type();
                PlanetWorldgenProfile profile = PlanetWorldgenProfile.from(planet.id(), seed);
                if (profile.geology() == null || profile.geology().physical() == null) continue;
                PlanetSurface surface = profile.geology().physical().surface();
                if (surface == PlanetSurface.OCEANIC && !oceanChecked) {
                    oceanChecked = true;
                    sb.append("untouchedCheck: OCEANIC enabled=").append(CaveField.enabled(surface))
                            .append('\n');
                }
                if (surface == PlanetSurface.GASEOUS && !gasChecked) {
                    gasChecked = true;
                    sb.append("untouchedCheck: GASEOUS enabled=").append(CaveField.enabled(surface))
                            .append('\n');
                }
                List<WorldEntry> list = candidates.get(type);
                if (list != null && list.size() < CANDIDATES_PER_TYPE) {
                    list.add(new WorldEntry(planet, profile, type, surface));
                }
            }
        }

        Map<PlanetType, Integer> audited = new LinkedHashMap<>();
        List<WorldEntry> timingEntries = new ArrayList<>();
        for (PlanetType type : TYPES) {
            audited.put(type, 0);
            for (WorldEntry e : candidates.get(type)) {
                if (audited.get(type) >= WORLDS_PER_TYPE) break;
                if (!hasDryLand(e)) continue;
                audited.put(type, audited.get(type) + 1);
                if (audited.get(type) == 1) timingEntries.add(e);
                auditWorld(sb, e);
            }
        }
        timing(sb, timingEntries);

        sb.append("\nAudited: ").append(audited).append('\n');
        if (out.getParentFile() != null) out.getParentFile().mkdirs();
        Files.write(out.toPath(), sb.toString().getBytes(StandardCharsets.UTF_8));
    }

    private record WorldEntry(Planet planet, PlanetWorldgenProfile profile, PlanetType type,
                              PlanetSurface surface) {}

    private static TerrainShaper shaperFor(PlanetWorldgenProfile profile) {
        var phys = profile.geology().physical();
        return TerrainShaper.create(null, profile.planetSeed(), phys, profile.geology().provinces(),
                profile.geology().terrainSignature(), profile.baseHeight(), profile.amplitude(),
                null, profile.geology().geography(), profile.geology().climate());
    }

    /** Quick dry-land probe: at least half of a coarse sample of the window is above the fluid line. */
    private static boolean hasDryLand(WorldEntry e) {
        TerrainShaper shaper = shaperFor(e.profile);
        if (shaper == null) return false;
        int sea = effectiveSea(e.profile, shaper);
        boolean hasWater = e.profile().hasWater();
        int dry = 0;
        int total = 0;
        for (int z = 0; z < WINDOW; z += 32) {
            for (int x = 0; x < WINDOW; x += 32) {
                total++;
                int h = shaper.surfaceHeight(x, z);
                if (!(hasWater && h < sea)) dry++;
            }
        }
        return dry * 2 >= total;
    }

    /** Mirrors PlanetChunkGenerator.ensureProfile's effective sea level (resampled for a few types). */
    private static int effectiveSea(PlanetWorldgenProfile p, TerrainShaper shaper) {
        int sea = (int) Math.round(p.seaLevel());
        var phys = p.geology().physical();
        if (phys == null) return sea;
        PlanetSurface surf = phys.surface();
        boolean needsSample = surf == PlanetSurface.SOLID_VOLCANIC
                || (surf == PlanetSurface.SOLID_FOREST
                        && p.water().fluid() != com.modscreating.unlimitedspace.core.worldgen.FluidProfile.NONE)
                || surf == PlanetSurface.SOLID_ICE;
        if (needsSample) {
            int[] hs = new int[41 * 41];
            int hi = 0;
            for (int iz = 0; iz < 41; iz++) {
                for (int ix = 0; ix < 41; ix++) {
                    hs[hi++] = shaper.surfaceHeight((ix - 20) * 160, (iz - 20) * 160);
                }
            }
            sea = com.modscreating.unlimitedspace.core.worldgen.PlanetWaterProfile.effectiveSea(
                    hs, surf, p.seaLevel(), p.properties().waterCoverage());
        }
        return sea;
    }

    private static void auditWorld(StringBuilder sb, WorldEntry e) {
        PlanetWorldgenProfile p = e.profile();
        PlanetSurface surface = e.surface();
        long planetSeed = p.planetSeed();
        TerrainShaper shaper = shaperFor(p);
        if (shaper == null) return;
        int sea = effectiveSea(p, shaper);
        boolean hasWater = p.hasWater();
        boolean crystal = surface == PlanetSurface.SOLID_ROCKY
                && p.geology().physical().crystalAbundance() >= 0.65;

        int n = WINDOW;
        int[] heights = new int[n * n];
        for (int z = 0; z < n; z++) {
            for (int x = 0; x < n; x++) {
                heights[z * n + x] = shaper.surfaceHeight(x, z);
            }
        }
        CaveField.Scratch scratch = new CaveField.Scratch();
        boolean[] opening = new boolean[n * n];
        long carved = 0;
        long underground = 0;
        long dryColumns = 0;
        long dryColumnsTouched = 0;
        long allColumns = (long) n * n;
        int maxRun = 0;
        int maxCarvedCol = 0;
        int chunks = n / 16;
        for (int cz = 0; cz < chunks; cz++) {
            for (int cx = 0; cx < chunks; cx++) {
                int minBX = cx * 16;
                int minBZ = cz * 16;
                scratch.prepare(planetSeed, surface, minBX, minBZ, MIN_Y, MAX_Y);
                for (int lz = 0; lz < 16; lz++) {
                    int bz = minBZ + lz;
                    for (int lx = 0; lx < 16; lx++) {
                        int bx = minBX + lx;
                        int h = heights[bz * n + bx];
                        boolean underwater = hasWater && h < sea;
                        if (underwater) {
                            continue;
                        }
                        dryColumns++;
                        scratch.beginColumn(lx, lz, bx, bz, h);
                        int run = 0;
                        int carvedCol = 0;
                        boolean topTouched = false;
                        for (int y = MIN_Y + CaveField.FLOOR_MARGIN; y <= h; y++) {
                            boolean c = scratch.carvedAt(y);
                            if (y > h - CaveField.ROOF_THICKNESS) topTouched |= c;
                            if (c) {
                                carved++;
                                carvedCol++;
                                run++;
                                if (run > maxRun) maxRun = run;
                            } else {
                                run = 0;
                            }
                        }
                        underground += h - (MIN_Y + CaveField.FLOOR_MARGIN) + 1L;
                        if (carvedCol > maxCarvedCol) maxCarvedCol = carvedCol;
                        if (topTouched) dryColumnsTouched++;
                        if (scratch.carvedAt(h)) opening[bz * n + bx] = true;
                    }
                }
            }
        }
        // connected opening components (4-neighbour flood fill) = entrance sites
        boolean[] visited = new boolean[n * n];
        int[] stack = new int[n * n];
        int components = 0;
        long openingCols = 0;
        for (int i = 0; i < n * n; i++) {
            if (!opening[i] || visited[i]) continue;
            components++;
            int sp = 0;
            stack[sp++] = i;
            visited[i] = true;
            while (sp > 0) {
                int cur = stack[--sp];
                openingCols++;
                int x = cur % n;
                int z = cur / n;
                if (x > 0 && opening[cur - 1] && !visited[cur - 1]) {
                    visited[cur - 1] = true; stack[sp++] = cur - 1;
                }
                if (x < n - 1 && opening[cur + 1] && !visited[cur + 1]) {
                    visited[cur + 1] = true; stack[sp++] = cur + 1;
                }
                if (z > 0 && opening[cur - n] && !visited[cur - n]) {
                    visited[cur - n] = true; stack[sp++] = cur - n;
                }
                if (z < n - 1 && opening[cur + n] && !visited[cur + n]) {
                    visited[cur + n] = true; stack[sp++] = cur + n;
                }
            }
        }
        double km2 = (WINDOW / 1000.0) * (WINDOW / 1000.0);
        double carvedShare = underground == 0 ? 0.0 : 100.0 * carved / underground;
        double openingShare = dryColumns == 0 ? 0.0 : 100.0 * openingCols / dryColumns;
        double touchedShare = dryColumns == 0 ? 0.0 : 100.0 * dryColumnsTouched / dryColumns;
        double untouchedShare = 100.0 * (allColumns - dryColumnsTouched) / allColumns;
        sb.append(String.format(Locale.ROOT,
                "cave: %s %s surface=%s%s dryCols=%d undergroundVol=%d carved=%d carvedShare=%.2f%% "
                        + "entrances=%d entrancesPerKm2=%.1f openingCols=%d openingShare=%.2f%% "
                        + "topTouchedShare=%.2f%% surfaceUntouched=%.2f%% maxRun=%d maxCarvedCol=%d%n",
                e.type, e.planet.id().code(), surface, crystal ? "(crystal)" : "",
                dryColumns, underground, carved, carvedShare, components,
                components / km2, openingCols, openingShare, touchedShare, untouchedShare,
                maxRun, maxCarvedCol));
    }

    // ------------------------------------------------------------------ timing (R2)

    private static void timing(StringBuilder sb, List<WorldEntry> entries) {
        sb.append("\n== chunk-gen column-path timing (ms/chunk, 256 columns; 64 chunks after warm-up) ==\n");
        final int CHUNKS = 64;
        for (WorldEntry e : entries) {
            PlanetWorldgenProfile p = e.profile();
            PlanetSurface surface = e.surface();
            long planetSeed = p.planetSeed();
            TerrainShaper shaper = shaperFor(p);
            V3ColumnSampler sampler = FinalWorldgenPackage.samplerFor(p);
            if (shaper == null || sampler == null) continue;
            WorldgenColumnSample col = new WorldgenColumnSample();
            CaveField.Scratch scratch = new CaveField.Scratch();
            int baseX = 4096;
            int baseZ = 4096;
            // warm-up
            for (int c = 0; c < 8; c++) {
                int bx0 = baseX + (c % 8) * 16;
                int bz0 = baseZ + (c / 8) * 16;
                warm(shaper, sampler, scratch, col, planetSeed, surface, bx0, bz0);
            }
            long t0 = System.nanoTime();
            int[][] hs = new int[CHUNKS][];
            for (int c = 0; c < CHUNKS; c++) {
                int bx0 = baseX + c * 16;
                int bz0 = baseZ;
                int[] hcol = new int[256];
                int i = 0;
                for (int x = 0; x < 16; x++) {
                    for (int z = 0; z < 16; z++) {
                        hcol[i++] = shaper.surfaceHeight(bx0 + x, bz0 + z);
                    }
                }
                hs[c] = hcol;
            }
            double msHeight = (System.nanoTime() - t0) / 1e6 / CHUNKS;

            t0 = System.nanoTime();
            for (int c = 0; c < CHUNKS; c++) {
                int bx0 = baseX + c * 16;
                int bz0 = baseZ;
                for (int x = 0; x < 16; x++) {
                    for (int z = 0; z < 16; z++) {
                        sampler.sampleColumn(bx0 + x, bz0 + z, col);
                    }
                }
            }
            double msV3 = (System.nanoTime() - t0) / 1e6 / CHUNKS;

            t0 = System.nanoTime();
            double sink = 0;
            for (int c = 0; c < CHUNKS; c++) {
                int bx0 = baseX + c * 16;
                int bz0 = baseZ;
                for (int x = 0; x < 16; x++) {
                    for (int z = 0; z < 16; z++) {
                        sink += shaper.landformExposure(bx0 + x, bz0 + z);
                    }
                }
            }
            double msExposure = (System.nanoTime() - t0) / 1e6 / CHUNKS;

            // cave subsystem (same loop the generator runs per column)
            long carvedSink = 0;
            t0 = System.nanoTime();
            for (int c = 0; c < CHUNKS; c++) {
                int bx0 = baseX + c * 16;
                int bz0 = baseZ;
                scratch.prepare(planetSeed, surface, bx0, bz0, MIN_Y, MAX_Y);
                int[] hcol = hs[c];
                int i = 0;
                for (int lx = 0; lx < 16; lx++) {
                    for (int lz = 0; lz < 16; lz++) {
                        int h = hcol[i++];
                        scratch.beginColumn(lx, lz, bx0 + lx, bz0 + lz, h);
                        for (int y = MIN_Y + CaveField.FLOOR_MARGIN; y <= h; y++) {
                            if (scratch.carvedAt(y)) carvedSink++;
                        }
                    }
                }
            }
            double msCave = (System.nanoTime() - t0) / 1e6 / CHUNKS;

            // rocky strata band: old per-block string-folded derive + per-block warp vs hoisted
            double msBandOld = 0;
            double msBandNew = 0;
            if (surface == PlanetSurface.SOLID_ROCKY) {
                long ns = com.modscreating.unlimitedspace.core.seed.Seeds.hash("us.rocky.strata");
                t0 = System.nanoTime();
                long acc = 0;
                for (int c = 0; c < CHUNKS; c++) {
                    int bx0 = baseX + c * 16;
                    for (int x = 0; x < 16; x++) {
                        for (int z = 0; z < 16; z++) {
                            int bx = bx0 + x;
                            int bz = baseZ + z;
                            int h = hs[c][x * 16 + z];
                            for (int y = MIN_Y; y <= h; y++) {
                                double warp = 2.2 * (com.modscreating.unlimitedspace.core.worldgen
                                        .terrain.GlobalTerrainFields.value01d(planetSeed + 0x51L,
                                        bx, bz, 1.0 / 280.0, 2) - 0.5);
                                double tilted = y + 0.050 * bx - 0.032 * bz + warp;
                                int band = (int) Math.floor(tilted / 6.0);
                                long hh = com.modscreating.unlimitedspace.core.seed.Seeds.derive(
                                        planetSeed, "us.rocky.strata", band);
                                acc += (int) (com.modscreating.unlimitedspace.core.seed.Seeds
                                        .fraction(hh, 1L) * 11);
                            }
                        }
                    }
                }
                msBandOld = (System.nanoTime() - t0) / 1e6 / CHUNKS;
                t0 = System.nanoTime();
                for (int c = 0; c < CHUNKS; c++) {
                    int bx0 = baseX + c * 16;
                    for (int x = 0; x < 16; x++) {
                        for (int z = 0; z < 16; z++) {
                            int bx = bx0 + x;
                            int bz = baseZ + z;
                            int h = hs[c][x * 16 + z];
                            double base = 0.050 * bx - 0.032 * bz + 2.2 * (
                                    com.modscreating.unlimitedspace.core.worldgen.terrain
                                            .GlobalTerrainFields.value01d(planetSeed + 0x51L,
                                                    bx, bz, 1.0 / 280.0, 2) - 0.5);
                            int lastBand = Integer.MIN_VALUE;
                            int idx = 0;
                            for (int y = MIN_Y; y <= h; y++) {
                                int band = (int) Math.floor((y + base) / 6.0);
                                if (band != lastBand) {
                                    lastBand = band;
                                    long hh = com.modscreating.unlimitedspace.core.seed.Seeds
                                            .derive1(planetSeed, ns, band);
                                    idx = (int) (com.modscreating.unlimitedspace.core.seed.Seeds
                                            .fraction(hh, 1L) * 11);
                                }
                                acc += idx;
                            }
                        }
                    }
                }
                msBandNew = (System.nanoTime() - t0) / 1e6 / CHUNKS;
                if (acc == Long.MIN_VALUE) sb.append("");
            }
            double bandOld = msBandOld;
            double bandNew = msBandNew;
            // BEFORE = the old column loop (surfaceHeight + V3 sample + strata band per block) plus
            // the old feature hydrology pass (a SECOND full V3 sample + surfaceHeight per column).
            double before = msHeight + msV3 + msExposure + bandOld + (msV3 + msHeight);
            // AFTER = one V3 sample per column + cave grid/carve + hoisted band; feature hydrology
            // reads the cached masks/heights (O(1), ~0).
            double after = msV3 + msExposure + msCave + bandNew;
            sb.append(String.format(Locale.ROOT,
                    "timing: %s %s surface=%s surfaceHeight=%.3f v3Column=%.3f landformExposure=%.3f "
                            + "bandOld=%.3f bandNew=%.3f cave=%.3f beforeColumnPath=%.3f "
                            + "afterColumnPath=%.3f (sink=%.0f)%n",
                    e.type, e.planet.id().code(), surface, msHeight, msV3, msExposure, bandOld,
                    bandNew, msCave, before, after, sink + carvedSink));
        }
    }

    private static void warm(TerrainShaper shaper, V3ColumnSampler sampler, CaveField.Scratch scratch,
                             WorldgenColumnSample col, long planetSeed, PlanetSurface surface,
                             int bx0, int bz0) {
        int[] hs = new int[256];
        int i = 0;
        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                hs[i] = shaper.surfaceHeight(bx0 + x, bz0 + z);
                sampler.sampleColumn(bx0 + x, bz0 + z, col);
                shaper.landformExposure(bx0 + x, bz0 + z);
                i++;
            }
        }
        scratch.prepare(planetSeed, surface, bx0, bz0, MIN_Y, MAX_Y);
        i = 0;
        for (int lx = 0; lx < 16; lx++) {
            for (int lz = 0; lz < 16; lz++) {
                int h = hs[i++];
                scratch.beginColumn(lx, lz, bx0 + lx, bz0 + lz, h);
                for (int y = MIN_Y + CaveField.FLOOR_MARGIN; y <= h; y++) scratch.carvedAt(y);
            }
        }
    }
}
