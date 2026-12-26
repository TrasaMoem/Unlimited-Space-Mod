package com.modscreating.unlimitedspace.worldgen.planet;

import com.modscreating.unlimitedspace.core.habitability.HabitableWaterSource;
import com.modscreating.unlimitedspace.core.planets.PlanetProperties;
import com.modscreating.unlimitedspace.core.seed.CelestialSeedCache;
import com.modscreating.unlimitedspace.core.seed.Seeds;
import com.modscreating.unlimitedspace.core.worldgen.biome.PlanetBiome;
import com.modscreating.unlimitedspace.core.worldgen.biome.WorldgenColumnSample;
import com.modscreating.unlimitedspace.core.worldgen.features.CrystalZones;
import com.modscreating.unlimitedspace.core.worldgen.features.LavaPoolMorphology;
import com.modscreating.unlimitedspace.core.worldgen.features.MagmaStructures;
import com.modscreating.unlimitedspace.core.worldgen.features.OasisModel;
import com.modscreating.unlimitedspace.core.worldgen.features.VolcanicLandforms;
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
    private static final BlockState BIRCH_LOG = Blocks.BIRCH_LOG.defaultBlockState();
    private static final BlockState BIRCH_LEAVES = Blocks.BIRCH_LEAVES.defaultBlockState();
    private static final BlockState JUNGLE_LOG = Blocks.JUNGLE_LOG.defaultBlockState();
    private static final BlockState JUNGLE_LEAVES = Blocks.JUNGLE_LEAVES.defaultBlockState();
    private static final BlockState ACACIA_LOG = Blocks.ACACIA_LOG.defaultBlockState();
    private static final BlockState ACACIA_LEAVES = Blocks.ACACIA_LEAVES.defaultBlockState();
    private static final BlockState DARK_OAK_LOG = Blocks.DARK_OAK_LOG.defaultBlockState();
    private static final BlockState DARK_OAK_LEAVES = Blocks.DARK_OAK_LEAVES.defaultBlockState();
    private static final BlockState CHERRY_LOG = Blocks.CHERRY_LOG.defaultBlockState();
    private static final BlockState CHERRY_LEAVES = Blocks.CHERRY_LEAVES.defaultBlockState();
    private static final BlockState MANGROVE_LOG = Blocks.MANGROVE_LOG.defaultBlockState();
    private static final BlockState MANGROVE_LEAVES = Blocks.MANGROVE_LEAVES.defaultBlockState();
    private static final BlockState CRIMSON_STEM = Blocks.CRIMSON_STEM.defaultBlockState();
    private static final BlockState CRIMSON_WART = Blocks.NETHER_WART_BLOCK.defaultBlockState();
    private static final BlockState WARPED_STEM = Blocks.WARPED_STEM.defaultBlockState();
    private static final BlockState WARPED_WART = Blocks.WARPED_WART_BLOCK.defaultBlockState();
    private static final BlockState SHROOMLIGHT = Blocks.SHROOMLIGHT.defaultBlockState();
    private static final BlockState MOSS_BLOCK = Blocks.MOSS_BLOCK.defaultBlockState();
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

        // WG PASS D: a tree is rendered by EVERY chunk it overlaps, not only by the chunk that
        // owns its trunk. Each chunk scans the lattice cells within MAX_REACH of its border and
        // writes only the blocks that fall inside its own 16x16 columns, so a crown that crosses
        // x/z = chunk edge is completed by the neighbour instead of being sliced flat. The layout
        // is a pure function of the cell (ForestFeatureModel.resolveInCell / emit), so every chunk
        // agrees on the same tree; the surface height is a pure function of (x, z) too.
        ForestFeatureModel.Tree tree = new ForestFeatureModel.Tree();
        int cellMinX = Math.floorDiv(minBX - ForestFeatureModel.MAX_REACH, ForestFeatureModel.CELL);
        int cellMaxX = Math.floorDiv(minBX + 15 + ForestFeatureModel.MAX_REACH,
                ForestFeatureModel.CELL);
        int cellMinZ = Math.floorDiv(minBZ - ForestFeatureModel.MAX_REACH, ForestFeatureModel.CELL);
        int cellMaxZ = Math.floorDiv(minBZ + 15 + ForestFeatureModel.MAX_REACH,
                ForestFeatureModel.CELL);
        TreeWriter writer = new TreeWriter(chunk, minBX, minBZ, worldCeil);
        for (int cx = cellMinX; cx <= cellMaxX; cx++) {
            for (int cz = cellMinZ; cz <= cellMaxZ; cz++) {
                ForestFeatureModel.resolveInCell(seed, cx, cz, temperature, humidity, organic,
                        density, tree);
                if (!tree.present()) continue;
                int bx = tree.trunkX;
                int bz = tree.trunkZ;
                int h = g.surfaceHeight(bx, bz, chunk);
                if (h <= sea) continue;                       // never underwater
                // Local slope from the neighbour height difference: a 1-block step over 1 block
                // is 1.0, and the model refuses anything above 0.62.
                int hx = g.surfaceHeight(bx + 1, bz, chunk);
                int hz = g.surfaceHeight(bx, bz + 1, chunk);
                double slope = Math.min(1.0, 0.5 * (Math.abs(hx - h) + Math.abs(hz - h)));
                if (slope > 0.62) continue;
                if (h + tree.height + 4 > worldCeil) continue;
                writer.load(tree, bx, h, bz);
                ForestFeatureModel.emit(tree, writer);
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

    /**
     * WG PASS D: the bounds-safe writer of one tree into the CURRENT chunk. Every block of the
     * tree's layout that falls outside this chunk is silently dropped - the chunk that owns that
     * column renders it from the same pure layout, so nothing is ever cut. Wood only replaces air,
     * replaceable plants or leaves (never terrain rock); leaves / accents only replace air.
     */
    private static final class TreeWriter implements ForestFeatureModel.Sink {
        private final ChunkAccess chunk;
        private final int minBX;
        private final int minBZ;
        private final int worldCeil;
        private int baseX;
        private int baseY;
        private int baseZ;
        private BlockState log;
        private BlockState leaves;
        private BlockState accent;

        TreeWriter(ChunkAccess chunk, int minBX, int minBZ, int worldCeil) {
            this.chunk = chunk;
            this.minBX = minBX;
            this.minBZ = minBZ;
            this.worldCeil = worldCeil;
        }

        void load(ForestFeatureModel.Tree tree, int bx, int groundY, int bz) {
            this.baseX = bx;
            this.baseY = groundY;
            this.baseZ = bz;
            switch (tree.species) {
                case OAKBROAD -> { log = OAK_LOG; leaves = OAK_LEAVES; accent = MOSS_BLOCK; }
                case BIRCH -> { log = BIRCH_LOG; leaves = BIRCH_LEAVES; accent = BIRCH_LEAVES; }
                case SPRUCE -> { log = SPRUCE_LOG; leaves = SPRUCE_LEAVES; accent = SPRUCE_LEAVES; }
                case JUNGLE -> { log = JUNGLE_LOG; leaves = JUNGLE_LEAVES; accent = JUNGLE_LEAVES; }
                case ACACIA -> { log = ACACIA_LOG; leaves = ACACIA_LEAVES; accent = ACACIA_LEAVES; }
                case DARK_OAK -> {
                    log = DARK_OAK_LOG; leaves = DARK_OAK_LEAVES; accent = DARK_OAK_LEAVES;
                }
                case CHERRY -> { log = CHERRY_LOG; leaves = CHERRY_LEAVES; accent = CHERRY_LEAVES; }
                case MANGROVE -> {
                    log = MANGROVE_LOG; leaves = MANGROVE_LEAVES; accent = MANGROVE_LEAVES;
                }
                case CRIMSON -> { log = CRIMSON_STEM; leaves = CRIMSON_WART; accent = SHROOMLIGHT; }
                case WARPED -> { log = WARPED_STEM; leaves = WARPED_WART; accent = SHROOMLIGHT; }
                default -> { log = OAK_LOG; leaves = OAK_LEAVES; accent = OAK_LEAVES; }
            }
        }

        @Override
        public void put(int dx, int dy, int dz, ForestFeatureModel.Kind kind) {
            int x = baseX + dx;
            int y = baseY + dy;
            int z = baseZ + dz;
            if (x < minBX || x >= minBX + 16 || z < minBZ || z >= minBZ + 16) return;
            if (y < chunk.getMinBuildHeight() + 1 || y > worldCeil) return;
            BlockPos pos = new BlockPos(x, y, z);
            BlockState existing = chunk.getBlockState(pos);
            if (kind == ForestFeatureModel.Kind.LOG) {
                if (existing.isAir() || existing.canBeReplaced()
                        || existing.getBlock() instanceof net.minecraft.world.level.block.LeavesBlock) {
                    chunk.setBlockState(pos, log, false);
                }
                return;
            }
            if (!existing.isAir()) return;
            chunk.setBlockState(pos, kind == ForestFeatureModel.Kind.ACCENT ? accent : leaves,
                    false);
        }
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
        // WG PASS F (R2): the V3 sample of every column of this chunk was already produced by
        // fillFromNoise on this thread; its hydrology masks are read from the generator's
        // per-worker cache instead of re-running the whole column sampler a second time per
        // column. The masks are the exact same numbers (same sampleColumn call).
        double[] masks = new double[2];
        for (int lx = 0; lx < 16; lx++) {
            for (int lz = 0; lz < 16; lz++) {
                int bx = minBX + lx;
                int bz = minBZ + lz;
                double riverMask;
                double lakeMask;
                if (g.cachedHydrologyMasks(bx, bz, minBX, minBZ, masks)) {
                    riverMask = masks[0];
                    lakeMask = masks[1];
                } else {
                    WorldgenColumnSample col = g.v3Column(bx, bz);
                    if (col == null) continue;
                    riverMask = col.riverMask;
                    lakeMask = col.lakeMask;
                }
                // ACT-F F2: the gate, the depth and the block span are the pure production
                // arithmetic in HydrologyColumnGate; only the fluid resolution and the write stay
                // here. Same conditions, same order, same values.
                int h = g.surfaceHeight(bx, bz, chunk);
                HydrologyColumnGate.Column body = HydrologyColumnGate.columnFor(
                        riverMask, lakeMask, h, sea, worldFloor, worldCeil);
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
        //
        // PROG RUN 4 — EXCEPT THE MOLTEN BRANCH, AND THIS WAS THE LAST THING STANDING BETWEEN THE
        // LAVA AND THE WORLD. The gate reads the province at the CHUNK CENTRE, but the lava sites
        // come from a GLOBAL lattice placed on real volcanic relief: the province under a site is
        // frequently PLAINS, so the gate returned before `applyMoltenLakes` was ever called. Measured
        // in game on VOLCANIC_system_0000_planet_00 at the largest designated site (-9738,-1866,
        // r=37, geothermal 0.602): the column census read `minecraft:basalt 100.0%`,
        // `lavaColumns=0 lavaInColumn=0` - a perfectly dry basalt basin on a world whose fluid
        // family is MOLTEN. So a molten PLANET is allowed through the gate; a non-molten planet
        // still needs a genuinely volcanic province, exactly as before.
        PlanetFluidProfile fluids = geology.fluidEcology();
        FluidFamily planetFamily = fluids.familyAt(null);
        boolean moltenPlanet = planetFamily == FluidFamily.MOLTEN;
        if (ctx.volcanicIntensity() < 0.5 && !moltenPlanet) return;   // volcanic/geothermal country only
        GeologicalProvince province = ctx.province();

        long featureSeed = geology.featureSeed();
        int cx = chunk.getPos().x;
        int cz = chunk.getPos().z;

        // Priority 2/3: the province's local fluid bodies (VOLCANIC → molten lakes and their
        // outflow channels, GEOTHERMAL → brine pools). Only when the family resolves to a real
        // liquid.
        //
        // PROG RUN 4: the placement is no longer a per-chunk offset that had to fit a pool inside
        // one 16-block chunk (which silently discarded every pool with radius >= 8 - i.e. every
        // real lava lake). It is now a CELL LATTICE (LavaFieldSites): a site belongs to a cell of
        // several chunks, and each chunk draws its own intersection with it. See LavaFieldSites for
        // the arithmetic of the old failure and for why this keeps determinism and chunk-bounded
        // writes at the same time.
        // PHASE 3: geothermal pockets on a frozen world stay liquid (rare, geology-aware);
        // everywhere else the pool inherits the planet's water phase.
        FluidFamily family = fluids.familyAt(province);
        // A molten planet's surface fluid IS lava: the province override must not turn a lava lake
        // into a brine pool, and a PLAINS province must not leave the site with no fluid at all.
        if (moltenPlanet) family = FluidFamily.MOLTEN;
        WaterPhaseModel.Phase poolPhase = WaterPhaseModel.geothermalPocketPhase(
                g.waterPhase(), province, geology.physical().geothermalFlux());
        BlockState poolFluid = PlanetFluids.blockFor(family, poolPhase);
        if (!poolFluid.isAir()) {
            if (family == FluidFamily.MOLTEN) {
                // PROG RUN 4 — A MOLTEN BODY IS NOT BOUNDED BY THE SEA. `placeBasin` refuses any site
                // with a bank column at or below sea level ("the sea already owns this ground"), and
                // on a volcanic world that test is not merely wrong, it is fatal: the measured
                // terrain around the largest lattice lake spans y 48..113 while the dimension reports
                // a sea level of 63, so every bank loop hit a column below 63 and every basin was
                // discarded. Measured in game before this line: `lavaColumns=0 lavaInColumn=0` and
                // `minecraft:basalt 100.0%` at a site the lattice says is a lake. Lava has no sea
                // level, so the molten branch passes a sentinel that the two comparisons can never
                // satisfy.
                applyMoltenLakes(g, chunk, minBX, minBZ, NO_SEA, poolFluid, featureSeed);
            } else {
                applyProvincePools(g, chunk, minBX, minBZ, sea, family, poolFluid, featureSeed,
                        province);
            }
        }

        // Geothermal vent: rare, deterministic, land only.
        long ventSeed = Seeds.derive(featureSeed, "us.features.vent", cx, cz);
        double ventChance = province == GeologicalProvince.GEOTHERMAL ? 0.06 : 0.03;
        if (Seeds.fraction(ventSeed, 3L) < ventChance) {
            placeVent(g, chunk, minBX, minBZ, sea, ventSeed);
        }
    }


    // ============================================================================================
    // PROG RUN 4 — MOLTEN BODIES AS REAL GEOLOGY (lakes, caldera basins, outflow channels)
    // ============================================================================================

    /**
     * The "no sea" sentinel for a molten basin: lava is not bounded by an ocean level, and on a
     * world whose terrain dips below the dimension's reported sea level the sea test discarded every
     * lake. See the call site in {@code applyFluidFeatures}.
     */
    private static final int NO_SEA = -100_000;

    /**
     * PROG RUN 5 - the p90-p10 spread of the pre-terrain surface heights over a disc.
     *
     * <p>A spread and not a standard deviation, because it is the same quantity the rim test in
     * {@link #placeBasin} compares against {@code maxDepth + LAKE_MAX_RIM_RELIEF}: a body holds its
     * own water line exactly when its floor-to-rim difference stays inside that budget, and the
     * disc's own p90-p10 is a direct estimate of it. Sampling is on an 8-block lattice, which
     * resolves the 15-40-block landforms this is discriminating between.
     */
    private static double localReliefSpread(PlanetChunkGenerator g, ChunkAccess chunk,
                                            int cx, int cz, int radius) {
        int[] h = new int[(2 * radius / 8 + 1) * (2 * radius / 8 + 1)];
        int n = 0;
        for (int dz = -radius; dz <= radius; dz += 8) {
            for (int dx = -radius; dx <= radius; dx += 8) {
                if (dx * dx + dz * dz > radius * radius) continue;
                h[n++] = g.surfaceHeight(cx + dx, cz + dz, chunk);
            }
        }
        if (n < 4) return Double.MAX_VALUE;
        int[] c = java.util.Arrays.copyOf(h, n);
        java.util.Arrays.sort(c);
        return c[(int) Math.round(0.90 * (n - 1))] - c[(int) Math.round(0.10 * (n - 1))];
    }

    /** Depth grid resolution guard: a morphology is never evaluated outside its proven bound. */
    private static int morphologyRadius(LavaPoolMorphology morph) {
        return (int) Math.ceil(morph.maxRadius()) + 1;
    }

    /**
     * A pre-computed depth grid of one pool, so the shape is evaluated ONCE per (chunk, site)
     * instead of once per query. {@code depth[ix][iz]} is 0 outside the pool.
     */
    private static short[][] depthGrid(LavaPoolMorphology morph, int radius, double scale) {
        short[][] grid = new short[2 * radius + 1][2 * radius + 1];
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                int depth = scale == 1.0
                        ? morph.depthAt(dx, dz)
                        : morph.depthAt((int) Math.round(dx * scale), (int) Math.round(dz * scale));
                grid[dx + radius][dz + radius] = (short) Math.max(0, depth);
            }
        }
        return grid;
    }

    private static int depthAt(short[][] grid, int radius, int dx, int dz) {
        int ix = dx + radius;
        int iz = dz + radius;
        if (ix < 0 || ix >= grid.length || iz < 0 || iz >= grid.length) return 0;
        return grid[ix][iz];
    }

    /**
     * THE VOLCANIC LAKE FIELD: large molten bodies in the world's own basins, plus the channels
     * that drain them.
     *
     * <h2>What this replaces, and why</h2>
     * The previous path rolled a per-chunk chance and then called {@code placePool}, which required
     * the whole basin to fit inside that chunk. For {@code radius >= 8} the guard was arithmetically
     * unsatisfiable (see {@link com.modscreating.unlimitedspace.core.worldgen.features.LavaFieldSites}),
     * so every real lake was dropped in silence: measured {@code lavaMaskShare 0.0721} on
     * {@code VOLCANIC_system_0000_planet_00} and not one lava block in the frame.
     *
     * <h2>How it is placed now</h2>
     * <ol>
     *   <li>a SITE belongs to a cell of {@code LAKE_CELL_CHUNKS} chunks, not to a chunk;</li>
     *   <li>the cell's chance is multiplied by the edifice signal ({@code volcanicRelief}), so a
     *       lake sits on a cone or in a caldera, not on the ash plain;</li>
     *   <li>the lake is FLAT: its surface is {@code min(rim) - 1}, so it is a real body of liquid in
     *       a real depression rather than a sheet that follows the slope;</li>
     *   <li>a site whose rim relief exceeds the pool's own depth by more than
     *       {@link #LAKE_MAX_RIM_RELIEF} blocks is refused - that is a slope, and a lake on a slope
     *       would be a quarry, not a lake;</li>
     *   <li>each chunk writes only its own intersection with the basin and with the outflow
     *       channels, so the write contract of {@code fillFromNoise} is respected.</li>
     * </ol>
     */
    private static void applyMoltenLakes(PlanetChunkGenerator g, ChunkAccess chunk,
                                         int minBX, int minBZ, int sea, BlockState fluid,
                                         long featureSeed) {
        int[] span = com.modscreating.unlimitedspace.core.worldgen.features.LavaFieldSites
                .cellSpan(chunk.getPos().x, chunk.getPos().z,
                        com.modscreating.unlimitedspace.core.worldgen.features.LavaFieldSites
                                .LAKE_CELL_CHUNKS);
        for (int cellX = span[0]; cellX <= span[1]; cellX++) {
            for (int cellZ = span[2]; cellZ <= span[3]; cellZ++) {
                com.modscreating.unlimitedspace.core.worldgen.features.LavaFieldSites.Site site =
                        com.modscreating.unlimitedspace.core.worldgen.features.LavaFieldSites
                                .lakeSite(featureSeed, cellX, cellZ);
                if (!site.present()) continue;
                if (!com.modscreating.unlimitedspace.core.worldgen.features.LavaFieldSites
                        .reachesChunk(site.centerX(), site.centerZ(),
                                com.modscreating.unlimitedspace.core.worldgen.features
                                        .LavaFieldSites.MAX_POOL_RADIUS
                                        + com.modscreating.unlimitedspace.core.worldgen.features
                                                .LavaFieldSites.MAX_FLOW_LENGTH,
                                minBX, minBZ)) {
                    continue;
                }
                // The edifice signal is the SAME channel the cone was built from, so a lake is
                // geologically attached to the landform that can hold it.
                WorldgenColumnSample centre = g.v3Column(site.centerX(), site.centerZ());
                double relief = centre == null ? 0.0 : Math.abs(centre.volcanicRelief);
                double t = Math.max(0.0, Math.min(1.0, (relief - 6.0) / 42.0));
                double onEdifice = t * t * (3.0 - 2.0 * t);
                double chance = 0.10 + 0.62 * onEdifice;

                // PROG RUN 5 - A CALDERA IS FLAT, AND THE SITE MUST SAY SO BEFORE THE BASIN DOES.
                //
                // The defect this removes: `placeBasin` accepted ANY site whose rim could hold a
                // water line and then SHRANK the pool until it fitted, so a lattice site declaring
                // radius 34 on a cone flank produced a ~5-block puddle - measured in game on
                // VOLCANIC_system_0000_planet_00 at (-7636,-1479): 16 lava columns of 2401 sampled,
                // pool radius ~5 against the declared 34. The shrink is a rescue for the odd site,
                // not a site-selection strategy, and the brief's requirement is to PREFER the
                // places where a large body is possible.
                //
                // So the site is now scored by the FLATNESS OF ITS OWN DISK: the spread of the
                // pre-terrain surface heights across the full declared radius. A caldera floor is
                // flat (spread a few blocks); a cone flank is not (spread tens). Sites whose spread
                // is too large for the declared radius are refused outright, which is the correct
                // answer for them - a lake on a 30-degree slope is not a lake - and the sites that
                // survive are the ones where the full radius actually fits. The shrink loop is left
                // in place as the safety net it was always meant to be.
                double spread = localReliefSpread(g, chunk, site.centerX(), site.centerZ(),
                        (int) Math.ceil(com.modscreating.unlimitedspace.core.worldgen.features
                                .LavaFieldSites.MAX_POOL_RADIUS));
                if (spread > com.modscreating.unlimitedspace.core.worldgen.features.LavaFieldSites
                        .CALDERA_MAX_SPREAD) continue;

                if (site.chance() > chance) continue;

                placeBasin(g, chunk, minBX, minBZ, sea, fluid, site.seed(),
                        site.centerX(), site.centerZ(), 0, true);
            }
        }
    }

    /** Ordinary province pools (brine / geothermal): the same basin, a smaller lattice, no flows. */
    private static void applyProvincePools(PlanetChunkGenerator g, ChunkAccess chunk,
                                           int minBX, int minBZ, int sea, FluidFamily family,
                                           BlockState fluid, long featureSeed,
                                           GeologicalProvince province) {
        int[] span = com.modscreating.unlimitedspace.core.worldgen.features.LavaFieldSites
                .cellSpan(chunk.getPos().x, chunk.getPos().z,
                        com.modscreating.unlimitedspace.core.worldgen.features.LavaFieldSites
                                .POOL_CELL_CHUNKS);
        double baseChance = province == GeologicalProvince.VOLCANIC ? 0.16 : 0.12;
        for (int cellX = span[0]; cellX <= span[1]; cellX++) {
            for (int cellZ = span[2]; cellZ <= span[3]; cellZ++) {
                com.modscreating.unlimitedspace.core.worldgen.features.LavaFieldSites.Site site =
                        com.modscreating.unlimitedspace.core.worldgen.features.LavaFieldSites
                                .poolSite(featureSeed, cellX, cellZ);
                if (!site.present() || site.chance() > baseChance) continue;
                if (!com.modscreating.unlimitedspace.core.worldgen.features.LavaFieldSites
                        .reachesChunk(site.centerX(), site.centerZ(),
                                com.modscreating.unlimitedspace.core.worldgen.features
                                        .LavaFieldSites.MAX_POOL_RADIUS, minBX, minBZ)) {
                    continue;
                }
                placeBasin(g, chunk, minBX, minBZ, sea, fluid, site.seed(),
                        site.centerX(), site.centerZ(), 0, false);
            }
        }
    }

    /**
     * Rim relief a lake may tolerate, in blocks: above this the site is a slope, not a basin.
     * The number is the pool's own maximum depth plus a small freeboard, so the carve that levels
     * the basin can never cut more than a handful of blocks into a wall.
     */
    private static final int LAKE_MAX_RIM_RELIEF = 8;

    /**
     * Place ONE basin at a WORLD-space centre, writing only the columns of the current chunk.
     *
     * @param maxRadius 0 = the morphology's own size; otherwise the basin is shrunk to fit
     *                  (used by the small oasis pond, which must stay inside one chunk)
     * @param allowFlows whether this body may drain through outflow channels
     * @return true when at least one liquid block was written into this chunk
     */
    private static boolean placeBasin(PlanetChunkGenerator g, ChunkAccess chunk,
                                      int minBX, int minBZ, int sea, BlockState fluid, long seed,
                                      int cx, int cz, int maxRadius, boolean allowFlows) {
        LavaPoolMorphology morph = LavaPoolMorphology.of(seed);
        int fullRadius = morphologyRadius(morph);
        double scale = 1.0;
        int radius = fullRadius;
        if (maxRadius > 0 && fullRadius > maxRadius) {
            scale = fullRadius / (double) maxRadius;
            radius = maxRadius;
        }
        short[][] grid = depthGrid(morph, radius, scale);
        // The depth grid stays indexed by the ORIGINAL radius; `radius` itself may shrink below, so
        // every lookup keeps reading the grid through its own centre.
        final int gridRadius = radius;

        int worldFloor = chunk.getMinBuildHeight() + 1;
        int worldCeil = chunk.getMaxBuildHeight() - 2;

        // ---- 1. THE RIM: the lowest ground on the basin outline and its immediate bank. ----
        //
        // PROG RUN 4 — A LAKE IS AS BIG AS THE FLAT GROUND ALLOWS. The rim test was absolute: one
        // site either had a basin that fit the WHOLE pool radius or was refused outright. On the
        // landforms a lava lake actually belongs to - cones and calderas - a 70-block-wide disc
        // spans tens of blocks of relief, so `poolMax - liquidTop` always exceeded
        // `maxDepth + LAKE_MAX_RIM_RELIEF` and EVERY lake was refused. Measured in game after the
        // sea test was already fixed: `lavaColumns=0 lavaInColumn=0` at a lattice site the probe
        // reports as a lake, with the terrain spanning y 48..113 across the disc.
        // So the pool now SHRINKS to the largest window whose rim still holds it, exactly the way a
        // real pond occupies the flat part of a slope. Only a site with no flat ground at all is
        // refused, and that is the correct answer there.
        int rimMin = Integer.MAX_VALUE;
        int poolMax = Integer.MIN_VALUE;
        int win = radius;
        while (win >= 3) {
            rimMin = Integer.MAX_VALUE;
            poolMax = Integer.MIN_VALUE;
            boolean seaOwns = false;
            for (int dx = -win - 2; dx <= win + 2; dx++) {
                for (int dz = -win - 2; dz <= win + 2; dz++) {
                    boolean inside = depthAt(grid, gridRadius, dx, dz) > 0
                            && Math.abs(dx) <= win && Math.abs(dz) <= win;
                    // The bank ring is what decides the water line, the pool interior what decides
                    // whether the site is a basin or a slope.
                    int h = g.surfaceHeight(cx + dx, cz + dz, chunk);
                    if (h <= sea) { seaOwns = true; break; }
                    if (inside) {
                        if (h > poolMax) poolMax = h;
                    } else {
                        if (h < rimMin) rimMin = h;
                    }
                }
                if (seaOwns) break;
            }
            if (seaOwns) return false;                      // the sea already owns this ground
            if (rimMin == Integer.MAX_VALUE || poolMax == Integer.MIN_VALUE) return false;
            int top = rimMin - 1;
            if (top > worldCeil) return false;
            if (poolMax - top <= morph.maxDepth() + LAKE_MAX_RIM_RELIEF) break;
            win = win * 3 / 4;
        }
        if (win < 3) return false;                          // no flat ground anywhere on the site
        radius = win;
        int liquidTop = rimMin - 1;
        if (liquidTop <= sea) return false;
        if (poolMax < liquidTop) return false;               // nothing to hold: no basin at all

        // ---- 2. THE BASIN: carve to a FLAT liquid surface, fill with the planet's own fluid. ----
        boolean placed = false;
        boolean molten = fluid.is(Blocks.LAVA);
        BlockState magma = Blocks.MAGMA_BLOCK.defaultBlockState();
        for (int dx = -radius; dx <= radius; dx++) {
            int bx = cx + dx;
            if (bx < minBX || bx >= minBX + 16) continue;
            for (int dz = -radius; dz <= radius; dz++) {
                int bz = cz + dz;
                if (bz < minBZ || bz >= minBZ + 16) continue;
                int depth = depthAt(grid, gridRadius, dx, dz);
                if (depth <= 0) continue;
                int h = g.surfaceHeight(bx, bz, chunk);
                if (h <= sea) continue;
                int bottom = Math.min(liquidTop - depth, h);
                // R2.2 NO FLOATING LAVA: the liquid column must be fed from a solid basin floor.
                // Walk down to the highest solid block at or below the intended floor (the pool
                // may sit next to a carved pit or an earlier feature's air pocket). A column with
                // no solid floor in reach is skipped instead of leaving a plate in mid-air.
                while (bottom > worldFloor
                        && chunk.getBlockState(new BlockPos(bx, bottom, bz)).isAir()) {
                    bottom--;
                }
                if (bottom <= worldFloor) continue;
                if (chunk.getBlockState(new BlockPos(bx, bottom, bz)).isAir()) continue;
                // Everything above the liquid line inside the basin outline is cut away, so the
                // lake surface is a real plane and not a staircase of terrain.
                int top = Math.max(h, liquidTop);
                // WG PASS E: cooled crust ON the lava lake - a shoreline crust ring on the
                // shallowest (depth 1) columns and seeded crust rafts (5..20 blocks) floating
                // on the deeper lava. Magma is a coherent structure, never a scattered dot.
                boolean crustTop = molten && (depth == 1
                        || (depth >= 2 && MagmaStructures.lakeRaft(seed, radius, dx, dz)));
                for (int y = bottom + 1; y <= top; y++) {
                    BlockPos p = new BlockPos(bx, y, bz);
                    if (y <= liquidTop) {
                        chunk.setBlockState(p, crustTop && y == liquidTop ? magma : fluid, false);
                        if (molten && !crustTop && y == liquidTop) {
                            chunk.markPosForPostprocessing(p);
                        }
                        placed = true;
                    } else {
                        chunk.setBlockState(p, Blocks.AIR.defaultBlockState(), false);
                    }
                }
            }
        }
        // ---- 3. THE CONTACT CRUST: the existing molten/water-like reaction, on the bank only. ----
        PlanetGeologyProfile geology = g.geology();
        if (placed && geology != null && geology.fluidEcology() != null) {
            FluidInteractions.ContactOutcome contact =
                    FluidInteractions.contact(FluidFamily.MOLTEN, geology.fluidEcology().global());
            if (contact.occurred()) {
                BlockState crust = PlanetBlocks.byId(contact.materialKey());
                if (crust != null && !crust.isAir()) {
                    applyPoolRim(g, chunk, minBX, minBZ, sea, cx, cz, radius, grid, crust,
                            worldCeil);
                }
            }
        }

        // ---- 4. THE OUTFLOW: molten channels leaving the lake downhill. ----
        // R2.2: runs for EVERY chunk the flow can reach, not only chunks that contain pool
        // blocks - the old `if (!placed) return false;` above cut the channel into the chunks
        // that happened to intersect the lake and left its downstream half missing.
        boolean flowed = false;
        if (allowFlows) {
            flowed = applyOutflow(g, chunk, minBX, minBZ, sea, fluid, seed, cx, cz, radius,
                    liquidTop, grid, gridRadius, worldCeil);
        }
        return placed || flowed;
    }

    /**
     * ACT 6 section 4: the molten contact-crust rim. Only columns that are genuine bank columns of
     * THIS pool (a liquid column on at least one orthogonal side) are touched, so an unrelated
     * neighbouring biome is never overwritten by a pool's rim, and an air block is never filled
     * (so the crust can never float).
     */
    private static void applyPoolRim(PlanetChunkGenerator g, ChunkAccess chunk, int minBX, int minBZ,
                                     int sea, int cx, int cz, int radius, short[][] grid,
                                     BlockState crust, int worldCeil) {
        for (int dx = -radius - 1; dx <= radius + 1; dx++) {
            int bx = cx + dx;
            if (bx < minBX || bx >= minBX + 16) continue;
            for (int dz = -radius - 1; dz <= radius + 1; dz++) {
                int bz = cz + dz;
                if (bz < minBZ || bz >= minBZ + 16) continue;
                if (depthAt(grid, radius, dx, dz) > 0) continue;          // inside, not a rim
                if (!touchesLiquid(grid, radius, dx, dz)) continue;       // not adjacent to liquid
                int h = g.surfaceHeight(bx, bz, chunk);
                if (h <= sea || h > worldCeil) continue;
                BlockPos pos = new BlockPos(bx, h, bz);
                if (chunk.getBlockState(pos).isAir()) continue;           // never fill air
                chunk.setBlockState(pos, crust, false);
            }
        }
    }

    /** True when at least one of the four orthogonal neighbours of (dx, dz) carries liquid. */
    private static boolean touchesLiquid(short[][] grid, int radius, int dx, int dz) {
        return depthAt(grid, radius, dx + 1, dz) > 0 || depthAt(grid, radius, dx - 1, dz) > 0
                || depthAt(grid, radius, dx, dz + 1) > 0 || depthAt(grid, radius, dx, dz - 1) > 0;
    }

    /**
     * THE OUTFLOW CHANNEL: a live lava river that leaves a lake through a breach and runs
     * downhill.
     *
     * <h2>WG PASS E</h2>
     * The thalweg is a deterministic downhill walk from the lowest point of the bank ring
     * ({@code LavaChannelModel.traceDownhill}), memoised per site/channel so every chunk the
     * channel crosses draws the same path and writes only its own columns. The first channel is
     * the BREACH: a notch is carved through the bank from the channel head inward to the lake
     * down to {@code liquidTop - 1}, so the lake's own source pool spills into the channel. Each
     * channel is a carved trench (2 deep, 3 in the bulge/terminal pool) carrying a lava SOURCE
     * every 3..6 blocks on its bed; every other trench cell is AIR and fills by fluid ticks.
     */
    private static boolean applyOutflow(PlanetChunkGenerator g, ChunkAccess chunk,
                                        int minBX, int minBZ, int sea, BlockState fluid, long seed,
                                        int cx, int cz, int radius, int liquidTop,
                                        short[][] grid, int gridRadius, int worldCeil) {
        // WG PASS E - REAL FLOWING LAVA. Outflows are randomised (20% closed pit, 50% one
        // channel, 30% two or three) but every channel is now a CARVED trench following the
        // terrain downhill with lava SOURCES spaced along its bed (one every 3..6 blocks). The
        // old code placed a solid ribbon of sources flush with the terrain, which is why the
        // stream read as frozen lava blocks.
        double countRoll = Seeds.fraction(seed, 20L);
        int channels = countRoll < 0.20 ? 0 : (countRoll < 0.70 ? 1
                : (Seeds.fraction(seed, 24L) < 0.50 ? 3 : 2));
        if (channels <= 0) return false;

        // The breach: the lowest point of the bank ring (steepest descent) - the side the lake
        // spills over. Seeded fallback for a perfectly flat rim.
        double baseAngle = Double.NaN;
        int bestH = Integer.MAX_VALUE;
        for (int k = 0; k < 16; k++) {
            double ang = k * Math.PI / 8.0;
            int sx = cx + (int) Math.round(Math.cos(ang) * (radius + 1));
            int sz = cz + (int) Math.round(Math.sin(ang) * (radius + 1));
            int h = g.surfaceHeight(sx, sz, chunk);
            if (h < bestH) {
                bestH = h;
                baseAngle = ang;
            }
        }
        if (Double.isNaN(baseAngle)) {
            baseAngle = Seeds.fraction(seed, 21L) * Math.PI * 2.0;
        }

        final int fcx = cx;
        final int fcz = cz;
        final double forbid2 = (radius + 0.5) * (radius + 0.5);
        com.modscreating.unlimitedspace.core.worldgen.features.LavaChannelModel.ColumnPredicate allowed = (px, pz) -> {
            double ddx = px - fcx;
            double ddz = pz - fcz;
            return ddx * ddx + ddz * ddz > forbid2;
        };
        com.modscreating.unlimitedspace.core.worldgen.features.LavaChannelModel.ColumnPredicate isLake = (px, pz) -> {
            int lx = px - fcx;
            int lz = pz - fcz;
            return Math.abs(lx) <= radius && Math.abs(lz) <= radius
                    && depthAt(grid, gridRadius, lx, lz) > 0;
        };
        java.util.function.IntBinaryOperator height = (px, pz) -> g.surfaceHeight(px, pz, chunk);
        BlockState bed = stateOr("van.blackstone", Blocks.BLACKSTONE);

        boolean any = false;
        for (int c = 0; c < channels; c++) {
            long cs = Seeds.derive(seed, "us.volcanic.outflow", c);
            double angle = baseAngle;
            if (c > 0) {
                double off = Seeds.rangeDouble(cs, 0L, 0.7, 2.4);
                angle += (c % 2 == 1 ? off : -off);
            }
            double dirX = Math.cos(angle);
            double dirZ = Math.sin(angle);
            int length = 22 + (int) (Seeds.fraction(cs, 1L)
                    * (com.modscreating.unlimitedspace.core.worldgen.features.LavaFieldSites
                            .MAX_FLOW_LENGTH - 22));
            int sx = cx + (int) Math.round(dirX * (radius + 1));
            int sz = cz + (int) Math.round(dirZ * (radius + 1));
            int ix = (int) Math.round(dirX);
            int iz = (int) Math.round(dirZ);
            if (ix == 0 && iz == 0) {
                ix = 0;
                iz = 1;
            }
            long key = Seeds.derive(seed, "us.lava.channel", c);
            com.modscreating.unlimitedspace.core.worldgen.features.LavaChannelModel.Path path =
                    com.modscreating.unlimitedspace.core.worldgen.features.LavaChannelModel
                            .traceCached(key, sx, sz, ix, iz, length, height, allowed);
            if (path.length < 2) continue;
            int[] sources = com.modscreating.unlimitedspace.core.worldgen.features
                    .LavaChannelModel.sourceSteps(path, cs);
            if (emitChannel(g, chunk, minBX, minBZ, sea, fluid, bed, path, sources, cs,
                    liquidTop, cx, cz, radius, c == 0, isLake, worldCeil)) {
                any = true;
            }
        }
        return any;
    }

    /**
     * WG PASS E - write ONE carved, live lava channel into the current chunk.
     *
     * <p>The channel is a trench two blocks deep (three in the bulge and the terminal pool)
     * whose bed follows the terrain downhill. A lava SOURCE is written on the bed only at the
     * source steps (one every 3..6 blocks, {@code LavaChannelModel.sourceSteps}); every other
     * trench cell is left as AIR so the vanilla fluid ticks fill it with FLOWING lava. The bed
     * and a one-block cooled shoulder make the channel read as a channel.
     *
     * @param breachAtHead true for the channel fed by a lake/crater: a connector is carved from
     *                     the channel head inward through the bank down to {@code liquidTop - 1}
     *                     until it meets the lake, so the lake's source pool spills into it
     * @param isLake       predicate telling whether a column already belongs to the lake
     * @return true when at least one lava source was written into this chunk
     */
    private static boolean emitChannel(PlanetChunkGenerator g, ChunkAccess chunk,
                                       int minBX, int minBZ, int sea, BlockState fluid,
                                       BlockState bed,
                                       com.modscreating.unlimitedspace.core.worldgen.features
                                               .LavaChannelModel.Path path,
                                       int[] sourceSteps, long cs, int liquidTop,
                                       double cx, double cz, double radius, boolean breachAtHead,
                                       com.modscreating.unlimitedspace.core.worldgen.features.LavaChannelModel.ColumnPredicate isLake, int worldCeil) {
        int n = path.length;
        boolean[] isSource = new boolean[n];
        for (int s : sourceSteps) {
            if (s >= 0 && s < n) isSource[s] = true;
        }
        double bulgeAt = 0.20 + 0.55 * Seeds.fraction(cs, 3L);
        double bulgeW = 0.5 + 0.8 * Seeds.fraction(cs, 4L);
        int poolStart = Math.max(0, n - 3);
        boolean any = false;

        if (breachAtHead) {
            // Connector from the channel head inward to the lake shore: a plus-shaped notch
            // (3 wide) carved down to liquidTop - 1 so the lake's own sources feed the channel.
            double hx = path.xs[0] + 0.5;
            double hz = path.zs[0] + 0.5;
            double inx = cx - hx;
            double inz = cz - hz;
            double il = Math.hypot(inx, inz);
            if (il > 0.5) {
                inx /= il;
                inz /= il;
                int maxIn = (int) Math.ceil(radius) + 3;
                for (int d = 1; d <= maxIn; d++) {
                    int bx = (int) Math.floor(hx + inx * d);
                    int bz = (int) Math.floor(hz + inz * d);
                    if (isLake.test(bx, bz)) break;
                    for (int ox = -1; ox <= 1; ox++) {
                        for (int oz = -1; oz <= 1; oz++) {
                            if (ox * ox + oz * oz > 1) continue;
                            int tx = bx + ox;
                            int tz = bz + oz;
                            if (tx < minBX || tx >= minBX + 16 || tz < minBZ
                                    || tz >= minBZ + 16) {
                                continue;
                            }
                            carveTrench(g, chunk, tx, tz, sea, fluid, bed, 2, false,
                                    liquidTop - 1, worldCeil);
                        }
                    }
                }
            }
        }

        for (int i = 0; i < n; i++) {
            double t = n <= 1 ? 0.0 : i / (double) (n - 1);
            double bulge = Math.exp(-Math.pow((t - bulgeAt) / 0.10, 2.0));
            double hw = (t < 0.35 ? 1.5 : (t < 0.75 ? 1.05 : 0.55)) + bulgeW * bulge;
            int depth = 2 + (bulge > 0.55 ? 1 : 0);
            if (i >= poolStart) {
                hw = Math.max(hw, 2.0);
                depth = 3;
            }
            int px = path.xs[i];
            int pz = path.zs[i];
            int half = (int) Math.ceil(hw + 0.9);
            for (int ox = -half; ox <= half; ox++) {
                for (int oz = -half; oz <= half; oz++) {
                    double dist = Math.sqrt(ox * ox + oz * oz);
                    if (dist > hw + 0.9) continue;
                    int bx = px + ox;
                    int bz = pz + oz;
                    if (bx < minBX || bx >= minBX + 16 || bz < minBZ || bz >= minBZ + 16) {
                        continue;
                    }
                    if (isLake.test(bx, bz)) continue;
                    if (dist > hw + 0.25) {
                        placeCrustOnSolidTop(g, chunk, bx, bz, sea, bed);
                        continue;
                    }
                    // A breached channel keeps its bed at or below liquidTop - 1 for its whole
                    // length: min(h - 2, liquidTop - 1) is non-increasing down a downhill path,
                    // so the spillway cut through the crater wall/flank stays connected to the
                    // lake surface and never steps uphill over the rim crest.
                    int maxBed = breachAtHead ? liquidTop - 1 : Integer.MAX_VALUE;
                    boolean src = ox == 0 && oz == 0 && isSource[i];
                    if (carveTrench(g, chunk, bx, bz, sea, fluid, bed, depth, src, maxBed,
                            worldCeil) && src) {
                        any = true;
                    }
                }
            }
        }
        return any;
    }

    /**
     * WG PASS E - the ONLY surface lava placement: carve a shallow trench into the top of the
     * column and optionally place ONE lava SOURCE on its bed.
     *
     * <p>The bed is walked down to a real solid block before anything is written, so the source
     * always sits on solid support (the no-floating-lava invariant). Everything above the bed
     * up to the old surface is cleared to AIR so the trench is an open channel the fluid ticks
     * fill; no pre-shaped body of flowing blocks is ever written.
     *
     * @param depth   trench depth below the top solid block (>= 1)
     * @param source  place a lava source at bed + 1
     * @param maxBedY force the bed to be at or below this y (breach notch through a bank), or
     *                {@link Integer#MAX_VALUE} for none
     * @return true when the trench was carved
     */
    private static boolean carveTrench(PlanetChunkGenerator g, ChunkAccess chunk,
                                       int bx, int bz, int sea, BlockState fluid, BlockState bed,
                                       int depth, boolean source, int maxBedY, int worldCeil) {
        int floor = chunk.getMinBuildHeight() + 1;
        int h = g.surfaceHeight(bx, bz, chunk);
        if (h <= sea) return false;
        int top = Math.min(h, worldCeil);
        while (top > floor) {
            BlockState s = chunk.getBlockState(new BlockPos(bx, top, bz));
            if (s.isAir() || !s.getFluidState().isEmpty()) {
                top--;
                continue;
            }
            break;
        }
        if (top <= floor + 1) return false;
        int bedY = top - Math.max(1, depth);
        if (maxBedY != Integer.MAX_VALUE && bedY > maxBedY) bedY = maxBedY;
        if (bedY < floor) return false;
        while (bedY > floor) {
            BlockState s = chunk.getBlockState(new BlockPos(bx, bedY, bz));
            if (s.isAir() || !s.getFluidState().isEmpty()) {
                bedY--;
                continue;
            }
            break;
        }
        BlockState bedState = chunk.getBlockState(new BlockPos(bx, bedY, bz));
        if (bedY <= floor || bedState.isAir() || !bedState.getFluidState().isEmpty()) return false;
        if (bedY + 1 > worldCeil) return false;
        for (int y = bedY + 1; y <= top; y++) {
            chunk.setBlockState(new BlockPos(bx, y, bz), Blocks.AIR.defaultBlockState(), false);
        }
        if (bed != null && !bed.isAir()) {
            chunk.setBlockState(new BlockPos(bx, bedY, bz), bed, false);
        }
        if (source) {
            BlockPos srcPos = new BlockPos(bx, bedY + 1, bz);
            chunk.setBlockState(srcPos, fluid, false);
            // WG PASS E: THE REASON LAVA NEVER FLOWED. A generator writes into a ProtoChunk;
            // vanilla only starts a fluid's ticks at chunk load for positions marked for
            // post-processing (WorldGenRegion.setBlock does this, a raw chunk.setBlockState does
            // NOT). Without the mark a source block is never ticked and sits frozen forever.
            chunk.markPosForPostprocessing(srcPos);
        }
        return true;
    }

    /** Replace the top solid block of the column with {@code state} (no-op over air). */
    private static boolean placeCrustOnSolidTop(PlanetChunkGenerator g, ChunkAccess chunk,
                                                int bx, int bz, int sea, BlockState state) {
        if (state == null || state.isAir()) return false;
        int floor = chunk.getMinBuildHeight() + 1;
        int h = g.surfaceHeight(bx, bz, chunk);
        if (h <= sea) return false;
        int y = Math.min(h, chunk.getMaxBuildHeight() - 3);
        while (y > floor) {
            BlockState s = chunk.getBlockState(new BlockPos(bx, y, bz));
            if (s.isAir() || !s.getFluidState().isEmpty()) {
                y--;
                continue;
            }
            break;
        }
        if (y <= floor) return false;
        chunk.setBlockState(new BlockPos(bx, y, bz), state, false);
        return true;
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
    // R2 — VOLCANIC SURFACE LANDFORMS: lava fissures and sulfur fumaroles
    // ============================================================================================
    //
    // The stratovolcano edifice (ElevationField) and the magma sea (sea-level lava fill) are
    // terrain/fluid layers. The two SURFACE forms the Volcanic references show and the world had
    // no producer for are added here, both as lattice sites (VolcanicLandforms is the authority,
    // so every chunk computes the identical site and writes only its own columns):
    //   1. FISSURES — long glowing lava cracks 40..140 blocks long: the core columns carry lava,
    //      a one-block shoulder carries cooled blackstone so the crack has walls.
    //   2. FUMAROLES — rare sulfur vents: a 2..4 block crust of sulfurstone with a magma throat.
    static void applyVolcanicLandforms(PlanetChunkGenerator g, ChunkAccess chunk,
                                       int minBX, int minBZ, int sea) {
        if (g.surfaceMode()
                != com.modscreating.unlimitedspace.core.worldgen.profile.PlanetSurfaceMode.VOLCANIC) {
            return;
        }
        PlanetGeologyProfile geology = g.geology();
        if (geology == null) return;
        long featureSeed = geology.featureSeed();
        WaterPhaseModel.Phase phase = g.waterPhase();
        BlockState lava = PlanetFluids.blockFor(FluidFamily.MOLTEN,
                phase == null ? WaterPhaseModel.Phase.LIQUID : phase);
        if (lava == null || lava.isAir()) lava = Blocks.LAVA.defaultBlockState();
        BlockState crust = stateOr("van.blackstone", Blocks.BLACKSTONE);
        BlockState obsidian = stateOr("van.obsidian", Blocks.OBSIDIAN);
        BlockState sulfur = stateOr("us.sulfurstone", Blocks.TUFF);
        BlockState cinder = stateOr("us.cinderstone", Blocks.TUFF);
        BlockState tuff = stateOr("van.tuff", Blocks.TUFF);
        BlockState basalt = stateOr("van.basalt", Blocks.BASALT);
        BlockState magma = Blocks.MAGMA_BLOCK.defaultBlockState();
        BlockState hotFluid = PlanetFluids.blockFor(FluidFamily.WATER_LIKE,
                phase == null ? WaterPhaseModel.Phase.LIQUID : phase);
        int worldFloor = chunk.getMinBuildHeight() + 2;
        int worldCeil = chunk.getMaxBuildHeight() - 4;
        com.modscreating.unlimitedspace.core.worldgen.PlanetWorldgenProfile prof = g.profileProfile();
        long planetSeed = prof == null ? geology.provinceSeed() : prof.planetSeed();
        int minH = Integer.MAX_VALUE;
        int maxH = Integer.MIN_VALUE;
        for (int lx = 0; lx < 16; lx++) {
            for (int lz = 0; lz < 16; lz++) {
                int sh = g.surfaceHeight(minBX + lx, minBZ + lz, chunk);
                if (sh < minH) minH = sh;
                if (sh > maxH) maxH = sh;
            }
        }

        // WG PASS E: crater spill + flank lava channels of every edifice that reaches this chunk
        // (carved trenches, lava sources every 3..6 blocks - real flowing lava, not source ribbons).
        emitEdificeChannels(g, chunk, minBX, minBZ, sea, lava, crust, planetSeed, worldCeil);
        boolean moltenSea = geology.fluidEcology() != null
                && geology.fluidEcology().global() == FluidFamily.MOLTEN;
        java.util.function.IntBinaryOperator colHeight = (qx, qz) -> g.surfaceHeight(qx, qz,
                chunk);

        for (int lx = 0; lx < 16; lx++) {
            for (int lz = 0; lz < 16; lz++) {
                int bx = minBX + lx;
                int bz = minBZ + lz;

                // ---- 1. STRATOVOLCANO / SHIELD: summit crater lava lake + open conduit + ----
                //         crater-shore crust ring + radial cracks. The flank spillway/flank
                //         channels are carved at chunk level by emitEdificeChannels. The edifice
                //         parameters are the SAME ones the terrain used (volcanicEdificeAt).
                var ed = com.modscreating.unlimitedspace.core.worldgen.terrain.ElevationField
                        .volcanicEdificeAt(planetSeed, bx, bz);
                if (ed != null) {
                    double ex = bx + 0.5 - ed.centerX();
                    double ez = bz + 0.5 - ed.centerZ();
                    double r = Math.hypot(ex, ez);
                    double craterR = ed.craterRadius();
                    double dc = r / craterR;
                    int centreH = g.surfaceHeight((int) Math.round(ed.centerX()),
                            (int) Math.round(ed.centerZ()), chunk);
                    if (dc < 0.97) {
                        int lakeDepth = VolcanicLandforms.craterLakeDepth(
                                ed.craterFraction(), ed.height());
                        int lavaTop = Math.min(worldCeil, centreH + lakeDepth);
                        int floorY = centreH;
                        while (floorY > worldFloor
                                && chunk.getBlockState(new BlockPos(bx, floorY, bz)).isAir()) {
                            floorY--;
                        }
                        if (!chunk.getBlockState(new BlockPos(bx, floorY, bz)).isAir()) {
                            int topLava = -1;
                            for (int y = floorY + 1; y <= lavaTop; y++) {
                                BlockPos p = new BlockPos(bx, y, bz);
                                if (chunk.getBlockState(p).isAir()) {
                                    chunk.setBlockState(p, lava, false);
                                    topLava = y;
                                }
                            }
                            if (topLava >= 0) {
                                // the lake's top source is live: the breach side spills (PASS E)
                                chunk.markPosForPostprocessing(new BlockPos(bx, topLava, bz));
                            }
                            if (dc < 0.55) {
                                chunk.setBlockState(new BlockPos(bx, floorY, bz), magma, false);
                            }
                        }
                        // The OPEN CONDUIT: a magma / lava shaft straight down from the lake.
                        if (r <= Math.max(1.6, craterR * 0.14)) {
                            int cDepth = VolcanicLandforms.conduitDepth(ed.height(), ed.hash());
                            int bottom = Math.max(worldFloor, floorY - cDepth);
                            boolean core = r <= Math.max(0.8, craterR * 0.06);
                            for (int y = bottom; y <= floorY; y++) {
                                BlockPos p = new BlockPos(bx, y, bz);
                                BlockState cur = chunk.getBlockState(p);
                                if (!cur.isAir() && cur.getFluidState().isEmpty()) {
                                    chunk.setBlockState(p, core ? lava : magma, false);
                                }
                            }
                        }
                    }
                    // WG PASS E: structured magma on the crater instead of random dots - a wavy
                    // cooled crust ring at the lake shore and 6..10 radial hot cracks climbing
                    // the inner crater wall. Both are pure functions of the edifice hash.
                    if (dc < 1.0) {
                        int lakeDepth2 = VolcanicLandforms.craterLakeDepth(
                                ed.craterFraction(), ed.height());
                        int lavaTop2 = Math.min(worldCeil, centreH + lakeDepth2);
                        double lakeFrac = Math.pow(Math.min(0.95,
                                lakeDepth2 / Math.max(1.0,
                                        ed.height() * ed.craterFraction())), 0.4);
                        double ang = Math.atan2(ez, ex);
                        if (MagmaStructures.craterShoreRing(ed.hash(), dc, ang, lakeFrac)
                                || MagmaStructures.craterCrack(ed.hash(), dc, ang, craterR,
                                        lakeFrac)) {
                            placeCrustOnSolidTop(g, chunk, bx, bz, sea, magma);
                        }
                    }
                }

                // ---- 2. MAAR / TUFF RING: a tuff rim around a lava-floored basin. ----
                VolcanicLandforms.Maar maar = VolcanicLandforms.maarAt(featureSeed, bx, bz);
                if (maar.present()) {
                    double md = Math.hypot(bx + 0.5 - maar.centerX(),
                            bz + 0.5 - maar.centerZ()) / maar.radius();
                    if (md < 0.80) {
                        // WG PASS E: the maar bowl is carved to a flat floor and only the deep
                        // centre carries lava SOURCES (a 3-block grid inside 55% of the bowl);
                        // the fluid ticks spread them across the floor, so the pool is live.
                        int h = g.surfaceHeight(bx, bz, chunk);
                        int floorY = Math.max(worldFloor + 2, h - 3);
                        if (floorY + 1 < h) {
                            for (int y = floorY + 1; y <= h; y++) {
                                chunk.setBlockState(new BlockPos(bx, y, bz),
                                        Blocks.AIR.defaultBlockState(), false);
                            }
                            chunk.setBlockState(new BlockPos(bx, floorY, bz), magma, false);
                            if (md < 0.55 && Math.floorMod(bx, 3) == 0
                                    && Math.floorMod(bz, 3) == 0) {
                                BlockPos sp = new BlockPos(bx, floorY + 1, bz);
                                chunk.setBlockState(sp, lava, false);
                                chunk.markPosForPostprocessing(sp);
                            }
                        }
                    } else if (md < 1.16) {
                        double ring = 1.0 - Math.abs(md - 0.98) / 0.18;
                        if (ring > 0.0) {
                            int top = solidTop(chunk, bx, bz, g.surfaceHeight(bx, bz, chunk));
                            int rh = (int) Math.round(maar.rimHeight() * ring);
                            for (int y = top + 1; y <= Math.min(worldCeil, top + rh); y++) {
                                chunk.setBlockState(new BlockPos(bx, y, bz),
                                        y == top + rh ? cinder : tuff, false);
                            }
                        }
                    }
                }

                // ---- 3. CRATER CHAIN: 3..5 small explosion craters in a line. ----
                double[] hit = VolcanicLandforms.chainHit(featureSeed, bx, bz);
                if (hit != null) {
                    VolcanicLandforms.CraterChain chain =
                            VolcanicLandforms.chainAt(featureSeed, bx, bz);
                    double cd = hit[1];
                    if (cd < 0.70) {
                        // WG PASS E: carved bowl, lava SOURCES only on a 3-block grid in the
                        // deep centre; the fluid ticks spread the pool (live, not a static fill).
                        int h = g.surfaceHeight(bx, bz, chunk);
                        int floorY = Math.max(worldFloor + 2, h - chain.depth());
                        if (floorY + 1 < h) {
                            for (int y = floorY + 1; y <= h; y++) {
                                chunk.setBlockState(new BlockPos(bx, y, bz),
                                        Blocks.AIR.defaultBlockState(), false);
                            }
                            chunk.setBlockState(new BlockPos(bx, floorY, bz), magma, false);
                            if (cd < 0.50 && Math.floorMod(bx, 3) == 0
                                    && Math.floorMod(bz, 3) == 0) {
                                BlockPos sp = new BlockPos(bx, floorY + 1, bz);
                                chunk.setBlockState(sp, lava, false);
                                chunk.markPosForPostprocessing(sp);
                            }
                        }
                    } else if (cd < 1.15) {
                        double ring = 1.0 - Math.abs(cd - 0.93) / 0.22;
                        if (ring > 0.0) {
                            int top = solidTop(chunk, bx, bz, g.surfaceHeight(bx, bz, chunk));
                            int rh = (int) Math.round(2.0 * ring);
                            for (int y = top + 1; y <= Math.min(worldCeil, top + rh); y++) {
                                chunk.setBlockState(new BlockPos(bx, y, bz), cinder, false);
                            }
                        }
                    }
                }

                // ---- 4. LAVA TUBE / SKYLIGHT: roofed lava trench with open roof holes. ----
                double tm = VolcanicLandforms.tubeMask(featureSeed, bx, bz);
                if (tm > 0.0) {
                    int top = solidTop(chunk, bx, bz, g.surfaceHeight(bx, bz, chunk));
                    if (top > worldFloor + 2 && top < worldCeil - 3) {
                        int lo = Math.max(worldFloor + 1, top - 1);
                        BlockState under = chunk.getBlockState(new BlockPos(bx, lo - 1, bz));
                        if (!under.isAir()) {
                            // WG PASS E: an open tunnel with lava SOURCES every 4 blocks along
                            // the tube; the roof contains the flow and the ticks fill the gaps.
                            boolean src = VolcanicLandforms.tubeLavaSource(featureSeed, bx, bz);
                            chunk.setBlockState(new BlockPos(bx, lo, bz),
                                    src ? lava : Blocks.AIR.defaultBlockState(), false);
                            chunk.setBlockState(new BlockPos(bx, top, bz),
                                    Blocks.AIR.defaultBlockState(), false);
                            if (src) {
                                chunk.markPosForPostprocessing(new BlockPos(bx, lo, bz));
                            }
                            if (!VolcanicLandforms.tubeSkylight(featureSeed, bx, bz)) {
                                chunk.setBlockState(new BlockPos(bx, top + 1, bz), obsidian, false);
                                chunk.setBlockState(new BlockPos(bx, top + 2, bz), crust, false);
                            }
                        }
                    }
                }

                // ---- 5. HOT SPRING TERRACE: sulfur / tuff terraces around a thermal pool. ----
                VolcanicLandforms.Spring spring = VolcanicLandforms.springAt(featureSeed, bx, bz);
                if (spring.present()) {
                    double sd = Math.hypot(bx + 0.5 - spring.centerX(),
                            bz + 0.5 - spring.centerZ()) / spring.radius();
                    int top = solidTop(chunk, bx, bz, g.surfaceHeight(bx, bz, chunk));
                    if (top > worldFloor + 1 && sd < 0.36) {
                        BlockState hot = hotFluid == null || hotFluid.isAir() ? lava : hotFluid;
                        chunk.setBlockState(new BlockPos(bx, top, bz), hot, false);
                        if (top - 1 > worldFloor) {
                            chunk.setBlockState(new BlockPos(bx, top - 1, bz), magma, false);
                        }
                    } else if (top > worldFloor && sd >= 0.36 && sd < 1.0) {
                        int rh = 1 + (int) Math.floor((1.0 - sd) * spring.terraces() * 1.6);
                        rh = Math.min(spring.terraces(), Math.max(1, rh));
                        for (int y = top + 1; y <= Math.min(worldCeil, top + rh); y++) {
                            chunk.setBlockState(new BlockPos(bx, y, bz),
                                    y == top + rh ? sulfur : tuff, false);
                        }
                    }
                }

                // ---- 6. FISSURE VENT: glowing crack with cooled shoulders. ----
                double mask = VolcanicLandforms.fissureMask(featureSeed, bx, bz);
                if (mask >= 0.18) {
                    if (mask >= 0.45) {
                        // WG PASS E: the fissure river is a carved trough with a lava SOURCE on
                        // its centreline every 3..5 blocks; the ticks fill the trough between.
                        boolean src = VolcanicLandforms.fissureLavaSource(featureSeed, bx, bz);
                        carveTrench(g, chunk, bx, bz, sea, lava, crust, 2, src,
                                Integer.MAX_VALUE, worldCeil);
                    } else {
                        placeCrustOnSolidTop(g, chunk, bx, bz, sea, crust);
                    }
                }

                // ---- 7. FUMAROLE FIELD: sulfur crusts with a magma throat. ----
                // (the nearest vent is resolved once and reused by the vein stage below)
                VolcanicLandforms.FumaroleVent fvent =
                        VolcanicLandforms.nearestFumaroleVent(featureSeed, bx, bz);
                double fd = fvent != null && fvent.distance() <= fvent.radius()
                        ? fvent.distance() : -1.0;
                if (fd >= 0.0) {
                    if (fd <= 1.05) {
                        int top = solidTop(chunk, bx, bz, g.surfaceHeight(bx, bz, chunk));
                        if (top > worldFloor) {
                            chunk.setBlockState(new BlockPos(bx, top, bz), magma, false);
                            if (top - 1 > worldFloor) {
                                chunk.setBlockState(new BlockPos(bx, top - 1, bz), magma, false);
                            }
                        }
                    } else {
                        placeCrustOnSolidTop(g, chunk, bx, bz, sea, sulfur);
                    }
                }

                // ---- 8. BASALT COLUMN FIELD. ----
                int colH = VolcanicLandforms.basaltColumnHeight(featureSeed, bx, bz);
                if (colH > 0) {
                    int top = solidTop(chunk, bx, bz, g.surfaceHeight(bx, bz, chunk));
                    if (top > worldFloor && top < worldCeil - 5) {
                        for (int y = top + 1; y <= top + colH; y++) {
                            chunk.setBlockState(new BlockPos(bx, y, bz),
                                    y == top + colH ? basalt : crust, false);
                        }
                    }
                }

                // ---- 9. OBSIDIAN DOME / PLUG with a magma throat. ----
                double domeH = VolcanicLandforms.domeHeight(featureSeed, bx, bz);
                if (domeH > 0.0) {
                    VolcanicLandforms.Dome dome = VolcanicLandforms.domeAt(featureSeed, bx, bz);
                    double dd = Math.hypot(bx + 0.5 - dome.centerX(),
                            bz + 0.5 - dome.centerZ()) / dome.radius();
                    int top = solidTop(chunk, bx, bz, g.surfaceHeight(bx, bz, chunk));
                    int add = Math.max(1, (int) Math.round(domeH));
                    if (top > worldFloor && top < worldCeil - 9) {
                        boolean throat = dd < 0.22;
                        for (int y = top + 1; y <= top + add; y++) {
                            chunk.setBlockState(new BlockPos(bx, y, bz),
                                    throat ? (y == top + add ? magma : lava) : obsidian, false);
                        }
                    }
                }

                // ---- 10. LAVA DELTA / PILLOW FIELD on low ground near the magma sea. ----
                int ph = VolcanicLandforms.pillowHeight(featureSeed, bx, bz);
                if (ph > 0) {
                    int h = g.surfaceHeight(bx, bz, chunk);
                    if (h >= sea - 1 && h <= sea + 8) {
                        int top = solidTop(chunk, bx, bz, h);
                        if (top > worldFloor && top < worldCeil - 4) {
                            // WG PASS E: pillow lava is basalt; the old 35% per-block magma
                            // hash read as salt-and-pepper orange specks. Magma at the lava sea
                            // edge is now the coherent shoreline crust (MagmaStructures).
                            for (int y = top + 1; y <= top + ph; y++) {
                                chunk.setBlockState(new BlockPos(bx, y, bz), basalt, false);
                            }
                        }
                    }
                }

                // ---- 11. HORNITO: spatter mound with an open lava throat. ----
                double hh = VolcanicLandforms.hornitoHeight(featureSeed, bx, bz);
                if (hh > 0.0) {
                    int top = solidTop(chunk, bx, bz, g.surfaceHeight(bx, bz, chunk));
                    int add = Math.max(1, (int) Math.round(hh));
                    if (top > worldFloor && top < worldCeil - 8) {
                        boolean throat = VolcanicLandforms.hornitoThroat(featureSeed, bx, bz);
                        for (int y = top + 1; y <= top + add; y++) {
                            chunk.setBlockState(new BlockPos(bx, y, bz),
                                    throat ? lava : cinder, false);
                        }
                        if (throat) {
                            // live spatter throat: the ticks let the throat lava spill down
                            chunk.markPosForPostprocessing(new BlockPos(bx, top + add, bz));
                        }
                        if (!throat && add >= 2) {
                            chunk.setBlockState(new BlockPos(bx, top + add, bz), magma, false);
                        }
                    }
                }

                // ---- 12. STRUCTURED MAGMA (never a scatter): the cooled crust rim of the lava
                //          sea, crack networks on cooled lava fields and radiating hot-crack
                //          veins at fumarole vents / hornitos. The very same pure predicates
                //          the audit (V13) evaluates, so metric and blocks cannot disagree. ----
                boolean shore = moltenSea && MagmaStructures.seaShoreCrust(colHeight,
                        featureSeed, sea, bx, bz);
                if (shore || MagmaStructures.crackFieldAt(featureSeed, bx, bz)
                        || MagmaStructures.ventVeinAt(fvent, featureSeed, bx, bz)) {
                    placeCrustOnSolidTop(g, chunk, bx, bz, sea, magma);
                }
            }
        }

        // ---- 13. NO FLOATING LAVA INVARIANT. ----
        // Every lava cell must be fed from a solid floor: any lava cell with air beneath is
        // extended down to the solid block below it (or removed when there is none).
        settleLava(chunk, minBX, minBZ, Math.max(worldFloor, Math.min(minH, sea) - 6),
                Math.min(worldCeil, Math.max(maxH, sea) + 12));
    }

    /**
     * WG PASS E - the crater spill and flank lava channels of every volcanic edifice whose base
     * reaches this chunk.
     *
     * <p>Each edifice gets one BREACHED channel that leaves the crater lake: a plus-shaped notch
     * is carved through the crater wall down to {@code lavaTop - 1}, so the lake's own source
     * pool spills through the breach and runs down a carved trench on the flank as a live lava
     * fall. A seeded 0..1 side channel starts at the rim on another azimuth as a source chain.
     * Every channel is a carved trench with lava sources every 3..6 blocks; the fluid ticks fill
     * the gaps and carry the flow downhill.
     */
    private static void emitEdificeChannels(PlanetChunkGenerator g, ChunkAccess chunk,
                                            int minBX, int minBZ, int sea, BlockState fluid,
                                            BlockState bed, long planetSeed, int worldCeil) {
        List<com.modscreating.unlimitedspace.core.worldgen.terrain.ElevationField.EdificeSite>
                eds = com.modscreating.unlimitedspace.core.worldgen.terrain.ElevationField
                        .volcanicEdificesNear(planetSeed, minBX - 4, minBZ - 4, minBX + 19,
                                minBZ + 19);
        if (eds.isEmpty()) return;
        java.util.function.IntBinaryOperator height = (px, pz) -> g.surfaceHeight(px, pz, chunk);
        for (var ed : eds) {
            int centreH = g.surfaceHeight((int) Math.round(ed.centerX()),
                    (int) Math.round(ed.centerZ()), chunk);
            int lakeDepth = VolcanicLandforms.craterLakeDepth(ed.craterFraction(), ed.height());
            final int lavaTop = Math.min(worldCeil, centreH + lakeDepth);
            final double craterR = ed.craterRadius();
            final double ccx = ed.centerX();
            final double ccz = ed.centerZ();
            final double keep2 = craterR * 0.99 * craterR * 0.99;
            com.modscreating.unlimitedspace.core.worldgen.features.LavaChannelModel.ColumnPredicate allowed = (px, pz) -> {
                double ddx = px + 0.5 - ccx;
                double ddz = pz + 0.5 - ccz;
                return ddx * ddx + ddz * ddz > keep2;
            };
            com.modscreating.unlimitedspace.core.worldgen.features.LavaChannelModel.ColumnPredicate isLake = (px, pz) ->
                    g.surfaceHeight(px, pz, chunk) <= lavaTop;
            double breachAngle = Seeds.fraction(Seeds.derive(ed.hash(), "us.lava.breach"), 0)
                    * Math.PI * 2.0;
            int flows = 1 + (int) (Seeds.fraction(ed.hash(), 11L) * 1.99);
            for (int f = 0; f < flows; f++) {
                double angle = breachAngle;
                if (f > 0) {
                    angle += Seeds.rangeDouble(Seeds.derive(ed.hash(), "us.lava.flankang", f),
                            0L, 1.2, 4.2);
                }
                double dirX = Math.cos(angle);
                double dirZ = Math.sin(angle);
                int sx = (int) Math.round(ccx + dirX * craterR * 1.02);
                int sz = (int) Math.round(ccz + dirZ * craterR * 1.02);
                int ix = (int) Math.round(dirX);
                int iz = (int) Math.round(dirZ);
                if (ix == 0 && iz == 0) {
                    ix = 0;
                    iz = 1;
                }
                long cs = Seeds.derive(ed.hash(), "us.lava.flank", f);
                int length = 40 + (int) (Seeds.fraction(cs, 1L) * 40.0);
                if (length > com.modscreating.unlimitedspace.core.worldgen.features
                        .LavaChannelModel.MAX_STEPS) {
                    length = com.modscreating.unlimitedspace.core.worldgen.features
                            .LavaChannelModel.MAX_STEPS;
                }
                long key = Seeds.derive(ed.hash(), "us.lava.flankpath", f);
                com.modscreating.unlimitedspace.core.worldgen.features.LavaChannelModel.Path path =
                        com.modscreating.unlimitedspace.core.worldgen.features.LavaChannelModel
                                .traceCached(key, sx, sz, ix, iz, length, height, allowed);
                if (path.length < 2) continue;
                int[] sources = com.modscreating.unlimitedspace.core.worldgen.features
                        .LavaChannelModel.sourceSteps(path, cs);
                emitChannel(g, chunk, minBX, minBZ, sea, fluid, bed, path, sources, cs,
                        lavaTop, ccx, ccz, craterR, f == 0, isLake, worldCeil);
            }
        }
    }

    private static BlockState stateOr(String id, net.minecraft.world.level.block.Block fallback) {
        BlockState s = PlanetBlocks.byId(id);
        return s == null || s.isAir() ? fallback.defaultBlockState() : s;
    }

    /** The highest solid (non-air, non-liquid) block of the column at or below {@code h}. */
    private static int solidTop(ChunkAccess chunk, int bx, int bz, int h) {
        int floor = chunk.getMinBuildHeight() + 1;
        int y = Math.min(h, chunk.getMaxBuildHeight() - 3);
        while (y > floor) {
            BlockState s = chunk.getBlockState(new BlockPos(bx, y, bz));
            if (s.isAir() || !s.getFluidState().isEmpty()) {
                y--;
                continue;
            }
            break;
        }
        return y;
    }

    /**
     * R2.2 floating-lava invariant: for every lava block in the scanned range, the column below
     * it down to the first solid block is filled with lava (the lava is fed from the basin floor
     * up). A lava block with no solid block anywhere below it is removed.
     */
    private static void settleLava(ChunkAccess chunk, int minBX, int minBZ, int lowY, int highY) {
        for (int lx = 0; lx < 16; lx++) {
            for (int lz = 0; lz < 16; lz++) {
                int bx = minBX + lx;
                int bz = minBZ + lz;
                for (int y = lowY; y <= highY; y++) {
                    BlockPos p = new BlockPos(bx, y, bz);
                    if (!chunk.getBlockState(p).is(Blocks.LAVA)) continue;
                    int yy = y - 1;
                    while (yy >= lowY && chunk.getBlockState(new BlockPos(bx, yy, bz)).isAir()) {
                        yy--;
                    }
                    if (yy < lowY) {
                        chunk.setBlockState(p, Blocks.AIR.defaultBlockState(), false);
                        continue;
                    }
                    BlockState below = chunk.getBlockState(new BlockPos(bx, yy, bz));
                    if (below.isAir()) {
                        chunk.setBlockState(p, Blocks.AIR.defaultBlockState(), false);
                        continue;
                    }
                    for (int fill = yy + 1; fill < y; fill++) {
                        chunk.setBlockState(new BlockPos(bx, fill, bz),
                                Blocks.LAVA.defaultBlockState(), false);
                    }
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
        // PROG RUN 4: the oasis basin is anchored at the CENTRE of its designated chunk and is
        // shrunk to fit it (maxRadius = 6). It used to be placed by `poolCentre`, whose 16-block
        // bounds arithmetic is unsatisfiable for every radius >= 8 - the same defect that hid every
        // lava lake, so the oasis never appeared either.
        int sx = minBX + 8;
        int sz = minBZ + 8;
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
        // maxRadius 6 keeps the whole pond inside the chunk that hosts it; no outflow (an oasis is
        // a standing body, not a source).
        placeBasin(g, chunk, minBX, minBZ, sea, fluid, oasisSeed, sx, sz, 6, false);
    }

    // ============================================================================================
    // R2 — BARREN LANDFORMS: the rare, very deep oasis
    // ============================================================================================

    /**
     * R2 BARREN: the rare, very deep oasis. The reference asks for almost no water on a barren
     * badlands world - only tiny oases that sit very deep down. A {@link
     * com.modscreating.unlimitedspace.core.worldgen.features.BarrenLandforms.Oasis} is a small
     * bowl (radius 4..7) carved 9..15 blocks into the badlands with the water table 5..8 blocks
     * below the rim, a cracked-clay bed, and a two-block sandstone / terracotta rim. Every
     * column is supported by the terrain below it; no water can hang.
     */
    static void applyBarrenFeatures(PlanetChunkGenerator g, ChunkAccess chunk,
                                    int minBX, int minBZ, int sea) {
        if (g.surfaceMode()
                != com.modscreating.unlimitedspace.core.worldgen.profile.PlanetSurfaceMode.BARREN) {
            return;
        }
        PlanetGeologyProfile geology = g.geology();
        if (geology == null) return;
        long featureSeed = geology.featureSeed();
        // WG PASS C (R2 BARREN): scattered dry boulders + small gravel/scree patches, always
        // subordinate to the hardpan plates (never inside a crack).
        if (geology.physical() != null) {
            long plateSeed = com.modscreating.unlimitedspace.core.worldgen.terrain.BarrenPlateField
                    .seedOf(geology.physical());
            BlockState[] boulderStates = {
                    stateOr("van.sandstone", Blocks.SANDSTONE),
                    stateOr("us.cracked_clay", Blocks.CLAY),
                    stateOr("van.terracotta", Blocks.TERRACOTTA),
                    stateOr("us.rustrock", Blocks.STONE),
                    stateOr("van.tuff", Blocks.TUFF)
            };
            BlockState scree = stateOr("van.gravel", Blocks.GRAVEL);
            int scatterCeil = chunk.getMaxBuildHeight() - 4;
            for (int lx = 0; lx < 16; lx++) {
                for (int lz = 0; lz < 16; lz++) {
                    int bx = minBX + lx;
                    int bz = minBZ + lz;
                    int bh = com.modscreating.unlimitedspace.core.worldgen.features.BarrenLandforms
                            .boulderHeightAt(featureSeed, bx, bz);
                    boolean sc = bh == 0 && com.modscreating.unlimitedspace.core.worldgen.features
                            .BarrenLandforms.screeAt(featureSeed, bx, bz);
                    if (bh == 0 && !sc) continue;
                    long packed = com.modscreating.unlimitedspace.core.worldgen.terrain
                            .BarrenPlateField.sample(plateSeed, bx, bz);
                    if (com.modscreating.unlimitedspace.core.worldgen.terrain.BarrenPlateField
                            .isCrack(packed)) {
                        continue;
                    }
                    int h = g.surfaceHeight(bx, bz, chunk);
                    if (h <= sea || h >= scatterCeil) continue;
                    BlockPos top = new BlockPos(bx, h, bz);
                    if (sc) {
                        chunk.setBlockState(top, scree, false);
                    } else {
                        BlockState rock = boulderStates[(int) ((com.modscreating.unlimitedspace
                                .core.worldgen.terrain.BarrenPlateField.cellHash(packed)
                                & 0x7FFFFFFFL) % boulderStates.length)];
                        for (int dy = 1; dy <= bh; dy++) {
                            chunk.setBlockState(new BlockPos(bx, h + dy, bz), rock, false);
                        }
                    }
                }
            }
        }
        WaterPhaseModel.Phase phase = g.waterPhase();
        BlockState water = PlanetFluids.blockFor(FluidFamily.WATER_LIKE,
                phase == null ? WaterPhaseModel.Phase.LIQUID : phase);
        if (water == null || water.isAir()) return;
        BlockState rim = stateOr("van.sandstone", Blocks.SANDSTONE);
        BlockState rim2 = stateOr("van.red_terracotta", Blocks.TERRACOTTA);
        BlockState clay = stateOr("us.cracked_clay", Blocks.CLAY);
        int worldFloor = chunk.getMinBuildHeight() + 2;
        int worldCeil = chunk.getMaxBuildHeight() - 4;
        for (int lx = 0; lx < 16; lx++) {
            for (int lz = 0; lz < 16; lz++) {
                int bx = minBX + lx;
                int bz = minBZ + lz;
                var o = com.modscreating.unlimitedspace.core.worldgen.features.BarrenLandforms
                        .oasisAt(featureSeed, bx, bz);
                if (!o.present()) continue;
                double d = Math.hypot(bx + 0.5 - o.centerX(), bz + 0.5 - o.centerZ())
                        / o.radius();
                int h = g.surfaceHeight(bx, bz, chunk);
                if (h <= sea) continue;
                if (d < 1.0) {
                    double bowl = 1.0 - d * d;
                    int depth = (int) Math.round(o.depth() * (0.55 + 0.45 * bowl));
                    int floorY = Math.max(worldFloor + 1, h - depth);
                    int waterTop = floorY + com.modscreating.unlimitedspace.core.worldgen.features
                            .BarrenLandforms.waterDepth(o.depth());
                    if (waterTop > h - 2) waterTop = Math.max(floorY + 1, h - 3);
                    for (int y = floorY + 1; y <= h; y++) {
                        BlockPos p = new BlockPos(bx, y, bz);
                        if (y <= waterTop) {
                            chunk.setBlockState(p, water, false);
                        } else {
                            chunk.setBlockState(p, Blocks.AIR.defaultBlockState(), false);
                        }
                    }
                    chunk.setBlockState(new BlockPos(bx, floorY, bz), clay, false);
                } else if (d < 1.28) {
                    double ring = 1.0 - Math.abs(d - 1.06) / 0.22;
                    if (ring > 0.0) {
                        int top = solidTop(chunk, bx, bz, h);
                        int rh = (int) Math.round(2.0 * ring);
                        for (int y = top + 1; y <= Math.min(worldCeil, top + rh); y++) {
                            chunk.setBlockState(new BlockPos(bx, y, bz),
                                    y == top + rh ? rim : rim2, false);
                        }
                    }
                }
            }
        }
    }

    // ============================================================================================
    // WG PASS B (R3 DESERT) — QUICKSAND PATCHES
    // ============================================================================================

    /**
     * Places {@code unlimitedspace:quicksand} as irregular patches (radius 4-14, ~4-5% of the
     * vanilla-sand biome) ONLY inside the vanilla-sand shade biome. The block is
     * written at the column's surface with the same sand shade kept in the two blocks below it;
     * the patch site is a pure function of (featureSeed, x, z) so chunks agree on every border.
     */
    static void applyDesertFeatures(PlanetChunkGenerator g, ChunkAccess chunk,
                                    int minBX, int minBZ, int sea) {
        com.modscreating.unlimitedspace.core.worldgen.PlanetWorldgenProfile p = g.profileProfile();
        if (p == null || p.geology() == null || p.geology().physical() == null) return;
        if (p.geology().physical().surface()
                != com.modscreating.unlimitedspace.core.planets.PlanetSurface.SOLID_DESERT) {
            return;
        }
        long featureSeed = p.geology().featureSeed();
        BlockState quicksand = stateOr("us.quicksand", Blocks.SAND);
        BlockState fallbackSand = stateOr("us.amber_sand", Blocks.SAND);
        int worldCeil = chunk.getMaxBuildHeight() - 2;
        for (int lx = 0; lx < 16; lx++) {
            for (int lz = 0; lz < 16; lz++) {
                int bx = minBX + lx;
                int bz = minBZ + lz;
                var patch = com.modscreating.unlimitedspace.core.worldgen.features.DesertLandforms
                        .patchAt(featureSeed, bx, bz);
                if (!patch.present()) continue;
                // WG PASS C (R1): quicksand lives ONLY in the vanilla-sand shade biome
                // (vanilla_sand_dunes / vanilla_sand_plain) - the shade authority is the same one
                // the biome and material layers read.
                int shade = com.modscreating.unlimitedspace.core.worldgen.terrain.DesertShadeField
                        .shadeAt(com.modscreating.unlimitedspace.core.worldgen.terrain
                                .DesertShadeField.seedOf(p.geology().physical()), bx, bz);
                if (shade != com.modscreating.unlimitedspace.core.worldgen.terrain
                        .DesertShadeField.VANILLA) {
                    continue;
                }
                int h = g.surfaceHeight(bx, bz, chunk);
                if (h >= worldCeil || h <= chunk.getMinBuildHeight() + 3) continue;
                BlockPos top = new BlockPos(bx, h, bz);
                BlockState old = chunk.getBlockState(top);
                BlockState sand = old.isAir() ? fallbackSand : old;
                chunk.setBlockState(top, quicksand, false);
                for (int d = 1; d <= 2; d++) {
                    BlockPos q = new BlockPos(bx, h - d, bz);
                    BlockState cur = chunk.getBlockState(q);
                    if (cur.isAir() || !cur.getFluidState().isEmpty()) break;
                    chunk.setBlockState(q, sand, false);
                }
            }
        }
    }

    // ============================================================================================
    // WG PASS B (R1 ROCKY) — BOULDER FIELDS + BASALT PATCHES
    // ============================================================================================

    /**
     * Scatters rock boulders (1-3 blocks tall) and dark basalt patches on the surface of a rocky
     * world. Pure site functions in {@code RockyLandforms}; only the chunk's own columns are written.
     */
    static void applyRockyFeatures(PlanetChunkGenerator g, ChunkAccess chunk,
                                   int minBX, int minBZ, int sea) {
        if (g.surfaceMode()
                != com.modscreating.unlimitedspace.core.worldgen.profile.PlanetSurfaceMode.SOLID_ROCKY) {
            return;
        }
        com.modscreating.unlimitedspace.core.worldgen.PlanetWorldgenProfile p = g.profileProfile();
        if (p == null || p.geology() == null || p.geology().physical() == null) return;
        if (p.geology().physical().surface()
                != com.modscreating.unlimitedspace.core.planets.PlanetSurface.SOLID_ROCKY) {
            return;
        }
        long fs = p.geology().featureSeed();
        BlockState[] boulderStates = {
                stateOr("van.stone", Blocks.STONE),
                stateOr("van.andesite", Blocks.ANDESITE),
                stateOr("us.rustrock", Blocks.STONE),
                stateOr("van.gravel", Blocks.GRAVEL),
                stateOr("van.dripstone", Blocks.STONE)
        };
        BlockState basalt = stateOr("van.basalt", Blocks.BASALT);
        BlockState astral = stateOr("us.astral_basalt", Blocks.BLACKSTONE);
        int worldCeil = chunk.getMaxBuildHeight() - 3;
        for (int lx = 0; lx < 16; lx++) {
            for (int lz = 0; lz < 16; lz++) {
                int bx = minBX + lx;
                int bz = minBZ + lz;
                int h = g.surfaceHeight(bx, bz, chunk);
                if (h <= sea || h >= worldCeil) continue;
                boolean hasBoulder = false;
                int bh = 0;
                if (com.modscreating.unlimitedspace.core.worldgen.features.RockyLandforms
                        .basaltPatchAt(fs, bx, bz)) {
                    BlockPos top = new BlockPos(bx, h, bz);
                    BlockState cur = chunk.getBlockState(top);
                    if (!cur.isAir() && cur.getFluidState().isEmpty()) {
                        long hh = com.modscreating.unlimitedspace.core.worldgen.features
                                .RockyLandforms.hashAt(fs, bx, bz);
                        BlockState b = (hh & 1L) == 0L ? basalt : astral;
                        chunk.setBlockState(top, b, false);
                        BlockPos below = new BlockPos(bx, h - 1, bz);
                        BlockState cb = chunk.getBlockState(below);
                        if (!cb.isAir() && cb.getFluidState().isEmpty()) {
                            chunk.setBlockState(below, b, false);
                        }
                    }
                }
                bh = com.modscreating.unlimitedspace.core.worldgen.features.RockyLandforms
                        .boulderHeightAt(fs, bx, bz);
                if (bh > 0) {
                    long hs = Seeds.derive(fs, "us.rocky.boulder.block", bx, bz);
                    BlockState bs = boulderStates[(int) (Seeds.fraction(hs, 1L)
                            * boulderStates.length) % boulderStates.length];
                    for (int k = 1; k <= bh && h + k < worldCeil; k++) {
                        BlockPos pos = new BlockPos(bx, h + k, bz);
                        if (chunk.getBlockState(pos).isAir()) {
                            chunk.setBlockState(pos, bs, false);
                        }
                    }
                }
            }
        }
    }

    // ============================================================================================
    // R1 — CRYSTAL SURFACE FEATURES
    // ============================================================================================
    //
    // The Crystal reference text describes a world of giant druses, geometric shards growing at
    // angles, glassy ridges/peaks, hexagonal column formations, terraced mineral pools with
    // crystal rims, and glowing crystal accents on cliffs. Terrain relief (sharp crystal ridges
    // and spires) already comes from TerrainShaper/ElevationField on a high-crystal world; the
    // multi-block OBJECTS below are added as deterministic features (the same pattern as
    // applyForest / applyMoltenLakes):
    //
    //   1. prismatic crystal spires / obelisks     - tilted 2-3 block thick shards, 10-37 tall,
    //                                                growing at an angle out of their base;
    //   2. hexagonal column formations             - tightly packed basalt-style columns;
    //   3. terraced rimstone / calc-sinter pools   - stepped white quartz/calcite terraces with
    //                                                water held in the basins (Pamukkale-like);
    //   4. glowing cliff accents / druse outcrops  - zone-coloured glow on steep faces.
    //
    // Every object is a site of a CELL LATTICE (like LavaFieldSites), so its existence and shape
    // depend only on (featureSeed, cellX, cellZ): a chunk draws only its own intersection, writes
    // only inside itself, and every neighbour computes the identical object.

    // WG POLISH: lattice constants live in CrystalZones so the headless audit counts the exact
    // same sites the placer writes.
    private static final int CRYSTAL_SPIRE_CELL = CrystalZones.SPIRE_CELL;
    private static final int CRYSTAL_COLUMN_CELL = CrystalZones.COLUMN_CELL;
    private static final int CRYSTAL_TERRACE_CELL = CrystalZones.TERRACE_CELL;

    static void applyCrystalFeatures(PlanetChunkGenerator g, ChunkAccess chunk,
                                     int minBX, int minBZ, int sea) {
        if (g.surfaceMode()
                != com.modscreating.unlimitedspace.core.worldgen.profile.PlanetSurfaceMode.CRYSTAL) {
            return;
        }
        com.modscreating.unlimitedspace.core.worldgen.PlanetWorldgenProfile p = g.profileProfile();
        if (p == null) return;
        long materialSeed = p.materialSeed();
        long featureSeed = p.geology() != null ? p.geology().featureSeed() : materialSeed;
        int worldCeil = chunk.getMaxBuildHeight() - 2;
        applyCrystalSpires(g, chunk, minBX, minBZ, materialSeed, featureSeed, worldCeil);
        applyCrystalColumnFields(g, chunk, minBX, minBZ, materialSeed, featureSeed, worldCeil);
        applyCrystalTerraces(g, chunk, minBX, minBZ, materialSeed, featureSeed, sea, worldCeil);
        applyCrystalCliffGlow(g, chunk, minBX, minBZ, materialSeed, featureSeed, sea);
    }

    /** Bounds-safe crystal write: air only unless {@code force} (base embedding). */
    private static void setCrystalBlock(ChunkAccess chunk, int x, int y, int z, BlockState state,
                                        int minBX, int minBZ, boolean force) {
        if (x < minBX || x >= minBX + 16 || z < minBZ || z >= minBZ + 16) return;
        if (y < chunk.getMinBuildHeight() + 1 || y > chunk.getMaxBuildHeight() - 2) return;
        BlockPos pos = new BlockPos(x, y, z);
        BlockState existing = chunk.getBlockState(pos);
        if (!force) {
            if (!existing.isAir()) return;
        } else if (!existing.isAir() && !existing.getFluidState().isEmpty()) {
            return;
        }
        chunk.setBlockState(pos, state, false);
    }

    /** 1. Giant prismatic spires / obelisks / druses growing at an angle, tens of blocks tall. */
    private static void applyCrystalSpires(PlanetChunkGenerator g, ChunkAccess chunk,
                                           int minBX, int minBZ, long materialSeed,
                                           long featureSeed, int worldCeil) {
        int cell = CRYSTAL_SPIRE_CELL;
        int cx = Math.floorDiv(minBX + 8, cell);
        int cz = Math.floorDiv(minBZ + 8, cell);
        for (int ox = -1; ox <= 1; ox++) {
            for (int oz = -1; oz <= 1; oz++) {
                int gx = cx + ox;
                int gz = cz + oz;
                long h = Seeds.derive(featureSeed, "us.crystal.spire", gx, gz);
                if (Seeds.fraction(h, 1L) >= CrystalZones.SPIRE_CHANCE) continue;
                int sx = gx * cell + (int) Math.round((0.30 + 0.40 * Seeds.fraction(h, 2L)) * cell);
                int sz = gz * cell + (int) Math.round((0.30 + 0.40 * Seeds.fraction(h, 3L)) * cell);
                // Max horizontal drift (50 * 0.84 = 42) + offset (6) + half-width (3).
                final int reach = 56;
                if (sx + reach < minBX || sx - reach > minBX + 15
                        || sz + reach < minBZ || sz - reach > minBZ + 15) {
                    continue;
                }
                int baseY = g.surfaceHeight(sx, sz, chunk);
                if (baseY >= worldCeil - 8) continue;
                int shards = CrystalZones.SPIRE_SHARDS_MIN
                        + (int) (Seeds.fraction(h, 4L)
                                * (CrystalZones.SPIRE_SHARDS_MAX - CrystalZones.SPIRE_SHARDS_MIN + 1));
                int zone = CrystalZones.zoneAt(materialSeed, sx, sz);
                BlockState zoneGlow = PlanetBlocks.byId(CrystalZones.zoneAccentId(zone));
                // Glowing heart inside the cluster: a short luminous core at the cluster centre.
                int coreTop = Math.min(worldCeil, baseY + 2 + (int) (Seeds.fraction(h, 8L) * 2.0));
                for (int y = baseY + 1; y <= coreTop; y++) {
                    setCrystalBlock(chunk, sx, y, sz, zoneGlow, minBX, minBZ, false);
                }
                for (int i = 0; i < shards; i++) {
                    long sh = Seeds.derive(h, "us.crystal.shard", i);
                    double angle = Seeds.fraction(sh, 1L) * Math.PI * 2.0;
                    // Tilt: horizontal drift per vertical block. 0.18..0.84 = 10..40 degrees.
                    double tilt = CrystalZones.SPIRE_TILT_MIN
                            + (CrystalZones.SPIRE_TILT_MAX - CrystalZones.SPIRE_TILT_MIN)
                                    * Seeds.fraction(sh, 2L);
                    double off = 1.1 + 5.2 * Seeds.fraction(sh, 3L);
                    int bx0 = sx + (int) Math.round(Math.cos(angle) * off);
                    int bz0 = sz + (int) Math.round(Math.sin(angle) * off);
                    int gy = g.surfaceHeight(bx0, bz0, chunk);
                    int height = CrystalZones.SPIRE_HEIGHT_MIN
                            + (int) (Seeds.fraction(sh, 4L)
                                    * (CrystalZones.SPIRE_HEIGHT_MAX - CrystalZones.SPIRE_HEIGHT_MIN + 1));
                    int top = Math.min(worldCeil, gy + height);
                    int shardZone = CrystalZones.zoneAt(materialSeed, bx0, bz0);
                    // Bright crystal palette of the shard's own colour zone (dominant / secondary /
                    // accent), so shards read as saturated crystal from the air.
                    String[] pal = CrystalZones.zoneMaterialIds(shardZone);
                    double pick = Seeds.fraction(sh, 5L);
                    BlockState main = PlanetBlocks.byId(pick < 0.62 ? pal[0]
                            : pick < 0.90 || pal.length < 3 ? pal[1] : pal[2]);
                    BlockState tip = Seeds.fraction(sh, 6L) < 0.55
                            ? zoneGlow : PlanetBlocks.byId(CrystalZones.zoneAccentId(shardZone));
                    int span = Math.max(1, top - gy);
                    double driftX = Math.cos(angle) * tilt;
                    double driftZ = Math.sin(angle) * tilt;
                    int baseHalf = 2 + (int) (Seeds.fraction(sh, 7L) * 2.0);   // 2..3
                    for (int step = 0; step <= span; step++) {
                        double t = (double) step / span;
                        int px = bx0 + (int) Math.round(driftX * step);
                        int pz = bz0 + (int) Math.round(driftZ * step);
                        int y = gy + step;
                        // Diamond cross-section tapering from radius 2-3 to a point.
                        int half = (int) Math.round(baseHalf * (1.0 - t));
                        BlockState st = (step >= span - 1) ? tip : main;
                        for (int ddx = -half; ddx <= half; ddx++) {
                            for (int ddz = -half; ddz <= half; ddz++) {
                                if (Math.abs(ddx) + Math.abs(ddz) > half) continue;
                                setCrystalBlock(chunk, px + ddx, y, pz + ddz, st,
                                        minBX, minBZ, step <= 1);
                            }
                        }
                    }
                }
            }
        }
    }

    /** 2. Hexagonal (staggered) column formations: tightly packed prismatic columns. */
    private static void applyCrystalColumnFields(PlanetChunkGenerator g, ChunkAccess chunk,
                                                 int minBX, int minBZ, long materialSeed,
                                                 long featureSeed, int worldCeil) {
        int cell = CRYSTAL_COLUMN_CELL;
        int cx = Math.floorDiv(minBX + 8, cell);
        int cz = Math.floorDiv(minBZ + 8, cell);
        for (int ox = -1; ox <= 1; ox++) {
            for (int oz = -1; oz <= 1; oz++) {
                int gx = cx + ox;
                int gz = cz + oz;
                long h = Seeds.derive(featureSeed, "us.crystal.columns", gx, gz);
                if (Seeds.fraction(h, 1L) >= CrystalZones.COLUMN_CHANCE) continue;
                int sx = gx * cell + (int) Math.round((0.25 + 0.50 * Seeds.fraction(h, 2L)) * cell);
                int sz = gz * cell + (int) Math.round((0.25 + 0.50 * Seeds.fraction(h, 3L)) * cell);
                int radius = 5 + (int) (Seeds.fraction(h, 4L) * 6.0);   // 5..10 columns wide
                int reach = radius * 2 + 3;
                if (sx + reach < minBX || sx - reach > minBX + 15
                        || sz + reach < minBZ || sz - reach > minBZ + 15) {
                    continue;
                }
                int baseY = g.surfaceHeight(sx, sz, chunk);
                if (baseY >= worldCeil - 10) continue;
                int zone = CrystalZones.zoneAt(materialSeed, sx, sz);
                String[] pal = CrystalZones.zoneMaterialIds(zone);
                BlockState col = PlanetBlocks.byId(pal[0]);
                BlockState alt = PlanetBlocks.byId(pal.length > 1 ? pal[1] : pal[0]);
                BlockState glow = PlanetBlocks.byId(CrystalZones.zoneAccentId(zone));
                for (int ix = -radius; ix <= radius; ix++) {
                    for (int iz = -radius; iz <= radius; iz++) {
                        // Staggered rows give the hexagonal packing look (2-block pitch + offset).
                        int rx = ix * 2 + ((iz & 1) != 0 ? 1 : 0);
                        int rz = iz * 2;
                        double d = Math.hypot(rx, rz);
                        if (d > radius * 2.0) continue;
                        int px = sx + rx;
                        int pz = sz + rz;
                        if (px < minBX || px >= minBX + 16 || pz < minBZ || pz >= minBZ + 16) continue;
                        int hc = g.surfaceHeight(px, pz, chunk);
                        if (hc >= worldCeil - 3) continue;
                        long ch = Seeds.derive(h, "us.crystal.col", ix, iz);
                        double fall = 1.0 - d / (radius * 2.0 + 1.0);
                        int hgt = 4 + (int) (Seeds.fraction(ch, 1L) * 12.0 * fall);
                        BlockState m = Seeds.fraction(ch, 2L) < 0.30 ? alt : col;
                        int top = Math.min(worldCeil, hc + hgt);
                        for (int y = hc + 1; y <= top; y++) {
                            setCrystalBlock(chunk, px, y, pz, m, minBX, minBZ, false);
                        }
                        if (Seeds.fraction(ch, 3L) < 0.22 && top + 1 <= worldCeil) {
                            setCrystalBlock(chunk, px, top + 1, pz, glow, minBX, minBZ, false);
                        }
                    }
                }
            }
        }
    }

    /** 3. Terraced calc-sinter pools (Pamukkale-like): white quartz rims, water in basins. */
    private static void applyCrystalTerraces(PlanetChunkGenerator g, ChunkAccess chunk,
                                             int minBX, int minBZ, long materialSeed,
                                             long featureSeed, int sea, int worldCeil) {
        int cell = CRYSTAL_TERRACE_CELL;
        int cx = Math.floorDiv(minBX + 8, cell);
        int cz = Math.floorDiv(minBZ + 8, cell);
        BlockState rim = PlanetBlocks.byId("van.quartz");
        BlockState floor = PlanetBlocks.byId("van.smooth_quartz");
        BlockState water = Blocks.WATER.defaultBlockState();
        for (int ox = -1; ox <= 1; ox++) {
            for (int oz = -1; oz <= 1; oz++) {
                int gx = cx + ox;
                int gz = cz + oz;
                long h = Seeds.derive(featureSeed, "us.crystal.terrace", gx, gz);
                if (Seeds.fraction(h, 1L) >= CrystalZones.TERRACE_CHANCE) continue;
                int sx = gx * cell + (int) Math.round((0.25 + 0.50 * Seeds.fraction(h, 2L)) * cell);
                int sz = gz * cell + (int) Math.round((0.25 + 0.50 * Seeds.fraction(h, 3L)) * cell);
                int radius = 6 + (int) (Seeds.fraction(h, 4L) * 5.0);   // 6..10
                int reach = radius + 3;
                if (sx + reach < minBX || sx - reach > minBX + 15
                        || sz + reach < minBZ || sz - reach > minBZ + 15) {
                    continue;
                }
                // Flatness gate: a terrace needs gentle ground, otherwise it is a stair in a wall.
                int minH = Integer.MAX_VALUE;
                int maxH = Integer.MIN_VALUE;
                for (int dx = -radius; dx <= radius; dx += 2) {
                    for (int dz = -radius; dz <= radius; dz += 2) {
                        if (dx * dx + dz * dz > radius * radius) continue;
                        int hh = g.surfaceHeight(sx + dx, sz + dz, chunk);
                        if (hh < minH) minH = hh;
                        if (hh > maxH) maxH = hh;
                    }
                }
                if (minH == Integer.MAX_VALUE || maxH - minH > 12) continue;
                if (minH <= sea + 1 || minH >= worldCeil - 8) continue;
                int baseLow = minH + 1;
                int bands = 3;
                for (int dx = -radius; dx <= radius; dx++) {
                    int px = sx + dx;
                    if (px < minBX || px >= minBX + 16) continue;
                    for (int dz = -radius; dz <= radius; dz++) {
                        int pz = sz + dz;
                        if (pz < minBZ || pz >= minBZ + 16) continue;
                        double d = Math.hypot(dx, dz) / radius;
                        if (d > 1.05) continue;
                        int band = Math.min(bands - 1, (int) (d * bands));
                        int level = baseLow + (bands - 1 - band) * 2;   // outer terrace highest
                        if (level + 1 > worldCeil) continue;
                        double inBand = d * bands - Math.floor(d * bands);
                        boolean rimCol = band == bands - 1 || inBand < 0.28;
                        int hcol = g.surfaceHeight(px, pz, chunk);
                        // Cut terrain above the terrace surface away.
                        for (int y = level + (rimCol ? 1 : 0) + 1; y <= hcol; y++) {
                            BlockPos p = new BlockPos(px, y, pz);
                            if (!chunk.getBlockState(p).isAir()) {
                                chunk.setBlockState(p, Blocks.AIR.defaultBlockState(), false);
                            }
                        }
                        // Floor / fill below the basin.
                        for (int y = Math.min(hcol, level - 1); y <= level - 1; y++) {
                            if (y <= hcol) continue;   // existing terrain is already solid
                            setCrystalBlock(chunk, px, y, pz, floor, minBX, minBZ, false);
                        }
                        if (hcol < level - 1) {
                            // NOTE: terrain below hcol is solid; only the gap needs filling.
                        }
                        if (rimCol) {
                            chunk.setBlockState(new BlockPos(px, level, pz), rim, false);
                            setCrystalBlock(chunk, px, level + 1, pz, rim, minBX, minBZ, true);
                        } else {
                            // Basin: water sits at the terrace level, on a solid quartz floor.
                            if (level - 1 < minH) {
                                setCrystalBlock(chunk, px, level - 1, pz, floor, minBX, minBZ, true);
                            }
                            chunk.setBlockState(new BlockPos(px, level, pz), water, false);
                        }
                    }
                }
            }
        }
    }

    /** 4. Glowing crystal druse accents on steep cliff faces. */
    private static void applyCrystalCliffGlow(PlanetChunkGenerator g, ChunkAccess chunk,
                                              int minBX, int minBZ, long materialSeed,
                                              long featureSeed, int sea) {
        for (int lx = 0; lx < 16; lx++) {
            for (int lz = 0; lz < 16; lz++) {
                int bx = minBX + lx;
                int bz = minBZ + lz;
                int h = g.surfaceHeight(bx, bz, chunk);
                if (h <= sea + 2) continue;
                int hx = g.surfaceHeight(bx + 1, bz, chunk);
                int hz = g.surfaceHeight(bx, bz + 1, chunk);
                int hx0 = g.surfaceHeight(bx - 1, bz, chunk);
                int hz0 = g.surfaceHeight(bx, bz - 1, chunk);
                int slope = Math.max(Math.max(Math.abs(hx - h), Math.abs(hz - h)),
                        Math.max(Math.abs(hx0 - h), Math.abs(hz0 - h)));
                if (slope < 2) continue;
                long ch = Seeds.derive(featureSeed, "us.crystal.glow", bx, bz);
                if (Seeds.fraction(ch, 1L) >= 0.06) continue;
                BlockState accent = PlanetBlocks.byId(
                        CrystalZones.zoneAccentId(CrystalZones.zoneAt(materialSeed, bx, bz)));
                for (int k = 0; k < 2; k++) {
                    int y = h - k;
                    if (y <= sea) break;
                    BlockPos pos = new BlockPos(bx, y, bz);
                    BlockState ex = chunk.getBlockState(pos);
                    if (!ex.isAir() && ex.getFluidState().isEmpty()) {
                        chunk.setBlockState(pos, accent, false);
                    }
                }
            }
        }
    }
}
