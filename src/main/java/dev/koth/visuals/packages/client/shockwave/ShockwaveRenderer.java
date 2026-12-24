package dev.koth.visuals.packages.client.shockwave;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderPipeline.Builder;
import com.mojang.blaze3d.pipeline.RenderPipeline.Snippet;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.GpuDevice;
import com.mojang.blaze3d.systems.GpuQuery;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.textures.TextureFormat;
import com.mojang.blaze3d.vertex.VertexFormat.DrawMode;
import dev.koth.visuals.render.ambience.Palette;
import dev.koth.visuals.KothBase;
import dev.koth.visuals.player.hand.HandMaskRenderer;
import dev.koth.visuals.module.ModuleManager;
import dev.koth.visuals.module.impl.render.Shockwave;
import java.nio.ByteBuffer;
import java.util.Locale;
import java.util.OptionalInt;
import java.util.OptionalLong;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gl.GpuSampler;
import net.minecraft.client.gl.UniformType;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.texture.NativeImage.Format;
import org.joml.Vector4f;
import dev.koth.visuals.annotations.Nullable;
import org.lwjgl.system.MemoryUtil;

final class ShockwaveRenderer {
   private static final int UBO_SIZE = 240;
   private static final int TEXELS = 3;
   private static final int GROUND_BYTES = 49152;
   private static final RenderPipeline PIPELINE = pipeline(
      "shockwave", false
   );
   private static final RenderPipeline PIPELINE_MASKED = pipeline(
      "shockwave_masked", true
   );
   @Nullable
   private static GpuBuffer uniforms;
   @Nullable
   private static ByteBuffer staging;
   @Nullable
   private static ByteBuffer groundBytes;
   @Nullable
   private static GpuTexture ground;
   @Nullable
   private static GpuTextureView groundView;
   @Nullable
   private static GpuTexture scene;
   @Nullable
   private static GpuTextureView sceneView;
   private static int sceneWidth;
   private static int sceneHeight;
   private static final boolean[] motion = new boolean[4096];
   private static final Vector4f corner = new Vector4f();
   private static final float[] rect = new float[4];
   private static boolean timing;
   @Nullable
   private static GpuQuery pendingQuery;
   private static double timingMillis;
   private static int timingFrames;

   private ShockwaveRenderer() {
   }

   private static RenderPipeline pipeline(String text, boolean shouldWithShaderDefine) {
      Builder withSampler = RenderPipeline.builder(new Snippet[0])
         .withLocation(KothBase.id("pipeline/" + text))
         .withVertexShader(KothBase.id("core/shockwave"))
         .withFragmentShader(KothBase.id("core/shockwave"))
         .withUniform("Fog", UniformType.UNIFORM_BUFFER)
         .withUniform("KothShockwave", UniformType.UNIFORM_BUFFER)
         .withSampler("DepthSampler")
         .withSampler("SceneSampler")
         .withSampler("GroundSampler");
      if (shouldWithShaderDefine) {
         withSampler.withShaderDefine("MASKED").withSampler("HandMaskSampler");
      }

      return withSampler.withoutBlend()
         .withDepthWrite(false)
         .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
         .withCull(false)
         .withVertexFormat(VertexFormats.EMPTY, DrawMode.TRIANGLES)
         .build();
   }

   static void setTiming(boolean belowLength) {
      timing = belowLength;
      timingMillis = 0.0;
      timingFrames = 0;
   }

   static void draw(MinecraftClient client) {
      Framebuffer framebuffer = client.getFramebuffer();
      GpuTextureView colorAttachmentView = framebuffer.getColorAttachmentView();
      GpuTexture colorAttachment = framebuffer.getColorAttachment();
      GpuTextureView depthAttachmentView = framebuffer.getDepthAttachmentView();
      if (colorAttachmentView != null && colorAttachment != null && depthAttachmentView != null && ShockwaveWaves.fog != null) {
         GpuDevice device = RenderSystem.getDevice();
         if (device.precompilePipeline(PIPELINE).isValid()) {
            if (rectangle()) {
               ensure(device, framebuffer.textureWidth, framebuffer.textureHeight);
               CommandEncoder commandEncoder = device.createCommandEncoder();
               pack();
               commandEncoder.writeToTexture(ground, groundBytes.clear(), Format.RGBA, 0, 0, 0, 0, 192, 64);
               commandEncoder.copyTextureToTexture(colorAttachment, scene, 0, 0, 0, 0, 0, framebuffer.textureWidth, framebuffer.textureHeight);
               GpuTextureView draw = ShockwaveWaves.shaders ? HandMaskRenderer.draw() : null;
               RenderPipeline pipeline = draw != null && device.precompilePipeline(PIPELINE_MASKED).isValid() ? PIPELINE_MASKED : PIPELINE;
               Shockwave shockwave = ModuleManager.SHOCKWAVE;
               Palette resolve = Palette.resolve(shockwave.palette.get(), shockwave.color.argb());
               Std140Builder putVec = Std140Builder.intoBuffer(staging.clear())
                  .putMat4f(ShockwaveWaves.viewProj)
                  .putMat4f(ShockwaveWaves.inverse)
                  .putVec4(framebuffer.textureWidth, framebuffer.textureHeight, shockwave.glow.floatValue(), 0.0F)
                  .putVec4(
                     (float)(ShockwaveWaves.originX - ShockwaveWaves.camX),
                     (float)(ShockwaveWaves.originZ - ShockwaveWaves.camZ),
                     (float)(ShockwaveWaves.baseY - ShockwaveWaves.camY),
                     64.0F
                  )
                  .putVec4(ShockwaveWaves.highest + 0.01F, ShockwaveWaves.deepest + 0.01F, ShockwaveWaves.focal * framebuffer.textureHeight * 0.5F, 0.0F)
                  .putVec4(channel(resolve.first, 16), channel(resolve.first, 8), channel(resolve.first, 0), 0.0F)
                  .putVec4(channel(resolve.second, 16), channel(resolve.second, 8), channel(resolve.second, 0), 0.0F)
                  .putVec4(channel(resolve.accent, 16), channel(resolve.accent, 8), channel(resolve.accent, 0), 0.0F)
                  .putVec4(rect[0], rect[1], rect[2], rect[3]);
               commandEncoder.writeToBuffer(uniforms.slice(), putVec.get());
               GpuSampler sampler = RenderSystem.getSamplerCache().get(FilterMode.NEAREST);
               GpuQuery gpuQuery = timing ? beginTiming(commandEncoder) : null;

               try {
                  RenderPass renderPass = commandEncoder.createRenderPass(() -> "KOTH shockwave", colorAttachmentView, OptionalInt.empty());

                  try {
                     renderPass.setPipeline(pipeline);
                     RenderSystem.bindDefaultUniforms(renderPass);
                     renderPass.setUniform("Fog", ShockwaveWaves.fog);
                     renderPass.setUniform("KothShockwave", uniforms);
                     renderPass.bindTexture("DepthSampler", depthAttachmentView, sampler);
                     renderPass.bindTexture("SceneSampler", sceneView, sampler);
                     renderPass.bindTexture("GroundSampler", groundView, sampler);
                     if (pipeline == PIPELINE_MASKED) {
                        renderPass.bindTexture("HandMaskSampler", draw, sampler);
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
               } finally {
                  if (gpuQuery != null) {
                     commandEncoder.timerQueryEnd(gpuQuery);
                     pendingQuery = gpuQuery;
                  }
               }
            }
         }
      }
   }

   private static void pack() {
      int side = 64;
      ByteBuffer byteBuffer = groundBytes;
      MemoryUtil.memSet(MemoryUtil.memAddress0(byteBuffer), 0, 49152L);
      int startBoxX = ShockwaveWaves.boxX0;
      int endBoxX = ShockwaveWaves.boxX1;
      int startBoxZ = ShockwaveWaves.boxZ0;
      int endBoxZ = ShockwaveWaves.boxZ1;

      for (int i = startBoxZ; i <= endBoxZ; i++) {
         for (int j = startBoxX; j <= endBoxX; j++) {
            int motionIndex = i * side + j;
            motion[motionIndex] = !Float.isNaN(ShockwaveWaves.tops[motionIndex]) && (Math.abs(ShockwaveWaves.sinks[motionIndex]) > 8.0E-4F || ShockwaveWaves.shines[motionIndex] > 0.004F);
         }
      }

      for (int k = startBoxZ; k <= endBoxZ; k++) {
         for (int index = startBoxX; index <= endBoxX; index++) {
            int topIndex = k * side + index;
            float top = ShockwaveWaves.tops[topIndex];
            if (!Float.isNaN(top)) {
               int movesNear = moves(index, k, 1, startBoxX, endBoxX, startBoxZ, endBoxZ) ? 1 : 0;
               int movesFar = movesNear != 1 && !moves(index, k, 2, startBoxX, endBoxX, startBoxZ, endBoxZ) ? 0 : 2;
               int packedTop = Math.clamp((long)(Math.round((top - ShockwaveWaves.baseY) * 256.0F) + 8192), 1, 16383);
               float sink = ShockwaveWaves.sinks[topIndex];
               int packSink = Math.clamp((long)(Math.round(sink * 16384.0F) + 32768), 0, 65535);
               int packIndex = (k * side + index) * 3 * 4;
               byteBuffer.put(packIndex, (byte)(packedTop >> 6));
               byteBuffer.put(packIndex + 1, (byte)((packedTop & 63) << 2 | movesNear | movesFar));
               byteBuffer.put(packIndex + 2, (byte)(packSink >> 8));
               byteBuffer.put(packIndex + 3, (byte)packSink);
               byteBuffer.put(packIndex + 4, (byte)Math.round(Math.clamp(ShockwaveWaves.shines[topIndex], 0.0F, 1.0F) * 255.0F));
               byteBuffer.put(packIndex + 5, (byte)Math.round(ShockwaveWaves.hues[topIndex] * 255.0F));
               byteBuffer.put(packIndex + 7, (byte)-1);
               byteBuffer.put(packIndex + 8, edge(top, sink, index - 1, k, startBoxX, endBoxX, startBoxZ, endBoxZ));
               byteBuffer.put(packIndex + 9, edge(top, sink, index + 1, k, startBoxX, endBoxX, startBoxZ, endBoxZ));
               byteBuffer.put(packIndex + 10, edge(top, sink, index, k - 1, startBoxX, endBoxX, startBoxZ, endBoxZ));
               byteBuffer.put(packIndex + 11, edge(top, sink, index, k + 1, startBoxX, endBoxX, startBoxZ, endBoxZ));
            }
         }
      }
   }

   private static byte edge(float top, float sink, int index, int k, int boxX, int thirdBoxX, int boxZ, int thirdBoxZ) {
      float edgeTop = top;
      float edgeSink = 0.0F;
      if (index >= boxX && index <= thirdBoxX && k >= boxZ && k <= thirdBoxZ) {
         int topIndex = k * 64 + index;
         if (!Float.isNaN(ShockwaveWaves.tops[topIndex])) {
            edgeTop = ShockwaveWaves.tops[topIndex];
            edgeSink = ShockwaveWaves.sinks[topIndex];
         }
      }

      float deltaDeltaAmount = edgeTop - edgeSink - (top - sink);
      float deltaSink = sink - edgeSink;
      float edgeDeltaSink = Math.max(Math.min(deltaDeltaAmount, deltaSink), 0.0F);
      float otherDeltaSink = Math.max(Math.min(-deltaDeltaAmount, -deltaSink), 0.0F);
      return (byte)Math.clamp((long)(Math.round((edgeDeltaSink - otherDeltaSink) * 512.0F) + 128), 0, 255);
   }

   private static boolean moves(int index, int k, int reach, int boxX, int thirdBoxX, int boxZ, int thirdBoxZ) {
      int motionIndex = 64;

      for (int i = Math.max(k - reach, boxZ); i <= Math.min(k + reach, thirdBoxZ); i++) {
         for (int j = Math.max(index - reach, boxX); j <= Math.min(index + reach, thirdBoxX); j++) {
            if (motion[i * motionIndex + j]) {
               return true;
            }
         }
      }

      return false;
   }

   private static boolean rectangle() {
      float min = Float.MAX_VALUE;
      float max = -Float.MAX_VALUE;
      int topIndex = 64;

      for (int j = ShockwaveWaves.boxZ0; j <= ShockwaveWaves.boxZ1; j++) {
         for (int k = ShockwaveWaves.boxX0; k <= ShockwaveWaves.boxX1; k++) {
            float top = ShockwaveWaves.tops[j * topIndex + k];
            if (!Float.isNaN(top)) {
               min = Math.min(min, top);
               max = Math.max(max, top);
            }
         }
      }

      if (min > max) {
         return false;
      } else {
         float deltaOriginX = (float)(ShockwaveWaves.originX + ShockwaveWaves.boxX0 - ShockwaveWaves.camX);
         float rectangleDeltaOriginX = (float)(ShockwaveWaves.originX + ShockwaveWaves.boxX1 + 1 - ShockwaveWaves.camX);
         float deltaOriginZ = (float)(ShockwaveWaves.originZ + ShockwaveWaves.boxZ0 - ShockwaveWaves.camZ);
         float rectangleDeltaOriginZ = (float)(ShockwaveWaves.originZ + ShockwaveWaves.boxZ1 + 1 - ShockwaveWaves.camZ);
         float deltaDeltaMin = (float)(min - ShockwaveWaves.deepest - 0.05F - ShockwaveWaves.camY);
         float deltaMax = (float)(max + ShockwaveWaves.highest + 0.05F - ShockwaveWaves.camY);
         float cornerX = Float.MAX_VALUE;
         float cornerY = Float.MAX_VALUE;
         float rectangleMax = -Float.MAX_VALUE;
         float otherMax = -Float.MAX_VALUE;
         boolean found = false;

         for (int i = 0; i < 8; i++) {
            corner.set((i & 1) == 0 ? deltaOriginX : rectangleDeltaOriginX, (i & 2) == 0 ? deltaDeltaMin : deltaMax, (i & 4) == 0 ? deltaOriginZ : rectangleDeltaOriginZ, 1.0F);
            ShockwaveWaves.viewProj.transform(corner);
            if (corner.w < 0.05F) {
               found = true;
               break;
            }

            float endCornerX = corner.x / corner.w;
            float endCornerY = corner.y / corner.w;
            cornerX = Math.min(cornerX, endCornerX);
            cornerY = Math.min(cornerY, endCornerY);
            rectangleMax = Math.max(rectangleMax, endCornerX);
            otherMax = Math.max(otherMax, endCornerY);
         }

         if (found) {
            cornerY = -1.0F;
            cornerX = -1.0F;
            otherMax = 1.0F;
            rectangleMax = 1.0F;
         }

         rect[0] = Math.max(cornerX, -1.0F);
         rect[1] = Math.max(cornerY, -1.0F);
         rect[2] = Math.min(rectangleMax, 1.0F);
         rect[3] = Math.min(otherMax, 1.0F);
         return rect[0] < rect[2] && rect[1] < rect[3];
      }
   }

   private static void ensure(GpuDevice device, int textureWidth, int textureHeight) {
      if (uniforms == null) {
         uniforms = device.createBuffer(() -> "KOTH shockwave", 136, 240L);
         staging = MemoryUtil.memAlloc(240);
         groundBytes = MemoryUtil.memAlloc(49152);
         ground = device.createTexture(() -> "KOTH shockwave ground", 5, TextureFormat.RGBA8, 192, 64, 1, 1);
         groundView = device.createTextureView(ground);
      }

      if (scene == null || sceneWidth != textureWidth || sceneHeight != textureHeight) {
         if (scene != null) {
            sceneView.close();
            scene.close();
         }

         scene = device.createTexture(() -> "KOTH shockwave scene", 5, TextureFormat.RGBA8, textureWidth, textureHeight, 1, 1);
         sceneView = device.createTextureView(scene);
         sceneWidth = textureWidth;
         sceneHeight = textureHeight;
      }
   }

   private static float channel(int color, int shift) {
      return (color >>> shift & 0xFF) / 255.0F;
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
         timingMillis = timingMillis + optionalLong.getAsLong() / 1000000.0;
         if (++timingFrames == 240) {
            KothBase.LOGGER
               .info(
                  "KOTH shockwave: {} ms GPU per frame ({} waves)",
                  String.format(Locale.ROOT, "%.3f", timingMillis / timingFrames),
                  ShockwaveWaves.waves.size()
               );
            timingMillis = 0.0;
            timingFrames = 0;
         }
      }

      return commandEncoder.timerQueryBegin();
   }
}
