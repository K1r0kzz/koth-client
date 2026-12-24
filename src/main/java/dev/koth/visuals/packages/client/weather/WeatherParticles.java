package dev.koth.visuals.packages.client.weather;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.GpuDevice;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.systems.RenderSystem.ShapeIndexBuffer;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.vertex.VertexFormat.DrawMode;
import dev.koth.visuals.KothBase;
import dev.koth.visuals.player.hand.HandMaskRenderer;
import dev.koth.visuals.module.ModuleManager;
import dev.koth.visuals.module.impl.render.Weather;
import dev.koth.visuals.packages.client.resources.IrisCompat;
import dev.koth.visuals.render.VertexFormats;
import java.nio.ByteBuffer;
import java.util.Arrays;
import java.util.OptionalInt;
import java.util.Random;
import net.minecraft.block.BlockState;
import net.minecraft.block.enums.CameraSubmersionType;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.DefaultFramebufferSet;
import net.minecraft.client.render.FrameGraphBuilder;
import net.minecraft.client.render.FramePass;
import net.minecraft.client.util.Handle;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.fluid.FluidState;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.BlockPos.Mutable;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.Heightmap.Type;
import net.minecraft.world.attribute.EnvironmentAttributes;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.joml.Vector4f;
import org.lwjgl.system.MemoryUtil;

public final class WeatherParticles {
   private static final int CAPACITY = 2600;
   private static final int IMPACTS = 400;
   private static final int MAX_QUADS = 6200;
   private static final int RAIN = 0;
   private static final int SNOW = 1;
   private static final int FIRE = 2;
   private static final int RING = 3;
   private static final int SNOW_REST = 4;
   private static final int SPARK = 5;
   private static final int BOLT = 6;
   private static final int VERTEX = VertexFormats.AMBIENCE_VERTEX_SIZE;
   private static final int QUAD = VERTEX * 4;
   private static final float TAU = (float) (Math.PI * 2);
   private static final Random RANDOM = new Random(1985171525L);
   private static final WeatherParticles.Droplet[] PARTICLES = new WeatherParticles.Droplet[2600];
   private static final WeatherParticles.Flake[] IMPACT_POOL = new WeatherParticles.Flake[400];
   private static final WeatherParticles.GroundCache TERRAIN = new WeatherParticles.GroundCache();
   private static final float[] WEIGHTS = new float[3];
   private static final float[] GEOMETRY = new float[74400];
   private static final int[] COLORS = new int[12400];
   private static final long[] ORDER = new long[6200];
   private static final long[] SORTED = new long[6200];
   private static final int[] BUCKETS = new int[256];
   private static final float[] LIGHTNING = new float[1120];
   private static ClientWorld lastLevel;
   private static long lastNanos;
   private static float time;
   private static float fade;
   private static float air = 1.0F;
   private static float size = 1.0F;
   private static float range = 24.0F;
   private static float wind = 0.5F;
   private static float intensity = 1.0F;
   private static float lit = 1.0F;
   private static float boltAge = 10.0F;
   private static float strikeAfter = 3.5F;
   private static float flash;
   private static double camX;
   private static double camY;
   private static double camZ;
   private static double boltX;
   private static double boltY;
   private static double boltZ;
   private static float forwardX;
   private static float forwardY;
   private static float forwardZ;
   private static int count;
   private static int impactCursor;
   private static int quads;
   private static int boltSegments;
   private static int flashCount;
   private static boolean initialized;
   private static boolean devStrike;
   private static ByteBuffer vertices;
   private static ByteBuffer staging;
   private static GpuBuffer vertexBuffer;
   private static GpuBuffer uniforms;
   private static String lastError;
   private static final Matrix4f levelView = new Matrix4f();
   private static boolean afterLevel;
   private static int waiting;
   private static GpuBufferSlice waitingFog;
   private static GpuBuffer projection;
   private static ByteBuffer projectionStaging;
   private static final Matrix4f levelProjection = new Matrix4f();

   private WeatherParticles() {
   }

   public static void capture(Matrix4fc viewMatrix, Matrix4fc projectionMatrix) {
      if (!false) {
         levelView.set(viewMatrix);
         levelProjection.set(projectionMatrix);
         afterLevel = IrisCompat.inUse();
         waiting = 0;
         if (afterLevel && ModuleManager.WEATHER.enabled()) {
            HandMaskRenderer.want();
         }
      }
   }

   public static void renderAfterLevel() {
      int pendingQuads = waiting;
      waiting = 0;
      if (pendingQuads != 0 && waitingFog != null && !false) {
         Framebuffer framebuffer = MinecraftClient.getInstance().getFramebuffer();
         RenderSystem.setShaderFog(waitingFog);
         draw(framebuffer, framebuffer, pendingQuads, HandMaskRenderer.draw());
      }
   }

   public static float flash() {
      return flash;
   }

   public static int precipitationCount() {
      int aliveCount = 0;

      for (int i = 0; i < count; i++) {
         if (PARTICLES[i].alive) {
            aliveCount++;
         }
      }

      return aliveCount;
   }

   public static int impactCount() {
      int activeCount = 0;

      for (WeatherParticles.Flake impact : IMPACT_POOL) {
         if (impact.life > 0.0F) {
            activeCount++;
         }
      }

      return activeCount;
   }

   public static int flashCount() {
      return flashCount;
   }

   public static String lastError() {
      return lastError;
   }

   public static void devFlash() {
      if (Boolean.getBoolean("kothgfx.dev")) {
         strikeAfter = 0.0F;
         devStrike = true;
      }
   }

   public static void addPass(FrameGraphBuilder frameGraphBuilder, DefaultFramebufferSet defaultFramebufferSet, GpuBufferSlice shaderFog) {
      if (!false) {
         MinecraftClient client = MinecraftClient.getInstance();
         ClientWorld world = client.world;
         long now = System.nanoTime();
         float deltaNow = lastNanos == 0L ? 0.0F : Math.min(0.075F, (float)(now - lastNanos) / 1.0E9F);
         lastNanos = now;
         if (world != lastLevel) {
            reset();
            lastLevel = world;
         }

         if (world != null) {
            if (client.isPaused()) {
               deltaNow = 0.0F;
            }

            Weather weather = ModuleManager.WEATHER;
            Camera camera = client.gameRenderer.getCamera();
            Vec3d cameraPos = camera.getCameraPos();
            if (initialized && cameraPos.squaredDistanceTo(new Vec3d(camX, camY, camZ)) > range * range) {
               reset();
            }

            camX = cameraPos.x;
            camY = cameraPos.y;
            camZ = cameraPos.z;
            Vector3fc horizontalPlane = camera.getHorizontalPlane();
            forwardX = horizontalPlane.x();
            forwardY = horizontalPlane.y();
            forwardZ = horizontalPlane.z();
            time += deltaNow;
            fade = approach(fade, weather.enabled() ? 1.0F : 0.0F, deltaNow / 1.2F);
            if (fade == 0.0F && !weather.enabled()) {
               clearField();
            } else {
               float blend = initialized ? 1.0F - (float)Math.exp(-deltaNow * 3.0F) : 1.0F;
               size = size + (weather.size.floatValue() - size) * blend;
               range = range + (weather.range.floatValue() - range) * blend;
               wind = wind + (weather.wind.floatValue() - wind) * blend;
               intensity = intensity + (weather.intensity.floatValue() - intensity) * blend;
               air = approach(air, camera.getSubmersionType() == CameraSubmersionType.NONE ? 1.0F : 0.0F, deltaNow * 3.0F);
               lit = world.getDimension().hasSkyLight()
                  ? 0.3F
                     + 0.7F
                        * MathHelper.clamp(
                           camera.getEnvironmentAttributeInterpolator().get(EnvironmentAttributes.SKY_LIGHT_FACTOR_VISUAL, camera.getLastTickProgress()),
                           0.0F,
                           1.0F
                        )
                  : 0.55F;
               int mode = weather.mode.is("Snow") ? 1 : (weather.mode.is("Fire") ? 2 : 0);

               for (int i = 0; i < 3; i++) {
                  WEIGHTS[i] = WEIGHTS[i] + ((i == mode ? 1 : 0) - WEIGHTS[i]) * blend;
               }

               int targetCount = Math.clamp((long)Math.round(range * intensity * (mode == 0 ? 34 : (mode == 1 ? 29 : 17))), 40, 2600);

               for (int index = count; index < targetCount; index++) {
                  spawn(PARTICLES[index], world, mode, true);
               }

               count = targetCount;
               update(world, mode, deltaNow);
               lightning(world, weather, mode, deltaNow);
               initialized = true;
               quads = 0;
               if (air > 0.001F) {
                  build();
               }

               if (quads != 0) {
                  try {
                     if (!RenderSystem.getDevice().precompilePipeline(WeatherPipelines.PARTICLES).isValid()) {
                        report(new IllegalStateException("Weather particle shader compilation failed"));
                        return;
                     }

                     pack();
                     if (afterLevel) {
                        waiting = quads;
                        waitingFog = shaderFog;
                        return;
                     }

                     FramePass pass = frameGraphBuilder.createPass("kothgfx_weather_particles");
                     Handle colorTarget;
                     if (defaultFramebufferSet.particlesFramebuffer != null) {
                        defaultFramebufferSet.particlesFramebuffer = pass.transfer(defaultFramebufferSet.particlesFramebuffer);
                        pass.dependsOn(defaultFramebufferSet.mainFramebuffer);
                        colorTarget = defaultFramebufferSet.particlesFramebuffer;
                     } else {
                        defaultFramebufferSet.mainFramebuffer = pass.transfer(defaultFramebufferSet.mainFramebuffer);
                        colorTarget = defaultFramebufferSet.mainFramebuffer;
                     }

                     Handle depthTarget = defaultFramebufferSet.mainFramebuffer;
                     int quadCount = quads;
                     pass.setRenderer(() -> {
                        RenderSystem.setShaderFog(shaderFog);
                        draw((Framebuffer)colorTarget.get(), (Framebuffer)depthTarget.get(), quadCount, null);
                     });
                  } catch (Throwable illegalStateException) {
                     report(illegalStateException);
                  }
               }
            }
         }
      }
   }

   private static void update(ClientWorld world, int mode, float deltaNow) {
      float windX = MathHelper.cos(time * 0.045F + 0.4F) * wind;
      float windZ = MathHelper.sin(time * 0.036F + 1.3F) * wind;

      for (int i = 0; i < count; i++) {
         WeatherParticles.Droplet droplet = PARTICLES[i];
         if (!droplet.alive) {
            droplet.age -= deltaNow;
            if (droplet.age <= 0.0F && deltaNow > 0.0F) {
               spawn(droplet, world, mode, true);
            }
         } else if (droplet.kind != mode && WEIGHTS[droplet.kind] < 0.06F) {
            spawn(droplet, world, mode, true);
         } else {
            droplet.age += deltaNow;
            double previousY = droplet.y;
            if (droplet.kind == 1) {
               droplet.vx = windX * 1.2F + MathHelper.sin(time * 1.6F + droplet.seed * 24.0F) * 0.38F;
               droplet.vz = windZ * 1.2F + MathHelper.cos(time * 1.2F + droplet.seed * 32.0F) * 0.32F;
               droplet.vy = -(0.8F + droplet.seed * 0.85F);
            } else {
               droplet.vx = windX * (droplet.kind == 0 ? 2.1F : 1.3F);
               droplet.vz = windZ * (droplet.kind == 0 ? 2.1F : 1.3F);
               droplet.vy = droplet.kind == 0 ? -(12.0F + droplet.seed * 7.0F) : -(6.0F + droplet.seed * 6.0F);
            }

            droplet.x = droplet.x + droplet.vx * deltaNow;
            droplet.y = droplet.y + droplet.vy * deltaNow;
            droplet.z = droplet.z + droplet.vz * deltaNow;
            double dx = droplet.x - camX;
            double dz = droplet.z - camZ;
            if (!(dx * dx + dz * dz > range * range) && !(droplet.y < camY - 11.0) && !(droplet.y > camY + 17.0)) {
               float groundY = top(droplet, world);
               if (!Float.isFinite(groundY)) {
                  droplet.alive = false;
                  droplet.age = 0.4F;
               } else if (droplet.y <= groundY) {
                  if (previousY >= groundY - 2.0F && groundY >= camY - 11.0 && groundY <= camY + 16.0) {
                     float exactY = TERRAIN.exact(world, droplet.x, groundY, droplet.z);
                     if (droplet.y > exactY) {
                        continue;
                     }

                     if (previousY >= exactY) {
                        land(droplet, exactY);
                     }
                  }

                  spawn(droplet, world, mode, false);
               }
            } else {
               spawn(droplet, world, mode, false);
            }
         }
      }

      for (WeatherParticles.Flake impact : IMPACT_POOL) {
         if (impact.life > 0.0F) {
            impact.age += deltaNow;
            if (impact.age >= impact.life) {
               impact.life = 0.0F;
            }
         }
      }
   }

   private static void spawn(WeatherParticles.Droplet droplet, ClientWorld world, int mode, boolean spread) {
      droplet.kind = mode;
      droplet.seed = RANDOM.nextFloat();
      float angle = RANDOM.nextFloat() * (float) (Math.PI * 2);
      float distance = 1.3F + RANDOM.nextFloat() * Math.max(1.0F, range - 1.3F);
      droplet.x = camX + MathHelper.cos(angle) * distance;
      droplet.z = camZ + MathHelper.sin(angle) * distance;
      droplet.y = camY + (spread ? -10.0F + RANDOM.nextFloat() * 25.0F : 12.0F + RANDOM.nextFloat() * 3.0F);
      float groundY = top(droplet, world);
      droplet.alive = Float.isFinite(groundY) && droplet.y > groundY + 0.04;
      droplet.age = droplet.alive ? (spread && !initialized ? 0.5F : 0.0F) : 0.18F + RANDOM.nextFloat() * 0.4F;
      droplet.vx = 0.0F;
      droplet.vz = 0.0F;
      droplet.vy = mode == 1 ? -1.2F : -14.0F;
      droplet.radius = mode == 0 ? 0.008F + droplet.seed * 0.008F : (mode == 1 ? 0.035F + droplet.seed * 0.05F : 0.018F + droplet.seed * 0.024F);
   }

   private static void land(WeatherParticles.Droplet droplet, float surfaceY) {
      double dx = droplet.x - camX;
      double dz = droplet.z - camZ;
      if (!(dx * dx + dz * dz > Math.min(range * range, 529.0F))) {
         WeatherParticles.Flake impact = IMPACT_POOL[impactCursor++ % 400];
         impact.x = droplet.x;
         impact.y = surfaceY + 0.018;
         impact.z = droplet.z;
         impact.kind = droplet.kind;
         impact.seed = droplet.seed;
         impact.age = 0.0F;
         impact.life = impact.kind == 1 ? 1.8F : (impact.kind == 2 ? 0.95F : 0.65F);
      }
   }

   private static void build() {
      float strength = smooth(fade) * air;

      for (int i = 0; i < count; i++) {
         WeatherParticles.Droplet droplet = PARTICLES[i];
         if (droplet.alive) {
            float dx = (float)(droplet.x - camX);
            float dy = (float)(droplet.y - camY);
            float dz = (float)(droplet.z - camZ);
            float distance = (float)Math.sqrt(dx * dx + dy * dy + dz * dz);
            float rangeFade = 1.0F - smoothstep(range * 0.76F, range, (float)Math.sqrt(dx * dx + dz * dz));
            float alpha = strength * WEIGHTS[droplet.kind] * rangeFade * smoothstep(0.65F, 1.6F, distance) * smoothstep(0.0F, droplet.kind == 0 ? 0.12F : 0.35F, droplet.age);
            if (!(alpha < 0.002F)) {
               if (droplet.kind == 0) {
                  emit(
                     dx,
                     dy,
                     dz,
                     droplet.radius * size,
                     0,
                     (0.12F + droplet.seed * 0.17F) * size,
                     droplet.seed,
                     0.0F,
                     -droplet.vx,
                     -droplet.vy,
                     -droplet.vz,
                     0.0F,
                     0.64F,
                     0.79F,
                     0.91F,
                     alpha * 0.52F,
                     0.36F,
                     0.62F,
                     0.91F,
                     alpha * 0.07F
                  );
               } else if (droplet.kind == 1) {
                  emit(
                     dx,
                     dy,
                     dz,
                     droplet.radius * size,
                     1,
                     time * (0.35F + droplet.seed * 0.6F) + droplet.seed * (float) (Math.PI * 2),
                     droplet.seed,
                     0.0F,
                     0.0F,
                     1.0F,
                     0.0F,
                     0.0F,
                     0.9F,
                     0.95F,
                     1.0F,
                     alpha * 0.87F,
                     0.5F,
                     0.69F,
                     1.0F,
                     alpha * 0.055F
                  );
               } else {
                  emit(
                     dx,
                     dy,
                     dz,
                     droplet.radius * size,
                     2,
                     (0.18F + droplet.seed * 0.24F) * size,
                     droplet.seed,
                     0.0F,
                     -droplet.vx,
                     -droplet.vy,
                     -droplet.vz,
                     0.0F,
                     1.0F,
                     0.78F,
                     0.36F,
                     alpha * 0.85F,
                     1.0F,
                     0.22F,
                     0.035F,
                     alpha * 0.7F
                  );
               }
            }
         }
      }

      for (WeatherParticles.Flake impact : IMPACT_POOL) {
         if (!(impact.life <= 0.0F)) {
            float x = (float)(impact.x - camX);
            float y = (float)(impact.y - camY);
            float z = (float)(impact.z - camZ);
            float lifeFraction = impact.age / impact.life;
            float impactAlpha = strength * WEIGHTS[impact.kind] * (1.0F - smoothstep(range * 0.72F, range, (float)Math.sqrt(x * x + z * z)));
            if (impact.kind == 0) {
               emit(
                  x,
                  y,
                  z,
                  (0.04F + lifeFraction * 0.34F) * size,
                  3,
                  lifeFraction,
                  impact.seed,
                  0.0F,
                  0.0F,
                  1.0F,
                  0.0F,
                  0.0F,
                  0.65F,
                  0.83F,
                  0.94F,
                  impactAlpha * (1.0F - lifeFraction) * 0.38F,
                  0.5F,
                  0.74F,
                  1.0F,
                  impactAlpha * (1.0F - lifeFraction) * 0.045F
               );
               if (impact.age < 0.35F) {
                  spray(impact, x, y, z, impactAlpha, false);
               }
            } else if (impact.kind == 1) {
               emit(
                  x,
                  y,
                  z,
                  (0.04F + impact.seed * 0.04F) * size * (1.0F - lifeFraction * 0.55F),
                  4,
                  lifeFraction,
                  impact.seed,
                  0.0F,
                  0.0F,
                  1.0F,
                  0.0F,
                  0.0F,
                  0.93F,
                  0.97F,
                  1.0F,
                  impactAlpha * (1.0F - lifeFraction) * 0.78F,
                  0.6F,
                  0.78F,
                  1.0F,
                  0.0F
               );
            } else {
               emit(
                  x,
                  y,
                  z,
                  (0.1F + lifeFraction * 0.46F) * size,
                  3,
                  lifeFraction,
                  impact.seed,
                  1.0F,
                  0.0F,
                  1.0F,
                  0.0F,
                  0.0F,
                  1.0F,
                  0.63F,
                  0.18F,
                  impactAlpha * (1.0F - lifeFraction) * 0.3F,
                  1.0F,
                  0.19F,
                  0.018F,
                  impactAlpha * (1.0F - lifeFraction) * 0.7F
               );
               spray(impact, x, y, z, impactAlpha, true);
            }
         }
      }

      if (boltAge < 0.6F && flash > 0.001F) {
         for (int j = 0; j < boltSegments; j++) {
            int base = j * 7;
            float startX = LIGHTNING[base];
            float startY = LIGHTNING[base + 1];
            float startZ = LIGHTNING[base + 2];
            float segX = LIGHTNING[base + 3] - startX;
            float segY = LIGHTNING[base + 4] - startY;
            float segZ = LIGHTNING[base + 5] - startZ;
            float length = (float)Math.sqrt(segX * segX + segY * segY + segZ * segZ);
            emit(
               (float)(boltX - camX) + startX + segX * 0.5F,
               (float)(boltY - camY) + startY + segY * 0.5F,
               (float)(boltZ - camZ) + startZ + segZ * 0.5F,
               LIGHTNING[base + 6],
               6,
               length * 0.53F,
               j * 0.03F,
               0.0F,
               segX,
               segY,
               segZ,
               0.0F,
               0.88F,
               0.94F,
               1.0F,
               strength * flash,
               0.37F,
               0.58F,
               1.0F,
               strength * flash * 0.88F
            );
         }
      }
   }

   private static void spray(WeatherParticles.Flake impact, float x, float y, float z, float strength, boolean spark) {
      int drops = spark ? 5 : 3;

      for (int i = 0; i < drops; i++) {
         float age = impact.age;
         float angle = impact.seed * 28.0F + i * (float) (Math.PI * 2) / drops;
         float spread = (spark ? 0.7F : 0.32F) + impact.seed * 0.35F;
         float upVelocity = (spark ? 2.1F : 1.2F) - (spark ? 4.2F : 7.2F) * age;
         float rise = (spark ? 2.1F : 1.2F) * age - (spark ? 2.1F : 3.6F) * age * age;
         if (!(rise <= 0.0F)) {
            float alpha = strength * (1.0F - age / (spark ? 0.95F : 0.35F));
            emit(
               x + MathHelper.cos(angle) * spread * age,
               y + rise,
               z + MathHelper.sin(angle) * spread * age,
               (spark ? 0.018F : 0.01F) * size,
               spark ? 5 : 0,
               spark ? 0.027F : 0.018F,
               impact.seed,
               0.0F,
               MathHelper.cos(angle) * spread,
               upVelocity,
               MathHelper.sin(angle) * spread,
               0.0F,
               spark ? 1.0F : 0.73F,
               spark ? 0.8F : 0.87F,
               spark ? 0.36F : 1.0F,
               alpha * 0.7F,
               spark ? 1.0F : 0.5F,
               spark ? 0.23F : 0.72F,
               spark ? 0.035F : 1.0F,
               alpha * (spark ? 0.6F : 0.02F)
            );
         }
      }
   }

   private static void lightning(ClientWorld world, Weather weather, int mode, float deltaNow) {
      boltAge += deltaNow;
      boolean active = weather.enabled() && mode == 0 && weather.storm.enabled() && weather.lightning.floatValue() > 0.0F;
      if (!active) {
         flash = 0.0F;
         boltAge = 10.0F;
         devStrike = false;
      } else {
         strikeAfter -= deltaNow;
         if (strikeAfter <= 0.0F && fade > 0.7F && air > 0.5F) {
            float angle = (float)Math.atan2(forwardZ, forwardX) + (devStrike ? 0.16F : (RANDOM.nextFloat() - 0.5F) * 1.6F);
            float distance = devStrike ? 30.0F : 18.0F + RANDOM.nextFloat() * 25.0F;
            devStrike = false;
            boltX = camX + MathHelper.cos(angle) * distance;
            boltZ = camZ + MathHelper.sin(angle) * distance;
            float groundY = TERRAIN.height(world, boltX, boltZ, time);
            if (Float.isFinite(groundY)) {
               boltY = groundY;
               makeBolt();
               boltAge = 0.0F;
               flashCount++;
               WeatherSounds.thunder(Math.sqrt((boltX - camX) * (boltX - camX) + (boltY - camY) * (boltY - camY) + (boltZ - camZ) * (boltZ - camZ)));
            }

            strikeAfter = (5.5F + RANDOM.nextFloat() * 9.5F) / (0.65F + intensity * 0.35F);
         }

         flash = (float)(
               Math.exp(-boltAge * 13.0F)
                  + 0.6 * Math.exp(-Math.pow((boltAge - 0.13) / 0.03, 2.0))
                  + 0.28 * Math.exp(-Math.pow((boltAge - 0.255) / 0.035, 2.0))
            )
            * smooth(fade)
            * weather.lightning.floatValue();
         if (boltAge >= 0.6F) {
            flash = 0.0F;
         }
      }
   }

   private static void makeBolt() {
      boltSegments = 0;
      float height = Math.max(32.0F, (float)(camY - boltY) + 34.0F + RANDOM.nextFloat() * 16.0F);
      float x = 0.0F;
      float y = 0.0F;
      float z = 0.0F;

      for (int i = 0; i < 22; i++) {
         float nextY = height * (i + 1) / 22.0F;
         float nextX = x + (RANDOM.nextFloat() - 0.5F) * 3.0F;
         float nextZ = z + (RANDOM.nextFloat() - 0.5F) * 3.0F;
         float width = 0.073F + (1.0F - i / 22.0F) * 0.047F;
         float midX = (x + nextX) * 0.5F + (RANDOM.nextFloat() - 0.5F) * 0.42F;
         float midY = (y + nextY) * 0.5F;
         float midZ = (z + nextZ) * 0.5F + (RANDOM.nextFloat() - 0.5F) * 0.42F;
         segment(x, y, z, midX, midY, midZ, width);
         segment(midX, midY, midZ, nextX, nextY, nextZ, width);
         if (i > 4 && i < 19 && RANDOM.nextFloat() < 0.34F) {
            float branchX = nextX;
            float branchY = nextY;
            float branchZ = nextZ;
            float branchAngle = RANDOM.nextFloat() * (float) (Math.PI * 2);
            int branchSegments = 3 + RANDOM.nextInt(4);

            for (int j = 0; j < branchSegments; j++) {
               float newX = branchX + MathHelper.cos(branchAngle) * (1.2F + RANDOM.nextFloat() * 1.3F);
               float newY = branchY - 1.2F - RANDOM.nextFloat() * 1.5F;
               float newZ = branchZ + MathHelper.sin(branchAngle) * (1.2F + RANDOM.nextFloat() * 1.3F);
               segment(branchX, branchY, branchZ, newX, newY, newZ, 0.045F * (1.0F - (float)j / branchSegments) + 0.014F);
               branchX = newX;
               branchY = newY;
               branchZ = newZ;
               branchAngle += (RANDOM.nextFloat() - 0.5F) * 0.7F;
            }
         }

         x = nextX;
         y = nextY;
         z = nextZ;
      }
   }

   private static void segment(float startX, float startY, float startZ, float endX, float endY, float endZ, float width) {
      if (boltSegments != LIGHTNING.length / 7) {
         int offset = boltSegments++ * 7;
         LIGHTNING[offset] = startX;
         LIGHTNING[offset + 1] = startY;
         LIGHTNING[offset + 2] = startZ;
         LIGHTNING[offset + 3] = endX;
         LIGHTNING[offset + 4] = endY;
         LIGHTNING[offset + 5] = endZ;
         LIGHTNING[offset + 6] = width;
      }
   }

   private static void emit(
      float x,
      float y,
      float z,
      float size,
      int kind,
      float extent,
      float seed,
      float lift,
      float motionX,
      float motionY,
      float motionZ,
      float padding,
      float red,
      float green,
      float blue,
      float alpha,
      float emitRed,
      float emitGreen,
      float emitBlue,
      float emitAlpha
   ) {
      if (quads != 6200 && (!(alpha < 0.002F) || !(emitAlpha < 0.002F))) {
         if (kind == 0 || kind == 1 || kind == 4 || kind == 3 && lift < 0.5F) {
            red *= lit;
            green *= lit;
            blue *= lit;
            emitRed *= lit;
            emitGreen *= lit;
            emitBlue *= lit;
         }

         float depth = x * forwardX + y * forwardY + z * forwardZ;
         if (!(depth < -Math.max(extent, size) - 0.5F)) {
            int base = quads * 12;
            GEOMETRY[base] = x;
            GEOMETRY[base + 1] = y;
            GEOMETRY[base + 2] = z;
            GEOMETRY[base + 3] = size;
            GEOMETRY[base + 4] = kind;
            GEOMETRY[base + 5] = extent;
            GEOMETRY[base + 6] = seed;
            GEOMETRY[base + 7] = lift;
            GEOMETRY[base + 8] = motionX;
            GEOMETRY[base + 9] = motionY;
            GEOMETRY[base + 10] = motionZ;
            GEOMETRY[base + 11] = padding;
            COLORS[quads * 2] = rgba(red, green, blue, alpha);
            COLORS[quads * 2 + 1] = rgba(emitRed, emitGreen, emitBlue, emitAlpha);
            ORDER[quads] = (long)Float.floatToRawIntBits(Math.max(0.0F, depth)) << 32 | quads;
            quads++;
         }
      }
   }

   private static int rgba(float red, float green, float blue, float alpha) {
      return channel(red) | channel(green) << 8 | channel(blue) << 16 | channel(alpha) << 24;
   }

   private static int channel(float unit) {
      return (int)(Math.min(1.0F, Math.max(0.0F, unit)) * 255.0F + 0.5F);
   }

   private static void pack() {
      int bytes = quads * QUAD;
      if (vertices == null || vertices.capacity() < bytes) {
         int capacity = Math.min(6200 * QUAD, Math.max(bytes, vertices == null ? 1024 * QUAD : vertices.capacity() * 2));
         vertices = vertices == null ? MemoryUtil.memAlloc(capacity) : MemoryUtil.memRealloc(vertices, capacity);
      }

      long[] sorted = sortByDepth(quads);
      long baseAddress = MemoryUtil.memAddress(vertices);

      for (int i = 0; i < quads; i++) {
         int quadIndex = (int)sorted[quads - 1 - i];
         long address = baseAddress + (long)i * QUAD;

         for (int j = 0; j < 12; j++) {
            MemoryUtil.memPutFloat(address + j * 4L, GEOMETRY[quadIndex * 12 + j]);
         }

         MemoryUtil.memPutInt(address + 48L, COLORS[quadIndex * 2]);
         MemoryUtil.memPutInt(address + 52L, COLORS[quadIndex * 2 + 1]);

         for (int vertex = 1; vertex < 4; vertex++) {
            MemoryUtil.memCopy(address, address + (long)VERTEX * vertex, VERTEX);
         }
      }

      vertices.clear().limit(bytes);
   }

   private static long[] sortByDepth(int itemCount) {
      long[] source = ORDER;
      long[] destination = SORTED;

      for (int shift = 40; shift < 64; shift += 8) {
         Arrays.fill(BUCKETS, 0);

         for (int i = 0; i < itemCount; i++) {
            BUCKETS[(int)(source[i] >>> shift) & 0xFF]++;
         }

         int offset = 0;

         for (int j = 0; j < 256; j++) {
            int bucketCount = BUCKETS[j];
            BUCKETS[j] = offset;
            offset += bucketCount;
         }

         for (int k = 0; k < itemCount; k++) {
            long key = source[k];
            destination[BUCKETS[(int)(key >>> shift) & 0xFF]++] = key;
         }

         long[] swap = source;
         source = destination;
         destination = swap;
      }

      return source;
   }

   private static void draw(Framebuffer colorFramebuffer, Framebuffer depthFramebuffer, int quadCount, GpuTextureView handMask) {
      try {
         GpuTextureView colorView = colorFramebuffer.getColorAttachmentView();
         GpuTextureView depthView = depthFramebuffer.getDepthAttachmentView();
         if (colorView == null || depthView == null) {
            return;
         }

         GpuDevice device = RenderSystem.getDevice();
         RenderPipeline pipeline = handMask != null ? WeatherPipelines.PARTICLES_MASKED : WeatherPipelines.PARTICLES;
         if (!device.precompilePipeline(pipeline).isValid()) {
            return;
         }

         CommandEncoder commandEncoder = device.createCommandEncoder();
         int bytes = quadCount * QUAD;
         if (uniforms == null || uniforms.isClosed()) {
            uniforms = device.createBuffer(() -> "KOTH weather uniforms", 136, 48L);
            if (staging == null) {
               staging = MemoryUtil.memAlloc(48);
            }
         }

         if (vertexBuffer == null || vertexBuffer.isClosed() || vertexBuffer.size() < bytes) {
            if (vertexBuffer != null) {
               vertexBuffer.close();
            }

            long capacity = 65536L;

            while (capacity < bytes) {
               capacity <<= 1;
            }

            vertexBuffer = device.createBuffer(() -> "KOTH weather vertices", 40, Math.min(6200L * QUAD, capacity));
         }

         commandEncoder.writeToBuffer(vertexBuffer.slice(0L, bytes), vertices);
         commandEncoder.writeToBuffer(
            uniforms.slice(),
            Std140Builder.intoBuffer(staging.clear())
               .putVec4(0.05F, MinecraftClient.getInstance().gameRenderer.getFarPlaneDistance(), 0.14F, 0.0F)
               .putVec4(colorView.getWidth(0), colorView.getHeight(0), time, flash)
               .putVec4(0.0F, 0.0F, 0.0F, 0.0F)
               .get()
         );
         GpuBufferSlice write = RenderSystem.getDynamicUniforms()
            .write(afterLevel ? levelView : RenderSystem.getModelViewMatrix(), new Vector4f(1.0F), new Vector3f(), new Matrix4f());
         if (afterLevel) {
            if (projection == null || projection.isClosed()) {
               projection = device.createBuffer(() -> "KOTH weather projection", 136, 64L);
               if (projectionStaging == null) {
                  projectionStaging = MemoryUtil.memAlloc(64);
               }
            }

            commandEncoder.writeToBuffer(projection.slice(), Std140Builder.intoBuffer(projectionStaging.clear()).putMat4f(levelProjection).get());
         }

         ShapeIndexBuffer sequentialBuffer = RenderSystem.getSequentialBuffer(DrawMode.QUADS);
         GpuBuffer indexBuffer = sequentialBuffer.getIndexBuffer(quadCount * 6);
         RenderPass renderPass = commandEncoder.createRenderPass(() -> "KOTH custom weather", colorView, OptionalInt.empty());

         try {
            renderPass.setPipeline(pipeline);
            RenderSystem.bindDefaultUniforms(renderPass);
            if (afterLevel) {
               renderPass.setUniform("Projection", projection);
               renderPass.setUniform("Fog", waitingFog);
            }

            if (handMask != null) {
               renderPass.bindTexture("HandMaskSampler", handMask, RenderSystem.getSamplerCache().get(FilterMode.NEAREST));
            }

            renderPass.setUniform("DynamicTransforms", write);
            renderPass.setUniform("KothWeatherParticles", uniforms);
            renderPass.bindTexture("DepthSampler", depthView, RenderSystem.getSamplerCache().get(FilterMode.NEAREST));
            renderPass.setVertexBuffer(0, vertexBuffer);
            renderPass.setIndexBuffer(indexBuffer, sequentialBuffer.getIndexType());
            renderPass.drawIndexed(0, 0, quadCount * 6, 1);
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
      } catch (Throwable illegalStateException) {
         report(illegalStateException);
      }
   }

   private static void report(Throwable illegalStateException) {
      if (!illegalStateException.toString().equals(lastError)) {
         lastError = illegalStateException.toString();
         KothBase.LOGGER.error("Custom weather rendering failed", illegalStateException);
      }
   }

   private static void clearField() {
      count = 0;
      initialized = false;
      flash = 0.0F;
      boltAge = 10.0F;

      for (WeatherParticles.Flake impact : IMPACT_POOL) {
         impact.life = 0.0F;
      }
   }

   private static void reset() {
      clearField();
      TERRAIN.clear();
      Arrays.fill(WEIGHTS, 0.0F);

      for (WeatherParticles.Droplet droplet : PARTICLES) {
         droplet.topUntil = 0.0F;
      }

      fade = 0.0F;
      air = 1.0F;
      time = 0.0F;
      strikeAfter = 3.5F;
      boltSegments = 0;
      flashCount = 0;
      devStrike = false;
   }

   public static void close() {
      reset();
      lastLevel = null;
      lastNanos = 0L;
      if (vertexBuffer != null) {
         vertexBuffer.close();
         vertexBuffer = null;
      }

      if (uniforms != null) {
         uniforms.close();
         uniforms = null;
      }

      if (vertices != null) {
         MemoryUtil.memFree(vertices);
         vertices = null;
      }

      if (staging != null) {
         MemoryUtil.memFree(staging);
         staging = null;
      }

      if (projection != null) {
         projection.close();
         projection = null;
      }

      if (projectionStaging != null) {
         MemoryUtil.memFree(projectionStaging);
         projectionStaging = null;
      }

      waiting = 0;
      lastError = null;
   }

   private static float approach(float current, float target, float step) {
      return current < target ? Math.min(target, current + step) : Math.max(target, current - step);
   }

   private static float smooth(float progress) {
      return progress * progress * (3.0F - 2.0F * progress);
   }

   private static float smoothstep(float lowerEdge, float upperEdge, float length) {
      return smooth(Math.clamp((length - lowerEdge) / (upperEdge - lowerEdge), 0.0F, 1.0F));
   }

   private static float top(WeatherParticles.Droplet droplet, ClientWorld world) {
      int x = MathHelper.floor(droplet.x);
      int z = MathHelper.floor(droplet.z);
      if (x != droplet.cellX || z != droplet.cellZ || time >= droplet.topUntil) {
         droplet.cellX = x;
         droplet.cellZ = z;
         droplet.top = TERRAIN.read(world, x, z, time);
         droplet.topUntil = time + 0.35F + droplet.seed * 0.23F;
      }

      return droplet.top;
   }

   static {

      for (int index = 0; index < 2600; index++) {
         PARTICLES[index] = new WeatherParticles.Droplet();
      }

      for (int impactIndex = 0; impactIndex < 400; impactIndex++) {
         IMPACT_POOL[impactIndex] = new WeatherParticles.Flake();
      }
   }

   private static final class Flake {
      double x;
      double y;
      double z;
      float age;
      float life;
      float seed;
      int kind;
   }

   private static final class GroundCache {
      private static final int CACHE = 8192;
      private final long[] keys = new long[8192];
      private final float[] heights = new float[8192];
      private final float[] expires = new float[8192];
      private final Mutable pos = new Mutable();

      void clear() {
         Arrays.fill(this.keys, Long.MIN_VALUE);
         Arrays.fill(this.expires, 0.0F);
      }

      float height(ClientWorld world, double x, double z, float time) {
         int blockX = MathHelper.floor(x);
         int blockZ = MathHelper.floor(z);
         long key = (long)blockX << 32 ^ blockZ & 4294967295L;
         int index = (blockX * 73428767 ^ blockZ * 912931) & 8191;
         return this.keys[index] == key && time < this.expires[index] ? this.heights[index] : this.read(world, blockX, blockZ, time);
      }

      float read(ClientWorld world, int x, int z, float time) {
         long key = (long)x << 32 ^ z & 4294967295L;
         int index = (x * 73428767 ^ z * 912931) & 8191;
         this.pos.set(x, MathHelper.floor(WeatherParticles.camY), z);
         float surfaceY = world.isChunkLoaded(this.pos) ? world.getTopY(Type.MOTION_BLOCKING, x, z) : Float.NaN;
         this.keys[index] = key;
         this.heights[index] = surfaceY;
         this.expires[index] = time + 0.35F + index % 13 * 0.019F;
         return surfaceY;
      }

      float exact(ClientWorld world, double x, float y, double z) {
         int blockX = MathHelper.floor(x);
         int blockZ = MathHelper.floor(z);
         int scanY = MathHelper.floor(y) - 1;

         for (int attempt = 0; attempt < 3; scanY--) {
            this.pos.set(blockX, scanY, blockZ);
            BlockState state = world.getBlockState(this.pos);
            FluidState fluid = state.getFluidState();
            float surfaceY = fluid.isEmpty() ? Float.NEGATIVE_INFINITY : scanY + fluid.getHeight(world, this.pos);
            VoxelShape shape = state.getOutlineShape(world, this.pos);
            if (!shape.isEmpty()) {
               double fracX = x - blockX;
               double fracZ = z - blockZ;

               for (Box boundingBox : shape.getBoundingBoxes()) {
                  if (fracX >= boundingBox.minX && fracX <= boundingBox.maxX && fracZ >= boundingBox.minZ && fracZ <= boundingBox.maxZ) {
                     surfaceY = Math.max(surfaceY, (float)(scanY + boundingBox.maxY));
                  }
               }
            }

            if (Float.isFinite(surfaceY)) {
               return surfaceY;
            }

            attempt++;
         }

         return y - 1.0F;
      }
   }

   private static final class Droplet {
      double x;
      double y;
      double z;
      float vx;
      float vy;
      float vz;
      float radius;
      float age;
      float seed;
      int kind;
      boolean alive;
      int cellX = Integer.MIN_VALUE;
      int cellZ;
      float top;
      float topUntil;
   }
}
