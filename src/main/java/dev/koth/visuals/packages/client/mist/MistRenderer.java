package dev.koth.visuals.packages.client.mist;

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
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.textures.TextureFormat;
import com.mojang.blaze3d.vertex.VertexFormat.DrawMode;
import dev.koth.visuals.KothBase;
import dev.koth.visuals.player.hand.HandMaskRenderer;
import java.nio.ByteBuffer;
import java.util.Arrays;
import java.util.Locale;
import java.util.OptionalInt;
import java.util.Random;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gl.GpuSampler;
import net.minecraft.client.gl.UniformType;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.texture.NativeImage.Format;
import org.joml.Matrix4f;
import dev.koth.visuals.annotations.Nullable;
import org.lwjgl.system.MemoryUtil;

final class MistRenderer {
   private static final int UBO_SIZE = 352;
   private static final int NOISE = 256;
   private static final int PREP_EVERY = 10;
   private static final double DRIFT_WRAP = 8192.0;
   private static final RenderPipeline PREP_X = fullScreen(
      "mist_prep_x",
      "core/mist_prep",
      "BLUR_X",
      null,
      "TerrainSampler"
   );
   private static final RenderPipeline PREP_Z = fullScreen(
      "mist_prep",
      "core/mist_prep",
      null,
      null,
      "BlurSampler",
      "TerrainSampler"
   );
   private static final RenderPipeline MARCH = fullScreen(
      "mist_march",
      "core/mist_march",
      null,
      null,
      "DepthSampler",
      "KeptDepthSampler",
      "KeptSampler",
      "TerrainSampler",
      "FieldSampler",
      "NoiseSampler"
   );
   private static final RenderPipeline BLUR_X = fullScreen(
      "mist_blur_x",
      "core/mist_blur",
      "BLUR_X",
      null,
      "DepthSampler",
      "MarchSampler"
   );
   private static final RenderPipeline BLUR_Z = fullScreen(
      "mist_blur",
      "core/mist_blur",
      null,
      null,
      "DepthSampler",
      "MarchSampler"
   );
   private static final RenderPipeline MARCH_LIGHTS = fullScreen(
      "mist_march_lights",
      "core/mist_march",
      "LIGHTS",
      null,
      "DepthSampler",
      "KeptDepthSampler",
      "KeptSampler",
      "TerrainSampler",
      "FieldSampler",
      "NoiseSampler",
      "LightSampler"
   );
   private static final RenderPipeline[] COMPOSITE = new RenderPipeline[8];
   @Nullable
   private static GpuBuffer uniforms;
   @Nullable
   private static ByteBuffer staging;
   @Nullable
   private static ByteBuffer region;
   @Nullable
   private static ByteBuffer whole;
   @Nullable
   private static MistRenderer.SceneTarget terrain;
   @Nullable
   private static MistRenderer.SceneTarget blur;
   @Nullable
   private static MistRenderer.SceneTarget field;
   @Nullable
   private static MistRenderer.SceneTarget noise;
   @Nullable
   private static MistRenderer.SceneTarget smoothed;
   @Nullable
   private static MistRenderer.SceneTarget soft;
   private static final MistRenderer.SceneTarget[] marches = new MistRenderer.SceneTarget[2];
   private static int turn;
   @Nullable
   private static GpuTexture lightTexture;
   @Nullable
   private static GpuTextureView lightView;
   @Nullable
   private static ByteBuffer lightBytes;
   @Nullable
   private static GpuTexture terrainDepth;
   @Nullable
   private static GpuTexture opaqueDepth;
   @Nullable
   private static GpuTexture keptDepth;
   @Nullable
   private static GpuTextureView terrainDepthView;
   @Nullable
   private static GpuTextureView opaqueDepthView;
   @Nullable
   private static GpuTextureView keptDepthView;
   private static int width;
   private static int height;
   private static int depthWidth;
   private static int depthHeight;
   private static int prepCountdown;
   private static boolean fieldReady;
   private static final long KEPT_GAP = 250000000L;
   private static final Matrix4f lastViewProj = new Matrix4f();
   private static double lastX;
   private static double lastY;
   private static double lastZ;
   private static long lastDrawn;
   private static boolean marched;
   private static int quarter;
   private static int keptFrames;
   static boolean keep = true;
   private static final String[] PARTS = new String[]{
      "field",
      "march",
      "composite"
   };
   private static boolean timing;
   private static final GpuQuery[] pendingQueries = new GpuQuery[PARTS.length];
   private static final double[] timingMillis = new double[PARTS.length];
   private static final int[] timingCounts = new int[PARTS.length];
   private static int timingFrames;
   private static boolean timingFrame;

   private MistRenderer() {
   }

   private static RenderPipeline fullScreen(String name, String fragmentShader, @Nullable String define, @Nullable BlendFunction mapper, String... samplers) {
      Builder withVertexFormat = RenderPipeline.builder(new Snippet[0])
         .withLocation(KothBase.id("pipeline/" + name))
         .withVertexShader(KothBase.id("core/mist"))
         .withFragmentShader(KothBase.id(fragmentShader))
         .withUniform("KothMist", UniformType.UNIFORM_BUFFER)
         .withDepthWrite(false)
         .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
         .withCull(false)
         .withVertexFormat(VertexFormats.EMPTY, DrawMode.TRIANGLES);
      if (mapper != null) {
         withVertexFormat.withBlend(mapper);
      } else {
         withVertexFormat.withoutBlend();
      }

      for (String sampler : samplers) {
         withVertexFormat.withSampler(sampler);
      }

      if (define != null) {
         withVertexFormat.withShaderDefine(define);
      }

      return withVertexFormat.build();
   }

   private static RenderPipeline composite(boolean masked, boolean creatures, boolean lights) {
      int index = (masked ? 1 : 0) | (creatures ? 2 : 0) | (lights ? 4 : 0);
      RenderPipeline renderPipeline = COMPOSITE[index];
      if (renderPipeline == null) {
         Builder withVertexFormat = RenderPipeline.builder(new Snippet[0])
            .withLocation(KothBase.id("pipeline/mist" + (masked ? "_masked" : "") + (creatures ? "_creatures" : "") + (lights ? "_lights" : "")))
            .withVertexShader(KothBase.id("core/mist"))
            .withFragmentShader(KothBase.id("core/mist"))
            .withUniform("KothMist", UniformType.UNIFORM_BUFFER)
            .withSampler("DepthSampler")
            .withSampler("MarchSampler")
            .withSampler("TerrainSampler")
            .withSampler("FieldSampler")
            .withSampler("NoiseSampler")
            .withBlend(BlendFunction.TRANSLUCENT_PREMULTIPLIED_ALPHA)
            .withDepthWrite(false)
            .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
            .withCull(false)
            .withVertexFormat(VertexFormats.EMPTY, DrawMode.TRIANGLES);
         if (masked) {
            withVertexFormat.withShaderDefine("MASKED").withSampler("HandMaskSampler");
         }

         if (creatures) {
            withVertexFormat.withShaderDefine("CREATURES").withSampler("TerrainDepthSampler").withSampler("OpaqueDepthSampler");
         }

         if (lights) {
            withVertexFormat.withShaderDefine("LIGHTS").withSampler("LightSampler");
         }

         renderPipeline = withVertexFormat.build();
         COMPOSITE[index] = renderPipeline;
      }

      return renderPipeline;
   }

   static void setTiming(boolean enabled) {
      timing = enabled;
      Arrays.fill(timingMillis, 0.0);
      Arrays.fill(timingCounts, 0);
      timingFrames = 0;
   }

   static void keepDepth(boolean opaque) {
      Framebuffer framebuffer = MinecraftClient.getInstance().getFramebuffer();
      GpuTexture depthAttachment = framebuffer.getDepthAttachment();
      if (depthAttachment != null) {
         GpuDevice device = RenderSystem.getDevice();
         ensureDepth(device, framebuffer.textureWidth, framebuffer.textureHeight);
         device.createCommandEncoder().copyTextureToTexture(depthAttachment, opaque ? opaqueDepth : terrainDepth, 0, 0, 0, 0, 0, framebuffer.textureWidth, framebuffer.textureHeight);
      }
   }

   static void draw(MinecraftClient client) {
      Framebuffer framebuffer = client.getFramebuffer();
      GpuTextureView colorView = framebuffer.getColorAttachmentView();
      GpuTextureView depthView = framebuffer.getDepthAttachmentView();
      if (colorView != null && depthView != null) {
         GpuDevice device = RenderSystem.getDevice();
         GpuTextureView handMask = MistState.shaders ? HandMaskRenderer.draw() : null;
         int frameWidth = framebuffer.textureWidth;
         int frameHeight = framebuffer.textureHeight;
         boolean creatures = MistState.creatures > 0.001F
            && MistState.keptTerrain
            && MistState.keptOpaque
            && terrainDepth != null
            && depthWidth == frameWidth
            && depthHeight == frameHeight;
         boolean lights = MistState.lanterns > 0.001F && MistState.lights.any();
         RenderPipeline compositePipeline = composite(handMask != null, creatures, lights);
         RenderPipeline marchPipeline = lights ? MARCH_LIGHTS : MARCH;

         for (RenderPipeline pipeline : new RenderPipeline[]{PREP_X, PREP_Z, marchPipeline, BLUR_X, BLUR_Z, compositePipeline}) {
            if (!device.precompilePipeline(pipeline).isValid()) {
               return;
            }
         }

         ensure(device, frameWidth, frameHeight);
         CommandEncoder commandEncoder = device.createCommandEncoder();
         timingFrame = timing && collectTiming();
         int quarterFrame = refresh();
         GpuSampler nearestSampler = RenderSystem.getSamplerCache().get(FilterMode.NEAREST);
         GpuSampler linearSampler = RenderSystem.getSamplerCache().getRepeated(FilterMode.LINEAR);
         GpuQuery gpuQuery = startPart(commandEncoder, 0);
         boolean terrainUploaded = upload(commandEncoder);
         if (MistState.lights.takeChanged()) {
            ByteBuffer clear = lightBytes.clear();
            MistState.lights.encode(clear);
            clear.clear();
            commandEncoder.writeToTexture(lightTexture, clear, Format.LUMINANCE, 0, 0, 0, 0, 528, 264);
         }

         commandEncoder.writeToBuffer(uniforms.slice(), uniforms(frameWidth, frameHeight, creatures, quarterFrame));
         if (terrainUploaded || !fieldReady || --prepCountdown <= 0) {
            prepCountdown = 10;
            fieldReady = true;
            RenderPass renderPass = begin(commandEncoder, "blur", blur, PREP_X);

            try {
               renderPass.bindTexture("TerrainSampler", terrain.view, nearestSampler);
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

            renderPass = begin(commandEncoder, "field", field, PREP_Z);

            try {
               renderPass.bindTexture("BlurSampler", blur.view, nearestSampler);
               renderPass.bindTexture("TerrainSampler", terrain.view, linearSampler);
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
         }

         gpuQuery = nextPart(commandEncoder, gpuQuery, 1);
         GpuSampler filterSampler = RenderSystem.getSamplerCache().get(FilterMode.LINEAR);
         turn ^= 1;
         MistRenderer.SceneTarget march = marches[turn];
         RenderPass pass = begin(commandEncoder, "march", march, marchPipeline);

         try {
            pass.bindTexture("DepthSampler", depthView, nearestSampler);
            pass.bindTexture("KeptDepthSampler", keptDepthView, nearestSampler);
            pass.bindTexture("KeptSampler", marches[turn ^ 1].view, nearestSampler);
            pass.bindTexture("TerrainSampler", terrain.view, linearSampler);
            pass.bindTexture("FieldSampler", field.view, linearSampler);
            pass.bindTexture("NoiseSampler", noise.view, linearSampler);
            if (lights) {
               pass.bindTexture("LightSampler", lightView, filterSampler);
            }

            pass.draw(0, 3);
         } catch (Throwable error) {
            if (pass != null) {
               try {
                  pass.close();
               } catch (Throwable suppressed) {
                  error.addSuppressed(suppressed);
               }
            }

            throw error;
         }

         if (pass != null) {
            pass.close();
         }

         commandEncoder.copyTextureToTexture(framebuffer.getDepthAttachment(), keptDepth, 0, 0, 0, 0, 0, frameWidth, frameHeight);
         pass = begin(commandEncoder, "smooth x", smoothed, BLUR_X);

         try {
            pass.bindTexture("DepthSampler", depthView, nearestSampler);
            pass.bindTexture("MarchSampler", march.view, nearestSampler);
            pass.draw(0, 3);
         } catch (Throwable error) {
            if (pass != null) {
               try {
                  pass.close();
               } catch (Throwable suppressed) {
                  error.addSuppressed(suppressed);
               }
            }

            throw error;
         }

         if (pass != null) {
            pass.close();
         }

         pass = begin(commandEncoder, "smooth z", soft, BLUR_Z);

         try {
            pass.bindTexture("DepthSampler", depthView, nearestSampler);
            pass.bindTexture("MarchSampler", smoothed.view, nearestSampler);
            pass.draw(0, 3);
         } catch (Throwable error) {
            if (pass != null) {
               try {
                  pass.close();
               } catch (Throwable suppressed) {
                  error.addSuppressed(suppressed);
               }
            }

            throw error;
         }

         if (pass != null) {
            pass.close();
         }

         gpuQuery = nextPart(commandEncoder, gpuQuery, 2);
         pass = commandEncoder.createRenderPass(() -> "KOTH mist", colorView, OptionalInt.empty());

         try {
            pass.setPipeline(compositePipeline);
            RenderSystem.bindDefaultUniforms(pass);
            pass.setUniform("KothMist", uniforms);
            pass.bindTexture("DepthSampler", depthView, nearestSampler);
            pass.bindTexture("MarchSampler", soft.view, nearestSampler);
            pass.bindTexture("TerrainSampler", terrain.view, linearSampler);
            pass.bindTexture("FieldSampler", field.view, linearSampler);
            pass.bindTexture("NoiseSampler", noise.view, linearSampler);
            if (creatures) {
               pass.bindTexture("TerrainDepthSampler", terrainDepthView, nearestSampler);
               pass.bindTexture("OpaqueDepthSampler", opaqueDepthView, nearestSampler);
            }

            if (lights) {
               pass.bindTexture("LightSampler", lightView, filterSampler);
            }

            if (handMask != null) {
               pass.bindTexture("HandMaskSampler", handMask, nearestSampler);
            }

            pass.draw(0, 3);
         } catch (Throwable error) {
            if (pass != null) {
               try {
                  pass.close();
               } catch (Throwable suppressed) {
                  error.addSuppressed(suppressed);
               }
            }

            throw error;
         }

         if (pass != null) {
            pass.close();
         }

         nextPart(commandEncoder, gpuQuery, -1);
      }
   }

   private static boolean upload(CommandEncoder commandEncoder) {
      TerrainHeightMap map = MistState.terrain;
      if (map.allDirty()) {
         ByteBuffer wholeBuffer = whole.clear();

         for (int i = 0; i < 512; i++) {
            map.encodeRow(i * 512, 512, wholeBuffer);
         }

         wholeBuffer.clear();
         commandEncoder.writeToTexture(terrain.texture, wholeBuffer, Format.RGBA, 0, 0, 0, 0, 512, 512);
         map.uploaded();
         return true;
      } else {
         int dirtyCount = map.dirtyCount();

         for (int j = 0; j < dirtyCount; j++) {
            int dirtyIndex = map.dirty(j);
            ByteBuffer regionBuffer = region.clear();
            map.encode(dirtyIndex, regionBuffer);
            regionBuffer.clear();
            commandEncoder.writeToTexture(terrain.texture, regionBuffer, Format.RGBA, 0, 0, dirtyIndex % 32 * 16, dirtyIndex / 32 * 16, 16, 16);
         }

         map.uploaded();
         return dirtyCount > 0;
      }
   }

   private static RenderPass begin(CommandEncoder commandEncoder, String text, MistRenderer.SceneTarget target, RenderPipeline marchPipeline) {
      RenderPass renderPass = commandEncoder.createRenderPass(() -> "KOTH mist " + text, target.view, OptionalInt.empty());
      renderPass.setPipeline(marchPipeline);
      RenderSystem.bindDefaultUniforms(renderPass);
      renderPass.setUniform("KothMist", uniforms);
      return renderPass;
   }

   private static int refresh() {
      long now = System.nanoTime();
      boolean reusable = keep && marched && now - lastDrawn < 250000000L;
      lastDrawn = now;
      if (!reusable) {
         marched = true;
         return -1;
      } else {
         keptFrames++;
         quarter = quarter + 1 & 3;
         return quarter;
      }
   }

   static int keptFrames() {
      return keptFrames;
   }

   private static ByteBuffer uniforms(int frameWidth, int frameHeight, boolean hasCreatures, int quarterIndex) {
      int tile = 512;
      float camXLocal = (float)(MistState.camX - Math.floor(MistState.camX / tile) * tile);
      float camZLocal = (float)(MistState.camZ - Math.floor(MistState.camZ / tile) * tile);
      double windX = MistState.camX + MistState.windX;
      double windZ = MistState.camZ + MistState.windZ;
      float driftX = (float)(windX - Math.floor(windX / 8192.0) * 8192.0);
      float driftZ = (float)(windZ - Math.floor(windZ / 8192.0) * 8192.0);
      float heightScale = Math.max(MistState.height, 1.0F);
      Std140Builder putVec = Std140Builder.intoBuffer(staging.clear())
         .putMat4f(MistState.inverse)
         .putVec4(frameWidth, frameHeight, (frameWidth + 1) / 2, (frameHeight + 1) / 2)
         .putVec4(camXLocal, (float)MistState.camY, camZLocal, MistState.terrain.base())
         .putVec4(driftX, (float)MistState.camY, driftZ, (float)MistState.rise)
         .putVec4(MistState.sigma(), 1.0F / heightScale, MistState.tune[2], 1.0F / (heightScale * MistState.tune[3]))
         .putVec4(MistState.clearRadius(), MistState.skyReach(), MistState.terrain.regionalGround(), MistState.presence)
         .putVec4(MistState.near, MistState.far, MistState.shaders ? 1.0F : 0.0F, MistState.debug)
         .putVec4(MistState.ambient[0], MistState.ambient[1], MistState.ambient[2], MistState.tune[7] * MistState.beams)
         .putVec4(MistState.light[0], MistState.light[1], MistState.light[2], MistState.glow)
         .putVec4(MistState.lightDir.x, MistState.lightDir.y, MistState.lightDir.z, MistState.beams)
         .putVec4(MistState.lantern[0] * MistState.lanterns, MistState.lantern[1] * MistState.lanterns, MistState.lantern[2] * MistState.lanterns, 0.0F)
         .putVec4(quarterIndex, 0.0F, 0.0F, 0.0F)
         .putVec4(MistState.creatures, hasCreatures ? 1.0F : 0.0F, MistState.tune[5], MistState.tune[6])
         .putMat4f(lastViewProj)
         .putVec4((float)(MistState.camX - lastX), (float)(MistState.camY - lastY), (float)(MistState.camZ - lastZ), 0.0F);
      lastViewProj.set(MistState.viewProj);
      lastX = MistState.camX;
      lastY = MistState.camY;
      lastZ = MistState.camZ;
      return putVec.get();
   }

   private static void ensure(GpuDevice device, int targetWidth, int targetHeight) {
      if (uniforms == null) {
         uniforms = device.createBuffer(() -> "KOTH mist", 136, 352L);
         staging = MemoryUtil.memAlloc(352);
         region = MemoryUtil.memAlloc(1024);
         whole = MemoryUtil.memAlloc(1048576);
         terrain = new MistRenderer.SceneTarget(device, "terrain", 512, 512, false);
         blur = new MistRenderer.SceneTarget(device, "blur", 512, 512, true);
         field = new MistRenderer.SceneTarget(device, "field", 512, 512, true);
         noise = new MistRenderer.SceneTarget(device, "noise", 256, 256, false);
         lightTexture = device.createTexture(() -> "KOTH mist lights", 5, TextureFormat.RED8, 528, 264, 1, 1);
         lightView = device.createTextureView(lightTexture);
         lightBytes = MemoryUtil.memAlloc(139392);
         device.createCommandEncoder().writeToTexture(noise.texture, noiseTexels(), Format.RGBA, 0, 0, 0, 0, 256, 256);
         MistState.terrain.forget();
         MistState.lights.forget();
         fieldReady = false;
      }

      int halfWidth = (targetWidth + 1) / 2;
      int halfHeight = (targetHeight + 1) / 2;
      if (soft == null || width != targetWidth || height != targetHeight) {
         if (soft != null) {
            marches[0].close();
            marches[1].close();
            smoothed.close();
            soft.close();
            keptDepthView.close();
            keptDepth.close();
         }

         marches[0] = new MistRenderer.SceneTarget(device, "march", halfWidth, halfHeight, true);
         marches[1] = new MistRenderer.SceneTarget(device, "last march", halfWidth, halfHeight, true);
         smoothed = new MistRenderer.SceneTarget(device, "smoothed", halfWidth, halfHeight, true);
         soft = new MistRenderer.SceneTarget(device, "soft", halfWidth, halfHeight, true);
         keptDepth = device.createTexture(() -> "KOTH mist kept depth", 5, TextureFormat.DEPTH32, targetWidth, targetHeight, 1, 1);
         keptDepthView = device.createTextureView(keptDepth);
         width = targetWidth;
         height = targetHeight;
         marched = false;
      }
   }

   private static void ensureDepth(GpuDevice device, int targetWidth, int targetHeight) {
      if (terrainDepth == null || depthWidth != targetWidth || depthHeight != targetHeight) {
         if (terrainDepth != null) {
            terrainDepthView.close();
            terrainDepth.close();
            opaqueDepthView.close();
            opaqueDepth.close();
         }

         terrainDepth = device.createTexture(() -> "KOTH mist terrain depth", 5, TextureFormat.DEPTH32, targetWidth, targetHeight, 1, 1);
         terrainDepthView = device.createTextureView(terrainDepth);
         opaqueDepth = device.createTexture(() -> "KOTH mist opaque depth", 5, TextureFormat.DEPTH32, targetWidth, targetHeight, 1, 1);
         opaqueDepthView = device.createTextureView(opaqueDepth);
         depthWidth = targetWidth;
         depthHeight = targetHeight;
      }
   }

   static ByteBuffer noiseTexels() {
      Random random = new Random(1835627380L);
      byte[] primaryNoise = new byte[65536];
      byte[] secondaryNoise = new byte[65536];
      random.nextBytes(primaryNoise);
      random.nextBytes(secondaryNoise);
      ByteBuffer memAlloc = MemoryUtil.memAlloc(262144);

      for (int i = 0; i < 256; i++) {
         for (int j = 0; j < 256; j++) {
            int index = i * 256 + j;
            int shiftedIndex = (i + 17 & 0xFF) * 256 + (j + 37 & 0xFF);
            memAlloc.put(primaryNoise[index]).put(primaryNoise[shiftedIndex]).put(secondaryNoise[index]).put(secondaryNoise[shiftedIndex]);
         }
      }

      memAlloc.clear();
      return memAlloc;
   }

   @Nullable
   private static GpuQuery startPart(CommandEncoder commandEncoder, int part) {
      if (!timingFrame) {
         return null;
      } else {
         GpuQuery timerQueryBegin = commandEncoder.timerQueryBegin();
         pendingQueries[part] = timerQueryBegin;
         return timerQueryBegin;
      }
   }

   @Nullable
   private static GpuQuery nextPart(CommandEncoder commandEncoder, @Nullable GpuQuery gpuQuery, int part) {
      if (gpuQuery != null) {
         commandEncoder.timerQueryEnd(gpuQuery);
      }

      return part < 0 ? null : startPart(commandEncoder, part);
   }

   private static boolean collectTiming() {
      for (GpuQuery query : pendingQueries) {
         if (query != null && query.getValue().isEmpty()) {
            return false;
         }
      }

      boolean collected = false;

      for (int i = 0; i < PARTS.length; i++) {
         GpuQuery gpuQuery = pendingQueries[i];
         if (gpuQuery != null) {
            timingMillis[i] = timingMillis[i] + gpuQuery.getValue().getAsLong() / 1000000.0;
            timingCounts[i]++;
            gpuQuery.close();
            pendingQueries[i] = null;
            collected = true;
         }
      }

      if (collected && ++timingFrames == 240) {
         StringBuilder builder = new StringBuilder();
         double total = 0.0;

         for (int j = 0; j < PARTS.length; j++) {
            double average = timingMillis[j] / Math.max(timingCounts[j], 1);
            total += average;
            builder.append(j == 0 ? "" : ", ").append(PARTS[j]).append(' ').append(String.format(Locale.ROOT, "%.3f", average));
         }

         KothBase.LOGGER
            .info("KOTH mist: {} ms GPU per frame at {}x{}: {}", new Object[]{String.format(Locale.ROOT, "%.3f", total), width, height, builder});
         Arrays.fill(timingMillis, 0.0);
         Arrays.fill(timingCounts, 0);
         timingFrames = 0;
      }

      return true;
   }

   private static final class SceneTarget {
      final GpuTexture texture;
      final GpuTextureView view;
      final int width;
      final int height;

      SceneTarget(GpuDevice device, String text, int texWidth, int texHeight, boolean renderTarget) {
         int usage = 4 | (renderTarget ? 8 : 1);
         this.texture = device.createTexture(() -> "KOTH mist " + text, usage, TextureFormat.RGBA8, texWidth, texHeight, 1, 1);
         this.view = device.createTextureView(this.texture);
         this.width = texWidth;
         this.height = texHeight;
      }

      void close() {
         this.view.close();
         this.texture.close();
      }
   }
}
