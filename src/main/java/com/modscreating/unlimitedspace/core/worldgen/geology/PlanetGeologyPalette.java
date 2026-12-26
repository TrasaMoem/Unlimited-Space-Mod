package com.modscreating.unlimitedspace.core.worldgen.geology;

import com.modscreating.unlimitedspace.core.seed.Seeds;
import com.modscreating.unlimitedspace.core.planets.PlanetSurface;
import com.modscreating.unlimitedspace.core.worldgen.materials.MaterialCatalog;
import com.modscreating.unlimitedspace.core.worldgen.materials.MaterialFamily;
import com.modscreating.unlimitedspace.core.worldgen.materials.MaterialRole;
import com.modscreating.unlimitedspace.core.worldgen.materials.MaterialRules;
import com.modscreating.unlimitedspace.core.worldgen.materials.MaterialSemanticFamily;
import com.modscreating.unlimitedspace.core.worldgen.materials.MaterialSemantics;
import com.modscreating.unlimitedspace.core.worldgen.materials.MaterialSpec;
import com.modscreating.unlimitedspace.core.worldgen.materials.MaterialVisualRole;
import com.modscreating.unlimitedspace.core.worldgen.materials.PlanetColorTheme;
import com.modscreating.unlimitedspace.core.worldgen.materials.PlanetMaterial;
import com.modscreating.unlimitedspace.core.worldgen.materials.PlanetMaterialPalette;
import com.modscreating.unlimitedspace.core.worldgen.materials.PlanetMaterialSelector;
import com.modscreating.unlimitedspace.core.worldgen.profile.PlanetPhysicalProfile;

import java.util.EnumMap;
import java.util.Map;

/**
 * Planet-wide geological material palette (R16 planet-diversity foundation).
 *
 * <pre>
 * PLANET -&gt; PHYSICAL PROFILE -&gt; GEOLOGY -&gt; PROVINCES -&gt; THIS PALETTE
 * </pre>
 *
 * <p>Every role is resolved once from the deterministic {@link MaterialCatalog} using the
 * planet's physical profile, so the palette is a pure function of
 * {@code (planetSeed, PlanetProperties)}. Province-specific overrides live in
 * {@link #provinceMaterials()}.
 *
 * <p>Pure domain: no Minecraft types — roles carry opaque registry block ids resolved by the
 * adapter.
 */
public record PlanetGeologyPalette(
        PlanetMaterial primarySurface,
        PlanetMaterial primaryVariant,
        PlanetMaterial secondarySurface,
        PlanetMaterial deepStone,
        PlanetMaterial accent,
        PlanetMaterial rare,
        PlanetMaterial soil,
        PlanetMaterial sediment,
        PlanetMaterial oreHost,
        PlanetMaterial cave,
        PlanetMaterial mountain,
        PlanetMaterial crater,
        PlanetMaterial geothermal,
        PlanetMaterial crystal,
        Map<GeologicalProvince, ProvinceMaterials> provinceMaterials
) {

    public PlanetGeologyPalette {
        provinceMaterials = provinceMaterials == null ? Map.of() : Map.copyOf(provinceMaterials);
    }

    /** Resolve the planet-wide palette + per-province overrides (legacy, unthemed). */
    public static PlanetGeologyPalette create(long planetSeed, PlanetPhysicalProfile profile,
                                              GeologicalProvinceMap provinces) {
        return create(planetSeed, profile, provinces, null);
    }

    /**
     * R21: resolve the planet-wide palette THROUGH THE PLANET'S COLOR THEME. Every role is
     * selected with {@link MaterialCatalog#selectThemed}, so the planetary palette is a
     * coherent color identity (dominant/secondary/accent/rare) instead of random picks.
     */
    public static PlanetGeologyPalette create(long planetSeed, PlanetPhysicalProfile profile,
                                              GeologicalProvinceMap provinces,
                                              PlanetColorTheme theme) {
        long roleSeed = Seeds.derive(planetSeed, "us.material.palette");

        PlanetMaterial primaryRaw = themed(profile, MaterialRole.PRIMARY_SURFACE, roleSeed, theme);
        // R23 (I): a second PRIMARY from the SAME theme - the micro-facies texture partner. It
        // must differ from the primary, otherwise the texture would be invisible.
        PlanetMaterial primaryVariantRaw = themed(profile, MaterialRole.PRIMARY_SURFACE, roleSeed + 20, theme);
        for (int i = 21; i <= 30 && primaryVariantRaw != null && primaryRaw.equals(primaryVariantRaw); i++) {
            primaryVariantRaw = themed(profile, MaterialRole.PRIMARY_SURFACE, roleSeed + i, theme);
        }
        PlanetMaterial secondaryRaw = themed(profile, MaterialRole.SECONDARY_SURFACE, roleSeed + 1, theme);
        PlanetMaterial deepRaw = themed(profile, MaterialRole.DEEP_STONE, roleSeed + 2, theme);
        PlanetMaterial accentRaw = themed(profile, MaterialRole.ACCENT, roleSeed + 3, theme);
        PlanetMaterial rareRaw = themed(profile, MaterialRole.RARE, roleSeed + 4, theme);
        PlanetMaterial soilRaw = themed(profile, MaterialRole.SOIL, roleSeed + 5, theme);
        PlanetMaterial sedimentRaw = themed(profile, MaterialRole.SEDIMENT, roleSeed + 6, theme);
        PlanetMaterial oreHostRaw = themed(profile, MaterialRole.ORE_HOST, roleSeed + 7, theme);
        PlanetMaterial caveRaw = themed(profile, MaterialRole.CAVE, roleSeed + 8, theme);
        PlanetMaterial mountainRaw = themed(profile, MaterialRole.MOUNTAIN, roleSeed + 9, theme);
        PlanetMaterial craterRaw = themed(profile, MaterialRole.CRATER, roleSeed + 10, theme);
        PlanetMaterial geothermalRaw = themed(profile, MaterialRole.GEOTHERMAL, roleSeed + 11, theme);
        PlanetMaterial crystalRaw = themed(profile, MaterialRole.CRYSTAL, roleSeed + 12, theme);

        // WG PASS C (R2 BARREN): the hardpan palette is CURATED, not left to a themed sand or
        // striped-terracotta draw. Every pick below is a muted hardpan material that passes
        // MaterialSemantics.mayLead for its role on SOLID_BARREN.
        if (profile != null && profile.surface() == PlanetSurface.SOLID_BARREN) {
            String ns = "us.barren.palette";
            primaryRaw = pick(roleSeed, ns, 0, "us.cracked_clay", "us.salt_crust",
                    "van.terracotta", "van.sandstone", "van.white_terracotta", "van.mud");
            primaryVariantRaw = pick(roleSeed, ns, 1, "van.sandstone", "us.cracked_clay",
                    "van.brown_terracotta", "us.salt_crust", "van.light_gray_terracotta");
            secondaryRaw = pick(roleSeed, ns, 2, "van.sandstone", "van.terracotta",
                    "us.cracked_clay", "us.salt_crust");
            deepRaw = pick(roleSeed, ns, 3, "van.sandstone", "van.terracotta",
                    "van.brown_terracotta");
            accentRaw = pick(roleSeed, ns, 4, "us.cracked_clay", "van.terracotta",
                    "van.sandstone");
            soilRaw = pick(roleSeed, ns, 5, "us.cracked_clay", "us.salt_crust", "van.sandstone");
            sedimentRaw = pick(roleSeed, ns, 6, "us.salt_crust", "van.gravel",
                    "us.pale_sand", "van.mud");
            mountainRaw = pick(roleSeed, ns, 7, "van.sandstone", "van.terracotta",
                    "van.brown_terracotta");
            craterRaw = pick(roleSeed, ns, 8, "van.gravel", "us.salt_crust");
            geothermalRaw = pick(roleSeed, ns, 9, "van.sandstone", "van.terracotta");
        }

        // ---- ACT-Q PHASE B: ONE SEMANTIC AUTHORITY FOR THE PALETTE ----------------------------
        //
        // Measured defect (docs/diag/PALETTE-PATHS.md, seed 19234): `surfaceFor(province)` was
        // resolved by MaterialCatalog alone, i.e. by PHYSICAL admissibility, and was never checked
        // against the planet's own semantic language. Consequences on real worlds:
        //   VOLCANIC  CANYON -> van.calcite, PLAINS -> us.red_dust, VOLCANIC -> us.rustrock
        //   ICE       GLACIAL -> van.calcite, PLAINS -> van.sand
        //   ROCKY     PLAINS -> van.sand / us.red_dust, BASIN -> van.gravel
        // A player standing in those provinces saw the wrong world - the "calcite on a volcano"
        // report - because the dominant slot is what the column loop paints.
        //
        // The fix is NOT a new rule and NOT a share threshold: every role material is passed
        // through the EXISTING MaterialSemantics.mayLead(family, role, surface, profile), the same
        // call MaterialVariantField already makes, and a refused material is replaced by a legal
        // material of the same role (the planet's own primary, else the next legal role material).
        // The palette therefore cannot disagree with the semantic layer any more.
        PlanetMaterial primary = legalize(profile, MaterialRole.PRIMARY_SURFACE, primaryRaw,
                secondaryRaw, mountainRaw, deepRaw);
        PlanetMaterial primaryVariant = legalize(profile, MaterialRole.PRIMARY_SURFACE,
                primaryVariantRaw, primary);
        PlanetMaterial secondary = legalize(profile, MaterialRole.SECONDARY_SURFACE, secondaryRaw,
                primary, mountainRaw);
        // ACT-2: DEEP_STONE is no longer unrestricted (MaterialSemantics: the deep fill is the
        // planet's own rock language, because the landform-exposure path puts it on the surface).
        // It therefore needs the same fallback chain as every other role: measured before this,
        // a VOLCANIC world's deep stone resolved to van.sandstone and its exposed ravine walls
        // were sandstone on a basalt planet.
        PlanetMaterial deep = legalize(profile, MaterialRole.DEEP_STONE, deepRaw, mountainRaw,
                primaryRaw);
        PlanetMaterial accent = legalize(profile, MaterialRole.ACCENT, accentRaw, primary);
        PlanetMaterial rare = rareRaw; // RARE is never restricted by the surface class
        PlanetMaterial soil = legalize(profile, MaterialRole.SOIL, soilRaw, primary);
        // ACT-3 B3: AN EVAPORITE CRUST IS A PROVINCE, NOT A PLANET-WIDE DEPOSIT.
        //
        // `us.salt_crust` (MaterialFamily.SOIL_SALT) is a legal SEDIMENT material, so the palette
        // could put it in the planet-wide deposit slot. Every ecology that retints to SEDIMENT then
        // painted salt: measured 21.5% of ROCKY_system_0000_planet_02 (docs/diag/ACT2-FAMILY.md),
        // arriving through `zone.subBiomeRetint` on dust barrens and dry grasslands - the trace's
        // worst window is a MOUNTAIN column painted in salt. The SALT province keeps its salt from
        // the province override below (`case SALT -> SEDIMENT`); the PLANET-WIDE deposit must be the
        // world's own loose material. This is not a share threshold: the material is never removed
        // from the SALT province, only from the blanket slot.
        PlanetMaterial sediment = legalize(profile, MaterialRole.SEDIMENT, sedimentRaw, primary);
        // The salt filter is applied to the FINAL material, not to the raw candidate: measured on
        // ROCKY_system_0000_planet_02 the deposit candidate was a SAND-family material, which the
        // ACT-2 rocky rule forbids, so `legalize` fell through to the catalogue and the only legal
        // SEDIMENT-family material left was `us.salt_crust`. Filtering the raw candidate missed it.
        if (isSaltCrust(sediment)) {
            sediment = nonSaltDeposit(profile, sediment, roleSeed, theme, primary);
        }
        PlanetMaterial oreHost = oreHostRaw;
        PlanetMaterial cave = caveRaw;
        PlanetMaterial mountain = legalize(profile, MaterialRole.MOUNTAIN, mountainRaw, primary,
                deepRaw);
        PlanetMaterial crater = legalize(profile, MaterialRole.CRATER, craterRaw, mountain, deepRaw);
        // ACT-2: a CHEMICAL crust (sulfur) is an accent, never the geothermal substrate. With the
        // zone-scale identity boost the planet's own geothermal material dominates its role, so a
        // chemical one took 26% of every geothermal column - against the guard "< 10%".
        PlanetMaterial geothermal = legalize(profile, MaterialRole.GEOTHERMAL,
                preferNonChemical(profile, MaterialRole.GEOTHERMAL, geothermalRaw),
                mountain, primary);
        PlanetMaterial crystal = legalize(profile, MaterialRole.CRYSTAL, crystalRaw, mountain,
                deepRaw);

        Map<GeologicalProvince, ProvinceMaterials> per = new EnumMap<>(GeologicalProvince.class);
        for (GeologicalProvince province : provinces.provinces()) {
            long seed = Seeds.derive(roleSeed, "us.material.province", province.ordinal());
            per.put(province, provinceMaterials(profile, province, seed, theme,
                    primary, primaryVariant, secondary, mountain, crater, geothermal, crystal,
                    accent, sediment));
        }

        return new PlanetGeologyPalette(primary, primaryVariant, secondary, deep, accent,
                rare, soil, sediment,
                oreHost, cave, mountain, crater, geothermal, crystal, Map.copyOf(per));
    }

    /**
     * R23 (E-1): the themed palette material of a generation role - used by the sub-biome
     * ecology link (a sub-biome may retint its slot with a role material that the theme admits).
     */
    public PlanetMaterial materialFor(MaterialRole role) {
        if (role == null) return null;
        return switch (role) {
            case PRIMARY_SURFACE -> primarySurface;
            case SECONDARY_SURFACE -> secondarySurface;
            case DEEP_STONE -> deepStone;
            case ACCENT -> accent;
            case RARE -> rare;
            case SOIL -> soil;
            case SEDIMENT -> sediment;
            case ORE_HOST -> oreHost;
            case CAVE -> cave;
            case MOUNTAIN -> mountain;
            case CRATER -> crater;
            case GEOTHERMAL -> geothermal;
            case CRYSTAL -> crystal;
        };
    }

    /** Theme-aware role selection (falls back to the plain selection without a theme). */
    private static PlanetMaterial themed(PlanetPhysicalProfile profile, MaterialRole role,
                                         long roleSeed, PlanetColorTheme theme) {
        return theme == null
                ? MaterialCatalog.select(profile, role, roleSeed)
                : MaterialCatalog.selectThemed(profile, role, roleSeed, theme);
    }

    /** Theme-aware province-coherent selection. */
    private static PlanetMaterial themedFor(PlanetPhysicalProfile profile,
                                            GeologicalProvince province, MaterialRole role,
                                            long roleSeed, PlanetColorTheme theme) {
        if (theme == null) {
            return MaterialCatalog.selectFor(profile, province, role, roleSeed);
        }
        PlanetMaterial m = MaterialCatalog.selectThemed(profile, role, roleSeed, theme);
        // Province coherence still wins over the theme: a volcanic region must read volcanic.
        if (m != null && !MaterialRules.isCoherentWithProvince(
                specOf(m), province)) {
            return MaterialCatalog.selectFor(profile, province, role, roleSeed);
        }
        return m;
    }

    /**
     * ACT-2 - replace a CHEMICAL-visual-role candidate by the first non-chemical legal material of
     * the same role. Only the roles that describe a SUBSTRATE are ever passed here.
     */
    private static PlanetMaterial preferNonChemical(PlanetPhysicalProfile profile,
                                                    MaterialRole role,
                                                    PlanetMaterial candidate) {
        if (candidate == null) return null;
        MaterialSpec spec = specOf(candidate);
        if (spec == null || spec.visualRole() != MaterialVisualRole.CHEMICAL) return candidate;
        if (profile == null) return candidate;
        for (MaterialSpec s : MaterialCatalog.admissibleCandidatesFor(profile, role)) {
            if (s.visualRole() == MaterialVisualRole.CHEMICAL) continue;
            if (!MaterialSemantics.mayLead(MaterialSemantics.familyOf(s), role,
                    profile.surface(), profile)) continue;
            return PlanetMaterial.of(s.id(), s.family(), s.blockId());
        }
        return candidate;
    }

    /** Lookup the catalogue spec of a resolved material (null-safe). */
    private static MaterialSpec specOf(PlanetMaterial m) {
        if (m == null) return null;
        for (MaterialSpec s : MaterialCatalog.all()) {
            if (s.id().equals(m.id())) return s;
        }
        return null;
    }

    /** Per-province surface/accent choice (deep stone and ore host stay planet-wide). */
    private static ProvinceMaterials provinceMaterials(PlanetPhysicalProfile profile,
                                                       GeologicalProvince province, long seed,
                                                       PlanetColorTheme theme,
                                                       PlanetMaterial primary,
                                                       PlanetMaterial primaryVariant,
                                                       PlanetMaterial secondary,
                                                       PlanetMaterial mountain,
                                                       PlanetMaterial crater,
                                                       PlanetMaterial geothermal,
                                                       PlanetMaterial crystal,
                                                       PlanetMaterial accent,
                                                       PlanetMaterial sediment) {
        PlanetMaterial surface = switch (province) {
            case VOLCANIC -> themedFor(profile, province, MaterialRole.PRIMARY_SURFACE, seed, theme);
            case MOUNTAIN -> themed(profile, MaterialRole.MOUNTAIN, seed, theme);
            case CRATER -> themed(profile, MaterialRole.CRATER, seed, theme);
            case GLACIAL -> themedFor(profile, province, MaterialRole.PRIMARY_SURFACE, seed, theme);
            case SALT -> themed(profile, MaterialRole.SEDIMENT, seed, theme);
            case CRYSTAL -> themed(profile, MaterialRole.CRYSTAL, seed, theme);
            case GEOTHERMAL -> themed(profile, MaterialRole.GEOTHERMAL, seed, theme);
            case CANYON, BASIN -> themedFor(profile, province, MaterialRole.SECONDARY_SURFACE, seed, theme);
            case PLAINS -> null; // inherit the planet-wide primary surface
        };
        // ACT-Q PHASE B: a province's override is a BLANKET of that province, so it must pass the
        // gate of the ROLE the province actually means - a mountain province may be rock, a canyon
        // may not be calcite on a volcano, a plains may not be red dust on an ice shell.
        if (surface != null) {
            surface = legalize(profile, provinceRole(province), surface,
                    roleMaterial(province, primary, primaryVariant, secondary, mountain, crater,
                            geothermal, crystal, accent, sediment));
        }
        PlanetMaterial accentOut = switch (province) {
            case CRYSTAL, GEOTHERMAL, VOLCANIC, CRATER ->
                    themed(profile, MaterialRole.ACCENT, seed + 1, theme);
            default -> null;
        };
        PlanetMaterial geothermalOut = province == GeologicalProvince.GEOTHERMAL
                ? themed(profile, MaterialRole.GEOTHERMAL, seed + 2, theme) : null;
        PlanetMaterial craterOut = province == GeologicalProvince.CRATER
                ? themed(profile, MaterialRole.CRATER, seed + 3, theme) : null;
        // ACT-2: the PROVINCE ACCENT / GEOTHERMAL / CRATER overrides are surface-visible slots too,
        // and they were the last three that skipped the semantic gate. Measured consequence
        // (docs/diag/ACT2-FAMILY.md, seed 19234): 16.2% van.calcite on VOLCANIC_system_0000_planet_00
        // and 14.4% on ICE_system_0000_planet_03 arrived through `zone.slot` - a white limestone
        // accent on a volcano and on an ice shell. They now pass the same `legalize` as every other
        // role material, with the planet's own role material as the fallback.
        if (accentOut != null) {
            accentOut = legalize(profile, MaterialRole.ACCENT, accentOut, accent, primary);
        }
        if (geothermalOut != null) {
            geothermalOut = legalize(profile, MaterialRole.GEOTHERMAL, geothermalOut,
                    geothermal, mountain);
        }
        if (craterOut != null) {
            craterOut = legalize(profile, MaterialRole.CRATER, craterOut, crater, mountain);
        }
        return new ProvinceMaterials(surface, null, accentOut, null, geothermalOut, craterOut);
    }

    /**
     * The role a province's surface override MEANS. This is the same mapping the palette above
     * uses to build the override, written once so the gate and the choice cannot drift apart.
     */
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

    /** The planet-wide material of the role a province means (the gate's first fallback). */
    private static PlanetMaterial roleMaterial(GeologicalProvince province,
                                               PlanetMaterial primary,
                                               PlanetMaterial primaryVariant,
                                               PlanetMaterial secondary,
                                               PlanetMaterial mountain,
                                               PlanetMaterial crater,
                                               PlanetMaterial geothermal,
                                               PlanetMaterial crystal,
                                               PlanetMaterial accent,
                                               PlanetMaterial sediment) {
        return switch (province) {
            case MOUNTAIN -> mountain;
            case CRATER -> crater;
            case CRYSTAL -> crystal;
            case GEOTHERMAL -> geothermal;
            case SALT -> sediment;
            case CANYON, BASIN -> secondary;
            case VOLCANIC, GLACIAL, PLAINS -> primary;
        };
    }

    /**
     * ACT-Q PHASE B - the ONE authority call of this class.
     *
     * <p>Returns {@code candidate} when the planet's own semantic table admits it for this role;
     * otherwise the first fallback that is admitted; otherwise a material SELECTED from the
     * catalogue's legal set for that role and admitted by the same table. The last tier matters:
     * measured on {@code VOLCANIC_system_0009_planet_00}, the planet's own PRIMARY had resolved to
     * red dust, so every fallback was illegal too and the palette would have kept a material its
     * own authority refuses. A palette must still produce a block, and it must produce a LEGAL one.
     */
    /**
     * ACT-3 B3: a legal NON-SALT deposit for the planet-wide deposit slot.
     *
     * <p>Only the salt crust is ever replaced: any other deposit candidate is returned untouched,
     * so every world keeps exactly the palette it had. Every replacement candidate is checked with
     * the SAME {@code MaterialSemantics.mayLead} call the palette guard
     * ({@code PaletteSemanticsContractTest}) makes - the catalogue's role filter is not the surface
     * language, and a role-only pick put van.sand on an ice shell and van.red_sand on a rocky
     * world. If nothing legal and non-salt exists, the salt crust is KEPT: it is at least a legal
     * deposit of this surface, and a wrong replacement is worse than the original.
     */
    private static PlanetMaterial nonSaltDeposit(PlanetPhysicalProfile profile,
                                                 PlanetMaterial candidate, long roleSeed,
                                                 PlanetColorTheme theme, PlanetMaterial primary) {
        if (!isSaltCrust(candidate) || profile == null) return candidate;
        // A ROCKY / BARREN world's deposit is WEATHERED ROCK - talus, scree, grit - in ACT-2's own
        // words, so a rock-family deposit is preferred there. Measured without this preference:
        // system_0002_planet_01 (SOLID_ROCKY) led with SEDIMENT 270 vs ROCK 254 and the guard
        // `redDustNeverLeadsOnARockyWorld` caught it.
        if (profile.surface() == PlanetSurface.SOLID_ROCKY
                || profile.surface() == PlanetSurface.SOLID_BARREN) {
            PlanetMaterial rock = firstLegalDeposit(profile, roleSeed, theme, true);
            if (rock != null) return rock;
        }
        PlanetMaterial any = firstLegalDeposit(profile, roleSeed, theme, false);
        return any != null ? any : candidate;
    }

    /** The first deposit candidate that is non-salt, legal for this surface, and (optionally) rock. */
    private static PlanetMaterial firstLegalDeposit(PlanetPhysicalProfile profile, long roleSeed,
                                                    PlanetColorTheme theme, boolean rockOnly) {
        for (int i = 6; i < 16; i++) {
            PlanetMaterial alt = themed(profile, MaterialRole.SEDIMENT, roleSeed + i, theme);
            if (alt == null || isSaltCrust(alt) || !legalDeposit(profile, alt)) continue;
            if (rockOnly && !MaterialSemantics.isRockFamily(MaterialSemantics.familyOf(alt))) {
                continue;
            }
            return alt;
        }
        for (MaterialSpec spec : MaterialCatalog.admissibleCandidatesFor(profile,
                MaterialRole.SEDIMENT)) {
            if (spec.family() == MaterialFamily.SOIL_SALT) continue;
            PlanetMaterial alt = PlanetMaterial.of(spec.id(), spec.family(), spec.blockId());
            if (!legalDeposit(profile, alt)) continue;
            if (rockOnly && !MaterialSemantics.isRockFamily(MaterialSemantics.familyOf(alt))) {
                continue;
            }
            return alt;
        }
        return null;
    }

    /** Exactly the predicate the palette contract test applies to a SEDIMENT role material. */
    private static boolean legalDeposit(PlanetPhysicalProfile profile, PlanetMaterial m) {
        return MaterialSemantics.mayLead(MaterialSemantics.familyOf(m), MaterialRole.SEDIMENT,
                profile.surface(), profile);
    }

    /** True for the evaporite crust family (the one material that must stay in its province). */
    private static boolean isSaltCrust(PlanetMaterial m) {
        return m != null && m.family() == MaterialFamily.SOIL_SALT;
    }

    private static PlanetMaterial legalize(PlanetPhysicalProfile profile, MaterialRole role,
                                           PlanetMaterial candidate,
                                           PlanetMaterial... fallbacks) {
        if (candidate == null) return null;
        PlanetSurface surface = profile == null ? null : profile.surface();
        if (!paletteAllowed(profile, role, candidate.id())) {
            candidate = null;
        }
        if (candidate != null && MaterialSemantics.mayLead(MaterialSemantics.familyOf(candidate),
                role, surface, profile)) {
            return candidate;
        }
        for (PlanetMaterial fallback : fallbacks) {
            if (fallback != null && paletteAllowed(profile, role, fallback.id())
                    && MaterialSemantics.mayLead(MaterialSemantics.familyOf(fallback), role,
                    surface, profile)) {
                return fallback;
            }
        }
        if (profile != null && role != null) {
            // A crystal blanket is VISIBLE, so a catalogue fallback must also clear the surface
            // language, not only the CRYSTAL role clause: an arid world has no crystal language,
            // and the role clause alone admitted one (measured: PlanetDistributionInvariantTest
            // counted 3 crystalline primaries on arid worlds after the fallback was introduced).
            boolean visible = role == MaterialRole.CRYSTAL
                    || role == MaterialRole.PRIMARY_SURFACE
                    || role == MaterialRole.SECONDARY_SURFACE;
            for (MaterialSpec spec : MaterialCatalog.admissibleCandidatesFor(profile, role)) {
                if (!paletteAllowed(profile, role, spec.id())) continue;
                MaterialSemanticFamily fam = MaterialSemantics.familyOf(spec);
                if (!MaterialSemantics.mayLead(fam, role, surface, profile)) continue;
                if (visible && !MaterialSemantics.mayLeadSurface(fam, surface, profile)) continue;
                return PlanetMaterial.of(spec.id(), spec.family(), spec.blockId());
            }
            // STAGE 6 tier 2, reused: on a very cold world every frozen material can fall outside
            // its strict climate window, so the strict set is empty. Widening the CLIMATE window
            // (never the family gate) is exactly what MaterialVariantField already does, and it is
            // the difference between an ice shell of packed ice and one of quartz sand.
            for (MaterialSpec spec : MaterialCatalog.temperatureRelaxedCandidatesFor(profile, role)) {
                if (!paletteAllowed(profile, role, spec.id())) continue;
                MaterialSemanticFamily fam = MaterialSemantics.familyOf(spec);
                if (!MaterialSemantics.mayLead(fam, role, surface, profile)) continue;
                if (visible && !MaterialSemantics.mayLeadSurface(fam, surface, profile)) continue;
                return PlanetMaterial.of(spec.id(), spec.family(), spec.blockId());
            }
            // WG PASS C: the desert and the barren worlds have a catalog-backed hardpan / sand
            // fallback so they can never fall through to an identity placeholder or a foreign rock.
            PlanetMaterial surfaceFallback = surfaceFallbackMaterial(profile, role);
            if (surfaceFallback != null) {
                return surfaceFallback;
            }
            // ACT-2 (measured IN GAME): the last tier used to be `return candidate`, i.e. a palette
            // that could not find an admissible material kept the ILLEGAL one. That is how a Forest
            // world whose theme resolved to a crystal block generated as a purple plain of
            // amethyst with grass only in the audit: every legal fallback was refused for that
            // climate, and the illegal candidate survived by default.
            //
            // A palette must still produce a block, and it must produce a block of THIS world's
            // own identity. The identity already HAS a canonical palette - PlanetMaterialSelector
            // maps PlanetSurface to it - so that is the last tier, not the rejected candidate.
            PlanetMaterial identity = identityMaterial(role, surface, profile);
            if (identity != null) {
                return identity;
            }
        }
        return candidate;
    }

    /**
     * WG PASS C (R1 DESERT / R2 BARREN): the palette whitelist. A desert palette may only carry
     * sand shades and the sandstone family; a barren palette only hardpan materials (pure sand /
     * red dust / calcite / dark rock are reserved for the small dune patches, features and cracks,
     * never the palette floor).
     */
    private static boolean paletteAllowed(PlanetPhysicalProfile profile, MaterialRole role,
                                          String id) {
        if (profile == null || id == null) return true;
        if (profile.surface() == PlanetSurface.SOLID_DESERT) {
            return MaterialSemantics.isDesertSurfaceMaterial(id);
        }
        if (profile.surface() == PlanetSurface.SOLID_BARREN) {
            // The CRYSTAL palette role is never elected on a barren column (SurfaceMaterialField
            // skips it) and keeps its crystalline identity so mayLead(CRYSTAL) stays satisfied.
            if (role == MaterialRole.CRYSTAL) return true;
            return MaterialSemantics.isBarrenHardpanMaterial(id)
                    && !id.equals("van.sand") && !id.equals("van.red_sand")
                    && !id.equals("us.red_dust") && !id.equals("van.calcite");
        }
        return true;
    }

    /** Deterministic pick of one catalog spec from a hardpan candidate list. */
    private static PlanetMaterial pick(long seed, String ns, long slot, String... ids) {
        long h = Seeds.derive3(seed, Seeds.hash(ns), slot, 7L, 11L);
        int idx = Math.min(ids.length - 1,
                (int) (Seeds.fraction(h, 1L) * ids.length));
        MaterialSpec sp = specById(ids[idx]);
        return sp == null ? null : PlanetMaterial.of(sp.id(), sp.family(), sp.blockId());
    }

    /** WG PASS C: catalog-backed last-resort surface material for desert and barren worlds. */
    private static PlanetMaterial surfaceFallbackMaterial(PlanetPhysicalProfile profile,
                                                          MaterialRole role) {
        if (profile == null || role == null) return null;
        String id = null;
        if (profile.surface() == PlanetSurface.SOLID_DESERT) {
            id = switch (role) {
                case PRIMARY_SURFACE, SECONDARY_SURFACE, SEDIMENT, SOIL -> "van.sand";
                default -> "van.sandstone";
            };
        } else if (profile.surface() == PlanetSurface.SOLID_BARREN) {
            id = switch (role) {
                case PRIMARY_SURFACE, SECONDARY_SURFACE -> "us.cracked_clay";
                case SEDIMENT, SOIL, ACCENT, RARE, CAVE, ORE_HOST -> "us.salt_crust";
                case CRATER -> "van.gravel";
                case CRYSTAL -> "us.crystalstone";
                default -> "van.sandstone";
            };
        }
        if (id == null) return null;
        MaterialSpec sp = specById(id);
        return sp == null ? null : PlanetMaterial.of(sp.id(), sp.family(), sp.blockId());
    }

    private static MaterialSpec specById(String id) {
        for (MaterialSpec s : MaterialCatalog.all()) {
            if (s.id().equals(id)) return s;
        }
        return null;
    }

    /**
     * ACT-2 - the material a surface's OWN canonical palette declares for a role.
     *
     * <p>Reads {@link com.modscreating.unlimitedspace.core.worldgen.materials.PlanetMaterialSelector}
     * (the existing PlanetSurface -&gt; palette authority), so a Forest is grass/dirt, a barren
     * world is stone/andesite, an ice shell is packed ice, and none of them can ever fall back to
     * a foreign block just because its climate window was empty.
     */
    private static PlanetMaterial identityMaterial(MaterialRole role, PlanetSurface surface,
                                                   PlanetPhysicalProfile profile) {
        if (role == null || surface == null || profile == null) return null;
        PlanetMaterialPalette p = PlanetMaterialSelector.paletteFor(surface, 0L);
        if (p == null) return null;
        return switch (role) {
            case PRIMARY_SURFACE -> p.surface();
            case SECONDARY_SURFACE, SOIL -> p.subsurface();
            case SEDIMENT -> p.sand();
            case DEEP_STONE, CAVE, ORE_HOST -> p.deepStone();
            case MOUNTAIN, CRATER, GEOTHERMAL, CRYSTAL -> p.subsurface();
            case ACCENT, RARE -> p.gravel();
        };
    }

    /** Surface override for a province, or the planet-wide primary surface. */
    public PlanetMaterial surfaceFor(GeologicalProvince province) {
        ProvinceMaterials per = provinceMaterials.get(province);
        if (per != null && per.hasSurface()) return per.surface();
        return primarySurface;
    }

    /** Accent override for a province, or the planet-wide accent. */
    public PlanetMaterial accentFor(GeologicalProvince province) {
        ProvinceMaterials per = provinceMaterials.get(province);
        if (per != null && per.hasAccent()) return per.accent();
        return accent;
    }

    /** Number of distinct resolved materials (diagnostics/tests). */
    public int distinctCount() {
        java.util.Set<String> ids = new java.util.HashSet<>();
        for (PlanetMaterial m : new PlanetMaterial[]{primarySurface, secondarySurface, deepStone,
                accent, rare, soil, sediment, oreHost, cave, mountain, crater, geothermal, crystal}) {
            if (m != null) ids.add(m.id());
        }
        for (ProvinceMaterials pm : provinceMaterials.values()) {
            if (pm.surface() != null) ids.add(pm.surface().id());
            if (pm.accent() != null) ids.add(pm.accent().id());
            if (pm.geothermal() != null) ids.add(pm.geothermal().id());
            if (pm.crater() != null) ids.add(pm.crater().id());
        }
        return ids.size();
    }
}
