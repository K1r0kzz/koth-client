package dev.koth.mixin;

import net.minecraft.client.network.ClientPlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** chat-v4 EntityPlayerSP lastReportedYaw / lastReportedPitch (Yarn lastYawClient / lastPitchClient). */
@Mixin(ClientPlayerEntity.class)
public interface SimonClientPlayerAccessor {
    @Accessor("lastYawClient")
    float simon$getLastYawClient();

    @Accessor("lastPitchClient")
    float simon$getLastPitchClient();

    /** chat-v4 EntityPlayerSP sprintToggleTimer (Yarn ticksLeftToDoubleTapSprint). */
    @Accessor("ticksLeftToDoubleTapSprint")
    int simon$getTicksLeftToDoubleTapSprint();
}
