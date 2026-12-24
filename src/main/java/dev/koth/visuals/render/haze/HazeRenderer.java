package dev.koth.visuals.render.haze;

import com.mojang.blaze3d.buffers.GpuBufferSlice;
import dev.koth.visuals.KothBase;
import dev.koth.visuals.player.hand.HandMaskRenderer;
import dev.koth.visuals.loader.api.winter.ClientBridge;
import dev.koth.visuals.module.ModuleManager;
import dev.koth.visuals.render.sky.SkyRenderer;
import java.util.Arrays;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents.BeforeEntities;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents.BeforeTranslucent;
import net.minecraft.block.enums.CameraSubmersionType;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Camera;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.LightType;
import net.minecraft.world.Heightmap.Type;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.dimension.DimensionType.Skybox;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector3f;
import dev.koth.visuals.annotations.Nullable;

import dev.koth.visuals.module.impl.render.Haze;
public final class HazeRenderer {
   private static final float ROLL_IN = 3.0F;
   private static final float ROLL_OUT = 2.2F;
   static final double WRAP = 32768.0;
   static final float FAR_COLOUR = 180.0F;
   static final float RAMP = 20.0F;
   static final Matrix4f viewProj = new Matrix4f();
   static final Matrix4f inverse = new Matrix4f();
   static double camX;
   static double camY;
   static double camZ;
   static float near = 0.05F;
   static float far = 512.0F;
   static float partialTick;
   @Nullable
   static GpuBufferSlice fog;
   private static boolean framed;
   static boolean shaders;
   static boolean keptTerrain;
   static boolean keptOpaque;
   static final float[] low = new float[3];
   static final float[] high = new float[3];
   static final float[] pocket = new float[3];
   static final float[] glowColour = new float[3];
   static final Vector3f lightDir = new Vector3f(0.0F, 1.0F, 0.0F);
   static float halo;
   static float skyShown;
   static float presence;
   private static float roll;
   private static float open = 1.0F;
   static float strength = 0.45F;
   static float height = 24.0F;
   static float clear = 8.0F;
   static float drift = 1.0F;
   static float glow = 0.6F;
   static float creatures = 1.0F;
   static float pocketShare = 0.55F;
   private static final float[] palette = new float[18];
   private static boolean settled;
   static float ground = 64.0F;
   private static boolean groundKnown;
   private static int groundCountdown;
   private static float groundTime;
   static double windX;
   static double windZ;
   static double clock;
   private static long lastFrame;
   @Nullable
   private static ClientWorld lastLevel;
   private static boolean frozen;
   static int debug;
   static final float[] tune = new float[]{0.021F, 0.12F, 3.0F, 1.0F, 1.0F, 0.55F};
   @Nullable
   private static String lastError;

   private HazeRenderer() {
   }

   public static void beginFrame(Camera camera, Matrix4fc modelView, Matrix4fc projection, GpuBufferSlice gpuBufferSlice) {
      keptOpaque = false;
      keptTerrain = false;
      if (!false) {
         MinecraftClient client = MinecraftClient.getInstance();
         framed = (presence > 0.0F || ModuleManager.HAZE.enabled()) && !client.gameRenderer.isRenderingPanorama();
         if (framed) {
            viewProj.set(projection).mul(modelView);
            inverse.set(viewProj).invert();
            float depthScale = projection.m22();
            float depthOffset = projection.m32();
            near = depthOffset / (depthScale - 1.0F);
            far = depthOffset / (depthScale + 1.0F);
            Vec3d cameraPos = camera.getCameraPos();
            camX = cameraPos.x;
            camY = cameraPos.y;
            camZ = cameraPos.z;
            partialTick = camera.getLastTickProgress();
            fog = gpuBufferSlice;
            shaders = ClientBridge.irisCompatInUse();
            if (shaders) {
               HandMaskRenderer.want();
            }

            lightUp(camera);
         }
      }
   }

   private static void keepDepth(boolean keepOpaque) {
      if (framed && !(presence <= 0.0F) && !(creatures <= 0.001F) && !false) {
         try {
            HazePass.keepDepth(keepOpaque);
            if (keepOpaque) {
               keptOpaque = true;
            } else {
               keptTerrain = true;
            }
         } catch (Throwable error) {
            fail(error);
         }
      }
   }

   public static void render() {
      if (!false) {
         boolean wasFramed = framed;
         framed = false;
         MinecraftClient client = MinecraftClient.getInstance();
         long now = System.nanoTime();
         float elapsed = lastFrame == 0L ? 0.0F : Math.min((float)(now - lastFrame) / 1.0E9F, 0.1F);
         lastFrame = now;
         ClientWorld world = client.world;
         if (wasFramed && world != null && fog != null) {
            if (world != lastLevel) {
               lastLevel = world;
               groundKnown = false;
            }

            if (!frozen) {
               float delta = client.isPaused() ? 0.0F : elapsed;
               clock += delta;
               ease(client, world, elapsed);
               wind(delta);
            }

            if (!(presence <= 0.001F)) {
               try {
                  HazePass.draw(client);
               } catch (Throwable error) {
                  fail(error);
               }
            }
         } else {
            lastFrame = 0L;
            if (!ModuleManager.HAZE.enabled() || world == null) {
               roll = 0.0F;
               presence = 0.0F;
            }
         }
      }
   }

   private static void fail(Throwable error) {
      String errorText = error.toString();
      if (!errorText.equals(lastError)) {
         lastError = errorText;
         KothBase.LOGGER.error("KOTH haze failed", error);
      }
   }

   private static void lightUp(Camera camera) {
      MinecraftClient client = MinecraftClient.getInstance();
      ClientWorld world = client.world;
      if (world != null) {
         float sunAngle = camera.getEnvironmentAttributeInterpolator().get(EnvironmentAttributes.SUN_ANGLE_VISUAL, partialTick) * (float) (Math.PI / 180.0);
         float moonAngle = camera.getEnvironmentAttributeInterpolator().get(EnvironmentAttributes.MOON_ANGLE_VISUAL, partialTick) * (float) (Math.PI / 180.0);
         float sunHeight = MathHelper.cos(sunAngle);
         float moonHeight = MathHelper.cos(moonAngle);
         float dayFactor = smoothstep(-0.12F, 0.28F, sunHeight);
         float sunGlow = smoothstep(-0.04F, 0.1F, sunHeight);
         float moonGlow = smoothstep(-0.04F, 0.14F, moonHeight) * (1.0F - dayFactor);
         float lowSunMix = 1.0F - smoothstep(0.06F, 0.55F, sunHeight);
         float rain = world.getRainGradient(partialTick);
         float thunder = world.getThunderGradient(partialTick);
         float weatherDim = 1.0F - 0.3F * rain - 0.2F * thunder;
         float shaderScale = shaders ? 0.9F : 1.0F;
         boolean sunVisible = sunHeight > -0.05F;
         if (sunVisible) {
            lightDir.set(-MathHelper.sin(sunAngle), sunHeight, 0.0F).normalize();
         } else {
            lightDir.set(-MathHelper.sin(moonAngle), moonHeight, 0.0F).normalize();
         }

         halo = sunVisible ? 1.0F : 0.0F;
         float lightScale = tune[3] * weatherDim * shaderScale;
         float ambientScale = tune[4] * (1.0F - 0.25F * rain);

         for (int i = 0; i < 3; i++) {
            float ambient = palette[15 + i] * ambientScale;
            low[i] = ambient + (palette[i] * lightScale - ambient) * dayFactor;
            high[i] = ambient + (palette[3 + i] * lightScale - ambient) * dayFactor;
            pocket[i] = ambient * 1.15F + (palette[6 + i] * lightScale - ambient * 1.15F) * dayFactor;
            float sunColour = palette[9 + i];
            float lowSunColour = palette[12 + i];
            float moonTint = (i == 0 ? 0.55F : (i == 1 ? 0.62F : 0.86F)) * 0.14F;
            glowColour[i] = sunVisible
               ? (sunColour + (lowSunColour - sunColour) * lowSunMix) * sunGlow * (1.0F - 0.8F * rain) * (shaders ? 0.55F : 1.0F)
               : moonTint * moonGlow * (1.0F - 0.85F * rain);
         }

         skyShown = SkyRenderer.shown();
      }
   }

   private static boolean welcome(MinecraftClient client, ClientWorld world) {
      if (world.getDimension().skybox() != Skybox.OVERWORLD) {
         return false;
      } else {
         Camera camera = client.gameRenderer.getCamera();
         return camera.getSubmersionType() != CameraSubmersionType.NONE
            ? false
            : !(
               camera.getFocusedEntity() instanceof LivingEntity living
                  && (living.hasStatusEffect(StatusEffects.BLINDNESS) || living.hasStatusEffect(StatusEffects.DARKNESS))
            );
      }
   }

   private static void ease(MinecraftClient client, ClientWorld world, float elapsed) {
      Haze haze = ModuleManager.HAZE;
      boolean active = haze.enabled() && welcome(client, world);
      if (active) {
         roll = Math.min(1.0F, roll + elapsed / 3.0F);
      } else {
         roll = Math.max(0.0F, roll - elapsed / (haze.enabled() ? 0.35F : 2.2F));
      }

      float skyLight = world.getLightLevel(LightType.SKY, BlockPos.ofFloored(camX, camY, camZ)) / 15.0F;
      float fastBlend = settled ? 1.0F - (float)Math.exp(-elapsed * 4.0) : 1.0F;
      float slowBlend = settled ? 1.0F - (float)Math.exp(-elapsed * 2.5) : 1.0F;
      float openBlend = settled ? 1.0F - (float)Math.exp(-elapsed * 1.6) : 1.0F;
      open = open + (smoothstep(0.15F, 0.7F, skyLight) - open) * openBlend;
      float smoothRoll = roll * roll * (3.0F - 2.0F * roll);
      presence = smoothRoll * open;
      settled = true;
      strength = strength + (haze.strength.floatValue() - strength) * fastBlend;
      height = height + (haze.height.floatValue() - height) * fastBlend;
      clear = clear + (haze.clear.floatValue() - clear) * fastBlend;
      drift = drift + (haze.drift.floatValue() - drift) * fastBlend;
      glow = glow + (haze.glow.floatValue() - glow) * fastBlend;
      creatures = creatures + ((haze.creatures.enabled() ? 1.0F : 0.0F) - creatures) * fastBlend;
      HazePalette byName = HazePalette.byName(haze.palette.get(), haze.color.argb());
      int[] colours = new int[]{byName.low, byName.high, byName.pocket, byName.sun, byName.lowSun, byName.night};

      for (int i = 0; i < 6; i++) {
         for (int j = 0; j < 3; j++) {
            float component = HazePalette.channel(colours[i], j);
            palette[i * 3 + j] = palette[i * 3 + j] + (component - palette[i * 3 + j]) * slowBlend;
         }
      }

      pocketShare = pocketShare + (byName.pocketShare - pocketShare) * slowBlend;
      settle(world, elapsed);
   }

   private static void settle(ClientWorld world, float amount) {
      groundTime += amount;
      if (--groundCountdown <= 0 || !groundKnown) {
         groundCountdown = 4;
         float elapsed = groundTime;
         groundTime = 0.0F;
         int blockX = MathHelper.floor(camX);
         int blockZ = MathHelper.floor(camZ);
         double heightSum = 0.0;
         int samples = 0;

         for (int offsetZ = -48; offsetZ <= 48; offsetZ += 12) {
            for (int offsetX = -48; offsetX <= 48; offsetX += 12) {
               int x = blockX + offsetX;
               int z = blockZ + offsetZ;
               if (world.isChunkLoaded(x >> 4, z >> 4)) {
                  heightSum += world.getTopY(Type.MOTION_BLOCKING_NO_LEAVES, x, z);
                  samples++;
               }
            }
         }

         if (samples == 0) {
            if (!groundKnown) {
               ground = (float)camY - 1.6F;
            }
         } else {
            float average = (float)(heightSum / samples);
            ground = groundKnown ? ground + (average - ground) * (1.0F - (float)Math.exp(-elapsed * 0.6F)) : average;
            groundKnown = true;
         }
      }
   }

   private static void wind(float amount) {
      float speed = drift * 0.8F;
      double windClock = clock * 0.013 + 0.9 * Math.sin(clock * 0.019);
      double gust = 0.75 + 0.25 * Math.sin(clock * 0.037 + 1.3);
      windX = (windX + Math.cos(windClock) * gust * speed * amount) % 32768.0;
      windZ = (windZ + Math.sin(windClock) * gust * speed * amount) % 32768.0;
   }

   static float sigma() {
      return tune[0] * (float)Math.pow(strength, 1.2);
   }

   static float clearRadius() {
      float smoothRoll = 1.0F - roll * roll * (3.0F - 2.0F * roll);
      return clear + smoothRoll * smoothRoll * 160.0F;
   }

   static float smoothstep(float lowerEdge, float upperEdge, float x) {
      float edge = Math.clamp((x - lowerEdge) / (upperEdge - lowerEdge), 0.0F, 1.0F);
      return edge * edge * (3.0F - 2.0F * edge);
   }

   public static void dev(String command) {
      String[] split = command.split(";");
      String text = split[0];
      switch (text) {
         case "freeze":
            frozen = true;
            break;
         case "unfreeze":
            frozen = false;
            break;
         case "debug":
            debug = split.length > 1 ? Integer.parseInt(split[1]) : 0;
            break;
         case "timing":
            HazePass.setTiming(split.length < 2 || Boolean.parseBoolean(split[1]));
            break;
         case "tune":
            tune[Integer.parseInt(split[1])] = Float.parseFloat(split[2]);
            KothBase.LOGGER.info("Haze: tune {}", Arrays.toString(tune));
            break;
         default:
            KothBase.LOGGER
               .info(
                  "Haze: presence {}, open {}, strength {}, height {}, clear {}, sigma {}, ground {}, camera y {}, sky shown {}, low {} {} {}, shaders {}",
                  new Object[]{
                     String.format("%.2f", presence),
                     String.format("%.2f", open),
                     String.format("%.2f", strength),
                     String.format("%.1f", height),
                     String.format("%.1f", clear),
                     String.format("%.4f", sigma()),
                     String.format("%.1f", ground),
                     String.format("%.1f", camY),
                     String.format("%.2f", skyShown),
                     String.format("%.2f", low[0]),
                     String.format("%.2f", low[1]),
                     String.format("%.2f", low[2]),
                     shaders
                  }
               );
      }
   }

   static {
      WorldRenderEvents.BEFORE_ENTITIES.register((BeforeEntities)event -> keepDepth(false));
      WorldRenderEvents.BEFORE_TRANSLUCENT.register((BeforeTranslucent)event -> keepDepth(true));
   }
}
