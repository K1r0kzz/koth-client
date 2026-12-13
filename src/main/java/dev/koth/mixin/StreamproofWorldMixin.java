package dev.koth.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import dev.koth.hud.KothCapture;
import net.minecraft.client.render.DefaultFramebufferSet;
import net.minecraft.client.render.FrameGraphBuilder;
import net.minecraft.client.render.WorldRenderer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Streamproof › hide visuals: a frame-graph pass right before the late debug pass, so it runs after every vanilla
 * pass (terrain, entities, water, particles, clouds, weather, transparency) and before the engine's tracer pass,
 * debug gizmos and the visuals drawn after the graph. It keeps a copy of that clean world for the capture.
 */
@Mixin(WorldRenderer.class)
abstract class StreamproofWorldMixin {
    @Shadow @Final private DefaultFramebufferSet framebufferSet;

    @Inject(method = "render", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/render/WorldRenderer;renderLateDebug(Lnet/minecraft/client/render/FrameGraphBuilder;Lnet/minecraft/client/render/state/CameraRenderState;Lcom/mojang/blaze3d/buffers/GpuBufferSlice;Lorg/joml/Matrix4f;)V"))
    private void koth$cleanWorldPass(CallbackInfo callback, @Local FrameGraphBuilder builder) {
        if (!KothCapture.wantsCleanWorld()) return;
        var pass = builder.createPass("koth_streamproof_clean");
        framebufferSet.mainFramebuffer = pass.transfer(framebufferSet.mainFramebuffer);
        pass.setRenderer(KothCapture::saveCleanWorld);
    }
}
