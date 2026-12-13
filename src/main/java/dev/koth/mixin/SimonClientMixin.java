package dev.koth.mixin;

import dev.koth.simon.rotation.RotationManager;
import net.minecraft.client.MinecraftClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** chat-v4 EventRightClickMouse / EventSendClickBlockToController (HIGHEST): the managed mouse-over first. */
@Mixin(value = MinecraftClient.class, priority = 900)
public class SimonClientMixin {
    @Inject(method = "doItemUse", at = @At("HEAD"))
    private void simon$rightClickMouse(CallbackInfo ci) {
        RotationManager.INSTANCE.onRightClickMouse();
    }

    @Inject(method = "handleBlockBreaking", at = @At("HEAD"))
    private void simon$sendClickBlockToController(boolean breaking, CallbackInfo ci) {
        RotationManager.INSTANCE.onSendClickBlockToController();
    }
}
