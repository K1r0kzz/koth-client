package dev.koth.visuals.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import dev.koth.visuals.player.hand.HandTrailRenderer;
import dev.koth.visuals.loader.api.winter.ClientBridge;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.ProjectionMatrix3;
import net.minecraft.client.render.RenderTickCounter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({GameRenderer.class})
public abstract class GameRendererHandMovementMixin {
   private static final String HUD_PROJECTION = "Lnet/minecraft/client/renderer/CachedPerspectiveProjectionMatrixBuffer;getBuffer(IIF)Lcom/mojang/blaze3d/buffers/GpuBufferSlice;";

   @Inject(
      method = {"renderWorld(Lnet/minecraft/client/render/RenderTickCounter;)V"},
      at = {@At("HEAD")}
   )
   private void kothv$handFrame(RenderTickCounter renderTickCounter, CallbackInfo info) {
      ClientBridge.handMovementFrame();
   }

   @WrapOperation(
      method = {"renderWorld(Lnet/minecraft/client/render/RenderTickCounter;)V"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/render/ProjectionMatrix3;set(IIF)Lcom/mojang/blaze3d/buffers/GpuBufferSlice;"
      )}
   )
   private GpuBufferSlice kothv$handProjection(ProjectionMatrix3 projectionMatrix, int viewWidth, int viewHeight, float fov, Operation<GpuBufferSlice> operation) {
      HandTrailRenderer.hudProjection(viewWidth, viewHeight, fov);
      return operation.call(new Object[]{projectionMatrix, viewWidth, viewHeight, fov});
   }
}
