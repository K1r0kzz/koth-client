package dev.koth.visuals.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import dev.koth.visuals.render.sky.SkyRenderer;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.client.util.math.MatrixStack;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({GameRenderer.class})
public abstract class GameRendererSkyMixin {
   @Inject(
      method = {"renderWorld(Lnet/minecraft/client/render/RenderTickCounter;)V"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/render/GameRenderer;bobView(Lnet/minecraft/client/util/math/MatrixStack;F)V"
      )}
   )
   private void kothv$beforeBobbing(RenderTickCounter renderTickCounter, CallbackInfo info, @Local Matrix4f matrix4f, @Local MatrixStack matrices) {
      SkyRenderer.captureSteadyProjection(matrix4f, matrices.peek().getPositionMatrix());
   }

   @Inject(
      method = {"renderWorld(Lnet/minecraft/client/render/RenderTickCounter;)V"},
      at = {@At(
         value = "INVOKE",
         target = "Lcom/mojang/blaze3d/systems/RenderSystem;setProjectionMatrix(Lcom/mojang/blaze3d/buffers/GpuBufferSlice;Lcom/mojang/blaze3d/systems/ProjectionType;)V",
         ordinal = 0
      )}
   )
   private void kothv$projection(RenderTickCounter renderTickCounter, CallbackInfo info, @Local Matrix4f matrix4f) {
      SkyRenderer.captureProjection(matrix4f);
   }
}
