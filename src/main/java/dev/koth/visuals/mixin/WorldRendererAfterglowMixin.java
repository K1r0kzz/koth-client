package dev.koth.visuals.mixin;

import com.mojang.blaze3d.buffers.GpuBufferSlice;
import dev.koth.visuals.render.afterglow.AfterglowManager;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.DefaultFramebufferSet;
import net.minecraft.client.render.FrameGraphBuilder;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.EntityRenderManager;
import net.minecraft.client.render.state.WorldRenderState;
import net.minecraft.client.util.math.MatrixStack;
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
public abstract class WorldRendererAfterglowMixin {
   @Shadow
   @Final
   private EntityRenderManager entityRenderManager;
   @Shadow
   @Final
   private DefaultFramebufferSet framebufferSet;

   @Inject(
      method = {"render(Lnet/minecraft/client/util/ObjectAllocator;Lnet/minecraft/client/render/RenderTickCounter;ZLnet/minecraft/client/render/Camera;Lorg/joml/Matrix4f;Lorg/joml/Matrix4f;Lorg/joml/Matrix4f;Lcom/mojang/blaze3d/buffers/GpuBufferSlice;Lorg/joml/Vector4f;Z)V"},
      at = {@At("HEAD")}
   )
   private void kothv$afterglowFrame(
      ObjectAllocator objectAllocator,
      RenderTickCounter renderTickCounter,
      boolean renderBlockOutline,
      Camera camera,
      Matrix4f matrix4f,
      Matrix4f matrix,
      Matrix4f afterglowFrameMatrix,
      GpuBufferSlice gpuBufferSlice,
      Vector4f vector4f,
      boolean renderSky,
      CallbackInfo info
   ) {
      AfterglowManager.beginFrame();
   }

   @Inject(
      method = {"pushEntityRenders(Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/state/WorldRenderState;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;)V"},
      at = {@At("TAIL")}
   )
   private void kothv$afterglowGhosts(MatrixStack matrices, WorldRenderState worldRenderState, OrderedRenderCommandQueue queue, CallbackInfo info) {
      AfterglowManager.submitGhosts(this.entityRenderManager, worldRenderState, matrices, queue);
   }

   @Inject(
      method = {"renderParticles(Lnet/minecraft/client/render/FrameGraphBuilder;Lcom/mojang/blaze3d/buffers/GpuBufferSlice;)V"},
      at = {@At("TAIL")}
   )
   private void kothv$afterglowLight(FrameGraphBuilder frameGraphBuilder, GpuBufferSlice shaderFog, CallbackInfo info) {
      AfterglowManager.addPass(frameGraphBuilder, this.framebufferSet, shaderFog);
   }
}
