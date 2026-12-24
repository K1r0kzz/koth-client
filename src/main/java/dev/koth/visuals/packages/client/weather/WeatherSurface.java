package dev.koth.visuals.packages.client.weather;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderPipeline.Snippet;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.GpuDevice;
import com.mojang.blaze3d.systems.GpuQuery;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.AddressMode;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.textures.TextureFormat;
import com.mojang.blaze3d.vertex.VertexFormat.DrawMode;
import dev.koth.visuals.KothBase;
import dev.koth.visuals.player.hand.HandMaskRenderer;
import dev.koth.visuals.module.ModuleManager;
import dev.koth.visuals.module.impl.render.Weather;
import dev.koth.visuals.packages.client.resources.IrisCompat;
import java.nio.ByteBuffer;
import java.util.Locale;
import java.util.OptionalInt;
import java.util.OptionalLong;
import net.minecraft.block.enums.CameraSubmersionType;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gl.GpuSampler;
import net.minecraft.client.gl.UniformType;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.DefaultFramebufferSet;
import net.minecraft.client.render.FrameGraphBuilder;
import net.minecraft.client.render.FramePass;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.util.Handle;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.attribute.EnvironmentAttributes;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import dev.koth.visuals.annotations.Nullable;
import org.lwjgl.system.MemoryUtil;

public final class WeatherSurface {
   private static final int UBO_SIZE = 288;
   private static final int DOME_W = 32;
   private static final int DOME_H = 8;
   private static final RenderPipeline PIPELINE = RenderPipeline.builder(new Snippet[0])
      .withLocation(
         KothBase.id("pipeline/weather_surface")
      )
      .withVertexShader(KothBase.id("core/weather_surface"))
      .withFragmentShader(KothBase.id("core/weather_surface"))
      .withUniform("Fog", UniformType.UNIFORM_BUFFER)
      .withUniform("WeatherSurface", UniformType.UNIFORM_BUFFER)
      .withSampler("SceneSampler")
      .withSampler("DepthSampler")
      .withSampler("RainSampler")
      .withSampler("SkySampler")
      .withoutBlend()
      .withDepthWrite(false)
      .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
      .withCull(false)
      .withVertexFormat(VertexFormats.EMPTY, DrawMode.TRIANGLES)
      .build();
   private static final RenderPipeline SKY = RenderPipeline.builder(new Snippet[0])
      .withLocation(KothBase.id("pipeline/weather_sky"))
      .withVertexShader(KothBase.id("core/weather_surface"))
      .withFragmentShader(KothBase.id("core/weather_sky"))
      .withUniform("WeatherSurface", UniformType.UNIFORM_BUFFER)
      .withSampler("SceneSampler")
      .withSampler("DepthSampler")
      .withSampler("PreviousSampler")
      .withoutBlend()
      .withDepthWrite(false)
      .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
      .withCull(false)
      .withVertexFormat(VertexFormats.EMPTY, DrawMode.TRIANGLES)
      .build();
   private static final RenderPipeline PIPELINE_MASKED = RenderPipeline.builder(new Snippet[0])
      .withLocation(
         KothBase.id("pipeline/weather_surface_masked")
      )
      .withVertexShader(KothBase.id("core/weather_surface"))
      .withFragmentShader(KothBase.id("core/weather_surface"))
      .withShaderDefine("MASKED")
      .withUniform("Fog", UniformType.UNIFORM_BUFFER)
      .withUniform("WeatherSurface", UniformType.UNIFORM_BUFFER)
      .withSampler("SceneSampler")
      .withSampler("DepthSampler")
      .withSampler("RainSampler")
      .withSampler("SkySampler")
      .withSampler("HandMaskSampler")
      .withoutBlend()
      .withDepthWrite(false)
      .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
      .withCull(false)
      .withVertexFormat(VertexFormats.EMPTY, DrawMode.TRIANGLES)
      .build();
   private static final RenderPipeline SKY_MASKED = RenderPipeline.builder(new Snippet[0])
      .withLocation(
         KothBase.id("pipeline/weather_sky_masked")
      )
      .withVertexShader(KothBase.id("core/weather_surface"))
      .withFragmentShader(KothBase.id("core/weather_sky"))
      .withShaderDefine("MASKED")
      .withUniform("WeatherSurface", UniformType.UNIFORM_BUFFER)
      .withSampler("SceneSampler")
      .withSampler("DepthSampler")
      .withSampler("PreviousSampler")
      .withSampler("HandMaskSampler")
      .withoutBlend()
      .withDepthWrite(false)
      .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
      .withCull(false)
      .withVertexFormat(VertexFormats.EMPTY, DrawMode.TRIANGLES)
      .build();
   private static final WeatherTerrain MAP = new WeatherTerrain();
   private static final Matrix4f viewProj = new Matrix4f();
   private static final Matrix4f inverse = new Matrix4f();
   private static float focal = 1.0F;
   private static boolean afterLevel;
   @Nullable
   private static GpuBufferSlice waitingFog;
   @Nullable
   private static Vec3d waitingAt;
   @Nullable
   private static ClientWorld lastLevel;
   private static long lastNanos;
   private static float time;
   private static float frameTime = 0.016666668F;
   private static float rain;
   private static float snow;
   private static float fire;
   private static int drawn;
   private static final float[] zenith = new float[3];
   private static final float[] horizon = new float[3];
   private static final float[] sunColor = new float[3];
   private static float sunX;
   private static float sunY = 1.0F;
   private static float sunZ;
   private static float sunStrength;
   private static float daylight;
   @Nullable
   private static GpuBuffer uniforms;
   @Nullable
   private static ByteBuffer staging;
   @Nullable
   private static GpuTexture scene;
   @Nullable
   private static GpuTextureView sceneView;
   private static final GpuTexture[] domes = new GpuTexture[2];
   private static final GpuTextureView[] domeViews = new GpuTextureView[2];
   private static int dome;
   private static boolean domeFresh = true;
   @Nullable
   private static String error;
   private static boolean frozen;
   private static int debug;
   private static boolean timing;
   @Nullable
   private static GpuQuery pendingQuery;
   private static double timingMillis;
   private static int timingFrames;

   private WeatherSurface() {
   }

   public static void capture(Matrix4fc viewMatrix, Matrix4fc projectionMatrix) {
      if (!false) {
         viewProj.set(projectionMatrix).mul(viewMatrix);
         viewProj.invert(inverse);
         focal = projectionMatrix.m11();
         afterLevel = IrisCompat.inUse();
         waitingAt = null;
         Weather weather = ModuleManager.WEATHER;
         if (afterLevel && weather.enabled() && weather.ground.enabled()) {
            HandMaskRenderer.want();
         }
      }
   }

   public static void renderAfterLevel() {
      Vec3d position = waitingAt;
      GpuBufferSlice slice = waitingFog;
      waitingAt = null;
      if (position != null && slice != null && !false) {
         draw(MinecraftClient.getInstance().getFramebuffer(), slice, position, HandMaskRenderer.draw());
      }
   }

   public static void addPass(FrameGraphBuilder frameGraphBuilder, DefaultFramebufferSet defaultFramebufferSet, GpuBufferSlice slice) {
      if (!false) {
         MinecraftClient client = MinecraftClient.getInstance();
         long now = System.nanoTime();
         float deltaNow = lastNanos != 0L && now - lastNanos <= 500000000L ? Math.min(0.1F, (float)(now - lastNanos) * 1.0E-9F) : 0.0F;
         lastNanos = now;
         if (client.isPaused()) {
            deltaNow = 0.0F;
         }

         if (deltaNow > 0.0F) {
            frameTime = deltaNow;
         }

         ClientWorld world = client.world;
         if (lastLevel != world) {
            MAP.clear();
            fire = 0.0F;
            snow = 0.0F;
            rain = 0.0F;
            domeFresh = true;
            lastLevel = world;
         }

         if (!frozen) {
            time += deltaNow;
         }

         Weather weather = ModuleManager.WEATHER;
         boolean hasWorld = world != null && weather.enabled() && weather.ground.enabled();
         float floatValue = weather.coverage.floatValue();
         float passFloatValue = Math.max(0.15F, weather.intensity.floatValue());
         rain = ease(rain, hasWorld && weather.mode.is("Rain") ? 1.0F : 0.0F, deltaNow, hasWorld ? 0.45F * passFloatValue : 1.6F);
         snow = ease(snow, hasWorld && weather.mode.is("Snow") ? floatValue : 0.0F, deltaNow, hasWorld && weather.mode.is("Snow") ? 0.15F * passFloatValue : 1.8F);
         fire = ease(fire, hasWorld && weather.mode.is("Fire") ? floatValue : 0.0F, deltaNow, hasWorld ? 0.6F * passFloatValue : 3.0F);
         drawn = 0;
         if (world != null && !(rain + snow + fire < 0.002F)) {
            Camera camera = client.gameRenderer.getCamera();
            Vec3d cameraPos = camera.getCameraPos();
            MAP.scan(world, MathHelper.floor(cameraPos.x) >> 4, MathHelper.floor(cameraPos.z) >> 4, client.options.getClampedViewDistance(), deltaNow);
            if (camera.getSubmersionType() == CameraSubmersionType.NONE) {
               light(world, camera);
               if (afterLevel) {
                  waitingAt = cameraPos;
                  waitingFog = slice;
               } else {
                  FramePass pass = frameGraphBuilder.createPass("kothgfx_weather_surfaces");
                  defaultFramebufferSet.mainFramebuffer = pass.transfer(defaultFramebufferSet.mainFramebuffer);
                  Handle mainFramebuffer = defaultFramebufferSet.mainFramebuffer;
                  pass.setRenderer(() -> draw((Framebuffer)mainFramebuffer.get(), slice, cameraPos, null));
               }
            }
         } else {
            if (MAP.knownColumns() > 0) {
               MAP.clear();
            }
         }
      }
   }

   private static void light(ClientWorld world, Camera camera) {
      float lastTickProgress = camera.getLastTickProgress();
      float storminess = WeatherAtmosphere.storminess();
      float zenithLuma = zenith[0] * 0.2126F + zenith[1] * 0.7152F + zenith[2] * 0.0722F;
      rgb(camera.getEnvironmentAttributeInterpolator().get(EnvironmentAttributes.FOG_COLOR_VISUAL, lastTickProgress), horizon);
      if (!world.getDimension().hasSkyLight()) {
         System.arraycopy(horizon, 0, zenith, 0, 3);
         daylight = 0.0F;
         sunStrength = 0.0F;
      } else {
         rgb(camera.getEnvironmentAttributeInterpolator().get(EnvironmentAttributes.SKY_COLOR_VISUAL, lastTickProgress), zenith);
         float end = 0.3F * (zenith[0] + zenith[1] + zenith[2]) / 3.0F + 0.04F;
         float lightEnd = 0.45F * (horizon[0] + horizon[1] + horizon[2]) / 3.0F + 0.04F;

         for (int i = 0; i < 3; i++) {
            zenith[i] = MathHelper.lerp(storminess, zenith[i], end);
            horizon[i] = MathHelper.lerp(storminess, horizon[i], lightEnd);
         }

         float lastLuma = zenith[0] * 0.2126F + zenith[1] * 0.7152F + zenith[2] * 0.0722F;
         if (Math.abs(lastLuma - zenithLuma) > 0.3F * Math.max(lastLuma, zenithLuma) + 0.01F) {
            domeFresh = true;
         }

         float sunAngle = camera.getEnvironmentAttributeInterpolator().get(EnvironmentAttributes.SUN_ANGLE_VISUAL, lastTickProgress) * (float) (Math.PI / 180.0);
         daylight = MathHelper.clamp(camera.getEnvironmentAttributeInterpolator().get(EnvironmentAttributes.SKY_LIGHT_FACTOR_VISUAL, lastTickProgress), 0.0F, 1.0F);
         float cos = MathHelper.cos(sunAngle);
         float lightStorminess = (1.0F - storminess * 0.9F) * (1.0F - world.getRainGradient(lastTickProgress) * 0.85F);
         sunX = -MathHelper.sin(sunAngle);
         sunY = cos;
         sunZ = 0.0F;
         if (cos > -0.08F) {
            float lightCos = 1.0F - MathHelper.clamp(cos / 0.35F, 0.0F, 1.0F);
            sunStrength = MathHelper.clamp((cos + 0.08F) / 0.2F, 0.0F, 1.0F) * lightStorminess;
            sunColor[0] = 1.0F;
            sunColor[1] = 0.94F - 0.22F * lightCos;
            sunColor[2] = 0.86F - 0.4F * lightCos;
         } else {
            sunX = -sunX;
            sunY = -sunY;
            sunStrength = 0.35F * MathHelper.clamp((-cos - 0.08F) / 0.2F, 0.0F, 1.0F) * lightStorminess;
            sunColor[0] = 0.72F;
            sunColor[1] = 0.8F;
            sunColor[2] = 1.0F;
         }
      }
   }

   private static void draw(Framebuffer framebuffer, GpuBufferSlice slice, Vec3d position, @Nullable GpuTextureView draw) {
      try {
         GpuTextureView colorAttachmentView = framebuffer.getColorAttachmentView();
         GpuTextureView depthAttachmentView = framebuffer.getDepthAttachmentView();
         if (colorAttachmentView == null || depthAttachmentView == null) {
            return;
         }

         GpuDevice device = RenderSystem.getDevice();
         RenderPipeline pipeline = draw != null ? PIPELINE_MASKED : PIPELINE;
         RenderPipeline renderPipeline = draw != null ? SKY_MASKED : SKY;
         if (!device.precompilePipeline(pipeline).isValid() || !device.precompilePipeline(renderPipeline).isValid()) {
            error = "Surface shader compilation failed";
            return;
         }

         int width = colorAttachmentView.getWidth(0);
         int height = colorAttachmentView.getHeight(0);
         ensure(device, width, height, colorAttachmentView.texture().getFormat());
         CommandEncoder commandEncoder = device.createCommandEncoder();
         MAP.upload(device, commandEncoder);
         GpuTextureView view = MAP.view();
         if (view == null) {
            return;
         }

         commandEncoder.copyTextureToTexture(colorAttachmentView.texture(), scene, 0, 0, 0, 0, 0, width, height);
         commandEncoder.writeToBuffer(uniforms.slice(), uniforms(width, height, position));
         GpuSampler sampler = RenderSystem.getSamplerCache().get(FilterMode.NEAREST);
         GpuSampler gpuSampler = RenderSystem.getSamplerCache().get(FilterMode.LINEAR);
         GpuQuery gpuQuery = timing ? beginTiming(commandEncoder) : null;

         try {
            RenderPass renderPass = commandEncoder.createRenderPass(() -> "KOTH weather sky", domeViews[dome ^ 1], OptionalInt.empty());

            try {
               renderPass.setPipeline(renderPipeline);
               renderPass.setUniform("WeatherSurface", uniforms);
               renderPass.bindTexture("SceneSampler", sceneView, gpuSampler);
               renderPass.bindTexture("DepthSampler", depthAttachmentView, sampler);
               renderPass.bindTexture("PreviousSampler", domeViews[dome], sampler);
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

            dome ^= 1;
            domeFresh = false;
            renderPass = commandEncoder.createRenderPass(() -> "KOTH weather surfaces", colorAttachmentView, OptionalInt.empty());

            try {
               renderPass.setPipeline(pipeline);
               renderPass.setUniform("Fog", slice);
               renderPass.setUniform("WeatherSurface", uniforms);
               renderPass.bindTexture("SceneSampler", sceneView, gpuSampler);
               renderPass.bindTexture("DepthSampler", depthAttachmentView, sampler);
               renderPass.bindTexture("RainSampler", view, sampler);
               renderPass.bindTexture(
                  "SkySampler",
                  domeViews[dome],
                  RenderSystem.getSamplerCache().get(AddressMode.REPEAT, AddressMode.CLAMP_TO_EDGE, FilterMode.LINEAR, FilterMode.LINEAR, false)
               );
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

         drawn = Math.max(1, MAP.knownColumns());
      } catch (Exception exception) {
         if (!exception.toString().equals(error)) {
            KothBase.LOGGER.error("Weather surface rendering failed", exception);
         }

         error = exception.toString();
      }
   }

   private static ByteBuffer uniforms(int width, int height, Vec3d position) {
      Weather weather = ModuleManager.WEATHER;
      int positionX = MathHelper.floor(position.x);
      int positionY = MathHelper.floor(position.y);
      int positionZ = MathHelper.floor(position.z);
      float uniformsFrameTime = frameTime;
      return Std140Builder.intoBuffer(staging.clear())
         .putMat4f(inverse)
         .putMat4f(viewProj)
         .putVec4(width, height, 2.0F / (focal * height), time % 3600.0F)
         .putVec4((float)(position.x - positionX), (float)(position.y - positionY), (float)(position.z - positionZ), (float)position.y)
         .putIVec4(positionX, positionY, positionZ, debug)
         .putVec4(rain, snow, fire, weather.coverage.floatValue())
         .putVec4(weather.reflections.enabled() ? 1.0F : 0.0F, WeatherParticles.flash(), weather.wind.floatValue(), weather.intensity.floatValue())
         .putVec4(sunX, sunY, sunZ, sunStrength)
         .putVec4(sunColor[0], sunColor[1], sunColor[2], daylight)
         .putVec4(zenith[0], zenith[1], zenith[2], 0.05F)
         .putVec4(horizon[0], horizon[1], horizon[2], MinecraftClient.getInstance().gameRenderer.getFarPlaneDistance())
         .putVec4(1.0F - (float)Math.exp(-uniformsFrameTime * 6.0F), 1.0F - (float)Math.exp(-uniformsFrameTime * 0.8), domeFresh ? 1.0F : 0.0F, 0.0F)
         .get();
   }

   private static void ensure(GpuDevice device, int width, int height, TextureFormat format) {
      if (uniforms == null) {
         uniforms = device.createBuffer(() -> "KOTH weather ground", 136, 288L);
         staging = MemoryUtil.memAlloc(288);
      }

      if (domes[0] == null) {
         for (int i = 0; i < 2; i++) {
            domes[i] = device.createTexture(() -> "KOTH weather sky dome", 12, TextureFormat.RGBA8, 32, 8, 1, 1);
            domeViews[i] = device.createTextureView(domes[i]);
         }

         domeFresh = true;
      }

      if (scene == null || scene.getWidth(0) != width || scene.getHeight(0) != height || scene.getFormat() != format) {
         closeScene();
         scene = device.createTexture(() -> "KOTH weather ground scene", 5, format, width, height, 1, 1);
         sceneView = device.createTextureView(scene);
      }
   }

   private static float ease(float from, float to, float deltaNow, float rate) {
      return from + (to - from) * (1.0F - (float)Math.exp(-deltaNow * rate));
   }

   private static void rgb(int color, float[] horizon) {
      horizon[0] = (color >> 16 & 0xFF) / 255.0F;
      horizon[1] = (color >> 8 & 0xFF) / 255.0F;
      horizon[2] = (color & 0xFF) / 255.0F;
   }

   public static int surfaceCount() {
      return drawn;
   }

   public static float wetness() {
      return rain;
   }

   public static float snowCover() {
      return snow;
   }

   public static String lastError() {
      return error;
   }

   public static void dev(String command) {
      String[] split = command.split(";");
      String verb = split[0];
      switch (verb) {
         case "freeze":
            frozen = true;
            if (split.length > 1) {
               time = Float.parseFloat(split[1]);
            }
            break;
         case "unfreeze":
            frozen = false;
            break;
         case "debug":
            debug = split.length > 1 ? Integer.parseInt(split[1]) : 0;
            break;
         case "timing":
            timing = split.length < 2 || Boolean.parseBoolean(split[1]);
            timingMillis = 0.0;
            timingFrames = 0;
            break;
         default:
            KothBase.LOGGER
               .info("Weather ground: rain={} snow={} fire={} columns={} drawn={} error={}", new Object[]{rain, snow, fire, MAP.knownColumns(), drawn, error});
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
                  "KOTH weather ground: {} ms GPU per frame ({} columns)",
                  String.format(Locale.ROOT, "%.3f", timingMillis / timingFrames),
                  MAP.knownColumns()
               );
            timingMillis = 0.0;
            timingFrames = 0;
         }
      }

      return commandEncoder.timerQueryBegin();
   }

   private static void closeScene() {
      if (sceneView != null) {
         sceneView.close();
         sceneView = null;
      }

      if (scene != null) {
         scene.close();
         scene = null;
      }
   }

   public static void close() {
      closeScene();

      for (int i = 0; i < 2; i++) {
         if (domeViews[i] != null) {
            domeViews[i].close();
            domeViews[i] = null;
         }

         if (domes[i] != null) {
            domes[i].close();
            domes[i] = null;
         }
      }

      if (uniforms != null) {
         uniforms.close();
         uniforms = null;
      }

      if (staging != null) {
         MemoryUtil.memFree(staging);
         staging = null;
      }

      if (pendingQuery != null) {
         pendingQuery.close();
         pendingQuery = null;
      }

      MAP.close();
      lastLevel = null;
      drawn = 0;
      fire = 0.0F;
      snow = 0.0F;
      rain = 0.0F;
      lastNanos = 0L;
   }
}
