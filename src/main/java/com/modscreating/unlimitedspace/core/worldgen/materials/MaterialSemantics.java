package com.modscreating.unlimitedspace.core.worldgen.materials;

import com.modscreating.unlimitedspace.core.planets.PlanetSurface;
import com.modscreating.unlimitedspace.core.worldgen.profile.PlanetPhysicalProfile;

/**
 * ACT V3.8 STAGE 2 - the semantic classification LAYER: material -&gt; family, and
 * (role, planet) -&gt; which families may LEAD.
 *
 * <p>This is the single new authority that separates the three concepts the ACT names:
 *
 * <pre>
 *   LEGAL                physically admissible          -&gt; MaterialRules.isCompatible   (unchanged)
 *   SEMANTICALLY SUITABLE  belongs to the thematic family  -&gt; this class                 (NEW)
 *   DOMINANT              the variant actually selected   -&gt; MaterialVariantField       (unchanged)
 * </pre>
 *
 * <h2>What it is NOT</h2>
 * It is not a second rule engine, not a second palette, and not a planet-type switch that
 * hard-codes one block. It answers exactly one question:
 * <em>"may a material of this semantic family be the DOMINANT surface of this role on a planet
 * with this surface class?"</em> It is a pure function of
 * {@code (MaterialSemanticFamily, MaterialRole, PlanetSurface)} - no seed, no coordinate, no
 * province, no column. The spatial layer stays entirely in {@link MaterialVariantField}.
 *
 * <h2>Why the DOMINANT gate is per ROLE and not per planet</h2>
 * V3.7's leak was a role-blind gate: red sand was legal, therefore it became a candidate for
 * {@code MOUNTAIN}, {@code SEDIMENT} and {@code CRATER} on a rocky world. Fixing it per role is
 * what keeps the fix local - the same material stays legal where it really belongs (a hot arid
 * erg) and is refused only where it would be semantically incoherent.
 *
 * <p>Pure domain: no Minecraft types.
 */
public final class MaterialSemantics {

    private MaterialSemantics() {}

    // ------------------------------------------------------------------ PASS C whitelists

    /**
     * WG PASS C (R1 DESERT): the ONLY blocks a desert column may stand on — the sand shades and
     * the sandstone family (plus the quicksand hazard placed by features). Gravel, stone,
     * terracotta and every other rock are explicitly absent.
     */
    public static boolean isDesertSurfaceMaterial(String id) {
        if (id == null) return false;
        return switch (id) {
            case "van.sand", "van.red_sand", "us.pale_sand", "us.amber_sand", "us.rust_sand",
                    "us.dark_sand", "us.quicksand", "van.sandstone", "van.red_sandstone",
                    "van.smooth_sandstone", "van.cut_sandstone", "van.chiseled_sandstone",
                    "van.smooth_red_sandstone", "van.cut_red_sandstone",
                    "van.chiseled_red_sandstone" -> true;
            default -> false;
        };
    }

    /**
     * WG PASS C (R2 BARREN): the hardpan palette a plate may be made of — cracked clay, salt
     * crust, rustrock, impactite, muted terracotta hardpan shades, sandstone, packed mud,
     * sparing dripstone/tuff and a little scree/sand. Plain stone and warm volcanic rock are
     * absent on purpose; dark crack-bottom blocks are listed separately in
     * {@link #isBarrenCrackMaterial(String)} because they live ONLY inside cracks.
     */
    public static boolean isBarrenHardpanMaterial(String id) {
        if (id == null) return false;
        return switch (id) {
            case "us.cracked_clay", "us.salt_crust", "us.rustrock", "us.impactite",
                    "van.sandstone", "van.terracotta", "van.white_terracotta",
                    "van.light_gray_terracotta", "van.orange_terracotta",
                    "van.yellow_terracotta", "van.brown_terracotta", "van.red_terracotta",
                    "van.clay", "van.mud", "van.dripstone", "van.tuff", "van.gravel",
                    "van.sand", "van.red_sand", "us.pale_sand", "us.amber_sand",
                    "us.rust_sand", "us.dark_sand", "us.red_dust" -> true;
            default -> false;
        };
    }

    /** WG PASS C (R2 BARREN): the dark blocks that may appear ONLY at a crack bottom. */
    public static boolean isBarrenCrackMaterial(String id) {
        return "van.deepslate".equals(id) || "us.astral_basalt".equals(id);
    }

    // ------------------------------------------------------------------ material -> family

    /**
     * The semantic family of one catalogue material.
     *
     * <p>Derived from the material's OWN declared metadata ({@link MaterialFamily},
     * {@link MaterialTag}, {@link MaterialVisualRole}) - never from a planet and never from a
     * display name. A material therefore has ONE semantic identity on every planet, which is what
     * makes the family a usable level to assert correlations on.
     */
    public static MaterialSemanticFamily familyOf(MaterialSpec spec) {
        if (spec == null) return MaterialSemanticFamily.ROCK;
        // ACT-2: what SETTLES OUT OF WATER is a seabed, whatever it is chemically. This has to be
        // decided before the family switch, because mud is filed under SOIL_RICH and would
        // otherwise be read as terrestrial soil (the "grass on the sea floor" defect).
        if (spec.hasTag(MaterialTag.MARINE)) return MaterialSemanticFamily.MARINE_DEPOSIT;
        MaterialFamily f = spec.family();
        // ACT-2: a dark rock that DECLARES itself volcanic is volcanic dark rock. `us.astral_basalt`
        // is filed ROCK_DARK (its family drives admissibility, which is deliberately unchanged), but
        // on a volcanic world it is the primary the edifice is built of - reading it as generic
        // DARK_ROCK diluted the volcanic language below its guard.
        if (f == MaterialFamily.ROCK_DARK && spec.hasTag(MaterialTag.VOLCANIC)) {
            return MaterialSemanticFamily.VOLCANIC_DARK;
        }
        // 1. The unambiguous, physically defining cases come first.
        if (f != null) {
            switch (f) {
                case ICE: return MaterialSemanticFamily.FROZEN_ICE;
                case SOIL_FROZEN: return MaterialSemanticFamily.FROZEN_SNOW;
                case ROCK_FROZEN: return MaterialSemanticFamily.FROZEN_ROCK;
                case CRYSTAL:
                case ROCK_CRYSTALLINE: return MaterialSemanticFamily.CRYSTALLINE;
                case SOIL_ASH: return MaterialSemanticFamily.VOLCANIC_ASH;
                case ROCK_SULFURIC: return MaterialSemanticFamily.VOLCANIC_ASH;
                // ACT V3.8 STAGE 4: a POROUS + REGOLITH volcanic rock is loose EJECTA (cinder,
                // scoria, ash) and mantles a plain; a dense one is solidified lava. Filing both as
                // VOLCANIC_DARK is what left the SEDIMENT role of a volcanic world with no loose
                // volcanic material to offer.
                case ROCK_VOLCANIC: return isLooseEjecta(spec)
                        ? MaterialSemanticFamily.VOLCANIC_ASH
                        : MaterialSemanticFamily.VOLCANIC_DARK;
                case ROCK_BASALTIC: return MaterialSemanticFamily.VOLCANIC_DARK;
                case SAND:
                case SAND_PALE:
                case SAND_DARK: return MaterialSemanticFamily.SAND;
                // Ferruginous sand / dust is a REGOLITH reading, not a quartz erg reading.
                case SAND_RED: return MaterialSemanticFamily.RED_DUST;
                case SOIL_DRY:
                case SOIL_RICH: return MaterialSemanticFamily.ORGANIC;
                case ROCK_METALLIC: return MaterialSemanticFamily.MINERAL_ROCK;
                case ROCK_IMPACT: return MaterialSemanticFamily.DARK_ROCK;
                case ROCK_DARK: return MaterialSemanticFamily.DARK_ROCK;
                case ROCK_LIGHT: return MaterialSemanticFamily.ROCK;
                case ORE_HOST: return MaterialSemanticFamily.MINERAL_ROCK;
                // ACT V3.8 STAGE 3: the SEDIMENTARY super-family is NOT one thing. A LOOSE,
                // uncemented deposit is sediment; a COHESIVE / LAYERED bed is competent ROCK.
                // The STAGE 0 audit measured the cost of conflating them: calcite became 34.9% of a
                // desert's primary surface, because a limestone bed was being read as an erg.
                case ROCK_SEDIMENTARY: return sedimentOrCementedRock(spec);
                case SOIL_SALT: return MaterialSemanticFamily.SEDIMENT;
                default: break;
            }
        }
        // 2. A molten material is a FEATURE, whatever family it was filed under.
        if (spec.hasTag(MaterialTag.MOLTEN)) return MaterialSemanticFamily.LAVA;
        // 3. Then the compositional tags, for the sedimentary / granular families.
        if (spec.hasTag(MaterialTag.IGNEOUS) && spec.hasTag(MaterialTag.VOLCANIC)) {
            return MaterialSemanticFamily.VOLCANIC_DARK;
        }
        if (spec.hasTag(MaterialTag.CRYSTALLINE) || spec.hasTag(MaterialTag.SILICEOUS)) {
            return MaterialSemanticFamily.CRYSTALLINE;
        }
        if (f == null || f.superFamily() == MaterialFamily.MaterialSuperFamily.GRANULAR) {
            return MaterialSemanticFamily.SAND;
        }
        if (f.superFamily() == MaterialFamily.MaterialSuperFamily.SEDIMENTARY) {
            return sedimentOrCementedRock(spec);
        }
        if (f.superFamily() == MaterialFamily.MaterialSuperFamily.ORGANIC) {
            return MaterialSemanticFamily.ORGANIC;
        }
        if (f.superFamily() == MaterialFamily.MaterialSuperFamily.CRYSTALLINE) {
            return MaterialSemanticFamily.CRYSTALLINE;
        }
        return MaterialSemanticFamily.ROCK;
    }

    private static boolean isLooseEjecta(MaterialSpec spec) {
        if (spec == null) return false;
        return (spec.hasTag(MaterialTag.POROUS) || spec.hasTag(MaterialTag.REGOLITH))
                && !spec.hasTag(MaterialTag.COHESIVE) && !spec.hasTag(MaterialTag.DENSE);
    }

    /**
     * ACT V3.8 STAGE 3 - loose deposit or competent bed?
     *
     * <p>The catalogue files a genuinely mixed set under {@code ROCK_SEDIMENTARY}:
     *
     * <pre>
     *   van.gravel     LOOSE, REGOLITH                     -> uncemented clast deposit
     *   van.calcite    CALCAREOUS, LAYERED, COHESIVE       -> a limestone BED (competent rock)
     *   van.terracotta DRY, SEDIMENTARY, LAYERED, COHESIVE -> a cemented BED
     *   van.sandstone  DRY, SEDIMENTARY, LAYERED           -> a cemented BED
     * </pre>
     *
     * <p>Reading all four as {@link MaterialSemanticFamily#SEDIMENT} is what let a limestone bed
     * become the dominant surface of a sand world. The distinction is drawn from the material's own
     * declared tags - not from a block id and not from a planet - so it is a property of the
     * material, identical on every world.
     */
    private static MaterialSemanticFamily sedimentOrCementedRock(MaterialSpec spec) {
        if (spec == null) return MaterialSemanticFamily.SEDIMENT;
        boolean cemented = spec.hasTag(MaterialTag.COHESIVE)
                || spec.hasTag(MaterialTag.LAYERED)
                || spec.hasTag(MaterialTag.CALCAREOUS);
        boolean loose = spec.hasTag(MaterialTag.LOOSE) || spec.hasTag(MaterialTag.REGOLITH);
        // Loose wins when a material declares BOTH, because a clast deposit is still a deposit.
        if (loose) return MaterialSemanticFamily.SEDIMENT;
        // ACT-2: a cemented bed is its own family - competent enough to be a cliff, but it is a
        // DEPOSIT, not the planet's bedrock (see SEDIMENTARY_ROCK).
        return cemented ? MaterialSemanticFamily.SEDIMENTARY_ROCK : MaterialSemanticFamily.SEDIMENT;
    }

    // ------------------------------------------------------------------ (role, planet) -> may lead

    /**
     * THE V3.8 GATE: may a material of this semantic family be the <b>dominant</b> surface of this
     * {@link MaterialRole} on a planet with this {@link PlanetSurface}?
     *
     * <p>Pure, total, and deliberately small. It is a FUNCTION of the semantic triple only - it
     * reads no seed, no coordinate, no province and no column - so the spatial behaviour stays
     * entirely inside {@link MaterialVariantField} and this class can never become a second
     * spatial authority.
     *
     * <h2>Reading the table</h2>
     * <ul>
     *   <li>{@link MaterialRole#PRIMARY_SURFACE} / {@link MaterialRole#SECONDARY_SURFACE} are
     *       answered by the PLANET's surface class, because a planet's dominant language is a
     *       property of the planet;</li>
     *   <li>every other role is answered by the ROLE's own physical meaning, which is the same on
     *       every planet: a <b>substrate</b> role is about the rock or the deposit the column is
     *       standing on, so it is restricted to families that can BE that substrate;</li>
     *   <li>LAVA is never a dominant substrate anywhere: molten rock is a vent feature. This is
     *       what makes STAGE 4's "lava remains a feature" structural instead of tuned.</li>
     * </ul>
     */
    public static boolean mayLead(MaterialSemanticFamily family, MaterialRole role,
                                 PlanetSurface surface) {
        return mayLead(family, role, surface, null);
    }

    /**
     * ACT-Q PHASE B - the same table, with the PLANET's continuous profile as an extra input.
     *
     * <p>The two-argument form answers from the surface CLASS alone. That is right for the
     * dominant blanket of a barren world, but it is blind to one real distinction: a
     * {@code SOLID_ROCKY} world can be a barren highland or a habitable world with soil, rivers
     * and forest. Both carry the same surface class, so a class-only table answered "rock" for
     * both - which is exactly why an earthlike world was measured 100% stone (see
     * {@code docs/diag/PALETTE-PATHS.md}).
     *
     * <p>The profile is used ONLY for that one distinction, through the EXISTING
     * {@link com.modscreating.unlimitedspace.core.worldgen.fluids.OceanEcology#hasLiquid()}
     * authority the hydrology already reads. No new classifier, no new threshold.
     */
    public static boolean mayLead(MaterialSemanticFamily family, MaterialRole role,
                                 PlanetSurface surface, PlanetPhysicalProfile profile) {
        if (family == null || role == null) return false;
        // Molten rock is a FEATURE, never the dominant substrate of any role on any planet.
        if (family == MaterialSemanticFamily.LAVA) return false;

        return switch (role) {
            case PRIMARY_SURFACE, SECONDARY_SURFACE -> mayLeadSurface(family, surface, profile);
            // A mountain / high-relief substrate is competent rock. Loose sand or a frozen plain
            // is emphatically not the substrate of a cliff - the V3.6 lesson that a frozen block
            // must never render a mountain. ACT-Q: "competent rock" is not enough on its own -
            // the rock must belong to the planet's own language, or a volcanic edifice is built
            // of SANDSTONE (measured: 13% of VOLCANIC_system_0000_planet_00's mountain provinces).
            case MOUNTAIN -> mayLeadMountain(family, surface, profile);
            // Sediment is loose or clastic DEPOSIT material, but WHICH loose material leads a
            // deposit is a property of the planet, not of the role alone:
            //   a volcanic plain is mantled in ASH and TUFF, not in pale dune sand
            //   an ice shell's drift is snow and firn, not quartz sand
            //   an arid or fluvial world is aeolian sand and sorted clasts
            // Measured consequence of ignoring this: van.sand reached 41% of a volcanic world,
            // because the SEDIMENT role is the elected role on 41% of its columns.
            case SEDIMENT -> mayLeadSediment(family, surface, profile);
            // A thermal surface is the volcanic substrate, or the ash it falls as - and on a world
            // with no volcanic language at all it is the BARE ROCK of the vent, which is exactly
            // what MaterialVariantField's GEOTHERMAL -> MOUNTAIN fallback already assumes
            // (measured: ice shells and rocky worlds resolved van.dripstone, a limestone, and the
            // palette could not replace it because no role material of theirs was admissible).
            // ACT-2: an ash substrate is the language of a VOLCANIC world. On a rocky world a
            // geothermal province was therefore painted in volcanic ash and became its LEADING
            // surface family (measured: VOLCANIC_ASH 171 columns vs MINERAL_ROCK 127 on
            // ROCKY_system_0007_planet_01, seed 19234). A geothermal pocket on a non-volcanic
            // world is its own bare rock, which is what mayLeadMountain already answers.
            case GEOTHERMAL -> (family == MaterialSemanticFamily.VOLCANIC_ASH
                    && surface == PlanetSurface.SOLID_VOLCANIC)
                    || mayLeadMountain(family, surface, profile);
            // Crater floors are impact ejecta and bedrock, not sand.
            //
            // ACT-2: a crater is dug into the planet's OWN rock, so the role reads the same
            // language as a mountain, plus glass/crystal ejecta. Measured defect of the previous
            // `isRockFamily` test: the CRATER province's surface override resolved to van.calcite
            // on a VOLCANIC world (13.2% of the surface) and on an ICE shell (14.4%) - a limestone
            // bed is competent rock, but it is not what a volcano or an ice shell is made of.
            // ACT-2: FOREST and BARREN require their own bedrock in a crater; a ROCKY world keeps
            // the wider reading, because an iron-rich regolith filling a crater is real geology
            // (and the guard MaterialSemanticCoherenceTest.redDustIsConditionalOnIronContext
            // asserts exactly that).
            // ACT-3: a cemented shallow BED is not what an impact exposes - an impact digs into
            // bedrock. `isRockFamily` includes SEDIMENTARY_ROCK (a mesa's bench), so the wider
            // reading above let van.calcite be a crater rock on SOLID_ROCKY, which is exactly what
            // Act2SemanticContractTest forbids. The red-regolith reading the comment above protects
            // is a DIFFERENT role (ACCENT/SEDIMENT) and is untouched.
            case CRATER -> surface == PlanetSurface.SOLID_FOREST
                    ? isBedrock(family)
                    : surface == PlanetSurface.SOLID_BARREN
                    // R2 BARREN BADLANDS: an impact crater digs into the sedimentary beds, its
                    // ejecta (impactite, DARK_ROCK) and the red/sandy fill - not grey stone.
                    ? (family == MaterialSemanticFamily.DARK_ROCK
                            || family == MaterialSemanticFamily.SEDIMENT
                            || family == MaterialSemanticFamily.RED_DUST)
                    // WG PASS C (R1 DESERT): a desert crater is a sand / sandstone bowl - sand-family
                    // only, never a foreign rock blanket.
                    : (surface == PlanetSurface.SOLID_DESERT
                            && (family == MaterialSemanticFamily.SAND
                                || family == MaterialSemanticFamily.RED_DUST
                                || family == MaterialSemanticFamily.SEDIMENTARY_ROCK))
                            || (mayLeadMountain(family, surface, profile)
                            && family != MaterialSemanticFamily.SEDIMENTARY_ROCK)
                            || family == MaterialSemanticFamily.CRYSTALLINE;
            // Soil is the organic reading, or frozen soil / sorted sediment on a cold or dry world.
            // ACT-2: a seabed's "soil" is its OOZE, not a lawn. The SOIL role is elected on real
            // columns of an ocean world too, and while it accepted the ORGANIC family as a whole
            // the seabed was painted with grass and dirt (measured: 553 of 2156 sub-sea columns on
            // OCEANIC_system_0001_planet_01, 1551 of 2153 on OCEANIC_system_0002_planet_00).
            //
            // PROG RUN 4: MARINE_DEPOSIT (mud / clay) was admitted here for EVERY surface class,
            // which is how a FOREST became a mudflat: measured 44.7% van.mud + 6.8% van.clay on
            // FOREST_system_0013_planet_01, arriving through the SOIL role's variant table. The
            // clause now follows the SAME surface authority as the blanket: ooze may lead the soil
            // role only where it may lead the SURFACE (the sea floor). A lake bed inside a forest
            // is real, but it is a patch of SEDIMENT, never the world's soil.
            //
            // The OTHER half of the ocean fix is NOT here on purpose. The sea floor measured 60.2%
            // van.clay + 36.5% van.mud because the SOIL role was being ELECTED on a world that is
            // entirely under water - a role-election defect, not a legality defect. It is fixed at
            // its source in SurfaceMaterialField.roleAt, which now routes an OCEANIC column's
            // waterlogged lowland to SEDIMENT. Keeping ooze legal for SOIL here is what keeps the
            // palette's own SOIL resolution admissible on an ocean world, which
            // PaletteSemanticsContractTest requires.
            case SOIL -> (family == MaterialSemanticFamily.ORGANIC
                            && surface != PlanetSurface.OCEANIC
                            && surface != PlanetSurface.SOLID_BARREN)
                    || family == MaterialSemanticFamily.FROZEN_SNOW
                    || (family == MaterialSemanticFamily.MARINE_DEPOSIT
                            && surface == PlanetSurface.OCEANIC)
                    || family == MaterialSemanticFamily.SEDIMENT
                    // R2 BARREN BADLANDS: the Barren soil role is cracked clay, sand, red sand
                    // and the sedimentary bed itself - never organic.
                    || (surface == PlanetSurface.SOLID_BARREN
                            && (family == MaterialSemanticFamily.SAND
                                || family == MaterialSemanticFamily.RED_DUST
                                || family == MaterialSemanticFamily.MARINE_DEPOSIT
                                || family == MaterialSemanticFamily.SEDIMENTARY_ROCK))
                    // WG PASS C (R1 DESERT): a desert has no organic soil - its SOIL column is sand.
                    || (surface == PlanetSurface.SOLID_DESERT
                            && (family == MaterialSemanticFamily.SAND
                                || family == MaterialSemanticFamily.RED_DUST))
                    // R1: a crystal world has no soil; its SOIL columns are crystal crust too.
                    || (crystalWorld(profile)
                            && (family == MaterialSemanticFamily.CRYSTALLINE
                                || family == MaterialSemanticFamily.SPIRE_ROCK))
                    // R1: on a rocky world the SOIL role resolves to the planet's own regolith
                    // rock (the palette's rocky.subsurface). A rocky world has no living soil to
                    // fall back to, so its own rock is the only legal soil substrate; this keeps
                    // the palette's SOIL resolution admissible without opening rock soil to any
                    // other surface class (forest soil stays organic, ice stays frozen, ...).
                    || (surface == PlanetSurface.SOLID_ROCKY
                            && (family == MaterialSemanticFamily.ROCK
                                || family == MaterialSemanticFamily.SEDIMENTARY_ROCK));
            // A crystal role is crystalline, by definition - and ACT V4 adds the OTHER crystalline
            // reading: structural spire rock, the material a spire's own body is made of. The
            // terrain's spire signal elects this role, so the family has to be able to lead it.
            case CRYSTAL -> family == MaterialSemanticFamily.CRYSTALLINE
                    || family == MaterialSemanticFamily.SPIRE_ROCK
                    // WG PASS C (R1 DESERT): a desert column is sand/sandstone even if the crystal
                    // channel elects this role - no crystal or foreign block on a desert surface.
                    || (surface == PlanetSurface.SOLID_DESERT
                            && (family == MaterialSemanticFamily.SAND
                                || family == MaterialSemanticFamily.SEDIMENTARY_ROCK));
            // Underground / bulk roles are pure geology and are never restricted by the surface
            // class: a basalt cavern under a glacier is real, and the surface veto must not reach
            // the deep fill.
            //
            // ACT-2: with ONE exception, because the deep fill is not always invisible. The
            // landform-exposure path puts the DEEP STONE on the surface inside a ravine, so on a
            // Forest or a barren world a calcite DEEP_STONE is a white limestone scar in the
            // reported frame - the last 1.2% of calcite left on a Forest after the blanket was
            // fixed. Those two identities therefore require their own BEDROCK in that role.
            //
            // ACT-2, generalized: the deep stone is the SAME rock language as the planet's
            // mountains. Measured before this rule: 16.2% calcite on VOLCANIC_system_0000_planet_00
            // (white limestone patches on a volcano - the original report) and 14.4% on
            // ICE_system_0000_planet_03 (the "chalk ice" frame). A limestone bed is not the crust
            // of a volcano, an ice shell or a living world.
            case DEEP_STONE -> mayLeadMountain(family, surface, profile)
                    || mayLeadSurface(family, surface, profile);
            // A rare accent is a patch of the planet's own geology, not a fragment of a foreign
            // blanket. Igneous, glassy, crystalline and volcanic accents stay available everywhere
            // (an obsidian vein, a magma pocket, a crystal geode); a SEDIMENTARY BED, a sand sheet
            // or living soil may only be an accent on a world whose own language already contains
            // it. Measured before this rule: 16.2% calcite accents on a volcano and 14.4% on an
            // ice shell - both arrived through `zone.slot`.
            //
            // ACT-3: SAND and RED_DUST are back inside the "own language" set. They were widened to
            // "available everywhere" in ACT-2 in an attempt to make
            // MaterialSemanticCoherenceTest.redDustIsConditionalOnIronContext pass; the measurement
            // says that attempt FAILED (the guard still fails, at HEAD and at c9a47ae alike) and it
            // COST a passing test: with red dust and sand legal as accents on any world, a ROCKY
            // world's high-rock-exposure half picked up enough non-rock accent material that
            // MaterialSemanticDistributionTest.familyLevelCorrelationsHold inverted (low=0.548
            // high=0.511). The honest reading is that the red-dust guard is broken for a different
            // reason - the context is admitted (redDustContext returns true) yet no red material is
            // elected, so the leak is downstream of this table - and widening the accent rule to
            // chase it was treating a symptom. Reverted, with the original measurement kept.
            case ACCENT -> (family == MaterialSemanticFamily.SEDIMENTARY_ROCK
                    || family == MaterialSemanticFamily.SAND
                    || family == MaterialSemanticFamily.RED_DUST
                    || family == MaterialSemanticFamily.ORGANIC)
                    ? mayLeadSurface(family, surface, null)
                    : true;
            case CAVE, ORE_HOST, RARE -> true;
        };
    }

    /**
     * Which loose material leads the SEDIMENT role on a planet with this surface class.
     *
     * <p>The role is elected by the real dune / lake / river signals, so it can carry a large share
     * of any world - measured at 99.8% of a desert and 41.2% of a volcanic planet. The DEPOSIT that
     * fills it therefore has to be the planet's own loose material, otherwise the role's own
     * majority silently paints a world in a foreign language.
     *
     * <p>ACT-N IDENTITY IS AUTHORITY: ferruginous regolith leads a deposit only where the planet's OWN
     * geology is a loose aeolian surface — an erg (SOLID_DESERT) or a sand sea (OCEANIC). It is
     * forbidden on a rocky highland, whose loose material is WEATHERED ROCK (talus, scree, grit),
     * and on an ice shell, whose drift is snow and firn.
     *
     * <p>Why this is an authority fix and not a threshold: the previous early return
     * {@code RED_DUST && surface != SOLID_VOLCANIC -> true} answered "is this planet hot and arid?"
     * (CLIMATE) instead of "what IS this planet?" (GEOLOGY), so a SOLID_ROCKY world at 330 K with
     * duneWeight 0.719 elected SEDIMENT on 60.3% of its columns and red dust took 40.3% of the whole
     * surface (measured, seed 19234, {@code ROCKY_system_0000_planet_01}). No share threshold is
     * introduced here: the material stays fully legal in the roles it belongs to (ACCENT / RARE /
     * CRATER / DEEP_STONE / CAVE / ORE_HOST, all unrestricted) and still enters the deposit table
     * as an earned, context-gated variant — it simply cannot LEAD a world whose geology is rock.
     */
    private static boolean mayLeadSediment(MaterialSemanticFamily family, PlanetSurface surface) {
        return mayLeadSediment(family, surface, null);
    }

    /**
     * R1: is this a CRYSTAL world? The crystal identity deliberately shares
     * {@link PlanetSurface#SOLID_ROCKY} (as the architecture already did through the 0.60
     * {@code crystalAbundance} promotion in {@code PlanetSurfaceMode.of}), and the forced
     * abundance of {@code PlanetType.CRYSTAL} sits far above this line. Every crystal-specific
     * blanket clause keys on this single predicate, so an ordinary rocky world (abundance well
     * below it) is untouched.
     */
    public static boolean crystalWorld(PlanetPhysicalProfile p) {
        return p != null && p.surface() == PlanetSurface.SOLID_ROCKY
                && p.crystalAbundance() >= 0.65;
    }

    private static boolean mayLeadSediment(MaterialSemanticFamily family, PlanetSurface surface,
                                          PlanetPhysicalProfile profile) {
        if (crystalWorld(profile)) {
            // A crystal world's loose cover is crystal scree / druse, never sand, soil or red dust.
            return family == MaterialSemanticFamily.CRYSTALLINE
                    || family == MaterialSemanticFamily.SPIRE_ROCK;
        }
        if (surface == null) {
            return family == MaterialSemanticFamily.SAND
                    || family == MaterialSemanticFamily.SEDIMENT;
        }
        return switch (surface) {
            // A volcanic plain is mantled in ash, tuff and other loose ejecta. It is NOT an erg:
            // quartz sand is a warm SEDIMENTARY deposit, so a volcanic surface must never be
            // blanketed by it - only ash / tuff / cinder may lead the deposit role here.
            case SOLID_VOLCANIC -> family == MaterialSemanticFamily.VOLCANIC_ASH;
            // An ice shell's drift is snow, firn and sorted clasts - quartz sand is a warm-world
            // deposit and an ice shell has no erg to speak of.
            case SOLID_ICE -> family == MaterialSemanticFamily.FROZEN_SNOW
                    || family == MaterialSemanticFamily.SEDIMENT;
            // ACT V3.8 STAGE 5: a rocky world has no erg. Its loose material is WEATHERED ROCK -
            // talus, scree, grit - so the role is led by the rock family and NOT by dune sand.
            // Measured consequence of ignoring this: van.sand reached 92.8% of a rocky surface,
            // because the SEDIMENT role is elected on 92.8% of its columns and pale sand was the
            // only candidate left standing.
            // PROG RUN 5 - AN IRON-RICH ROCKY WORLD MAY CARRY A FERRUGINOUS REGOLITH.
            //
            // The defect this closes, found while clearing the five long-standing test debts: the
            // ACT V3.8 STAGE 5 clause here forbade every red family on SOLID_ROCKY to stop a sand
            // sea, and it did so unconditionally. But the architecture already owns the exact
            // predicate that separates a rocky world which has EARNED a red regolith from one that
            // has not - `redDustContext`, which demands arid AND warm AND (iron-rich OR an erg).
            // `MaterialSemanticCoherenceTest.redDustIsConditionalOnIronContext` asserts precisely
            // that distinction, and its clause (b) - an iron-rich arid rocky world must still be
            // able to use red regolith - measured `[V3.8-R10] iron-rich red share = 0.0` for as
            // long as this clause was absolute.
            //
            // So the family is admitted only where the planet's own gate says it is earned. The
            // V3.8 lesson is NOT weakened: a rocky world without an iron context still refuses the
            // whole red family, which is exactly what clause (a) of the same guard measures.
            case SOLID_ROCKY -> family == MaterialSemanticFamily.ROCK
                    || family == MaterialSemanticFamily.DARK_ROCK
                    || family == MaterialSemanticFamily.SEDIMENT
                    // WG POLISH (ROCKY): the weathered beds (terracotta / sandstone / dripstone)
                    // also fill the loose scree role on a rocky world (see rockyTextural).
                    || (profile != null && family == MaterialSemanticFamily.SEDIMENTARY_ROCK)
                    || (organicCover(profile) && family == MaterialSemanticFamily.ORGANIC)
                    || (family == MaterialSemanticFamily.RED_DUST
                            && profile != null && profile.metallicity() >= 0.35);
            // ACT-2: a forest's deposit role is leaf litter and washed soil, then river sand.
            // Bare rock grit is NOT what a living world's hollows fill with.
            case SOLID_FOREST -> family == MaterialSemanticFamily.ORGANIC
                    || family == MaterialSemanticFamily.SEDIMENT
                    || family == MaterialSemanticFamily.SAND;
            // ACT-2: a barren world has no sorting agent at all - no water, no wind that can move
            // a dune. Its only loose material is impact and thermal REGOLITH: gravel / talus.
            // R2 BARREN BADLANDS: the badlands deposit is clay (cracked clay flats), gravel /
            // scree, sand and red sand (dune patches) - not a single grey regolith.
            case SOLID_BARREN -> family == MaterialSemanticFamily.SEDIMENT
                    || family == MaterialSemanticFamily.SAND
                    || family == MaterialSemanticFamily.RED_DUST
                    || family == MaterialSemanticFamily.MARINE_DEPOSIT;
            // ACT-N: the erg and the sand sea are the two places where ferruginous regolith is the
            // planet's OWN loose material, so there it may lead the deposit role (still additionally
            // gated by MaterialSemantics.redDustContext inside MaterialVariantField, so it stays an
            // earned reading rather than a default).
            case SOLID_DESERT, OCEANIC, GASEOUS ->
                    family == MaterialSemanticFamily.SAND
                            || family == MaterialSemanticFamily.SEDIMENT
                            // ACT-2: the sea floor's own loose material.
                            || family == MaterialSemanticFamily.MARINE_DEPOSIT
                            || family == MaterialSemanticFamily.RED_DUST;
        };
    }

    /**
     * ACT-Q PHASE B - does this planet actually carry an organic cover?
     *
     * <p>Reads the EXISTING character authority: {@code PlanetCharacterWeights.of(profile)}
     * grants a non-zero organic weight only when the water phase allows liquid AND the surface
     * temperature is inside the biological window. Nothing is re-derived here and no new threshold
     * is introduced - the question "can this world grow soil" already has exactly one answer in
     * the tree, and this is it.
     */
    public static boolean organicCover(PlanetPhysicalProfile p) {
        if (p == null) return false;
        return com.modscreating.unlimitedspace.core.worldgen.character.PlanetCharacterWeights
                .of(p).organicWeight() > 0.0;
    }

    /**
     * Whether a family belongs to the dominant language of a planet with this surface class.
     *
     * <p>This generalizes the old {@code coherentForSurface} visual-role veto, which the STAGE 0
     * audit showed both under- and over-reached: it let {@code red_sand} and {@code calcite} lead a
     * desert while only the PRIMARY role was consulted at all.
     */
    public static boolean mayLeadSurface(MaterialSemanticFamily family, PlanetSurface surface) {
        return mayLeadSurface(family, surface, null);
    }

    /**
     * ACT-Q PHASE B - surface language with the planet's continuous profile.
     *
     * <p>Two corrections to the class-only table, both of them measured in
     * {@code docs/diag/PALETTE-PATHS.md} and both phrased as "the class is too coarse", never as
     * "loosen the rule":
     *
     * <ul>
     *   <li><b>OCEANIC</b> - the visible surface of an ocean world is its SEAFLOOR, which is
     *       organic ooze / clay / mud. The class-only table did not list {@code ORGANIC}, so every
     *       ocean world was 77-100% "forbidden" by its own authority while looking perfectly
     *       correct. The family is admitted here; the generator's measured output (mud/clay) does
     *       not change.</li>
     *   <li><b>SOLID_ROCKY with an organic cover</b> - a habitable world and a barren highland
     *       share one surface class. Where the planet really can hold surface liquid (the existing
     *       {@link com.modscreating.unlimitedspace.core.worldgen.fluids.OceanEcology} authority),
     *       the blanket is soil and vegetation, not bare stone. A dry rocky world is unaffected
     *       because the cover is false there.</li>
     * </ul>
     */
    public static boolean mayLeadSurface(MaterialSemanticFamily family, PlanetSurface surface,
                                         PlanetPhysicalProfile profile) {
        if (surface == null) return true;
        if (family == null) return false;
        // R1: a CRYSTAL world's blanket is crystalline by definition. No sand, red dust, ice,
        // soil/organic, calcite or sedimentary bed may lead it; only crystal rock (and the
        // structural spire rock of its obelisks).
        if (crystalWorld(profile)) {
            return family == MaterialSemanticFamily.CRYSTALLINE
                    || family == MaterialSemanticFamily.SPIRE_ROCK;
        }
        // ACT-Q/R: a crystalline SURFACE language is not the language of an arid plain. This is the
        // planet-level coherence the distribution audit measures
        // (PlanetDistributionInvariantTest.CRYSTAL_PRIMARY_ON_ARID, `arid = humidity < 0.30`); it
        // lives here, at the authority, because the audit saw 37 columns violate it once the
        // palette fallback could introduce a crystalline material on a world whose own language
        // had been refused. The CRYSTAL ROLE is untouched: a spire in a crystal province is still
        // crystalline by definition.
        if (family == MaterialSemanticFamily.CRYSTALLINE
                && profile != null && profile.humidity() < 0.30) {
            return false;
        }
        return switch (surface) {
            // The dominant language of a desert is its sediment. A rock outcrop is legal geology
            // and still belongs to the MOUNTAIN / SECONDARY roles, not to the blanket.
            case SOLID_DESERT -> family == MaterialSemanticFamily.SAND
                    || family == MaterialSemanticFamily.SEDIMENT
                    // ACT-2: a badland bench / a sandstone plateau IS the desert's own bedrock.
                    || family == MaterialSemanticFamily.SEDIMENTARY_ROCK
                    || family == MaterialSemanticFamily.RED_DUST;
            // A volcanic world leads with dark, cooled and ash volcanic rock.
            case SOLID_VOLCANIC -> family == MaterialSemanticFamily.VOLCANIC_DARK
                    || family == MaterialSemanticFamily.VOLCANIC_ASH
                    || family == MaterialSemanticFamily.DARK_ROCK;
            // An ice shell leads with snow, ice and frozen ground. Rock appears only where the
            // rock-exposure signal earns it, which is the MOUNTAIN role's business.
            case SOLID_ICE -> family == MaterialSemanticFamily.FROZEN_ICE
                    || family == MaterialSemanticFamily.FROZEN_SNOW
                    || family == MaterialSemanticFamily.FROZEN_ROCK;
            // A rocky world leads with rock and mineral rock. Where the planet actually carries an
            // organic cover (liquid water is possible), the visible blanket is soil / vegetation:
            // a habitable world must never read as bare stone.
            // ACT-2: a cemented bed is NOT the blanket of a rocky world - it is what a canyon wall
            // and a mesa are made of (the MOUNTAIN role). Measured before this split: 28.5% calcite
            // on ROCKY_system_0000_planet_02, i.e. a Mars-like world painted in white limestone.
            // PROG RUN 5: the deposit role follows the SAME earned reading as the surface role,
            // because the ferruginous regolith of an iron-rich rocky world IS its loose material.
            // Same gate, same reasoning, same protection of the V3.8 lesson - see `mayLeadSurface`.
            case SOLID_ROCKY -> isBedrock(family)
                    || family == MaterialSemanticFamily.CRYSTALLINE
                    || family == MaterialSemanticFamily.VOLCANIC_DARK
                    // WG POLISH (ROCKY): with a real planet profile the rocky language also admits
                    // its weathered beds (terracotta / sandstone / dripstone) and its grey-province
                    // tuff (see MaterialVariantField.rockyTextural). The class-only table keeps
                    // refusing them, so calcite can still never be the class-level blanket.
                    || (profile != null
                            && (family == MaterialSemanticFamily.SEDIMENTARY_ROCK
                                || family == MaterialSemanticFamily.VOLCANIC_ASH))
                    || (organicCover(profile)
                            && (family == MaterialSemanticFamily.ORGANIC
                                || family == MaterialSemanticFamily.SAND
                                || family == MaterialSemanticFamily.SEDIMENT))
                    // PROG RUN 5 fix: ferruginous regolith may appear on a genuinely IRON-rich rocky
                    // world - metallicity, NOT the broader redDustContext that also admits a crystal
                    // (mineralAbundance) or erg reading. An iron-rich arid world still paints red
                    // regolith (MaterialSemanticCoherenceTest.redDustIsConditionalOnIronContext (b)),
                    // but a crystal-rich or yardang rocky world no longer gets red dust forced to the
                    // surface leader (RockyIdentityContractTest.redDustNeverLeadsOnARockyWorld, which
                    // failed on system_0007_planet_01: RED_DUST=195 vs VOLCANIC_DARK=192). The
                    // iron-only gate keeps red dust a local tint, never the blanket.
                    || (family == MaterialSemanticFamily.RED_DUST
                            && profile != null && profile.metallicity() >= 0.35);
            // An ocean world's visible surface is its seafloor: organic ooze, clay and mud.
            //
            // ACT-2 REVERT: d1ca869 admitted the whole ORGANIC family here so that sea-floor ooze
            // would stop counting as "illegal". The cost was measured by the user: dirt, grass and
            // mycelium on the bottom of the sea. The family was too coarse, not the rule too
            // strict - so the seam is now drawn at the MATERIAL (MaterialTag.MARINE), and the
            // ORGANIC family is refused again. Mud and clay stay legal because they declare that
            // they settle out of water; grass and dirt do not.
            case OCEANIC -> family == MaterialSemanticFamily.SAND
                    || family == MaterialSemanticFamily.SEDIMENT
                    || family == MaterialSemanticFamily.MARINE_DEPOSIT
                    || family == MaterialSemanticFamily.FROZEN_ICE;
            // ACT-2: a forest's visible blanket IS its living cover - soil, grass, litter, and the
            // sand/gravel a river leaves behind. Stone is what a cliff exposes (MOUNTAIN role), not
            // what the world is made of; this clause is why a Forest can no longer generate as
            // white calcite (calcite is ROCK after the sedimentary split).
            case SOLID_FOREST -> family == MaterialSemanticFamily.ORGANIC
                    || family == MaterialSemanticFamily.SAND
                    || family == MaterialSemanticFamily.SEDIMENT;
            // ACT-2: a barren world speaks grey regolith and impact rock. Explicitly absent:
            // ORGANIC (no life), SAND / RED_DUST (no sorting agent, no atmosphere), CRYSTALLINE
            // (a crystal bed is its own identity) and FROZEN (ice exists only in permanently
            // shadowed crater floors, which is a FEATURE, not the blanket).
            // R2 BARREN BADLANDS REWORK: the Barren blanket is terracotta / coloured terracotta /
            // sandstone / dripstone (SEDIMENTARY_ROCK), cracked clay (MARINE_DEPOSIT), gravel /
            // scree (SEDIMENT), sand and red sand (dune patches). Plain grey ROCK and dark
            // DARK_ROCK (stone, andesite, astral_basalt) are explicitly NOT surface leaders any
            // more: they were 51-81% stone + 3-10% astral_basalt before this rework.
            case SOLID_BARREN -> family == MaterialSemanticFamily.SEDIMENTARY_ROCK
                    || family == MaterialSemanticFamily.SEDIMENT
                    || family == MaterialSemanticFamily.SAND
                    || family == MaterialSemanticFamily.RED_DUST
                    || family == MaterialSemanticFamily.MARINE_DEPOSIT;
            case GASEOUS -> true;
        };
    }

    // ------------------------------------------------------------------ ACT-F: dune identity

    /**
     * ACT-F — how much of a planet's measured dune tendency may act as an ERG on that planet.
     *
     * <h2>What was measured (real worlds, seed 0, 100x100 @160)</h2>
     * <pre>
     *   SOLID_VOLCANIC system_0002_planet_00  duneWeight=0.6520
     *       |duneRelief|&gt;3.0 = 0.03% of columns      <- there is NO erg on this planet
     *       SEDIMENT role    = 85.91%                 <- elected almost entirely by the
     *                                                     duneWeight&gt;0.5 &amp;&amp; humidity&lt;0.35 branch
     *   SOLID_ROCKY    system_0001_p00  duneWeight=0.6365
     *       SANDY         = 7.95%, 100% SEDIMENT-role terracotta + sandstone
     * </pre>
     *
     * <p>So the leak is NOT in the relief: the dune BODY is essentially absent on those planets
     * (0.03%), while the dune TENDENCY is high, and the role/category branches keyed on the
     * tendency were reading that as "this world has an erg". An edifice and a rocky highland are
     * not ergs — exactly what {@link #mayLeadSediment} already says for {@code SOLID_ROCKY}
     * ("a rocky world has no erg") and what the {@code classifySurface} dune branch already closed
     * for {@code SOLID_VOLCANIC} (ACT-C ITEM 1b).
     *
     * <h2>Why one factor and not four ad-hoc gates</h2>
     * The role layer had no identity awareness at all, so the same fix had to be re-derived
     * per-consumer. This single factor is the ONE place the dune signal is scaled by the planet's
     * own {@link PlanetSurface} — the same identity authority {@link PlanetAdmissibility} and
     * {@code classifySurface} already read — so no second classifier is introduced and the relief
     * producer is left untouched.
     *
     * <p>A DESERT is the erg's own world and reads 1.0, so the desert signal is bit-identical.
     * The weakened classes keep a nonzero value: they are dry, and a real yardang or a bare
     * deflation flat is legitimate there; only the ERG reading is taken away.
     */
    public static double duneIdentityFactor(PlanetSurface surface) {
        if (surface == null) {
            return 1.0;
        }
        return switch (surface) {
            case SOLID_DESERT -> 1.0;
            // A volcanic edifice carries NO erg at all, so the factor is zero and the whole dune
            // branch is closed. This is the same statement the previous ad-hoc
            // `!volcanicIdentity` flag made — ACT-C ITEM 1b — and it must stay closed for BOTH
            // halves of the test (the dune BODY and the dune TENDENCY): removing the flag had
            // reopened `|duneRelief| > 3.0` and broke ActCRealWorldIdentityTest.
            case SOLID_VOLCANIC -> 0.0;
            // These classes really are dry: a yardang or a bare deflation flat is legitimate
            // geology, so the relief stays and only the ERG reading is weakened.
            case SOLID_ROCKY -> 0.40;
            // ACT-2: a living world has no erg - its loose material is soil and river sand, not a
            // dune sea. The dune LANDFORM is still allowed where the terrain produces one; only the
            // "this world has an erg" reading is withdrawn.
            case SOLID_FOREST -> 0.0;
            // R2 BARREN BADLANDS: the reference asks for sand dune patches on the dry badlands
            // (rocky deserts / drier Mars), so the erg reading is allowed at 60% strength: dune
            // bodies appear only where the terrain actually produces a dune, never planet-wide.
            case SOLID_BARREN -> 0.60;
            case SOLID_ICE -> 0.35;
            case OCEANIC -> 0.35;
            // A gas giant has no surface at all; nothing there can be an erg.
            case GASEOUS -> 0.0;
        };
    }

    /**
     * True when this planet's own surface class can host an erg at all.
     *
     * <p>This is the ONE gate both consumers read, and it covers BOTH halves of the dune test —
     * the measured dune body and the planetary tendency. Gating only the tendency was measured to
     * reopen the body half on a volcanic world (SANDY 0 -> 25 columns on
     * {@code SOLID_VOLCANIC system_0004_planet_00}).
     */
    public static boolean canHostErg(PlanetSurface surface) {
        return duneIdentityFactor(surface) > 0.0;
    }

    /**
     * The dune tendency this planet may actually spend as an erg: the measured planetary tendency
     * scaled by {@link #duneIdentityFactor(PlanetSurface)}.
     *
     * <p>Every consumer of "is this an erg?" MUST read this, never the raw weight — otherwise the
     * role layer and the category layer drift apart again, which is the defect this replaces.
     */
    public static double ergWeight(double duneWeight, PlanetSurface surface) {
        if (duneWeight <= 0.0) {
            return 0.0;
        }
        double scaled = duneWeight * duneIdentityFactor(surface);
        return scaled > 1.0 ? 1.0 : scaled;
    }

    /**
     * ACT-Q PHASE B - may this family build the HIGH-RELIEF substrate of this planet?
     *
     * <p>Same shape as {@link #mayLeadSurface}: the surface class names the rock language, and a
     * mountain is an EXPOSED piece of that language rather than a foreign outcrop. A desert mesa is
     * competent sedimentary rock; a volcano is built of its own cooled lava and ash; a nunatak in an
     * ice shell is frozen rock; a rocky world is rock by definition.
     */
    public static boolean mayLeadMountain(MaterialSemanticFamily family, PlanetSurface surface) {
        return mayLeadMountain(family, surface, null);
    }

    /**
     * R1: profile-aware mountain gate. A crystal world's glassy ridges / prismatic peaks are
     * crystal rock (plus dark glassy basalt / competent rock), never calcite or sand.
     */
    public static boolean mayLeadMountain(MaterialSemanticFamily family, PlanetSurface surface,
                                          PlanetPhysicalProfile profile) {
        if (family == null) return false;
        if (crystalWorld(profile)) {
            return family == MaterialSemanticFamily.CRYSTALLINE
                    || family == MaterialSemanticFamily.SPIRE_ROCK
                    || family == MaterialSemanticFamily.ROCK
                    || family == MaterialSemanticFamily.DARK_ROCK;
        }
        if (surface == null) return isRockFamily(family);
        return switch (surface) {
            case SOLID_VOLCANIC -> family == MaterialSemanticFamily.VOLCANIC_DARK
                    || family == MaterialSemanticFamily.VOLCANIC_ASH
                    || family == MaterialSemanticFamily.DARK_ROCK;
            case SOLID_ICE -> family == MaterialSemanticFamily.FROZEN_ROCK
                    || family == MaterialSemanticFamily.FROZEN_ICE
                    || family == MaterialSemanticFamily.DARK_ROCK
                    // ACT-3 (measured, not argued): a nunatak is BARE BEDROCK, and on a cold shell
                    // that bedrock is an igneous dark rock, not ice. Removing it in ACT-2 (when
                    // `us.astral_basalt` started reading as VOLCANIC_DARK) left the ICE MOUNTAIN
                    // table with four ice-family materials and NOT ONE stone, which broke two
                    // measured guards: rock-exposure -> rock-family share read 0.0000/0.0000 (the
                    // correlation cannot exist if no stone is reachable) and
                    // snow-accumulation -> snow-family share saturated at 1.0/1.0. Both are
                    // restored by letting the EXPOSED-FACE role carry bedrock again; the blanket
                    // roles (PRIMARY/SECONDARY/SEDIMENT) still refuse volcanic rock on an ice
                    // shell, so the ice identity is untouched - measured on the audit seed the
                    // MOUNTAIN role is 371 of 12000 columns.
                    // PROG RUN 4 — THE NUNATAK TERM, CORRECTED. The ACT-3 note above is right that a
                    // nunatak is bare bedrock and not ice, but it admitted the whole VOLCANIC_DARK
                    // family, and `us.astral_basalt` is a VOLCANIC rock. Measured in game on
                    // ICE_system_0000_planet_03 at (-1248,-3232): the column census read
                    //   us.astral_basalt 82.1%  minecraft:packed_ice 15.0%  us.froststone 2.9%
                    // i.e. the ice world's mountain was a BLACK BASALT massif, and the frame showed
                    // exactly that. A nunatak is DARK ROCK; a volcano on a cryosphere is a different
                    // statement. The geometric terms the ACT-3 note needs are still carried by
                    // DARK_ROCK and FROZEN_ROCK, which are both in the table, so the
                    // rock-exposure -> rock-family correlation this clause was protecting is intact.
                    ;
            // A mesa / butte is cemented sediment: the desert's own competent rock.
            case SOLID_DESERT -> isRockFamily(family)
                    || family == MaterialSemanticFamily.SEDIMENT;
            case SOLID_ROCKY -> isRockFamily(family);
            // ACT-2: a forest's crag is its own bedrock, exposed by erosion.
            // ACT-2: a forest's crag is its own BEDROCK - not a limestone slab (measured: the last
            // 1.2% of calcite on a Forest arrived through the MOUNTAIN variant table).
            case SOLID_FOREST -> isBedrock(family);
            // ACT-2: a barren world's scarps, crater walls and massifs are its own rock.
            // R2 BARREN BADLANDS: cliffs, mesas and canyon walls expose sedimentary beds
            // (terracotta, coloured terracotta, sandstone, dripstone) and rustrock - not grey
            // stone or astral basalt.
            case SOLID_BARREN -> family == MaterialSemanticFamily.SEDIMENTARY_ROCK
                    || family == MaterialSemanticFamily.MINERAL_ROCK;
            // Volcanic islands and impact rock are real on an ocean world.
            case OCEANIC -> isRockFamily(family);
            case GASEOUS -> true;
        };
    }

    /**
     * ACT-2 - the BEDROCK families: what a world's own blanket may be made of.
     *
     * <p>Same set as {@link #isRockFamily} MINUS {@link MaterialSemanticFamily#SEDIMENTARY_ROCK}:
     * a limestone or sandstone BED is competent rock and belongs on a cliff, but it is a shallow
     * deposit and can never be the substrate a whole world stands on.
     */
    public static boolean isBedrock(MaterialSemanticFamily family) {
        if (family == null) return false;
        return isRockFamily(family) && family != MaterialSemanticFamily.SEDIMENTARY_ROCK;
    }

    /** The competent-rock families: what an exposed face or a high-relief substrate can be. */    public static boolean isRockFamily(MaterialSemanticFamily family) {
        if (family == null) return false;
        return switch (family) {
            case ROCK, DARK_ROCK, MINERAL_ROCK, SPIRE_ROCK, VOLCANIC_DARK, FROZEN_ROCK,
                    // ACT-2: a cemented bed is competent rock where a bed is the answer (a mesa,
                    // a canyon wall, a cliff face).
                    SEDIMENTARY_ROCK -> true;
            default -> false;
        };
    }

    /** The semantic family of an already-resolved palette material (diagnostics / tests). */
    public static MaterialSemanticFamily familyOf(PlanetMaterial m) {
        if (m == null) return MaterialSemanticFamily.ROCK;
        for (MaterialSpec s : MaterialCatalog.all()) {
            if (s.id().equals(m.id())) return familyOf(s);
        }
        return MaterialSemanticFamily.ROCK;
    }

    /**
     * Whether a planet's climate / geology context actually SUPPORTS a ferruginous (red) dust or
     * sand reading - the conditional the ACT demands for red dust.
     *
     * <p>Red dust is not forbidden: an iron-rich, arid, warm regolith genuinely is red. It is
     * simply no longer the DEFAULT, it is a reading that has to be <em>earned</em> by a context.
     * The condition is a conjunction of CONTINUOUS planet channels, so it is neither a province
     * gate nor a seed roll.
     */
    public static boolean redDustContext(PlanetPhysicalProfile p) {
        if (p == null) return false;
        boolean arid = p.humidity() <= 0.35;
        boolean warm = p.temperature() >= 0.45;
        boolean ironRich = p.metallicity() >= 0.35 || p.mineralAbundance() >= 0.55;
        // An arid erg on a WARM world is itself the canonical red-sand context, with or without a
        // metal reading. The measured case: a profile at temperature 0.92 has NO pale sand at all
        // (van.sand's climate window ends at 0.90), so the only aeolian candidate left is the
        // ferruginous one - and a desert whose erg is red is correct geology, not a leak.
        boolean desertEr = p.surface() == PlanetSurface.SOLID_DESERT;
        return arid && warm && (ironRich || desertEr);
    }

    /**
     * ACT V3.8 STAGE 3 - does this planet have a SORTING AGENT?
     *
     * <p>Loose sediment comes in two physically different kinds, and the catalogue files them side
     * by side:
     *
     * <pre>
     *   van.sand    SAND family, AEOLIAN   - grains lifted and dropped by wind. Needs no water.
     *   van.gravel  SEDIMENT family, SORTED - rounded clasts, only produced where a fluid or ice
     *                                       sorted them: a river bed, an alluvial fan, a moraine.
     * </pre>
     *
     * <p>Reading them as one family is what let a gravel world pass as a sand world. It was MEASURED,
     * not hypothesised: the V3.8 regression run put {@code van.gravel} at <b>97% of a desert
     * surface</b>, because on a hyper-arid profile gravel was the only SEDIMENT-family candidate
     * left and therefore took the whole role.
     *
     * <p>Gravel is real geology, and the ACT explicitly keeps local substrate. So it is not banned:
     * a sorting agent has to be present. The condition reads only CONTINUOUS planet channels, and it
     * is the exact structural parallel of {@link #redDustContext} - a material that stops being a
     * default and becomes a conditional.
     */
    public static boolean sortedDepositContext(PlanetPhysicalProfile p) {
        if (p == null) return false;
        boolean water = p.waterAbundance() >= 0.25 || p.humidity() >= 0.35;
        boolean ice = p.isColdWorld();
        return water || ice;
    }
}
