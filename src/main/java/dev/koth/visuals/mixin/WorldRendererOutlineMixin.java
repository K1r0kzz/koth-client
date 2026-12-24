package dev.koth.visuals.mixin;

import com.mojang.blaze3d.buffers.GpuBufferSlice;
import dev.koth.visuals.loader.api.winter.ClientBridge;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.render.VertexConsumerProvider.Immediate;
import net.minecraft.client.render.state.WorldRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.util.ObjectAllocator;
import org.joml.Matrix4f;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({WorldRenderer.class})
public abstract class WorldRendererOutlineMixin {
   @Inject(
      method = {"render(Lnet/minecraft/client/util/ObjectAllocator;Lnet/minecraft/client/render/RenderTickCounter;ZLnet/minecraft/client/render/Camera;Lorg/joml/Matrix4f;Lorg/joml/Matrix4f;Lorg/joml/Matrix4f;Lcom/mojang/blaze3d/buffers/GpuBufferSlice;Lorg/joml/Vector4f;Z)V"},
      at = {@At("HEAD")}
   )
   private void kothv$outlineFrame(
      ObjectAllocator objectAllocator,
      RenderTickCounter renderTickCounter,
      boolean renderBlockOutline,
      Camera camera,
      Matrix4f matrix4f,
      Matrix4f projectionMatrix,
      Matrix4f matrix,
      GpuBufferSlice gpuBufferSlice,
      Vector4f vector4f,
      boolean renderSky,
      CallbackInfo info
   ) {
      ClientBridge.blockOutlineRendererBeginFrame(projectionMatrix);
   }

   @Inject(
      method = {"fillEntityOutlineRenderStates(Lnet/minecraft/client/render/Camera;Lnet/minecraft/client/render/state/WorldRenderState;)V"},
      at = {@At("RETURN")}
   )
   private void kothv$extractOutline(Camera camera, WorldRenderState worldRenderState, CallbackInfo info) {
      ClientBridge.blockOutlineRendererExtract(worldRenderState.outlineRenderState);
   }

   @Inject(
      method = {"renderTargetBlockOutline(Lnet/minecraft/client/render/VertexConsumerProvider$Immediate;Lnet/minecraft/client/util/math/MatrixStack;ZLnet/minecraft/client/render/state/WorldRenderState;)V"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void kothv$outline(Immediate immediate, MatrixStack matrices, boolean translucent, WorldRenderState worldRenderState, CallbackInfo info) {
      if (ClientBridge.blockOutlineRendererRender(translucent, worldRenderState.cameraRenderState.pos)) {
         info.cancel();
      }
   }
}
