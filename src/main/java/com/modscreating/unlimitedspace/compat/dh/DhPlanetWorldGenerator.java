package com.modscreating.unlimitedspace.compat.dh;

import com.modscreating.unlimitedspace.worldgen.planet.PlanetChunkGenerator;
import com.seibel.distanthorizons.api.DhApi;
import com.seibel.distanthorizons.api.enums.worldGeneration.EDhApiDistantGeneratorMode;
import com.seibel.distanthorizons.api.enums.worldGeneration.EDhApiWorldGeneratorReturnType;
import com.seibel.distanthorizons.api.interfaces.block.IDhApiBiomeWrapper;
import com.seibel.distanthorizons.api.interfaces.block.IDhApiBlockStateWrapper;
import com.seibel.distanthorizons.api.interfaces.factories.IDhApiWrapperFactory;
import com.seibel.distanthorizons.api.interfaces.override.worldGenerator.IDhApiWorldGenerator;
import com.seibel.distanthorizons.api.interfaces.world.IDhApiLevelWrapper;
import com.seibel.distanthorizons.api.objects.data.DhApiTerrainDataPoint;
import com.seibel.distanthorizons.api.objects.data.IDhApiFullDataSource;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;

/**
 * Distant Horizons LOD world generator for Unlimited Space planet dimensions.
 *
 * <p>DH's stock generator only understands vanilla {@code NoiseBasedChunkGenerator}; for any other
 * generator it logs "Unknown Chunk Generator detected" and falls back to its density-function
 * rough surface sampler, which produces no usable terrain for {@link PlanetChunkGenerator}.
 * Registering this override through {@code DhApi.worldGenOverrides} replaces that path with
 * direct analytic sampling of our own worldgen: per data column we read the surface height
 * ({@code getBaseHeight}) and the surface/subsurface/fluid blocks (see
 * {@link PlanetColumnResolver}) and emit DH API data-source columns, so no Minecraft chunk is
 * generated or loaded.
 *
 * <p>All DH API and worldgen state is sampled synchronously on the executor DH supplies, as
 * {@code API_DATA_SOURCES} return type, so DH converts the columns into LOD tiles itself.
 */
public final class DhPlanetWorldGenerator implements IDhApiWorldGenerator {

    private static final Logger LOGGER = LoggerFactory.getLogger("unlimitedspace-dh");
    private static final String BIOME_ID = "minecraft:plains";
    private static final byte DATA_POINT_DETAIL_LEVEL = 0; // API data points are always block sized
    private static final int BLOCK_LIGHT = 0;
    private static final int SKY_LIGHT = 15;
    private static final int SMALLEST_API_DETAIL_LEVEL = 0; // 1 block per data column
    private static final int LARGEST_API_DETAIL_LEVEL = 26;

    private final IDhApiLevelWrapper levelWrapper;
    private final PlanetColumnResolver resolver;
    private final Map<BlockState, IDhApiBlockStateWrapper> blockWrappers = new ConcurrentHashMap<>();
    private final AtomicLong lastWarnMs = new AtomicLong(0L);
    private final PlanetColumnResolver.ColumnData column = new PlanetColumnResolver.ColumnData();

    private volatile IDhApiBiomeWrapper biomeWrapper;
    private volatile IDhApiBlockStateWrapper airWrapper;

    DhPlanetWorldGenerator(IDhApiLevelWrapper levelWrapper, ServerLevel serverLevel,
                           PlanetChunkGenerator generator) {
        this.levelWrapper = levelWrapper;
        this.resolver = new PlanetColumnResolver(generator, serverLevel);
        LOGGER.info("[unlimitedspace][DH] LOD generator created for [{}]: minY={} topY={} seaLevel={} gasGiant={}",
                levelWrapper.getDimensionName(), generator.getMinY(),
                generator.getMinY() + generator.getGenDepth(), generator.getSeaLevel(),
                generator.isGasGiant());
    }

    @Override
    public EDhApiWorldGeneratorReturnType getReturnType() {
        return EDhApiWorldGeneratorReturnType.API_DATA_SOURCES;
    }

    @Override
    public byte getSmallestDataDetailLevel() {
        return (byte) SMALLEST_API_DETAIL_LEVEL;
    }

    @Override
    public byte getLargestDataDetailLevel() {
        return (byte) LARGEST_API_DETAIL_LEVEL;
    }

    @Override
    public boolean runApiValidation() {
        return true;
    }

    @Override
    public void preGeneratorTaskStart() {
        // No per-run setup required.
    }

    @Override
    public CompletableFuture<Void> generateLod(int chunkX, int chunkZ, int sectionX, int sectionZ,
                                               byte dataDetailLevel, IDhApiFullDataSource dataSource,
                                               EDhApiDistantGeneratorMode mode,
                                               ExecutorService executor,
                                               Consumer<IDhApiFullDataSource> resultConsumer) {
        return CompletableFuture.runAsync(() -> {
            fillDataSource(sectionX, sectionZ, dataDetailLevel, dataSource);
            if (resultConsumer != null) {
                resultConsumer.accept(dataSource);
            }
        }, executor);
    }

    private void fillDataSource(int sectionX, int sectionZ, byte dataDetailLevel,
                                IDhApiFullDataSource dataSource) {
        final int apiDetail = Math.max(0, (int) dataDetailLevel);
        final int width = dataSource.getWidthInDataColumns();
        final long tileMinX = DhLodTileMath.tileMinBlock(sectionX, apiDetail);
        final long tileMinZ = DhLodTileMath.tileMinBlock(sectionZ, apiDetail);

        final IDhApiBiomeWrapper biome = biomeWrapper();
        final IDhApiBlockStateWrapper air = airWrapper();
        final List<int[]> segments = new ArrayList<>(6);
        final List<DhApiTerrainDataPoint> points = new ArrayList<>(6);

        // The resolver reuses its own private scratch objects per column; serialize access
        // across DH's world-gen threads for the whole tile.
        synchronized (resolver) {
            final int worldMinY = resolver.minY();
            for (int x = 0; x < width; x++) {
                final int bx = clampToInt(DhLodTileMath.columnCenterBlock(tileMinX, x, apiDetail));
                for (int z = 0; z < width; z++) {
                    final int bz = clampToInt(DhLodTileMath.columnCenterBlock(tileMinZ, z, apiDetail));
                    resolver.resolveColumn(bx, bz, column);
                    DhLodTileMath.appendVerticalSegments(segments, column.minY, column.topY,
                            column.surfaceY, column.emptyColumn, column.hasFluid, column.fluidTopYExcl);
                    points.clear();
                    for (int i = 0; i < segments.size(); i++) {
                        int[] seg = segments.get(i);
                        IDhApiBlockStateWrapper block;
                        switch (seg[2]) {
                            case DhLodTileMath.SEGMENT_SURFACE -> block = wrapperFor(column.surface, air);
                            case DhLodTileMath.SEGMENT_DEEP -> block = wrapperFor(column.subsurface, air);
                            case DhLodTileMath.SEGMENT_FLUID -> block = wrapperFor(column.fluid, air);
                            default -> block = air;
                        }
                        // DH's full-data source stores Y relative to the level's minimum build
                        // height (0..height-1), not absolute world Y.
                        int bottomY = DhLodTileMath.dhRelativeY(seg[0], worldMinY);
                        int topY = DhLodTileMath.dhRelativeY(seg[1], worldMinY);
                        points.add(DhApiTerrainDataPoint.create(DATA_POINT_DETAIL_LEVEL, BLOCK_LIGHT,
                                SKY_LIGHT, bottomY, topY, block, biome));
                    }
                    dataSource.setApiDataPointColumn(x, z, points);
                }
            }
        }
    }

    private static int clampToInt(long value) {
        if (value > Integer.MAX_VALUE) return Integer.MAX_VALUE;
        if (value < Integer.MIN_VALUE) return Integer.MIN_VALUE;
        return (int) value;
    }

    private IDhApiBiomeWrapper biomeWrapper() {
        IDhApiBiomeWrapper wrapper = biomeWrapper;
        if (wrapper != null) {
            return wrapper;
        }
        synchronized (this) {
            if (biomeWrapper == null) {
                try {
                    biomeWrapper = wrapperFactory().getBiomeWrapper(BIOME_ID, levelWrapper);
                } catch (Exception e) {
                    throw new IllegalStateException("Unable to resolve DH biome wrapper [" + BIOME_ID + "]", e);
                }
            }
            return biomeWrapper;
        }
    }

    private IDhApiBlockStateWrapper airWrapper() {
        IDhApiBlockStateWrapper wrapper = airWrapper;
        if (wrapper != null) {
            return wrapper;
        }
        synchronized (this) {
            if (airWrapper == null) {
                airWrapper = wrapperFactory().getAirBlockStateWrapper();
            }
            return airWrapper;
        }
    }

    private IDhApiBlockStateWrapper wrapperFor(BlockState state, IDhApiBlockStateWrapper fallbackAir) {
        if (state == null || state.isAir()) {
            return fallbackAir;
        }
        IDhApiBlockStateWrapper cached = blockWrappers.get(state);
        if (cached != null) {
            return cached;
        }
        try {
            IDhApiBlockStateWrapper created = wrapperFactory().getDefaultBlockStateWrapper(
                    serialString(state), levelWrapper);
            if (created == null) {
                return fallbackAir;
            }
            blockWrappers.put(state, created);
            return created;
        } catch (Exception e) {
            long now = System.currentTimeMillis();
            long last = lastWarnMs.get();
            if (now - last > 10_000L && lastWarnMs.compareAndSet(last, now)) {
                LOGGER.warn("[unlimitedspace][DH] unable to create block wrapper for [{}]: {}",
                        state, e.toString());
            }
            return fallbackAir;
        }
    }

    /**
     * Serializes a block state the way DH's Neptune block-state wrappers expect:
     * {@code namespace:path} or {@code namespace:path_STATE_{prop:value}...} with properties sorted
     * by name.
     */
    static String serialString(BlockState state) {
        ResourceLocation key = BuiltInRegistries.BLOCK.getKey(state.getBlock());
        StringBuilder sb = new StringBuilder(key.toString());
        if (!state.getProperties().isEmpty()) {
            List<Property<?>> sorted = new ArrayList<>(state.getProperties());
            sorted.sort(Comparator.comparing(Property::getName));
            sb.append("_STATE_");
            for (Property<?> property : sorted) {
                sb.append('{').append(property.getName()).append(':')
                        .append(propertyValue(state, property)).append('}');
            }
        }
        return sb.toString();
    }

    private static <T extends Comparable<T>> String propertyValue(BlockState state, Property<T> property) {
        return String.valueOf(state.getValue(property));
    }

    private static IDhApiWrapperFactory wrapperFactory() {
        IDhApiWrapperFactory factory = DhApi.Delayed.wrapperFactory;
        if (factory == null) {
            throw new IllegalStateException("Distant Horizons wrapper factory is not initialized yet");
        }
        return factory;
    }

    @Override
    public void close() {
        blockWrappers.clear();
    }
}
