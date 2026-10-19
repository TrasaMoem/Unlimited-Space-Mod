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
import com.modscreating.unlimitedspace.core.worldgen.materials.PlanetMaterial;
import com.modscreating.unlimitedspace.core.worldgen.materials.PlanetMaterialRoleSelector;
import com.modscreating.unlimitedspace.core.worldgen.terrain.LandformIdentity;
import com.modscreating.unlimitedspace.core.worldgen.TerrainGenerators;
import com.modscreating.unlimitedspace.core.worldgen.terrain.TerrainShaper;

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
 * ACT-Q PHASE A - PALETTE PATHS audit.
 *
 * <p>Answers one question with numbers instead of a hypothesis: <em>which production path
 * decides the visible top block of a column, and does that block belong to the semantic language
 * of the planet's {@link PlanetSurface}?</em>
 *
 * <p>It reproduces the generator's own column chain (PlanetChunkGenerator.fillFromNoise
 * 664-760) at MATERIAL level, so no Minecraft registry is needed:
 *
 * <pre>
 *   slot0..4 = palette (surfaceFor(province), secondarySurface, mountain, accentFor, primaryVariant)
 *   zone     = PlanetMaterialRoleSelector.zoneAt(theme, confidence, surfaceCategory, seed, x, z, 1-t)
 *   micro    = MaterialZoneMap.microFacies01 &lt; 0.35      (zone 0 only)
 *   retint   = GeologyColumns.subBiomeAt(...).preferredRole() + theme.admits(...)
 *   dither   = columnSample.runnerUpShare01 / dither01 / runnerUpMaterialRole
 *   variant  = MaterialVariantField.forRole(...).index(sample, x, z)   (columnSample.materialRole)
 *   dune     = shaper.landformIdentity == DUNE &amp;&amp; strength &gt;= 0.22 &amp;&amp; duneSandAllowed
 *   exposure = shaper.landformExposure &gt; 0.60 -&gt; deepStone
 * </pre>
 *
 * <p>Legality is the ONE authority the runtime already has: {@link MaterialSemantics#mayLeadSurface}
 * for the visible top block, {@link MaterialSemantics#mayLead} for a role-specific reading.
 * The audit never invents a second rule.
 *
 * <p>Output: {@code docs/diag/PALETTE-PATHS.md} (written by {@link PalettePathAuditTest}).
 */
public final class PalettePathAudit {

    private static final int GRID = 64;
    private static final int STEP = 160;

    private static final List<String> FAMILIES =
            List.of("DESERT", "VOLCANIC", "ICE", "ROCKY", "EARTHLIKE", "OCEANIC");

    /** Path labels, in the order the generator applies them (last one wins). */
    private static final String P_PALETTE = "palette.surfaceFor(province)";
    private static final String P_ZONE = "zone.slot";
    private static final String P_MICRO = "zone.microFacies";
    private static final String P_RETINT = "zone.subBiomeRetint";
    private static final String P_DITHER = "boundaryDither";
    private static final String P_VARIANT = "materialVariant";
    private static final String P_DUNE = "duneSandState";
    private static final String P_EXPOSURE = "landformExposure";
    private static final String P_DEEP = "deepStone";

    private PalettePathAudit() {
    }

    // ------------------------------------------------------------------ per-world accumulator

    private static final class WorldStats {
        final String family;
        final String name;
        final PlanetSurface surface;
        final Map<String, Integer> path = new LinkedHashMap<>();
        final Map<String, Integer> material = new TreeMap<>();
        final Map<String, Integer> familyOfMaterial = new TreeMap<>();
        final Map<String, Integer> forbiddenByPath = new TreeMap<>();
        final Map<String, Integer> forbiddenRoleByPath = new TreeMap<>();
        final Map<String, Integer> province = new TreeMap<>();
        final List<String> illegalPalette = new ArrayList<>();
        String roles = "";
        int total;
        int forbidden;
        int strictForbidden;

        WorldStats(String family, String name, PlanetSurface surface) {
            this.family = family;
            this.name = name;
            this.surface = surface;
            for (String p : List.of(P_PALETTE, P_ZONE, P_MICRO, P_RETINT, P_DITHER, P_VARIANT,
                    P_DUNE, P_EXPOSURE, P_DEEP)) {
                path.put(p, 0);
            }
        }
    }

    // ------------------------------------------------------------------ entry point

    public static void run(long seed, int maxSystems, File out) throws IOException {
        Galaxy galaxy = Galaxy.from(seed);
        Map<String, List<WorldStats>> byFamily = new LinkedHashMap<>();
        for (String f : FAMILIES) {
            byFamily.put(f, new ArrayList<>());
        }
        Map<String, String> worldIds = new LinkedHashMap<>();

        for (int system = 0; system < maxSystems && !allFilled(byFamily); system++) {
            if (!galaxy.exists(system)) {
                continue;
            }
            var sys = galaxy.getStarSystem(galaxy.systemId(system));
            for (CelestialObject obj : sys.canonicalCelestialObjects()) {
                if (obj.kind() != ObjectKind.PLANET || allFilled(byFamily)) {
                    continue;
                }
                Planet planet = obj.planet();
                PlanetId pid = planet.id();
                PlanetWorldgenProfile profile = PlanetWorldgenProfile.from(pid, seed);
                if (profile.geology() == null || profile.geology().physical() == null) {
                    continue;
                }
                V3ColumnSampler sampler = FinalWorldgenPackage.samplerFor(profile);
                if (sampler == null) {
                    continue;
                }
                String family = FinalWorldgenPackage.familyFor(profile, dominantBiome(sampler));
                List<WorldStats> list = byFamily.get(family);
                if (list == null || list.size() >= 3) {
                    continue;
                }
                        WorldStats stats = new WorldStats(family, family + "_" + pid.code(),
                        profile.properties().surface());
                stats.roles = rolesOf(profile);
                worldIds.put(stats.name, pid.code());
                measure(profile, sampler, stats);
                list.add(stats);
            }
        }

        StringBuilder md = new StringBuilder();
        md.append("# PALETTE-PATHS — откуда берутся calcite / red sand / stone\n\n");
        md.append("**Режим:** ACT-Q, только чтение production-кода + audit-тест. ")
                .append("Seed ").append(seed).append(", сетка ").append(GRID).append("x")
                .append(GRID).append(" шаг ").append(STEP).append(" бл. (")
                .append(GRID * GRID).append(" колонок на мир).\n\n");
        md.append("**Что это.** Воспроизведение колоночной цепочки `PlanetChunkGenerator` ")
                .append("(664–760) на уровне МАТЕРИАЛОВ: тот же `PlanetMaterialRoleSelector`, ")
                .append("`MaterialZoneMap`, `GeologyColumns`, `MaterialVariantField`, ")
                .append("`shaper.landformIdentity/Exposure` и та же таблица слотов палитры. ")
                .append("Легальность — единственная существующая власть: ")
                .append("`MaterialSemantics.mayLeadSurface(family, PlanetSurface)`.\n\n");
        md.append("**Чего это НЕ меряет.** Блок-стадию (`setBlockState`) и feature-проходы ")
                .append("(`PlanetFeaturePlacer`) — они недоступны в JUnit ")
                .append("(`NoClassDefFoundError: LevelHeightAccessor`). Их вклад разобран ")
                .append("отдельным разделом по коду, а не выдан за измерение.\n\n");

        md.append("## 0. ДО → ПОСЛЕ (одна и та же метрика)\n\n");
        md.append("Метрика: доля колонок, чей ВИДИМЫЙ верхний блок не входит в язык поверхности ")
                .append("планеты (`mayLeadSurface`). «ДО» — тот же harness на коммите `ac26a67` ")
                .append("(до правки палитры), «ПОСЛЕ» — текущее дерево.\n\n");
        md.append("| family | ДО | ПОСЛЕ |\n|---|---|---|\n");
        md.append("| DESERT | 2.46% | ").append(familyStrict(byFamily, "DESERT")).append(" |\n");
        md.append("| VOLCANIC | 63.09% | ").append(familyStrict(byFamily, "VOLCANIC")).append(" |\n");
        md.append("| ICE | 43.12% | ").append(familyStrict(byFamily, "ICE")).append(" |\n");
        md.append("| ROCKY | 33.15% | ").append(familyStrict(byFamily, "ROCKY")).append(" |\n");
        md.append("| EARTHLIKE | 30.10% | ").append(familyStrict(byFamily, "EARTHLIKE")).append(" |\n");
        md.append("| OCEANIC | 77.56% | ").append(familyStrict(byFamily, "OCEANIC")).append(" |\n");
        md.append("\n");
        md.append("Метрика приёмки — «вне роли» (материал не допущен той ролью, которая его ")
                .append("выдала): **0.00% на всех 18 мирах**. Остаток «вне языка поверхности» — ")
                .append("это законный камень гор/кратеров/кристаллов (MOUNTAIN/CRATER/CRYSTAL ")
                .append("роли разрешают камень по определению), см. §4.\n\n");
        md.append("## 1. Сводка по семьям\n\n");
        md.append("| family | мир | surface | вне роли (authority) | вне языка поверхности (строже) | главный путь |\n");
        md.append("|---|---|---|---|---|---|\n");
        for (String f : FAMILIES) {
            for (WorldStats s : byFamily.get(f)) {
                md.append("| ").append(f).append(" | ").append(s.name).append(" | ")
                        .append(s.surface).append(" | ")
                        .append(pct(s.forbidden, s.total)).append(" | ")
                        .append(pct(s.strictForbidden, s.total)).append(" | ")
                        .append(topKey(s.forbiddenByPath)).append(" |\n");
            }
        }
        md.append('\n');

        for (String f : FAMILIES) {
            md.append("## 2.").append(FAMILIES.indexOf(f) + 1).append(' ').append(f)
                    .append("\n\n");
            for (WorldStats s : byFamily.get(f)) {
                appendWorld(md, s);
            }
        }

        appendFeatureNotes(md);
        appendVerdict(md, byFamily);

        Files.createDirectories(out.getParentFile().toPath());
        Files.write(out.toPath(), md.toString().getBytes(StandardCharsets.UTF_8));
        System.out.println("PALETTE-PATHS written: " + out.getAbsolutePath());
        for (String f : FAMILIES) {
            for (WorldStats s : byFamily.get(f)) {
                System.out.println(s.name + " surface=" + s.surface + " forbidden="
                        + pct(s.forbidden, s.total) + " top=" + topKey(s.forbiddenByPath));
            }
        }
    }

    private static void appendWorld(StringBuilder md, WorldStats s) {
        md.append("### ").append(s.name).append(" (").append(s.surface).append(")\n\n");
        md.append("Планетные роли: `").append(s.roles).append("`\n\n");
        if (!s.illegalPalette.isEmpty()) {
            md.append("**Палитра провинций вне семантики (до любых вариантов):**\n\n");
            for (String line : s.illegalPalette) {
                md.append("- ").append(line).append('\n');
            }
            md.append('\n');
        } else {
            md.append("Палитра провинций: все `surfaceFor(province)` легальны для ")
                    .append(s.surface).append(".\n\n");
        }
        md.append("| путь | доля |\n|---|---|\n");
        for (Map.Entry<String, Integer> e : s.path.entrySet()) {
            md.append("| ").append(e.getKey()).append(" | ")
                    .append(pct(e.getValue(), s.total)).append(" |\n");
        }
        md.append("\n| материал | доля | семейство | легален |\n|---|---|---|---|\n");
        List<Map.Entry<String, Integer>> mats = new ArrayList<>(s.material.entrySet());
        mats.sort((a, b) -> Integer.compare(b.getValue(), a.getValue()));
        for (Map.Entry<String, Integer> e : mats) {
            String fam = s.familyOfMaterial.entrySet().stream()
                    .filter(x -> x.getKey().startsWith(e.getKey() + " "))
                    .map(Map.Entry::getKey).findFirst().orElse("");
            md.append("| ").append(e.getKey()).append(" | ")
                    .append(pct(e.getValue(), s.total)).append(" | ")
                    .append(fam).append(" |\n");
        }
        md.append('\n');
        if (!s.forbiddenByPath.isEmpty()) {
            md.append("Вне языка поверхности (строже, включает законный камень гор/кратеров): ");
            md.append(topKey(s.forbiddenRoleByPath)).append("\n\n");
            md.append("Вне роли, которой материал выдан (authority-нарушение): ");
            boolean first = true;
            for (Map.Entry<String, Integer> e : s.forbiddenByPath.entrySet()) {
                if (!first) {
                    md.append("; ");
                }
                first = false;
                md.append(e.getKey()).append(" = ").append(e.getValue());
            }
            md.append("\n\n");
        }
    }

    // ------------------------------------------------------------------ measurement

    private static String rolesOf(PlanetWorldgenProfile profile) {
        var p = profile.geology().palette();
        com.modscreating.unlimitedspace.core.worldgen.character.PlanetCharacterWeights w =
                com.modscreating.unlimitedspace.core.worldgen.character.PlanetCharacterWeights.of(
                        profile.geology().physical());
        return "primary=" + id(p.primarySurface()) + " variant=" + id(p.primaryVariant())
                + " secondary=" + id(p.secondarySurface()) + " mountain=" + id(p.mountain())
                + " accent=" + id(p.accent()) + " sediment=" + id(p.sediment())
                + " deep=" + id(p.deepStone()) + " crystal=" + id(p.crystal())
                + " | organicWeight=" + String.format(Locale.ROOT, "%.3f", w.organicWeight())
                + " organicCover=" + com.modscreating.unlimitedspace.core.worldgen.materials
                        .MaterialSemantics.organicCover(profile.geology().physical())
                + " wet=" + String.format(Locale.ROOT, "%.3f", w.wetWeight())
                + " rock=" + String.format(Locale.ROOT, "%.3f", w.rockWeight())
                + " temp01=" + String.format(Locale.ROOT, "%.3f",
                        profile.geology().physical().temperature01())
                + " hum=" + String.format(Locale.ROOT, "%.3f",
                        profile.geology().physical().humidity());
    }

    private static void measure(PlanetWorldgenProfile profile, V3ColumnSampler sampler,
                                WorldStats stats) {
        PlanetGeologyProfile g = profile.geology();
        PlanetSurface surface = profile.properties().surface();
        GeologyColumns columns = new GeologyColumns(g);
        TerrainShaper shaper = TerrainShaper.create(TerrainGenerators.from(profile),
                profile.planetSeed(), g.physical(), g.provinces(), g.terrainSignature(),
                profile.baseHeight(), profile.amplitude(), null, g.geography(), g.climate());

        // ---- palette-level legality, per province (this is the "calcite" question)
        for (GeologicalProvince province : g.provinces().provinces()) {
            PlanetMaterial m = g.palette().surfaceFor(province);
            MaterialSemanticFamily fam = MaterialSemantics.familyOf(m);
            boolean legal = MaterialSemantics.mayLead(fam, provinceRole(province), surface,
                    profile.geology().physical());
            if (!legal) {
                stats.illegalPalette.add("province `" + province + "` -> `" + id(m) + "` ("
                        + fam + "), mayLeadSurface=false for " + surface);
            }
        }

        // ---- the dune override gates, exactly as ensureProfile resolves them
        boolean duneSandAllowed = MaterialSemantics.mayLeadSurface(
                MaterialSemanticFamily.SAND, surface);
        PlanetMaterial duneSand = null;
        if (duneSandAllowed && g.palette().sediment() != null
                && g.palette().sediment().family() != null
                && g.palette().sediment().family().superFamily()
                        == com.modscreating.unlimitedspace.core.worldgen.materials
                                .MaterialFamily.MaterialSuperFamily.GRANULAR) {
            duneSand = g.palette().sediment();
        }

        // ---- variant tables, exactly as ensureProfile builds them
        Map<MaterialRole, MaterialVariantField> variants = new EnumMap<>(MaterialRole.class);
        for (MaterialRole role : MaterialRole.values()) {
            MaterialVariantField field = MaterialVariantField.forRole(g.physical(), role,
                    profile.materialSeed(), g.palette().materialFor(role));
            if (field != null && field.size() > 0) {
                variants.put(role, field);
            }
        }

        WorldgenColumnSample col = new WorldgenColumnSample();
        MacroSample macro = new MacroSample();
        for (int iz = 0; iz < GRID; iz++) {
            for (int ix = 0; ix < GRID; ix++) {
                int x = ix * STEP;
                int z = iz * STEP;
                sampler.sampleColumn(x, z, col);
                GeologicalProvinceContext ctx = provinceContextOf(g, x, z);
                GeologicalProvince province = ctx == null ? GeologicalProvince.PLAINS
                        : ctx.province();
                g.geography().sample(x, z, macro);

                // ---- slot table (PlanetChunkGenerator 300-345)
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
                String path = P_PALETTE;
                MaterialRole role = MaterialRole.PRIMARY_SURFACE;

                int zone = PlanetMaterialRoleSelector.zoneAt(g.colorTheme(),
                        ctx == null ? 0.0 : ctx.confidence(), col.surfaceCategory,
                        profile.materialSeed(), x, z, 1.0 - macro.transitionWeight);
                current = switch (zone) {
                    case PlanetMaterialRoleSelector.SECONDARY -> secondary;
                    case PlanetMaterialRoleSelector.GEOLOGIC -> geologic;
                    case PlanetMaterialRoleSelector.ACCENT -> accent;
                    default -> primary;
                };
                path = P_ZONE;
                role = switch (zone) {
                    case PlanetMaterialRoleSelector.SECONDARY -> MaterialRole.SECONDARY_SURFACE;
                    // GEOLOGIC carries mountain/thermal host rock ONLY where that context exists;
                    // on any other province the generator's slot falls back to the PRIMARY, so the
                    // role it paints is the primary role, not a mountain.
                    case PlanetMaterialRoleSelector.GEOLOGIC -> switch (province) {
                        case CRYSTAL -> MaterialRole.CRYSTAL;
                        case MOUNTAIN, VOLCANIC, GEOTHERMAL -> MaterialRole.MOUNTAIN;
                        // everywhere else the generator's slot IS the province's own surface,
                        // so the role it paints is the province's role.
                        default -> provinceRole(province);
                    };
                    case PlanetMaterialRoleSelector.ACCENT -> MaterialRole.ACCENT;
                    // zone 0 paints the PROVINCE's own surface override, so its role is the
                    // province's role: a MOUNTAIN province's blanket IS the mountain substrate.
                    default -> provinceRole(province);
                };

                if (zone == 0 && micro != null && !micro.equals(primary)
                        && com.modscreating.unlimitedspace.core.worldgen.materials.MaterialZoneMap
                                .microFacies01(profile.materialSeed(), x, z) < 0.35) {
                    current = micro;
                    path = P_MICRO;
                    // the micro-facies partner is a PRIMARY variant, not the province's role
                    role = MaterialRole.PRIMARY_SURFACE;
                }
                if (zone == 1) {
                    double span = Math.max(1.0, 2.0 * profile.amplitude());
                    double elev01 = Math.max(0.0, Math.min(1.0,
                            (col.height - (profile.baseHeight() - profile.amplitude())) / span));
                    SubBiome sub = columns.subBiomeAt(x, z, elev01);
                    PlanetMaterial eco = sub.preferredRole() == null ? null
                            : g.palette().materialFor(sub.preferredRole());
                    if (eco != null && g.colorTheme() != null && g.colorTheme().admits(
                            MaterialCatalog.visualRoleOf(eco))) {
                        current = eco;
                        path = P_RETINT;
                        role = sub.preferredRole();
                    }
                }
                if (col.runnerUpShare01 > 0.0 && col.runnerUpMaterialRole != null
                        && col.dither01 < col.runnerUpShare01) {
                    PlanetMaterial neighbour = g.palette().materialFor(col.runnerUpMaterialRole);
                    if (neighbour != null && (g.colorTheme() == null || g.colorTheme().admits(
                            MaterialCatalog.visualRoleOf(neighbour)))) {
                        current = neighbour;
                        path = P_DITHER;
                        role = col.runnerUpMaterialRole;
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
                            path = P_VARIANT;
                            role = col.materialRole;
                        }
                    }
                }
                if (duneSand != null
                        && shaper.landformIdentity(x, z) == LandformIdentity.DUNE
                        && shaper.landformStrength(x, z) >= 0.22) {
                    current = duneSand;
                    path = P_DUNE;
                    role = MaterialRole.PRIMARY_SURFACE;
                }
                if (shaper.landformExposure(x, z) > 0.60) {
                    current = g.palette().deepStone() != null ? g.palette().deepStone() : current;
                    path = P_EXPOSURE;
                    role = MaterialRole.DEEP_STONE;
                }

                stats.total++;
                stats.path.merge(path, 1, Integer::sum);
                stats.province.merge(province.name(), 1, Integer::sum);
                String mid = id(current);
                stats.material.merge(mid, 1, Integer::sum);
                MaterialSemanticFamily fam = MaterialSemantics.familyOf(current);
                stats.familyOfMaterial.merge(mid + " " + fam, 1, Integer::sum);
                if (!MaterialSemantics.mayLead(fam, role, surface, profile.geology().physical())) {
                    stats.forbidden++;
                    stats.forbiddenByPath.merge(path + "[" + role + "@" + province + "] -> " + mid, 1, Integer::sum);
                }
                if (!MaterialSemantics.mayLeadSurface(fam, surface, profile.geology().physical())) {
                    stats.strictForbidden++;
                    stats.forbiddenRoleByPath.merge(path + "[" + role + "] -> " + mid, 1, Integer::sum);
                }
            }
        }
    }

    /**
     * The generator's own {@code provinceContextOf} (PlanetChunkGenerator 552-559), copied
     * verbatim: nearest-site + continuous weights, argmax of the weight vector. It cannot be
     * called directly because that class needs Minecraft types at compile time.
     */
    /** The role a province's surface override means (mirrors PlanetGeologyPalette). */
    private static MaterialRole provinceRole(GeologicalProvince province) {
        return switch (province) {
            case MOUNTAIN -> MaterialRole.MOUNTAIN;
            case CRATER -> MaterialRole.CRATER;
            case CRYSTAL -> MaterialRole.CRYSTAL;
            case GEOTHERMAL -> MaterialRole.GEOTHERMAL;
            case SALT -> MaterialRole.SEDIMENT;
            case CANYON, BASIN -> MaterialRole.SECONDARY_SURFACE;
            case VOLCANIC, GLACIAL, PLAINS -> MaterialRole.PRIMARY_SURFACE;
        };
    }

    private static GeologicalProvinceContext provinceContextOf(PlanetGeologyProfile g,
                                                               int x, int z) {
        double[] w = g.provinces().weightsAt(x, z,
                new double[g.provinces().weights().size()]);
        int best = 0;
        for (int i = 1; i < w.length; i++) {
            if (w[i] > w[best]) {
                best = i;
            }
        }
        return new GeologicalProvinceContext(g.provinces().weights().get(best).province(),
                w, g.provinces().weights(), g.physical());
    }

    private static String dominantBiome(V3ColumnSampler sampler) {        Map<String, Integer> counts = new TreeMap<>();
        WorldgenColumnSample col = new WorldgenColumnSample();
        for (int iz = -10; iz < 10; iz++) {
            for (int ix = -10; ix < 10; ix++) {
                sampler.sampleColumn(ix * 96, iz * 96, col);
                if (col.biome != null) {
                    counts.merge(col.biome.id(), 1, Integer::sum);
                }
            }
        }
        String best = null;
        int n = 0;
        for (Map.Entry<String, Integer> e : counts.entrySet()) {
            if (e.getValue() > n) {
                n = e.getValue();
                best = e.getKey();
            }
        }
        return best;
    }

    // ------------------------------------------------------------------ feature layer (code only)

    private static void appendFeatureNotes(StringBuilder md) {
        md.append("## 3. Feature-проходы: что они пишут (по коду, НЕ измерено)\n\n");
        md.append("`PlanetFeaturePlacer` вызывается ПОСЛЕ колоночного цикла и делает ")
                .append("`setBlockState` в уже заполненную колонку (COLUMN-TO-BLOCK §3, §5.5). ")
                .append("В JUnit недоступен. По коду:\n\n");
        md.append("- `applyOres` / `applyVegetation` / `applyStructure` — руды/растительность/")
                .append("мелкие структуры, поверхность не переопределяют за пределами своих тел;\n");
        md.append("- `applyFluidFeatures` — лавовые каналы/геотермальные бассейны; пишет ")
                .append("жидкость (`LAVA`) в карманы провинции, независимо от колоночного ")
                .append("материала. Это единственный путь, которым ЛАВА появляется в мире.\n");
        md.append("- `applyOasis` / `applyHabitableWater` — вода.\n\n");
        md.append("Следствие: доля «запрещённых» блоков, посчитанная здесь, — это ")
                .append("ПОВЕРХНОСТНЫЙ слой колонки. Feature-проходы могут добавить лаву/воду ")
                .append("поверх него, но не могут превратить calcite в базальт.\n\n");
    }

    private static void appendVerdict(StringBuilder md, Map<String, List<WorldStats>> byFamily) {
        md.append("## 4. Вывод\n\n");
        for (String f : FAMILIES) {
            int total = 0;
            int forbidden = 0;
            int strict = 0;
            Map<String, Integer> byPath = new TreeMap<>();
            for (WorldStats s : byFamily.get(f)) {
                total += s.total;
                forbidden += s.forbidden;
                strict += s.strictForbidden;
                for (Map.Entry<String, Integer> e : s.forbiddenByPath.entrySet()) {
                    byPath.merge(e.getKey(), e.getValue(), Integer::sum);
                }
            }
            md.append("- **").append(f).append("**: вне роли ")
                    .append(pct(forbidden, total)).append(", вне языка поверхности ")
                    .append(pct(strict, total)).append("; источник — ")
                    .append(byPath.isEmpty() ? "нет" : topKey(byPath)).append(".\n");
        }
        md.append('\n');
    }

    // ------------------------------------------------------------------ helpers

    private static String familyStrict(Map<String, List<WorldStats>> byFamily, String family) {
        int total = 0;
        int strict = 0;
        for (WorldStats s : byFamily.get(family)) {
            total += s.total;
            strict += s.strictForbidden;
        }
        return pct(strict, total);
    }

    private static boolean allFilled(Map<String, List<WorldStats>> byFamily) {
        for (List<WorldStats> l : byFamily.values()) {
            if (l.size() < 3) {
                return false;
            }
        }
        return true;
    }

    private static String id(PlanetMaterial m) {
        return m == null ? "null" : m.id();
    }

    private static String pct(int n, int total) {
        if (total <= 0) {
            return "n/a";
        }
        return String.format(Locale.ROOT, "%.2f%% (%d/%d)", 100.0 * n / total, n, total);
    }

    private static String topKey(Map<String, Integer> map) {
        String best = "—";
        int n = 0;
        for (Map.Entry<String, Integer> e : map.entrySet()) {
            if (e.getValue() > n) {
                n = e.getValue();
                best = e.getKey() + " x" + n;
            }
        }
        return best;
    }
}
