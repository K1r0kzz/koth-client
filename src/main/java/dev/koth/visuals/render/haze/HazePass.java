package dev.koth.visuals.render.haze;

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
import dev.koth.visuals.KothBase;
import dev.koth.visuals.player.hand.HandMaskRenderer;
import java.nio.ByteBuffer;
import java.util.Locale;
import java.util.OptionalInt;
import java.util.OptionalLong;
import java.util.Random;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gl.GpuSampler;
import net.minecraft.client.gl.UniformType;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.texture.NativeImage.Format;
import dev.koth.visuals.annotations.Nullable;
import org.lwjgl.system.MemoryUtil;

final class HazePass {
   static final int UBO_SIZE = 240;
   private static final int NOISE = 256;
   private static final RenderPipeline MARCH = RenderPipeline.builder(new Snippet[0])
      .withLocation(KothBase.id("pipeline/haze_march"))
      .withVertexShader(KothBase.id("core/haze"))
      .withFragmentShader(KothBase.id("core/haze_march"))
      .withUniform("KothHaze", UniformType.UNIFORM_BUFFER)
      .withSampler("DepthSampler")
      .withSampler("NoiseSampler")
      .withoutBlend()
      .withDepthWrite(false)
      .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
      .withCull(false)
      .withVertexFormat(VertexFormats.EMPTY, DrawMode.TRIANGLES)
      .build();
   private static final RenderPipeline[] PIPELINES = new RenderPipeline[4];
   @Nullable
   private static GpuBuffer uniforms;
   @Nullable
   private static ByteBuffer staging;
   @Nullable
   private static GpuTexture noise;
   @Nullable
   private static GpuTexture scene;
   @Nullable
   private static GpuTexture march;
   @Nullable
   private static GpuTexture terrainDepth;
   @Nullable
   private static GpuTexture opaqueDepth;
   @Nullable
   private static GpuTextureView noiseView;
   @Nullable
   private static GpuTextureView sceneView;
   @Nullable
   private static GpuTextureView marchView;
   @Nullable
   private static GpuTextureView terrainDepthView;
   @Nullable
   private static GpuTextureView opaqueDepthView;
   private static int sceneWidth;
   private static int sceneHeight;
   private static int depthWidth;
   private static int depthHeight;
   private static boolean timing;
   @Nullable
   private static GpuQuery pendingQuery;
   private static double timingMillis;
   private static int timingFrames;

   private HazePass() {
   }

   private static RenderPipeline pipeline(boolean shouldBindTexture, boolean hasDraw) {
      int variant = (shouldBindTexture ? 1 : 0) | (hasDraw ? 2 : 0);
      RenderPipeline renderPipeline = PIPELINES[variant];
      if (renderPipeline != null) {
         return renderPipeline;
      } else {
         Builder withSampler = RenderPipeline.builder(new Snippet[0])
            .withLocation(KothBase.id("pipeline/haze" + (shouldBindTexture ? "_creatures" : "") + (hasDraw ? "_masked" : "")))
            .withVertexShader(KothBase.id("core/haze"))
            .withFragmentShader(KothBase.id("core/haze"))
            .withUniform("KothHaze", UniformType.UNIFORM_BUFFER)
            .withUniform("Fog", UniformType.UNIFORM_BUFFER)
            .withSampler("SceneSampler")
            .withSampler("DepthSampler")
            .withSampler("HazeSampler")
            .withSampler("NoiseSampler");
         if (shouldBindTexture) {
            withSampler.withShaderDefine("CREATURES").withSampler("TerrainDepthSampler").withSampler("OpaqueDepthSampler");
         }

         if (hasDraw) {
            withSampler.withShaderDefine("MASKED").withSampler("HandMaskSampler");
         }

         renderPipeline = withSampler.withoutBlend()
            .withDepthWrite(false)
            .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
            .withCull(false)
            .withVertexFormat(VertexFormats.EMPTY, DrawMode.TRIANGLES)
            .build();
         PIPELINES[variant] = renderPipeline;
         return renderPipeline;
      }
   }

   static void setTiming(boolean belowLength) {
      timing = belowLength;
      timingMillis = 0.0;
      timingFrames = 0;
   }

   static void keepDepth(boolean keepOpaque) {
      Framebuffer framebuffer = MinecraftClient.getInstance().getFramebuffer();
      GpuTexture depthAttachment = framebuffer.getDepthAttachment();
      if (depthAttachment != null) {
         GpuDevice device = RenderSystem.getDevice();
         ensureDepth(device, framebuffer.textureWidth, framebuffer.textureHeight);
         device.createCommandEncoder().copyTextureToTexture(depthAttachment, keepOpaque ? opaqueDepth : terrainDepth, 0, 0, 0, 0, 0, framebuffer.textureWidth, framebuffer.textureHeight);
      }
   }

   static void draw(MinecraftClient client) {
      Framebuffer framebuffer = client.getFramebuffer();
      GpuTexture colorAttachment = framebuffer.getColorAttachment();
      GpuTextureView colorAttachmentView = framebuffer.getColorAttachmentView();
      GpuTextureView depthAttachmentView = framebuffer.getDepthAttachmentView();
      if (colorAttachment != null && colorAttachmentView != null && depthAttachmentView != null && HazeRenderer.fog != null) {
         GpuDevice device = RenderSystem.getDevice();
         GpuTextureView draw = HazeRenderer.shaders ? HandMaskRenderer.draw() : null;
         int textureWidth = framebuffer.textureWidth;
         int textureHeight = framebuffer.textureHeight;
         boolean shouldWithShaderDefine = HazeRenderer.creatures > 0.001F
            && HazeRenderer.keptTerrain
            && HazeRenderer.keptOpaque
            && terrainDepth != null
            && depthWidth == textureWidth
            && depthHeight == textureHeight;
         RenderPipeline renderPipeline = pipeline(shouldWithShaderDefine, draw != null);
         if (device.precompilePipeline(MARCH).isValid() && device.precompilePipeline(renderPipeline).isValid()) {
            ensure(device, textureWidth, textureHeight);
            CommandEncoder commandEncoder = device.createCommandEncoder();
            commandEncoder.writeToBuffer(uniforms.slice(), uniforms(client, textureWidth, textureHeight, shouldWithShaderDefine));
            GpuSampler sampler = RenderSystem.getSamplerCache().get(FilterMode.NEAREST);
            GpuSampler repeated = RenderSystem.getSamplerCache().getRepeated(FilterMode.LINEAR);
            GpuQuery gpuQuery = timing ? beginTiming(commandEncoder) : null;
            RenderPass renderPass = commandEncoder.createRenderPass(() -> "KOTH haze march", marchView, OptionalInt.empty());

            try {
               renderPass.setPipeline(MARCH);
               RenderSystem.bindDefaultUniforms(renderPass);
               renderPass.setUniform("KothHaze", uniforms);
               renderPass.bindTexture("DepthSampler", depthAttachmentView, sampler);
               renderPass.bindTexture("NoiseSampler", noiseView, repeated);
               renderPass.draw(0, 3);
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

            commandEncoder.copyTextureToTexture(colorAttachment, scene, 0, 0, 0, 0, 0, textureWidth, textureHeight);

            try {
               renderPass = commandEncoder.createRenderPass(() -> "KOTH haze", colorAttachmentView, OptionalInt.empty());

               try {
                  renderPass.setPipeline(renderPipeline);
                  RenderSystem.bindDefaultUniforms(renderPass);
                  renderPass.setUniform("KothHaze", uniforms);
                  renderPass.setUniform("Fog", HazeRenderer.fog);
                  renderPass.bindTexture("SceneSampler", sceneView, sampler);
                  renderPass.bindTexture("DepthSampler", depthAttachmentView, sampler);
                  renderPass.bindTexture("HazeSampler", marchView, sampler);
                  renderPass.bindTexture("NoiseSampler", noiseView, repeated);
                  if (shouldWithShaderDefine) {
                     renderPass.bindTexture("TerrainDepthSampler", terrainDepthView, sampler);
                     renderPass.bindTexture("OpaqueDepthSampler", opaqueDepthView, sampler);
                  }

                  if (draw != null) {
                     renderPass.bindTexture("HandMaskSampler", draw, sampler);
                  }

                  renderPass.draw(0, 3);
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

   private static ByteBuffer uniforms(MinecraftClient client, int textureWidth, int textureHeight, boolean shouldBindTexture) {
      double camX = HazeRenderer.camX + HazeRenderer.windX;
      double camZ = HazeRenderer.camZ + HazeRenderer.windZ;
      float deltaCamX = (float)(camX - Math.floor(camX / 32768.0) * 32768.0);
      float deltaCamZ = (float)(camZ - Math.floor(camZ / 32768.0) * 32768.0);
      float height = Math.max(HazeRenderer.height, 1.0F);
      float glow = HazeRenderer.glow * HazeRenderer.tune[5];
      float clampedViewDistance = Math.clamp(client.options.getClampedViewDistance() * 16.0F, 64.0F, 512.0F);
      return Std140Builder.intoBuffer(staging.clear())
         .putMat4f(HazeRenderer.inverse)
         .putVec4(textureWidth, textureHeight, (float)(HazeRenderer.clock % 3600.0), HazeRenderer.debug)
         .putVec4(deltaCamX, (float)HazeRenderer.camY, deltaCamZ, HazeRenderer.ground)
         .putVec4(HazeRenderer.sigma(), 1.0F / height, HazeRenderer.tune[1], 1.0F / (height * HazeRenderer.tune[2]))
         .putVec4(HazeRenderer.clearRadius(), HazeRenderer.clearRadius() + 20.0F, HazeRenderer.presence, 180.0F)
         .putVec4(HazeRenderer.near, HazeRenderer.far, clampedViewDistance, HazeRenderer.skyShown)
         .putVec4(HazeRenderer.low[0], HazeRenderer.low[1], HazeRenderer.low[2], 0.0F)
         .putVec4(HazeRenderer.high[0], HazeRenderer.high[1], HazeRenderer.high[2], 0.0F)
         .putVec4(HazeRenderer.pocket[0], HazeRenderer.pocket[1], HazeRenderer.pocket[2], HazeRenderer.pocketShare)
         .putVec4(HazeRenderer.glowColour[0] * glow, HazeRenderer.glowColour[1] * glow, HazeRenderer.glowColour[2] * glow, HazeRenderer.halo)
         .putVec4(HazeRenderer.lightDir.x, HazeRenderer.lightDir.y, HazeRenderer.lightDir.z, 0.0F)
         .putVec4(HazeRenderer.creatures, shouldBindTexture ? 1.0F : 0.0F, 0.0F, 0.0F)
         .get();
   }

   private static void ensure(GpuDevice device, int textureWidth, int textureHeight) {
      if (uniforms == null) {
         uniforms = device.createBuffer(() -> "KOTH haze", 136, 240L);
         staging = MemoryUtil.memAlloc(240);
         noise = device.createTexture(() -> "KOTH haze noise", 5, TextureFormat.RGBA8, 256, 256, 1, 1);
         noiseView = device.createTextureView(noise);
         ByteBuffer buf = noiseTexels();
         device.createCommandEncoder().writeToTexture(noise, buf, Format.RGBA, 0, 0, 0, 0, 256, 256);
         MemoryUtil.memFree(buf);
      }

      if (scene == null || sceneWidth != textureWidth || sceneHeight != textureHeight) {
         if (scene != null) {
            sceneView.close();
            scene.close();
            marchView.close();
            march.close();
         }

         scene = device.createTexture(() -> "KOTH haze scene", 5, TextureFormat.RGBA8, textureWidth, textureHeight, 1, 1);
         sceneView = device.createTextureView(scene);
         march = device.createTexture(() -> "KOTH haze march", 12, TextureFormat.RGBA8, (textureWidth + 1) / 2, (textureHeight + 1) / 2, 1, 1);
         marchView = device.createTextureView(march);
         sceneWidth = textureWidth;
         sceneHeight = textureHeight;
      }
   }

   private static void ensureDepth(GpuDevice device, int textureWidth, int textureHeight) {
      if (terrainDepth == null || depthWidth != textureWidth || depthHeight != textureHeight) {
         if (terrainDepth != null) {
            terrainDepthView.close();
            terrainDepth.close();
            opaqueDepthView.close();
            opaqueDepth.close();
         }

         terrainDepth = device.createTexture(() -> "KOTH haze terrain depth", 5, TextureFormat.DEPTH32, textureWidth, textureHeight, 1, 1);
         terrainDepthView = device.createTextureView(terrainDepth);
         opaqueDepth = device.createTexture(() -> "KOTH haze opaque depth", 5, TextureFormat.DEPTH32, textureWidth, textureHeight, 1, 1);
         opaqueDepthView = device.createTextureView(opaqueDepth);
         depthWidth = textureWidth;
         depthHeight = textureHeight;
      }
   }

   static ByteBuffer noiseTexels() {
      byte[] bytes = new byte[262144];
      new Random(1751218789L).nextBytes(bytes);
      ByteBuffer memAlloc = MemoryUtil.memAlloc(bytes.length);
      memAlloc.put(bytes).clear();
      return memAlloc;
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
                  "KOTH haze: {} ms GPU per frame at {}x{}",
                  new Object[]{String.format(Locale.ROOT, "%.3f", timingMillis / timingFrames), sceneWidth, sceneHeight}
               );
            timingMillis = 0.0;
            timingFrames = 0;
         }
      }

      return commandEncoder.timerQueryBegin();
   }
}
