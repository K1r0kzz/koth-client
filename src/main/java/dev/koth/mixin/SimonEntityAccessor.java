package dev.koth.mixin;

import net.minecraft.block.BlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.MovementType;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Entity members chat-v4's player simulation (BlockInEntityMovementController) reaches through its wrappers. */
@Mixin(Entity.class)
public interface SimonEntityAccessor {
    /** chat-v4 Entity.U(null): inBlockState. */
    @Accessor("stateAtPos")
    void simon$setStateAtPos(BlockState state);

    /** chat-v4 stuckSpeedMultiplier. */
    @Accessor("movementMultiplier")
    Vec3d simon$getMovementMultiplier();

    @Accessor("movementMultiplier")
    void simon$setMovementMultiplier(Vec3d multiplier);

    /** chat-v4 maybeBackOffFromEdge. */
    @Invoker("adjustMovementForSneaking")
    Vec3d simon$adjustMovementForSneaking(Vec3d movement, MovementType type);

    /** chat-v4 limitPistonMovement. */
    @Invoker("adjustMovementForPiston")
    Vec3d simon$adjustMovementForPiston(Vec3d movement);

    /** chat-v4 collide. */
    @Invoker("adjustMovementForCollisions")
    Vec3d simon$adjustMovementForCollisions(Vec3d movement);

    /** chat-v4 getBlockSpeedFactor. */
    @Invoker("getVelocityMultiplier")
    float simon$getVelocityMultiplier();

    /** chat-v4 updateInWaterStateAndDoFluidPushing. */
    @Invoker("updateWaterState")
    boolean simon$updateWaterState();

    /** chat-v4 updateFluidOnEyes. */
    @Invoker("updateSubmergedInWaterState")
    void simon$updateSubmergedInWaterState();

    /** chat-v4 Entity.k(flag, value): setFlag. */
    @Invoker("setFlag")
    void simon$setFlag(int index, boolean value);
}
