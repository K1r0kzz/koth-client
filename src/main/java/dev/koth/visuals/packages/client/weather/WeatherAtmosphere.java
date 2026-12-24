package dev.koth.visuals.packages.client.weather;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderPipeline.Snippet;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.GpuDevice;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.vertex.VertexFormat.DrawMode;
import dev.koth.visuals.KothBase;
import dev.koth.visuals.module.ModuleManager;
import dev.koth.visuals.module.impl.render.Weather;
import dev.koth.visuals.packages.client.resources.IrisCompat;
import dev.koth.visuals.render.sky.SkyRenderer;
import java.nio.ByteBuffer;
import java.util.OptionalInt;
import net.minecraft.block.enums.CameraSubmersionType;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gl.UniformType;
import net.minecraft.client.render.DefaultFramebufferSet;
import net.minecraft.client.render.FrameGraphBuilder;
import net.minecraft.client.render.FramePass;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.util.Handle;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.lwjgl.system.MemoryUtil;

public final class WeatherAtmosphere {
   private static final RenderPipeline PIPELINE = RenderPipeline.builder(new Snippet[0])
      .withLocation(
         KothBase.id("pipeline/weather_atmosphere")
      )
      .withVertexShader(
         KothBase.id("core/weather_atmosphere")
      )
      .withFragmentShader(
         KothBase.id("core/weather_atmosphere")
      )
      .withUniform("Fog", UniformType.UNIFORM_BUFFER)
      .withUniform(
         "WeatherAtmosphere", UniformType.UNIFORM_BUFFER
      )
      .withSampler("DepthSampler")
      .withBlend(BlendFunction.TRANSLUCENT_PREMULTIPLIED_ALPHA)
      .withDepthWrite(false)
      .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
      .withCull(false)
      .withVertexFormat(VertexFormats.EMPTY, DrawMode.TRIANGLES)
      .build();
   private static final Matrix4f inverse = new Matrix4f();
   private static GpuBuffer uniforms;
   private static ByteBuffer staging;
   private static long lastNanos;
   private static float time;
   private static float rain;
   private static float snow;
   private static float fire;
   private static float storm;
   private static ClientWorld level;
   private static String error;

   private WeatherAtmosphere() {
   }

   public static void capture(Matrix4f viewMatrix, Matrix4f projectionMatrix) {
      inverse.set(projectionMatrix).mul(viewMatrix).invert();
   }

   public static void addPass(FrameGraphBuilder frameGraphBuilder, DefaultFramebufferSet defaultFramebufferSet, GpuBufferSlice slice) {
      if (!false && !IrisCompat.inUse()) {
         MinecraftClient client = MinecraftClient.getInstance();
         long now = System.nanoTime();
         float deltaNow = lastNanos == 0L ? 0.0F : Math.min(0.1F, (float)(now - lastNanos) * 1.0E-9F);
         lastNanos = now;
         if (level != client.world) {
            storm = 0.0F;
            fire = 0.0F;
            snow = 0.0F;
            rain = 0.0F;
            level = client.world;
         }

         if (level != null) {
            if (client.isPaused()) {
               deltaNow = 0.0F;
            }

            time += deltaNow;
            Weather weather = ModuleManager.WEATHER;
            boolean enabled = weather.enabled() && client.gameRenderer.getCamera().getSubmersionType() == CameraSubmersionType.NONE;
            float blend = 1.0F - (float)Math.exp(-deltaNow * 1.6);
            rain = rain + ((enabled && weather.mode.is("Rain") ? 1 : 0) - rain) * blend;
            snow = snow + ((enabled && weather.mode.is("Snow") ? 1 : 0) - snow) * blend;
            fire = fire + ((enabled && weather.mode.is("Fire") ? 1 : 0) - fire) * blend;
            storm = storm + ((enabled && weather.mode.is("Rain") && weather.storm.enabled() ? 1 : 0) - storm) * blend;
            if (!(rain + snow + fire < 0.001)) {
               FramePass pass = frameGraphBuilder.createPass("kothgfx_weather_atmosphere");
               defaultFramebufferSet.mainFramebuffer = pass.transfer(defaultFramebufferSet.mainFramebuffer);
               Handle mainFramebuffer = defaultFramebufferSet.mainFramebuffer;
               pass.setRenderer(
                  () -> {
                     try {
                        Framebuffer framebuffer = (Framebuffer)mainFramebuffer.get();
                        GpuTextureView colorAttachmentView = framebuffer.getColorAttachmentView();
                        GpuTextureView depthAttachmentView = framebuffer.getDepthAttachmentView();
                        if (colorAttachmentView == null || depthAttachmentView == null) {
                           return;
                        }

                        GpuDevice device = RenderSystem.getDevice();
                        if (!device.precompilePipeline(PIPELINE).isValid()) {
                           error = "Atmosphere shader compilation failed";
                           return;
                        }

                        if (uniforms == null) {
                           uniforms = device.createBuffer(() -> "KOTH weather sky", 136, 128L);
                           staging = MemoryUtil.memAlloc(128);
                        }

                        Vec3d cameraPos = client.gameRenderer.getCamera().getCameraPos();
                        ByteBuffer byteBuffer = Std140Builder.intoBuffer(staging.clear())
                           .putMat4f(inverse)
                           .putVec4(colorAttachmentView.getWidth(0), colorAttachmentView.getHeight(0), time, WeatherParticles.flash())
                           .putVec4(rain, snow, fire, storm)
                           .putVec4((float)(cameraPos.x % 4096.0), (float)cameraPos.y, (float)(cameraPos.z % 4096.0), Math.max(196.0F, (float)cameraPos.y + 45.0F))
                           .putVec4(Math.max(0.18F, 1.0F - level.getAmbientDarkness() / 15.0F), weather.intensity.floatValue(), SkyRenderer.shown(), 0.0F)
                           .get();
                        CommandEncoder commandEncoder = device.createCommandEncoder();
                        commandEncoder.writeToBuffer(uniforms.slice(), byteBuffer);
                        RenderPass renderPass = commandEncoder.createRenderPass(() -> "KOTH weather atmosphere", colorAttachmentView, OptionalInt.empty());

                        try {
                           renderPass.setPipeline(PIPELINE);
                           renderPass.setUniform("Fog", slice);
                           renderPass.setUniform("WeatherAtmosphere", uniforms);
                           renderPass.bindTexture("DepthSampler", depthAttachmentView, RenderSystem.getSamplerCache().get(FilterMode.NEAREST));
                           renderPass.draw(0, 3);
                        } catch (Throwable error) {
                           if (renderPass != null) {
                              try {
                                 renderPass.close();
                              } catch (Throwable rendererError) {
                                 error.addSuppressed(rendererError);
                              }
                           }

                           throw error;
                        }

                        if (renderPass != null) {
                           renderPass.close();
                        }
                     } catch (Exception exception) {
                        if (!exception.toString().equals(error)) {
                           KothBase.LOGGER.error("Weather atmosphere rendering failed", exception);
                        }

                        error = exception.toString();
                     }
                  }
               );
            }
         }
      }
   }

   public static String lastError() {
      return error;
   }

   public static float storminess() {
      return storm * (1.0F - SkyRenderer.shown());
   }

   public static boolean hideVanillaClouds() {
      return storminess() > 0.02F && error == null;
   }

   public static void close() {
      if (uniforms != null) {
         uniforms.close();
         uniforms = null;
      }

      if (staging != null) {
         MemoryUtil.memFree(staging);
         staging = null;
      }

      level = null;
      storm = 0.0F;
      fire = 0.0F;
      snow = 0.0F;
      rain = 0.0F;
      lastNanos = 0L;
   }
}
