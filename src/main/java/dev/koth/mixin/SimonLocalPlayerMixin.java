package dev.koth.mixin;

import dev.koth.simon.rotation.RotationManager;
import net.minecraft.client.network.ClientPlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** chat-v4 EventPreLocalPlayerTick / EventPostLocalPlayerTick: entry and exit of onLivingUpdate (Yarn tickMovement). */
@Mixin(ClientPlayerEntity.class)
public class SimonLocalPlayerMixin {
    @Inject(method = "tickMovement", at = @At("HEAD"))
    private void simon$preLocalPlayerTick(CallbackInfo ci) {
        RotationManager.INSTANCE.onPreLocalPlayerTick((ClientPlayerEntity)(Object)this);
    }

    @Inject(method = "tickMovement", at = @At("RETURN"))
    private void simon$postLocalPlayerTick(CallbackInfo ci) {
        RotationManager.INSTANCE.onPostLocalPlayerTick((ClientPlayerEntity)(Object)this);
    }
}
