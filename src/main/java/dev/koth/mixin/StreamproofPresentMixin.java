package dev.koth.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.koth.hud.KothCapture;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Streamproof: the game window presents the public frame; the private one goes to the capture-proof overlay. */
@Mixin(MinecraftClient.class)
abstract class StreamproofPresentMixin {
    @WrapOperation(method = "render", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/gl/Framebuffer;blitToScreen()V"))
    private void koth$presentStreamproof(Framebuffer framebuffer, Operation<Void> original) {
        if (!KothCapture.present(framebuffer)) original.call(framebuffer);
    }
}
