package dev.koth.visuals.packages.client.cyberspace;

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
import dev.koth.visuals.render.ambience.Palette;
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
import dev.koth.visuals.annotations.Nullable;
import org.lwjgl.system.MemoryUtil;

final class CyberspaceRenderer {
   private static final int UBO_SIZE = 336;
   private static final RenderPipeline PIPELINE = pipeline(false);
   private static final RenderPipeline MASKED = pipeline(true);
   private static final RenderPipeline FLIGHT = flightPipeline(false);
   private static final RenderPipeline FLIGHT_MASKED = flightPipeline(true);
   private static final int OBJECT_VEC4S = 4;
   private static final int MAX_OBJECTS = 124;
   private static final int FLIGHT_SIZE = 8288;
   @Nullable
   private static GpuBuffer uniforms;
   @Nullable
   private static ByteBuffer staging;
   @Nullable
   private static GpuBuffer flightUniforms;
   @Nullable
   private static ByteBuffer flightStaging;
   private static final double[] trail = new double[9];
   @Nullable
   private static GpuTexture scene;
   @Nullable
   private static GpuTextureView sceneView;
   private static int sceneWidth;
   private static int sceneHeight;
   private static float[] palette = new float[9];
   private static final float[] paletteTarget = new float[9];
   private static boolean paletteSettled;
   private static boolean timing;
   @Nullable
   private static GpuQuery pendingQuery;
   private static double timingMillis;
   private static int timingFrames;

   private CyberspaceRenderer() {
   }

   private static RenderPipeline pipeline(boolean masked) {
      Builder withVertexFormat = RenderPipeline.builder(new Snippet[0])
         .withLocation(KothBase.id(masked ? "pipeline/cyberspace_masked" : "pipeline/cyberspace"))
         .withVertexShader(KothBase.id("core/cyberspace"))
         .withFragmentShader(KothBase.id("core/cyberspace"))
         .withUniform("Fog", UniformType.UNIFORM_BUFFER)
         .withUniform("KothCyberspace", UniformType.UNIFORM_BUFFER)
         .withSampler("SceneSampler")
         .withSampler("DepthSampler")
         .withoutBlend()
         .withDepthWrite(false)
         .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
         .withCull(false)
         .withVertexFormat(VertexFormats.EMPTY, DrawMode.TRIANGLES);
      if (masked) {
         withVertexFormat.withShaderDefine("MASKED").withSampler("HandMaskSampler");
      }

      return withVertexFormat.build();
   }

   private static RenderPipeline flightPipeline(boolean masked) {
      Builder withVertexFormat = RenderPipeline.builder(new Snippet[0])
         .withLocation(KothBase.id(masked ? "pipeline/cyberspace_flight_masked" : "pipeline/cyberspace_flight"))
         .withVertexShader(KothBase.id("core/cyberspace_flight"))
         .withFragmentShader(KothBase.id("core/cyberspace_flight"))
         .withUniform("KothCyberspace", UniformType.UNIFORM_BUFFER)
         .withUniform("KothCyberspaceFlight", UniformType.UNIFORM_BUFFER)
         .withSampler("DepthSampler")
         .withBlend(BlendFunction.TRANSLUCENT_PREMULTIPLIED_ALPHA)
         .withDepthWrite(false)
         .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
         .withCull(false)
         .withVertexFormat(VertexFormats.EMPTY, DrawMode.TRIANGLES);
      if (masked) {
         withVertexFormat.withShaderDefine("MASKED").withSampler("HandMaskSampler");
      }

      return withVertexFormat.build();
   }

   static void setTiming(boolean enabled) {
      timing = enabled;
      timingMillis = 0.0;
      timingFrames = 0;
   }

   static void draw(MinecraftClient client) {
      Framebuffer framebuffer = client.getFramebuffer();
      GpuTexture colorAttachment = framebuffer.getColorAttachment();
      GpuTextureView colorView = framebuffer.getColorAttachmentView();
      GpuTextureView depthView = framebuffer.getDepthAttachmentView();
      if (colorAttachment != null && colorView != null && depthView != null && Cyberspace.fog != null) {
         GpuDevice device = RenderSystem.getDevice();
         GpuTextureView handMask = Cyberspace.shaders ? HandMaskRenderer.draw() : null;
         RenderPipeline pipeline = handMask != null ? MASKED : PIPELINE;
         if (device.precompilePipeline(pipeline).isValid()) {
            int width = framebuffer.textureWidth;
            int height = framebuffer.textureHeight;
            ensure(device, width, height);
            CommandEncoder commandEncoder = device.createCommandEncoder();
            commandEncoder.copyTextureToTexture(colorAttachment, scene, 0, 0, 0, 0, 0, width, height);
            commandEncoder.writeToBuffer(uniforms.slice(), uniforms(width, height, handMask != null));
            GpuQuery gpuQuery = timing ? beginTiming(commandEncoder) : null;
            GpuSampler sampler = RenderSystem.getSamplerCache().get(FilterMode.NEAREST);
            RenderPass renderPass = commandEncoder.createRenderPass(() -> "KOTH cyberspace", colorView, OptionalInt.empty());

            try {
               renderPass.setPipeline(pipeline);
               RenderSystem.bindDefaultUniforms(renderPass);
               renderPass.setUniform("Fog", Cyberspace.fog);
               renderPass.setUniform("KothCyberspace", uniforms);
               renderPass.bindTexture("SceneSampler", sceneView, sampler);
               renderPass.bindTexture("DepthSampler", depthView, sampler);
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

            try {
               drawFlight(device, commandEncoder, colorView, depthView, handMask, sampler);
            } finally {
               if (gpuQuery != null) {
                  commandEncoder.timerQueryEnd(gpuQuery);
                  pendingQuery = gpuQuery;
               }
            }
         }
      }
   }

   private static void drawFlight(GpuDevice device, CommandEncoder commandEncoder, GpuTextureView colorView, GpuTextureView depthView, @Nullable GpuTextureView handMask, GpuSampler sampler) {
      if (!(Cyberspace.flight <= 0.001F) && (!CyberspacePackets.packets.isEmpty() || !CyberspacePackets.bits.isEmpty())) {
         RenderPipeline pipeline = handMask != null ? FLIGHT_MASKED : FLIGHT;
         if (device.precompilePipeline(pipeline).isValid()) {
            if (flightUniforms == null) {
               flightUniforms = device.createBuffer(() -> "KOTH cyberspace flight", 136, 8288L);
               flightStaging = MemoryUtil.memCalloc(8288);
            }

            Std140Builder putVec = Std140Builder.intoBuffer(flightStaging.clear())
               .putMat4f(Cyberspace.viewProj)
               .putVec4(Cyberspace.right.x, Cyberspace.right.y, Cyberspace.right.z, 0.0F)
               .putVec4(Cyberspace.up.x, Cyberspace.up.y, Cyberspace.up.z, 0.0F);
            int count = 0;

            for (CyberspacePackets.Streak streak : CyberspacePackets.packets) {
               if (count >= 124) {
                  break;
               }

               float brightness = digital(streak.x, streak.y, streak.z) * Cyberspace.flight * smoothstep(0.0F, 0.25F, streak.age);
               if (!(brightness <= 0.001F)) {
                  CyberspacePackets.trail(streak, trail);
                  float opacity = streak.stopped >= 0.0F ? 1.0F - smoothstep(0.0F, 0.15F, streak.stopped) : 1.0F;
                  putVec.putVec4(rx(trail[0]), ry(trail[1]), rz(trail[2]), streak.size)
                     .putVec4(rx(trail[3]), ry(trail[4]), rz(trail[5]), brightness)
                     .putVec4(rx(trail[6]), ry(trail[7]), rz(trail[8]), 1.0F)
                     .putVec4(streak.tint, 0.0F, 0.0F, opacity);
                  count++;
               }
            }

            for (CyberspacePackets.Debris bit : CyberspacePackets.bits) {
               if (count >= 124) {
                  break;
               }

               float bitBrightness = digital(bit.x, bit.y, bit.z) * Cyberspace.flight;
               float lifeFade = smoothstep(0.0F, 0.4F, bit.age) * (1.0F - smoothstep(bit.life - 0.9F, bit.life, bit.age));
               if (!(bitBrightness * lifeFade <= 0.001F)) {
                  float screenX = rx(bit.x);
                  float screenY = ry(bit.y);
                  float screenZ = rz(bit.z);
                  putVec.putVec4(screenX, screenY, screenZ, bit.size * (0.4F + 0.6F * lifeFade))
                     .putVec4(screenX, screenY, screenZ, bitBrightness)
                     .putVec4(screenX, screenY, screenZ, 0.0F)
                     .putVec4(bit.tint, 1.0F, bit.spin, lifeFade);
                  count++;
               }
            }

            if (count != 0) {
               ByteBuffer byteBuffer = putVec.get();
               commandEncoder.writeToBuffer(flightUniforms.slice(0L, byteBuffer.remaining()), byteBuffer);
               RenderPass renderPass = commandEncoder.createRenderPass(() -> "KOTH cyberspace flight", colorView, OptionalInt.empty());

               try {
                  renderPass.setPipeline(pipeline);
                  RenderSystem.bindDefaultUniforms(renderPass);
                  renderPass.setUniform("KothCyberspace", uniforms);
                  renderPass.setUniform("KothCyberspaceFlight", flightUniforms);
                  renderPass.bindTexture("DepthSampler", depthView, sampler);
                  if (handMask != null) {
                     renderPass.bindTexture("HandMaskSampler", handMask, sampler);
                  }

                  renderPass.draw(0, count * 18);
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
   }

   private static float digital(double x, double y, double z) {
      double dx = x - Cyberspace.originX;
      double dy = y - Cyberspace.originY;
      double dz = z - Cyberspace.originZ;
      float distance = (float)Math.sqrt(dx * dx + dy * dy + dz * dz);
      float outerFade = Cyberspace.outer >= Cyberspace.far ? 1.0F : 1.0F - smoothstep(Cyberspace.outer - 0.6F, Cyberspace.outer + 0.6F, distance);
      float innerFade = Cyberspace.inner <= 0.0F ? 1.0F : smoothstep(Cyberspace.inner - 0.6F, Cyberspace.inner + 0.6F, distance);
      return outerFade * innerFade;
   }

   private static float rx(double x) {
      return (float)(x - Cyberspace.camX);
   }

   private static float ry(double y) {
      return (float)(y - Cyberspace.camY);
   }

   private static float rz(double z) {
      return (float)(z - Cyberspace.camZ);
   }

   private static ByteBuffer uniforms(int width, int height, boolean masked) {
      dev.koth.visuals.module.impl.render.Cyberspace cyberspace = ModuleManager.CYBERSPACE;
      ease(Palette.resolve(cyberspace.palette.get(), cyberspace.color.argb()));
      int camBlockX = (int)Math.floor(Cyberspace.camX);
      int camBlockY = (int)Math.floor(Cyberspace.camY);
      int camBlockZ = (int)Math.floor(Cyberspace.camZ);
      float far = Cyberspace.far;
      float outer = Cyberspace.outer >= far ? 1.0E9F : Cyberspace.outer;
      float inner = Cyberspace.inner <= 0.0F ? -100.0F : Cyberspace.inner;
      float horizonFade = smoothstep(0.55F * far, far, Cyberspace.outer >= far ? far : Cyberspace.outer)
         * (1.0F - smoothstep(0.55F * far, far, Math.max(Cyberspace.inner, 0.0F)));
      float sunAngle = Cyberspace.sunAngle;
      float moonAngle = Cyberspace.moonAngle;
      Std140Builder putVec = Std140Builder.intoBuffer(staging.clear())
         .putMat4f(Cyberspace.inverse)
         .putIVec4(camBlockX, camBlockY, camBlockZ, masked ? 1 : 0)
         .putVec4((float)(Cyberspace.camX - camBlockX), (float)(Cyberspace.camY - camBlockY), (float)(Cyberspace.camZ - camBlockZ), (float)(Cyberspace.clock % 3600.0))
         .putVec4(width, height, Cyberspace.focal, Cyberspace.glow)
         .putVec4(palette[0], palette[1], palette[2], Cyberspace.reality)
         .putVec4(palette[3], palette[4], palette[5], Cyberspace.circuits)
         .putVec4(palette[6], palette[7], palette[8], Cyberspace.sky)
         .putVec4(Cyberspace.porcelain, 0.0F, Cyberspace.glitch, (float)Math.floor(Cyberspace.clock * 18.0) % 997.0F)
         .putVec4(-((float)Math.sin(sunAngle)), (float)Math.cos(sunAngle), 0.0F, Cyberspace.overworld ? 1.0F : 0.0F)
         .putVec4(-((float)Math.sin(moonAngle)), (float)Math.cos(moonAngle), 0.0F, 0.0F)
         .putVec4(
            (float)(Cyberspace.originX - Cyberspace.camX), (float)(Cyberspace.originY - Cyberspace.camY), (float)(Cyberspace.originZ - Cyberspace.camZ), outer
         )
         .putVec4(inner, horizonFade, far, 0.0F)
         .putIVec4(Cyberspace.targetX, Cyberspace.targetY, Cyberspace.targetZ, Cyberspace.targeting ? 1 : 0)
         .putVec4(Cyberspace.mining, Cyberspace.targetAge, Cyberspace.shaders ? 1.0F : 0.0F, 0.0F);

      for (int i = 0; i < 4; i++) {
         double scanDistance = Cyberspace.scans[i * 4 + 3];
         putVec.putVec4(
            (float)(Cyberspace.scans[i * 4] - Cyberspace.camX),
            (float)(Cyberspace.scans[i * 4 + 1] - Cyberspace.camY),
            (float)(Cyberspace.scans[i * 4 + 2] - Cyberspace.camZ),
            (float)scanDistance
         );
      }

      return putVec.get();
   }

   private static void ease(Palette resolve) {
      set(0, resolve.first);
      set(3, resolve.second);
      set(6, resolve.accent);
      float rate = paletteSettled ? 0.12F : 1.0F;
      paletteSettled = true;

      for (int i = 0; i < palette.length; i++) {
         palette[i] = palette[i] + (paletteTarget[i] - palette[i]) * rate;
      }
   }

   private static void set(int offset, int color) {
      paletteTarget[offset] = (color >>> 16 & 0xFF) / 255.0F;
      paletteTarget[offset + 1] = (color >>> 8 & 0xFF) / 255.0F;
      paletteTarget[offset + 2] = (color & 0xFF) / 255.0F;
   }

   private static float smoothstep(float lowerEdge, float upperEdge, float input) {
      float ratio = Math.max(0.0F, Math.min((input - lowerEdge) / (upperEdge - lowerEdge), 1.0F));
      return ratio * ratio * (3.0F - 2.0F * ratio);
   }

   private static void ensure(GpuDevice device, int width, int height) {
      if (uniforms == null) {
         uniforms = device.createBuffer(() -> "KOTH cyberspace", 136, 336L);
         staging = MemoryUtil.memAlloc(336);
      }

      if (scene == null || sceneWidth != width || sceneHeight != height) {
         if (scene != null) {
            sceneView.close();
            scene.close();
         }

         scene = device.createTexture(() -> "KOTH cyberspace scene", 5, TextureFormat.RGBA8, width, height, 1, 1);
         sceneView = device.createTextureView(scene);
         sceneWidth = width;
         sceneHeight = height;
      }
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
                  "KOTH cyberspace: {} ms GPU per frame at {}x{}",
                  new Object[]{String.format(Locale.ROOT, "%.3f", timingMillis / timingFrames), sceneWidth, sceneHeight}
               );
            timingMillis = 0.0;
            timingFrames = 0;
         }
      }

      return commandEncoder.timerQueryBegin();
   }
}
