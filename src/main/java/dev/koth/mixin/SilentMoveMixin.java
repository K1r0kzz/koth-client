package dev.koth.mixin;

import dev.koth.combat.Rotation;
import dev.koth.combat.Rotations;
import dev.koth.engine.utils.AmountsUtils;
import dev.koth.engine.world.MathClampUtils;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.input.Input;
import net.minecraft.client.input.KeyboardInput;
import net.minecraft.util.PlayerInput;
import net.minecraft.util.math.Vec2f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * While {@link Rotations} turns the player silently, movement uses that yaw (see EntityMixin). The keys are turned the
 * other way to the nearest of the 8 directions, so W keeps walking where the camera looks.
 * priority 900: runs before the engine's own input changes (bots, freecam), which must have the last word.
 */
@Mixin(value = KeyboardInput.class, priority = 900)
public abstract class SilentMoveMixin extends Input {
    @Inject(method = "tick", at = @At("RETURN"))
    private void koth$keepDirection(CallbackInfo ci) {
        var player = MinecraftClient.getInstance().player;
        Rotation rotation = Rotations.current();
        if (player == null || rotation == null || player.input != (Object)this || player.hasVehicle()) return;
        if (MathClampUtils.isClampSettled()) return; // the engine turns the keys itself
        PlayerInput keys = this.playerInput;
        int strafe = (keys.left() ? 1 : 0) - (keys.right() ? 1 : 0);
        int forward = (keys.forward() ? 1 : 0) - (keys.backward() ? 1 : 0);
        if (strafe == 0 && forward == 0) return;
        int[] turned = AmountsUtils.getValues(strafe, forward, player.getYaw(), rotation.yaw);
        if (turned[0] == strafe && turned[1] == forward) return;
        this.playerInput = new PlayerInput(turned[1] > 0, turned[1] < 0, turned[0] > 0, turned[0] < 0,
            keys.jump(), keys.sneak(), keys.sprint());
        this.movementVector = new Vec2f(turned[0], turned[1]).normalize();
    }
}
