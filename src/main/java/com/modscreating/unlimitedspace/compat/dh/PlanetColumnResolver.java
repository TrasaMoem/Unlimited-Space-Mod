package com.modscreating.unlimitedspace.compat.dh;

import com.modscreating.unlimitedspace.core.planets.PlanetSurface;
import com.modscreating.unlimitedspace.core.worldgen.PlanetWorldgenProfile;
import com.modscreating.unlimitedspace.core.worldgen.TerrainGenerators;
import com.modscreating.unlimitedspace.core.worldgen.admissibility.PlanetAdmissibility;
import com.modscreating.unlimitedspace.core.worldgen.biome.BiomeMaskField;
import com.modscreating.unlimitedspace.core.worldgen.biome.SubBiome;
import com.modscreating.unlimitedspace.core.worldgen.biome.V3ColumnSampler;
import com.modscreating.unlimitedspace.core.worldgen.biome.WorldgenColumnSample;
import com.modscreating.unlimitedspace.core.worldgen.climate.ClimateField;
import com.modscreating.unlimitedspace.core.worldgen.features.CrystalZones;
import com.modscreating.unlimitedspace.core.worldgen.geography.MacroSample;
import com.modscreating.unlimitedspace.core.worldgen.geology.GeologicalProvince;
import com.modscreating.unlimitedspace.core.worldgen.geology.GeologicalProvinceContext;
import com.modscreating.unlimitedspace.core.worldgen.geology.GeologyColumns;
import com.modscreating.unlimitedspace.core.worldgen.geology.PlanetGeologyProfile;
import com.modscreating.unlimitedspace.core.worldgen.materials.MaterialCatalog;
import com.modscreating.unlimitedspace.core.worldgen.materials.MaterialRole;
import com.modscreating.unlimitedspace.core.worldgen.materials.MaterialVariantField;
import com.modscreating.unlimitedspace.core.worldgen.materials.MaterialZoneMap;
import com.modscreating.unlimitedspace.core.worldgen.materials.PlanetMaterial;
import com.modscreating.unlimitedspace.core.worldgen.materials.PlanetMaterialRoleSelector;
import com.modscreating.unlimitedspace.core.worldgen.surface.SurfaceCategory;
import com.modscreating.unlimitedspace.core.worldgen.terrain.LandformIdentity;
import com.modscreating.unlimitedspace.core.worldgen.terrain.SeabedProfile;
import com.modscreating.unlimitedspace.core.worldgen.terrain.TerrainGenerator;
import com.modscreating.unlimitedspace.core.worldgen.terrain.TerrainShaper;
import com.modscreating.unlimitedspace.core.worldgen.terrain.WindDirectionField;
import com.modscreating.unlimitedspace.worldgen.planet.PlanetBlocks;
import com.modscreating.unlimitedspace.worldgen.planet.PlanetChunkGenerator;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.reflect.Field;
import java.util.EnumMap;
import java.util.Map;

/**
 * Resolves the analytic surface of one planet column (height + surface/subsurface/fluid block)
 * for the Distant Horizons LOD generator.
 *
 * <p>{@link PlanetChunkGenerator} computes the per-column surface block inline inside
 * {@code fillFromNoise}, mixing province, material zone, micro-facies, dither, variant, crystal
 * zone, dune and landform-exposure rules. That code lives in {@code worldgen/**}, which this
 * compatibility layer must not modify, so the same read-only helpers and fields are reached
 * reflectively and the (short) selection sequence is mirrored here.
 *
 * <p><b>No generator scratch is touched.</b> {@code PlanetChunkGenerator}'s {@code shaper},
 * {@code columns}, {@code v3Sampler}, {@code columnSample} and material variant fields all own
 * mutable per-column scratch shared with chunk-generation threads. This resolver builds its own
 * private, resolver-owned pipeline from the immutable {@link PlanetWorldgenProfile}
 * ({@code TerrainShaper}, {@code GeologyColumns}, {@code V3ColumnSampler},
 * {@code MaterialVariantField} tables) and samples only through those private instances under
 * this object's monitor. The generator is read once at construction for its resolved-once
 * configuration tables (palette states, flags, sea level) and never called again.
 *
 * <p>If any reflective handle is missing (e.g. after a worldgen refactor) the resolver degrades
 * to the planet's primary surface block from {@code getBaseColumn} semantics and logs once; it
 * never throws into Distant Horizons' generation threads.
 */
final class PlanetColumnResolver {

    private static final Logger LOGGER = LoggerFactory.getLogger("unlimitedspace-dh");

    private static final double DUNE_MATERIAL_STRENGTH = 0.22;

    /** Mirrors {@code PlanetChunkGenerator.VARIANT_ROLES}: roles whose surface material varies. */
    private static final MaterialRole[] VARIANT_ROLES = {
            MaterialRole.PRIMARY_SURFACE,
            MaterialRole.SECONDARY_SURFACE,
            MaterialRole.MOUNTAIN,
            MaterialRole.SEDIMENT,
            MaterialRole.SOIL,
            MaterialRole.GEOTHERMAL,
            MaterialRole.CRYSTAL,
    };

    /** Per-column result, reused by the caller to avoid allocation. */
    static final class ColumnData {
        int surfaceY;
        BlockState surface;
        BlockState subsurface;
        BlockState fluid;
        boolean hasFluid;
        int fluidTopYExcl;
        int minY;
        int topY;
        boolean emptyColumn;
    }

    private final PlanetChunkGenerator generator;
    private final LevelHeightAccessor heightAccessor;

    private boolean reflective;
    private boolean fallbackWarned;

    // Generator field: only the immutable profile is read reflectively.
    private Field fProfile;

    // Resolved-once generator configuration (read once in init, immutable afterwards).
    private Field fZoneSurfaceStates;
    private Field fSurfaceStates;
    private Field fSubsurfaceStates;
    private Field fCrystalZoneStates;
    private Field fDuneSandAllowed;
    private Field fDuneSandState;
    private Field fDeepState;
    private Field fSurface;
    private Field fSubsurface;
    private Field fFluid;
    private Field fHasWater;

    private int minY;
    private int topY;
    private int seaLevel;
    private boolean gasGiant;

    private PlanetWorldgenProfile profile;
    private PlanetGeologyProfile geology;

    // Resolver-owned sampling pipeline (private scratch, never the generator's).
    private TerrainGenerator terrain;
    private TerrainShaper shaper;
    private GeologyColumns columns;
    private V3ColumnSampler sampler;
    private final MacroSample macroScratch = new MacroSample();
    /**
     * Dedicated column scratch owned by this resolver. Never use the generator's shared
     * {@code columnSample}: chunk-generation threads reuse and {@code reset()} that instance
     * concurrently (which nulls {@code provinceShares} mid-sample and caused an NPE).
     */
    private final WorldgenColumnSample columnScratch = new WorldgenColumnSample();

    // Resolved-once palette tables captured in init.
    private Map<GeologicalProvince, BlockState[]> zoneStatesByProvince;
    private Map<GeologicalProvince, BlockState> surfaceStates;
    private Map<GeologicalProvince, BlockState> subsurfaceStates;
    private BlockState[][] crystalZoneStates;
    private boolean duneSandAllowed;
    private BlockState duneSandState;
    private BlockState deepState;
    private BlockState globalSurface;
    private BlockState globalSubsurface;
    private BlockState globalFluid;
    private boolean hasWater;

    // Resolver-owned material variant tables (MaterialVariantField has mutable scratch).
    private final Map<MaterialRole, MaterialVariantField> materialVariants =
            new EnumMap<>(MaterialRole.class);
    private final Map<MaterialRole, BlockState[]> materialVariantStates =
            new EnumMap<>(MaterialRole.class);

    // Primary (fallback) values, also read reflectively.
    private BlockState primarySurface;
    private BlockState primarySubsurface;
    private BlockState primaryFluid;
    private boolean primaryHasWater;

    PlanetColumnResolver(PlanetChunkGenerator generator, LevelHeightAccessor heightAccessor) {
        this.generator = generator;
        this.heightAccessor = heightAccessor;
        this.init();
    }

    int minY() {
        return minY;
    }

    int topY() {
        return topY;
    }

    private void init() {
        this.minY = generator.getMinY();
        this.topY = minY + generator.getGenDepth();
        // getSeaLevel()/isGasGiant() call ensureProfile() (synchronized, idempotent), so the
        // generator's resolved-once profile and palette tables are ready before we read them.
        try {
            this.seaLevel = generator.getSeaLevel();
            this.gasGiant = generator.isGasGiant();
        } catch (Throwable t) {
            LOGGER.warn("[unlimitedspace][DH] planet generator profile warm-up failed: {}", t.toString());
        }
        boolean ok = true;
        try {
            fProfile = field("profile");
            fZoneSurfaceStates = field("planetZoneSurfaceStates");
            fSurfaceStates = field("planetSurfaceStates");
            fSubsurfaceStates = field("planetSubsurfaceStates");
            fCrystalZoneStates = field("crystalZoneStates");
            fDuneSandAllowed = field("duneSandAllowed");
            fDuneSandState = field("duneSandState");
            fDeepState = field("deepState");
            fSurface = field("surface");
            fSubsurface = field("subsurface");
            fFluid = field("fluid");
            fHasWater = field("hasWater");
        } catch (Throwable t) {
            ok = false;
            LOGGER.warn("[unlimitedspace][DH] planet column resolver unavailable ({}); using primary surface fallback.", t.toString());
        }
        this.reflective = ok;
        this.captureConfig();
        if (ok) {
            this.buildPrivatePipeline();
        }
    }

    @SuppressWarnings("unchecked")
    private void captureConfig() {
        try {
            if (fProfile != null) profile = (PlanetWorldgenProfile) fProfile.get(generator);
            geology = profile == null ? null : profile.geology();
            if (fZoneSurfaceStates != null) {
                zoneStatesByProvince = (Map<GeologicalProvince, BlockState[]>) fZoneSurfaceStates.get(generator);
            }
            if (fSurfaceStates != null) {
                surfaceStates = (Map<GeologicalProvince, BlockState>) fSurfaceStates.get(generator);
            }
            if (fSubsurfaceStates != null) {
                subsurfaceStates = (Map<GeologicalProvince, BlockState>) fSubsurfaceStates.get(generator);
            }
            if (fCrystalZoneStates != null) {
                crystalZoneStates = (BlockState[][]) fCrystalZoneStates.get(generator);
            }
            if (fDuneSandAllowed != null) duneSandAllowed = fDuneSandAllowed.getBoolean(generator);
            if (fDuneSandState != null) duneSandState = (BlockState) fDuneSandState.get(generator);
            if (fDeepState != null) deepState = (BlockState) fDeepState.get(generator);
            if (fSurface != null) globalSurface = (BlockState) fSurface.get(generator);
            if (fSubsurface != null) globalSubsurface = (BlockState) fSubsurface.get(generator);
            if (fFluid != null) globalFluid = (BlockState) fFluid.get(generator);
            if (fHasWater != null) hasWater = fHasWater.getBoolean(generator);
        } catch (Throwable ignored) {
            // Tables stay null; resolveExact degrades to primary values.
        }
        primarySurface = globalSurface != null ? globalSurface : Blocks.STONE.defaultBlockState();
        primarySubsurface = globalSubsurface != null ? globalSubsurface : primarySurface;
        primaryFluid = globalFluid;
        primaryHasWater = hasWater;
    }

    /**
     * Builds the resolver's own sampling stack from the immutable profile, mirroring the
     * construction in {@code PlanetChunkGenerator.ensureProfile()} but with private scratch.
     */
    private void buildPrivatePipeline() {
        if (profile == null || geology == null) {
            return;
        }
        try {
            PlanetSurface surfaceClass = geology.physical() == null
                    ? null : geology.physical().surface();
            terrain = TerrainGenerators.from(profile);
            shaper = TerrainShaper.create(
                    terrain, profile.planetSeed(), geology.physical(), geology.provinces(),
                    geology.terrainSignature(), profile.baseHeight(), profile.amplitude(),
                    null, geology.geography(), geology.climate());
            columns = new GeologyColumns(geology);
            if (shaper != null) {
                ClimateField climateField = new ClimateField(
                        geology.climate(), shaper.character(),
                        new WindDirectionField(profile.planetSeed()));
                BiomeMaskField biomeField = new BiomeMaskField(
                        shaper.character(), climateField,
                        BiomeMaskField.candidatesFor(
                                PlanetAdmissibility.of(geology.physical(), profile.properties().surface()),
                                profile.properties().surface()));
                sampler = new V3ColumnSampler(shaper, climateField, biomeField, geology.provinces());
            }
            long faciesSeed = profile.materialSeed();
            for (MaterialRole role : VARIANT_ROLES) {
                MaterialVariantField field = MaterialVariantField.forRole(
                        geology.physical(), role, faciesSeed, geology.palette().materialFor(role));
                if (field.size() == 0) {
                    continue;
                }
                BlockState[] states = new BlockState[field.size()];
                for (int i = 0; i < states.length; i++) {
                    states[i] = PlanetBlocks.material(field.at(i));
                }
                materialVariants.put(role, field);
                materialVariantStates.put(role, states);
            }
            if (surfaceClass == null) {
                // no-op: kept for symmetry with the generator's surface-class checks
            }
        } catch (Throwable t) {
            LOGGER.warn("[unlimitedspace][DH] private planet sampling pipeline failed ({}); using primary surface fallback.",
                    t.toString());
            shaper = null;
            columns = null;
            sampler = null;
            materialVariants.clear();
            materialVariantStates.clear();
        }
    }

    private static Field field(String name) throws NoSuchFieldException {
        Field f = PlanetChunkGenerator.class.getDeclaredField(name);
        f.setAccessible(true);
        return f;
    }

    /**
     * Resolves the LOD column at block (bx, bz). The caller must hold this object's monitor.
     */
    void resolveColumn(int bx, int bz, ColumnData out) {
        out.minY = minY;
        out.topY = topY;
        out.emptyColumn = gasGiant;
        out.surfaceY = minY;
        out.hasFluid = false;
        out.fluidTopYExcl = minY;
        out.surface = Blocks.AIR.defaultBlockState();
        out.subsurface = primarySubsurface;
        out.fluid = Blocks.AIR.defaultBlockState();
        if (out.emptyColumn) {
            return;
        }
        try {
            if (!reflective) {
                resolveFallback(bx, bz, out);
                return;
            }
            resolveExact(bx, bz, out);
        } catch (Throwable t) {
            if (!fallbackWarned) {
                fallbackWarned = true;
                LOGGER.warn("[unlimitedspace][DH] planet column resolve failed at ({}, {}): {}; falling back to primary surface.",
                        bx, bz, t.toString());
            }
            try {
                resolveFallback(bx, bz, out);
            } catch (Throwable t2) {
                out.surfaceY = minY;
            }
        }
    }

    /** Mirrors {@code PlanetChunkGenerator.surfaceHeight} using the private shaper. */
    private int heightAt(int bx, int bz) {
        int h;
        if (shaper != null) {
            h = shaper.surfaceHeight(bx, bz);
        } else if (terrain != null) {
            h = (int) Math.round(terrain.height(bx, bz));
        } else {
            return minY;
        }
        h = SeabedProfile.apply(h, seaLevel,
                geology != null && geology.physical() != null ? geology.physical().surface() : null);
        int maxY = heightAccessor.getMaxBuildHeight() - 1;
        return Math.max(minY, Math.min(maxY, h));
    }

    private void resolveFallback(int bx, int bz, ColumnData out) {
        out.surfaceY = heightAt(bx, bz);
        out.surface = primarySurface;
        out.subsurface = primarySubsurface;
        out.fluid = primaryFluid;
        out.hasFluid = primaryHasWater && primaryFluid != null && !primaryFluid.isAir();
        out.fluidTopYExcl = Math.min(seaLevel, out.topY - 1) + 1;
    }

    private void resolveExact(int bx, int bz, ColumnData out) {
        int h = heightAt(bx, bz);
        out.surfaceY = h;

        BlockState globalSurface = this.globalSurface;
        BlockState globalSubsurface = this.globalSubsurface;
        BlockState globalFluid = this.globalFluid;
        boolean hasWater = this.hasWater;

        out.fluid = globalFluid;
        out.hasFluid = hasWater && globalFluid != null && !globalFluid.isAir();
        out.fluidTopYExcl = Math.min(seaLevel, out.topY - 1) + 1;

        GeologicalProvince province = GeologicalProvince.PLAINS;
        BlockState zoneSurface;
        BlockState columnSubsurface = globalSubsurface;

        if (profile != null && geology != null) {
            if (geology.geography() != null) {
                geology.geography().sample(bx, bz, macroScratch);
            }
            GeologicalProvinceContext ctx = PlanetChunkGenerator.provinceContextOf(geology, bx, bz);
            if (ctx != null) {
                province = ctx.province();
            }
            BlockState[] zoneStates = zoneStatesByProvince != null
                    ? zoneStatesByProvince.get(province) : null;
            if (zoneStates != null && zoneStates.length > 0) {
                SurfaceCategory category = SurfaceCategory.ROCKY;
                boolean sampled = false;
                if (sampler != null) {
                    sampler.sampleColumn(bx, bz, columnScratch);
                    sampled = columnScratch.x == bx && columnScratch.z == bz;
                    if (columnScratch.surfaceCategory != null) {
                        category = columnScratch.surfaceCategory;
                    }
                }
                double share = ctx == null ? 0.0 : ctx.confidence();
                int zone = PlanetMaterialRoleSelector.zoneAt(
                        geology.colorTheme(), share, category, profile.materialSeed(),
                        bx, bz, 1.0 - macroScratch.transitionWeight);
                zoneSurface = zoneStates[Math.min(Math.max(zone, 0), zoneStates.length - 1)];
                // Micro-facies texture inside the dominant slot only.
                if (zone == 0 && zoneStates.length > 4 && zoneStates[4] != zoneStates[0]
                        && MaterialZoneMap.microFacies01(profile.materialSeed(), bx, bz) < 0.35) {
                    zoneSurface = zoneStates[4];
                }
                // Local sub-biome may retint the secondary slot with an ecology role.
                if (zone == 1 && columns != null) {
                    SubBiome sub = columns.subBiomeAt(bx, bz, elevation01(profile, h));
                    PlanetMaterial eco = sub.preferredRole() == null
                            ? null : geology.palette().materialFor(sub.preferredRole());
                    if (eco != null && geology.colorTheme() != null
                            && geology.colorTheme().admits(MaterialCatalog.visualRoleOf(eco))) {
                        zoneSurface = PlanetBlocks.material(eco);
                    }
                }
                // Mirrors PlanetChunkGenerator.applyBoundaryDither / applyMaterialVariant against
                // our own column scratch and our own variant tables.
                zoneSurface = applyBoundaryDither(geology, zoneSurface, sampled);
                zoneSurface = applyMaterialVariant(geology, zoneSurface, sampled, bx, bz);
            } else {
                zoneSurface = surfaceStates != null
                        ? surfaceStates.getOrDefault(province, globalSurface)
                        : globalSurface;
            }
            if (subsurfaceStates != null) {
                columnSubsurface = subsurfaceStates.getOrDefault(province, globalSubsurface);
            }
        } else {
            zoneSurface = surfaceStates != null
                    ? surfaceStates.getOrDefault(province, globalSurface)
                    : globalSurface;
        }
        if (zoneSurface == null) {
            zoneSurface = globalSurface;
        }

        // Crystal colour regions replace the blanket material on crystal worlds.
        if (crystalZoneStates != null && profile != null) {
            int zone = CrystalZones.zoneAt(profile.materialSeed(), bx, bz);
            int sub = CrystalZones.zoneVariantIndex(profile.materialSeed(), zone, bx, bz);
            BlockState[] palette = crystalZoneStates[Math.min(zone, crystalZoneStates.length - 1)];
            if (palette != null && palette.length > 0) {
                zoneSurface = palette[Math.min(Math.max(sub, 0), palette.length - 1)];
            }
        }

        // Dune material override.
        if (duneSandAllowed && duneSandState != null && shaper != null
                && shaper.landformIdentity(bx, bz) == LandformIdentity.DUNE
                && shaper.landformStrength(bx, bz) >= DUNE_MATERIAL_STRENGTH) {
            zoneSurface = duneSandState;
        }

        // Landform exposure exposes deep rock at the surface.
        BlockState columnDeep = deepState != null ? deepState : columnSubsurface;
        double exposure = shaper != null ? shaper.landformExposure(bx, bz) : 0.0;
        out.surface = exposure > 0.60 ? columnDeep : zoneSurface;
        out.subsurface = columnDeep != null ? columnDeep : columnSubsurface;
        if (out.surface == null) {
            out.surface = globalSurface != null ? globalSurface : primarySurface;
        }
        if (out.subsurface == null) {
            out.subsurface = primarySubsurface;
        }
    }

    /** Mirror of PlanetChunkGenerator.applyBoundaryDither, reading our own column scratch. */
    private BlockState applyBoundaryDither(PlanetGeologyProfile geology, BlockState own, boolean sampled) {
        if (own == null || geology == null || !sampled) {
            return own;
        }
        WorldgenColumnSample c = columnScratch;
        double share = c.runnerUpShare01;
        if (!(share > 0.0) || c.runnerUpMaterialRole == null) {
            return own;
        }
        if (c.dither01 >= share) {
            return own;
        }
        PlanetMaterial neighbour = geology.palette().materialFor(c.runnerUpMaterialRole);
        if (neighbour == null) {
            return own;
        }
        if (geology.colorTheme() != null
                && !geology.colorTheme().admits(MaterialCatalog.visualRoleOf(neighbour))) {
            return own;
        }
        return PlanetBlocks.material(neighbour);
    }

    /** Mirror of PlanetChunkGenerator.applyMaterialVariant, reading our own variant tables. */
    private BlockState applyMaterialVariant(PlanetGeologyProfile geology, BlockState own,
                                            boolean sampled, int bx, int bz) {
        if (!sampled) {
            return own;
        }
        if (materialVariants.isEmpty()) {
            return own;
        }
        WorldgenColumnSample c = columnScratch;
        MaterialRole role = c.materialRole;
        if (role == null) {
            return own;
        }
        MaterialVariantField field = materialVariants.get(role);
        BlockState[] states = materialVariantStates.get(role);
        if (field == null || states == null || states.length == 0) {
            return own;
        }
        int index = field.index(c, bx, bz);
        if (index < 0 || index >= states.length) {
            return own;
        }
        BlockState variant = states[index];
        if (variant == null) {
            return own;
        }
        PlanetSurface varSurface = geology == null || geology.physical() == null
                ? null : geology.physical().surface();
        boolean curatedPalette = varSurface == PlanetSurface.SOLID_DESERT
                || varSurface == PlanetSurface.SOLID_BARREN
                || varSurface == PlanetSurface.SOLID_ICE;
        if (!curatedPalette && geology != null && geology.colorTheme() != null) {
            PlanetMaterial mat = field.at(index);
            if (mat != null && !geology.colorTheme().admits(MaterialCatalog.visualRoleOf(mat))) {
                return own;
            }
        }
        return variant;
    }

    private static double elevation01(PlanetWorldgenProfile profile, int h) {
        double amplitude = profile.amplitude();
        double span = Math.max(1.0, 2.0 * amplitude);
        return Math.max(0.0, Math.min(1.0,
                (h - (profile.baseHeight() - amplitude)) / span));
    }
}
