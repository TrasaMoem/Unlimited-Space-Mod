package com.modscreating.unlimitedspace.tools;

import com.modscreating.unlimitedspace.core.galaxy.CelestialObject;
import com.modscreating.unlimitedspace.core.galaxy.Galaxy;
import com.modscreating.unlimitedspace.core.galaxy.ObjectKind;
import com.modscreating.unlimitedspace.core.planets.Planet;
import com.modscreating.unlimitedspace.core.planets.PlanetSurface;
import com.modscreating.unlimitedspace.core.planets.PlanetType;
import com.modscreating.unlimitedspace.core.worldgen.PlanetWaterProfile;
import com.modscreating.unlimitedspace.core.worldgen.PlanetWorldgenProfile;
import com.modscreating.unlimitedspace.core.worldgen.biome.V3ColumnSampler;
import com.modscreating.unlimitedspace.core.worldgen.biome.WorldgenColumnSample;
import com.modscreating.unlimitedspace.core.worldgen.materials.MaterialRole;
import com.modscreating.unlimitedspace.core.worldgen.materials.MaterialVariantField;
import com.modscreating.unlimitedspace.core.worldgen.materials.PlanetMaterial;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

/**
 * WG PASS G headless audit: ICED worlds sampled the way a player sees them (a 400x400 block
 * window every 4 blocks). Measures relief (P90-P10, mean slope, flat-cell share), surface
 * material shares, and local variety (16x16 monoculture patches, distinct blocks and entropy per
 * 32x32 patch).
 */
public final class IceAudit {

    /** Sample step in blocks inside the 400x400 window. */
    private static final int STEP = 4;
    /** Samples per side: 101 points = 400 blocks of span (last interval). */
    private static final int N = 101;
    private static final int WORLDS = 3;

    private IceAudit() {}

    public static void run(long seed, int maxSystems, File out) throws IOException {
        StringBuilder sb = new StringBuilder();
        sb.append("WG PASS G ICE AUDIT — seed ").append(seed).append(", 400x400 window @4b, ")
                .append("systems 0..").append(maxSystems - 1).append("\n\n");
        Galaxy galaxy = Galaxy.from(seed);
        int found = 0;
        for (int system = 0; system < maxSystems && found < WORLDS; system++) {
            if (!galaxy.exists(system)) continue;
            var sys = galaxy.getStarSystem(galaxy.systemId(system));
            for (CelestialObject obj : sys.canonicalCelestialObjects()) {
                if (obj.kind() != ObjectKind.PLANET) continue;
                Planet planet = obj.planet();
                if (planet.properties().type() != PlanetType.ICE) continue;
                if (found >= WORLDS) break;
                PlanetWorldgenProfile p = PlanetWorldgenProfile.from(planet.id(), seed);
                if (p.geology() == null || p.geology().physical() == null) continue;
                V3ColumnSampler sampler = FinalWorldgenPackage.samplerFor(p);
                if (sampler == null) continue;
                found++;
                auditWorld(sb, planet, p, sampler);
            }
        }
        sb.append("\nAudited iced worlds: ").append(found).append('\n');
        if (out.getParentFile() != null) out.getParentFile().mkdirs();
        Files.write(out.toPath(), sb.toString().getBytes(StandardCharsets.UTF_8));
    }

    private static void auditWorld(StringBuilder sb, Planet planet, PlanetWorldgenProfile p,
                                   V3ColumnSampler sampler) {
        var phys = p.geology().physical();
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
        int sea = PlanetWaterProfile.effectiveSea(coarse, surface, p.seaLevel(),
                p.properties().waterCoverage());
        MaterialVariantField[] tables = MaterialPreviewChannels.tablesFor(phys, p.materialSeed());

        int n = N * N;
        int[] height = new int[n];
        double[] slopeWide = new double[n];
        double[] elev = new double[n];
        String[] mat = new String[n];
        boolean[] land = new boolean[n];
        Map<String, Integer> blocks = new TreeMap<>();
        int landCount = 0;

        int half = (N - 1) / 2;
        for (int iz = 0; iz < N; iz++) {
            for (int ix = 0; ix < N; ix++) {
                int x = (ix - half) * STEP;
                int z = (iz - half) * STEP;
                int k = iz * N + ix;
                sampler.sampleColumn(x, z, col);
                height[k] = col.height;
                slopeWide[k] = col.slopeWide >= 0.0 ? col.slopeWide : col.slope;
                elev[k] = col.elevation01;
                land[k] = col.height > sea;
                if (!land[k] || col.materialRole == null) continue;
                landCount++;
                MaterialVariantField f = tables[col.materialRole.ordinal()];
                if (f == null) continue;
                int idx = f.index(col, x, z);
                if (idx < 0) continue;
                PlanetMaterial m = f.at(idx);
                String id = m.id();
                mat[k] = id;
                blocks.merge(id, 1, Integer::sum);
            }
        }

        // ---- relief over land columns ----
        int[] hs = new int[landCount];
        double[] sw = new double[landCount];
        int a = 0;
        int flat20 = 0, flat10 = 0, cliff = 0;
        for (int k = 0; k < n; k++) {
            if (!land[k]) continue;
            hs[a] = height[k];
            sw[a] = slopeWide[k];
            a++;
            if (slopeWide[k] < 0.20) flat20++;
            if (slopeWide[k] < 0.10) flat10++;
            if (slopeWide[k] >= 0.24) cliff++;
        }
        Arrays.sort(hs);
        Arrays.sort(sw);
        double slopeSum = 0;
        for (double s : sw) slopeSum += s;
        // height gradient measured at the 4-block sample step (blocks per block)
        double gradSum = 0;
        int gradN = 0;
        int steepPairs = 0;
        for (int iz = 0; iz < N; iz++) {
            for (int ix = 0; ix < N; ix++) {
                int k = iz * N + ix;
                if (!land[k]) continue;
                if (ix + 1 < N && land[k + 1]) {
                    double d = Math.abs(height[k + 1] - height[k]) / (double) STEP;
                    gradSum += d;
                    gradN++;
                    if (d >= 0.5) steepPairs++;
                }
                if (iz + 1 < N && land[k + N]) {
                    double d = Math.abs(height[k + N] - height[k]) / (double) STEP;
                    gradSum += d;
                    gradN++;
                    if (d >= 0.5) steepPairs++;
                }
            }
        }

        sb.append("== ").append(planet.id().code()).append(" type=")
                .append(planet.properties().type()).append(" surface=").append(surface)
                .append(" ==\n");
        sb.append(String.format(Locale.ROOT,
                "  relief400: A=%.1f base=%.0f land=%d/%d sea=%d hMin=%d hP10=%d hP50=%d hP90=%d hMax=%d P90P10=%d "
                        + "slopeMean=%.3f slopeP50=%.3f slopeP90=%.3f grad4=%.3f steepPairs=%.1f%% "
                        + "flat(<0.20)=%.1f%% flat(<0.10)=%.1f%% cliff(>=0.24)=%.1f%%%n",
                p.amplitude(), p.baseHeight(),
                landCount, n, sea, hs[0], hs[landCount / 10], hs[landCount / 2],
                hs[landCount * 9 / 10], hs[landCount - 1],
                hs[landCount * 9 / 10] - hs[landCount / 10],
                slopeSum / Math.max(1, landCount), sw[landCount / 2], sw[landCount * 9 / 10],
                gradSum / Math.max(1, gradN), 100.0 * steepPairs / Math.max(1, gradN),
                100.0 * flat20 / Math.max(1, landCount), 100.0 * flat10 / Math.max(1, landCount),
                100.0 * cliff / Math.max(1, landCount)));

        // ---- surface material shares ----
        double ld = Math.max(1, landCount);
        int snow = 0, snowLayer = 0, powder = 0, ice = 0, packed = 0, blue = 0, rock = 0;
        int iceFamily = 0;
        for (Map.Entry<String, Integer> e : blocks.entrySet()) {
            String id = e.getKey();
            int v = e.getValue();
            if (id.equals("van.snow")) snow += v;
            if (id.equals("van.snow_layer")) snowLayer += v;
            if (id.equals("van.powder_snow")) powder += v;
            if (id.equals("van.ice")) ice += v;
            if (id.equals("van.packed_ice")) packed += v;
            if (id.equals("van.blue_ice")) blue += v;
            if (id.equals("us.cryoclast") || id.equals("us.froststone")
                    || id.equals("van.deepslate")) rock += v;
        }
        iceFamily = snow + snowLayer + powder + ice + packed + blue;
        sb.append(String.format(Locale.ROOT,
                "  surface400: iceFamily=%.1f%% snow=%.1f%% snowLayer=%.1f%% powder=%.1f%% "
                        + "ice=%.1f%% packed=%.1f%% blue=%.1f%% rock=%.1f%% distinct=%d%n",
                100.0 * iceFamily / ld, 100.0 * snow / ld, 100.0 * snowLayer / ld,
                100.0 * powder / ld, 100.0 * ice / ld, 100.0 * packed / ld, 100.0 * blue / ld,
                100.0 * rock / ld, blocks.size()));

        // ---- terrain context per material (mean slope / mean elevation01) ----
        Map<String, double[]> ctx = new TreeMap<>();
        for (int k = 0; k < n; k++) {
            if (!land[k] || mat[k] == null) continue;
            double[] a2 = ctx.computeIfAbsent(mat[k], q -> new double[3]);
            a2[0] += slopeWide[k];
            a2[1] += elev[k];
            a2[2] += 1.0;
        }
        sb.append("  context400:");
        for (Map.Entry<String, double[]> e : ctx.entrySet()) {
            double[] v = e.getValue();
            if (v[2] < 20) continue;
            sb.append(String.format(Locale.ROOT, " %s(sw=%.3f,e=%.2f,n=%d)",
                    e.getKey(), v[0] / v[2], v[1] / v[2], (int) v[2]));
        }
        sb.append('\n');

        // ---- local variety: 16x16 (4x4 samples) and 32x32 (8x8 samples) patches ----
        int p16 = 0, mono16 = 0, p32 = 0, distinct32Sum = 0, distinct32Min = Integer.MAX_VALUE;
        double entropySum = 0;
        int powderPatches = 0;
        int size16 = 16 / STEP;
        int size32 = 32 / STEP;
        for (int pz = 0; pz + size32 <= N; pz += size32) {
            for (int px = 0; px + size32 <= N; px += size32) {
                Map<String, Integer> c32 = new TreeMap<>();
                int land32 = 0;
                for (int dz = 0; dz < size32; dz++) {
                    for (int dx = 0; dx < size32; dx++) {
                        int k = (pz + dz) * N + (px + dx);
                        if (!land[k] || mat[k] == null) continue;
                        land32++;
                        c32.merge(mat[k], 1, Integer::sum);
                    }
                }
                if (land32 < 48) continue;
                p32++;
                distinct32Sum += c32.size();
                distinct32Min = Math.min(distinct32Min, c32.size());
                double ent = 0;
                for (int v : c32.values()) {
                    double pr = v / (double) land32;
                    ent -= pr * (Math.log(pr) / Math.log(2.0));
                }
                entropySum += ent;
                if (c32.containsKey("van.powder_snow")) powderPatches++;
            }
        }
        for (int pz = 0; pz + size16 <= N; pz += size16) {
            for (int px = 0; px + size16 <= N; px += size16) {
                String first = null;
                int land16 = 0;
                boolean mono = true;
                for (int dz = 0; dz < size16; dz++) {
                    for (int dx = 0; dx < size16; dx++) {
                        int k = (pz + dz) * N + (px + dx);
                        if (!land[k] || mat[k] == null) continue;
                        land16++;
                        if (first == null) first = mat[k];
                        else if (!first.equals(mat[k])) mono = false;
                    }
                }
                if (land16 < 12) continue;
                p16++;
                if (mono) mono16++;
            }
        }
        sb.append(String.format(Locale.ROOT,
                "  local400: patches16=%d mono16=%.1f%% patches32=%d distinct32Mean=%.2f "
                        + "distinct32Min=%d entropy32Mean=%.2f bits powderPatches=%.1f%%%n",
                p16, 100.0 * mono16 / Math.max(1, p16), p32,
                distinct32Sum / (double) Math.max(1, p32),
                p32 == 0 ? 0 : distinct32Min, entropySum / Math.max(1, p32),
                100.0 * powderPatches / Math.max(1, p32)));
        sb.append('\n');
    }
}
