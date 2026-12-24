package dev.koth.visuals.render.chroma;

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
import dev.koth.visuals.module.ModuleManager;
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
import dev.koth.visuals.annotations.Nullable;
import org.lwjgl.system.MemoryUtil;

import dev.koth.visuals.module.impl.render.ChromaModule;
final class ChromaRenderer {
   private static final int UBO_SIZE = 2272;
   private static final RenderPipeline[] PIPELINES = new RenderPipeline[4];
   @Nullable
   private static GpuBuffer uniforms;
   @Nullable
   private static ByteBuffer staging;
   @Nullable
   private static GpuTexture paint;
   @Nullable
   private static GpuTextureView paintView;
   @Nullable
   private static ByteBuffer regionBytes;
   @Nullable
   private static GpuTexture scene;
   @Nullable
   private static GpuTextureView sceneView;
   @Nullable
   private static GpuTexture terrainDepth;
   @Nullable
   private static GpuTexture opaqueDepth;
   @Nullable
   private static GpuTextureView terrainDepthView;
   @Nullable
   private static GpuTextureView opaqueDepthView;
   private static int sceneWidth;
   private static int sceneHeight;
   private static boolean keptTerrain;
   private static boolean keptOpaque;
   private static boolean timing;
   @Nullable
   private static GpuQuery pendingQuery;
   private static double timingMillis;
   private static int timingFrames;

   private ChromaRenderer() {
   }

   private static RenderPipeline pipeline(boolean living, boolean masked) {
      int variant = (living ? 1 : 0) | (masked ? 2 : 0);
      if (PIPELINES[variant] != null) {
         return PIPELINES[variant];
      } else {
         Builder withSampler = RenderPipeline.builder(new Snippet[0])
            .withLocation(KothBase.id("pipeline/chroma" + (living ? "_living" : "") + (masked ? "_masked" : "")))
            .withVertexShader(KothBase.id("core/chroma"))
            .withFragmentShader(KothBase.id("core/chroma"))
            .withUniform("KothChroma", UniformType.UNIFORM_BUFFER)
            .withSampler("SceneSampler")
            .withSampler("DepthSampler")
            .withSampler("PaintSampler");
         if (living) {
            withSampler.withShaderDefine("LIVING").withSampler("TerrainDepthSampler").withSampler("OpaqueDepthSampler");
         }

         if (masked) {
            withSampler.withShaderDefine("MASKED").withSampler("HandMaskSampler");
         }

         RenderPipeline renderPipeline = withSampler.withoutBlend()
            .withDepthWrite(false)
            .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
            .withCull(false)
            .withVertexFormat(VertexFormats.EMPTY, DrawMode.TRIANGLES)
            .build();
         PIPELINES[variant] = renderPipeline;
         return renderPipeline;
      }
   }

   static void setTiming(boolean enabled) {
      timing = enabled;
      timingMillis = 0.0;
      timingFrames = 0;
   }

   static void keepDepth(boolean opaque) {
      Framebuffer framebuffer = MinecraftClient.getInstance().getFramebuffer();
      GpuTexture depthAttachment = framebuffer.getDepthAttachment();
      if (depthAttachment != null) {
         GpuDevice device = RenderSystem.getDevice();
         ensureScreen(device, framebuffer.textureWidth, framebuffer.textureHeight);
         device.createCommandEncoder().copyTextureToTexture(depthAttachment, opaque ? opaqueDepth : terrainDepth, 0, 0, 0, 0, 0, framebuffer.textureWidth, framebuffer.textureHeight);
         if (opaque) {
            keptOpaque = true;
         } else {
            keptTerrain = true;
         }
      }
   }

   static void draw(MinecraftClient client) {
      boolean living = keptTerrain && keptOpaque && ModuleManager.CHROMA.living.enabled();
      keptOpaque = false;
      keptTerrain = false;
      Framebuffer framebuffer = client.getFramebuffer();
      GpuTexture colorAttachment = framebuffer.getColorAttachment();
      GpuTextureView colorView = framebuffer.getColorAttachmentView();
      GpuTextureView depthView = framebuffer.getDepthAttachmentView();
      if (colorAttachment != null && colorView != null && depthView != null) {
         GpuDevice device = RenderSystem.getDevice();
         GpuTextureView handMask = ChromaEngine.shaders ? HandMaskRenderer.draw() : null;
         RenderPipeline renderPipeline = pipeline(living, handMask != null);
         if (device.precompilePipeline(renderPipeline).isValid()) {
            int width = framebuffer.textureWidth;
            int height = framebuffer.textureHeight;
            ensure(device);
            ensureScreen(device, width, height);
            CommandEncoder commandEncoder = device.createCommandEncoder();
            upload(commandEncoder);
            commandEncoder.copyTextureToTexture(colorAttachment, scene, 0, 0, 0, 0, 0, width, height);
            commandEncoder.writeToBuffer(uniforms.slice(), uniforms(width, height, living));
            GpuSampler sampler = RenderSystem.getSamplerCache().get(FilterMode.NEAREST);
            GpuQuery gpuQuery = timing ? beginTiming(commandEncoder) : null;

            try {
               RenderPass renderPass = commandEncoder.createRenderPass(() -> "KOTH chroma", colorView, OptionalInt.empty());

               try {
                  renderPass.setPipeline(renderPipeline);
                  RenderSystem.bindDefaultUniforms(renderPass);
                  renderPass.setUniform("KothChroma", uniforms);
                  renderPass.bindTexture("SceneSampler", sceneView, sampler);
                  renderPass.bindTexture("DepthSampler", depthView, sampler);
                  renderPass.bindTexture("PaintSampler", paintView, sampler);
                  if (living) {
                     renderPass.bindTexture("TerrainDepthSampler", terrainDepthView, sampler);
                     renderPass.bindTexture("OpaqueDepthSampler", opaqueDepthView, sampler);
                  }

                  if (handMask != null) {
                     renderPass.bindTexture("HandMaskSampler", handMask, sampler);
                  }

                  renderPass.draw(0, 3);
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
            } finally {
               if (gpuQuery != null) {
                  commandEncoder.timerQueryEnd(gpuQuery);
                  pendingQuery = gpuQuery;
               }
            }
         }
      }
   }

   private static void upload(CommandEncoder commandEncoder) {
      ByteBuffer buf = regionBytes;
      ChromaEngine.PAINT.upload((x, z, pixels) -> {
         buf.clear();
         if (pixels == null) {
            MemoryUtil.memSet(MemoryUtil.memAddress0(buf), 0, buf.capacity());
         } else {
            buf.put(pixels);
            buf.clear();
         }

         commandEncoder.writeToTexture(paint, buf, Format.RGBA, 0, 0, x, z, 32, 32);
      }, Integer.MAX_VALUE);
   }

   private static ByteBuffer uniforms(int width, int height, boolean living) {
      ChromaModule chromaModule = ModuleManager.CHROMA;
      ChromaTone chromaTone = ChromaTone.of(chromaModule.tone.get());
      int shadow = chromaTone.shadow;
      int mid = chromaTone.mid;
      int light = chromaTone.light;
      if (ChromaEngine.devTone != null) {
         shadow = ChromaEngine.devTone[0];
         mid = ChromaEngine.devTone[1];
         light = ChromaEngine.devTone[2];
      }

      double camX = ChromaEngine.camX;
      double camY = ChromaEngine.camY;
      double camZ = ChromaEngine.camZ;
      int blockX = (int)Math.floor(camX);
      int blockY = (int)Math.floor(camY);
      int blockZ = (int)Math.floor(camZ);
      int mask = 512;
      Std140Builder putVec = Std140Builder.intoBuffer(staging.clear())
         .putMat4f(ChromaEngine.inverse)
         .putVec4(width, height, 2.0F / (ChromaEngine.focal * height), (float)(ChromaEngine.clock % 3600.0))
         .putVec4((float)(camX - blockX), (float)(camY - blockY), (float)(camZ - blockZ), (float)camY)
         .putIVec4(blockX, blockY, blockZ, 0)
         .putIVec4(blockX & mask - 1, blockZ & mask - 1, ChromaEngine.PAINT.windowX() - blockX, ChromaEngine.PAINT.windowZ() - blockZ)
         .putIVec4(Math.floorMod(ChromaEngine.tick(), 65534), ChromaEngine.PAINT.fade(), Math.min(ChromaEngine.blooms.size(), 64), ChromaEngine.debug)
         .putVec4(red(shadow), green(shadow), blue(shadow), chromaModule.hint.floatValue())
         .putVec4(red(mid), green(mid), blue(mid), 1.0F)
         .putVec4(red(light), green(light), blue(light), Math.max(ChromaEngine.sky, chromaModule.hint.floatValue()))
         .putVec4(ChromaEngine.flood, living ? 1.0F : 0.0F, 0.0F, 0.0F);
      double now = ChromaEngine.clock;
      int index = 0;

      for (ChromaEngine.PaintSpot bloom : ChromaEngine.blooms) {
         if (index >= 64) {
            break;
         }

         putVec.putVec4((float)(bloom.x - camX), (float)(bloom.y - camY), (float)(bloom.z - camZ), bloom.radiusAt(now))
            .putVec4(bloom.wetAt(now), 0.0F, 0.0F, 0.0F);
         index++;
      }

      while (index < 64) {
         putVec.putVec4(0.0F, 0.0F, 0.0F, 0.0F).putVec4(0.0F, 0.0F, 0.0F, 0.0F);
         index++;
      }

      return putVec.get();
   }

   private static void ensure(GpuDevice device) {
      if (uniforms == null) {
         uniforms = device.createBuffer(() -> "KOTH chroma", 136, 2272L);
         staging = MemoryUtil.memAlloc(2272);
         regionBytes = MemoryUtil.memAlloc(4096);
         paint = device.createTexture(() -> "KOTH chroma paint", 5, TextureFormat.RGBA8, 512, 512, 1, 1);
         paintView = device.createTextureView(paint);
         ChromaEngine.PAINT.resend();
      }
   }

   private static void ensureScreen(GpuDevice device, int width, int height) {
      if (scene == null || sceneWidth != width || sceneHeight != height) {
         if (scene != null) {
            sceneView.close();
            scene.close();
            terrainDepthView.close();
            terrainDepth.close();
            opaqueDepthView.close();
            opaqueDepth.close();
         }

         scene = device.createTexture(() -> "KOTH chroma scene", 5, TextureFormat.RGBA8, width, height, 1, 1);
         sceneView = device.createTextureView(scene);
         terrainDepth = device.createTexture(() -> "KOTH chroma terrain depth", 5, TextureFormat.DEPTH32, width, height, 1, 1);
         terrainDepthView = device.createTextureView(terrainDepth);
         opaqueDepth = device.createTexture(() -> "KOTH chroma opaque depth", 5, TextureFormat.DEPTH32, width, height, 1, 1);
         opaqueDepthView = device.createTextureView(opaqueDepth);
         sceneWidth = width;
         sceneHeight = height;
         keptOpaque = false;
         keptTerrain = false;
      }
   }

   private static float red(int color) {
      return (color >>> 16 & 0xFF) / 255.0F;
   }

   private static float green(int color) {
      return (color >>> 8 & 0xFF) / 255.0F;
   }

   private static float blue(int color) {
      return (color & 0xFF) / 255.0F;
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
                  "KOTH chroma: {} ms GPU per frame ({} blooms, {} regions)",
                  new Object[]{String.format(Locale.ROOT, "%.3f", timingMillis / timingFrames), ChromaEngine.blooms.size(), ChromaEngine.PAINT.regionCount()}
               );
            timingMillis = 0.0;
            timingFrames = 0;
         }
      }

      return commandEncoder.timerQueryBegin();
   }
}
