package dev.koth.mixin;

import net.minecraft.entity.player.PlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

/** PlayerEntity members chat-v4's player simulation reaches through its wrappers. */
@Mixin(PlayerEntity.class)
public interface SimonPlayerEntityAccessor {
    /** chat-v4 wasUnderwater. */
    @Accessor("isSubmergedInWater")
    boolean simon$isSubmergedInWater();

    /** chat-v4 updateIsUnderwater. */
    @Invoker("updateWaterSubmersionState")
    boolean simon$updateWaterSubmersionState();

    /** chat-v4 updatePlayerPose. */
    @Invoker("updatePose")
    void simon$updatePose();
}
