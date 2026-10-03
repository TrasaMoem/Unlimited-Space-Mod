package com.modscreating.unlimitedspace.core.worldgen;

import com.modscreating.unlimitedspace.core.galaxy.Galaxy;
import com.modscreating.unlimitedspace.core.planets.PlanetSurface;
import com.modscreating.unlimitedspace.core.worldgen.biome.V3ColumnSampler;
import com.modscreating.unlimitedspace.core.worldgen.biome.WorldgenColumnSample;
import com.modscreating.unlimitedspace.core.worldgen.materials.MaterialRole;
import com.modscreating.unlimitedspace.core.worldgen.materials.MaterialSemanticFamily;
import com.modscreating.unlimitedspace.core.worldgen.materials.MaterialSemantics;
import com.modscreating.unlimitedspace.core.worldgen.materials.MaterialVariantField;
import com.modscreating.unlimitedspace.core.worldgen.materials.PlanetMaterial;
import com.modscreating.unlimitedspace.core.worldgen.relief.PlanetReliefProfile;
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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

/**
 * ACT-F MEASUREMENT HARNESS вЂ” dune identity scope.
 *
 * <p>Every number is produced by THIS code against the CURRENT tree. Producer / consumer /
 * final-block-effect are labelled separately: a relief share is a PRODUCER number, a role or
 * category share is a CONSUMER number, and only the block histogram is a FINAL-BLOCK-EFFECT.
 */
@Tag("audit")
class ActFDuneIdentity {

    static final long SEED = 0L;
    static final int GRID = 100;
    static final int STEP = 160;

    /** The named worlds of F0a, plus two per family. */
    static final int[][] NAMED = {{2, 0}, {1, 0}, {0, 1}};

    private static final List<String> LINES = new ArrayList<>();

    private static void out(String s) {
        LINES.add(s);
        System.out.println("[ACTF] " + s);
    }

    private static String label() {
        return System.getProperty("actf.label",
                System.getenv().getOrDefault("ACTF_LABEL", "before"));
    }

    private static void flush(String section) throws IOException {
        File dir = new File("docs", "diag");
        Files.createDirectories(dir.toPath());
        File f = new File(dir, "actf-" + label() + "-" + section + ".txt");
        Files.write(f.toPath(), LINES, StandardCharsets.UTF_8);
        System.out.println("[ACTF] WRITTEN " + f.getAbsolutePath());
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

    /** The first N real worlds of a surface class, in canonical order. */
    private static List<PlanetWorldgenProfile> family(PlanetSurface surface, int n) {
        List<PlanetWorldgenProfile> out = new ArrayList<>();
        Galaxy g = com.modscreating.unlimitedspace.core.galaxy.Galaxy.from(SEED);
        for (int system = 0; system < 48 && out.size() < n; system++) {
            if (!g.exists(system)) {
                continue;
            }
            var sys = g.getStarSystem(g.systemId(system));
            for (var obj : sys.canonicalCelestialObjects()) {
                if (out.size() >= n) {
                    break;
                }
                if (obj.kind() != com.modscreating.unlimitedspace.core.galaxy.ObjectKind.PLANET) {
                    continue;
                }
                PlanetWorldgenProfile p = PlanetWorldgenProfile.from(obj.planet().id(), SEED);
                if (p.geology() == null || p.geology().physical() == null) {
                    continue;
                }
                if (p.properties().surface() != surface) {
                    continue;
                }
                out.add(p);
            }
        }
        return out;
    }
// ------------------------------------------------------------------ F0a

    /**
     * F0a вЂ” the dune identity scope on real worlds.
     *
     * <p>PRODUCER: duneWeight, share of |duneRelief| &gt; 3.0.
     * CONSUMER: the SEDIMENT role and WHICH roleAt branch elected it, the SANDY share.
     * FINAL-BLOCK-EFFECT: the block histogram and largestComponentShare.
     */
    @Test
    void f0a_duneIdentityScope() throws IOException {
        LINES.clear();
        out("### ACT-F F0a DUNE IDENTITY SCOPE (measured, label=" + label() + ")");
        out("grid " + GRID + "x" + GRID + " step " + STEP + "  seed " + SEED);
        List<PlanetWorldgenProfile> worlds = new ArrayList<>();
        for (int[] w : NAMED) {
            PlanetWorldgenProfile p = ActCRealWorlds.profileOf(w[0], w[1], SEED);
            if (!worlds.contains(p)) {
                worlds.add(p);
            }
        }
        for (PlanetSurface s : new PlanetSurface[]{PlanetSurface.SOLID_VOLCANIC,
                PlanetSurface.SOLID_ROCKY, PlanetSurface.SOLID_ICE, PlanetSurface.SOLID_DESERT}) {
            for (PlanetWorldgenProfile p : family(s, 2)) {
                if (!worlds.contains(p)) {
                    worlds.add(p);
                }
            }
        }
        for (PlanetWorldgenProfile p : worlds) {
            scanWorld(p);
        }
        flush("F0a");
    }
    private static void scanWorld(PlanetWorldgenProfile p) {
        V3ColumnSampler sampler = ActCRealWorlds.samplerFor(p);
        if (sampler == null) {
            out(key(p) + "  sampler == null -> NOT MEASURED");
            return;
        }
        MaterialVariantField[] tables = ActCRealWorlds.tablesFor(p);
        TerrainShaper sh = TerrainShaper.create(null, p.planetSeed(), p.geology().physical(),
                p.geology().provinces(), p.geology().terrainSignature(), p.baseHeight(),
                p.amplitude(), null, p.geology().geography(), p.geology().climate());
        var w = sh == null ? null : sh.character().weights();
        int n = GRID * GRID;
        int half = GRID / 2;
        int duneGt3 = 0, duneNonZero = 0, sandy = 0, sedimentRole = 0;
        // SEDIMENT branch attribution, replaying roleAt's own predicates in its own order.
        int sedByDuneBody = 0, sedByDuneWeight = 0, sedByLake = 0, sedByRiver = 0;
        Map<String, Integer> roles = new TreeMap<>();
        Map<String, Integer> blocks = new TreeMap<>();
        int[] variant = new int[n];
        WorldgenColumnSample col = new WorldgenColumnSample();
        for (int iz = 0; iz < GRID; iz++) {
            for (int ix = 0; ix < GRID; ix++) {
                int x = (ix - half) * STEP;
                int z = (iz - half) * STEP;
                sampler.sampleColumn(x, z, col);
                if (col.duneRelief != 0.0) {
                    duneNonZero++;
                }
                if (Math.abs(col.duneRelief) > 3.0) {
                    duneGt3++;
                }
                if (col.surfaceCategory == SurfaceCategory.SANDY) {
                    sandy++;
                }
                MaterialRole role = col.materialRole;
                roles.merge(role == null ? "(none)" : role.name(), 1, Integer::sum);
                if (role == MaterialRole.SEDIMENT) {
                    sedimentRole++;
                    // roleAt: |duneRelief|>3.0 OR (erg>0.5 && humidity<0.35), then water.
                    // ACT-F: `erg` is the IDENTITY-SCALED weight; the raw one is printed beside it
                    // so a before/after diff shows which branch actually moved.
                    double erg = w == null ? 0.0 : com.modscreating.unlimitedspace.core.worldgen
                            .materials.MaterialSemantics.ergWeight(w.duneWeight(),
                                    p.properties().surface());
                    if (Math.abs(col.duneRelief) > 3.0) {
                        sedByDuneBody++;
                    } else if (erg > 0.5 && col.humidity01 < 0.35) {
                        sedByDuneWeight++;
                    } else if (col.lakeMask > 0.30) {
                        sedByLake++;
                    } else if (col.riverMask > 0.45) {
                        sedByRiver++;
                    }
                }
                int pIdx = iz * GRID + ix;
                MaterialVariantField field = role == null ? null : tables[role.ordinal()];
                int idx = field == null ? -1 : field.index(col, x, z);
                variant[pIdx] = idx + 1;
                if (idx >= 0) {
                    blocks.merge(field.at(idx).id(), 1, Integer::sum);
                }
            }
        }
        List<Integer> areas = MaterialPreviewChannels.connectedComponents(variant, GRID);
        int total = 0;
        for (int a : areas) {
            total += a;
        }
        double largest = total == 0 ? 0.0 : areas.get(0) / (double) total;
        out("");
        out("== " + key(p) + "  surface=" + p.properties().surface()
                + "  type=" + p.properties().type()
                + "  amplitude=" + f(p.amplitude()));
        out("   PRODUCER duneWeight=" + f(w == null ? 0 : w.duneWeight())
                + "  ergWeight(identity-scaled)=" + f(w == null ? 0
                : com.modscreating.unlimitedspace.core.worldgen.materials.MaterialSemantics
                .ergWeight(w.duneWeight(), p.properties().surface()))
                + "  aridWeight=" + f(w == null ? 0 : w.aridWeight())
                + "  sedimentWeight=" + f(w == null ? 0 : w.sedimentWeight()));
        out("   PRODUCER |duneRelief|>3.0 = " + duneGt3 + " (" + f(duneGt3 / (double) n) + ")"
                + "   duneRelief!=0 = " + duneNonZero + " (" + f(duneNonZero / (double) n) + ")");
        out("   CONSUMER SANDY = " + sandy + " (" + f(sandy / (double) n) + ")");
        out("   CONSUMER SEDIMENT role = " + sedimentRole + " (" + f(sedimentRole / (double) n) + ")");
        out("   CONSUMER SEDIMENT branches: duneBody=" + sedByDuneBody
                + "  duneWeight+humid=" + sedByDuneWeight
                + "  lakeMask=" + sedByLake + "  riverMask=" + sedByRiver
                + "  sum=" + (sedByDuneBody + sedByDuneWeight + sedByLake + sedByRiver));
        out("   CONSUMER roleShare = " + pct(roles, n));
        out("   FINAL blockShare = " + pct(blocks, n));
        out("   FINAL largestComponentShare = " + f(largest) + " (components=" + areas.size() + ")");
    }
// ------------------------------------------------------------------ F0c

    /** The synthetic VOLCANIC-2 world of MaterialSemanticDistributionTest, mirrored exactly. */
    private static final String V2_NAME = "volcanic-2";
    private static final long V2_SEED = 0x38E200L + 1 * 7919L;
    private static final int V2_N = 6000;

    private static com.modscreating.unlimitedspace.core.worldgen.profile.PlanetPhysicalProfile
            volcanic2Profile() {
        return new com.modscreating.unlimitedspace.core.worldgen.profile.PlanetPhysicalProfile(
                0.80, null, 0.20, 0.6, null, 0.08, 0.04, 0.5, 0.75, 0.80, 0.60, 0.45, 0.2, 0.4,
                0.3, 0.08, 0.35, 0.1, 0.2, 0.5, 0.5, null, PlanetSurface.SOLID_VOLCANIC);
    }
    /**
     * F0c вЂ” on synthetic volcanic-2: the role histogram on each half of volcanicIntensity, and the
     * role that actually produces van.stone[ROCK].
     *
     * <p>The confirmation test for the chain {@code volcanicRelief -> rockExposure >= 1.0 ->
     * MOUNTAIN -> isRockFamily(ROCK) -> van.stone} is direct: it counts, per half, how many columns
     * elected MOUNTAIN, how many saturated rockExposure, and how many resolved van.stone IN the
     * MOUNTAIN role. If the chain holds, all three must rise together toward the high half.
     */
    @Test
    void f0c_volcanic2RoleHistogramAndStonePath() throws IOException {
        LINES.clear();
        out("### ACT-F F0c VOLCANIC-2 ROLE / TIER PATH (measured, label=" + label() + ")");
        out("world=" + V2_NAME + "  seed=0x" + Long.toHexString(V2_SEED)
                + "  columns=" + V2_N);
        var phys = volcanic2Profile();
        MaterialVariantField[] tables = new MaterialVariantField[MaterialRole.values().length];
        for (MaterialRole role : MaterialRole.values()) {
            tables[role.ordinal()] = MaterialVariantField.forRole(phys, role, V2_SEED, null);
        }
        V3ColumnSampler sampler = com.modscreating.unlimitedspace.tools.V3PreviewChannels
                .samplerFor(V2_SEED, phys,
                        com.modscreating.unlimitedspace.core.worldgen.relief.ReliefArchetype.PLATEAU);
        double[] sig = new double[V2_N];
        double[] expo = new double[V2_N];
        String[] roleName = new String[V2_N];
        String[] blockId = new String[V2_N];
        WorldgenColumnSample col = new WorldgenColumnSample();
        for (int k = 0; k < V2_N; k++) {
            int x = (int) ((k * 397L) % 9000L) - 4500;
            int z = (int) ((k * 641L) % 9000L) - 4500;
            sampler.sampleColumn(x, z, col);
            sig[k] = col.volcanicIntensity;
            expo[k] = com.modscreating.unlimitedspace.core.worldgen.materials.SurfaceMaterialField
                    .rockExposure(col);
            roleName[k] = col.materialRole == null ? "(none)" : col.materialRole.name();
            MaterialVariantField field = col.materialRole == null
                    ? null : tables[col.materialRole.ordinal()];
            PlanetMaterial mat = field == null ? null : field.variant(col, x, z);
            blockId[k] = mat == null ? "(none)" : mat.id();
        }
        double[] sorted = sig.clone();
        java.util.Arrays.sort(sorted);
        double median = sorted[sorted.length / 2];
        Map<String, Integer> lowRoles = new TreeMap<>();
        Map<String, Integer> highRoles = new TreeMap<>();
        Map<String, Integer> lowBlocks = new TreeMap<>();
        Map<String, Integer> highBlocks = new TreeMap<>();
        int lowN = 0, highN = 0, lowExp = 0, highExp = 0;
        int lowStone = 0, highStone = 0;
        for (int k = 0; k < V2_N; k++) {
            if (sig[k] >= median) {
                highN++;
                highRoles.merge(roleName[k], 1, Integer::sum);
                highBlocks.merge(blockId[k], 1, Integer::sum);
                if (expo[k] >= 1.0) {
                    highExp++;
                }
                if ("van.stone".equals(blockId[k])) {
                    highStone++;
                }
            } else {
                lowN++;
                lowRoles.merge(roleName[k], 1, Integer::sum);
                lowBlocks.merge(blockId[k], 1, Integer::sum);
                if (expo[k] >= 1.0) {
                    lowExp++;
                }
                if ("van.stone".equals(blockId[k])) {
                    lowStone++;
                }
            }
        }
        out("   median(volcanicIntensity)=" + f(median));
        out("   LOW  n=" + lowN + "  rockExposure>=1.0 = " + lowExp
                + " (" + f(lowExp / (double) Math.max(1, lowN)) + ")  van.stone=" + lowStone);
        out("   HIGH n=" + highN + "  rockExposure>=1.0 = " + highExp
                + " (" + f(highExp / (double) Math.max(1, highN)) + ")  van.stone=" + highStone);
        out("   LOW  roleShare = " + pct(lowRoles, lowN));
        out("   HIGH roleShare = " + pct(highRoles, highN));
        out("   LOW  blockShare = " + pct(lowBlocks, lowN));
        out("   HIGH blockShare = " + pct(highBlocks, highN));
        flush("F0c");
    }
    /**
     * F0d вЂ” the REAL hill numbers for FLAT and HILLY: the archetype share, the clamped share the
     * composer actually uses, and the resulting amplitude at a fixed A.
     */
    @Test
    void f0d_flatVersusHillyHillShares() throws IOException {
        LINES.clear();
        out("### ACT-F F0d FLAT vs HILLY HILL SHARE (measured, label=" + label() + ")");
        out("erasure sweep 0.0..1.0; hillMultiplier taken as 1.0 (neutral macro site)");
        out("HILL_SHARE_MIN=" + PlanetReliefProfile.HILL_SHARE_MIN
                + "  HILL_SHARE_MAX=" + PlanetReliefProfile.HILL_SHARE_MAX);
        var flat = com.modscreating.unlimitedspace.core.worldgen.relief.ReliefArchetype.FLAT;
        var hilly = com.modscreating.unlimitedspace.core.worldgen.relief.ReliefArchetype.HILLY;
        for (var arch : new com.modscreating.unlimitedspace.core.worldgen.relief.ReliefArchetype[]{
                flat, hilly}) {
            double coverage = arch.mountainCoverage();
            out("");
            out("== " + arch.name() + "  hillAmplitude()=" + f(arch.hillAmplitude())
                    + "  mountainCoverage=" + f(coverage));
            out(String.format(Locale.ROOT, "   %-6s %-10s %-11s %-11s %-11s",
                    "ero", "rawShare", "clamped", "hillAmp@20", "term@20"));
            for (double ero : new double[]{0.0, 0.2, 0.45, 0.6, 1.0}) {
                PlanetReliefProfile rp = new PlanetReliefProfile(arch, coverage, 11L);
                double clamped = rp.hillAmplitudeShare(ero);
                if (clamped < PlanetReliefProfile.HILL_SHARE_MIN) {
                    clamped = PlanetReliefProfile.HILL_SHARE_MIN;
                } else if (clamped > PlanetReliefProfile.HILL_SHARE_MAX) {
                    clamped = PlanetReliefProfile.HILL_SHARE_MAX;
                }
                double hillAmp = 20.0 * clamped;
                double hills01 = Math.max(0.0, Math.min(1.0, (clamped
                        - PlanetReliefProfile.HILL_SHARE_MIN)
                        / (PlanetReliefProfile.HILL_SHARE_MAX - PlanetReliefProfile.HILL_SHARE_MIN)));
                out(String.format(Locale.ROOT, "   %-6.2f %-10.4f %-11.4f %-11.4f %-11.4f",
                        ero, rp.hillAmplitudeShare(ero), clamped, hillAmp,
                        2.0 * hillAmp * (0.15 + 0.85 * hills01)));
            }
        }
        flush("F0d");
    }
// ------------------------------------------------------------------ F0b

    /**
     * F0b вЂ” the dune-relief share on 5 ICE and 5 VOLCANIC real worlds, measured here rather than
     * quoted from an old artefact.
     */
    @Test
    void f0b_duneReliefShareOnIceAndVolcanic() throws IOException {
        LINES.clear();
        out("### ACT-F F0b DUNE RELIEF SHARE, ICE + VOLCANIC (measured, label=" + label() + ")");
        out("grid " + GRID + "x" + GRID + " step " + STEP + "  seed " + SEED);
        out("duneReliefShare = share of columns with duneRelief != 0");
        for (PlanetSurface s : new PlanetSurface[]{
                PlanetSurface.SOLID_ICE, PlanetSurface.SOLID_VOLCANIC}) {
            out("");
            out("== " + s);
            for (PlanetWorldgenProfile p : family(s, 5)) {
                V3ColumnSampler sampler = ActCRealWorlds.samplerFor(p);
                if (sampler == null) {
                    out("   " + key(p) + "  sampler == null -> NOT MEASURED");
                    continue;
                }
                int n = GRID * GRID;
                int half = GRID / 2;
                int nonZero = 0, gt3 = 0;
                WorldgenColumnSample col = new WorldgenColumnSample();
                for (int iz = 0; iz < GRID; iz++) {
                    for (int ix = 0; ix < GRID; ix++) {
                        sampler.sampleColumn((ix - half) * STEP, (iz - half) * STEP, col);
                        if (col.duneRelief != 0.0) {
                            nonZero++;
                        }
                        if (Math.abs(col.duneRelief) > 3.0) {
                            gt3++;
                        }
                    }
                }
                out("   " + key(p) + "  duneReliefShare=" + f(nonZero / (double) n)
                        + "  |duneRelief|>3.0=" + f(gt3 / (double) n));
            }
        }
        flush("F0b");
    }
//__NEXT__
}
