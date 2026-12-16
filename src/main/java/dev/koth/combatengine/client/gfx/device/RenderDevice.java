package dev.koth.combatengine.client.gfx.device;

import dev.koth.combatengine.client.gfx.buffer.Buffer;
import dev.koth.combatengine.client.gfx.buffer.BufferInfo;
import dev.koth.combatengine.client.gfx.command.CommandEncoder;
import dev.koth.combatengine.client.gfx.command.RenderPass;
import dev.koth.combatengine.client.gfx.command.TransferPass;
import dev.koth.combatengine.client.gfx.pipeline.ComputePipeline;
import dev.koth.combatengine.client.gfx.pipeline.ComputePipelineInfo;
import dev.koth.combatengine.client.gfx.pipeline.GraphicsPipeline;
import dev.koth.combatengine.client.gfx.pipeline.GraphicsPipelineInfo;
import dev.koth.combatengine.client.gfx.queue.CommandQueue;
import dev.koth.combatengine.client.gfx.queue.QueueInfo;
import dev.koth.combatengine.client.gfx.resource.GpuResource;
import dev.koth.combatengine.client.gfx.resource.ResourceLoader;
import dev.koth.combatengine.client.gfx.sampler.Sampler;
import dev.koth.combatengine.client.gfx.sampler.SamplerInfo;
import dev.koth.combatengine.client.gfx.surface.Surface;
import dev.koth.combatengine.client.gfx.surface.SurfaceInfo;
import dev.koth.combatengine.client.gfx.texture.Texture;
import dev.koth.combatengine.client.gfx.texture.TextureInfo;
import dev.koth.combatengine.client.gfx.texture.TextureView;
import org.lwjgl.system.MemoryUtil;

public abstract class RenderDevice {
   public final ResourceLoader resourceLoader;
   private final DeviceCapabilities NativeCapabilities;

   protected RenderDevice(ResourceLoader resourceLoader, DeviceCapabilities NativeCapabilities) {
      this.resourceLoader = resourceLoader;
      this.NativeCapabilities = NativeCapabilities;
   }

   public DeviceCapabilities NativeCapabilities() {
      return this.NativeCapabilities;
   }

   public void beginFrame() {
   }

   public abstract CommandEncoder commandEncoder();

   public abstract TransferPass beginTransfer();

   public abstract GraphicsPipeline createGraphicsPipeline(GraphicsPipelineInfo var1);

   public abstract ComputePipeline createComputePipeline(ComputePipelineInfo var1);

   public abstract Buffer createBuffer(BufferInfo var1);

   public abstract Texture createTexture(TextureInfo var1);

   public abstract Sampler createSampler(SamplerInfo var1);

   public abstract CommandQueue createQueue(QueueInfo var1);

   public abstract Surface createSurface(SurfaceInfo var1);

   public abstract boolean isVulkan();

   public abstract TextureInfo.TextureFormat depthFormat();

   public void setViewportToTexture(RenderPass pass, TextureView view) {
      pass.setViewport(0, 0, view.width(0), view.height(0));
   }

   public void release(GpuResource resource) {
      resource.destroy();
   }

   public void destroyImmediately(GpuResource resource) {
      resource.destroy();
   }

   public Buffer reallocateMappedBuffer(Buffer source, long newSize, long copyBytes) {
      if (!source.mapped) {
         throw new UnsupportedOperationException("realloc requires a mapped buffer");
      } else {
         Buffer replacement = this.createBuffer(BufferInfo.builder().usage(source.usage).size(newSize).dynamic(source.dynamic).mapped(true).build());
         MemoryUtil.memCopy(source.mappedAddress(), replacement.mappedAddress(), Math.min(copyBytes, newSize));
         this.release(source);
         return replacement;
      }
   }
}
