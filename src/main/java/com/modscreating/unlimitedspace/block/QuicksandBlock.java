package com.modscreating.unlimitedspace.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.EntityCollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Quicksand: a powder-snow-like hazard with a stricter sinking / escape rule.
 *
 * <ul>
 *   <li>Living entities have no collision with the block, so they can sink into it instead of
 *       standing on it. Everything else (items, falling blocks, boats, ...) still rests on the
 *       full cube.</li>
 *   <li>An entity sinks <b>only while it is trying to move</b> (walking). A motionless entity is
 *       held at its current depth: it is neither pulled down by gravity nor pushed up.</li>
 *   <li>The only way out is holding <b>Shift + Space</b> together, which climbs the entity up and
 *       sets it down on the surface (powder-snow-style escape).</li>
 *   <li>No fall damage and no suffocation damage.</li>
 * </ul>
 *
 * <p>The vertical motion is driven once per tick from {@link QuicksandEvents} (server: mobs and
 * the server-side player copy) and {@link QuicksandClientEvents} (client: the local player, using
 * the real keyboard input). This class only provides the collision shape, the wading drag and the
 * shared {@link #applyPhysics} routine.
 */
public class QuicksandBlock extends Block {

    public static final MapCodec<QuicksandBlock> CODEC = simpleCodec(QuicksandBlock::new);

    /** Downward movement (blocks/tick) while the entity is trying to walk. */
    public static final double SINK_SPEED = 0.10;

    /** Upward movement (blocks/tick) while the entity holds Shift + Space. */
    public static final double ESCAPE_SPEED = 0.22;

    /** Horizontal movement multiplier while an entity is inside the quicksand. */
    private static final double INSIDE_DRAG = 0.65;

    /** Vertical velocity below which an entity entering the block is considered to have fallen in. */
    private static final double FALL_SNAP_VELOCITY = -0.25;

    /** Fall distance above which a falling entity lands on the surface cushion instead of plunging in. */
    private static final float LANDING_FALL_DISTANCE = 2.5F;

    /** Tolerance for "feet are resting on the top face" of a quicksand block. */
    private static final double SURFACE_TOLERANCE = 0.05;

    public QuicksandBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    // ------------------------------------------------------------------ collision / rendering

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos,
                                           CollisionContext context) {
        if (context instanceof EntityCollisionContext entityContext
                && entityContext.getEntity() instanceof LivingEntity) {
            // Living entities never collide with quicksand: they can always enter it. The soft
            // landing / sinking / holding is done by applyPhysics (see entityInside), so the
            // block can never turn into a solid floor that the entity stands on.
            return Shapes.empty();
        }
        return super.getCollisionShape(state, level, pos, context);
    }

    @Override
    protected VoxelShape getOcclusionShape(BlockState state, BlockGetter level, BlockPos pos) {
        return Shapes.empty();
    }

    @Override
    protected VoxelShape getVisualShape(BlockState state, BlockGetter level, BlockPos pos,
                                        CollisionContext context) {
        return Shapes.empty();
    }

    // ------------------------------------------------------------------ behaviour

    @Override
    public void fallOn(Level level, BlockState state, BlockPos pos, Entity entity, float fallDistance) {
        // Quicksand cushions every fall: no fall damage.
    }

    @Override
    protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
        if (!(entity instanceof LivingEntity living)) {
            return;
        }
        // Only the block the entity's feet are actually in applies the wading drag; brushing
        // against a quicksand wall must not slow the entity down.
        if (!isFeetBlock(living, pos)) {
            return;
        }
        // makeStuckInBlock also resets the fall distance, so sinking to the bottom can never hurt.
        living.makeStuckInBlock(state, new Vec3(INSIDE_DRAG, 1.0, INSIDE_DRAG));
        // Per-tick physics. entityInside is the one vanilla hook that is guaranteed to run every
        // tick on both sides while the entity's box overlaps the quicksand, so the sink / hold /
        // Shift+Space climb behaviour never depends on a separate event registration.
        if (level.isClientSide) {
            QuicksandClientInput.tick(living);
        } else if (living instanceof Player player) {
            // Server copy of a player: the client owns the movement, so only stop gravity drift.
            applyPhysics(player, false, false);
        } else {
            applyPhysics(living, Math.abs(living.zza) > 1.0E-3F || Math.abs(living.xxa) > 1.0E-3F, false);
        }
    }

    // ------------------------------------------------------------------ per-tick physics

    /**
     * Applies one tick of quicksand physics to a living entity. Called before the entity moves.
     *
     * @param moving   true when the entity is actively trying to walk this tick
     * @param escaping true when the player holds Shift + Space together
     */
    public static void applyPhysics(LivingEntity entity, boolean moving, boolean escaping) {
        Level level = entity.level();
        double x = entity.getX();
        double y = entity.getY();
        double z = entity.getZ();
        BlockPos feetPos = BlockPos.containing(x, y + 1.0E-4, z);
        boolean inside = level.getBlockState(feetPos).getBlock() instanceof QuicksandBlock;
        boolean onSurface = !inside && isRestingOnSurface(level, x, y, z);
        if (!inside && !onSurface) {
            return;
        }

        Vec3 motion = entity.getDeltaMovement();
        entity.resetFallDistance();

        if (escaping) {
            if (onSurface) {
                // Already out: stay on the surface instead of sinking again.
                entity.setDeltaMovement(motion.x, 0.0, motion.z);
                return;
            }
            double top = columnTop(level, feetPos).getY() + 1.0;
            // Climb by moving the entity directly: quicksand has no collision, so a plain
            // position step is exact and cannot be cancelled by the gravity pass that runs after
            // the block collision inside Entity.move.
            double nextY = Math.min(top, y + ESCAPE_SPEED);
            entity.setPos(x, nextY, z);
            entity.setDeltaMovement(motion.x, 0.0, motion.z);
            return;
        }

        if (inside && !moving && motion.y < FALL_SNAP_VELOCITY) {
            // Landed from a fall: settle on the top of the quicksand column instead of sinking.
            double top = columnTop(level, feetPos).getY() + 1.0;
            entity.setPos(x, top, z);
            entity.setDeltaMovement(motion.x, 0.0, motion.z);
            return;
        }

        if (moving) {
            entity.setDeltaMovement(motion.x, -SINK_SPEED, motion.z);
        } else {
            // Motionless: hold the current depth exactly (no gravity pull, no sinking).
            entity.setDeltaMovement(motion.x, 0.0, motion.z);
        }
    }

    /** True when the entity's feet are inside a quicksand block or resting on its top face. */
    public static boolean isInQuicksand(Entity entity) {
        Level level = entity.level();
        double x = entity.getX();
        double y = entity.getY();
        double z = entity.getZ();
        if (level.getBlockState(BlockPos.containing(x, y + 1.0E-4, z)).getBlock() instanceof QuicksandBlock) {
            return true;
        }
        return isRestingOnSurface(level, x, y, z);
    }

    private static boolean isRestingOnSurface(Level level, double x, double y, double z) {
        BlockPos belowPos = BlockPos.containing(x, y - SURFACE_TOLERANCE, z);
        if (!(level.getBlockState(belowPos).getBlock() instanceof QuicksandBlock)) {
            return false;
        }
        double top = belowPos.getY() + 1.0;
        return y >= top - 1.0E-3 && y <= top + SURFACE_TOLERANCE;
    }

    private static boolean isFeetBlock(Entity entity, BlockPos pos) {
        double x = entity.getX();
        double y = entity.getY();
        double z = entity.getZ();
        return BlockPos.containing(x, y + 1.0E-4, z).equals(pos)
                || BlockPos.containing(x, y - SURFACE_TOLERANCE, z).equals(pos);
    }

    /** Top-most quicksand block of the contiguous column starting at {@code pos}. */
    private static BlockPos columnTop(Level level, BlockPos pos) {
        BlockPos top = pos;
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (int i = 0; i < 384; i++) {
            cursor.set(top.getX(), top.getY() + 1, top.getZ());
            if (!(level.getBlockState(cursor).getBlock() instanceof QuicksandBlock)) {
                break;
            }
            top = cursor.immutable();
        }
        return top;
    }
}
