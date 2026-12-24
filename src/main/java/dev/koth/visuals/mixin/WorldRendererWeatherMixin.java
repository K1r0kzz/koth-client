package dev.koth.visuals.mixin;

import com.mojang.blaze3d.buffers.GpuBufferSlice;
import dev.koth.visuals.loader.api.winter.ClientBridge;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.DefaultFramebufferSet;
import net.minecraft.client.render.FrameGraphBuilder;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.util.ObjectAllocator;
import org.joml.Matrix4f;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({WorldRenderer.class})
public abstract class WorldRendererWeatherMixin {
   @Shadow
   @Final
   private DefaultFramebufferSet framebufferSet;

   @Inject(
      method = {"render(Lnet/minecraft/client/util/ObjectAllocator;Lnet/minecraft/client/render/RenderTickCounter;ZLnet/minecraft/client/render/Camera;Lorg/joml/Matrix4f;Lorg/joml/Matrix4f;Lorg/joml/Matrix4f;Lcom/mojang/blaze3d/buffers/GpuBufferSlice;Lorg/joml/Vector4f;Z)V"},
      at = {@At("HEAD")}
   )
   private void kothv$weatherView(
      ObjectAllocator objectAllocator,
      RenderTickCounter renderTickCounter,
      boolean renderBlockOutline,
      Camera camera,
      Matrix4f matrix,
      Matrix4f weatherViewMatrix,
      Matrix4f matrix4f,
      GpuBufferSlice gpuBufferSlice,
      Vector4f vector4f,
      boolean renderSky,
      CallbackInfo info
   ) {
      ClientBridge.weatherAtmosphereCapture(matrix, weatherViewMatrix);
      ClientBridge.weatherSurfaceCapture(matrix, weatherViewMatrix);
      ClientBridge.weatherParticlesCapture(matrix, weatherViewMatrix);
   }

   @Inject(
      method = {"renderParticles(Lnet/minecraft/client/render/FrameGraphBuilder;Lcom/mojang/blaze3d/buffers/GpuBufferSlice;)V"},
      at = {@At("HEAD")}
   )
   private void kothv$surfaces(FrameGraphBuilder frameGraphBuilder, GpuBufferSlice gpuBufferSlice, CallbackInfo info) {
      ClientBridge.weatherAtmosphereAddPass(frameGraphBuilder, this.framebufferSet, gpuBufferSlice);
      ClientBridge.weatherSurfaceAddPass(frameGraphBuilder, this.framebufferSet, gpuBufferSlice);
   }

   @Inject(
      method = {"renderParticles(Lnet/minecraft/client/render/FrameGraphBuilder;Lcom/mojang/blaze3d/buffers/GpuBufferSlice;)V"},
      at = {@At("TAIL")}
   )
   private void kothv$weather(FrameGraphBuilder frameGraphBuilder, GpuBufferSlice gpuBufferSlice, CallbackInfo info) {
      ClientBridge.weatherParticlesAddPass(frameGraphBuilder, this.framebufferSet, gpuBufferSlice);
   }
}
