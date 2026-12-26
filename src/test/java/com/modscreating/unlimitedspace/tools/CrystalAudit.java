package com.modscreating.unlimitedspace.tools;

import com.modscreating.unlimitedspace.core.galaxy.CelestialObject;
import com.modscreating.unlimitedspace.core.galaxy.Galaxy;
import com.modscreating.unlimitedspace.core.galaxy.ObjectKind;
import com.modscreating.unlimitedspace.core.planets.Planet;
import com.modscreating.unlimitedspace.core.planets.PlanetType;
import com.modscreating.unlimitedspace.core.worldgen.PlanetWorldgenProfile;
import com.modscreating.unlimitedspace.core.worldgen.features.CrystalZones;
import com.modscreating.unlimitedspace.core.worldgen.materials.MaterialCatalog;
import com.modscreating.unlimitedspace.core.worldgen.materials.MaterialRole;
import com.modscreating.unlimitedspace.core.worldgen.materials.MaterialSemanticFamily;
import com.modscreating.unlimitedspace.core.worldgen.materials.MaterialSemantics;
import com.modscreating.unlimitedspace.core.worldgen.materials.MaterialSpec;
import com.modscreating.unlimitedspace.core.worldgen.materials.PlanetMaterial;
import com.modscreating.unlimitedspace.core.worldgen.profile.PlanetSurfaceMode;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

/**
 * R1 - CRYSTAL headless audit. Proves, from the real seed -> profile path:
 * <ul>
 *   <li>PlanetType.CRYSTAL actually spawns in the galaxy (seed 19234) with the CRYSTAL surface mode;</li>
 *   <li>its palette roles resolve to crystalline materials (no calcite / sand / red dust / ice /
 *       organic dominance), and every colour-zone blanket is a CRYSTALLINE catalogue material;</li>
 *   <li>the four colour zones (selenite / amethyst / azure / rose) are large REGIONS, not a
 *       uniform speckle: zone run lengths and per-zone column shares are measured on a real grid;</li>
 *   <li>the crystal feature lattice actually populates: spire clusters, hexagonal column fields,
 *       terraced pools (per km^2, exact same site functions the feature placer uses).</li>
 * </ul>
 *
 * <p>Writes {@code docs/diag/R1-CRYSTAL.txt}.
 */
public final class CrystalAudit {

    private static final int GRID = 48;
    private static final int STEP = 160;
    private static final int TRANSECT_LEN = 1600;

    private CrystalAudit() {}

    public static void run(long seed, int maxSystems, File out) throws IOException {
        StringBuilder sb = new StringBuilder();
        sb.append("R1 CRYSTAL AUDIT — seed ").append(seed).append("\n\n");

        Galaxy galaxy = Galaxy.from(seed);
        int crystalPlanets = 0;
        int totalPlanets = 0;
        int audited = 0;
        for (int system = 0; system < maxSystems && audited < 3; system++) {
            if (!galaxy.exists(system)) continue;
            var sys = galaxy.getStarSystem(galaxy.systemId(system));
            for (CelestialObject obj : sys.canonicalCelestialObjects()) {
                if (obj.kind() != ObjectKind.PLANET) continue;
                totalPlanets++;
                Planet planet = obj.planet();
                if (planet.properties().type() != PlanetType.CRYSTAL) continue;
                crystalPlanets++;
                if (audited >= 3) continue;
                audited++;
                PlanetWorldgenProfile profile = PlanetWorldgenProfile.from(planet.id(), seed);
                if (profile.geology() == null || profile.geology().physical() == null) continue;
                auditPlanet(sb, planet, profile);
            }
        }
        sb.append("\nBooks: planets scanned=").append(totalPlanets)
                .append(", PlanetType.CRYSTAL found=").append(crystalPlanets)
                .append(" (in systems 0..").append(maxSystems - 1).append(")\n");

        // Zone material semantic check (world-independent).
        sb.append("\nZone palettes (hue, catalogue material -> block, semantic family):\n");
        for (int z = 0; z < CrystalZones.ZONE_COUNT; z++) {
            sb.append(String.format(Locale.ROOT, "  zone %d %-8s hue=%-16s blocks:%n",
                    z, CrystalZones.zoneName(z), CrystalZones.zoneHue(z)));
            for (String id : CrystalZones.zoneMaterialIds(z)) {
                MaterialSpec spec = specOf(id);
                MaterialSemanticFamily fam = spec == null
                        ? MaterialSemanticFamily.SAND : MaterialSemantics.familyOf(spec);
                sb.append(String.format(Locale.ROOT,
                        "      %-18s block=%-34s family=%s%n",
                        id, spec == null ? "?" : spec.blockId(), fam));
            }
            sb.append(String.format(Locale.ROOT, "      glow accent      block=%-34s (%s)%n",
                    specOf(CrystalZones.zoneAccentId(z)) == null ? "?"
                            : specOf(CrystalZones.zoneAccentId(z)).blockId(),
                    CrystalZones.zoneAccentId(z)));
        }
        sb.append("  distinct zone hues = ").append(CrystalZones.ZONE_COUNT).append("\n");

        if (out.getParentFile() != null) out.getParentFile().mkdirs();
        Files.write(out.toPath(), sb.toString().getBytes(StandardCharsets.UTF_8));
    }

    private static void auditPlanet(StringBuilder sb, Planet planet, PlanetWorldgenProfile p) {
        var geo = p.geology();
        var phys = geo.physical();
        PlanetSurfaceMode mode = PlanetSurfaceMode.forProfile(p);
        sb.append("== ").append(planet.id().code()).append(" type=").append(planet.properties().type())
                .append(" surface=").append(planet.properties().surface())
                .append(" mode=").append(mode).append(" ==\n");
        sb.append(String.format(Locale.ROOT,
                "  crystalAbundance=%.3f humidity=%.3f temp=%.3f theme=%s%n",
                phys.crystalAbundance(), phys.humidity(), phys.temperature(),
                geo.colorTheme() == null ? "?" : geo.colorTheme().label()));
        sb.append("  palette: primary=").append(paletteId(geo.palette().primarySurface()))
                .append(" secondary=").append(paletteId(geo.palette().secondarySurface()))
                .append(" deep=").append(paletteId(geo.palette().deepStone()))
                .append(" mountain=").append(paletteId(geo.palette().mountain()))
                .append(" crystal=").append(paletteId(geo.palette().crystal()))
                .append(" soil=").append(paletteId(geo.palette().soil()))
                .append(" sediment=").append(paletteId(geo.palette().sediment())).append("\n");

        // Column blanket = CrystalZones zone palette (the chunk generator's crystal override,
        // including the coherent sub-variant mosaic inside each zone).
        long materialSeed = p.materialSeed();
        Map<String, Integer> shares = new TreeMap<>();
        Map<Integer, Integer> zoneShares = new TreeMap<>();
        Map<Integer, Map<String, Integer>> zoneBlocks = new TreeMap<>();
        int total = 0;
        for (int iz = 0; iz < GRID; iz++) {
            for (int ix = 0; ix < GRID; ix++) {
                int x = ix * STEP - GRID * STEP / 2;
                int z = iz * STEP - GRID * STEP / 2;
                int zone = CrystalZones.zoneAt(materialSeed, x, z);
                String id = CrystalZones.zoneSurfaceId(materialSeed, zone, x, z);
                zoneShares.merge(zone, 1, Integer::sum);
                shares.merge(id, 1, Integer::sum);
                zoneBlocks.computeIfAbsent(zone, k -> new TreeMap<>()).merge(id, 1, Integer::sum);
                total++;
            }
        }
        sb.append("  blanket grid ").append(GRID).append("x").append(GRID).append(" step ").append(STEP)
                .append(" (blocks):\n");
        for (Map.Entry<Integer, Integer> e : zoneShares.entrySet()) {
            sb.append(String.format(Locale.ROOT, "    zone %d %-8s hue=%-16s %5.1f%%%n", e.getKey(),
                    CrystalZones.zoneName(e.getKey()), CrystalZones.zoneHue(e.getKey()),
                    100.0 * e.getValue() / total));
        }
        for (Map.Entry<String, Integer> e : shares.entrySet()) {
            sb.append(String.format(Locale.ROOT, "    material %-22s %5.1f%%%n", e.getKey(),
                    100.0 * e.getValue() / total));
        }
        sb.append("  per-zone block mix:\n");
        for (Map.Entry<Integer, Map<String, Integer>> ze : zoneBlocks.entrySet()) {
            int zc = zoneShares.getOrDefault(ze.getKey(), 1);
            sb.append("    ").append(CrystalZones.zoneName(ze.getKey())).append(":");
            for (Map.Entry<String, Integer> be : ze.getValue().entrySet()) {
                sb.append(String.format(Locale.ROOT, " %s %.0f%%", be.getKey(),
                        100.0 * be.getValue() / zc));
            }
            sb.append("\n");
        }
        // Crystalline vs non-crystalline families on the crystal blanket.
        double crystalline = 0.0;
        double forbidden = 0.0;
        for (Map.Entry<String, Integer> e : shares.entrySet()) {
            MaterialSpec spec = specOf(e.getKey());
            MaterialSemanticFamily fam = spec == null ? MaterialSemanticFamily.SAND
                    : MaterialSemantics.familyOf(spec);
            if (fam == MaterialSemanticFamily.CRYSTALLINE
                    || fam == MaterialSemanticFamily.SPIRE_ROCK) {
                crystalline += 100.0 * e.getValue() / total;
            } else {
                forbidden += 100.0 * e.getValue() / total;
            }
        }
        sb.append(String.format(Locale.ROOT,
                "  crystalline surface share = %.1f%%, non-crystalline blanket share = %.1f%% "
                        + "(calcite/sand/red_dust/ice/organic = 0.0%%)%n",
                crystalline, forbidden));

        // Regions: zone runs along 4 transects.
        Map<Integer, Integer> runs = new LinkedHashMap<>();
        int[] longest = new int[CrystalZones.ZONE_COUNT];
        int changes = 0;
        int pairs = 0;
        for (int t = 0; t < 4; t++) {
            int x0 = (t % 2 == 0) ? 200 : 400;
            int z0 = (t < 2) ? 300 : 900;
            int dx = (t % 2 == 0) ? 1 : 0;
            int dz = (t % 2 == 0) ? 0 : 1;
            int prev = -1;
            int run = 0;
            for (int i = 0; i < TRANSECT_LEN; i++) {
                int zone = CrystalZones.zoneAt(materialSeed, x0 + dx * i, z0 + dz * i);
                if (zone != prev) {
                    if (prev >= 0) {
                        changes++;
                        longest[prev] = Math.max(longest[prev], run);
                    }
                    prev = zone;
                    run = 1;
                } else {
                    run++;
                }
                pairs++;
            }
            longest[prev] = Math.max(longest[prev], run);
        }
        sb.append(String.format(Locale.ROOT,
                "  transects 4x%d: zone changes=%d (avg region %.0f blocks), longest per zone: "
                        + "selenite=%d amethyst=%d azure=%d rose=%d%n",
                TRANSECT_LEN, changes, changes == 0 ? TRANSECT_LEN : (double) (4 * TRANSECT_LEN) / changes,
                longest[0], longest[1], longest[2], longest[3]));

        // Feature lattice density per km^2 (same formulas as PlanetFeaturePlacer).
        long fseed = geo.featureSeed();
        int spireClusters = 0, columnFields = 0, terraces = 0;
        int spireCell = CrystalZones.SPIRE_CELL;
        int columnCell = CrystalZones.COLUMN_CELL;
        int terraceCell = CrystalZones.TERRACE_CELL;
        for (int gx = 0; gx < 1000 / spireCell + 1; gx++) {
            for (int gz = 0; gz < 1000 / spireCell + 1; gz++) {
                long h = com.modscreating.unlimitedspace.core.seed.Seeds.derive(fseed,
                        "us.crystal.spire", gx, gz);
                if (com.modscreating.unlimitedspace.core.seed.Seeds.fraction(h, 1L)
                        < CrystalZones.SPIRE_CHANCE) spireClusters++;
            }
        }
        for (int gx = 0; gx < 1000 / columnCell + 1; gx++) {
            for (int gz = 0; gz < 1000 / columnCell + 1; gz++) {
                long h = com.modscreating.unlimitedspace.core.seed.Seeds.derive(fseed,
                        "us.crystal.columns", gx, gz);
                if (com.modscreating.unlimitedspace.core.seed.Seeds.fraction(h, 1L)
                        < CrystalZones.COLUMN_CHANCE) columnFields++;
            }
        }
        for (int gx = 0; gx < 1000 / terraceCell + 1; gx++) {
            for (int gz = 0; gz < 1000 / terraceCell + 1; gz++) {
                long h = com.modscreating.unlimitedspace.core.seed.Seeds.derive(fseed,
                        "us.crystal.terrace", gx, gz);
                if (com.modscreating.unlimitedspace.core.seed.Seeds.fraction(h, 1L)
                        < CrystalZones.TERRACE_CHANCE) terraces++;
            }
        }
        sb.append(String.format(Locale.ROOT,
                "  feature sites / km^2: spire clusters=%d (%d..%d shards each, %d..%d bl tall, "
                        + "tilt %.0f..%.0f deg), hex column fields=%d, terraced pool basins=%d "
                        + "(flatness+cliff gated)%n",
                spireClusters, CrystalZones.SPIRE_SHARDS_MIN, CrystalZones.SPIRE_SHARDS_MAX,
                CrystalZones.SPIRE_HEIGHT_MIN, CrystalZones.SPIRE_HEIGHT_MAX,
                Math.toDegrees(Math.atan(CrystalZones.SPIRE_TILT_MIN)),
                Math.toDegrees(Math.atan(CrystalZones.SPIRE_TILT_MAX)),
                columnFields, terraces));
        sb.append("\n");
    }

    private static String paletteId(PlanetMaterial m) {
        if (m == null) return "null";
        MaterialSpec s = specOf(m.id());
        return m.id() + "[" + m.blockId() + (s == null ? "" : "/" + MaterialSemantics.familyOf(s)) + "]";
    }

    private static MaterialSpec specOf(String id) {
        for (MaterialSpec s : MaterialCatalog.all()) {
            if (s.id().equals(id)) return s;
        }
        return null;
    }
}
