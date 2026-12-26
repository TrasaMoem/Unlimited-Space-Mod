package com.modscreating.unlimitedspace.client;

import com.modscreating.unlimitedspace.UnlimitedSpace;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ViewportEvent;
import org.lwjgl.glfw.GLFW;

/**
 * DEV-ONLY visual helper: hold <b>C</b> to zoom the camera (like OptiFine zoom) so the planet
 * worldgen can be inspected from the air without flying closer.
 *
 * <p>This is <b>not</b> a gameplay feature of Unlimited Space: it exists only so the worldgen
 * passes can be reviewed in the dev client (together with the dev-only Distant Horizons jar in
 * {@code devmods/}). Remove this class, the key mapping registration in
 * {@link UnlimitedSpaceClient} and the {@code localRuntime} line in {@code build.gradle} to drop
 * it entirely.
 *
 * <p>Feel: zoom-in is quick but eased (time-based exponential smoothing, ~0.07 s to 90 %), zoom-out
 * is slightly slower (~0.12 s) so releasing the key does not snap; while zoomed, the camera turn
 * speed is scaled by the zoom factor, the way OptiFine zoom does, so aiming stays controllable.
 */
@EventBusSubscriber(modid = UnlimitedSpace.MODID, value = Dist.CLIENT)
public final class DevZoom {

    /** Default key: C. */
    public static final int KEY_CODE = GLFW.GLFW_KEY_C;

    /** Zoomed FOV multiplier: 0.25 = 4x magnification. */
    private static final float ZOOM_FACTOR = 0.25F;

    /** Time constant (seconds) to reach the target zoom when pressing / releasing the key. */
    private static final float TAU_IN = 0.032F;
    private static final float TAU_OUT = 0.055F;

    private static KeyMapping zoomKey;
    private static float current = 1.0F;
    private static long lastFrameNanos = 0L;

    // Camera-turn scaling while zoomed: track the raw (unscaled) angles and accumulate the scaled
    // ones, so the view stays where the player aimed instead of drifting.
    private static boolean tracking;
    private static float lastRawYaw;
    private static float lastRawPitch;
    private static float appliedYaw;
    private static float appliedPitch;

    private DevZoom() {}

    /** Called from the mod-bus key mapping registration. */
    public static void registerKey(KeyMapping mapping) {
        zoomKey = mapping;
    }

    public static KeyMapping keyMapping() {
        return zoomKey;
    }

    private static float stepZoom(boolean held) {
        long now = System.nanoTime();
        float dt = lastFrameNanos == 0L ? 1.0F / 60.0F : (now - lastFrameNanos) / 1.0e9F;
        lastFrameNanos = now;
        dt = Mth.clamp(dt, 0.001F, 0.1F);
        float target = held ? ZOOM_FACTOR : 1.0F;
        float tau = held ? TAU_IN : TAU_OUT;
        float alpha = 1.0F - (float) Math.exp(-dt / tau);
        current += (target - current) * alpha;
        if (Math.abs(current - target) < 0.002F) {
            current = target;
        }
        return current;
    }

    @SubscribeEvent
    public static void onComputeFov(ViewportEvent.ComputeFov event) {
        if (zoomKey == null) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        boolean held = mc.screen == null && zoomKey.isDown();
        float z = stepZoom(held);
        if (z < 0.999F) {
            event.setFOV(event.getFOV() * z);
        }
    }

    @SubscribeEvent
    public static void onCameraAngles(ViewportEvent.ComputeCameraAngles event) {
        float rawYaw = event.getYaw();
        float rawPitch = event.getPitch();
        if (!tracking) {
            tracking = true;
            lastRawYaw = rawYaw;
            lastRawPitch = rawPitch;
            appliedYaw = rawYaw;
            appliedPitch = rawPitch;
            return;
        }
        float dy = Mth.wrapDegrees(rawYaw - lastRawYaw);
        float dp = rawPitch - lastRawPitch;
        lastRawYaw = rawYaw;
        lastRawPitch = rawPitch;
        if (current >= 0.999F) {
            appliedYaw = rawYaw;
            appliedPitch = rawPitch;
            return;
        }
        // Same fraction of the turn the FOV keeps: zoomed 4x, turning is 4x slower.
        appliedYaw += dy * current;
        appliedPitch = Mth.clamp(appliedPitch + dp * current, -90.0F, 90.0F);
        event.setYaw(appliedYaw);
        event.setPitch(appliedPitch);
    }
}
