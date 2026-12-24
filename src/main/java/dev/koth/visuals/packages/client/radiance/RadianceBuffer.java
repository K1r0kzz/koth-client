package dev.koth.visuals.packages.client.radiance;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.GpuDevice;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.systems.RenderSystem.ShapeIndexBuffer;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.vertex.VertexFormat.DrawMode;
import dev.koth.visuals.mixin.RenderLayerAccessorMixin2;
import dev.koth.visuals.render.RenderPipelines;
import java.util.ArrayList;
import java.util.List;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.BuiltBuffer;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.render.RenderSetup.Texture;
import net.minecraft.client.util.BufferAllocator;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import dev.koth.visuals.annotations.Nullable;

final class RadianceBuffer {
   private final String name;
   private final BufferAllocator bytes = new BufferAllocator(65536);
   private final List<RadianceBuffer.OutlineDraw> runs = new ArrayList<>();
   @Nullable
   private BufferBuilder builder;
   private int builderSlot;
   @Nullable
   private RenderLayer builderType;
   private int vertices;
   private GpuBuffer vertexBuffer;

   RadianceBuffer(String name) {
      this.name = name;
   }

   VertexConsumer consumer(int builderSlot, RenderLayer builderType) {
      if (this.builder != null && this.builderSlot == builderSlot && this.builderType == builderType) {
         return this.builder;
      } else {
         this.endRun();
         this.builder = new BufferBuilder(this.bytes, DrawMode.QUADS, VertexFormats.POSITION_TEXTURE);
         this.builderSlot = builderSlot;
         this.builderType = builderType;
         return this.builder;
      }
   }

   boolean isEmpty() {
      this.endRun();
      return this.runs.isEmpty();
   }

   boolean has(int slot) {
      this.endRun();

      for (RadianceBuffer.OutlineDraw outlineDraw : this.runs) {
         if (outlineDraw.slot == slot) {
            return true;
         }
      }

      return false;
   }

   private void endRun() {
      BufferBuilder builder = this.builder;
      if (builder != null) {
         this.builder = null;
         BuiltBuffer endNullable = builder.endNullable();
         if (endNullable != null && this.builderType != null) {
            int vertexCount = endNullable.getDrawParameters().vertexCount();
            this.runs.add(new RadianceBuffer.OutlineDraw(this.builderSlot, this.builderType, this.vertices, vertexCount, endNullable));
            this.vertices += vertexCount;
         } else if (endNullable != null) {
            endNullable.close();
         }

         this.builderType = null;
      }
   }

   void draw(GpuTextureView maskView, GpuTextureView depthAttachmentView, boolean maskStarted) {
      this.endRun();

      try {
         if (!this.runs.isEmpty()) {
            GpuDevice device = RenderSystem.getDevice();
            CommandEncoder commandEncoder = device.createCommandEncoder();
            int vertexSize = VertexFormats.POSITION_TEXTURE.getVertexSize();
            this.ensureBuffer(device, (long)this.vertices * vertexSize);
            int maxQuads = 0;

            for (RadianceBuffer.OutlineDraw outlineDraw : this.runs) {
               commandEncoder.writeToBuffer(this.vertexBuffer.slice((long)outlineDraw.firstVertex * vertexSize, (long)outlineDraw.vertexCount * vertexSize), outlineDraw.mesh.getBuffer());
               maxQuads = Math.max(maxQuads, outlineDraw.vertexCount / 4);
            }

            ShapeIndexBuffer sequentialBuffer = RenderSystem.getSequentialBuffer(DrawMode.QUADS);
            GpuBuffer indexBuffer = sequentialBuffer.getIndexBuffer(maxQuads * 6);
            Matrix4f matrix4f = new Matrix4f(RenderSystem.getModelViewMatrix());
            GpuBufferSlice[] gpuBufferSlices = new GpuBufferSlice[128];
            Texture[] textures = new Texture[this.runs.size()];

            for (int i = 0; i < this.runs.size(); i++) {
               RadianceBuffer.OutlineDraw run = this.runs.get(i);
               if (gpuBufferSlices[run.slot] == null) {
                  gpuBufferSlices[run.slot] = RenderSystem.getDynamicUniforms()
                     .write(matrix4f, new Vector4f(run.slot / 255.0F, 0.0F, 0.0F, 1.0F), new Vector3f(), new Matrix4f());
               }

               textures[i] = ((RenderLayerAccessorMixin2)run.outline).kothv$setup().resolveTextures().get("Sampler0");
            }

            RenderPass renderPass = commandEncoder.createRenderPass(
               () -> "KOTH radiance mask (" + this.name + ")", maskView, maskStarted ? OptionalInt.of(0) : OptionalInt.empty(), depthAttachmentView, OptionalDouble.empty()
            );

            try {
               renderPass.setPipeline(RenderPipelines.RADIANCE_MASK);
               RenderSystem.bindDefaultUniforms(renderPass);
               renderPass.setVertexBuffer(0, this.vertexBuffer);
               renderPass.setIndexBuffer(indexBuffer, sequentialBuffer.getIndexType());

               for (int j = 0; j < this.runs.size(); j++) {
                  RadianceBuffer.OutlineDraw outlineDraw = this.runs.get(j);
                  Texture texture = textures[j];
                  if (texture != null) {
                     renderPass.setUniform("DynamicTransforms", gpuBufferSlices[outlineDraw.slot]);
                     renderPass.bindTexture("Sampler0", texture.textureView(), texture.sampler());
                     renderPass.drawIndexed(outlineDraw.firstVertex, 0, outlineDraw.vertexCount / 4 * 6, 1);
                  }
               }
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

         if (maskStarted) {
            RenderSystem.getDevice().createCommandEncoder().clearColorTexture(maskView.texture(), 0);
         }
      } finally {
         this.reset();
      }
   }

   void reset() {
      this.endRun();

      for (RadianceBuffer.OutlineDraw outlineDraw : this.runs) {
         outlineDraw.mesh.close();
      }

      this.runs.clear();
      this.vertices = 0;
   }

   private void ensureBuffer(GpuDevice device, long vertices) {
      if (this.vertexBuffer == null || this.vertexBuffer.size() < vertices) {
         long capacity = 65536L;

         while (capacity < vertices) {
            capacity <<= 1;
         }

         if (this.vertexBuffer != null) {
            this.vertexBuffer.close();
         }

         this.vertexBuffer = device.createBuffer(() -> "KOTH radiance mask vertices (" + this.name + ")", 40, capacity);
      }
   }

   private record OutlineDraw(int slot, RenderLayer outline, int firstVertex, int vertexCount, BuiltBuffer mesh) {
   }
}
