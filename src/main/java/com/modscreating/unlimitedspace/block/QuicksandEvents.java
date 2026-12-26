package com.modscreating.unlimitedspace.block;

import com.modscreating.unlimitedspace.UnlimitedSpace;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/**
 * Server-side quicksand physics for mobs and the server-side copy of players.
 *
 * <p>The local player's movement is predicted on the client from real keyboard input
 * ({@link QuicksandClientEvents}); the server accepts those positions and only needs to stop the
 * server-side player copy from drifting under its own gravity while it is in the quicksand.
 */
@EventBusSubscriber(modid = UnlimitedSpace.MODID)
public final class QuicksandEvents {

    private QuicksandEvents() {}

    @SubscribeEvent
    public static void onEntityTick(EntityTickEvent.Pre event) {
        Entity entity = event.getEntity();
        if (entity.level().isClientSide) {
            return;
        }
        if (!(entity instanceof LivingEntity living)) {
            return;
        }
        if (living.isSpectator() || living.isPassenger() || living.isNoGravity()) {
            return;
        }
        if (living instanceof Player player) {
            if (player.getAbilities().flying) {
                return;
            }
            // Server player positions are driven by the client's movement packets.
            QuicksandBlock.applyPhysics(living, false, false);
            return;
        }
        if (!living.isControlledByLocalInstance()) {
            return;
        }
        boolean moving = Math.abs(living.zza) > 1.0E-3F || Math.abs(living.xxa) > 1.0E-3F;
        QuicksandBlock.applyPhysics(living, moving, false);
    }

    @SubscribeEvent
    public static void onLivingJump(LivingEvent.LivingJumpEvent event) {
        LivingEntity living = event.getEntity();
        if (living.level().isClientSide || living instanceof Player) {
            return;
        }
        if (!QuicksandBlock.isInQuicksand(living)) {
            return;
        }
        // Mobs cannot hop out of the quicksand.
        Vec3 motion = living.getDeltaMovement();
        living.setDeltaMovement(motion.x, 0.0, motion.z);
    }
}
