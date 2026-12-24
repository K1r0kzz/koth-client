package dev.koth.visuals.mixin;

import com.mojang.blaze3d.buffers.GpuBufferSlice;
import dev.koth.visuals.loader.api.winter.ClientBridge;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.util.ObjectAllocator;
import org.joml.Matrix4f;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({WorldRenderer.class})
public abstract class WorldRendererAuraMixin2 {
   @Inject(
      method = {"render"},
      at = {@At("HEAD")}
   )
   private void kothv$auraFrame(
      ObjectAllocator objectAllocator,
      RenderTickCounter renderTickCounter,
      boolean renderBlockOutline,
      Camera camera,
      Matrix4f matrix,
      Matrix4f auraFrameMatrix,
      Matrix4f matrix4f,
      GpuBufferSlice gpuBufferSlice,
      Vector4f vector4f,
      boolean renderSky,
      CallbackInfo info
   ) {
      ClientBridge.auraMarkerBeginFrame(camera, matrix, auraFrameMatrix, gpuBufferSlice);
      ClientBridge.rotationManagerSetWorldPass(true);
   }

   @Inject(
      method = {"render(Lnet/minecraft/client/util/ObjectAllocator;Lnet/minecraft/client/render/RenderTickCounter;ZLnet/minecraft/client/render/Camera;Lorg/joml/Matrix4f;Lorg/joml/Matrix4f;Lorg/joml/Matrix4f;Lcom/mojang/blaze3d/buffers/GpuBufferSlice;Lorg/joml/Vector4f;Z)V"},
      at = {@At("RETURN")}
   )
   private void kothv$auraFrameEnd(CallbackInfo info) {
      ClientBridge.rotationManagerSetWorldPass(false);
   }
}
