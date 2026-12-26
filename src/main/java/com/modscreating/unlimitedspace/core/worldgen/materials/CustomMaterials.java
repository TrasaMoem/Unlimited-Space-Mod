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
 * Unlimited Space custom material library (R16 planet-diversity foundation).
 *
 * <p>The proof-of-concept block set the planet generator draws from. Every entry is a real
 * registered block ({@code unlimitedspace:...}) with full {@link MaterialSpec} metadata, so its
 * admissibility is decided by {@link MaterialRules} rather than by name matching. Split out of
 * {@link MaterialCatalog} purely to keep each source file small and readable.
 */
final class CustomMaterials {

    private CustomMaterials() {}

    // ACT-2: it carries the VOLCANIC tag now. The material is a basalt, but its FAMILY stays
    // ROCK_DARK because changing the family moved the geothermal pool's composition and broke an
    // existing guard (sulfurstone rose from <10% to 26% of the geothermal role). The identity
    // reading is fixed in MaterialSemantics.familyOf instead: an explicitly VOLCANIC dark rock is
    // VOLCANIC_DARK, which is what a volcanic world's own primary must read as (measured before:
    // VOLCANIC_DARK+ASH 0.495 on system_0006_planet_01, guard 0.70).
    static final MaterialSpec ASTRAL_BASALT = MaterialCatalog.spec("us.astral_basalt",
            MaterialFamily.ROCK_DARK, "unlimitedspace:astral_basalt")
            .tags(MaterialTag.IGNEOUS, MaterialTag.DENSE, MaterialTag.VOLCANIC,
                    MaterialTag.SUBSURFACE_FORMING, MaterialTag.DEEP_FORMING)
            .rarity(0.10).temperature(0.0, 0.85).humidity(0.0, 1.0)
            .roles(PRIMARY_SURFACE, SECONDARY_SURFACE, DEEP_STONE, MOUNTAIN, CAVE)
            .visualRole(MaterialVisualRole.DARK_STONE).build();

    static final MaterialSpec EMBER_BASALT = MaterialCatalog.spec("us.ember_basalt",
            MaterialFamily.ROCK_VOLCANIC, "unlimitedspace:ember_basalt")
            .tags(MaterialTag.HOT, MaterialTag.IGNEOUS, MaterialTag.VOLCANIC,
                    MaterialTag.MOLTEN, MaterialTag.SURFACE_FORMING)
            .rarity(0.35).temperature(0.55, 1.0).humidity(0.0, 0.65)
            .requiresVolcanism().minTectonicActivity(0.35)
            .roles(PRIMARY_SURFACE, SECONDARY_SURFACE, MOUNTAIN, GEOTHERMAL, CRATER)
            .visualRole(MaterialVisualRole.RED_ROCK).build();

    static final MaterialSpec FROSTSTONE = MaterialCatalog.spec("us.froststone",
            MaterialFamily.ROCK_FROZEN, "unlimitedspace:froststone")
            .tags(MaterialTag.COLD, MaterialTag.CRYOGENIC, MaterialTag.COHESIVE,
                    MaterialTag.SURFACE_FORMING, MaterialTag.SUBSURFACE_FORMING)
            .rarity(0.25).temperature(0.0, VanillaMaterials.FROZEN_CEILING).humidity(0.0, 1.0)
            .roles(PRIMARY_SURFACE, SECONDARY_SURFACE, MOUNTAIN, CAVE)
            .visualRole(MaterialVisualRole.FROZEN).build();

    static final MaterialSpec RUSTROCK = MaterialCatalog.spec("us.rustrock",
            MaterialFamily.ROCK_METALLIC, "unlimitedspace:rustrock")
            .tags(MaterialTag.DRY, MaterialTag.FERRUGINOUS, MaterialTag.METALLIC,
                    MaterialTag.SEDIMENTARY, MaterialTag.SURFACE_FORMING)
            .rarity(0.30).temperature(0.30, 1.0).humidity(0.0, 0.45)
            .minMetallicity(0.35)
            .roles(PRIMARY_SURFACE, SECONDARY_SURFACE, DEEP_STONE, ACCENT, ORE_HOST)
            .visualRole(MaterialVisualRole.RED_ROCK).build();

    static final MaterialSpec CINDERSTONE = MaterialCatalog.spec("us.cinderstone",
            MaterialFamily.ROCK_VOLCANIC, "unlimitedspace:cinderstone")
            .tags(MaterialTag.HOT, MaterialTag.VOLCANIC, MaterialTag.POROUS,
                    MaterialTag.SURFACE_FORMING, MaterialTag.REGOLITH)
            .rarity(0.30).temperature(0.50, 1.0).humidity(0.0, 0.55)
            .requiresVolcanism()
            // ACT V3.8 STAGE 4: cinder / scoria IS loose volcanic ejecta - ash, not bedrock. It
            // therefore has to be a legal SEDIMENT candidate, because a volcanic planet elects the
            // SEDIMENT role on 41% of its columns from its real dune / lake signals, and until now
            // that role had NO loose volcanic material at all: pale quartz sand took 41% of the
            // surface of a volcanic world. The material was always declared POROUS + REGOLITH; only
            // the role list was missing the deposit role it physically belongs to.
            .roles(PRIMARY_SURFACE, SECONDARY_SURFACE, CRATER, ACCENT, SEDIMENT, GEOTHERMAL)
            .visualRole(MaterialVisualRole.DARK_STONE).build();

    static final MaterialSpec PRISMSTONE = MaterialCatalog.spec("us.prismstone",
            MaterialFamily.ROCK_CRYSTALLINE, "unlimitedspace:prismstone")
            .tags(MaterialTag.CRYSTALLINE, MaterialTag.SILICEOUS, MaterialTag.GLOSSY,
                    MaterialTag.SUBSURFACE_FORMING, MaterialTag.ACCENT)
            .rarity(0.55).temperature(0.0, 0.90).humidity(0.0, 1.0)
            .requiresCrystals()
            // R1: prismstone is the cyan/blue crystal of a CRYSTAL world, so it must be able to
            // lead the blanket and build the glassy ridges, not only sit in an accent slot.
            .roles(PRIMARY_SURFACE, SECONDARY_SURFACE, MOUNTAIN, ACCENT, CRYSTAL, CAVE)
            .visualRole(MaterialVisualRole.CRYSTALLINE).build();

    static final MaterialSpec SULFURSTONE = MaterialCatalog.spec("us.sulfurstone",
            MaterialFamily.ROCK_SULFURIC, "unlimitedspace:sulfurstone")
            .tags(MaterialTag.HOT, MaterialTag.SULFUROUS, MaterialTag.VOLCANIC,
                    MaterialTag.SEDIMENTARY, MaterialTag.SURFACE_FORMING)
            .rarity(0.45).temperature(0.55, 1.0).humidity(0.0, 0.70)
            .requiresVolcanism()
            // ACT-2: the GEOTHERMAL role stays (the pool needs several ash-family entries), but the
            // PALETTE may no longer resolve a CHEMICAL visual role as the geothermal substrate -
            // see PlanetGeologyPalette.preferNonChemical. With the zone-scale boost a chemical
            // substrate took 26% of the role, against the guard "< 10%".
            .roles(SECONDARY_SURFACE, GEOTHERMAL, ACCENT, CRATER)
            .visualRole(MaterialVisualRole.CHEMICAL).build();

    /**
     * R2 BARREN BADLANDS: cracked clay flats. Vanilla has no cracked-clay block, so this spec
     * reuses {@code minecraft:clay} as a DRY cohesive sedimentary bed (no water requirement, low
     * humidity window) for the dried mud-crack flats of a barren badlands world. Its own spec id
     * keeps it separate from the wet river-bed {@code van.clay} (MARINE_DEPOSIT, humidity 0.35+).
     */
    static final MaterialSpec CRACKED_CLAY = MaterialCatalog.spec("us.cracked_clay",
            MaterialFamily.ROCK_SEDIMENTARY, "minecraft:clay")
            .tags(MaterialTag.DRY, MaterialTag.SEDIMENTARY, MaterialTag.LAYERED,
                    MaterialTag.COHESIVE, MaterialTag.SILICEOUS)
            .rarity(0.30).temperature(0.20, 0.95).humidity(0.0, 0.55)
            .roles(PRIMARY_SURFACE, SECONDARY_SURFACE, DEEP_STONE, MOUNTAIN, SEDIMENT, SOIL)
            .visualRole(MaterialVisualRole.GRANULAR).build();

    /** The custom rock/soil set in stable catalogue order. */
    static final List<MaterialSpec> ROCK_SET = List.of(
            ASTRAL_BASALT, EMBER_BASALT, FROSTSTONE, RUSTROCK, CINDERSTONE, PRISMSTONE, SULFURSTONE,
            CRACKED_CLAY);
}
