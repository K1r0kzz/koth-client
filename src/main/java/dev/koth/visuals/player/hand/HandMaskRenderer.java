package dev.koth.visuals.player.hand;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.GpuDevice;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.systems.RenderSystem.ShapeIndexBuffer;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.textures.TextureFormat;
import com.mojang.blaze3d.vertex.VertexFormat.DrawMode;
import java.nio.ByteBuffer;
import java.util.List;
import java.util.OptionalInt;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gl.GpuSampler;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.BuiltBuffer;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.util.BufferAllocator;
import dev.koth.visuals.annotations.Nullable;
import org.lwjgl.system.MemoryUtil;

public final class HandMaskRenderer {
   private static final int UBO_SIZE = 13024;
   private static boolean wanted;
   @Nullable
   private static GpuTexture mask;
   @Nullable
   private static GpuTextureView maskView;
   private static int width;
   private static int height;
   @Nullable
   private static GpuBuffer vertices;
   @Nullable
   private static GpuBuffer uniforms;
   @Nullable
   private static ByteBuffer staging;
   private static final BufferAllocator bytes = new BufferAllocator(16384);

   private HandMaskRenderer() {
   }

   public static void want() {
      wanted = true;
   }

   static boolean takeWanted() {
      boolean wasWanted = wanted;
      wanted = false;
      return wasWanted;
   }

   @Nullable
   public static GpuTextureView draw() {
      HandGeometry geometry = HandTrailRenderer.geometry();
      List runs = geometry.runs();
      if (!runs.isEmpty() && HandTrailRenderer.masked()) {
         GpuDevice device = RenderSystem.getDevice();
         if (!device.precompilePipeline(HandTrailPipelines.MASK).isValid()) {
            return null;
         } else {
            MinecraftClient client = MinecraftClient.getInstance();
            Framebuffer framebuffer = client.getFramebuffer();
            ensure(device, framebuffer.textureWidth, framebuffer.textureHeight);
            CommandEncoder encoder = device.createCommandEncoder();
            BufferBuilder buffer = new BufferBuilder(bytes, DrawMode.QUADS, VertexFormats.POSITION_TEXTURE_COLOR_NORMAL);
            float[] source = geometry.data();
            int[] colors = geometry.colors();
            int vertexCount = 0;
            int maxQuadCount = 0;

            for (HandGeometry.DrawRun run : (Iterable<HandGeometry.DrawRun>)(Iterable<?>)(runs)) {
               for (int vertexIndex = run.first(); vertexIndex < run.first() + run.count(); vertexIndex++) {
                  int offset = vertexIndex * 8;
                  buffer.vertex(source[offset], source[offset + 1], source[offset + 2])
                     .texture(source[offset + 3], source[offset + 4])
                     .color(colors[vertexIndex])
                     .normal(source[offset + 5], source[offset + 6], source[offset + 7]);
               }

               vertexCount += run.count();
               maxQuadCount = Math.max(maxQuadCount, run.count() / 4);
            }

            if (vertexCount == 0) {
               return null;
            } else {
               int vertexSize = VertexFormats.POSITION_TEXTURE_COLOR_NORMAL.getVertexSize();
               BuiltBuffer end = buffer.end();

               try {
                  if (vertices == null || vertices.size() < (long)vertexCount * vertexSize) {
                     if (vertices != null) {
                        vertices.close();
                     }

                     long capacity = 16384L;

                     while (capacity < (long)vertexCount * vertexSize) {
                        capacity <<= 1;
                     }

                     vertices = device.createBuffer(() -> "KOTH hand mask vertices", 40, capacity);
                  }

                  encoder.writeToBuffer(vertices.slice(0L, (long)vertexCount * vertexSize), end.getBuffer());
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

               Std140Builder uboBuilder = Std140Builder.intoBuffer(staging.clear()).putMat4f(HandTrailRenderer.projection()).putMat4f(HandTrailRenderer.modelView());

               for (int i = 0; i < 6; i++) {
                  uboBuilder.putVec4(0.0F, 0.0F, 0.0F, 0.0F);
               }

               ByteBuffer uboData = uboBuilder.get();
               MemoryUtil.memSet(MemoryUtil.memAddress(staging) + uboData.limit(), 0, 13024 - uboData.limit());
               encoder.writeToBuffer(uniforms.slice(), staging.clear().limit(13024));
               ShapeIndexBuffer sequentialBuffer = RenderSystem.getSequentialBuffer(DrawMode.QUADS);
               GpuBuffer indexBuffer = sequentialBuffer.getIndexBuffer(maxQuadCount * 6);
               GpuSampler sampler = RenderSystem.getSamplerCache().get(FilterMode.LINEAR);
               RenderPass renderPass = encoder.createRenderPass(() -> "KOTH hand mask", maskView, OptionalInt.of(0));

               try {
                  renderPass.setPipeline(HandTrailPipelines.MASK);
                  renderPass.setUniform("KothHandTrail", uniforms);
                  renderPass.bindTexture("Sampler2", client.gameRenderer.getLightmapTextureManager().getGlTextureView(), sampler);
                  renderPass.setVertexBuffer(0, vertices);
                  renderPass.setIndexBuffer(indexBuffer, sequentialBuffer.getIndexType());
                  int firstVertex = 0;

                  for (HandGeometry.DrawRun run : (Iterable<HandGeometry.DrawRun>)(Iterable<?>)(runs)) {
                     renderPass.bindTexture("Sampler0", run.texture().textureView(), run.texture().sampler());
                     renderPass.drawIndexed(firstVertex, 0, run.count() / 4 * 6, 1);
                     firstVertex += run.count();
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

               return maskView;
            }
         }
      } else {
         return null;
      }
   }

   private static void ensure(GpuDevice device, int newWidth, int newHeight) {
      if (uniforms == null) {
         uniforms = device.createBuffer(() -> "KOTH hand mask uniforms", 136, 13024L);
         staging = MemoryUtil.memCalloc(13024);
      }

      if (mask == null || width != newWidth || height != newHeight) {
         if (mask != null) {
            maskView.close();
            mask.close();
         }

         mask = device.createTexture(() -> "KOTH hand mask", 12, TextureFormat.RED8, newWidth, newHeight, 1, 1);
         maskView = device.createTextureView(mask);
         width = newWidth;
         height = newHeight;
      }
   }
}
