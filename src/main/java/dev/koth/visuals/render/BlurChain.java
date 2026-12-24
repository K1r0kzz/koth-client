package dev.koth.visuals.render;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.GpuDevice;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.textures.TextureFormat;
import java.nio.ByteBuffer;
import java.util.OptionalInt;
import net.minecraft.client.gl.GpuSampler;
import org.lwjgl.system.MemoryUtil;

public final class BlurChain implements AutoCloseable {
   public static final int MAX_ITERATIONS = 5;
   private static final int USAGE = 14;
   private final GpuTexture[] textures = new GpuTexture[5];
   private final GpuTextureView[] views = new GpuTextureView[5];
   private int sourceWidth = -1;
   private int sourceHeight = -1;
   private GpuBuffer uniforms;
   private int uniformStride;
   private ByteBuffer staging;

   public GpuTextureView run(GpuTextureView gpuTextureView, int iterations, float radius) {
      int width = gpuTextureView.getWidth(0);
      int height = gpuTextureView.getHeight(0);
      this.ensureResources(width, height);
      iterations = Math.max(1, Math.min(5, iterations));
      GpuDevice device = RenderSystem.getDevice();
      CommandEncoder commandEncoder = device.createCommandEncoder();
      GpuSampler sampler = RenderSystem.getSamplerCache().get(FilterMode.LINEAR);
      this.staging.clear();
      int count = 0;

      for (int i = 0; i < iterations; i++) {
         int otherWidth = i == 0 ? width : this.textures[i - 1].getWidth(0);
         int otherHeight = i == 0 ? height : this.textures[i - 1].getHeight(0);
         this.putParams(count++, otherWidth, otherHeight, radius);
      }

      for (int k = iterations - 1; k > 0; k--) {
         this.putParams(count++, this.textures[k].getWidth(0), this.textures[k].getHeight(0), radius);
      }

      this.staging.position(0).limit(count * this.uniformStride);
      commandEncoder.writeToBuffer(this.uniforms.slice(0L, (long)count * this.uniformStride), this.staging);
      count = 0;
      GpuTextureView view = gpuTextureView;

      for (int j = 0; j < iterations; j++) {
         this.pass(commandEncoder, RenderPipelines.BLUR_DOWN, view, this.views[j], sampler, count++);
         view = this.views[j];
      }

      for (int index = iterations - 1; index > 0; index--) {
         this.pass(commandEncoder, RenderPipelines.BLUR_UP, this.views[index], this.views[index - 1], sampler, count++);
      }

      return this.views[0];
   }

   private void putParams(int slot, int width, int height, float radius) {
      int uniformStride = slot * this.uniformStride;
      this.staging.putFloat(uniformStride, 0.5F / width);
      this.staging.putFloat(uniformStride + 4, 0.5F / height);
      this.staging.putFloat(uniformStride + 8, radius);
      this.staging.putFloat(uniformStride + 12, 0.0F);
   }

   private void pass(CommandEncoder commandEncoder, RenderPipeline pipeline, GpuTextureView view, GpuTextureView colorAttachment, GpuSampler sampler, int slot) {
      RenderPass renderPass = commandEncoder.createRenderPass(() -> "KOTH backdrop blur", colorAttachment, OptionalInt.empty());

      try {
         renderPass.setPipeline(pipeline);
         renderPass.setUniform("BlurInfo", this.uniforms.slice((long)slot * this.uniformStride, 16L));
         renderPass.bindTexture("InSampler", view, sampler);
         renderPass.draw(0, 3);
      } catch (Throwable error) {
         if (renderPass != null) {
            try {
               renderPass.close();
            } catch (Throwable passError) {
               error.addSuppressed(passError);
            }
         }

         throw error;
      }

      if (renderPass != null) {
         renderPass.close();
      }
   }

   private void ensureResources(int sourceWidth, int sourceHeight) {
      GpuDevice device = RenderSystem.getDevice();
      if (this.uniforms == null) {
         int uniformOffsetAlignment = Math.max(16, device.getUniformOffsetAlignment());
         this.uniformStride = (16 + uniformOffsetAlignment - 1) / uniformOffsetAlignment * uniformOffsetAlignment;
         int slots = 10;
         this.uniforms = device.createBuffer(() -> "KOTH blur params", 136, (long)this.uniformStride * slots);
         this.staging = MemoryUtil.memAlloc(this.uniformStride * slots);
      }

      if (sourceWidth != this.sourceWidth || sourceHeight != this.sourceHeight) {
         this.releaseTextures();
         this.sourceWidth = sourceWidth;
         this.sourceHeight = sourceHeight;

         for (int i = 0; i < 5; i++) {
            int width = Math.max(1, sourceWidth >> i + 1);
            int height = Math.max(1, sourceHeight >> i + 1);
            int value = i;
            this.textures[i] = device.createTexture(() -> "KOTH blur level " + value, 14, TextureFormat.RGBA8, width, height, 1, 1);
            this.views[i] = device.createTextureView(this.textures[i]);
         }
      }
   }

   private void releaseTextures() {
      for (int i = 0; i < 5; i++) {
         if (this.views[i] != null) {
            this.views[i].close();
            this.views[i] = null;
         }

         if (this.textures[i] != null) {
            this.textures[i].close();
            this.textures[i] = null;
         }
      }
   }

   @Override
   public void close() {
      this.releaseTextures();
      if (this.uniforms != null) {
         this.uniforms.close();
         this.uniforms = null;
      }

      if (this.staging != null) {
         MemoryUtil.memFree(this.staging);
         this.staging = null;
      }

      this.sourceWidth = this.sourceHeight = -1;
   }
}
