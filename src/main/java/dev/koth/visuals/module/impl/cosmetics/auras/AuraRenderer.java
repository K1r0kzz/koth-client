package dev.koth.visuals.module.impl.cosmetics.auras;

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

final class AuraRenderer {
   static final VertexFormat FORMAT = VertexFormat.builder()
      .add("Head", VertexFormats.POS_LOCAL)
      .add("Tail", VertexFormats.UV_SIZE)
      .add("Width", VertexFormats.RADII)
      .add("Shade", VertexFormats.PARAMS)
      .add("Color", VertexFormatElement.COLOR)
      .add("Color2", VertexFormats.SECOND_COLOR)
      .build();
   static final int VERTEX = FORMAT.getVertexSize();
   static final int QUAD = VERTEX * 4;
   private static final int UBO_SIZE = 192;
   static final RenderPipeline WORLD = layer("aura", false);
   static final RenderPipeline PREVIEW = layer("aura_preview", true);
   static final RenderPipeline COMPOSITE = RenderPipeline.builder(new Snippet[0])
      .withLocation(KothBase.id("pipeline/aura_composite"))
      .withVertexShader(KothBase.id("core/aura_composite"))
      .withFragmentShader(KothBase.id("core/aura_composite"))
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

   private AuraRenderer() {
   }

   private static RenderPipeline layer(String text, boolean shouldWithShaderDefine) {
      Builder withVertexFormat = RenderPipeline.builder(new Snippet[0])
         .withLocation(KothBase.id("pipeline/" + text))
         .withVertexShader(KothBase.id("core/aura"))
         .withFragmentShader(KothBase.id("core/aura"))
         .withUniform("KothAura", UniformType.UNIFORM_BUFFER)
         .withoutBlend()
         .withDepthWrite(true)
         .withDepthTestFunction(DepthTestFunction.LESS_DEPTH_TEST)
         .withCull(false)
         .withVertexFormat(FORMAT, DrawMode.QUADS);
      if (shouldWithShaderDefine) {
         withVertexFormat.withShaderDefine("AURA_PREVIEW");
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
      AuraRenderer.Batch batch, AuraRenderer.Frame frame, GpuTextureView colorView, GpuTextureView depthView, GpuBufferSlice fog, @Nullable GpuQuery query
   ) {
      int quads = batch.quads();
      if (quads != 0) {
         GpuDevice device = RenderSystem.getDevice();
         CommandEncoder commandEncoder = device.createCommandEncoder();
         int width = colorView.getWidth(0);
         int height = colorView.getHeight(0);
         ensureLayer(device, width, height);
         batch.upload(device, commandEncoder, frame, (float)width, (float)height);
         ShapeIndexBuffer sequentialBuffer = RenderSystem.getSequentialBuffer(DrawMode.QUADS);
         GpuBuffer indexBuffer = sequentialBuffer.getIndexBuffer(quads * 6);

         try {
            RenderPass renderPass = commandEncoder.createRenderPass(() -> "KOTH aura", layerColorView, OptionalInt.of(0), layerDepthView, OptionalDouble.of(1.0));

            try {
               renderPass.setPipeline(WORLD);
               renderPass.setUniform("KothAura", batch.uniforms);
               renderPass.setUniform("Fog", fog);
               renderPass.bindTexture("DepthSampler", depthView, RenderSystem.getSamplerCache().get(FilterMode.NEAREST));
               renderPass.setVertexBuffer(0, batch.vertexBuffer);
               renderPass.setIndexBuffer(indexBuffer, sequentialBuffer.getIndexType());
               renderPass.drawIndexed(0, 0, quads * 6, 1);
            } catch (Throwable error) {
               if (renderPass != null) {
                  try {
                     renderPass.close();
                  } catch (Throwable drawWorldError) {
                     error.addSuppressed(drawWorldError);
                  }
               }

               throw error;
            }

            if (renderPass != null) {
               renderPass.close();
            }

            renderPass = commandEncoder.createRenderPass(() -> "KOTH aura composite", colorView, OptionalInt.empty());

            try {
               renderPass.setPipeline(COMPOSITE);
               renderPass.bindTexture("LayerSampler", layerColorView, RenderSystem.getSamplerCache().get(FilterMode.NEAREST));
               renderPass.draw(0, 6);
            } catch (Throwable error) {
               if (renderPass != null) {
                  try {
                     renderPass.close();
                  } catch (Throwable drawWorldError) {
                     error.addSuppressed(drawWorldError);
                  }
               }

               throw error;
            }

            if (renderPass != null) {
               renderPass.close();
            }
         } finally {
            if (query != null) {
               commandEncoder.timerQueryEnd(query);
            }
         }
      }
   }

   static void drawPreview(AuraRenderer.Batch batch, AuraRenderer.Frame frame, SimpleFramebuffer simpleFramebuffer) {
      GpuDevice device = RenderSystem.getDevice();
      CommandEncoder commandEncoder = device.createCommandEncoder();
      GpuTextureView colorAttachmentView = simpleFramebuffer.getColorAttachmentView();
      GpuTextureView depthAttachmentView = simpleFramebuffer.getDepthAttachmentView();
      if (colorAttachmentView != null && depthAttachmentView != null) {
         int quads = batch.quads();
         if (quads == 0) {
            commandEncoder.clearColorTexture(colorAttachmentView.texture(), 0);
         } else {
            batch.upload(device, commandEncoder, frame, (float)colorAttachmentView.getWidth(0), (float)colorAttachmentView.getHeight(0));
            ShapeIndexBuffer sequentialBuffer = RenderSystem.getSequentialBuffer(DrawMode.QUADS);
            GpuBuffer indexBuffer = sequentialBuffer.getIndexBuffer(quads * 6);
            RenderPass renderPass = commandEncoder.createRenderPass(() -> "KOTH aura " + batch.name, colorAttachmentView, OptionalInt.of(0), depthAttachmentView, OptionalDouble.of(1.0));

            try {
               renderPass.setPipeline(PREVIEW);
               renderPass.setUniform("KothAura", batch.uniforms);
               renderPass.setVertexBuffer(0, batch.vertexBuffer);
               renderPass.setIndexBuffer(indexBuffer, sequentialBuffer.getIndexType());
               renderPass.drawIndexed(0, 0, quads * 6, 1);
            } catch (Throwable error) {
               if (renderPass != null) {
                  try {
                     renderPass.close();
                  } catch (Throwable drawPreviewError) {
                     error.addSuppressed(drawPreviewError);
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
         layerColor = device.createTexture(() -> "KOTH aura layer", usage, TextureFormat.RGBA8, width, height, 1, 1);
         layerDepth = device.createTexture(() -> "KOTH aura layer depth", usage, TextureFormat.DEPTH32, width, height, 1, 1);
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

   static final class Batch implements AuraGeometry.VertexSink, AutoCloseable {
      private final String name;
      private ByteBuffer vertices = MemoryUtil.memAlloc(AuraRenderer.QUAD * 256);
      @Nullable
      private GpuBuffer vertexBuffer;
      @Nullable
      private GpuBuffer uniforms;
      @Nullable
      private ByteBuffer staging;
      private int vertexCount;

      Batch(String name) {
         this.name = name;
      }

      void reset() {
         this.vertices.clear();
         this.vertexCount = 0;
      }

      int quads() {
         return this.vertexCount / 4;
      }

      @Override
      public void vertex(float[] point, int column, int row) {
         if (this.vertices.remaining() < AuraRenderer.VERTEX) {
            this.vertices = MemoryUtil.memRealloc(this.vertices, this.vertices.capacity() * 2);
         }

         for (int i = 0; i < 16; i++) {
            this.vertices.putFloat(point[i]);
         }

         this.vertices.put((byte)(column >> 16)).put((byte)(column >> 8)).put((byte)column).put((byte)-1);
         this.vertices.put((byte)(row >> 16)).put((byte)(row >> 8)).put((byte)row).put((byte)-1);
         this.vertexCount++;
      }

      private void upload(GpuDevice device, CommandEncoder commandEncoder, AuraRenderer.Frame frame, float width, float height) {
         int vertexCount = this.vertexCount * AuraRenderer.VERTEX;
         if (this.vertexBuffer == null || this.vertexBuffer.size() < vertexCount) {
            if (this.vertexBuffer != null) {
               this.vertexBuffer.close();
            }

            int size = Math.max(vertexCount + vertexCount / 2, AuraRenderer.QUAD * 512);
            this.vertexBuffer = device.createBuffer(() -> "KOTH aura " + this.name, 40, size);
         }

         if (this.uniforms == null) {
            this.uniforms = device.createBuffer(() -> "KOTH aura " + this.name + " uniforms", 136, 192L);
            this.staging = MemoryUtil.memAlloc(192);
         }

         ByteBuffer flip = this.vertices.duplicate().flip();
         commandEncoder.writeToBuffer(this.vertexBuffer.slice(0L, vertexCount), flip);
         Std140Builder putVec = Std140Builder.intoBuffer(this.staging.clear())
            .putMat4f(frame.viewProj)
            .putMat4f(frame.inverse)
            .putVec4(width, height, frame.time, frame.glow)
            .putVec4(frame.widest, frame.furthest, frame.thinnest, frame.focal)
            .putVec4(frame.nearGone, frame.nearWhole, frame.side, frame.split)
            .putVec4(frame.forward.x, frame.forward.y, frame.forward.z, 0.0F);
         commandEncoder.writeToBuffer(this.uniforms.slice(), putVec.get());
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
         this.vertices = MemoryUtil.memAlloc(AuraRenderer.QUAD * 16);
      }
   }

   static final class Frame {
      final Matrix4f viewProj = new Matrix4f();
      final Matrix4f inverse = new Matrix4f();
      final Vector3f forward = new Vector3f(0.0F, 0.0F, -1.0F);
      float time;
      float glow = 0.65F;
      float focal = 500.0F;
      float widest = 12.0F;
      float furthest = 70.0F;
      float thinnest = 0.7F;
      float nearGone = 0.05F;
      float nearWhole = 0.1F;
      float side;
      float split;
   }
}
