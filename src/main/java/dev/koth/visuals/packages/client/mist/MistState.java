package dev.koth.visuals.packages.client.mist;

import dev.koth.visuals.KothBase;
import dev.koth.visuals.player.hand.HandMaskRenderer;
import dev.koth.visuals.module.ModuleManager;
import dev.koth.visuals.packages.client.resources.IrisCompat;
import dev.koth.visuals.module.impl.render.Mist;
import dev.koth.visuals.render.MistPalette;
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
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.dimension.DimensionType.Skybox;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector3f;
import dev.koth.visuals.annotations.Nullable;

public final class MistState {
   private static final float SKY_REACH = 420.0F;
   private static final float ROLL_IN = 3.2F;
   private static final float ROLL_OUT = 2.2F;
   static final Matrix4f viewProj = new Matrix4f();
   static final Matrix4f inverse = new Matrix4f();
   static double camX;
   static double camY;
   static double camZ;
   static float near = 0.05F;
   static float far = 512.0F;
   static float partialTick;
   private static boolean framed;
   static boolean shaders;
   static boolean keptTerrain;
   static boolean keptOpaque;
   static final TerrainHeightMap terrain = new TerrainHeightMap();
   static final LightAtlas lights = new LightAtlas();
   static final Vector3f lightDir = new Vector3f(0.0F, 1.0F, 0.0F);
   static final float[] ambient = new float[3];
   static final float[] light = new float[3];
   static final float[] lantern = new float[3];
   static float glow;
   static float beams;
   static float presence;
   private static float roll;
   static float density = 0.5F;
   static float height = 10.0F;
   static float clear = 6.0F;
   static float drift = 1.0F;
   static float rays = 0.6F;
   static float lanterns = 0.7F;
   static float creatures = 1.0F;
   private static final float[] palette = new float[15];
   private static boolean settled;
   static double windX;
   static double windZ;
   static double rise;
   static double clock;
   private static long lastFrame;
   @Nullable
   private static ClientWorld lastLevel;
   private static boolean frozen;
   static int debug;
   static final float[] tune = new float[]{0.72F, 0.34F, 0.22F, 4.0F, 0.075F, 1.5F, 1.0F, 0.22F, 10.0F};
   @Nullable
   private static String lastError;

   private MistState() {
   }

   public static void beginFrame(Camera camera, Matrix4fc viewMatrix, Matrix4fc projectionMatrix) {
      keptOpaque = false;
      keptTerrain = false;
      if (!false) {
         MinecraftClient client = MinecraftClient.getInstance();
         framed = (presence > 0.0F || ModuleManager.MIST.enabled()) && !client.gameRenderer.isRenderingPanorama();
         if (framed) {
            viewProj.set(projectionMatrix).mul(viewMatrix);
            inverse.set(viewProj).invert();
            float value = projectionMatrix.m22();
            float beginFrameValue = projectionMatrix.m32();
            near = beginFrameValue / (value - 1.0F);
            far = beginFrameValue / (value + 1.0F);
            Vec3d cameraPos = camera.getCameraPos();
            camX = cameraPos.x;
            camY = cameraPos.y;
            camZ = cameraPos.z;
            partialTick = camera.getLastTickProgress();
            shaders = IrisCompat.inUse();
            if (shaders) {
               HandMaskRenderer.want();
            }

            lightUp(camera);
         }
      }
   }

   private static void keepDepth(boolean opaque) {
      if (framed && !(presence <= 0.0F) && !(creatures <= 0.001F) && !false) {
         try {
            MistRenderer.keepDepth(opaque);
            if (opaque) {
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
         boolean renderFramed = framed;
         framed = false;
         MinecraftClient client = MinecraftClient.getInstance();
         long now = System.nanoTime();
         float deltaNow = lastFrame == 0L ? 0.0F : Math.min((float)(now - lastFrame) / 1.0E9F, 0.1F);
         lastFrame = now;
         ClientWorld world = client.world;
         if (renderFramed && world != null) {
            if (world != lastLevel) {
               lastLevel = world;
               terrain.forget();
               lights.forget();
            }

            if (!frozen) {
               float renderDeltaNow = client.isPaused() ? 0.0F : deltaNow;
               clock += renderDeltaNow;
               ease(client, world, deltaNow);
               wind(renderDeltaNow);
            }

            if (!(presence <= 0.001F)) {
               try {
                  terrain.update(world, camX, camY, camZ, deltaNow);
                  if (lanterns > 0.001F) {
                     lights.update(world, camX, camY, camZ, deltaNow);
                  }

                  MistRenderer.draw(client);
               } catch (Throwable error) {
                  fail(error);
               }
            }
         } else {
            lastFrame = 0L;
            if (!ModuleManager.MIST.enabled() || world == null) {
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
         KothBase.LOGGER.error("KOTH mist failed", error);
      }
   }

   private static void lightUp(Camera camera) {
      MinecraftClient client = MinecraftClient.getInstance();
      ClientWorld world = client.world;
      if (world != null) {
         float sunAngle = camera.getEnvironmentAttributeInterpolator().get(EnvironmentAttributes.SUN_ANGLE_VISUAL, partialTick) * (float) (Math.PI / 180.0);
         float moonAngle = camera.getEnvironmentAttributeInterpolator().get(EnvironmentAttributes.MOON_ANGLE_VISUAL, partialTick) * (float) (Math.PI / 180.0);
         float cos = MathHelper.cos(sunAngle);
         float lightUpCos = MathHelper.cos(moonAngle);
         float smoothstep = smoothstep(-0.1F, 0.3F, cos);
         float lightUpSmoothstep = smoothstep(-0.04F, 0.1F, cos);
         float otherSmoothstep = smoothstep(-0.04F, 0.14F, lightUpCos) * (1.0F - smoothstep);
         float nextSmoothstep = 1.0F - smoothstep(0.06F, 0.55F, cos);
         float rainGradient = world.getRainGradient(partialTick);
         float thunderGradient = world.getThunderGradient(partialTick);
         float deltaRainGradient = 1.0F - 0.38F * rainGradient - 0.22F * thunderGradient;
         int fogColor = camera.getEnvironmentAttributeInterpolator().get(EnvironmentAttributes.FOG_COLOR_VISUAL, partialTick);
         fogColor = SkyRenderer.fogColor(world, fogColor);
         float fogRed = (fogColor >> 16 & 0xFF) / 255.0F;
         float fogGreen = (fogColor >> 8 & 0xFF) / 255.0F;
         float fogBlue = (fogColor & 0xFF) / 255.0F;
         float fogLuma = Math.max(0.2126F * fogRed + 0.7152F * fogGreen + 0.0722F * fogBlue, 0.02F);
         boolean aboveCos = cos > -0.05F;
         if (aboveCos) {
            lightDir.set(-MathHelper.sin(sunAngle), cos, 0.0F).normalize();
         } else {
            lightDir.set(-MathHelper.sin(moonAngle), lightUpCos, 0.0F).normalize();
         }

         for (int i = 0; i < 3; i++) {
            float noon = palette[i];
            float dusk = palette[3 + i];
            float sunset = palette[6 + i];
            float night = palette[9 + i];
            float totalSmoothstep = night + (noon - night) * smoothstep;
            float tintRatio = (i == 0 ? fogRed : (i == 1 ? fogGreen : fogBlue)) / fogLuma;
            totalSmoothstep *= 1.0F + (Math.clamp(tintRatio, 0.6F, 1.5F) - 1.0F) * 0.15F * smoothstep;
            ambient[i] = totalSmoothstep * (0.55F + 0.45F * deltaRainGradient) * tune[0] * (shaders ? 0.9F : 1.0F);
            float moonStrength = (i == 0 ? 0.55F : (i == 1 ? 0.62F : 0.86F)) * 0.16F;
            light[i] = aboveCos
               ? (dusk + (sunset - dusk) * nextSmoothstep) * lightUpSmoothstep * (1.0F - 0.78F * rainGradient) * tune[1] * (shaders ? 0.7F : 1.0F)
               : moonStrength * otherSmoothstep * (1.0F - 0.85F * rainGradient);
            lantern[i] = palette[12 + i] * tune[8] * (1.0F - 0.65F * smoothstep);
         }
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

   private static void ease(MinecraftClient client, ClientWorld world, float deltaNow) {
      Mist mist = ModuleManager.MIST;
      boolean enabled = mist.enabled() && welcome(client, world);
      if (enabled) {
         roll = Math.min(1.0F, roll + deltaNow / 3.2F);
      } else {
         roll = Math.max(0.0F, roll - deltaNow / (mist.enabled() ? 0.35F : 2.2F));
      }

      presence = roll * roll * (3.0F - 2.0F * roll);
      float blend = settled ? 1.0F - (float)Math.exp(-deltaNow * 4.0) : 1.0F;
      float colorBlend = settled ? 1.0F - (float)Math.exp(-deltaNow * 2.5) : 1.0F;
      settled = true;
      density = density + (mist.density.floatValue() - density) * blend;
      height = height + (mist.height.floatValue() - height) * blend;
      clear = clear + (mist.clear.floatValue() - clear) * blend;
      drift = drift + (mist.drift.floatValue() - drift) * blend;
      rays = rays + (mist.rays.floatValue() - rays) * blend;
      lanterns = lanterns + (mist.lanterns.floatValue() - lanterns) * blend;
      creatures = creatures + ((mist.creatures.enabled() ? 1.0F : 0.0F) - creatures) * blend;
      MistPalette byName = MistPalette.byName(mist.palette.get());
      int[] colors = new int[]{byName.shade, byName.sun, byName.lowSun, byName.night, byName.lantern};

      for (int i = 0; i < 5; i++) {
         for (int j = 0; j < 3; j++) {
            float channel = MistPalette.channel(colors[i], j);
            palette[i * 3 + j] = palette[i * 3 + j] + (channel - palette[i * 3 + j]) * colorBlend;
         }
      }

      glow = rays * (shaders ? 0.5F : 1.0F);
      beams = rays;
   }

   private static void wind(float deltaNow) {
      float windDrift = drift * 0.55F;
      double windClock = clock * 0.011 + 0.8 * Math.sin(clock * 0.017);
      double sin = 0.75 + 0.25 * Math.sin(clock * 0.041 + 1.7);
      windX = (windX + Math.cos(windClock) * sin * windDrift * deltaNow) % 8192.0;
      windZ = (windZ + Math.sin(windClock) * sin * windDrift * deltaNow) % 8192.0;
      rise = (rise + 0.03 * drift * deltaNow) % 256.0;
   }

   static float sigma() {
      return tune[4] * density * (0.4F + 0.6F * density);
   }

   static float clearRadius() {
      float clearRadiusPresence = 1.0F - presence;
      return clear + clearRadiusPresence * clearRadiusPresence * 140.0F;
   }

   static float skyReach() {
      return 420.0F;
   }

   static float smoothstep(float lowerEdge, float upperEdge, float cos) {
      float deltaCos = Math.clamp((cos - lowerEdge) / (upperEdge - lowerEdge), 0.0F, 1.0F);
      return deltaCos * deltaCos * (3.0F - 2.0F * deltaCos);
   }

   public static void dev(String command) {
      String[] split = command.split(";");
      String verb = split[0];
      switch (verb) {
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
            MistRenderer.setTiming(split.length < 2 || Boolean.parseBoolean(split[1]));
            break;
         case "kept":
            MistRenderer.keep = split.length < 2 || Boolean.parseBoolean(split[1]);
            break;
         case "tune":
            tune[Integer.parseInt(split[1])] = Float.parseFloat(split[2]);
            KothBase.LOGGER.info("Mist: tune {}", Arrays.toString(tune));
            break;
         default:
            KothBase.LOGGER
               .info(
                  "Mist: presence {}, density {}, height {}, clear {}, sigma {}, base {}, regional {}, light {} {} {}, dir {}, shaders {}, kept {}",
                  new Object[]{
                     String.format("%.2f", presence),
                     String.format("%.2f", density),
                     String.format("%.1f", height),
                     String.format("%.1f", clear),
                     String.format("%.4f", sigma()),
                     terrain.base(),
                     String.format("%.1f", terrain.regionalGround()),
                     String.format("%.2f", light[0]),
                     String.format("%.2f", light[1]),
                     String.format("%.2f", light[2]),
                     lightDir,
                     shaders,
                     MistRenderer.keptFrames()
                  }
               );
      }
   }

   static {
      WorldRenderEvents.BEFORE_ENTITIES.register((BeforeEntities)worldRenderContext -> keepDepth(false));
      WorldRenderEvents.BEFORE_TRANSLUCENT.register((BeforeTranslucent)worldRenderContext -> keepDepth(true));
   }
}
