package com.modscreating.unlimitedspace.core.worldgen.materials;

/**
 * Data-driven planet material palette: which materials a planet uses and in which
 * layers. Kept separate from Minecraft terrain generation.
 *
 * <p>R8: the palette is now selected deterministically per planet (see
 * {@link PlanetMaterialSelector}) by surface category, so each planet gets a consistent
 * block family (rocky -> stone/deepslate, icy -> packed ice/blue ice, volcanic ->
 * basalt/blackstone, ...). The {@link #family()} of the surface material drives the
 * abstract {@link com.modscreating.unlimitedspace.core.worldgen.SurfaceMaterial} used
 * for identity, while the concrete {@code blockId}s drive the Minecraft blocks.
 */
public record PlanetMaterialPalette(
        PlanetMaterial surface,
        PlanetMaterial subsurface,
        PlanetMaterial deepStone,
        PlanetMaterial sand,
        PlanetMaterial gravel) {

    /** Semantic family of the surface material (drives abstract SurfaceMaterial mapping). */
    public MaterialFamily family() {
        return surface.family();
    }

    public static PlanetMaterialPalette rocky() {
        return new PlanetMaterialPalette(
                PlanetMaterial.of("rocky.surface", MaterialFamily.ROCK, "minecraft:stone"),
                PlanetMaterial.of("rocky.subsurface", MaterialFamily.ROCK, "minecraft:stone"),
                PlanetMaterial.of("rocky.deepstone", MaterialFamily.ROCK, "minecraft:deepslate"),
                PlanetMaterial.of("rocky.sand", MaterialFamily.SAND, "minecraft:sand"),
                PlanetMaterial.of("rocky.gravel", MaterialFamily.ROCK, "minecraft:gravel"));
    }

    public static PlanetMaterialPalette icy() {
        return new PlanetMaterialPalette(
                PlanetMaterial.of("icy.surface", MaterialFamily.ICE, "minecraft:packed_ice"),
                PlanetMaterial.of("icy.subsurface", MaterialFamily.ICE, "minecraft:packed_ice"),
                PlanetMaterial.of("icy.deepstone", MaterialFamily.ROCK, "minecraft:deepslate"),
                PlanetMaterial.of("icy.sand", MaterialFamily.SAND, "minecraft:snow_block"),
                PlanetMaterial.of("icy.gravel", MaterialFamily.ICE, "minecraft:blue_ice"));
    }

    public static PlanetMaterialPalette desert() {
        // WG PASS C (R1 DESERT): sand-only identity fallback - sandstone strata, never terracotta
        // or gravel in a desert column.
        return new PlanetMaterialPalette(
                PlanetMaterial.of("desert.surface", MaterialFamily.SAND, "minecraft:sand"),
                PlanetMaterial.of("desert.subsurface", MaterialFamily.SAND, "minecraft:sandstone"),
                PlanetMaterial.of("desert.deepstone", MaterialFamily.SAND, "minecraft:sandstone"),
                PlanetMaterial.of("desert.sand", MaterialFamily.SAND, "minecraft:red_sand"),
                PlanetMaterial.of("desert.gravel", MaterialFamily.SAND, "minecraft:sandstone"));
    }

    public static PlanetMaterialPalette volcanic() {
        return new PlanetMaterialPalette(
                PlanetMaterial.of("volcanic.surface", MaterialFamily.METAL, "minecraft:basalt"),
                PlanetMaterial.of("volcanic.subsurface", MaterialFamily.ROCK, "minecraft:basalt"),
                PlanetMaterial.of("volcanic.deepstone", MaterialFamily.ALIEN_ROCK, "minecraft:blackstone"),
                PlanetMaterial.of("volcanic.sand", MaterialFamily.SAND, "minecraft:red_sand"),
                PlanetMaterial.of("volcanic.gravel", MaterialFamily.ROCK, "minecraft:cobbled_deepslate"));
    }

    public static PlanetMaterialPalette metallic() {
        return new PlanetMaterialPalette(
                PlanetMaterial.of("metallic.surface", MaterialFamily.METAL, "minecraft:smooth_basalt"),
                PlanetMaterial.of("metallic.subsurface", MaterialFamily.METAL, "minecraft:smooth_basalt"),
                PlanetMaterial.of("metallic.deepstone", MaterialFamily.ROCK, "minecraft:deepslate"),
                PlanetMaterial.of("metallic.sand", MaterialFamily.METAL, "minecraft:iron_block"),
                PlanetMaterial.of("metallic.gravel", MaterialFamily.METAL, "minecraft:iron_block"));
    }

    public static PlanetMaterialPalette oceanic() {
        return new PlanetMaterialPalette(
                PlanetMaterial.of("oceanic.surface", MaterialFamily.SAND, "minecraft:sand"),
                PlanetMaterial.of("oceanic.subsurface", MaterialFamily.SAND, "minecraft:sandstone"),
                PlanetMaterial.of("oceanic.deepstone", MaterialFamily.ROCK, "minecraft:stone"),
                PlanetMaterial.of("oceanic.sand", MaterialFamily.SAND, "minecraft:sand"),
                PlanetMaterial.of("oceanic.gravel", MaterialFamily.ROCK, "minecraft:gravel"));
    }

    /**
     * ACT-2: the HABITABLE rocky world (menu label "Forest"). Its visible layer is its living
     * cover; the mineral substrate underneath is the same rock a ROCKY world has.
     */
    public static PlanetMaterialPalette forest() {
        return new PlanetMaterialPalette(
                PlanetMaterial.of("forest.surface", MaterialFamily.SOIL_RICH, "minecraft:grass_block"),
                PlanetMaterial.of("forest.subsurface", MaterialFamily.SOIL_RICH, "minecraft:dirt"),
                PlanetMaterial.of("forest.deepstone", MaterialFamily.ROCK, "minecraft:stone"),
                PlanetMaterial.of("forest.sand", MaterialFamily.SAND, "minecraft:sand"),
                PlanetMaterial.of("forest.gravel", MaterialFamily.ROCK, "minecraft:gravel"));
    }

    /**
     * ACT-2: the ATMOSPHERE-FREE rocky world (Moon / Mercury). Grey regolith and impact rock;
     * its "sand" slot is a coarse regolith grit, never an erg.
     */
    public static PlanetMaterialPalette barren() {
        // WG PASS C (R2 BARREN): cracked hardpan plates - clay hardpan over sandstone strata.
        return new PlanetMaterialPalette(
                PlanetMaterial.of("barren.surface", MaterialFamily.ROCK_SEDIMENTARY,
                        "minecraft:clay"),
                PlanetMaterial.of("barren.subsurface", MaterialFamily.ROCK_SEDIMENTARY,
                        "minecraft:sandstone"),
                PlanetMaterial.of("barren.deepstone", MaterialFamily.ROCK_SEDIMENTARY,
                        "minecraft:sandstone"),
                PlanetMaterial.of("barren.sand", MaterialFamily.SAND, "minecraft:sand"),
                PlanetMaterial.of("barren.gravel", MaterialFamily.ROCK_SEDIMENTARY,
                        "minecraft:gravel"));
    }
}
