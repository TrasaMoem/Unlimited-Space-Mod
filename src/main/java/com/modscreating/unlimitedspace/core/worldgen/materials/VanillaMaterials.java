package com.modscreating.unlimitedspace.core.worldgen.materials;

import static com.modscreating.unlimitedspace.core.worldgen.materials.MaterialRole.ACCENT;
import static com.modscreating.unlimitedspace.core.worldgen.materials.MaterialRole.CAVE;
import static com.modscreating.unlimitedspace.core.worldgen.materials.MaterialRole.CRATER;
import static com.modscreating.unlimitedspace.core.worldgen.materials.MaterialRole.CRYSTAL;
import static com.modscreating.unlimitedspace.core.worldgen.materials.MaterialRole.DEEP_STONE;
import static com.modscreating.unlimitedspace.core.worldgen.materials.MaterialRole.GEOTHERMAL;
import static com.modscreating.unlimitedspace.core.worldgen.materials.MaterialRole.MOUNTAIN;
import static com.modscreating.unlimitedspace.core.worldgen.materials.MaterialRole.ORE_HOST;
import static com.modscreating.unlimitedspace.core.worldgen.materials.MaterialRole.PRIMARY_SURFACE;
import static com.modscreating.unlimitedspace.core.worldgen.materials.MaterialRole.RARE;
import static com.modscreating.unlimitedspace.core.worldgen.materials.MaterialRole.SECONDARY_SURFACE;
import static com.modscreating.unlimitedspace.core.worldgen.materials.MaterialRole.SEDIMENT;
import static com.modscreating.unlimitedspace.core.worldgen.materials.MaterialRole.SOIL;

import java.util.List;

/**
 * Vanilla material candidates reused as geological materials (R16 planet-diversity foundation).
 *
 * <p>Ordinary {@code minecraft:} blocks given full {@link MaterialSpec} metadata so the
 * generator can freely mix CUSTOM + VANILLA composition on the same planet.
 */
final class VanillaMaterials {

    private VanillaMaterials() {}

    /**
     * PROG RUN 4 — ONE COLD CEILING FOR THE WHOLE CRYOGENIC FAMILY.
     *
     * <h2>The defect</h2>
     * Every frozen material carried its own hand-picked ceiling, and the ceilings did not agree:
     * {@code van.snow 0.25}, {@code van.packed_ice 0.28}, {@code van.blue_ice 0.20},
     * {@code us.froststone 0.30}, {@code us.frost_soil 0.32}. Measured on the real world
     * {@code ICE_system_0000_planet_03} ({@code temperature01 = 0.3199}, band COLD, surface
     * {@code SOLID_ICE}) that scatter has a precise and absurd consequence: the ONE material inside
     * its own window was {@code frost_soil}, while snow, packed ice, blue ice and froststone were
     * all outside theirs. A cryosphere therefore had a legal crust of exactly one block, and the
     * panel showed a flat grey-white shell - not because the ice family is narrow, but because the
     * climate windows were calibrated for a FROZEN-band world and this world is COLD.
     *
     * <h2>The rule</h2>
     * The cryogenic family shares ONE ceiling, and the ceiling is where the cold half of the
     * spectrum ends rather than where a particular block was first tuned. The surface class is what
     * actually forbids ice on a warm world: {@link MaterialSemantics#mayLeadSurface} refuses a
     * frozen family on every surface except {@code SOLID_ICE}, so a wider window cannot put ice on a
     * desert - it can only let an ice world paint its own ice.
     */
    static final double FROZEN_CEILING = 0.34;

    static final MaterialSpec STONE = MaterialCatalog.spec("van.stone",
            MaterialFamily.ROCK, "minecraft:stone")
            .tags(MaterialTag.DENSE, MaterialTag.IGNEOUS)
            .rarity(0.0).temperature(0.0, 1.0).humidity(0.0, 1.0)
            .roles(PRIMARY_SURFACE, SECONDARY_SURFACE, DEEP_STONE, MOUNTAIN, CAVE, ORE_HOST)
            .visualRole(MaterialVisualRole.STONE).build();

    static final MaterialSpec DEEPSLATE = MaterialCatalog.spec("van.deepslate",
            MaterialFamily.ROCK_DARK, "minecraft:deepslate")
            .tags(MaterialTag.DENSE, MaterialTag.METAMORPHIC, MaterialTag.DEEP_FORMING)
            .rarity(0.0).temperature(0.0, 1.0).humidity(0.0, 1.0)
            // PROG RUN 5 — MOUNTAIN ADDED, which is what makes a nunatak possible.
            //
            // The ACT-3 note on `MaterialSemantics.mayLeadMountain(SOLID_ICE)` promises that the
            // exposed-face role carries bedrock again, and the role gate does admit the DARK_ROCK
            // family. But the promise was only half-built: the ONLY DARK_ROCK material in the
            // catalogue that is cold-compatible is deepslate, and until now it declared no MOUNTAIN
            // role at all. Measured consequence (probe `Probe8IceShellMix`, iceShell fixture,
            // seed 0x1d7e37): the ice MOUNTAIN table held four candidates, every one of them
            // FROZEN_ROCK or FROZEN_ICE, so
            //   rock-exposure -> rock-family share   read 0.0000 / 0.0000
            //   snow-accumulation -> snow-family share saturated at 1.0000 / 1.0000
            // i.e. two measured guards could not even in principle fire on that world.
            //
            // Deep slate IS a nunatak: dense, metamorphic, non-volcanic bedrock that a glacier
            // scours down to. It carries no VOLCANIC tag, so `MaterialSemantics.familyOf` files it
            // as DARK_ROCK and not VOLCANIC_DARK - the distinction that matters, because run 4
            // removed VOLCANIC_DARK from the ice mountain table after measuring a BLACK BASALT
            // massif at 82.1% of an ice world's surface. That removal stays: this material reaches
            // the world ONLY through the MOUNTAIN role, which the same probe measures at 2.1-4.1%
            // of columns, while PRIMARY / SECONDARY / SEDIMENT still refuse the whole family. So
            // the ice identity is untouched and the exposed faces finally have rock.
            .roles(DEEP_STONE, ORE_HOST, CAVE, MOUNTAIN)
            .visualRole(MaterialVisualRole.DARK_STONE).build();

    static final MaterialSpec BASALT = MaterialCatalog.spec("van.basalt",
            MaterialFamily.ROCK_BASALTIC, "minecraft:basalt")
            .tags(MaterialTag.HOT, MaterialTag.VOLCANIC, MaterialTag.IGNEOUS, MaterialTag.LAYERED)
            .rarity(0.05).temperature(0.40, 1.0).humidity(0.0, 0.85)
            .roles(PRIMARY_SURFACE, SECONDARY_SURFACE, MOUNTAIN, GEOTHERMAL)
            .visualRole(MaterialVisualRole.DARK_STONE).build();

    static final MaterialSpec BLACKSTONE = MaterialCatalog.spec("van.blackstone",
            MaterialFamily.ROCK_VOLCANIC, "minecraft:blackstone")
            .tags(MaterialTag.HOT, MaterialTag.VOLCANIC, MaterialTag.IGNEOUS, MaterialTag.DENSE)
            .rarity(0.15).temperature(0.45, 1.0).humidity(0.0, 0.80)
            .requiresVolcanism()
            .roles(DEEP_STONE, SECONDARY_SURFACE, MOUNTAIN)
            .visualRole(MaterialVisualRole.DARK_STONE).build();

    static final MaterialSpec CALCITE = MaterialCatalog.spec("van.calcite",
            MaterialFamily.ROCK_SEDIMENTARY, "minecraft:calcite")
            .tags(MaterialTag.CALCAREOUS, MaterialTag.LAYERED, MaterialTag.COHESIVE)
            .rarity(0.30).temperature(0.0, 1.0).humidity(0.0, 1.0)
            // V3.3: pale sedimentary stone is a legal PRIMARY on sand worlds (eroded
            // sediment benches) and on ice worlds (pale frozen outcrops), where the only
            // remaining primaries would otherwise be a single frozen block. It stays out of
            // volcanic/ocean primaries through the theme weights, not through a veto.
            .roles(PRIMARY_SURFACE, ACCENT, SECONDARY_SURFACE, CAVE, CRATER)
            .visualRole(MaterialVisualRole.PALE_STONE).build();

    static final MaterialSpec TUFF = MaterialCatalog.spec("van.tuff",
            MaterialFamily.ROCK_VOLCANIC, "minecraft:tuff")
            .tags(MaterialTag.VOLCANIC, MaterialTag.POROUS, MaterialTag.IGNEOUS)
            .rarity(0.10).temperature(0.30, 1.0).humidity(0.0, 1.0)
            // ACT STAGE 2.1: tuff is the COMPACTED ASH of a geothermal surface, so it belongs to
            // the GEOTHERMAL role exactly as basalt does. It was missing from that role, and the
            // GEOTHERMAL pool on a hot world was therefore only FOUR materials wide - of which
            // sulfurstone was the ONLY ash-family entry. With so few candidates the one chemical
            // accent could take a plurality of the whole role (measured 20.8% of a volcanic
            // world). Adding the compacted ash the role was missing restores the starving pool.
            .roles(DEEP_STONE, CAVE, SECONDARY_SURFACE, GEOTHERMAL)
            .visualRole(MaterialVisualRole.STONE).build();

    static final MaterialSpec SAND = MaterialCatalog.spec("van.sand",
            MaterialFamily.SAND_PALE, "minecraft:sand")
            .tags(MaterialTag.DRY, MaterialTag.LOOSE, MaterialTag.SILICEOUS)
            .rarity(0.05).temperature(0.30, 0.90).humidity(0.0, 0.60)
            .roles(SEDIMENT, PRIMARY_SURFACE, SECONDARY_SURFACE)
            .visualRole(MaterialVisualRole.GRANULAR).build();

    static final MaterialSpec RED_SAND = MaterialCatalog.spec("van.red_sand",
            MaterialFamily.SAND_RED, "minecraft:red_sand")
            .tags(MaterialTag.DRY, MaterialTag.FERRUGINOUS, MaterialTag.LOOSE)
            .rarity(0.15).temperature(0.40, 1.0).humidity(0.0, 0.45)
            .roles(SEDIMENT, PRIMARY_SURFACE, CRATER)
            .visualRole(MaterialVisualRole.GRANULAR).build();

    static final MaterialSpec PACKED_ICE = MaterialCatalog.spec("van.packed_ice",
            MaterialFamily.ICE, "minecraft:packed_ice")
            .tags(MaterialTag.COLD, MaterialTag.CRYOGENIC, MaterialTag.GLOSSY)
            .rarity(0.10).temperature(0.0, FROZEN_CEILING).humidity(0.10, 1.0)
            // PROG RUN 4: rarity stays 0.10 - packed ice must paint every ice world, and it does
            // (32.0% of ICE_system_0000_planet_03's surface). Its leading share on the degenerate
            // world system_0007_planet_02 is 0.758, which is documented against
            // ActCIceShellSpreadTest: the rarity knob was measured to be nearly inert (0.10 -> 0.758,
            // 0.45 -> 0.688) because the concentration comes from packed ice being the only frozen
            // material present in all three surface roles with the top snow reading, not from its
            // base weight. See the report for the counter-evidence that the world is not a
            // monoculture (8 materials, 23 zones/km2, median run 67 blocks).
            .roles(PRIMARY_SURFACE, SECONDARY_SURFACE, MOUNTAIN)
            .visualRole(MaterialVisualRole.FROZEN).build();

    static final MaterialSpec BLUE_ICE = MaterialCatalog.spec("van.blue_ice",
            MaterialFamily.ICE, "minecraft:blue_ice")
            .tags(MaterialTag.COLD, MaterialTag.CRYOGENIC, MaterialTag.GLOSSY, MaterialTag.DENSE)
            // WG PASS B (R2 ICED): blue dense glacier ice is a PRIMARY surface language of an ice
            // shell (was SECONDARY/ACCENT/MOUNTAIN only, measured 0.1-0.3% of the surface).
            .rarity(0.22).temperature(0.0, FROZEN_CEILING).humidity(0.20, 1.0)
            .roles(PRIMARY_SURFACE, SECONDARY_SURFACE, ACCENT, MOUNTAIN)
            .visualRole(MaterialVisualRole.FROZEN).build();

    static final MaterialSpec SNOW = MaterialCatalog.spec("van.snow",
            MaterialFamily.SOIL_FROZEN, "minecraft:snow_block")
            .tags(MaterialTag.COLD, MaterialTag.CRYOGENIC, MaterialTag.LOOSE, MaterialTag.REGOLITH)
            .rarity(0.05).temperature(0.0, FROZEN_CEILING).humidity(0.10, 1.0)
            .roles(SOIL, PRIMARY_SURFACE, SEDIMENT)
            .visualRole(MaterialVisualRole.FROZEN).build();

    /**
     * WG PASS D (R2 ICED): clear glacier ice, the thin snow layer and powder snow are real surface
     * languages of an ice shell, on top of snow_block / packed_ice / blue_ice. They are declared
     * ACCENT-only in the catalogue so the general palette selection cannot drift on other cold
     * worlds; the curated SOLID_ICE surface tables in MaterialVariantField select them directly.
     */
    static final MaterialSpec ICE = MaterialCatalog.spec("van.ice",
            MaterialFamily.ICE, "minecraft:ice")
            .tags(MaterialTag.COLD, MaterialTag.CRYOGENIC, MaterialTag.GLOSSY)
            .rarity(0.12).temperature(0.0, FROZEN_CEILING).humidity(0.10, 1.0)
            .roles(ACCENT)
            .visualRole(MaterialVisualRole.FROZEN).build();

    /** Thin snow layer covering the ground of an ice shell. */
    static final MaterialSpec SNOW_LAYER = MaterialCatalog.spec("van.snow_layer",
            MaterialFamily.SOIL_FROZEN, "minecraft:snow")
            .tags(MaterialTag.COLD, MaterialTag.CRYOGENIC, MaterialTag.LOOSE,
                    MaterialTag.REGOLITH)
            .rarity(0.06).temperature(0.0, FROZEN_CEILING).humidity(0.10, 1.0)
            .roles(ACCENT)
            .visualRole(MaterialVisualRole.FROZEN).build();

    /** Deep wind-drifted powder snow: loose, fills the drifts between snow fields. */
    static final MaterialSpec POWDER_SNOW = MaterialCatalog.spec("van.powder_snow",
            MaterialFamily.SOIL_FROZEN, "minecraft:powder_snow")
            .tags(MaterialTag.COLD, MaterialTag.CRYOGENIC, MaterialTag.LOOSE,
                    MaterialTag.REGOLITH)
            .rarity(0.20).temperature(0.0, FROZEN_CEILING).humidity(0.10, 1.0)
            .roles(ACCENT)
            .visualRole(MaterialVisualRole.FROZEN).build();

    static final MaterialSpec GRAVEL = MaterialCatalog.spec("van.gravel",
            MaterialFamily.ROCK_SEDIMENTARY, "minecraft:gravel")
            .tags(MaterialTag.LOOSE, MaterialTag.REGOLITH)
            .rarity(0.05).temperature(0.0, 1.0).humidity(0.0, 1.0)
            // R2 BARREN BADLANDS: scree / gravel lag is a surface deposit on a dry badlands world.
            .roles(SEDIMENT, PRIMARY_SURFACE, SECONDARY_SURFACE, CRATER)
            .visualRole(MaterialVisualRole.GRANULAR).build();

    static final MaterialSpec CLAY = MaterialCatalog.spec("van.clay",
            MaterialFamily.SOIL_DRY, "minecraft:clay")
            .tags(MaterialTag.WET, MaterialTag.COHESIVE, MaterialTag.SILICEOUS,
                    // ACT-2: clay settles out of standing water - it is a SEABED deposit, not a
                    // terrestrial soil, so it stays legal on an ocean floor while dirt/grass do not.
                    MaterialTag.MARINE)
            .rarity(0.20).temperature(0.25, 0.80).humidity(0.35, 1.0)
            .roles(SOIL, SEDIMENT, SECONDARY_SURFACE)
            .visualRole(MaterialVisualRole.ORGANIC).build();

    static final MaterialSpec MUD = MaterialCatalog.spec("van.mud",
            MaterialFamily.SOIL_RICH, "minecraft:mud")
            .tags(MaterialTag.WET, MaterialTag.ORGANIC, MaterialTag.COHESIVE,
                    // ACT-2: see CLAY - the tag is what separates ooze from a lawn.
                    MaterialTag.MARINE)
            .rarity(0.25).temperature(0.25, 0.85).humidity(0.45, 1.0)
            .requiresWater()
            .roles(SOIL, SECONDARY_SURFACE)
            .visualRole(MaterialVisualRole.ORGANIC).build();

    /**
     * ACT-2: the SOIL SUBSURFACE of a habitable world.
     *
     * <p>A forest's top block is grass; the twelve blocks under it are dirt, and until this
     * material existed the generator had no dirt at all - the subsurface slot fell through to
     * stone or to whatever sedimentary rock the climate window admitted (measured: white calcite
     * under a Forest's surface). Declared LOOSE + REGOLITH so it reads as a soil, not as bedrock.
     */
    static final MaterialSpec DIRT = MaterialCatalog.spec("van.dirt",
            MaterialFamily.SOIL_RICH, "minecraft:dirt")
            .tags(MaterialTag.ORGANIC, MaterialTag.LOOSE, MaterialTag.REGOLITH)
            .rarity(0.05).temperature(0.25, 0.80).humidity(0.30, 1.0)
            .requiresWater()
            // PROG RUN 4: dirt is the SUBSOIL, not a surface soil. With SOIL in this list the
            // forest's soil table was [grass, dirt, podzol] and the measured world came out
            // 65.5% dirt against 25.9% grass - a brown forest floor with a few green patches,
            // which is the opposite of the green-forest identity this family must read as.
            //
            // PROG RUN 5 RE-TESTED IT AND CONFIRMS THE RULE. Putting SOIL back drops the audit's
            // median material run from 600 to 100 blocks (real spatial variety), but the same world
            // measures `van.dirt 67.0% / van.grass 28.2% / van.podzol 4.8%` - the brown floor is
            // back, and the run's own brief forbids returning mud/dirt as the dominant surface.
            // The two requirements are NOT in conflict over which blocks are legal; they conflict
            // over the SCALE of the field that positions them, and that is fixed in
            // MaterialVariantField (per-role facies wavelength) instead of here.
            .roles(SECONDARY_SURFACE, SEDIMENT)
            .visualRole(MaterialVisualRole.ORGANIC).build();

    /**
     * ACT-2: grey intermediate igneous rock - the second tone of a barren world's regolith
     * (stone / andesite / gravel / tuff / deepslate), so a cratered highland is not monochrome.
     */
    static final MaterialSpec ANDESITE = MaterialCatalog.spec("van.andesite",
            MaterialFamily.ROCK, "minecraft:andesite")
            .tags(MaterialTag.DENSE, MaterialTag.IGNEOUS)
            .rarity(0.10).temperature(0.0, 1.0).humidity(0.0, 1.0)
            .roles(PRIMARY_SURFACE, SECONDARY_SURFACE, MOUNTAIN, CRATER, DEEP_STONE)
            .visualRole(MaterialVisualRole.STONE).build();

    static final MaterialSpec DRIPSTONE = MaterialCatalog.spec("van.dripstone",
            MaterialFamily.ROCK_SEDIMENTARY, "minecraft:dripstone_block")
            .tags(MaterialTag.CALCAREOUS, MaterialTag.CAVE_FORMING, MaterialTag.LAYERED)
            .rarity(0.25).temperature(0.20, 0.90).humidity(0.20, 1.0)
            .requiresWater()
            // R2 BARREN BADLANDS: dripstone / travertine is a pale sedimentary outcrop there.
            .roles(CAVE, ACCENT, GEOTHERMAL, PRIMARY_SURFACE, SECONDARY_SURFACE)
            .visualRole(MaterialVisualRole.PALE_STONE).build();

    static final MaterialSpec GRASS = MaterialCatalog.spec("van.grass",
            MaterialFamily.SOIL_RICH, "minecraft:grass_block")
            .tags(MaterialTag.ORGANIC, MaterialTag.WET, MaterialTag.COHESIVE)
            .rarity(0.10).temperature(0.30, 0.72).humidity(0.40, 1.0)
            .requiresWater()
            .roles(PRIMARY_SURFACE, SOIL)
            .visualRole(MaterialVisualRole.ORGANIC).build();

    /**
     * PROG RUN 4 — PODZOL: the second soil of a real forest.
     *
     * <h2>Why the catalogue needed it</h2>
     * A forest's soil is not one block. Conifer litter under a cool, wet canopy produces a bleached,
     * acidic spodic horizon - podzol - that sits beside brown forest soil and grass in large coherent
     * patches, and the reference frames for this family show exactly that mottling of green, brown
     * and pale grey ground under the trees. Without it the FOREST family had only {@code grass} and
     * {@code dirt} in its SOIL table, so the measured world painted 67.9% grass + 29.9% dirt with a
     * 600-block run: a single green sheet, which is the "monotonous area" the run is asked to fix.
     *
     * <h2>Why it is filed this way</h2>
     * It is a real soil ({@code SOIL_RICH}, organic visual role) and it is gated exactly like the
     * other soils - it needs liquid water, a temperate-to-cool window and humidity - so it can never
     * appear on a desert, an ice shell or a volcanic crust. It is deliberately NOT a marine deposit
     * and carries no {@code MARINE} tag, so the seabed rule does not touch it.
     */
    static final MaterialSpec PODZOL = MaterialCatalog.spec("van.podzol",
            MaterialFamily.SOIL_RICH, "minecraft:podzol")
            .tags(MaterialTag.ORGANIC, MaterialTag.WET, MaterialTag.CARBONACEOUS, MaterialTag.REGOLITH)
            .rarity(0.35).temperature(0.28, 0.62).humidity(0.50, 1.0)
            .requiresWater()
            .roles(SOIL, SECONDARY_SURFACE, SEDIMENT)
            .visualRole(MaterialVisualRole.ORGANIC).build();

    static final MaterialSpec AMETHYST = MaterialCatalog.spec("van.amethyst",
            MaterialFamily.CRYSTAL, "minecraft:amethyst_block")
            .tags(MaterialTag.CRYSTALLINE, MaterialTag.GLOSSY, MaterialTag.SILICEOUS, MaterialTag.RARE)
            .rarity(0.60).temperature(0.0, 0.90).humidity(0.0, 1.0)
            .requiresCrystals()
            // R1: amethyst is the violet colour zone of a CRYSTAL world.
            .roles(PRIMARY_SURFACE, SECONDARY_SURFACE, MOUNTAIN, CRYSTAL, ACCENT, RARE)
            .visualRole(MaterialVisualRole.CRYSTALLINE).build();

    // ------------------------------------------------------------------ R1: crystal family
    // The crystal world's palette needs more than two blocks to read as white selenite, violet
    // amethyst, cyan/blue and pink REGIONS. All four are real vanilla blocks; every one of them
    // is declared CRYSTALLINE and `requiresCrystals`, so they can never leak onto a non-crystal
    // planet and the semantic gate (MaterialSemantics) treats them as the crystal language.

    /** White selenite: pale quartz block. */
    static final MaterialSpec QUARTZ = MaterialCatalog.spec("van.quartz",
            MaterialFamily.ROCK_CRYSTALLINE, "minecraft:quartz_block")
            .tags(MaterialTag.CRYSTALLINE, MaterialTag.GLOSSY, MaterialTag.SILICEOUS,
                    MaterialTag.SURFACE_FORMING)
            .rarity(0.15).temperature(0.0, 0.95).humidity(0.0, 1.0)
            .requiresCrystals()
            .roles(PRIMARY_SURFACE, SECONDARY_SURFACE, MOUNTAIN, ACCENT, CRYSTAL)
            .visualRole(MaterialVisualRole.CRYSTALLINE).build();

    /** White selenite, smooth faces: the mirror-like crystal terrace / spire material. */
    static final MaterialSpec SMOOTH_QUARTZ = MaterialCatalog.spec("van.smooth_quartz",
            MaterialFamily.ROCK_CRYSTALLINE, "minecraft:smooth_quartz")
            .tags(MaterialTag.CRYSTALLINE, MaterialTag.GLOSSY, MaterialTag.SILICEOUS,
                    MaterialTag.SURFACE_FORMING, MaterialTag.ACCENT)
            .rarity(0.20).temperature(0.0, 0.95).humidity(0.0, 1.0)
            .requiresCrystals()
            .roles(PRIMARY_SURFACE, SECONDARY_SURFACE, MOUNTAIN, ACCENT, CRYSTAL)
            .visualRole(MaterialVisualRole.CRYSTALLINE).build();

    /** Violet druse core: budding amethyst, used in clusters / caves. */
    static final MaterialSpec BUDDING_AMETHYST = MaterialCatalog.spec("van.budding_amethyst",
            MaterialFamily.CRYSTAL, "minecraft:budding_amethyst")
            .tags(MaterialTag.CRYSTALLINE, MaterialTag.GLOWING, MaterialTag.SILICEOUS,
                    MaterialTag.RARE, MaterialTag.CAVE_FORMING)
            .rarity(0.65).temperature(0.0, 0.90).humidity(0.0, 1.0)
            .requiresCrystals()
            .roles(CRYSTAL, ACCENT, RARE, CAVE)
            .visualRole(MaterialVisualRole.CRYSTALLINE).build();

    /** Cyan/blue crystal glass (the cyan colour zone's translucent blocks). */
    static final MaterialSpec CYAN_GLASS = MaterialCatalog.spec("van.cyan_glass",
            MaterialFamily.ROCK_GLASS, "minecraft:light_blue_stained_glass")
            .tags(MaterialTag.CRYSTALLINE, MaterialTag.GLOSSY, MaterialTag.SILICEOUS,
                    MaterialTag.SURFACE_FORMING)
            .rarity(0.30).temperature(0.0, 0.95).humidity(0.0, 1.0)
            .requiresCrystals()
            .roles(PRIMARY_SURFACE, SECONDARY_SURFACE, ACCENT, CRYSTAL, CAVE)
            .visualRole(MaterialVisualRole.CRYSTALLINE).build();

    /** Pink/rose crystal glass (the rose colour zone). */
    static final MaterialSpec PINK_GLASS = MaterialCatalog.spec("van.pink_glass",
            MaterialFamily.ROCK_GLASS, "minecraft:pink_stained_glass")
            .tags(MaterialTag.CRYSTALLINE, MaterialTag.GLOSSY, MaterialTag.SILICEOUS,
                    MaterialTag.SURFACE_FORMING)
            .rarity(0.30).temperature(0.0, 0.95).humidity(0.0, 1.0)
            .requiresCrystals()
            .roles(PRIMARY_SURFACE, SECONDARY_SURFACE, ACCENT, CRYSTAL, CAVE)
            .visualRole(MaterialVisualRole.CRYSTALLINE).build();

    /** Violet stained glass: the amethyst zone's translucent secondary block. */
    static final MaterialSpec PURPLE_GLASS = MaterialCatalog.spec("van.purple_glass",
            MaterialFamily.ROCK_GLASS, "minecraft:purple_stained_glass")
            .tags(MaterialTag.CRYSTALLINE, MaterialTag.GLOSSY, MaterialTag.SILICEOUS,
                    MaterialTag.SURFACE_FORMING)
            .rarity(0.30).temperature(0.0, 0.95).humidity(0.0, 1.0)
            .requiresCrystals()
            .roles(PRIMARY_SURFACE, SECONDARY_SURFACE, ACCENT, CRYSTAL, CAVE)
            .visualRole(MaterialVisualRole.CRYSTALLINE).build();

    /** Dark translucent glass: smoky obsidian-like crystal accent. */
    static final MaterialSpec TINTED_GLASS = MaterialCatalog.spec("van.tinted_glass",
            MaterialFamily.ROCK_GLASS, "minecraft:tinted_glass")
            .tags(MaterialTag.GLOSSY, MaterialTag.CRYSTALLINE, MaterialTag.DENSE)
            .rarity(0.45).temperature(0.0, 1.0).humidity(0.0, 1.0)
            .requiresCrystals()
            .roles(ACCENT, RARE, CRYSTAL, CAVE)
            .visualRole(MaterialVisualRole.CRYSTALLINE).build();

    /** Smooth basalt: dark cooled-glass rock usable as a crystal-world mountain / deep accent. */
    static final MaterialSpec SMOOTH_BASALT = MaterialCatalog.spec("van.smooth_basalt",
            MaterialFamily.ROCK_BASALTIC, "minecraft:smooth_basalt")
            .tags(MaterialTag.DENSE, MaterialTag.IGNEOUS, MaterialTag.GLOSSY)
            .rarity(0.20).temperature(0.0, 1.0).humidity(0.0, 1.0)
            .roles(MOUNTAIN, DEEP_STONE, ACCENT, SECONDARY_SURFACE)
            .visualRole(MaterialVisualRole.DARK_STONE).build();

    static final MaterialSpec OBSIDIAN = MaterialCatalog.spec("van.obsidian",
            MaterialFamily.ROCK_GLASS, "minecraft:obsidian")
            .tags(MaterialTag.IGNEOUS, MaterialTag.GLOSSY, MaterialTag.VOLCANIC, MaterialTag.DENSE)
            .rarity(0.35).temperature(0.35, 1.0).humidity(0.0, 1.0)
            .roles(ACCENT, RARE, CAVE)
            .visualRole(MaterialVisualRole.GLASSY).build();

    static final MaterialSpec MAGMA = MaterialCatalog.spec("van.magma",
            MaterialFamily.ROCK_VOLCANIC, "minecraft:magma_block")
            .tags(MaterialTag.HOT, MaterialTag.MOLTEN, MaterialTag.VOLCANIC, MaterialTag.GLOWING)
            .rarity(0.40).temperature(0.70, 1.0).humidity(0.0, 0.80)
            .requiresVolcanism()
            .roles(GEOTHERMAL, ACCENT, CRATER)
            .visualRole(MaterialVisualRole.LUMINOUS).build();

    static final MaterialSpec TERRACOTTA = MaterialCatalog.spec("van.terracotta",
            MaterialFamily.ROCK_SEDIMENTARY, "minecraft:terracotta")
            .tags(MaterialTag.DRY, MaterialTag.SEDIMENTARY, MaterialTag.LAYERED, MaterialTag.COHESIVE)
            .rarity(0.20).temperature(0.35, 0.95).humidity(0.0, 0.40)
            .roles(SECONDARY_SURFACE, DEEP_STONE, MOUNTAIN, SEDIMENT)
            .visualRole(MaterialVisualRole.RED_ROCK).build();

    // R2 BARREN BADLANDS: the coloured terracotta bands of a badlands slope (ochre, orange,
    // yellow, brown, red, pale grey/white). Same sedimentary bed language as terracotta: DRY,
    // LAYERED, COHESIVE -> SEDIMENTARY_ROCK family. They give the Barren world its dusty
    // ochre / terracotta / grey banding instead of grey stone.
    static final MaterialSpec WHITE_TERRACOTTA = MaterialCatalog.spec("van.white_terracotta",
            MaterialFamily.ROCK_SEDIMENTARY, "minecraft:white_terracotta")
            .tags(MaterialTag.DRY, MaterialTag.SEDIMENTARY, MaterialTag.LAYERED, MaterialTag.COHESIVE)
            .rarity(0.30).temperature(0.35, 0.95).humidity(0.0, 0.45)
            .roles(SECONDARY_SURFACE, DEEP_STONE, MOUNTAIN, SEDIMENT)
            .visualRole(MaterialVisualRole.PALE_STONE).build();

    static final MaterialSpec LIGHT_GRAY_TERRACOTTA = MaterialCatalog.spec("van.light_gray_terracotta",
            MaterialFamily.ROCK_SEDIMENTARY, "minecraft:light_gray_terracotta")
            .tags(MaterialTag.DRY, MaterialTag.SEDIMENTARY, MaterialTag.LAYERED, MaterialTag.COHESIVE)
            .rarity(0.28).temperature(0.35, 0.95).humidity(0.0, 0.45)
            .roles(PRIMARY_SURFACE, SECONDARY_SURFACE, DEEP_STONE, MOUNTAIN, SEDIMENT)
            .visualRole(MaterialVisualRole.PALE_STONE).build();

    static final MaterialSpec ORANGE_TERRACOTTA = MaterialCatalog.spec("van.orange_terracotta",
            MaterialFamily.ROCK_SEDIMENTARY, "minecraft:orange_terracotta")
            .tags(MaterialTag.DRY, MaterialTag.SEDIMENTARY, MaterialTag.LAYERED, MaterialTag.COHESIVE)
            .rarity(0.25).temperature(0.35, 0.95).humidity(0.0, 0.45)
            .roles(PRIMARY_SURFACE, SECONDARY_SURFACE, DEEP_STONE, MOUNTAIN, SEDIMENT)
            .visualRole(MaterialVisualRole.RED_ROCK).build();

    static final MaterialSpec YELLOW_TERRACOTTA = MaterialCatalog.spec("van.yellow_terracotta",
            MaterialFamily.ROCK_SEDIMENTARY, "minecraft:yellow_terracotta")
            .tags(MaterialTag.DRY, MaterialTag.SEDIMENTARY, MaterialTag.LAYERED, MaterialTag.COHESIVE)
            .rarity(0.28).temperature(0.35, 0.95).humidity(0.0, 0.45)
            .roles(PRIMARY_SURFACE, SECONDARY_SURFACE, DEEP_STONE, MOUNTAIN, SEDIMENT)
            .visualRole(MaterialVisualRole.RED_ROCK).build();

    static final MaterialSpec BROWN_TERRACOTTA = MaterialCatalog.spec("van.brown_terracotta",
            MaterialFamily.ROCK_SEDIMENTARY, "minecraft:brown_terracotta")
            .tags(MaterialTag.DRY, MaterialTag.SEDIMENTARY, MaterialTag.LAYERED, MaterialTag.COHESIVE)
            .rarity(0.25).temperature(0.35, 0.95).humidity(0.0, 0.45)
            .roles(PRIMARY_SURFACE, SECONDARY_SURFACE, DEEP_STONE, MOUNTAIN, SEDIMENT)
            .visualRole(MaterialVisualRole.RED_ROCK).build();

    static final MaterialSpec RED_TERRACOTTA = MaterialCatalog.spec("van.red_terracotta",
            MaterialFamily.ROCK_SEDIMENTARY, "minecraft:red_terracotta")
            .tags(MaterialTag.DRY, MaterialTag.SEDIMENTARY, MaterialTag.LAYERED, MaterialTag.COHESIVE)
            .rarity(0.28).temperature(0.35, 0.95).humidity(0.0, 0.45)
            .roles(PRIMARY_SURFACE, SECONDARY_SURFACE, DEEP_STONE, MOUNTAIN, SEDIMENT)
            .visualRole(MaterialVisualRole.RED_ROCK).build();

    static final MaterialSpec SANDSTONE = MaterialCatalog.spec("van.sandstone",
            MaterialFamily.ROCK_SEDIMENTARY, "minecraft:sandstone")
            .tags(MaterialTag.DRY, MaterialTag.SEDIMENTARY, MaterialTag.LAYERED)
            .rarity(0.10).temperature(0.30, 0.90).humidity(0.0, 0.55)
            // ACT V3.8 STAGE 5: sandstone is a cemented SAND deposit, so it is a legal loose-deposit
            // material of a rocky world (an eroded sandstone mass, a badland bench). Without it the
            // rocky SEDIMENT role had a single candidate and became monochrome.
            // R2 BARREN BADLANDS: sandstone is also a surface bed (barren mesa caps / benches).
            .roles(PRIMARY_SURFACE, DEEP_STONE, SECONDARY_SURFACE, MOUNTAIN, SEDIMENT)
            .visualRole(MaterialVisualRole.GRANULAR).build();

    static final List<MaterialSpec> SET = List.of(
            STONE, DEEPSLATE, BASALT, BLACKSTONE, CALCITE, TUFF, SAND, RED_SAND,
            PACKED_ICE, BLUE_ICE, SNOW, ICE, SNOW_LAYER, POWDER_SNOW, GRAVEL, CLAY, MUD,
            DRIPSTONE, GRASS,
            AMETHYST, OBSIDIAN, MAGMA, TERRACOTTA, SANDSTONE,
            // ACT-2 additions: the soil subsurface of a habitable world, and the grey second
            // tone of a barren regolith.
            DIRT, ANDESITE, PODZOL,
            // R2 barren badlands colour bands
            WHITE_TERRACOTTA, LIGHT_GRAY_TERRACOTTA, ORANGE_TERRACOTTA, YELLOW_TERRACOTTA,
            BROWN_TERRACOTTA, RED_TERRACOTTA,
            // R1 crystal family
            QUARTZ, SMOOTH_QUARTZ, BUDDING_AMETHYST, CYAN_GLASS, PINK_GLASS, PURPLE_GLASS,
            TINTED_GLASS, SMOOTH_BASALT);
}
