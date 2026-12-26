package com.modscreating.unlimitedspace.client;

import com.modscreating.unlimitedspace.UnlimitedSpace;
import com.modscreating.unlimitedspace.client.effect.StarSurfaceEffects;
import com.modscreating.unlimitedspace.client.effect.UnlimitedSpaceOrbitEffects;
import com.modscreating.unlimitedspace.client.effect.UnlimitedSpaceSurfaceEffects;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterDimensionSpecialEffectsEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;

/**
 * Client mod-bus hooks (R12). Registers the procedural {@link
 * net.minecraft.client.renderer.DimensionSpecialEffects} implementations for the
 * US dimension-type effects keys, which the dimension-type datapacks reference.
 *
 * <p>Each effect instance resolves the destination body per-frame from the level's
 * own dimension key + world seed, so a single registration serves all procedural
 * planets, moons, asteroid fields and the legacy space dimension.
 */
@EventBusSubscriber(modid = UnlimitedSpace.MODID,
        bus = EventBusSubscriber.Bus.MOD,
        value = Dist.CLIENT)
public final class UnlimitedSpaceClient {

    private UnlimitedSpaceClient() {
    }

    @SubscribeEvent
    public static void onRegisterDimensionSpecialEffects(RegisterDimensionSpecialEffectsEvent event) {
        event.register(location("planet_orbit"), new UnlimitedSpaceOrbitEffects());
        event.register(location("planet_surface"), new UnlimitedSpaceSurfaceEffects());
        event.register(location("asteroid_field"), new UnlimitedSpaceOrbitEffects());
        event.register(location("space"), new UnlimitedSpaceOrbitEffects());
        event.register(location("star_surface"), new StarSurfaceEffects());
    }

    /**
     * DEV-ONLY helper key: hold C to zoom the camera (see {@link DevZoom}). Not a gameplay
     * feature of the mod; the binding lives under its own dev category so it is easy to spot.
     */
    @SubscribeEvent
    public static void onRegisterKeyMappings(RegisterKeyMappingsEvent event) {
        KeyMapping zoom = new KeyMapping("key.unlimitedspace.dev_zoom",
                InputConstants.Type.KEYSYM, DevZoom.KEY_CODE, "key.categories.unlimitedspace");
        event.register(zoom);
        DevZoom.registerKey(zoom);
    }

    private static ResourceLocation location(String path) {
        return ResourceLocation.fromNamespaceAndPath(UnlimitedSpace.MODID, path);
    }

    /** Absolute effects key for a star surface — referenced by the star-surface dimension type. */
    public static ResourceLocation starSurfaceEffectKey() {
        return location("star_surface");
    }

    /** True if {@code effects} routes to the dedicated star-surface sky (never a normal planet sky). */
    public static boolean isStarSurfaceEffects(ResourceLocation effects) {
        return starSurfaceEffectKey().equals(effects);
    }

    /** True if {@code effects} routes to the shared planet/moon/star orbital (black-space) sky. */
    public static boolean isOrbitEffects(ResourceLocation effects) {
        return location("planet_orbit").equals(effects)
                || location("space").equals(effects)
                || location("asteroid_field").equals(effects);
    }
}