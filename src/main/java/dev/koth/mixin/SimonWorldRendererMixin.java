package dev.koth.mixin;

import dev.koth.simon.rotation.RotationManager;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.WorldRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * chat-v4 1.21.10+: EventPreRenderWorldPass / EventPostRenderWorldPass around LevelRenderer.extractVisibleEntities
 * (Yarn WorldRenderer.fillEntityRenderStates), with the local player.
 */
@Mixin(WorldRenderer.class)
public class SimonWorldRendererMixin {
    @Inject(method = "fillEntityRenderStates", at = @At("HEAD"))
    private void simon$preRenderWorldPass(CallbackInfo ci) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player != null) RotationManager.INSTANCE.onPreRenderWorldPass(mc.player);
    }

    @Inject(method = "fillEntityRenderStates", at = @At("RETURN"))
    private void simon$postRenderWorldPass(CallbackInfo ci) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player != null) RotationManager.INSTANCE.onPostRenderWorldPass(mc.player);
    }
}
