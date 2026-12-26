package com.modscreating.unlimitedspace.core.worldgen.materials;

import static com.modscreating.unlimitedspace.core.worldgen.materials.MaterialRole.ACCENT;
import static com.modscreating.unlimitedspace.core.worldgen.materials.MaterialRole.CAVE;
import static com.modscreating.unlimitedspace.core.worldgen.materials.MaterialRole.CRATER;
import static com.modscreating.unlimitedspace.core.worldgen.materials.MaterialRole.CRYSTAL;
import static com.modscreating.unlimitedspace.core.worldgen.materials.MaterialRole.DEEP_STONE;
import static com.modscreating.unlimitedspace.core.worldgen.materials.MaterialRole.GEOTHERMAL;
import static com.modscreating.unlimitedspace.core.worldgen.materials.MaterialRole.MOUNTAIN;
import static com.modscreating.unlimitedspace.core.worldgen.materials.MaterialRole.PRIMARY_SURFACE;
import static com.modscreating.unlimitedspace.core.worldgen.materials.MaterialRole.RARE;
import static com.modscreating.unlimitedspace.core.worldgen.materials.MaterialRole.SECONDARY_SURFACE;
import static com.modscreating.unlimitedspace.core.worldgen.materials.MaterialRole.SEDIMENT;
import static com.modscreating.unlimitedspace.core.worldgen.materials.MaterialRole.SOIL;

import java.util.List;

/**
 * Second half of the Unlimited Space custom material library (R16 planet-diversity foundation):
 * the impact / cryogenic / sedimentary / luminous specialties. See {@link CustomMaterials} for
 * the primary rock set. Split across two classes purely to keep each source file small.
 */
final class CustomMaterialsExtra {

    private CustomMaterialsExtra() {}

    static final MaterialSpec IMPACTITE = MaterialCatalog.spec("us.impactite",
            MaterialFamily.ROCK_IMPACT, "unlimitedspace:impactite")
            .tags(MaterialTag.IMPACT, MaterialTag.FRACTURED, MaterialTag.METAMORPHIC,
                    MaterialTag.SURFACE_FORMING)
            .rarity(0.40).temperature(0.0, 1.0).humidity(0.0, 1.0)
            .requiresImpact()
            .roles(CRATER, SECONDARY_SURFACE, DEEP_STONE, ACCENT)
            .visualRole(MaterialVisualRole.GLASSY).build();

    static final MaterialSpec CRYOCLAST = MaterialCatalog.spec("us.cryoclast",
            MaterialFamily.ROCK_FROZEN, "unlimitedspace:cryoclast")
            .tags(MaterialTag.COLD, MaterialTag.CRYOGENIC, MaterialTag.FRACTURED,
                    MaterialTag.SUBSURFACE_FORMING, MaterialTag.CAVE_FORMING)
            .rarity(0.35).temperature(0.0, VanillaMaterials.FROZEN_CEILING).humidity(0.10, 1.0)
            .roles(SECONDARY_SURFACE, DEEP_STONE, CAVE, MaterialRole.MOUNTAIN)
            .visualRole(MaterialVisualRole.FROZEN).build();

    static final MaterialSpec LUMINITE_ROCK = MaterialCatalog.spec("us.luminite_rock",
            MaterialFamily.ROCK_GLASS, "unlimitedspace:luminite_rock")
            .tags(MaterialTag.GLOWING, MaterialTag.CRYSTALLINE, MaterialTag.GEOTHERMAL,
                    MaterialTag.CAVE_FORMING, MaterialTag.RARE)
            .rarity(0.70).temperature(0.40, 1.0).humidity(0.0, 1.0)
            .minTectonicActivity(0.30)
            .roles(GEOTHERMAL, CRYSTAL, ACCENT, CAVE)
            .visualRole(MaterialVisualRole.LUMINOUS).build();

    static final MaterialSpec RED_DUST = MaterialCatalog.spec("us.red_dust",
            MaterialFamily.SAND_RED, "unlimitedspace:red_dust")
            .tags(MaterialTag.DRY, MaterialTag.FERRUGINOUS, MaterialTag.LOOSE,
                    MaterialTag.REGOLITH)
            .rarity(0.15).temperature(0.35, 1.0).humidity(0.0, 0.40)
            .roles(SEDIMENT, PRIMARY_SURFACE, SECONDARY_SURFACE, CRATER)
            .visualRole(MaterialVisualRole.GRANULAR).build();

    // ---- WG PASS B: desert sand-tone family + quicksand hazard -----------------------------
    /** Ivory / pale quartz sand: the lightest desert shade. */
    static final MaterialSpec PALE_SAND = MaterialCatalog.spec("us.pale_sand",
            MaterialFamily.SAND_PALE, "unlimitedspace:pale_sand")
            .tags(MaterialTag.DRY, MaterialTag.LOOSE, MaterialTag.SILICEOUS, MaterialTag.REGOLITH)
            .rarity(0.08).temperature(0.25, 0.95).humidity(0.0, 0.65)
            .roles(SEDIMENT, PRIMARY_SURFACE, SECONDARY_SURFACE)
            .visualRole(MaterialVisualRole.GRANULAR).build();

    /** Warm orange-gold sand: a sun-warmed desert shade. */
    static final MaterialSpec AMBER_SAND = MaterialCatalog.spec("us.amber_sand",
            MaterialFamily.SAND_PALE, "unlimitedspace:amber_sand")
            .tags(MaterialTag.DRY, MaterialTag.LOOSE, MaterialTag.REGOLITH)
            .rarity(0.10).temperature(0.32, 1.0).humidity(0.0, 0.55)
            .roles(SEDIMENT, PRIMARY_SURFACE, SECONDARY_SURFACE)
            .visualRole(MaterialVisualRole.GRANULAR).build();

    /** Red-brown ferruginous sand: an iron-stained desert shade. */
    static final MaterialSpec RUST_SAND = MaterialCatalog.spec("us.rust_sand",
            MaterialFamily.SAND_RED, "unlimitedspace:rust_sand")
            .tags(MaterialTag.DRY, MaterialTag.FERRUGINOUS, MaterialTag.LOOSE,
                    MaterialTag.REGOLITH)
            .rarity(0.14).temperature(0.38, 1.0).humidity(0.0, 0.45)
            .roles(SEDIMENT, PRIMARY_SURFACE, SECONDARY_SURFACE)
            .visualRole(MaterialVisualRole.GRANULAR).build();

    /** Dark charcoal-brown heavy-mineral sand: a dark desert shade. */
    static final MaterialSpec DARK_SAND = MaterialCatalog.spec("us.dark_sand",
            MaterialFamily.SAND_DARK, "unlimitedspace:dark_sand")
            .tags(MaterialTag.DRY, MaterialTag.LOOSE, MaterialTag.REGOLITH)
            .rarity(0.18).temperature(0.30, 0.95).humidity(0.0, 0.55)
            .roles(SEDIMENT, PRIMARY_SURFACE, SECONDARY_SURFACE)
            .visualRole(MaterialVisualRole.GRANULAR).build();

    /**
     * Quicksand: a hazard block placed ONLY by the desert feature stage (patches inside the
     * flat dune plain), never by the role/variant tables - it therefore declares only ACCENT
     * so it can never become a blanket sediment.
     */
    static final MaterialSpec QUICKSAND = MaterialCatalog.spec("us.quicksand",
            MaterialFamily.SAND_DARK, "unlimitedspace:quicksand")
            .tags(MaterialTag.DRY, MaterialTag.LOOSE, MaterialTag.REGOLITH)
            .rarity(0.85).temperature(0.30, 1.0).humidity(0.0, 0.50)
            .roles(ACCENT)
            .visualRole(MaterialVisualRole.GRANULAR).build();

    static final MaterialSpec FROST_SOIL = MaterialCatalog.spec("us.frost_soil",
            MaterialFamily.SOIL_FROZEN, "unlimitedspace:frost_soil")
            .tags(MaterialTag.COLD, MaterialTag.CRYOGENIC, MaterialTag.LOOSE,
                    MaterialTag.SURFACE_FORMING, MaterialTag.REGOLITH)
            .rarity(0.20).temperature(0.0, VanillaMaterials.FROZEN_CEILING).humidity(0.10, 1.0)
            .roles(SOIL, PRIMARY_SURFACE)
            // V3.3: frozen soil reads as frost, not as lush organics. The ORGANIC visual
            // role would let the SOLID_ICE primary veto drop it; FROZEN keeps it a legal
            // ice-shell primary (snow/frost language) while SOIL still gates real organics.
            .visualRole(MaterialVisualRole.FROZEN).build();

    static final MaterialSpec SALT_CRUST = MaterialCatalog.spec("us.salt_crust",
            MaterialFamily.SOIL_SALT, "unlimitedspace:salt_crust")
            .tags(MaterialTag.SALINE, MaterialTag.DRY, MaterialTag.CALCAREOUS,
                    MaterialTag.SURFACE_FORMING, MaterialTag.LAYERED)
            .rarity(0.35).temperature(0.20, 0.85).humidity(0.05, 0.55)
            .requiresWater()
            .roles(SOIL, SEDIMENT, SECONDARY_SURFACE, CRATER)
            .visualRole(MaterialVisualRole.PALE_STONE).build();

    static final MaterialSpec CRYSTALSTONE = MaterialCatalog.spec("us.crystalstone",
            MaterialFamily.ROCK_CRYSTALLINE, "unlimitedspace:crystalstone")
            .tags(MaterialTag.CRYSTALLINE, MaterialTag.GLOWING, MaterialTag.SILICEOUS,
                    MaterialTag.DEEP_FORMING, MaterialTag.RARE)
            .rarity(0.75).temperature(0.0, 0.95).humidity(0.0, 1.0)
            .requiresCrystals()
            // R1: crystalstone is a primary crystalline rock of a CRYSTAL world (deep + mountain).
            .roles(PRIMARY_SURFACE, SECONDARY_SURFACE, MOUNTAIN, CRYSTAL, RARE, DEEP_STONE, CAVE)
            .visualRole(MaterialVisualRole.CRYSTALLINE).build();

    /** The remaining custom set in stable catalogue order. */
    static final List<MaterialSpec> SPECIAL_SET = List.of(
            IMPACTITE, CRYOCLAST, LUMINITE_ROCK, RED_DUST, PALE_SAND, AMBER_SAND, RUST_SAND,
            DARK_SAND, QUICKSAND, FROST_SOIL, SALT_CRUST, CRYSTALSTONE);
}
