package dev.koth.visuals.render.esp;

import com.mojang.blaze3d.buffers.GpuBuffer;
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
import net.minecraft.client.gl.UniformType;
import dev.koth.visuals.annotations.Nullable;
import org.lwjgl.system.MemoryUtil;

final class EspPipeline {
   static final VertexFormat FORMAT = VertexFormat.builder()
      .add("PrimA", VertexFormats.POS_LOCAL)
      .add("PrimB", VertexFormats.UV_SIZE)
      .add("PrimC", VertexFormats.RADII)
      .add("PrimD", VertexFormats.PARAMS)
      .add("PrimE", VertexFormats.CLIP)
      .add("PrimF", VertexFormats.EXTRA)
      .add("Color", VertexFormatElement.COLOR)
      .build();
   private static final int UBO_SIZE = 208;
   static final RenderPipeline LAYER = RenderPipeline.builder(new Snippet[0])
      .withLocation(KothBase.id("pipeline/esp"))
      .withVertexShader(KothBase.id("core/esp"))
      .withFragmentShader(KothBase.id("core/esp"))
      .withUniform("KothEsp", UniformType.UNIFORM_BUFFER)
      .withSampler("DepthSampler")
      .withoutBlend()
      .withDepthWrite(true)
      .withDepthTestFunction(DepthTestFunction.LESS_DEPTH_TEST)
      .withCull(false)
      .withVertexFormat(FORMAT, DrawMode.QUADS)
      .build();
   static final RenderPipeline COMPOSITE = composite(false);
   static final RenderPipeline COMPOSITE_MASKED = composite(true);
   @Nullable
   private static GpuTexture layerColor;
   @Nullable
   private static GpuTexture layerDepth;
   @Nullable
   private static GpuTexture layerLines;
   @Nullable
   private static GpuTextureView layerColorView;
   @Nullable
   private static GpuTextureView layerDepthView;
   @Nullable
   private static GpuTextureView layerLinesView;
   private static int layerWidth;
   private static int layerHeight;
   @Nullable
   private static GpuBuffer vertexBuffer;
   @Nullable
   private static GpuBuffer uniforms;
   @Nullable
   private static ByteBuffer staging;

   private EspPipeline() {
   }

   private static RenderPipeline composite(boolean shouldWithShaderDefine) {
      Builder withVertexFormat = RenderPipeline.builder(new Snippet[0])
         .withLocation(KothBase.id(shouldWithShaderDefine ? "pipeline/esp_composite_masked" : "pipeline/esp_composite"))
         .withVertexShader(KothBase.id("core/esp_composite"))
         .withFragmentShader(KothBase.id("core/esp_composite"))
         .withSampler("LayerSampler")
         .withSampler("LineSampler")
         .withBlend(BlendFunction.TRANSLUCENT_PREMULTIPLIED_ALPHA)
         .withDepthWrite(false)
         .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
         .withCull(false)
         .withVertexFormat(net.minecraft.client.render.VertexFormats.EMPTY, DrawMode.TRIANGLES);
      if (shouldWithShaderDefine) {
         withVertexFormat.withShaderDefine("MASKED").withSampler("HandMaskSampler");
      }

      return withVertexFormat.build();
   }

   static boolean ready() {
      GpuDevice device = RenderSystem.getDevice();
      return device.precompilePipeline(LAYER).isValid() && device.precompilePipeline(COMPOSITE).isValid();
   }

   static void draw(VertexBatch batch, EspFrame frame, GpuTextureView colorAttachmentView, GpuTextureView depthAttachmentView, @Nullable GpuTextureView draw, @Nullable GpuQuery beginTiming) {
      int boxQuads = batch.boxQuads();
      int lineQuads = batch.lineQuads();
      GpuDevice device = RenderSystem.getDevice();
      CommandEncoder commandEncoder = device.createCommandEncoder();

      try {
         if (boxQuads + lineQuads != 0) {
            int width = colorAttachmentView.getWidth(0);
            int height = colorAttachmentView.getHeight(0);
            ensureLayer(device, width, height);
            upload(device, commandEncoder, batch, frame, width, height);
            ShapeIndexBuffer sequentialBuffer = RenderSystem.getSequentialBuffer(DrawMode.QUADS);
            GpuBuffer indexBuffer = sequentialBuffer.getIndexBuffer(Math.max(boxQuads, lineQuads) * 6);
            layer(commandEncoder, "KOTH ESP", layerColorView, depthAttachmentView, indexBuffer, sequentialBuffer, 0, boxQuads);
            layer(commandEncoder, "KOTH ESP lines", layerLinesView, depthAttachmentView, indexBuffer, sequentialBuffer, boxQuads * 4, lineQuads);
            boolean hasDraw = draw != null && device.precompilePipeline(COMPOSITE_MASKED).isValid();
            RenderPass renderPass = commandEncoder.createRenderPass(() -> "KOTH ESP composite", colorAttachmentView, OptionalInt.empty());

            try {
               renderPass.setPipeline(hasDraw ? COMPOSITE_MASKED : COMPOSITE);
               renderPass.bindTexture("LayerSampler", layerColorView, RenderSystem.getSamplerCache().get(FilterMode.NEAREST));
               renderPass.bindTexture("LineSampler", layerLinesView, RenderSystem.getSamplerCache().get(FilterMode.NEAREST));
               if (hasDraw) {
                  renderPass.bindTexture("HandMaskSampler", draw, RenderSystem.getSamplerCache().get(FilterMode.NEAREST));
               }

               renderPass.draw(0, 6);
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

            return;
         }
      } finally {
         if (beginTiming != null) {
            commandEncoder.timerQueryEnd(beginTiming);
         }
      }
   }

   private static void layer(
      CommandEncoder commandEncoder, String text, GpuTextureView layerColorView, GpuTextureView depthAttachmentView, GpuBuffer indexBuffer, ShapeIndexBuffer sequentialBuffer, int boxQuads, int layerBoxQuads
   ) {
      RenderPass renderPass = commandEncoder.createRenderPass(() -> text, layerColorView, OptionalInt.of(0), layerDepthView, OptionalDouble.of(1.0));

      label40: {
         try {
            if (layerBoxQuads == 0) {
               break label40;
            }

            renderPass.setPipeline(LAYER);
            renderPass.setUniform("KothEsp", uniforms);
            renderPass.bindTexture("DepthSampler", depthAttachmentView, RenderSystem.getSamplerCache().get(FilterMode.NEAREST));
            renderPass.setVertexBuffer(0, vertexBuffer);
            renderPass.setIndexBuffer(indexBuffer, sequentialBuffer.getIndexType());
            renderPass.drawIndexed(boxQuads, 0, layerBoxQuads * 6, 1);
         } catch (Throwable error) {
            if (renderPass != null) {
               try {
                  renderPass.close();
               } catch (Throwable layerError) {
                  error.addSuppressed(layerError);
               }
            }

            throw error;
         }

         if (renderPass != null) {
            renderPass.close();
         }

         return;
      }

      if (renderPass != null) {
         renderPass.close();
      }
   }

   private static void upload(GpuDevice device, CommandEncoder commandEncoder, VertexBatch batch, EspFrame frame, int width, int height) {
      ByteBuffer boxData = batch.boxData();
      ByteBuffer lineData = batch.lineData();
      int remaining = boxData.remaining();
      int maxVertexBufferCount = remaining + lineData.remaining();
      if (vertexBuffer == null || vertexBuffer.size() < maxVertexBufferCount) {
         if (vertexBuffer != null) {
            vertexBuffer.close();
         }

         int size = Math.max(maxVertexBufferCount + maxVertexBufferCount / 2, 819200);
         vertexBuffer = device.createBuffer(() -> "KOTH ESP vertices", 40, size);
      }

      if (uniforms == null) {
         uniforms = device.createBuffer(() -> "KOTH ESP uniforms", 136, 208L);
         staging = MemoryUtil.memAlloc(208);
      }

      if (remaining > 0) {
         commandEncoder.writeToBuffer(vertexBuffer.slice(0L, remaining), boxData);
      }

      if (maxVertexBufferCount > remaining) {
         commandEncoder.writeToBuffer(vertexBuffer.slice(remaining, maxVertexBufferCount - remaining), lineData);
      }

      Std140Builder putVec = Std140Builder.intoBuffer(staging.clear())
         .putMat4f(frame.viewProj)
         .putMat4f(frame.inverse)
         .putVec4(width, height, frame.time, 0.0F)
         .putVec4(frame.right.x, frame.right.y, frame.right.z, 0.0F)
         .putVec4(frame.up.x, frame.up.y, frame.up.z, 0.0F)
         .putVec4(frame.originX, frame.originY, frame.stub, frame.focal)
         .putVec4(frame.forward.x, frame.forward.y, frame.forward.z, 0.0F);
      commandEncoder.writeToBuffer(uniforms.slice(), putVec.get());
   }

   private static void ensureLayer(GpuDevice device, int width, int height) {
      if (layerColor == null || layerWidth != width || layerHeight != height) {
         closeLayer();
         int usage = 12;
         layerColor = device.createTexture(() -> "KOTH ESP layer", usage, TextureFormat.RGBA8, width, height, 1, 1);
         layerLines = device.createTexture(() -> "KOTH ESP lines", usage, TextureFormat.RGBA8, width, height, 1, 1);
         layerDepth = device.createTexture(() -> "KOTH ESP layer depth", usage, TextureFormat.DEPTH32, width, height, 1, 1);
         layerColorView = device.createTextureView(layerColor);
         layerLinesView = device.createTextureView(layerLines);
         layerDepthView = device.createTextureView(layerDepth);
         layerWidth = width;
         layerHeight = height;
      }
   }

   static void closeLayer() {
      if (layerColorView != null) {
         layerColorView.close();
      }

      if (layerLinesView != null) {
         layerLinesView.close();
      }

      if (layerLines != null) {
         layerLines.close();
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

      layerLines = null;
      layerDepth = null;
      layerColor = null;
      layerLinesView = null;
      layerDepthView = null;
      layerColorView = null;
      layerHeight = 0;
      layerWidth = 0;
   }
}
