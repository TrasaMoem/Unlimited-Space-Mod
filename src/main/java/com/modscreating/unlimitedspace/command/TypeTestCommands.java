package com.modscreating.unlimitedspace.command;

import com.modscreating.unlimitedspace.UnlimitedSpace;
import com.modscreating.unlimitedspace.config.GalaxyConfig;
import com.modscreating.unlimitedspace.core.galaxy.Galaxy;
import com.modscreating.unlimitedspace.core.nav.PlanetTypeLocator;
import com.modscreating.unlimitedspace.core.planets.PlanetSurface;
import com.modscreating.unlimitedspace.core.planets.PlanetType;
import com.modscreating.unlimitedspace.nav.AdminNav;
import com.modscreating.unlimitedspace.nav.NavResult;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.util.Arrays;
import java.util.Locale;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * Fast world-generation test helper: {@code /usp typetest <type>} (and
 * {@code /unlimitedspace typetest <type>}) teleports the player to a NEW RANDOM planet of the
 * requested {@link PlanetType} on every call (visited planets are tracked per session/type and
 * the visited set resets once exhausted).
 */
@EventBusSubscriber(modid = UnlimitedSpace.MODID)
public final class TypeTestCommands {

    private static final Logger LOGGER = LogManager.getLogger();

    /** Chunks generated at most when looking for a landing column: a 3x3 grid around origin. */
    private static final int MAX_LANDING_CHUNKS = 9;
    /** Chunk offsets (cx, cz) tried in order; the origin chunk first, then the ring around it. */
    private static final int[] LANDING_CHUNK_OFFSETS = {
            0, 0, 1, 0, -1, 0, 0, 1, 0, -1, 1, 1, -1, 1, 1, -1, -1, -1};

    private static final SuggestionProvider<CommandSourceStack> TYPE_SUGGESTIONS =
            (ctx, builder) -> SharedSuggestionProvider.suggest(
                    Arrays.stream(PlanetType.values())
                            .map(t -> t.name().toLowerCase(Locale.ROOT))
                            .collect(Collectors.toList()),
                    builder);

    private TypeTestCommands() {}

    @SubscribeEvent
    public static void register(RegisterCommandsEvent event) {
        CommandDispatcher<CommandSourceStack> dispatcher = event.getDispatcher();
        dispatcher.register(Commands.literal("usp")
                .requires(s -> s.hasPermission(2))
                .then(typetestNode()));
        dispatcher.register(Commands.literal("unlimitedspace")
                .requires(s -> s.hasPermission(2))
                .then(typetestNode()));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> typetestNode() {
        return Commands.literal("typetest")
                .requires(s -> s.hasPermission(2))
                .then(Commands.argument("type", StringArgumentType.word())
                        .suggests(TYPE_SUGGESTIONS)
                        .executes(ctx -> runTypeTest(ctx.getSource(),
                                StringArgumentType.getString(ctx, "type"))));
    }

    /** Case-insensitive type lookup; underscores/hyphens/spaces are ignored ("gas_giant" == "gasgiant"). */
    private static PlanetType parseType(String raw) {
        if (raw == null) {
            return null;
        }
        String norm = normalize(raw);
        for (PlanetType type : PlanetType.values()) {
            if (normalize(type.name()).equals(norm)) {
                return type;
            }
        }
        return null;
    }

    private static String normalize(String s) {
        return s.trim().toLowerCase(Locale.ROOT).replace("_", "").replace("-", "").replace(" ", "");
    }

    private static String validTypeNames() {
        return Arrays.stream(PlanetType.values())
                .map(t -> t.name().toLowerCase(Locale.ROOT))
                .collect(Collectors.joining(", "));
    }

    private static int runTypeTest(CommandSourceStack src, String rawType) {
        PlanetType type = parseType(rawType);
        if (type == null) {
            send(src, "[usp] Unknown planet type '" + rawType + "'. Valid types: " + validTypeNames());
            return 0;
        }
        if (type == PlanetType.GAS_GIANT) {
            // A gas giant has no solid surface: NEVER scan, create a world or teleport for it.
            LOGGER.info("[usp] typetest {} refused: gas giants have no solid surface", type);
            send(src, "Cannot land on a gas giant.");
            return 0;
        }
        if (!(src.getEntity() instanceof ServerPlayer player)) {
            send(src, "[usp] typetest must be run by a player.");
            return 0;
        }
        try {
            long worldSeed = src.getServer().overworld().getSeed();
            Galaxy galaxy = Galaxy.from(worldSeed, GalaxyConfig.parameters());
            Optional<PlanetTypeLocator.PlanetRef> next = PlanetTypeLocator.next(galaxy, type);
            if (next.isEmpty()) {
                send(src, "[usp] No " + type.name() + " planet found in the scanned range.");
                return 0;
            }
            PlanetTypeLocator.PlanetRef ref = next.get();
            NavResult nav = AdminNav.resolveAndMap(galaxy, ref.systemIndex(), ref.objectIndex(), 0);
            if (nav.isError()) {
                send(src, nav.message());
                return 0;
            }
            PlanetSurface surface = nav.resolved() != null && nav.resolved().planet() != null
                    ? nav.resolved().planet().properties().surface() : null;
            nav = AdminNav.ensureSurface(src.getServer(), nav);
            if (nav.isError()) {
                send(src, nav.message());
                return 0;
            }
            if (nav.resourceLocation() == null) {
                send(src, "[usp] No destination world bound for " + ref.planetId());
                return 0;
            }
            ResourceKey<Level> key = ResourceKey.create(Registries.DIMENSION, nav.resourceLocation());
            ServerLevel level = src.getServer().getLevel(key);
            if (level == null) {
                send(src, "[usp] Destination level not loaded for " + ref.planetId());
                return 0;
            }
            int[] spot = findLandingSpot(level, surface);
            int x = spot[0];
            int y = spot[1];
            int z = spot[2];
            player.teleportTo(level, x + 0.5, y, z + 0.5, player.getYRot(), player.getXRot());
            String msg = "[usp] Teleported to " + type.name() + " " + ref.planetId()
                    + " (system " + ref.systemIndex() + ", object " + ref.objectIndex() + ") at "
                    + x + ", " + y + ", " + z;
            send(src, msg);
            LOGGER.info(msg);
            return 1;
        } catch (Throwable t) {
            LOGGER.warn("[usp] typetest failed for type={}", type, t);
            send(src, "[usp] typetest failed: " + t);
            return 0;
        }
    }

    /**
     * Landing spot search that generates at most {@value #MAX_LANDING_CHUNKS} chunks: the origin
     * chunk plus up to four neighbours. Every probe inside a chunk reads the already generated
     * heightmap, so the search itself costs almost nothing — the old version probed a spiral of
     * up to 40 different chunks and forced each one to generate, which stalled the server for a
     * minute on every {@code /usp typetest}.
     */
    private static int[] findLandingSpot(ServerLevel level, PlanetSurface surface) {
        boolean wantWater = surface == PlanetSurface.OCEANIC;
        int seaLevel = level.getSeaLevel();
        int minBuildHeight = level.getMinBuildHeight();
        int[] fallback = null;
        for (int c = 0; c < MAX_LANDING_CHUNKS; c++) {
            int cx = LANDING_CHUNK_OFFSETS[c * 2];
            int cz = LANDING_CHUNK_OFFSETS[c * 2 + 1];
            level.getChunk(cx, cz);
            int minX = cx << 4;
            int minZ = cz << 4;
            // Deterministic 4x4 grid of probe columns inside the chunk (16 probes, cheap).
            for (int k = 0; k < 16; k++) {
                int x = minX + ((k & 3) * 5 + 1);
                int z = minZ + ((k >> 2) * 5 + 1);
                int h = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
                BlockPos top = new BlockPos(x, h - 1, z);
                BlockState state = h > minBuildHeight + 1 ? level.getBlockState(top) : null;
                if (state == null || state.isAir()) {
                    // Heightmap stale (features write blocks without refreshing it) or empty:
                    // scan the generated column from the build ceiling down.
                    int scanY = topNonAirY(level, x, z);
                    if (scanY <= minBuildHeight) {
                        continue;
                    }
                    h = scanY + 1;
                    top = new BlockPos(x, scanY, z);
                    state = level.getBlockState(top);
                }
                // The fallback must never be a fluid column on a land world: landing in the
                // middle of an ocean at (0,0) was what put the player under water on some Rocky
                // worlds. Only a non-fluid column can become the fallback.
                if (!state.isAir() && state.getFluidState().isEmpty() && fallback == null) {
                    fallback = new int[]{x, h, z};
                }
                if (wantWater) {
                    if (state.getFluidState().is(Fluids.WATER) && state.getFluidState().isSource()) {
                        return new int[]{x, h, z};
                    }
                } else {
                    boolean solidNonFluid = !state.isAir()
                            && state.getFluidState().isEmpty()
                            && state.isSolidRender(level, top);
                    if (solidNonFluid && h > seaLevel) {
                        return new int[]{x, h, z};
                    }
                }
            }
        }
        if (fallback != null) {
            return fallback;
        }
        // Last resort: stand on the top non-air block of the (already generated) origin chunk.
        int scanY = topNonAirY(level, 0, 0);
        int h = scanY > minBuildHeight ? scanY + 1 : seaLevel + 1;
        return new int[]{0, h, 0};
    }

    /** Highest non-air block y in the (already generated) column, or minBuildHeight - 1 if empty. */
    private static int topNonAirY(ServerLevel level, int x, int z) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int y = level.getMaxBuildHeight() - 1; y >= level.getMinBuildHeight(); y--) {
            if (!level.getBlockState(pos.set(x, y, z)).isAir()) {
                return y;
            }
        }
        return level.getMinBuildHeight() - 1;
    }

    private static void send(CommandSourceStack src, String msg) {
        src.sendSuccess(() -> Component.literal(msg), true);
    }
}
