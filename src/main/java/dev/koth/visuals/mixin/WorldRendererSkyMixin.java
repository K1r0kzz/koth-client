package dev.koth.visuals.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.systems.RenderSystem;
import dev.koth.visuals.render.sky.SkyRenderer;
import net.minecraft.client.render.FramePass;
import net.minecraft.client.render.WorldRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin({WorldRenderer.class})
public abstract class WorldRendererSkyMixin {
   @WrapOperation(
      method = {"renderSky(Lnet/minecraft/client/render/FrameGraphBuilder;Lnet/minecraft/client/render/Camera;Lcom/mojang/blaze3d/buffers/GpuBufferSlice;)V"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/render/FramePass;setRenderer(Ljava/lang/Runnable;)V"
      )}
   )
   private void kothv$skyPass(FramePass framePass, Runnable runnable, Operation<Void> operation, @Local(argsOnly = true) GpuBufferSlice shaderFog) {
      operation.call(new Object[]{framePass, (Runnable)() -> {
         RenderSystem.setShaderFog(shaderFog);
         if (!SkyRenderer.replaceVanilla()) {
            runnable.run();
            SkyRenderer.drawOverVanilla();
         }
      }});
   }
}
