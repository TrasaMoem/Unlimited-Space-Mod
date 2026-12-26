package com.modscreating.unlimitedspace.compat.dh;

import com.modscreating.unlimitedspace.worldgen.planet.PlanetChunkGenerator;
import com.seibel.distanthorizons.api.DhApi;
import com.seibel.distanthorizons.api.interfaces.world.IDhApiLevelWrapper;
import com.seibel.distanthorizons.api.methods.events.DhApiEventRegister;
import com.seibel.distanthorizons.api.methods.events.abstractEvents.DhApiLevelLoadEvent;
import com.seibel.distanthorizons.api.methods.events.abstractEvents.DhApiWorldLoadEvent;
import com.seibel.distanthorizons.api.methods.events.abstractEvents.DhApiWorldUnloadEvent;
import com.seibel.distanthorizons.api.methods.events.sharedParameterObjects.DhApiEventParam;
import com.seibel.distanthorizons.api.objects.DhApiResult;
import com.seibel.distanthorizons.common.wrappers.world.ServerLevelWrapper_neoforge;
import com.seibel.distanthorizons.core.api.internal.ServerApi;
import com.seibel.distanthorizons.core.api.internal.SharedApi;
import com.seibel.distanthorizons.core.wrapperInterfaces.world.IServerLevelWrapper;
import dev.galacticraft.dynamicdimensions.api.event.DimensionAddedCallback;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.ChunkGenerator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Distant Horizons compatibility bootstrap for Unlimited Space planet worlds.
 *
 * <p>This class references Distant Horizons API types and MUST only be loaded when the
 * {@code distanthorizons} mod is present (callers guard with {@code ModList.get().isLoaded}).
 * It hooks {@link DhApiLevelLoadEvent}: whenever DH creates a server-side level wrapper whose
 * Minecraft generator is {@link PlanetChunkGenerator}, a {@link DhPlanetWorldGenerator} is
 * registered as that level's world generator override (priority 10 &gt; DH's built-in
 * {@code DhWorldGenerator} priority -1), so DH samples our analytic worldgen directly instead of
 * running its unknown-generator / rough-density fallback.
 *
 * <p>Runtime-created planet levels: DH only learns about server levels through NeoForge's
 * {@code LevelEvent.Load} (see {@code NeoforgeServerProxy.serverLevelLoadEvent}). Dynamic
 * Dimensions registers levels it creates directly in the server's level map and only fires its own
 * {@link DimensionAddedCallback}, so DH never saw a dynamic planet level created after startup.
 * This class also listens to {@code DimensionAddedCallback} and forwards every dynamic level using
 * a {@link PlanetChunkGenerator} into DH's normal server-level load path
 * ({@code ServerApi.serverLevelLoadEvent} → {@code DhServerWorld/DhClientServerWorld.getOrLoadLevel}),
 * which creates the DH level wrapper and fires {@link DhApiLevelLoadEvent} handled above.
 */
public final class DistantHorizonsCompat {

    private static final Logger LOGGER = LoggerFactory.getLogger("unlimitedspace-dh");

    private static boolean registered;

    /** Dynamic planet ServerLevels already handed to DH (identity set; new world = new instances). */
    private static final Set<ServerLevel> forwardedLevels = ConcurrentHashMap.newKeySet();
    /** Dynamic planet ServerLevels added before DH's server world existed. */
    private static final Set<ServerLevel> pendingLevels = ConcurrentHashMap.newKeySet();

    private DistantHorizonsCompat() {
    }

    /** Registers the DH level-load listener. Idempotent. Called only when DH is loaded. */
    public static void register() {
        if (registered) {
            return;
        }
        registered = true;
        try {
            DhApiResult<Void> result = DhApiEventRegister.on(DhApiLevelLoadEvent.class, new PlanetLevelLoadListener());
            if (result != null && result.success) {
                LOGGER.info("[unlimitedspace][DH] registered planet LOD generator hook (DhApiLevelLoadEvent).");
            } else {
                LOGGER.warn("[unlimitedspace][DH] failed to register planet LOD generator hook: {}",
                        result == null ? "null result" : result.message);
            }
        } catch (Throwable t) {
            LOGGER.warn("[unlimitedspace][DH] Distant Horizons integration disabled: {}", t.toString());
        }
        try {
            DimensionAddedCallback.register((key, level) -> onDimensionAdded(level));
            DhApiResult<Void> worldResult = DhApiEventRegister.on(DhApiWorldLoadEvent.class, new WorldLoadListener());
            if (worldResult == null || !worldResult.success) {
                LOGGER.warn("[unlimitedspace][DH] failed to register deferred world-load hook: {}",
                        worldResult == null ? "null result" : worldResult.message);
            }
            DhApiEventRegister.on(DhApiWorldUnloadEvent.class, new WorldUnloadListener());
            LOGGER.info("[unlimitedspace][DH] registered runtime dynamic-dimension hook (DimensionAddedCallback).");
        } catch (Throwable t) {
            LOGGER.warn("[unlimitedspace][DH] dynamic-dimension hook registration failed: {}", t.toString());
        }
    }

    /** Dynamic Dimensions callback: invoked for every dynamically registered ServerLevel. */
    private static void onDimensionAdded(ServerLevel level) {
        try {
            if (level == null) {
                return;
            }
            ChunkGenerator generator = level.getChunkSource().getGenerator();
            if (!(generator instanceof PlanetChunkGenerator)) {
                return;
            }
            if (SharedApi.tryGetDhServerWorld() == null) {
                if (pendingLevels.add(level)) {
                    LOGGER.info("[unlimitedspace][DH] deferring dynamic planet level [{}] until DH server world is loaded",
                            level.dimension().location());
                }
                return;
            }
            forwardToDh(level);
        } catch (Throwable t) {
            LOGGER.warn("[unlimitedspace][DH] dynamic planet level hook failed: {}", t.toString());
        }
    }

    private static void forwardToDh(ServerLevel level) {
        if (!forwardedLevels.add(level)) {
            return;
        }
        String dimensionId = level.dimension().location().toString();
        try {
            IServerLevelWrapper levelWrapper = ServerLevelWrapper_neoforge.getWrapper(level);
            LOGGER.info("[unlimitedspace][DH] forwarding runtime planet level to DH [{}]", levelWrapper.getDimensionName());
            ServerApi.INSTANCE.serverLevelLoadEvent(levelWrapper);
        } catch (Throwable t) {
            forwardedLevels.remove(level);
            LOGGER.warn("[unlimitedspace][DH] failed to forward dynamic planet level [{}] to DH: {}",
                    dimensionId, t.toString());
        }
    }

    private static final class WorldLoadListener extends DhApiWorldLoadEvent {
        @Override
        public void onWorldLoad(DhApiEventParam<EventParam> event) {
            try {
                if (pendingLevels.isEmpty() || SharedApi.tryGetDhServerWorld() == null) {
                    return;
                }
                List<ServerLevel> snapshot = new ArrayList<>(pendingLevels);
                pendingLevels.clear();
                for (ServerLevel level : snapshot) {
                    forwardToDh(level);
                }
            } catch (Throwable t) {
                LOGGER.warn("[unlimitedspace][DH] deferred planet level registration failed: {}", t.toString());
            }
        }
    }

    private static final class WorldUnloadListener extends DhApiWorldUnloadEvent {
        @Override
        public void onWorldUnload(DhApiEventParam<EventParam> event) {
            // Levels of the closed world must not be retained (identity sets hold ServerLevel refs).
            forwardedLevels.clear();
            pendingLevels.clear();
        }
    }

    private static final class PlanetLevelLoadListener extends DhApiLevelLoadEvent {
        @Override
        public void onLevelLoad(DhApiEventParam<EventParam> event) {
            try {
                if (event == null || event.value == null) {
                    return;
                }
                IDhApiLevelWrapper levelWrapper = event.value.levelWrapper;
                if (levelWrapper == null) {
                    return;
                }
                Object mcLevel = levelWrapper.getWrappedMcObject();
                if (!(mcLevel instanceof ServerLevel serverLevel)) {
                    // Client-side level wrapper: LOD generation happens on the server-side wrapper.
                    return;
                }
                ChunkGenerator chunkGenerator = serverLevel.getChunkSource().getGenerator();
                if (!(chunkGenerator instanceof PlanetChunkGenerator planetGenerator)) {
                    return;
                }
                if (planetGenerator.isGasGiant()) {
                    LOGGER.info("[unlimitedspace][DH] registering empty-surface LOD generator for gas giant [{}]",
                            levelWrapper.getDimensionName());
                }
                DhPlanetWorldGenerator generator =
                        new DhPlanetWorldGenerator(levelWrapper, serverLevel, planetGenerator);
                DhApiResult<Void> result = DhApi.worldGenOverrides.registerWorldGeneratorOverride(levelWrapper, generator);
                if (result != null && result.success) {
                    LOGGER.info("[unlimitedspace][DH] planet LOD generator registered for [{}]",
                            levelWrapper.getDimensionName());
                } else {
                    LOGGER.warn("[unlimitedspace][DH] failed to register planet LOD generator for [{}]: {}",
                            levelWrapper.getDimensionName(),
                            result == null ? "null result" : result.message);
                }
            } catch (Throwable t) {
                LOGGER.warn("[unlimitedspace][DH] planet LOD generator hook failed: {}", t.toString());
            }
        }
    }
}
