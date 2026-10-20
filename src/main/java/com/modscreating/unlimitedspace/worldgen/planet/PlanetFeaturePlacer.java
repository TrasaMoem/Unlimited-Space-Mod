package com.modscreating.unlimitedspace.worldgen.planet;

import com.modscreating.unlimitedspace.core.habitability.HabitableWaterSource;
import com.modscreating.unlimitedspace.core.planets.PlanetProperties;
import com.modscreating.unlimitedspace.core.seed.CelestialSeedCache;
import com.modscreating.unlimitedspace.core.seed.Seeds;
import com.modscreating.unlimitedspace.core.worldgen.biome.PlanetBiome;
import com.modscreating.unlimitedspace.core.worldgen.biome.WorldgenColumnSample;
import com.modscreating.unlimitedspace.core.worldgen.features.LavaPoolMorphology;
import com.modscreating.unlimitedspace.core.worldgen.features.OasisModel;
import com.modscreating.unlimitedspace.core.worldgen.fluids.FluidFamily;
import com.modscreating.unlimitedspace.core.worldgen.fluids.FluidInteractions;
import com.modscreating.unlimitedspace.core.worldgen.fluids.PlanetFluidProfile;
import com.modscreating.unlimitedspace.core.worldgen.fluids.WaterPhaseModel;
import com.modscreating.unlimitedspace.core.worldgen.geology.GeologicalProvince;
import com.modscreating.unlimitedspace.core.worldgen.geology.GeologicalProvinceContext;
import com.modscreating.unlimitedspace.core.worldgen.hydrology.HydrologyColumnGate;
import com.modscreating.unlimitedspace.core.worldgen.geology.PlanetGeologyProfile;
import com.modscreating.unlimitedspace.core.worldgen.resources.PlanetResource;
import com.modscreating.unlimitedspace.core.worldgen.resources.PlanetResourceSelector;
import com.modscreating.unlimitedspace.core.worldgen.structures.StructureSelector;
import com.modscreating.unlimitedspace.core.worldgen.vegetation.ForestFeatureModel;
import com.modscreating.unlimitedspace.core.worldgen.vegetation.VegetationSelector;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;

import java.util.List;

/**
 * R16 planet-diversity feature stage, extended R18 to a single unified context.
 *
 * <p>Every stage (ores / vegetation / structures) reads the SAME
 * {@link GeologicalProvinceContext} of a column that the terrain shaper and material palette
 * use — one deterministic source of truth. Coherence, not randomness: a Volcanic province hosts
 * volcanic ores + vents, a Crystal province crystal ores + clusters, a Crater province impact
 * minerals + glass, a Glacial province frozen minerals and sparse/no vegetation.
 *
 * <p>Deterministic and allocation-light: no {@code new Random()}, no BlockEntity, no world
 * scans. Block ids resolve against the live registry with a safe fallback.
 */
final class PlanetFeaturePlacer {

    private PlanetFeaturePlacer() {}

    /**
     * ACT-2 — how many solid blocks must stay BETWEEN the surface and the top of an ore vein.
     *
     * <p>The defect this constant closes: {@code applyOres} picked a Y from the resource's own
     * {@code minY..maxY} band and wrote the vein into any non-air block, with no reference to the
     * surface at all. On a planet whose terrain sits near the top of that band the vein landed IN
     * the grass, which is the reported "ore lying on the surface". The fix is a depth test against
     * the column's own surface height - not a new band, not a per-planet tuning value.
     */
    static final int ORE_MIN_COVER_BLOCKS = 4;

    /** Deterministic, province-aware ore placement for one chunk. */
    static void applyOres(PlanetChunkGenerator g, ChunkAccess chunk, int minBX, int minBZ,
                          GeologicalProvinceContext ctx) {
        PlanetProperties props = g.profileProfile() == null ? null : g.profileProfile().properties();
        if (props == null) return;
        int oreSeed = (int) props.oreSeed();
        int cx = chunk.getPos().x;
        int cz = chunk.getPos().z;
        // Iron/diamond are always candidates; exotic ores are province-gated and rarity-tiered.
        List<PlanetResource> resources = PlanetResourceSelector.distributeFor(oreSeed, cx, cz, ctx);
        if (resources.isEmpty()) return;

        for (PlanetResource r : resources) {
            BlockState ore = PlanetBlocks.byId(r.targetBlock());
            if (ore.isAir()) continue;
            long veinSeed = Seeds.derive(props.oreSeed(), "us.resources.vein", cx, cz, r.id().hashCode());
            int veinSize = Math.max(1, r.veinSize() / 2);
            int baseY = clampY(chunk, r.minY() + (int) (Math.abs(veinSeed % Math.max(1, r.maxY() - r.minY() + 1))));
            for (int i = 0; i < veinSize; i++) {
                int vx = (int) ((veinSeed >> (i * 5)) & 15);
                int vz = (int) ((veinSeed >> (i * 5 + 7)) & 15);
                int vy = baseY + (int) ((veinSeed >> (i * 5 + 13)) & 3) - 1;
                int bx = minBX + vx;
                int bz = minBZ + vz;
                // ACT-2: DEEP ONLY. An ore body is a subsurface feature; it may never sit on the
                // surface or inside the top ORE_MIN_COVER_BLOCKS of the column, whatever band the
                // resource declares. This is the one place every family's ores pass through.
                int surfaceY = g.surfaceHeight(bx, bz, chunk);
                if (vy > surfaceY - ORE_MIN_COVER_BLOCKS) continue;
                BlockPos pos = new BlockPos(bx, vy, bz);
                if (!chunk.getBlockState(pos).isAir()) {
                    chunk.setBlockState(pos, ore, false);
                }
            }
        }
    }

    /** Deterministic, province-aware vegetation for one chunk (sparse, biome-gated). */
    static void applyVegetation(PlanetChunkGenerator g, ChunkAccess chunk, int minBX, int minBZ, int sea) {
        PlanetProperties props = g.profileProfile() == null ? null : g.profileProfile().properties();
        PlanetGeologyProfile geology = g.geology();
        if (props == null || geology == null) return;
        // R23 (E-1): the living path is the ecology channel - SubBiome x organicPotential x
        // wetness x radiation cap x province compatibility. The legacy PlanetBiome enum is no
        // longer a vegetation driver (it stays only where registered-biome naming needs it).
        long vegetationSeed = props.vegetationSeed();
        // ACT 2: the actual-habitability gate — non-habitable worlds grow exactly zero plants.
        boolean vegetationPermitted = g.profileProfile().life() != null
                && g.profileProfile().life().vegetationPermitted();
        com.modscreating.unlimitedspace.core.worldgen.profile.PlanetPhysicalProfile physical =
                geology.physical();
        double organic = physical == null ? 0.0 : physical.organicPotential();
        double radiation = physical == null ? 0.0 : physical.radiation();
        double temperature = physical == null ? 0.5 : physical.temperature();
        double wetness = geology.environment() == null
                ? 0.4 : geology.environment().surfaceWetness();
        int h0 = g.surfaceHeight(minBX + 8, minBZ + 8, chunk);
        double span = Math.max(1.0, 2.0 * g.profileProfile().amplitude());

        for (int lx = 0; lx < 16; lx += 2) {
            for (int lz = 0; lz < 16; lz += 2) {
                int bx = minBX + lx;
                int bz = minBZ + lz;
                double elevation01 = Math.max(0.0, Math.min(1.0,
                        (g.surfaceHeight(bx, bz, chunk)
                                - (g.profileProfile().baseHeight() - g.profileProfile().amplitude())) / span));
                GeologicalProvinceContext ctx = g.columnContext(bx, bz, chunk);
                com.modscreating.unlimitedspace.core.worldgen.biome.SubBiome sub =
                        g.subBiomeAt(bx, bz, elevation01);
                com.modscreating.unlimitedspace.core.worldgen.vegetation.PlantDefinition plant =
                        VegetationSelector.decideEcology(vegetationSeed, props, vegetationPermitted,
                                sub, ctx, organic, radiation, wetness, temperature, bx, bz);
                if (plant == null) continue;

                int h = g.surfaceHeight(bx, bz, chunk);
                if (h <= sea) continue; // never underwater

                BlockState soil = PlanetBlocks.byId(plant.blockId());
                if (soil.isAir()) continue;
                BlockPos pos = new BlockPos(bx, h + 1, bz);
                if (chunk.getBlockState(pos).isAir()) {
                    chunk.setBlockState(pos, soil, false);
                }
            }
        }
    }

    // ============================================================================================
    // ACT-2: THE FOREST STAND
    // ============================================================================================

    private static final BlockState OAK_LOG = Blocks.OAK_LOG.defaultBlockState();
    private static final BlockState OAK_LEAVES = Blocks.OAK_LEAVES.defaultBlockState();
    private static final BlockState SPRUCE_LOG = Blocks.SPRUCE_LOG.defaultBlockState();
    private static final BlockState SPRUCE_LEAVES = Blocks.SPRUCE_LEAVES.defaultBlockState();
    private static final BlockState SHORT_GRASS = Blocks.SHORT_GRASS.defaultBlockState();
    private static final BlockState FERN = Blocks.FERN.defaultBlockState();

    /**
     * ACT-2 - the FOREST stand: trunks, crowns and ground cover.
     *
     * <h2>What was missing</h2>
     * {@link #applyVegetation} writes ONE block per sampled column - a flower, an orchid or a dead
     * bush - and there was no trunk, no crown and no tree anywhere in the pipeline. A world whose
     * whole vegetation budget is a scattered poppy cannot read as a forest no matter what its
     * palette says, which is half of the reported "no vegetation at all".
     *
     * <h2>Why a separate stage and not more flowers</h2>
     * A tree is a multi-block object with a footprint, a trunk and a canopy. It cannot be expressed
     * as "one block at h+1", and it must respect spacing (a stand, not a scatter), slope (no tree on
     * a cliff) and the chunk bounds (no cross-chunk writes from a worldgen stage). So the DECISION
     * lives in the pure {@link ForestFeatureModel} - measured in the test lane - and only the block
     * writing is here.
     *
     * <p>Gated on the world's own identity ({@code SOLID_FOREST}) AND on the canonical life
     * authority ({@code vegetationPermitted}), so it can never grow a tree on a dead world.
     */
    static void applyForest(PlanetChunkGenerator g, ChunkAccess chunk, int minBX, int minBZ, int sea) {
        com.modscreating.unlimitedspace.core.worldgen.PlanetWorldgenProfile p = g.profileProfile();
        if (p == null || p.geology() == null) return;
        var physical = p.geology().physical();
        if (physical == null || physical.surface()
                != com.modscreating.unlimitedspace.core.planets.PlanetSurface.SOLID_FOREST) {
            return;
        }
        if (p.life() == null || !p.life().vegetationPermitted()) return;

        double organic = physical.organicPotential();
        double density = p.properties() == null ? 0.0 : p.properties().vegetationDensity();
        double temperature = physical.temperature();
        double humidity = physical.humidity();
        int worldCeil = chunk.getMaxBuildHeight() - 2;
        long seed = p.vegetationSeed();

        ForestFeatureModel.Tree tree = new ForestFeatureModel.Tree();
        for (int lx = 0; lx < 16; lx++) {
            for (int lz = 0; lz < 16; lz++) {
                int bx = minBX + lx;
                int bz = minBZ + lz;
                int h = g.surfaceHeight(bx, bz, chunk);
                if (h <= sea) continue;                       // never underwater
                // Local slope from the four-neighbour height difference: a 1-block step over 1
                // block is 1.0, and the model refuses anything above 0.62.
                int hx = g.surfaceHeight(bx + 1, bz, chunk);
                int hz = g.surfaceHeight(bx, bz + 1, chunk);
                double slope = Math.min(1.0, 0.5 * (Math.abs(hx - h) + Math.abs(hz - h)));
                ForestFeatureModel.resolve(seed, bx, bz, temperature, humidity, organic, density,
                        slope, tree);
                if (!tree.present()) continue;
                if (h + tree.height + 2 > worldCeil) continue;
                placeTree(chunk, bx, h, bz, tree, minBX, minBZ);
            }
        }
        // Ground cover: the layer that makes the floor read as a meadow rather than as bare soil.
        // Same lattice family as the trees, one block at a time, only on air.
        for (int lx = 0; lx < 16; lx++) {
            for (int lz = 0; lz < 16; lz++) {
                int bx = minBX + lx;
                int bz = minBZ + lz;
                int h = g.surfaceHeight(bx, bz, chunk);
                if (h <= sea) continue;
                long hc = Seeds.derive(seed, "us.vegetation.cover", bx, bz);
                double cover = 0.55 * density * (0.4 + 0.6 * organic);
                if (Seeds.fraction(hc, 1L) >= cover) continue;
                BlockPos pos = new BlockPos(bx, h + 1, bz);
                if (!chunk.getBlockState(pos).isAir()) continue;
                chunk.setBlockState(pos, Seeds.fraction(hc, 2L) < 0.22 ? FERN : SHORT_GRASS, false);
            }
        }
    }

    /** Write one tree: trunk, then crown. Leaves never overwrite the trunk, air only. */
    private static void placeTree(ChunkAccess chunk, int bx, int groundY, int bz,
                                  ForestFeatureModel.Tree tree, int minBX, int minBZ) {
        boolean conifer = tree.species == ForestFeatureModel.Species.CONIFER;
        BlockState log = conifer ? SPRUCE_LOG : OAK_LOG;
        BlockState leaves = conifer ? SPRUCE_LEAVES : OAK_LEAVES;
        int top = groundY + tree.height;

        for (int y = groundY + 1; y <= top; y++) {
            for (int dx = 0; dx < tree.trunkRadius; dx++) {
                for (int dz = 0; dz < tree.trunkRadius; dz++) {
                    setIfInChunk(chunk, bx + dx, y, bz + dz, log, minBX, minBZ, true);
                }
            }
        }
        int r = tree.crownRadius;
        if (conifer) {
            // A cone: widest near the base of the crown, narrowing to a point at the top.
            int crownBase = top - (int) Math.round(tree.height * 0.62);
            for (int y = crownBase; y <= top + 1; y++) {
                double t = (double) (y - crownBase) / Math.max(1.0, (top + 1 - crownBase));
                int rr = (int) Math.round(r * (1.0 - t) + 0.35);
                for (int dx = -rr; dx <= rr; dx++) {
                    for (int dz = -rr; dz <= rr; dz++) {
                        if (dx * dx + dz * dz > rr * rr + 1) continue;
                        setIfInChunk(chunk, bx + dx, y, bz + dz, leaves, minBX, minBZ, false);
                    }
                }
            }
        } else {
            // A rounded crown centred two blocks below the top of the trunk.
            int cy = top - 1;
            for (int dy = -r; dy <= r; dy++) {
                for (int dx = -r; dx <= r; dx++) {
                    for (int dz = -r; dz <= r; dz++) {
                        double d = dx * dx + dz * dz + dy * dy * 1.35;
                        if (d > r * r + 0.6) continue;
                        setIfInChunk(chunk, bx + dx, cy + dy, bz + dz, leaves, minBX, minBZ, false);
                    }
                }
            }
        }
    }

    /**
     * Bounds-safe write. {@code force} is used for the trunk (it must be solid even where the
     * column already carries a plant); leaves are written into air only, so a crown never replaces
     * a cliff or another trunk.
     */
    private static void setIfInChunk(ChunkAccess chunk, int x, int y, int z, BlockState state,
                                     int minBX, int minBZ, boolean force) {
        if (x < minBX || x >= minBX + 16 || z < minBZ || z >= minBZ + 16) return;
        if (y < chunk.getMinBuildHeight() + 1 || y > chunk.getMaxBuildHeight() - 2) return;
        BlockPos pos = new BlockPos(x, y, z);
        BlockState existing = chunk.getBlockState(pos);
        if (!force && !existing.isAir()) return;
        chunk.setBlockState(pos, state, false);
    }

    /** Deterministic, province-aware small geological structure for one chunk. */
    static void applyStructure(PlanetChunkGenerator g, ChunkAccess chunk, int minBX, int minBZ, int sea) {
        PlanetProperties props = g.profileProfile() == null ? null : g.profileProfile().properties();
        if (props == null) return;
        // ACT 2: structure gate — non-habitable planet/moon surfaces host ZERO structures.
        // The unrelated space dimension (SpaceChunkGenerator) is deliberately NOT migrated here.
        if (g.profileProfile().life() == null || !g.profileProfile().life().structureEligible()) {
            return;
        }
        GeologicalProvinceContext ctx = g.columnContext(minBX + 8, minBZ + 8, chunk);
        var outcome = StructureSelector.decideFor(
                props.structureSeed(), props, ctx, chunk.getPos().x, chunk.getPos().z, minBX, minBZ);
        if (outcome.isEmpty()) return;

        StructureSelector.Outcome o = outcome.get();
        int h = g.surfaceHeight(minBX + o.localX(), minBZ + o.localZ(), chunk);
        if (h <= sea) return;
        BlockState ruin = PlanetBlocks.byId(o.structure().fakeBlockId());
        if (ruin.isAir()) ruin = Blocks.STONE.defaultBlockState();

        // Small footprint (feature cluster reads as one gesture, not a giant structure).
        int[][] offsets = {{0, 0}, {1, 0}, {0, 1}, {1, 1}, {2, 2}};
        for (int[] off : offsets) {
            BlockPos pos = new BlockPos(minBX + o.localX() + off[0], h, minBZ + o.localZ() + off[1]);
            if (!chunk.getBlockState(pos).isAir()) {
                chunk.setBlockState(pos, ruin, false);
            }
        }
    }

    private static int clampY(ChunkAccess chunk, int y) {
        int min = chunk.getMinBuildHeight() + 1;
        int max = chunk.getMaxBuildHeight() - 2;
        return Math.max(min, Math.min(max, y));
    }

    /**
     * ACT STAGE 4.1 — the continuous mask above which a column is a genuine river channel or lake
     * basin rather than ordinary ground, and the deepest standing body it may carve.
     *
     * <p>ACT-F F2: both constants now LIVE in {@link HydrologyColumnGate} together with the pure
     * gate / depth arithmetic, and this class reads them from there. The values are unchanged — the
     * extraction moved the authority so the plain JUnit lane can measure the decision without a
     * Minecraft classpath, and so "the test and the game agree" is structural.
     */
    private static final double HYDROLOGY_BLOCK_MASK = HydrologyColumnGate.HYDROLOGY_BLOCK_MASK;

    /** Deepest standing body the ordinary hydrology may carve, in blocks (a basin, not a sea). */
    private static final int HYDROLOGY_MAX_DEPTH_BLOCKS =
            HydrologyColumnGate.HYDROLOGY_MAX_DEPTH_BLOCKS;

    /**
     * ACT STAGE 4.1 — ORDINARY HYDROLOGY: rivers and lake basins as standing water blocks.
     *
     * <p>Reads the ALREADY-SOLVED drainage network through the existing {@code V3ColumnSampler} (so
     * the mask that decides the block is the same mask the biome, the surface category and the
     * material role already scored), and writes it with the EXISTING fluid pipeline: the planet's
     * own per-province {@link BlockState}, resolved once per world by {@link PlanetFluids} from the
     * planet's canonical {@link WaterPhaseModel.Phase}.
     *
     * <p>Every physical gate the rest of the fluid stage already enforces is enforced here too, so
     * the method cannot invent water:
     * <ul>
     *   <li>the planet must be able to hold a surface liquid at all ({@code phase.allowsLiquid()}),
     *       so a frozen world never gets standing liquid and a dry world gets nothing;</li>
     *   <li>the column must be ABOVE sea level — below sea the sea already owns it;</li>
     *   <li>the mask must clear its own continuous threshold, so a channel is a corridor and a
     *       basin is a body, never a per-column coin flip;</li>
     *   <li>the liquid column is bounded by the world's floor / ceiling and needs a solid floor
     *       block under it, so water can never hang over a void.</li>
     * </ul>
     *
     * <p>Nothing here is volcanic: a molten body on a hot world still goes through the unchanged
     * {@link LavaEligibility} gate in {@code applyFluidFeatures}, and an oasis still goes through
     * {@link OasisModel}. This only makes ORDINARY rivers and lakes visible.
     */
    private static void applyHydrologyWater(PlanetChunkGenerator g, ChunkAccess chunk,
                                            int minBX, int minBZ, int sea,
                                            PlanetGeologyProfile geology) {
        WaterPhaseModel.Phase phase = g.waterPhase();
        if (phase == null || !phase.allowsLiquid()) {
            return;   // a frozen / vapour / dry world has no standing liquid hydrology
        }
        int worldFloor = chunk.getMinBuildHeight() + 1;
        int worldCeil = chunk.getMaxBuildHeight() - 2;
        for (int lx = 0; lx < 16; lx++) {
            for (int lz = 0; lz < 16; lz++) {
                int bx = minBX + lx;
                int bz = minBZ + lz;
                WorldgenColumnSample col = g.v3Column(bx, bz);
                if (col == null) continue;
                // ACT-F F2: the gate, the depth and the block span are the pure production
                // arithmetic in HydrologyColumnGate; only the fluid resolution and the write stay
                // here. Same conditions, same order, same values.
                int h = g.surfaceHeight(bx, bz, chunk);
                HydrologyColumnGate.Column body = HydrologyColumnGate.columnFor(
                        col.riverMask, col.lakeMask, h, sea, worldFloor, worldCeil);
                if (body == null) continue;             // not a channel, not a basin, or sea owns it

                GeologicalProvinceContext colCtx = g.columnContext(bx, bz, chunk);
                BlockState fluid = g.fluidForColumn(colCtx == null ? null : colCtx.province(),
                        FluidFamily.WATER_LIKE, phase);
                if (fluid == null || fluid.isAir()) continue;

                // Depth grows with the mask: a small channel is shallow, a real basin is deeper.
                int depth = body.depth();
                int liquidTop = body.top();
                int floor = body.floor();
                BlockPos floorPos = new BlockPos(bx, floor, bz);
                if (chunk.getBlockState(floorPos).isAir()) continue;   // no support => no liquid
                for (int y = floor + 1; y <= liquidTop; y++) {
                    BlockPos pos = new BlockPos(bx, y, bz);
                    if (!chunk.getBlockState(pos).isAir()) {
                        chunk.setBlockState(pos, fluid, false);
                    }
                }
            }
        }
    }

    /**
     * R19 ambient life: fluid formations — volcanic lava-channel bottoms (priority 2),
     * geothermal brine pools (priority 3) and the rare GEOTHERMAL VENT.
     *
     * <p>Deterministic: pure function of {@code (featureSeed, chunk, province)}. Liquids
     * appear only where the planet's fluid profile physically admits them (the province's
     * local family resolves to a non-air fluid). Feature stage only — no fluid BlockEntity,
     * no world scans, a handful of setBlockState calls in the rare chunks that host features.
     */
    static void applyFluidFeatures(PlanetChunkGenerator g, ChunkAccess chunk, int minBX, int minBZ, int sea) {
        PlanetGeologyProfile geology = g.geology();
        if (geology == null || geology.fluidEcology() == null) return;
        GeologicalProvinceContext ctx = g.columnContext(minBX + 8, minBZ + 8, chunk);
        if (ctx == null) return;

        // ---- ACT STAGE 4.1: ORDINARY HYDROLOGY REACHES THE BLOCKS FIRST. ----
        // This is the existing fluid placement pipeline (the same surface-column walk, the same
        // per-province fluid BlockState, the same support / bounds / liquid-phase gates the R19
        // pools already use) — it is NOT a second water generator.
        //
        // The defect: `riverMask` / `lakeMask` were solved, published into WorldgenColumnSample and
        // consumed by biome / material / surface-category scoring, but the ONLY thing that ever
        // wrote a fluid block was the `h < sea` ocean test. So on an EARTHLIKE world the masks were
        // live for scoring and dead for blocks: measured riverMask>0 on 274/10201 columns and
        // lakeMask>0 on 545/10201, yet a world with real rivers and real lake basins produced none,
        // which is the reported "dry stone plain".
        applyHydrologyWater(g, chunk, minBX, minBZ, sea, geology);

        // Everything below is the VOLCANIC / GEOTHERMAL feature family, which is gated by its own
        // province intensity exactly as before — a river does not make a column volcanic.
        if (ctx.volcanicIntensity() < 0.5) return;   // volcanic/geothermal country only
        GeologicalProvince province = ctx.province();

        PlanetFluidProfile fluids = geology.fluidEcology();
        long featureSeed = geology.featureSeed();
        int cx = chunk.getPos().x;
        int cz = chunk.getPos().z;

        // Priority 2/3: the province's local fluid pools (VOLCANIC → molten channel bottoms,
        // GEOTHERMAL → brine pools). Only when the family resolves to a real liquid.
        // PHASE 3: geothermal pockets on a frozen world stay liquid (rare, geology-aware);
        // everywhere else the pool inherits the planet's water phase.
        FluidFamily family = fluids.familyAt(province);
        WaterPhaseModel.Phase poolPhase = WaterPhaseModel.geothermalPocketPhase(
                g.waterPhase(), province, geology.physical().geothermalFlux());
        BlockState poolFluid = PlanetFluids.blockFor(family, poolPhase);
        if (!poolFluid.isAir()) {
            long poolSeed = Seeds.derive(featureSeed, "us.features.pool", cx, cz);
            double chance = province == GeologicalProvince.VOLCANIC ? 0.10 : 0.08;
            // ACT-2: A LAVA BODY BELONGS TO AN EDIFICE, NOT TO A RANDOM CHUNK.
            //
            // The reported defect was "lava lakes, rivers and vents were never visible once".
            // The cause is this constant: a pool was a uniform 10% chance per VOLCANIC chunk,
            // decided WITHOUT looking at the relief - so on a world where cones cover a few
            // percent of the surface, almost every pool landed on the ash plain and the cones
            // themselves had none.
            //
            // `col.volcanicRelief` is the EXISTING published channel, and on a volcanic world it
            // already includes the edifice member (`ElevationField` adds levelEdifice to it). So
            // the pool's chance now reads the same signal the cone was built from: a chunk sitting
            // on a cone body gets a much higher chance, the plain keeps the background rate.
            if (province == GeologicalProvince.VOLCANIC) {
                WorldgenColumnSample centre = g.v3Column(minBX + 8, minBZ + 8);
                double relief = centre == null ? 0.0 : Math.abs(centre.volcanicRelief);
                // 0 below 8 blocks of edifice relief, 1 at 48 - a smooth, bounded ramp.
                double t = Math.max(0.0, Math.min(1.0, (relief - 8.0) / 40.0));
                double onEdifice = t * t * (3.0 - 2.0 * t);
                chance = 0.06 + 0.54 * onEdifice;
            }
            if (Seeds.fraction(poolSeed, 2L) < chance) {
                placePool(g, chunk, minBX, minBZ, sea, family, poolFluid, poolSeed);
            }
        }

        // Geothermal vent: rare, deterministic, land only.
        long ventSeed = Seeds.derive(featureSeed, "us.features.vent", cx, cz);
        double ventChance = province == GeologicalProvince.GEOTHERMAL ? 0.06 : 0.03;
        if (Seeds.fraction(ventSeed, 3L) < ventChance) {
            placeVent(g, chunk, minBX, minBZ, sea, ventSeed);
        }
    }


    /**
     * ACT V4: the pool's deterministic centre inside its own chunk, as
     * {@code {localX, localZ, radius}}.
     *
     * <p>Extracted from the placement loop so the OASIS can ask about the physics of the EXACT
     * column the basin will be carved into. The centre is a pure function of the pool seed, so the
     * eligibility probe and the placement can never disagree about where the basin is - and the
     * bounds margin is still guaranteed here, exactly as before.
     */
    private static int[] poolCentre(long seed, LavaPoolMorphology morph) {
        int radius = (int) Math.ceil(morph.maxRadius()) + 1;
        int span = Math.max(1, 16 - 2 * (radius + 1));
        int lx = radius + 1 + (int) (Seeds.fraction(seed, 4L) * span);
        int lz = radius + 1 + (int) (Seeds.fraction(seed, 5L) * span);
        return new int[] { lx, lz, radius };
    }
    /**
     * ACT 6 section 4: the MORPHOLOGY POOL placement.
     *
     * <p>The previous implementation was hard-wired to a 2x2 block at depth 1 with a fixed
     * 6-cell rim, i.e. every pool on every world was the same four blocks. The shape now comes
     * from the production {@link LavaPoolMorphology} system (>= 15 genuinely different families,
     * each with its own width / length / orientation / asymmetry / depth / edge irregularity),
     * and the pool is placed as a real basin:
     * <ul>
     *   <li>the floor is CARVED below the surrounding surface, so the liquid sits in a depression
     *       and can never float in the air or hang over a void;</li>
     *   <li>every liquid column is checked for SUPPORT (a solid block directly underneath);</li>
     *   <li>every liquid column is checked for BOUNDS (inside the chunk, above the world floor,
     *       below the ceiling);</li>
     *   <li>neighbouring blocks are only overwritten where they are part of the pool, and the RIM
     *       uses the real material already present in this world (plus the existing molten
     *       contact crust) - no block is hardcoded.</li>
     * </ul>
     */
    private static void placePool(PlanetChunkGenerator g, ChunkAccess chunk, int minBX, int minBZ, int sea,
                                  FluidFamily family, BlockState poolFluid, long seed) {
        // The deterministic shape: >= 15 real geometry families, not 15 variations of a 2x2.
        LavaPoolMorphology morph = LavaPoolMorphology.of(seed);
        // ACT V4: the centre comes from the shared helper, so the oasis eligibility probe and this
        // placement can never disagree about which column the basin occupies.
        int[] centre = poolCentre(seed, morph);
        int radius = centre[2];
        int cx = minBX + centre[0];
        int cz = minBZ + centre[1];
        if (cx - radius < minBX || cx + radius >= minBX + 16
                || cz - radius < minBZ || cz + radius >= minBZ + 16) {
            return;   // bounds check (defensive: the margin above already guarantees it)
        }

        int worldFloor = chunk.getMinBuildHeight() + 1;
        int worldCeil = chunk.getMaxBuildHeight() - 2;
        boolean placedAny = false;

        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                int depth = morph.depthAt(dx, dz);
                if (depth <= 0) continue;                     // outside the pool shape
                int bx = cx + dx;
                int bz = cz + dz;
                if (bx < minBX || bx >= minBX + 16 || bz < minBZ || bz >= minBZ + 16) continue;
                int h = g.surfaceHeight(bx, bz, chunk);
                if (h <= sea) continue;                      // below sea the sea itself owns it

                // The liquid surface is one block BELOW the surrounding terrain, so the pool is a
                // genuine depression with a real bank all around it - never a flat patch stamped
                // on top of the ground, and never a floating rectangle.
                int liquidTop = h - 1;
                int floor = liquidTop - depth;
                if (floor < worldFloor || liquidTop > worldCeil) continue;   // bounds check

                // SUPPORT: the floor block must exist and be solid, otherwise the liquid would
                // hang over a void. (A freshly filled column always has stone at the surface.)
                BlockPos floorPos = new BlockPos(bx, floor, bz);
                if (chunk.getBlockState(floorPos).isAir()) continue;

                // Carve the basin: the excavated blocks become the pool's liquid column.
                for (int y = floor + 1; y <= liquidTop; y++) {
                    BlockPos p = new BlockPos(bx, y, bz);
                    if (!chunk.getBlockState(p).isAir()) {
                        chunk.setBlockState(p, poolFluid, false);
                    }
                }
                placedAny = true;
            }
        }
        if (!placedAny) return;

        // RIM. One existing source, nothing hardcoded: MOLTEN against a water-like global fluid
        // produces the EXISTING deterministic cooled volcanic crust (the R19 FluidInteractions
        // contact reaction), applied to exactly the bank columns that touch this pool's liquid.
        // Every other family simply keeps the world's OWN surface material as its bank, so the
        // rim is by construction a real, compatible material of this world.
        PlanetGeologyProfile geology = g.geology();
        if (family == FluidFamily.MOLTEN && geology != null && geology.fluidEcology() != null) {
            FluidInteractions.ContactOutcome contact =
                    FluidInteractions.contact(FluidFamily.MOLTEN, geology.fluidEcology().global());
            if (contact.occurred()) {
                BlockState crust = PlanetBlocks.byId(contact.materialKey());
                if (crust != null && !crust.isAir()) {
                    applyPoolRim(g, chunk, minBX, minBZ, sea, cx, cz, radius, morph, crust, worldCeil);
                }
            }
        }
    }

    /**
     * ACT 6 section 4: the molten contact-crust rim. Only columns that are genuine bank columns of
     * THIS pool (a liquid column on at least one orthogonal side) are touched, so an unrelated
     * neighbouring biome is never overwritten by a pool's rim, and an air block is never filled
     * (so the crust can never float).
     */
    private static void applyPoolRim(PlanetChunkGenerator g, ChunkAccess chunk, int minBX, int minBZ,
                                     int sea, int cx, int cz, int radius,
                                     LavaPoolMorphology morph, BlockState crust, int worldCeil) {
        for (int dx = -radius - 1; dx <= radius + 1; dx++) {
            for (int dz = -radius - 1; dz <= radius + 1; dz++) {
                if (morph.depthAt(dx, dz) > 0) continue;                 // inside the pool, not a rim
                if (!touchesLiquid(morph, dx, dz)) continue;              // not adjacent to liquid
                int bx = cx + dx;
                int bz = cz + dz;
                if (bx < minBX || bx >= minBX + 16 || bz < minBZ || bz >= minBZ + 16) continue;
                int h = g.surfaceHeight(bx, bz, chunk);
                if (h <= sea || h > worldCeil) continue;                   // bounds check
                BlockPos pos = new BlockPos(bx, h, bz);
                if (chunk.getBlockState(pos).isAir()) continue;           // never fill air
                chunk.setBlockState(pos, crust, false);
            }
        }
    }

    /** True when at least one of the four orthogonal neighbours of (dx, dz) carries liquid. */
    private static boolean touchesLiquid(LavaPoolMorphology morph, int dx, int dz) {
        return morph.depthAt(dx + 1, dz) > 0 || morph.depthAt(dx - 1, dz) > 0
                || morph.depthAt(dx, dz + 1) > 0 || morph.depthAt(dx, dz - 1) > 0;
    }

    private static void placeVent(PlanetChunkGenerator g, ChunkAccess chunk, int minBX, int minBZ, int sea, long seed) {
        int lx = 4 + (int) (Seeds.fraction(seed, 6L) * 8);
        int lz = 4 + (int) (Seeds.fraction(seed, 7L) * 8);
        int bx = minBX + lx;
        int bz = minBZ + lz;
        int h = g.surfaceHeight(bx, bz, chunk);
        if (h <= sea) return;
        BlockPos pos = new BlockPos(bx, h, bz);
        if (!chunk.getBlockState(pos).isAir()) {
            chunk.setBlockState(pos, EnvironmentalBlocks.ventState(), false);
        }
    }
    // ================================================== ACT 6 section 8: HABITABLE WATER
    /**
     * ACT 6 section 8: the GUARANTEED WATER SOURCE of a canonically HABITABLE world.
     *
     * <p>The canonical validator decides that a world may host life, but nothing in generation
     * guaranteed that such a world actually CONTAINS reachable liquid water - a low-coverage world
     * could pass validation and still be a world where a player never finds water, while the UI
     * honestly (and misleadingly) reported HABITABLE. This stage closes that gap:
     * <pre>
     *   actual habitable (canonical SystemHabitability / MoonHabitability)
     *     AND the canonical water phase is stable LIQUID
     *       -> one deterministic spring per 32x32-chunk lattice cell
     * </pre>
     * <p>It adds a SMALL number of genuine surface water bodies, so an explorable habitable world
     * really is drinkable, without turning the planet into an ocean world. It introduces no new
     * habitability rule: the decision is read from the existing canonical LifeState, never derived
     * here.
     */
    static void applyHabitableWater(PlanetChunkGenerator g, ChunkAccess chunk, int minBX, int minBZ,
                                    int sea) {
        // Only worlds the CANONICAL chain actually calls habitable get a guaranteed source.
        com.modscreating.unlimitedspace.core.worldgen.PlanetWorldgenProfile p = g.profileProfile();
        if (p == null || p.life() == null || !p.life().actualHabitable()) return;
        // The water must be the canonical LIQUID phase: a frozen or dry world keeps no liquid
        // (its validator answer already says STERILE, this is only a belt-and-braces guard).
        WaterPhaseModel.Phase phase = g.waterPhase();
        if (phase == null || phase == WaterPhaseModel.Phase.SOLID || phase == WaterPhaseModel.Phase.VAPOR
                || phase == WaterPhaseModel.Phase.NONE) {
            return;
        }
        BlockState water = PlanetFluids.blockFor(FluidFamily.WATER_LIKE, phase);
        if (water == null || water.isAir()) return;

        int cx = chunk.getPos().x;
        int cz = chunk.getPos().z;
        if (!CelestialSeedCache.isSet()) return;
        long worldSeed = CelestialSeedCache.get();
        if (!HabitableWaterSource.isGuaranteedSpringChunk(worldSeed, cx, cz)) return;
        int[] place = HabitableWaterSource.springPlacement(worldSeed, cx, cz);
        int sx = minBX + place[0];
        int sz = minBZ + place[1];
        int radius = place[2];

        int h = g.surfaceHeight(sx, sz, chunk);
        if (h <= sea) return;                       // the sea already owns that column
        int worldFloor = chunk.getMinBuildHeight() + 1;
        int worldCeil = chunk.getMaxBuildHeight() - 2;
        int depth = 2 + (int) (Seeds.fraction(
                Seeds.derive(worldSeed, "unlimitedspace.habitability.spring.depth", cx, cz), 4L) * 2.99);

        // A genuine, roundish basin of liquid water carved into the surface. It is deterministic
        // and seed-stable, has a real bank all around it and never floats: the floor block must
        // exist before any liquid is written.
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                double d = Math.hypot(dx, dz) / (radius + 0.5);
                if (d > 1.0) continue;
                int bx = sx + dx;
                int bz = sz + dz;
                if (bx < minBX || bx >= minBX + 16 || bz < minBZ || bz >= minBZ + 16) continue;
                int bh = g.surfaceHeight(bx, bz, chunk);
                if (bh <= sea) continue;
                int colDepth = Math.max(1, (int) Math.round(depth * (1.0 - d * d)));
                int top = bh - 1;
                int floor = top - colDepth;
                if (floor < worldFloor || top > worldCeil) continue;
                if (chunk.getBlockState(new BlockPos(bx, floor, bz)).isAir()) continue;   // support
                for (int y = floor + 1; y <= top; y++) {
                    BlockPos bp = new BlockPos(bx, y, bz);
                    if (!chunk.getBlockState(bp).isAir()) chunk.setBlockState(bp, water, false);
                }
            }
        }
    }

    // ============================================================================================
    // ACT V4 - THE OASIS
    // ============================================================================================

    /**
     * ACT V4: the OASIS - the one body of liquid that may stand in a landscape which has none.
     *
     * <p>The rule (see {@code OasisModel}) is evaluated on the site's OWN physics, at the exact
     * column the basin will occupy:
     * <pre>
     *   local surface temperature &lt;= 100 C -&gt; a LIQUID-WATER oasis MAY exist, and only if the
     *                                         local water phase allows a liquid AND the site is
     *                                         genuinely dry (no lake, no river, no humid climate);
     *   local surface temperature &gt;  100 C -&gt; water is physically impossible, so the oasis may only
     *                                         be MOLTEN, and only with real lava eligibility, real
     *                                         geothermal support and a real basin to pond in.
     * </pre>
     *
     * <p>Placement is deliberately conservative: one candidate chunk per
     * {@code OasisModel.OASIS_CELL_CHUNKS} cell, and MOST candidates resolve to nothing because the
     * local physics does not admit a liquid. The basin itself is carved by the SAME production
     * morphology and the SAME support/bounds-checked code path as the R19 pools - an oasis is not a
     * second placement system, it is a rare site the existing one may legitimate.
     */
    static void applyOasis(PlanetChunkGenerator g, ChunkAccess chunk, int minBX, int minBZ, int sea) {
        if (!CelestialSeedCache.isSet()) return;
        long worldSeed = CelestialSeedCache.get();
        int cx = chunk.getPos().x;
        int cz = chunk.getPos().z;
        if (!OasisModel.isDesignatedChunk(worldSeed, cx, cz)) return;

        com.modscreating.unlimitedspace.core.worldgen.PlanetWorldgenProfile p = g.profileProfile();
        if (p == null || p.properties() == null) return;

        // The SAME seed derivation the pool will use, so the probe below reads the basin's own
        // column and the eligibility decision and the placement can never disagree.
        long oasisSeed = Seeds.derive(worldSeed, "unlimitedspace.oasis.pool", cx, cz);
        int[] centre = poolCentre(oasisSeed, LavaPoolMorphology.of(oasisSeed));
        int sx = minBX + centre[0];
        int sz = minBZ + centre[1];
        if (g.surfaceHeight(sx, sz, chunk) <= sea) return;      // the sea already owns that column

        WorldgenColumnSample col = g.v3Column(sx, sz);
        if (col == null) return;
        GeologicalProvinceContext ctx = g.columnContext(sx, sz, chunk);
        // The LOCAL phase authority (ACT 3's province-aware phase), not a private copy of it.
        WaterPhaseModel.Phase phase = ctx == null
                ? g.waterPhase() : g.phaseForColumn(ctx.province());
        double localK = WaterPhaseModel.localSurfaceKelvin(
                p.properties().temperature(), col.temperature01, col.elevation01);
        double geothermal = Math.max(col.geothermalShare, 0.5 * col.volcanicIntensity);
        OasisModel.Kind kind = OasisModel.kindFor(localK, phase, col.lavaEligibility, geothermal);
        if (kind == OasisModel.Kind.NONE) return;

        if (kind == OasisModel.Kind.WATER) {
            // A canonically HABITABLE world already receives the guaranteed spring; and a column
            // that already carries humidity, a lake or a river is not an oasis, it is a puddle.
            if (p.life() != null && p.life().actualHabitable()) return;
            if (!OasisModel.isOasisLandscape(col.humidity01, col.lakeMask, col.riverMask)) return;
        } else if (!OasisModel.lavaBasinSupported(col.basinEnvelope, col.volcanicRelief)) {
            return;   // molten rock with nowhere to pond is a flow - and the world already has those
        }

        FluidFamily family = kind == OasisModel.Kind.LAVA
                ? FluidFamily.MOLTEN : FluidFamily.WATER_LIKE;
        BlockState fluid = PlanetFluids.blockFor(family, phase);
        if (fluid == null || fluid.isAir()) return;
        placePool(g, chunk, minBX, minBZ, sea, family, fluid, oasisSeed);
    }
}
