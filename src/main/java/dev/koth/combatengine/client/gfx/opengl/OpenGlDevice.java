package dev.koth.combatengine.client.gfx.opengl;

import dev.koth.render.KothPlatform;
import dev.koth.combatengine.client.gfx.buffer.Buffer;
import dev.koth.combatengine.client.gfx.buffer.BufferInfo;
import dev.koth.combatengine.client.gfx.command.CommandEncoder;
import dev.koth.combatengine.client.gfx.command.TransferPass;
import dev.koth.combatengine.client.gfx.device.DeviceCapabilities;
import dev.koth.combatengine.client.gfx.device.RenderDevice;
import dev.koth.combatengine.client.gfx.pipeline.ComputePipeline;
import dev.koth.combatengine.client.gfx.pipeline.ComputePipelineInfo;
import dev.koth.combatengine.client.gfx.pipeline.GraphicsPipeline;
import dev.koth.combatengine.client.gfx.pipeline.GraphicsPipelineInfo;
import dev.koth.combatengine.client.gfx.queue.CommandQueue;
import dev.koth.combatengine.client.gfx.queue.QueueInfo;
import dev.koth.combatengine.client.gfx.resource.ResourceLoader;
import dev.koth.combatengine.client.gfx.sampler.Sampler;
import dev.koth.combatengine.client.gfx.sampler.SamplerInfo;
import dev.koth.combatengine.client.gfx.surface.Surface;
import dev.koth.combatengine.client.gfx.surface.SurfaceInfo;
import dev.koth.combatengine.client.gfx.texture.Texture;
import dev.koth.combatengine.client.gfx.texture.TextureInfo;
import dev.koth.combatengine.client.gfx.texture.TextureView;
import org.lwjgl.opengl.GL;
import org.lwjgl.opengl.GL30C;

public class OpenGlDevice extends RenderDevice {
   public final GlFramebufferAccess framebuffers;
   public final int glslVersion;
   public final boolean baseInstanceSupported;

   public OpenGlDevice(GlFramebufferAccess framebuffers, ResourceLoader resources, DeviceCapabilities NativeCapabilities) {
      super(resources, NativeCapabilities);
      this.framebuffers = framebuffers;
      this.glslVersion = contextVersion();
      this.baseInstanceSupported = GL.getCapabilities().glDrawArraysInstancedBaseInstance != 0L && !KothPlatform.mobile();
   }

   @Override
   public CommandEncoder commandEncoder() {
      return new OpenGlCommandEncoder(this);
   }

   @Override
   public TransferPass beginTransfer() {
      return new OpenGlTransferPass();
   }

   @Override
   public GraphicsPipeline createGraphicsPipeline(GraphicsPipelineInfo info) {
      return new OpenGlGraphicsPipeline(this, info);
   }

   @Override
   public ComputePipeline createComputePipeline(ComputePipelineInfo info) {
      return new OpenGlComputePipeline(this, info);
   }

   @Override
   public Buffer createBuffer(BufferInfo info) {
      return new OpenGlBuffer(info.usage, info.size, info.dynamic, info.mapped, info.explicitFlush);
   }

   @Override
   public Texture createTexture(TextureInfo info) {
      if ((info.usage & 2) != 0 && !this.NativeCapabilities().storageImages()) {
         throw new IllegalStateException("Device does not support shader write textures (requires GL 4.2)");
      } else {
         return new OpenGlTexture(info.width, info.height, info.depth, info.format, info.usage, info.mipCount);
      }
   }

   @Override
   public Sampler createSampler(SamplerInfo info) {
      return new OpenGlSampler(info.filter, info.mipMode, info.wrap);
   }

   public TextureView importTextureView(int textureId, int width, int height, TextureInfo.TextureFormat format, int internalFormat) {
      return OpenGlTexture.importTexture(width, height, format, textureId, internalFormat).views[0];
   }

   /** 330, 410, 460... Phone launchers translate to OpenGL ES and often claim more than they support: there 3.3 at most. */
   private static int contextVersion() {
      int version = GL30C.glGetInteger(33307) * 100 + GL30C.glGetInteger(33308) * 10;
      return KothPlatform.mobile() ? Math.min(version, 330) : version;
   }

   public static DeviceCapabilities queryCapabilities(boolean reversedDepth) {
      int version = contextVersion();
      boolean gl43 = version >= 430;
      return new DeviceCapabilities(gl43, gl43, false, version >= 420, reversedDepth);
   }

   @Override
   public boolean isVulkan() {
      return false;
   }

   @Override
   public TextureInfo.TextureFormat depthFormat() {
      return OpenGlTextureFormats.fromInternalFormat(this.framebuffers.depthInternalFormat());
   }

   @Override
   public CommandQueue createQueue(QueueInfo info) {
      int supported = OpenGlQueue.supportedCapabilities(this);
      if ((supported & info.NativeCapabilities) != info.NativeCapabilities) {
         throw new IllegalStateException("OpenGL cannot provide a queue with the requested NativeCapabilities: " + info.NativeCapabilities);
      } else {
         return new OpenGlQueue(this, supported);
      }
   }

   @Override
   public Surface createSurface(SurfaceInfo info) {
      return new OpenGlSurface(info);
   }
}
