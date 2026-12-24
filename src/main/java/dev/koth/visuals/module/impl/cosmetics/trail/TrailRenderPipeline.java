package dev.koth.visuals.module.impl.cosmetics.trail;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderPipeline.Builder;
import com.mojang.blaze3d.pipeline.RenderPipeline.Snippet;
import com.mojang.blaze3d.platform.DepthTestFunction;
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
import dev.koth.visuals.render.VertexFormats;
import java.nio.ByteBuffer;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import net.minecraft.client.gl.SimpleFramebuffer;
import net.minecraft.client.gl.UniformType;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import dev.koth.visuals.annotations.Nullable;
import org.lwjgl.system.MemoryUtil;

final class TrailRenderPipeline {
   static final VertexFormat FORMAT = VertexFormat.builder()
      .add("Head", VertexFormats.POS_LOCAL)
      .add("Tail", VertexFormats.UV_SIZE)
      .add("Width", VertexFormats.RADII)
      .add("Life", VertexFormats.PARAMS)
      .add("Extra", VertexFormats.CLIP)
      .add("Color", VertexFormatElement.COLOR)
      .build();
   static final int VERTEX = FORMAT.getVertexSize();
   static final int QUAD = VERTEX * 4;
   private static final int UBO_SIZE = 240;
   static final RenderPipeline WORLD = layer("trail", false);
   static final RenderPipeline PREVIEW = layer("trail_preview", true);
   static final RenderPipeline COMPOSITE = RenderPipeline.builder(new Snippet[0])
      .withLocation(KothBase.id("pipeline/trail_composite"))
      .withVertexShader(KothBase.id("core/trail_composite"))
      .withFragmentShader(KothBase.id("core/trail_composite"))
      .withSampler("LayerSampler")
      .withBlend(BlendFunction.TRANSLUCENT_PREMULTIPLIED_ALPHA)
      .withDepthWrite(false)
      .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
      .withCull(false)
      .withVertexFormat(net.minecraft.client.render.VertexFormats.EMPTY, DrawMode.TRIANGLES)
      .build();
   @Nullable
   private static GpuTexture layerColor;
   @Nullable
   private static GpuTexture layerDepth;
   @Nullable
   private static GpuTextureView layerColorView;
   @Nullable
   private static GpuTextureView layerDepthView;
   private static int layerWidth;
   private static int layerHeight;

   private TrailRenderPipeline() {
   }

   private static RenderPipeline layer(String text, boolean preview) {
      Builder withVertexFormat = RenderPipeline.builder(new Snippet[0])
         .withLocation(KothBase.id("pipeline/" + text))
         .withVertexShader(KothBase.id("core/trail"))
         .withFragmentShader(KothBase.id("core/trail"))
         .withUniform("KothTrail", UniformType.UNIFORM_BUFFER)
         .withoutBlend()
         .withDepthWrite(true)
         .withDepthTestFunction(DepthTestFunction.LESS_DEPTH_TEST)
         .withCull(false)
         .withVertexFormat(FORMAT, DrawMode.QUADS);
      if (preview) {
         withVertexFormat.withShaderDefine("TRAIL_PREVIEW");
      } else {
         withVertexFormat.withUniform("Fog", UniformType.UNIFORM_BUFFER).withSampler("DepthSampler");
      }

      return withVertexFormat.build();
   }

   static boolean ready(RenderPipeline pipeline) {
      GpuDevice device = RenderSystem.getDevice();
      return device.precompilePipeline(pipeline).isValid() && (pipeline != WORLD || device.precompilePipeline(COMPOSITE).isValid());
   }

   static void drawWorld(
      TrailRenderPipeline.TrailPipeline geometry, TrailRenderPipeline.TrailUniforms uniformData, GpuTextureView colorView, GpuTextureView depthView, GpuBufferSlice fogUniforms, @Nullable GpuQuery gpuQuery
   ) {
      int quadCount = geometry.quads();
      if (quadCount != 0) {
         GpuDevice device = RenderSystem.getDevice();
         CommandEncoder commandEncoder = device.createCommandEncoder();
         int width = colorView.getWidth(0);
         int height = colorView.getHeight(0);
         ensureLayer(device, width, height);
         geometry.upload(device, commandEncoder, uniformData, (float)width, (float)height);
         ShapeIndexBuffer sequentialBuffer = RenderSystem.getSequentialBuffer(DrawMode.QUADS);
         GpuBuffer indexBuffer = sequentialBuffer.getIndexBuffer(quadCount * 6);

         try {
            RenderPass renderPass = commandEncoder.createRenderPass(() -> "KOTH trail", layerColorView, OptionalInt.of(0), layerDepthView, OptionalDouble.of(1.0));

            try {
               renderPass.setPipeline(WORLD);
               renderPass.setUniform("KothTrail", geometry.uniforms);
               renderPass.setUniform("Fog", fogUniforms);
               renderPass.bindTexture("DepthSampler", depthView, RenderSystem.getSamplerCache().get(FilterMode.NEAREST));
               renderPass.setVertexBuffer(0, geometry.vertexBuffer);
               renderPass.setIndexBuffer(indexBuffer, sequentialBuffer.getIndexType());
               renderPass.drawIndexed(0, 0, quadCount * 6, 1);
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

            renderPass = commandEncoder.createRenderPass(() -> "KOTH trail composite", colorView, OptionalInt.empty());

            try {
               renderPass.setPipeline(COMPOSITE);
               renderPass.bindTexture("LayerSampler", layerColorView, RenderSystem.getSamplerCache().get(FilterMode.NEAREST));
               renderPass.draw(0, 6);
            } catch (Throwable compositeThrowable) {
               if (renderPass != null) {
                  try {
                     renderPass.close();
                  } catch (Throwable compositeSuppressed) {
                     compositeThrowable.addSuppressed(compositeSuppressed);
                  }
               }

               throw compositeThrowable;
            }

            if (renderPass != null) {
               renderPass.close();
            }
         } finally {
            if (gpuQuery != null) {
               commandEncoder.timerQueryEnd(gpuQuery);
            }
         }
      }
   }

   static void drawPreview(TrailRenderPipeline.TrailPipeline geometry, TrailRenderPipeline.TrailUniforms uniformData, SimpleFramebuffer simpleFramebuffer) {
      GpuDevice device = RenderSystem.getDevice();
      CommandEncoder commandEncoder = device.createCommandEncoder();
      GpuTextureView colorView = simpleFramebuffer.getColorAttachmentView();
      GpuTextureView depthView = simpleFramebuffer.getDepthAttachmentView();
      if (colorView != null && depthView != null) {
         int quadCount = geometry.quads();
         if (quadCount == 0) {
            commandEncoder.clearColorTexture(colorView.texture(), 0);
         } else {
            geometry.upload(device, commandEncoder, uniformData, (float)colorView.getWidth(0), (float)colorView.getHeight(0));
            ShapeIndexBuffer sequentialBuffer = RenderSystem.getSequentialBuffer(DrawMode.QUADS);
            GpuBuffer indexBuffer = sequentialBuffer.getIndexBuffer(quadCount * 6);
            RenderPass renderPass = commandEncoder.createRenderPass(() -> "KOTH trail " + geometry.name, colorView, OptionalInt.of(0), depthView, OptionalDouble.of(1.0));

            try {
               renderPass.setPipeline(PREVIEW);
               renderPass.setUniform("KothTrail", geometry.uniforms);
               renderPass.setVertexBuffer(0, geometry.vertexBuffer);
               renderPass.setIndexBuffer(indexBuffer, sequentialBuffer.getIndexType());
               renderPass.drawIndexed(0, 0, quadCount * 6, 1);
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
      }
   }

   private static void ensureLayer(GpuDevice device, int width, int height) {
      if (layerColor == null || layerWidth != width || layerHeight != height) {
         closeLayer();
         int usage = 12;
         layerColor = device.createTexture(() -> "KOTH trail layer", usage, TextureFormat.RGBA8, width, height, 1, 1);
         layerDepth = device.createTexture(() -> "KOTH trail layer depth", usage, TextureFormat.DEPTH32, width, height, 1, 1);
         layerColorView = device.createTextureView(layerColor);
         layerDepthView = device.createTextureView(layerDepth);
         layerWidth = width;
         layerHeight = height;
      }
   }

   static void closeLayer() {
      if (layerColorView != null) {
         layerColorView.close();
      }

      if (layerDepthView != null) {
         layerDepthView.close();
      }

      if (layerColor != null) {
         layerColor.close();
      }

      if (layerDepth != null) {
         layerDepth.close();
      }

      layerDepth = null;
      layerColor = null;
      layerDepthView = null;
      layerColorView = null;
      layerHeight = 0;
      layerWidth = 0;
   }

   private static float channel(int packedColor, int shift) {
      return (packedColor >>> shift & 0xFF) / 255.0F;
   }

   static final class TrailPipeline implements TrailGeometry.VertexSink, AutoCloseable {
      private final String name;
      private ByteBuffer vertices = MemoryUtil.memAlloc(TrailRenderPipeline.QUAD * 512);
      @Nullable
      private GpuBuffer vertexBuffer;
      @Nullable
      private GpuBuffer uniforms;
      @Nullable
      private ByteBuffer staging;
      private int vertexCount;

      TrailPipeline(String name) {
         this.name = name;
      }

      void reset() {
         this.vertices.clear();
         this.vertexCount = 0;
      }

      int quads() {
         return this.vertexCount / 4;
      }

      String dump() {
         StringBuilder builder = new StringBuilder();

         for (int vertexIndex = 0; vertexIndex < this.vertexCount; vertexIndex++) {
            int offset = vertexIndex * TrailRenderPipeline.VERTEX;

            for (int component = 0; component < 20; component++) {
               builder.append(this.vertices.getFloat(offset + component * 4)).append(' ');
            }

            builder.append(Integer.toHexString(this.vertices.getInt(offset + 80))).append('\n');
         }

         return builder.toString();
      }

      @Override
      public void vertex(float[] vertexData, int color) {
         if (this.vertices.remaining() < TrailRenderPipeline.VERTEX) {
            this.vertices = MemoryUtil.memRealloc(this.vertices, this.vertices.capacity() * 2);
         }

         for (int component = 0; component < 20; component++) {
            this.vertices.putFloat(vertexData[component]);
         }

         this.vertices.put((byte)(color >> 16)).put((byte)(color >> 8)).put((byte)color).put((byte)(color >>> 24));
         this.vertexCount++;
      }

      private void upload(GpuDevice device, CommandEncoder commandEncoder, TrailRenderPipeline.TrailUniforms uniformData, float width, float height) {
         int byteSize = this.vertexCount * TrailRenderPipeline.VERTEX;
         if (this.vertexBuffer == null || this.vertexBuffer.size() < byteSize) {
            if (this.vertexBuffer != null) {
               this.vertexBuffer.close();
            }

            int capacity = Math.max(byteSize + byteSize / 2, TrailRenderPipeline.QUAD * 1024);
            this.vertexBuffer = device.createBuffer(() -> "KOTH trail " + this.name, 40, capacity);
         }

         if (this.uniforms == null) {
            this.uniforms = device.createBuffer(() -> "KOTH trail " + this.name + " uniforms", 136, 240L);
            this.staging = MemoryUtil.memAlloc(240);
         }

         ByteBuffer vertexData = this.vertices.duplicate().flip();
         commandEncoder.writeToBuffer(this.vertexBuffer.slice(0L, byteSize), vertexData);
         int[] palette = uniformData.palette;
         Std140Builder builder = Std140Builder.intoBuffer(this.staging.clear())
            .putMat4f(uniformData.viewProj)
            .putMat4f(uniformData.inverse)
            .putVec4(width, height, uniformData.time, uniformData.glow)
            .putVec4(uniformData.right.x, uniformData.right.y, uniformData.right.z, uniformData.focal)
            .putVec4(uniformData.up.x, uniformData.up.y, uniformData.up.z, 0.0F)
            .putVec4(
               TrailRenderPipeline.channel(palette[0], 16), TrailRenderPipeline.channel(palette[0], 8), TrailRenderPipeline.channel(palette[0], 0), uniformData.style.ordinal()
            )
            .putVec4(TrailRenderPipeline.channel(palette[1], 16), TrailRenderPipeline.channel(palette[1], 8), TrailRenderPipeline.channel(palette[1], 0), uniformData.size)
            .putVec4(TrailRenderPipeline.channel(palette[2], 16), TrailRenderPipeline.channel(palette[2], 8), TrailRenderPipeline.channel(palette[2], 0), 0.0F)
            .putVec4(uniformData.widest, uniformData.furthest, uniformData.thinnest, uniformData.nearFade);
         commandEncoder.writeToBuffer(this.uniforms.slice(), builder.get());
      }

      @Override
      public void close() {
         if (this.vertexBuffer != null) {
            this.vertexBuffer.close();
            this.vertexBuffer = null;
         }

         if (this.uniforms != null) {
            this.uniforms.close();
            this.uniforms = null;
         }

         if (this.staging != null) {
            MemoryUtil.memFree(this.staging);
            this.staging = null;
         }

         MemoryUtil.memFree(this.vertices);
         this.vertices = MemoryUtil.memAlloc(TrailRenderPipeline.QUAD * 16);
      }
   }

   static final class TrailUniforms {
      final Matrix4f viewProj = new Matrix4f();
      final Matrix4f inverse = new Matrix4f();
      final Vector3f right = new Vector3f(1.0F, 0.0F, 0.0F);
      final Vector3f up = new Vector3f(0.0F, 1.0F, 0.0F);
      float time;
      float glow = 0.6F;
      float size = 1.0F;
      float focal = 500.0F;
      TrailStyle style = TrailStyle.LINE;
      final int[] palette = new int[3];
      float widest = 12.0F;
      float furthest = 70.0F;
      float thinnest = 0.7F;
      float nearFade = 1.2F;
   }
}
