package com.modscreating.unlimitedspace.block;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

/**
 * Client-only bridge between the real keyboard state and {@link QuicksandBlock#applyPhysics}.
 *
 * <p>The quicksand physics is driven from {@link QuicksandBlock#entityInside}, which is the one
 * vanilla hook that is guaranteed to run every tick on both sides while an entity overlaps the
 * block. This class is only touched when {@code level.isClientSide} is true.
 */
@OnlyIn(Dist.CLIENT)
final class QuicksandClientInput {

    private QuicksandClientInput() {}

    /** True when the local player is holding a movement key (or a non-player mob is walking). */
    static boolean isMoving(LivingEntity living) {
        if (living instanceof LocalPlayer player) {
            if (player.input != null && (Math.abs(player.input.leftImpulse) > 1.0E-3F
                    || Math.abs(player.input.forwardImpulse) > 1.0E-3F)) {
                return true;
            }
            Minecraft mc = Minecraft.getInstance();
            return mc.options.keyUp.isDown() || mc.options.keyDown.isDown()
                    || mc.options.keyLeft.isDown() || mc.options.keyRight.isDown();
        }
        return Math.abs(living.zza) > 1.0E-3F || Math.abs(living.xxa) > 1.0E-3F;
    }

    /** True when the local player holds Shift + Space together (the only way out). */
    static boolean isEscaping(LivingEntity living) {
        if (!(living instanceof LocalPlayer player)) {
            return false;
        }
        if (player.input != null && player.input.shiftKeyDown && player.input.jumping) {
            return true;
        }
        Minecraft mc = Minecraft.getInstance();
        return mc.options.keyShift.isDown() && mc.options.keyJump.isDown();
    }

    /** One tick of client-side quicksand physics for the local player / client-side mobs. */
    static void tick(LivingEntity living) {
        QuicksandBlock.applyPhysics(living, isMoving(living), isEscaping(living));
    }
}
