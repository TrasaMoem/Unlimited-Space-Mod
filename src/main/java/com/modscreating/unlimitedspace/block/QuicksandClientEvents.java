package com.modscreating.unlimitedspace.block;

import com.modscreating.unlimitedspace.UnlimitedSpace;
import net.minecraft.client.player.Input;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/**
 * Client-side quicksand physics for the local player, driven by the real keyboard input so the
 * sink / hold / climb prediction is exact:
 *
 * <ul>
 *   <li>holding a movement key while in the quicksand sinks the player;</li>
 *   <li>no movement key (or no input at all) holds the player at the current depth;</li>
 *   <li>holding Shift + Space together climbs out onto the surface;</li>
 *   <li>a plain jump (Space without Shift) is suppressed while in the quicksand.</li>
 * </ul>
 */
@EventBusSubscriber(modid = UnlimitedSpace.MODID, value = Dist.CLIENT)
public final class QuicksandClientEvents {

    private QuicksandClientEvents() {}

    @SubscribeEvent
    public static void onEntityTick(EntityTickEvent.Pre event) {
        if (!(event.getEntity() instanceof LocalPlayer player)) {
            return;
        }
        Input input = player.input;
        if (input == null) {
            return;
        }
        if (player.isSpectator() || player.getAbilities().flying) {
            return;
        }
        boolean moving = Math.abs(input.leftImpulse) > 1.0E-3F || Math.abs(input.forwardImpulse) > 1.0E-3F;
        boolean escaping = input.shiftKeyDown && input.jumping;
        QuicksandBlock.applyPhysics(player, moving, escaping);
    }

    @SubscribeEvent
    public static void onLivingJump(LivingEvent.LivingJumpEvent event) {
        if (!(event.getEntity() instanceof LocalPlayer player)) {
            return;
        }
        Input input = player.input;
        if (input == null) {
            return;
        }
        if (!QuicksandBlock.isInQuicksand(player)) {
            return;
        }
        if (input.shiftKeyDown && input.jumping) {
            // Shift + Space is the allowed climb; the tick handler drives the ascent.
            return;
        }
        // Space alone must not let the player hop out of the quicksand.
        Vec3 motion = player.getDeltaMovement();
        player.setDeltaMovement(motion.x, 0.0, motion.z);
    }
}
