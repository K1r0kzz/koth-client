package dev.koth.mixin;

import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

/** LivingEntity members chat-v4's player simulation reaches through its wrappers. */
@Mixin(LivingEntity.class)
public interface SimonLivingEntityAccessor {
    /** chat-v4 jumpTicks. */
    @Accessor("jumpingCooldown")
    int simon$getJumpingCooldown();

    @Accessor("jumpingCooldown")
    void simon$setJumpingCooldown(int ticks);

    /** chat-v4 getFrictionInfluencedSpeed. */
    @Invoker("getMovementSpeed")
    float simon$getMovementSpeed(float slipperiness);

    /** chat-v4 handleOnClimbable. */
    @Invoker("applyClimbingSpeed")
    Vec3d simon$applyClimbingSpeed(Vec3d motion);

    /** chat-v4 getWaterSlowDown. */
    @Invoker("getBaseWaterMovementSpeedMultiplier")
    float simon$getBaseWaterMovementSpeedMultiplier();

    @Invoker("isImmobile")
    boolean simon$isImmobile();

    /** chat-v4 removeFrost. */
    @Invoker("removePowderSnowSlow")
    void simon$removePowderSnowSlow();

    /** chat-v4 tryAddFrost. */
    @Invoker("addPowderSnowSlowIfNeeded")
    void simon$addPowderSnowSlowIfNeeded();

    /** chat-v4 doPush. */
    @Invoker("pushAway")
    void simon$pushAway(Entity entity);

    /** chat-v4 getFlyingSpeed. */
    @Invoker("getOffGroundSpeed")
    float simon$getOffGroundSpeed();

    /** chat-v4 getEffectiveGravity. */
    @Invoker("getEffectiveGravity")
    double simon$getEffectiveGravity();
}
