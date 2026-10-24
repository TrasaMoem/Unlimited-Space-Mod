package com.modscreating.unlimitedspace.core.worldgen;

import com.modscreating.unlimitedspace.core.galaxy.Galaxy;
import com.modscreating.unlimitedspace.core.planets.Planet;
import com.modscreating.unlimitedspace.core.planets.PlanetId;
import com.modscreating.unlimitedspace.core.planets.PlanetProperties;
import com.modscreating.unlimitedspace.core.worldgen.biome.PlanetBiomeProfile;
import com.modscreating.unlimitedspace.core.worldgen.materials.PlanetMaterialProfile;
import com.modscreating.unlimitedspace.core.worldgen.geology.PlanetGeologyProfile;
import com.modscreating.unlimitedspace.core.worldgen.terrain.TerrainGenerator;

/**
 * Canonical root of procedural planet world generation (R8).
 *
 * <p>Single, Minecraft-free profile composing all sub-profiles. Evolved (not
 * replaced) from the R7 record: the flat terrain fields became a
 * {@link TerrainProfile}; the fixed {@code materialPalette} became a variable
 * {@link PlanetMaterialProfile}; new sub-profiles (biome, water, environment,
 * visual) were added as new fields on this same canonical type.
 *
 * <pre>
 * PlanetSeed ── PlanetProperties ── PlanetWorldgenProfile (this)
 *     ├── TerrainProfile        (TerrainPattern + shaping)
 *     ├── PlanetBiomeProfile     (climate-aware 1..5 presets + spatial distribution)
 *     ├── PlanetMaterialProfile  (roles + biome compat)
 *     ├── PlanetWaterProfile     (coverage-aware sea level + hydrology)
 *     ├── PlanetEnvironmentProfile (climate/atmosphere/gravity)
 *     └── PlanetVisualProfile    (deterministic sky/water/fog/sun colors)
 * </pre>
 *
 * <p>Deterministic: {@code (PlanetId, worldSeed)} → identical profile.
 * Pure domain: no Minecraft/NeoForge types. Lightweight placeholder
 * sub-profiles (vegetation/resources/structures) are reserved for future phases
 * and intentionally not materialized here.
 */
public record PlanetWorldgenProfile(
        PlanetId planetId,
        long planetSeed,
        PlanetProperties properties,
        TerrainProfile terrain,
        PlanetBiomeProfile biome,
        PlanetMaterialProfile material,
        PlanetWaterProfile water,
        PlanetEnvironmentProfile environment,
        PlanetVisualProfile visual,
        PlanetGeologyProfile geology,
        com.modscreating.unlimitedspace.core.habitability.LifeState life
) {

    /**
     * ACT 2: the canonical LIFE/WORLD state this profile's world must obey —
     * vegetation permission, mob capability and structure eligibility. Pure derived view;
     * the physical verdict behind it lives in the habitability package.
     */
    public com.modscreating.unlimitedspace.core.habitability.LifeState life() {
        return life;
    }

    /** Canonical accessor: geological subsystem (physical profile + provinces + palette). */
    public PlanetGeologyProfile geology() {
        return geology;
    }

        /** Back-compat accessor: primary terrain pattern. */
    public TerrainPattern terrainPattern() {
        return terrain.primaryPattern();
    }

    /** Back-compat accessor: material palette family. */
    public com.modscreating.unlimitedspace.core.worldgen.materials.MaterialFamily materialFamily() {
        return material.surface().family();
    }

    /** Back-compat accessor: material palette surface. */
    public com.modscreating.unlimitedspace.core.worldgen.materials.PlanetMaterial surfaceMaterialRaw() {
        return material.surface();
    }

    /** Back-compat accessor: reconstructed legacy palette view for old call-sites. */
    public com.modscreating.unlimitedspace.core.worldgen.materials.PlanetMaterialPalette materialPalette() {
        return com.modscreating.unlimitedspace.core.worldgen.materials.PlanetMaterialSelector
                .paletteFor(properties.surface(), materialSeed());
    }

    /** Back-compat: surface material role (Minecraft adapter). */
    public SurfaceMaterial surfaceMaterial() {
        return surfaceMaterialRaw().family() == com.modscreating.unlimitedspace.core.worldgen.materials.MaterialFamily.ICE
                ? SurfaceMaterial.ICE : surfaceMaterialRaw().family() == com.modscreating.unlimitedspace.core.worldgen.materials.MaterialFamily.SAND
                ? SurfaceMaterial.SAND : surfaceMaterialRaw().family() == com.modscreating.unlimitedspace.core.worldgen.materials.MaterialFamily.METAL
                ? SurfaceMaterial.METALLIC : SurfaceMaterial.STONE;
    }

    /** Back-compat: subsurface material role. */
    public SurfaceMaterial subsurfaceMaterial() {
        return SurfaceMaterial.ROCK;
    }

    /** Back-compat: fluid profile. */
    public FluidProfile fluid() {
        return water.fluid();
    }

    // --- subsystem seed accessors (consumed by PlanetChunkGenerator) ---
    public long terrainSeed()    { return properties.terrainSeed(); }
    public long biomeSeed()      { return properties.biomeSeed(); }
    public long materialSeed()   { return properties.materialSeed(); }
    public long structureSeed()  { return properties.structureSeed(); }
    public long vegetationSeed() { return properties.vegetationSeed(); }

    /** Back-compat accessor: base terrain height. */
    public double baseHeight() { return terrain.baseHeight(); }
    /** Back-compat accessor: terrain amplitude. */
    public double amplitude() { return terrain.amplitude(); }
    /** Back-compat accessor: terrain frequency. */
    public double frequency() { return terrain.frequency(); }
    /** Back-compat accessor: sea level (waterCoverage-aware). */
    public double seaLevel() { return water.seaLevel(); }
    /** Back-compat accessor: has water. */
    public boolean hasWater() { return water.fluid() != FluidProfile.NONE || water.hasRivers(); }
    /** Back-compat accessor: erosion. */
    public double erosion() { return properties.erosion(); }

    /**
     * Canonical factory: builds the complete profile from a Planet + planetId.
     *
     * @deprecated use {@link #from(PlanetId, long)} with the real world seed.
     */
    @Deprecated
    public static PlanetWorldgenProfile from(Planet planet) {
        return from(planet.id(), planet.properties());
    }

    /**
     * Canonical factory: builds the complete profile from a PlanetId + PlanetProperties.
     */
    public static PlanetWorldgenProfile from(PlanetId planetId, PlanetProperties p) {
        // ACT 2 fallback path (no system context available): the life state degrades to the
        // PHYSICAL habitability verdict alone. Runtime world creation never uses this path —
        // it always goes through the system-aware factory above or MoonWorldgenProfile.
        boolean physical = p.isHabitable();
        return from(planetId, p,
                com.modscreating.unlimitedspace.core.habitability.LifeState.of(physical,
                        com.modscreating.unlimitedspace.core.habitability.MobEcologyProfile
                                .of(p.seed().value(), physical).mobsEnabled()));
    }

    /**
     * ACT 2: canonical factory with the EXPLICIT life state — the single authoritative
     * constructor path (used by the system-aware factory and by MoonWorldgenProfile).
     */
    public static PlanetWorldgenProfile from(PlanetId planetId, PlanetProperties p,
                                             com.modscreating.unlimitedspace.core.habitability.LifeState life) {
        TerrainProfile terrain = TerrainProfile.from(p.seed().value(), p);
        PlanetBiomeProfile biome = PlanetBiomeProfile.create(p.seed().value(), p);
        PlanetMaterialProfile material = PlanetMaterialProfile.create(p.seed().value(), p, biome.presets());
        PlanetWaterProfile water = PlanetWaterProfile.create(p.seed().value(), p,
                terrain.baseHeight(), terrain.amplitude());
        PlanetEnvironmentProfile env = PlanetEnvironmentProfile.from(p);
        PlanetVisualProfile visual = PlanetVisualProfile.create(p.seed().value(), p);
        PlanetGeologyProfile geology = PlanetGeologyProfile.create(p.seed().value(), p);

        return new PlanetWorldgenProfile(planetId, p.seed().value(), p,
                terrain, biome, material, water, env, visual, geology, life);
    }

        /**
     * Canonical entry point from the real WorldSeed:
     * WorldSeed → Galaxy → StarSystem → PlanetSeed → PlanetProperties → profile.
     *
     * <p>ACT 2: this is the SYSTEM-AWARE canonical path. The life state is derived from the
     * deterministic {@code SystemHabitability} result of the owning system, so a physically
     * suitable planet that the pattern did NOT select hosts NO life/vegetation/mobs/structures.
     */
    public static PlanetWorldgenProfile from(PlanetId planetId, long worldSeed) {
        Galaxy galaxy = Galaxy.from(worldSeed);
        com.modscreating.unlimitedspace.core.stars.StarSystem system =
                galaxy.getStarSystem(planetId.system());
        Planet planet = system.getPlanet(planetId.orbitIndex());
        com.modscreating.unlimitedspace.core.habitability.SystemHabitability.Result habitability =
                com.modscreating.unlimitedspace.core.habitability.SystemHabitability.of(system);
        boolean actual = habitability.isActuallyHabitable(planetId.orbitIndex());
        // ACT-3 C1: a FOREST world is a LIVING world by identity.
        //
        // The defect this closes (ACT-2 §9.4, re-measured in docs/diag/ACT3-FOREST.md): the only
        // FOREST world of seed 19234 sits in a system that drew PATTERN 4, so no slot existed,
        // `actual` was false and the world grew no trees while its menu said "Forest". PATTERN 4 is
        // the user's own table ("this system has no habitable world") and the audit lane locks
        // "P4 → zero candidates" and "a non-candidate is never actually habitable", so the honest
        // fix is to stop deriving VEGETATION from the slot verdict for this one world class rather
        // than to bend the pattern: a forest surface that passes the canonical REC validator can
        // carry plants. Mobs and structures stay bound to `actual` (see LifeState.of's 3-arg form),
        // so nothing else about the world changes.
        boolean forestVegetation = actual
                || (planet.properties().type()
                        == com.modscreating.unlimitedspace.core.planets.PlanetType.FOREST
                    && com.modscreating.unlimitedspace.core.habitability.HabitabilityValidator
                            .isPhysicallyHabitable(
                                    com.modscreating.unlimitedspace.core.habitability
                                            .HabitabilityProfile.ofPlanet(planet.properties())));
        com.modscreating.unlimitedspace.core.habitability.LifeState life =
                com.modscreating.unlimitedspace.core.habitability.LifeState.of(actual,
                        forestVegetation,
                        com.modscreating.unlimitedspace.core.habitability.MobEcologyProfile
                                .of(planet.seed().value(), actual).mobsEnabled());
        return from(planetId, planet.properties(), life);
    }

        /** Convenience: resolve the TerrainGenerator for this planet's terrain seed. */
    public TerrainGenerator terrainGenerator() {
        return TerrainGenerators.from(this);
    }
}


