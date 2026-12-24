package dev.koth.visuals.render.glass;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.GpuDevice;
import com.mojang.blaze3d.systems.GpuQuery;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.systems.RenderSystem.ShapeIndexBuffer;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.textures.TextureFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexFormatElement;
import com.mojang.blaze3d.vertex.VertexFormat.DrawMode;
import dev.koth.visuals.KothBase;
import dev.koth.visuals.render.BlurChain;
import dev.koth.visuals.render.VertexFormats;
import java.nio.ByteBuffer;
import java.util.List;
import java.util.Locale;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import java.util.OptionalLong;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.GpuSampler;
import dev.koth.visuals.annotations.Nullable;
import org.lwjgl.system.MemoryUtil;

final class GlassLayerRenderer {
   static final VertexFormat FORMAT = VertexFormat.builder()
      .add("Position", VertexFormatElement.POSITION)
      .add("UV0", VertexFormatElement.UV0)
      .add("UV2", VertexFormatElement.UV2)
      .add("Normal", VertexFormatElement.NORMAL)
      .padding(1)
      .add("Bounds", VertexFormats.POS_LOCAL)
      .add("Color", VertexFormatElement.COLOR)
      .build();
   static final int VERTEX = FORMAT.getVertexSize();
   private static final int UBO_SIZE = 2432;
   static final GlassLayerRenderer WORLD = new GlassLayerRenderer("world");
   static final GlassLayerRenderer HAND = new GlassLayerRenderer("hand");
   private static boolean timing;
   @Nullable
   private static GpuQuery pendingQuery;
   private static double timingGpu;
   private static double timingCpu;
   private static int timingFrames;
   private static int timingVertices;
   private final String name;
   private final BlurChain frost = new BlurChain();
   @Nullable
   private GpuTexture scene;
   @Nullable
   private GpuTexture depth;
   @Nullable
   private GpuTexture haloA;
   @Nullable
   private GpuTexture haloB;
   @Nullable
   private GpuTextureView sceneView;
   @Nullable
   private GpuTextureView depthView;
   @Nullable
   private GpuTextureView haloAView;
   @Nullable
   private GpuTextureView haloBView;
   private int width;
   private int height;
   @Nullable
   private GpuTexture opaque;
   @Nullable
   private GpuTextureView opaqueView;
   private final GpuBuffer[] vertexBuffers = new GpuBuffer[2];
   private final GpuBuffer[] uniformBuffers = new GpuBuffer[2];
   @Nullable
   private GpuBuffer vertices;
   @Nullable
   private GpuBuffer uniforms;
   private int turn;
   @Nullable
   private ByteBuffer vertexStaging;
   @Nullable
   private ByteBuffer uniformStaging;

   GlassLayerRenderer(String name) {
      this.name = name;
   }

   static boolean ready() {
      GpuDevice device = RenderSystem.getDevice();
      return device.precompilePipeline(GlassPipelines.BACK_WORLD).isValid()
         && device.precompilePipeline(GlassPipelines.BACK_HAND).isValid()
         && device.precompilePipeline(GlassPipelines.DEPTH_WORLD).isValid()
         && device.precompilePipeline(GlassPipelines.GLASS_WORLD).isValid()
         && device.precompilePipeline(GlassPipelines.DEPTH_HAND).isValid()
         && device.precompilePipeline(GlassPipelines.GLASS_HAND).isValid()
         && device.precompilePipeline(GlassPipelines.HALO_SOURCE).isValid()
         && device.precompilePipeline(GlassPipelines.HALO_BLUR_X).isValid()
         && device.precompilePipeline(GlassPipelines.HALO_BLUR_Y).isValid()
         && device.precompilePipeline(GlassPipelines.HALO).isValid();
   }

   GpuTextureView keepDepth(GpuTexture depthAttachment, int textureWidth, int textureHeight) {
      GpuDevice device = RenderSystem.getDevice();
      if (this.opaque == null || this.opaque.getWidth(0) != textureWidth || this.opaque.getHeight(0) != textureHeight) {
         if (this.opaque != null) {
            this.opaqueView.close();
            this.opaque.close();
         }

         this.opaque = device.createTexture(() -> "KOTH glass " + this.name + " opaque depth", 5, TextureFormat.DEPTH32, textureWidth, textureHeight, 1, 1);
         this.opaqueView = device.createTextureView(this.opaque);
      }

      device.createCommandEncoder().copyTextureToTexture(depthAttachment, this.opaque, 0, 0, 0, 0, 0, textureWidth, textureHeight);
      return this.opaqueView;
   }

   void draw(
      GlassGeometry glassGeometry,
      GpuTexture colorAttachment,
      GpuTextureView colorAttachmentView,
      int textureWidth,
      int textureHeight,
      GlassUniforms glassUniforms,
      @Nullable GpuTextureView opaqueDepth,
      @Nullable GpuBufferSlice fog
   ) {
      boolean hand = !glassUniforms.hand;
      if (!hand || opaqueDepth != null && fog != null) {
         boolean shouldBeginTiming = timing && (this == WORLD || this == HAND);
         long now = System.nanoTime();
         GpuDevice device = RenderSystem.getDevice();
         CommandEncoder commandEncoder = device.createCommandEncoder();
         this.ensure(device, textureWidth, textureHeight);
         this.turn ^= 1;
         this.uniforms = this.uniformBuffers[this.turn];
         List<GlassGeometry.DrawRange> glassGeometryList = glassGeometry.runs();
         int upload = this.upload(device, commandEncoder, glassGeometry);
         if (upload != 0 && !glassGeometryList.isEmpty()) {
            int max = 0;

            for (GlassGeometry.DrawRange drawRange : glassGeometryList) {
               max = Math.max(max, drawRange.count() / 4);
            }

            this.writeUniforms(commandEncoder, glassUniforms, textureWidth, textureHeight);
            GpuQuery gpuQuery = shouldBeginTiming ? beginTiming(commandEncoder) : null;

            try {
               GpuSampler sampler = RenderSystem.getSamplerCache().get(FilterMode.NEAREST);
               GpuSampler gpuSampler = RenderSystem.getSamplerCache().get(FilterMode.LINEAR);
               ShapeIndexBuffer sequentialBuffer = RenderSystem.getSequentialBuffer(DrawMode.QUADS);
               GpuBuffer indexBuffer = sequentialBuffer.getIndexBuffer(max * 6);
               GpuTextureView glTextureView = MinecraftClient.getInstance().gameRenderer.getLightmapTextureManager().getGlTextureView();
               RenderPass renderPass = commandEncoder.createRenderPass(() -> "KOTH glass " + this.name + " (far side)", colorAttachmentView, OptionalInt.empty());

               try {
                  renderPass.setPipeline(hand ? GlassPipelines.BACK_WORLD : GlassPipelines.BACK_HAND);
                  renderPass.setUniform("KothGlass", this.uniforms);
                  if (hand) {
                     renderPass.setUniform("Fog", fog);
                     renderPass.bindTexture("DepthSampler", opaqueDepth, sampler);
                  }

                  renderPass.bindTexture("Sampler2", glTextureView, gpuSampler);
                  renderPass.setVertexBuffer(0, this.vertices);
                  renderPass.setIndexBuffer(indexBuffer, sequentialBuffer.getIndexType());
                  drawRuns(renderPass, glassGeometryList);
               } catch (Throwable error) {
                  if (renderPass != null) {
                     try {
                        renderPass.close();
                     } catch (Throwable drawError) {
                        error.addSuppressed(drawError);
                     }
                  }

                  throw error;
               }

               if (renderPass != null) {
                  renderPass.close();
               }

               commandEncoder.copyTextureToTexture(colorAttachment, this.scene, 0, 0, 0, 0, 0, textureWidth, textureHeight);
               float frost = glassUniforms.frost;
               GpuTextureView sceneView = frost > 0.01F
                  ? this.frost.run(this.sceneView, frost < 0.3F ? 2 : (frost < 0.65F ? 3 : 4), 1.0F + frost * 1.5F)
                  : this.sceneView;
               RenderPass drawRenderPass = commandEncoder.createRenderPass(() -> "KOTH glass " + this.name, colorAttachmentView, OptionalInt.empty(), this.depthView, OptionalDouble.of(1.0));

               try {
                  drawRenderPass.setUniform("KothGlass", this.uniforms);
                  if (hand) {
                     drawRenderPass.setUniform("Fog", fog);
                     drawRenderPass.bindTexture("DepthSampler", opaqueDepth, sampler);
                  }

                  drawRenderPass.bindTexture("Sampler2", glTextureView, gpuSampler);
                  drawRenderPass.bindTexture("SceneSampler", this.sceneView, gpuSampler);
                  drawRenderPass.bindTexture("FrostSampler", sceneView, gpuSampler);
                  drawRenderPass.setVertexBuffer(0, this.vertices);
                  drawRenderPass.setIndexBuffer(indexBuffer, sequentialBuffer.getIndexType());

                  for (int i = 0; i < 2; i++) {
                     drawRenderPass.setPipeline(
                        i == 0
                           ? (hand ? GlassPipelines.DEPTH_WORLD : GlassPipelines.DEPTH_HAND)
                           : (hand ? GlassPipelines.GLASS_WORLD : GlassPipelines.GLASS_HAND)
                     );
                     drawRuns(drawRenderPass, glassGeometryList);
                  }
               } catch (Throwable error) {
                  if (drawRenderPass != null) {
                     try {
                        drawRenderPass.close();
                     } catch (Throwable drawError) {
                        error.addSuppressed(drawError);
                     }
                  }

                  throw error;
               }

               if (drawRenderPass != null) {
                  drawRenderPass.close();
               }

               if (glassUniforms.glow > 0.01F) {
                  this.halo(commandEncoder, colorAttachmentView, sampler, gpuSampler);
               }
            } finally {
               if (gpuQuery != null) {
                  commandEncoder.timerQueryEnd(gpuQuery);
                  pendingQuery = gpuQuery;
               }
            }

            if (shouldBeginTiming) {
               timingCpu = timingCpu + (System.nanoTime() - now) / 1000000.0;
               timingVertices += upload;
            }
         }
      }
   }

   private static void drawRuns(RenderPass renderPass, List<GlassGeometry.DrawRange> glassGeometryList) {
      int baseVertex = 0;

      for (GlassGeometry.DrawRange drawRange : glassGeometryList) {
         renderPass.bindTexture("Sampler0", drawRange.texture().textureView(), drawRange.texture().sampler());
         renderPass.drawIndexed(baseVertex, 0, drawRange.count() / 4 * 6, 1);
         baseVertex += drawRange.count();
      }
   }

   private void halo(CommandEncoder commandEncoder, GpuTextureView colorAttachmentView, GpuSampler sampler, GpuSampler gpuSampler) {
      RenderPass renderPass = commandEncoder.createRenderPass(() -> "KOTH glass " + this.name + " halo source", this.haloAView, OptionalInt.of(0));

      try {
         renderPass.setPipeline(GlassPipelines.HALO_SOURCE);
         renderPass.setUniform("KothGlass", this.uniforms);
         renderPass.bindTexture("GlassDepthSampler", this.depthView, sampler);
         renderPass.draw(0, 3);
      } catch (Throwable error) {
         if (renderPass != null) {
            try {
               renderPass.close();
            } catch (Throwable haloError) {
               error.addSuppressed(haloError);
            }
         }

         throw error;
      }

      if (renderPass != null) {
         renderPass.close();
      }

      renderPass = commandEncoder.createRenderPass(() -> "KOTH glass " + this.name + " halo across", this.haloBView, OptionalInt.empty());

      try {
         renderPass.setPipeline(GlassPipelines.HALO_BLUR_X);
         renderPass.bindTexture("HaloSampler", this.haloAView, gpuSampler);
         renderPass.draw(0, 3);
      } catch (Throwable error) {
         if (renderPass != null) {
            try {
               renderPass.close();
            } catch (Throwable haloError) {
               error.addSuppressed(haloError);
            }
         }

         throw error;
      }

      if (renderPass != null) {
         renderPass.close();
      }

      renderPass = commandEncoder.createRenderPass(() -> "KOTH glass " + this.name + " halo down", this.haloAView, OptionalInt.empty());

      try {
         renderPass.setPipeline(GlassPipelines.HALO_BLUR_Y);
         renderPass.bindTexture("HaloSampler", this.haloBView, gpuSampler);
         renderPass.draw(0, 3);
      } catch (Throwable error) {
         if (renderPass != null) {
            try {
               renderPass.close();
            } catch (Throwable haloError) {
               error.addSuppressed(haloError);
            }
         }

         throw error;
      }

      if (renderPass != null) {
         renderPass.close();
      }

      renderPass = commandEncoder.createRenderPass(() -> "KOTH glass " + this.name + " halo", colorAttachmentView, OptionalInt.empty());

      try {
         renderPass.setPipeline(GlassPipelines.HALO);
         renderPass.setUniform("KothGlass", this.uniforms);
         renderPass.bindTexture("GlassDepthSampler", this.depthView, sampler);
         renderPass.bindTexture("HaloSampler", this.haloAView, gpuSampler);
         renderPass.draw(0, 3);
      } catch (Throwable error) {
         if (renderPass != null) {
            try {
               renderPass.close();
            } catch (Throwable haloError) {
               error.addSuppressed(haloError);
            }
         }

         throw error;
      }

      if (renderPass != null) {
         renderPass.close();
      }
   }

   private int upload(GpuDevice device, CommandEncoder commandEncoder, GlassGeometry glassGeometry) {
      int vertices = glassGeometry.vertices();
      if (vertices == 0) {
         return 0;
      } else {
         long length = (long)vertices * VERTEX;
         if (this.vertexStaging == null || this.vertexStaging.capacity() < length) {
            int capacity = 65536;

            while (capacity < length) {
               capacity <<= 1;
            }

            this.vertexStaging = this.vertexStaging == null ? MemoryUtil.memAlloc(capacity) : MemoryUtil.memRealloc(this.vertexStaging, capacity);
         }

         GpuBuffer vertexBuffer = this.vertexBuffers[this.turn];
         if (vertexBuffer == null || vertexBuffer.size() < length) {
            if (vertexBuffer != null) {
               vertexBuffer.close();
            }

            vertexBuffer = device.createBuffer(() -> "KOTH glass " + this.name + " vertices", 40, this.vertexStaging.capacity());
            this.vertexBuffers[this.turn] = vertexBuffer;
         }

         this.vertices = vertexBuffer;
         float[] source = glassGeometry.data();
         int[] lights = glassGeometry.lights();
         int[] meta = glassGeometry.meta();
         long memAddress = MemoryUtil.memAddress(this.vertexStaging);

         for (int i = 0; i < vertices; i++) {
            long time = memAddress + (long)i * VERTEX;
            int offset = i * 12;
            MemoryUtil.memPutFloat(time, source[offset]);
            MemoryUtil.memPutFloat(time + 4L, source[offset + 1]);
            MemoryUtil.memPutFloat(time + 8L, source[offset + 2]);
            MemoryUtil.memPutFloat(time + 12L, source[offset + 3]);
            MemoryUtil.memPutFloat(time + 16L, source[offset + 4]);
            int light = lights[i];
            MemoryUtil.memPutShort(time + 20L, (short)(light & 65535));
            MemoryUtil.memPutShort(time + 22L, (short)(light >>> 16 & 65535));
            MemoryUtil.memPutByte(time + 24L, normal(source[offset + 5]));
            MemoryUtil.memPutByte(time + 25L, normal(source[offset + 6]));
            MemoryUtil.memPutByte(time + 26L, normal(source[offset + 7]));
            MemoryUtil.memPutByte(time + 27L, (byte)0);
            MemoryUtil.memPutFloat(time + 28L, source[offset + 8]);
            MemoryUtil.memPutFloat(time + 32L, source[offset + 9]);
            MemoryUtil.memPutFloat(time + 36L, source[offset + 10]);
            MemoryUtil.memPutFloat(time + 40L, source[offset + 11]);
            int packed = meta[i];
            MemoryUtil.memPutByte(time + 44L, (byte)(packed & 0xFF));
            MemoryUtil.memPutByte(time + 45L, (byte)(packed >> 8 & 0xFF));
            MemoryUtil.memPutByte(time + 46L, (byte)0);
            MemoryUtil.memPutByte(time + 47L, (byte)-1);
         }

         commandEncoder.writeToBuffer(this.vertices.slice(0L, length), this.vertexStaging.clear().limit((int)length));
         return vertices;
      }
   }

   private static byte normal(float component) {
      return (byte)((int)(Math.clamp(component, -1.0F, 1.0F) * 127.0F) & 0xFF);
   }

   private void writeUniforms(CommandEncoder commandEncoder, GlassUniforms glassUniforms, int textureWidth, int textureHeight) {
      float[] tint = glassUniforms.tint;
      float peak = Math.max(0.05F, Math.max(tint[0], Math.max(tint[1], tint[2])));
      float frost = glassUniforms.frost;
      Std140Builder putVec = Std140Builder.intoBuffer(this.uniformStaging.clear())
         .putMat4f(glassUniforms.model)
         .putMat4f(glassUniforms.clip)
         .putMat4f(glassUniforms.inverse)
         .putVec4(textureWidth, textureHeight, glassUniforms.time, Math.max(0.75F, textureHeight / 1080.0F))
         .putVec4(tint[0], tint[1], tint[2], 0.85F)
         .putVec4(tint[0] / peak, tint[1] / peak, tint[2] / peak, glassUniforms.glow)
         .putVec4(frost, glassUniforms.shimmer, 0.06F + 0.22F * frost, glassUniforms.travel)
         .putVec4(glassUniforms.up.x, glassUniforms.up.y, glassUniforms.up.z, glassUniforms.daylight)
         .putVec4(glassUniforms.right.x, glassUniforms.right.y, glassUniforms.right.z, glassUniforms.hand ? 1.0F : 0.0F)
         .putVec4(glassUniforms.key.x, glassUniforms.key.y, glassUniforms.key.z, 1.0F)
         .putVec4(glassUniforms.fill.x, glassUniforms.fill.y, glassUniforms.fill.z, 0.6F)
         .putVec4(glassUniforms.sun.x, glassUniforms.sun.y, glassUniforms.sun.z, glassUniforms.sunStrength)
         .putVec4(glassUniforms.sunColor[0], glassUniforms.sunColor[1], glassUniforms.sunColor[2], glassUniforms.sweep)
         .putVec4(glassUniforms.sky[0], glassUniforms.sky[1], glassUniforms.sky[2], 0.0F)
         .putVec4(glassUniforms.horizon[0], glassUniforms.horizon[1], glassUniforms.horizon[2], glassUniforms.studio);
      float[] bodies = glassUniforms.bodies;

      for (int i = 0; i < 128; i++) {
         int bodyIndex = i * 4;
         if (i < glassUniforms.bodyCount * 2 && bodyIndex + 3 < bodies.length) {
            putVec.putVec4(bodies[bodyIndex], bodies[bodyIndex + 1], bodies[bodyIndex + 2], bodies[bodyIndex + 3]);
         } else {
            putVec.putVec4(0.0F, 0.0F, 0.0F, 0.0F);
         }
      }

      commandEncoder.writeToBuffer(this.uniforms.slice(), putVec.get());
   }

   private void ensure(GpuDevice device, int width, int height) {
      if (this.uniformStaging == null) {
         for (int i = 0; i < 2; i++) {
            this.uniformBuffers[i] = device.createBuffer(() -> "KOTH glass " + this.name + " uniforms", 136, 2432L);
         }

         this.uniformStaging = MemoryUtil.memAlloc(2432);
      }

      if (this.scene == null || this.width != width || this.height != height) {
         this.release();
         this.scene = device.createTexture(() -> "KOTH glass " + this.name + " scene", 5, TextureFormat.RGBA8, width, height, 1, 1);
         this.sceneView = device.createTextureView(this.scene);
         this.depth = device.createTexture(() -> "KOTH glass " + this.name + " depth", 12, TextureFormat.DEPTH32, width, height, 1, 1);
         this.depthView = device.createTextureView(this.depth);
         int ensureWidth = Math.max(1, width / 4);
         int ensureHeight = Math.max(1, height / 4);
         this.haloA = device.createTexture(() -> "KOTH glass " + this.name + " halo", 12, TextureFormat.RGBA8, ensureWidth, ensureHeight, 1, 1);
         this.haloAView = device.createTextureView(this.haloA);
         this.haloB = device.createTexture(() -> "KOTH glass " + this.name + " halo blur", 12, TextureFormat.RGBA8, ensureWidth, ensureHeight, 1, 1);
         this.haloBView = device.createTextureView(this.haloB);
         this.width = width;
         this.height = height;
      }
   }

   private void release() {
      if (this.sceneView != null) {
         this.sceneView.close();
         this.scene.close();
         this.depthView.close();
         this.depth.close();
         this.haloAView.close();
         this.haloA.close();
         this.haloBView.close();
         this.haloB.close();
         this.sceneView = this.depthView = this.haloAView = this.haloBView = null;
         this.scene = this.depth = this.haloA = this.haloB = null;
      }
   }

   static void setTiming(boolean belowLength) {
      timing = belowLength;
      timingCpu = 0.0;
      timingGpu = 0.0;
      timingVertices = 0;
      timingFrames = 0;
   }

   @Nullable
   private static GpuQuery beginTiming(CommandEncoder commandEncoder) {
      if (pendingQuery != null) {
         OptionalLong optionalLong = pendingQuery.getValue();
         if (optionalLong.isEmpty()) {
            return null;
         }

         pendingQuery.close();
         pendingQuery = null;
         timingGpu = timingGpu + optionalLong.getAsLong() / 1000000.0;
         if (++timingFrames == 120) {
            KothBase.LOGGER
               .info(
                  "KOTH glass: {} ms CPU (every layer), {} ms GPU (a layer) per frame ({} vertices on average)",
                  new Object[]{
                     String.format(Locale.ROOT, "%.3f", timingCpu / timingFrames),
                     String.format(Locale.ROOT, "%.3f", timingGpu / timingFrames),
                     timingVertices / timingFrames
                  }
               );
            timingCpu = 0.0;
            timingGpu = 0.0;
            timingVertices = 0;
            timingFrames = 0;
         }
      }

      return commandEncoder.timerQueryBegin();
   }

   static {
      if (VERTEX != 48) {
         throw new IllegalStateException("Unexpected KOTH glass vertex size " + VERTEX);
      }
   }
}
