package dev.koth.visuals.render.xray;

import com.mojang.blaze3d.buffers.GpuBuffer;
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
import com.mojang.blaze3d.vertex.VertexFormat.DrawMode;
import dev.koth.visuals.KothBase;
import dev.koth.visuals.loader.api.winter.ClientBridge;
import java.nio.ByteBuffer;
import java.util.List;
import java.util.Locale;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import java.util.OptionalLong;
import net.minecraft.client.gl.GpuSampler;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.BuiltBuffer;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.util.BufferAllocator;
import dev.koth.visuals.annotations.Nullable;
import org.lwjgl.system.MemoryUtil;

final class XRayRenderer {
   private static final int UBO_SIZE = 16592;
   private static final int BONES_SIZE = (XRayBones.solids().size() * 4 + (XRayBones.lines().size() + XRayBones.joints().size()) * 2) * 16;
   static final XRayRenderer WORLD = new XRayRenderer("world");
   static final XRayRenderer PREVIEW = new XRayRenderer("preview");
   @Nullable
   private static GpuBuffer bones;
   private static boolean timing;
   @Nullable
   private static GpuQuery pendingQuery;
   private static double timingGpu;
   private static double timingCpu;
   private static int timingFrames;
   private static int timingBodies;
   private final String name;
   @Nullable
   private GpuTexture picture;
   @Nullable
   private GpuTexture depth;
   @Nullable
   private GpuTexture owner;
   @Nullable
   private GpuTexture haloA;
   @Nullable
   private GpuTexture haloB;
   @Nullable
   private GpuTextureView pictureView;
   @Nullable
   private GpuTextureView depthView;
   @Nullable
   private GpuTextureView ownerView;
   @Nullable
   private GpuTextureView haloAView;
   @Nullable
   private GpuTextureView haloBView;
   private int width;
   private int height;
   private final GpuBuffer[] vertexBuffers = new GpuBuffer[2];
   private final GpuBuffer[] uniformBuffers = new GpuBuffer[2];
   private int turn;
   @Nullable
   private ByteBuffer uniformStaging;
   private final BufferAllocator bytes = new BufferAllocator(65536);

   private XRayRenderer(String name) {
      this.name = name;
   }

   void draw(
      XRayFrame frame, XRayGeometry geometry, GpuTextureView colorView, int width, int height, GpuTextureView sceneDepth, GpuTextureView terrainDepth, @Nullable GpuTextureView handMask
   ) {
      if (frame.bodies != 0) {
         boolean timed = timing && this == WORLD;
         long startNanos = System.nanoTime();
         GpuDevice device = RenderSystem.getDevice();
         CommandEncoder encoder = device.createCommandEncoder();
         this.ensure(device, width, height);
         this.turn ^= 1;
         GpuBuffer uniforms = this.uniformBuffers[this.turn];
         this.writeUniforms(encoder, uniforms, frame, width, height);
         ensureBones(device, encoder);
         List<XRayGeometry.Run> runs = geometry.runs();
         GpuBuffer vertexBuffer = runs.isEmpty() ? null : this.upload(device, encoder, geometry);
         int quadCount = 0;

         for (XRayGeometry.Run run : runs) {
            quadCount = Math.max(quadCount, run.count() / 4);
         }

         GpuQuery query = timed ? beginTiming(encoder) : null;

         try {
            GpuSampler nearestSampler = RenderSystem.getSamplerCache().get(FilterMode.NEAREST);
            GpuSampler linearSampler = RenderSystem.getSamplerCache().get(FilterMode.LINEAR);
            ShapeIndexBuffer shapeIndices = RenderSystem.getSequentialBuffer(DrawMode.QUADS);
            GpuBuffer indexBuffer = quadCount > 0 ? shapeIndices.getIndexBuffer(quadCount * 6) : null;
            RenderPass pass = encoder.createRenderPass(
               () -> "KOTH X-Ray " + this.name + " (bodies)", this.ownerView, OptionalInt.of(0), this.depthView, OptionalDouble.of(1.0)
            );

            try {
               if (vertexBuffer != null) {
                  pass.setPipeline(XRayPipelines.DEPTH);
                  pass.setUniform("KothXRay", uniforms);
                  pass.bindTexture("SceneDepthSampler", sceneDepth, nearestSampler);
                  pass.setVertexBuffer(0, vertexBuffer);
                  pass.setIndexBuffer(indexBuffer, shapeIndices.getIndexType());
                  drawRuns(pass, runs);
               }
            } catch (Throwable depthFailure) {
               if (pass != null) {
                  try {
                     pass.close();
                  } catch (Throwable depthSuppressed) {
                     depthFailure.addSuppressed(depthSuppressed);
                  }
               }

               throw depthFailure;
            }

            if (pass != null) {
               pass.close();
            }

            pass = encoder.createRenderPass(() -> "KOTH X-Ray " + this.name, this.pictureView, OptionalInt.of(-1));

            try {
               pass.setUniform("KothXRay", uniforms);
               pass.bindTexture("SceneDepthSampler", sceneDepth, nearestSampler);
               pass.bindTexture("TerrainDepthSampler", terrainDepth, nearestSampler);
               pass.bindTexture("BodyDepthSampler", this.depthView, nearestSampler);
               pass.bindTexture("BodySampler", this.ownerView, nearestSampler);
               if (frame.style == 0 && vertexBuffer != null) {
                  pass.setPipeline(XRayPipelines.FILM);
                  pass.setVertexBuffer(0, vertexBuffer);
                  pass.setIndexBuffer(indexBuffer, shapeIndices.getIndexType());
                  drawRuns(pass, runs);
               }

               pass.setUniform("KothXRayBones", bones);
               if (frame.style == 2) {
                  pass.setPipeline(XRayPipelines.LINES);
                  pass.draw(0, frame.bodies * (XRayBones.lines().size() + XRayBones.joints().size()) * 6);
               } else {
                  pass.setPipeline(XRayPipelines.BONES);
                  pass.draw(0, frame.bodies * XRayBones.solids().size() * 36);
               }
            } catch (Throwable bodyFailure) {
               if (pass != null) {
                  try {
                     pass.close();
                  } catch (Throwable bodySuppressed) {
                     bodyFailure.addSuppressed(bodySuppressed);
                  }
               }

               throw bodyFailure;
            }

            if (pass != null) {
               pass.close();
            }

            pass = encoder.createRenderPass(() -> "KOTH X-Ray " + this.name + " glow source", this.haloAView, OptionalInt.of(0));

            try {
               pass.setPipeline(XRayPipelines.HALO_SOURCE);
               pass.bindTexture("HaloSampler", this.pictureView, nearestSampler);
               pass.draw(0, 3);
            } catch (Throwable glowSourceFailure) {
               if (pass != null) {
                  try {
                     pass.close();
                  } catch (Throwable glowSourceSuppressed) {
                     glowSourceFailure.addSuppressed(glowSourceSuppressed);
                  }
               }

               throw glowSourceFailure;
            }

            if (pass != null) {
               pass.close();
            }

            pass = encoder.createRenderPass(() -> "KOTH X-Ray " + this.name + " glow across", this.haloBView, OptionalInt.empty());

            try {
               pass.setPipeline(XRayPipelines.HALO_BLUR_X);
               pass.bindTexture("HaloSampler", this.haloAView, linearSampler);
               pass.draw(0, 3);
            } catch (Throwable glowBlurXFailure) {
               if (pass != null) {
                  try {
                     pass.close();
                  } catch (Throwable glowBlurXSuppressed) {
                     glowBlurXFailure.addSuppressed(glowBlurXSuppressed);
                  }
               }

               throw glowBlurXFailure;
            }

            if (pass != null) {
               pass.close();
            }

            pass = encoder.createRenderPass(() -> "KOTH X-Ray " + this.name + " glow down", this.haloAView, OptionalInt.empty());

            try {
               pass.setPipeline(XRayPipelines.HALO_BLUR_Y);
               pass.bindTexture("HaloSampler", this.haloBView, linearSampler);
               pass.draw(0, 3);
            } catch (Throwable glowBlurYFailure) {
               if (pass != null) {
                  try {
                     pass.close();
                  } catch (Throwable glowBlurYSuppressed) {
                     glowBlurYFailure.addSuppressed(glowBlurYSuppressed);
                  }
               }

               throw glowBlurYFailure;
            }

            if (pass != null) {
               pass.close();
            }

            pass = encoder.createRenderPass(() -> "KOTH X-Ray " + this.name + " over the image", colorView, OptionalInt.empty());

            try {
               pass.setPipeline(handMask != null ? XRayPipelines.COMPOSITE_HAND : XRayPipelines.COMPOSITE);
               pass.setUniform("KothXRay", uniforms);
               pass.bindTexture("AccumSampler", this.pictureView, nearestSampler);
               pass.bindTexture("HaloSampler", this.haloAView, linearSampler);
               if (handMask != null) {
                  pass.bindTexture("HandMaskSampler", handMask, nearestSampler);
               }

               pass.draw(0, 3);
            } catch (Throwable compositeFailure) {
               if (pass != null) {
                  try {
                     pass.close();
                  } catch (Throwable compositeSuppressed) {
                     compositeFailure.addSuppressed(compositeSuppressed);
                  }
               }

               throw compositeFailure;
            }

            if (pass != null) {
               pass.close();
            }
         } finally {
            if (query != null) {
               encoder.timerQueryEnd(query);
               pendingQuery = query;
            }
         }

         if (timed) {
            timingCpu = timingCpu + (System.nanoTime() - startNanos) / 1000000.0;
            timingBodies = timingBodies + frame.bodies;
         }
      }
   }

   private static void drawRuns(RenderPass pass, List<XRayGeometry.Run> runs) {
      int indexOffset = 0;

      for (XRayGeometry.Run run : runs) {
         pass.bindTexture("Sampler0", run.texture().textureView(), run.texture().sampler());
         pass.drawIndexed(indexOffset, 0, run.count() / 4 * 6, 1);
         indexOffset += run.count();
      }
   }

   void stage(XRayFrame frame, XRayGeometry geometry, GpuTextureView colorView, GpuTextureView depthView, int width, int height) {
      GpuDevice device = RenderSystem.getDevice();
      CommandEncoder commandEncoder = device.createCommandEncoder();
      this.ensure(device, width, height);
      GpuBuffer uniforms = this.uniformBuffers[this.turn ^ 1];
      this.writeUniforms(commandEncoder, uniforms, frame, width, height);
      List<XRayGeometry.Run> runs = geometry.runs();
      GpuBuffer vertexBuffer = runs.isEmpty() ? null : this.upload(device, commandEncoder, geometry);
      int quadCount = 0;

      for (XRayGeometry.Run run : runs) {
         quadCount = Math.max(quadCount, run.count() / 4);
      }

      GpuBuffer themeUniforms = ClientBridge.themeUniforms();
      RenderPass renderPass = commandEncoder.createRenderPass(() -> "KOTH X-Ray preview stage", colorView, OptionalInt.of(-16777216), depthView, OptionalDouble.of(1.0));

      try {
         renderPass.setUniform("KothXRay", uniforms);
         renderPass.setUniform("KothTheme", themeUniforms);
         renderPass.setPipeline(XRayPipelines.STAGE);
         renderPass.draw(0, 3);
         if (vertexBuffer != null) {
            ShapeIndexBuffer sequentialBuffer = RenderSystem.getSequentialBuffer(DrawMode.QUADS);
            renderPass.setPipeline(XRayPipelines.SKIN);
            renderPass.setVertexBuffer(0, vertexBuffer);
            renderPass.setIndexBuffer(sequentialBuffer.getIndexBuffer(quadCount * 6), sequentialBuffer.getIndexType());
            drawRuns(renderPass, runs);
         }
      } catch (Throwable error) {
         if (renderPass != null) {
            try {
               renderPass.close();
            } catch (Throwable suppressed) {
               error.addSuppressed(suppressed);
            }
         }

         throw error;
      }

      if (renderPass != null) {
         renderPass.close();
      }
   }

   private GpuBuffer upload(GpuDevice device, CommandEncoder encoder, XRayGeometry geometry) {
      BufferBuilder bufferBuilder = new BufferBuilder(this.bytes, DrawMode.QUADS, VertexFormats.POSITION_TEXTURE_COLOR_NORMAL);
      float[] source = geometry.data();
      int[] meta = geometry.meta();
      int vertexCount = 0;

      for (XRayGeometry.Run run : geometry.runs()) {
         for (int index = run.first(); index < run.first() + run.count(); index++) {
            int base = index * 8;
            int color = meta[index];
            bufferBuilder.vertex(source[base], source[base + 1], source[base + 2])
               .texture(source[base + 3], source[base + 4])
               .color(color & 0xFF, color >> 8 & 0xFF, 0, 255)
               .normal(source[base + 5], source[base + 6], source[base + 7]);
         }

         vertexCount += run.count();
      }

      int vertexSize = VertexFormats.POSITION_TEXTURE_COLOR_NORMAL.getVertexSize();
      long byteSize = (long)vertexCount * vertexSize;
      GpuBuffer vertexBuffer = this.vertexBuffers[this.turn];
      if (vertexBuffer == null || vertexBuffer.size() < byteSize) {
         long capacity = 65536L;

         while (capacity < byteSize) {
            capacity <<= 1;
         }

         if (vertexBuffer != null) {
            vertexBuffer.close();
         }

         vertexBuffer = device.createBuffer(() -> "KOTH X-Ray " + this.name + " vertices", 40, capacity);
         this.vertexBuffers[this.turn] = vertexBuffer;
      }

      BuiltBuffer end = bufferBuilder.end();

      try {
         encoder.writeToBuffer(vertexBuffer.slice(0L, byteSize), end.getBuffer());
      } catch (Throwable error) {
         if (end != null) {
            try {
               end.close();
            } catch (Throwable suppressed) {
               error.addSuppressed(suppressed);
            }
         }

         throw error;
      }

      if (end != null) {
         end.close();
      }

      return vertexBuffer;
   }

   private void writeUniforms(CommandEncoder encoder, GpuBuffer uniforms, XRayFrame frame, int width, int height) {
      float[] palette = frame.palette;
      Std140Builder putVec = Std140Builder.intoBuffer(this.uniformStaging.clear())
         .putMat4f(frame.viewProj)
         .putMat4f(frame.inverse)
         .putVec4(width, height, frame.time, Math.max(0.75F, height / 1080.0F))
         .putVec4(frame.style, frame.glow, frame.skin, frame.walls ? 1.0F : 0.0F)
         .putVec4(palette[0], palette[1], palette[2], frame.scan ? 1.0F : 0.0F)
         .putVec4(palette[3], palette[4], palette[5], frame.focal)
         .putVec4(palette[6], palette[7], palette[8], frame.terrain ? 1.0F : 0.0F);
      float[] info = frame.info;

      for (int i = 0; i < 64; i++) {
         putVec.putVec4(info[i * 4], info[i * 4 + 1], info[i * 4 + 2], info[i * 4 + 3]);
      }

      for (int j = 0; j < 192; j++) {
         putVec.putMat4f(frame.parts[j]);
      }

      for (int k = 0; k < 192; k++) {
         putVec.putVec4(frame.eyes[k]);
      }

      encoder.writeToBuffer(uniforms.slice(), putVec.get());
   }

   private static void ensureBones(GpuDevice device, CommandEncoder encoder) {
      if (bones == null) {
         ByteBuffer memAlloc = MemoryUtil.memAlloc(BONES_SIZE);

         try {
            Std140Builder intoBuffer = Std140Builder.intoBuffer(memAlloc);
            float[] packed = XRayBones.packed();

            for (int index = 0; index < packed.length; index += 4) {
               intoBuffer.putVec4(packed[index], packed[index + 1], packed[index + 2], packed[index + 3]);
            }

            for (XRayBones.Line line : XRayBones.lines()) {
               intoBuffer.putVec4(line.ax(), line.ay(), line.az(), line.partA());
               intoBuffer.putVec4(line.bx(), line.by(), line.bz(), line.partB());
            }

            for (XRayBones.Joint joint : XRayBones.joints()) {
               intoBuffer.putVec4(joint.x(), joint.y(), joint.z(), joint.part());
               intoBuffer.putVec4(joint.size(), joint.ring() ? 1.0F : 0.0F, 0.0F, 0.0F);
            }

            GpuBuffer buffer = device.createBuffer(() -> "KOTH X-Ray skeleton", 136, BONES_SIZE);
            encoder.writeToBuffer(buffer.slice(), intoBuffer.get());
            bones = buffer;
         } finally {
            MemoryUtil.memFree(memAlloc);
         }
      }
   }

   private void ensure(GpuDevice device, int width, int height) {
      if (this.uniformStaging == null) {
         for (int i = 0; i < 2; i++) {
            this.uniformBuffers[i] = device.createBuffer(() -> "KOTH X-Ray " + this.name + " uniforms", 136, 16592L);
         }

         this.uniformStaging = MemoryUtil.memAlloc(16592);
      }

      if (this.picture == null || this.width != width || this.height != height) {
         this.release();
         this.picture = device.createTexture(() -> "KOTH X-Ray " + this.name + " picture", 12, TextureFormat.RGBA8, width, height, 1, 1);
         this.pictureView = device.createTextureView(this.picture);
         this.depth = device.createTexture(() -> "KOTH X-Ray " + this.name + " depth", 12, TextureFormat.DEPTH32, width, height, 1, 1);
         this.depthView = device.createTextureView(this.depth);
         this.owner = device.createTexture(() -> "KOTH X-Ray " + this.name + " bodies", 12, TextureFormat.RGBA8, width, height, 1, 1);
         this.ownerView = device.createTextureView(this.owner);
         int haloWidth = Math.max(1, width / 4);
         int haloHeight = Math.max(1, height / 4);
         this.haloA = device.createTexture(() -> "KOTH X-Ray " + this.name + " glow", 12, TextureFormat.RGBA8, haloWidth, haloHeight, 1, 1);
         this.haloAView = device.createTextureView(this.haloA);
         this.haloB = device.createTexture(() -> "KOTH X-Ray " + this.name + " glow blur", 12, TextureFormat.RGBA8, haloWidth, haloHeight, 1, 1);
         this.haloBView = device.createTextureView(this.haloB);
         this.width = width;
         this.height = height;
      }
   }

   private void release() {
      if (this.pictureView != null) {
         this.pictureView.close();
         this.picture.close();
         this.depthView.close();
         this.depth.close();
         this.ownerView.close();
         this.owner.close();
         this.haloAView.close();
         this.haloA.close();
         this.haloBView.close();
         this.haloB.close();
         this.pictureView = this.depthView = this.ownerView = this.haloAView = this.haloBView = null;
         this.picture = this.depth = this.owner = this.haloA = this.haloB = null;
      }
   }

   static void setTiming(boolean enabled) {
      timing = enabled;
      timingCpu = 0.0;
      timingGpu = 0.0;
      timingBodies = 0;
      timingFrames = 0;
   }

   @Nullable
   private static GpuQuery beginTiming(CommandEncoder encoder) {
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
                  "KOTH X-Ray: {} ms CPU, {} ms GPU per frame ({} bodies on average)",
                  new Object[]{
                     String.format(Locale.ROOT, "%.3f", timingCpu / timingFrames),
                     String.format(Locale.ROOT, "%.3f", timingGpu / timingFrames),
                     String.format(Locale.ROOT, "%.1f", (double)timingBodies / timingFrames)
                  }
               );
            timingCpu = 0.0;
            timingGpu = 0.0;
            timingBodies = 0;
            timingFrames = 0;
         }
      }

      return encoder.timerQueryBegin();
   }
}
