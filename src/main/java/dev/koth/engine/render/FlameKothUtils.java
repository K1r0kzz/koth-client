package dev.koth.engine.render;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderPipeline.Snippet;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.GpuDevice;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.systems.RenderSystem.ShapeIndexBuffer;
import com.mojang.blaze3d.vertex.VertexFormat.DrawMode;
import dev.koth.engine.core.Module;
import dev.koth.engine.utils.MinimalSharpUtils;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gl.UniformType;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.BuiltBuffer;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.render.BuiltBuffer.DrawParameters;
import net.minecraft.util.Identifier;
import org.joml.Matrix4f;

public final class FlameKothUtils {
   private static GpuBuffer gpuBuffer;
   public static final RenderPipeline build = RenderPipeline.builder(new Snippet[0])
      .withLocation(Identifier.of("kothengine", "pipeline/flame"))
      .withVertexShader(Identifier.of("kothengine", "core/koth_flame"))
      .withFragmentShader(Identifier.of("kothengine", "core/koth_flame"))
      .withVertexFormat(VertexFormats.POSITION, DrawMode.QUADS)
      .withUniform("KothFlame", UniformType.UNIFORM_BUFFER)
      .withBlend(BlendFunction.TRANSLUCENT)
      .withCull(false)
      .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
      .withDepthWrite(false)
      .build();
   private static GpuBuffer deviceCreate;
   private static final Matrix4f MATRIX4F = new Matrix4f();
   private static boolean flameKothActive;
   private static final ByteBuffer order = ByteBuffer.allocateDirect(96).order(ByteOrder.nativeOrder());

   public static void updateRegisterBuild() {
      if (MinimalSharpUtils.canFlagForFlag(flameKothActive)) {
         flameKothActive = true;
         RenderPipelines.register(build);
      }
   }

   private static GpuBuffer getDeviceCreate(GpuBuffer deviceCreate, String deviceCreateText, int deviceCreateValue, int remaining) {
      if (deviceCreate != null && deviceCreate.size() >= remaining) {
         return deviceCreate;
      } else {
         if (deviceCreate != null) {
            deviceCreate.close();
         }

         return RenderSystem.getDevice().createBuffer(() -> deviceCreateText, deviceCreateValue, remaining);
      }
   }

   private FlameKothUtils() {
   }

   public static boolean canFlag(
      float flameKothValue,
      float flameKothFactor,
      float panelSamplerValue,
      float flameKothBound,
      float flameKothValue3,
      float flameKothValue4,
      float flameKothValue5,
      float flameKothValue6,
      float flameKothValue7,
      float flameKothValue8,
      float flameKothValue9,
      float flameKothValue10,
      float flameKothValue11,
      float flameKothValue12,
      float flameKothValue13,
      float flameKothValue14,
      float flameKothValue15,
      float flameKothValue16,
      float flameKothValue17,
      float flameKothValue18,
      float flameKothValue19,
      float flameKothValue20
   ) {
      return MinimalSharpUtils.isBoolean(
         () -> {
            updateRegisterBuild();
            float flameKothValue21 = flameKothFactor * (1.0F - flameKothValue20);
            float flameKothValue22 = panelSamplerValue / Math.max(1.0F, flameKothBound);
            ByteBuffer order2 = order;
            order2.putFloat(0, flameKothValue);
            order2.putFloat(4, flameKothFactor);
            order2.putFloat(8, panelSamplerValue);
            order2.putFloat(12, flameKothBound);
            order2.putFloat(16, flameKothValue3);
            order2.putFloat(20, flameKothValue4);
            order2.putFloat(24, flameKothValue5);
            order2.putFloat(28, flameKothValue6);
            order2.putFloat(32, flameKothValue7);
            order2.putFloat(36, flameKothValue8);
            order2.putFloat(40, flameKothValue9);
            order2.putFloat(44, 1.0F);
            order2.putFloat(48, flameKothValue10);
            order2.putFloat(52, flameKothValue11);
            order2.putFloat(56, flameKothValue12);
            order2.putFloat(60, flameKothValue13);
            order2.putFloat(64, flameKothValue14);
            order2.putFloat(68, flameKothValue15);
            order2.putFloat(72, flameKothValue16);
            order2.putFloat(76, flameKothValue17);
            order2.putFloat(80, flameKothValue18);
            order2.putFloat(84, flameKothValue19);
            order2.putFloat(88, flameKothValue22);
            order2.putFloat(92, flameKothValue20);
            BufferBuilder begin = Tessellator.getInstance().begin(DrawMode.QUADS, VertexFormats.POSITION);
            begin.vertex(MATRIX4F, 0.0F, flameKothValue21, 0.0F);
            begin.vertex(MATRIX4F, 0.0F, flameKothFactor, 0.0F);
            begin.vertex(MATRIX4F, flameKothValue, flameKothFactor, 0.0F);
            begin.vertex(MATRIX4F, flameKothValue, flameKothValue21, 0.0F);
            GpuDevice device = RenderSystem.getDevice();
            BuiltBuffer end = begin.end();

            try {
               DrawParameters drawParameters = end.getDrawParameters();
               ByteBuffer buffer = end.getBuffer();
               int remaining = buffer.remaining();
               deviceCreate = getDeviceCreate(deviceCreate, "koth_flame_vtx", 40, remaining);
               gpuBuffer = getDeviceCreate(gpuBuffer, "koth_flame_ubo", 136, 96);
               ShapeIndexBuffer sequentialBuffer = RenderSystem.getSequentialBuffer(DrawMode.QUADS);
               GpuBuffer indexBuffer = sequentialBuffer.getIndexBuffer(drawParameters.indexCount());
               Framebuffer framebuffer = Module.mc.getFramebuffer();
               CommandEncoder commandEncoder = device.createCommandEncoder();
               commandEncoder.writeToBuffer(deviceCreate.slice(0L, remaining), buffer);
               commandEncoder.writeToBuffer(gpuBuffer.slice(0L, 96L), order2);
               RenderPass renderPass = commandEncoder.createRenderPass(
                  () -> "koth_flame", framebuffer.getColorAttachmentView(), OptionalInt.empty(), framebuffer.getDepthAttachmentView(), OptionalDouble.empty()
               );

               try {
                  renderPass.setPipeline(build);
                  MatrixWindowUtils.handleDequeScissor(renderPass);
                  renderPass.setUniform("KothFlame", gpuBuffer);
                  renderPass.setVertexBuffer(0, deviceCreate);
                  renderPass.setIndexBuffer(indexBuffer, sequentialBuffer.getIndexType());
                  renderPass.drawIndexed(0, 0, drawParameters.indexCount(), 1);
               } catch (Throwable var40) {
                  if (renderPass != null) {
                     try {
                        renderPass.close();
                     } catch (Throwable var39) {
                        var40.addSuppressed(var39);
                     }
                  }

                  throw var40;
               }

               if (renderPass != null) {
                  renderPass.close();
               }
            } catch (Throwable var41) {
               if (end != null) {
                  try {
                     end.close();
                  } catch (Throwable var38) {
                     var41.addSuppressed(var38);
                  }
               }

               throw var41;
            }

            if (end != null) {
               end.close();
            }

            return true;
         }
      );
   }
}
