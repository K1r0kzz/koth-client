package dev.koth.visuals.render.sky;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.GpuDevice;
import com.mojang.blaze3d.systems.GpuQuery;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.textures.TextureFormat;
import dev.koth.visuals.KothBase;
import dev.koth.visuals.hud.ToastManager;
import dev.koth.visuals.loader.api.winter.ClientBridge;
import dev.koth.visuals.mixin.ClientWorldSkyFlashInvoker;
import dev.koth.visuals.module.ModuleManager;
import dev.koth.visuals.render.RenderPipelines;
import dev.koth.visuals.render.Renderer;
import java.nio.ByteBuffer;
import java.util.Locale;
import java.util.OptionalInt;
import java.util.OptionalLong;
import java.util.Random;
import net.minecraft.block.enums.CameraSubmersionType;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gl.GpuSampler;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.state.SkyRenderState;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.world.dimension.DimensionType.Skybox;
import org.joml.Matrix4d;
import org.joml.Matrix4f;
import org.joml.Vector3d;
import org.joml.Vector3f;
import org.joml.Vector4d;
import org.lwjgl.system.MemoryUtil;

import dev.koth.visuals.module.impl.render.SkyModule;
public final class SkyRenderer {
   private static final int NOISE_SIZE = 256;
   private static final int COLOURS = 17;
   private static final int UBO_SIZE = 128 + (39 + (SkyStyle.values().length - 1) * 2) * 16;
   private static final float FADE_SECONDS = 1.6F;
   private static final float TAU = (float) (Math.PI * 2);
   private static final float BREATH_SECONDS = 7.0F;
   private static final Vector3f PLANET = direction(35.0F, 30.0F);
   private static final Vector3f PLANET_RIGHT = new Vector3f(PLANET).cross(0.0F, 1.0F, 0.0F).normalize();
   private static final Vector3f PLANET_UP = new Vector3f(PLANET_RIGHT).cross(PLANET);
   private static final float PLANET_RADIUS = (float)Math.tan(0.15);
   private static final float PLANET_EXTENT = (float)Math.asin(3.5 * Math.sin(0.15)) + 0.01F;
   private static final double PLANET_SPIN = 0.03;
   private static final Vector3f HOLE = direction(215.0F, 40.0F);
   private static final Vector3f HOLE_RIGHT = new Vector3f(HOLE).cross(0.0F, 1.0F, 0.0F).normalize();
   private static final Vector3f HOLE_UP = new Vector3f(HOLE_RIGHT).cross(HOLE);
   private static final float HOLE_SHADOW = 0.036F;
   private static final float HOLE_EINSTEIN = 0.08279999F;
   private static final float HOLE_EXTENT = 0.53999996F;
   private static final double COMET_PERIOD = 210.0;
   private static final double COMET_LIFE = 120.0;
   private static final double SHOWER_PERIOD = 260.0;
   private static final double SHOWER_START = 40.0;
   private static final double SHOWER_LENGTH = 30.0;
   private static final int ZENITH = 0;
   private static final int MID = 1;
   private static final int HORIZON = 2;
   private static final int GLOW = 3;
   private static final int NEBULA_A = 4;
   private static final int NEBULA_B = 5;
   private static final int NEBULA_C = 6;
   private static final int AURORA_A = 7;
   private static final int AURORA_B = 8;
   private static final int PLANET_A = 9;
   private static final int PLANET_B = 10;
   private static final int PLANET_RIM = 11;
   private static final int RING_A = 12;
   private static final int RING_B = 13;
   private static final int STAR = 14;
   private static final int SUN = 15;
   private static final int MOON = 16;
   private static final int CLOUD = 17;
   private static final int LIGHT = 18;
   private static final int VECTORS = 19;
   private static final int NEBULA = 0;
   private static final int STARS = 1;
   private static final int SHOOTING = 2;
   private static final int AURORA = 3;
   private static final int PLANET_VIS = 4;
   private static final int BODIES = 5;
   private static final int LIFE = 6;
   private static final int CLOUDS = 7;
   private static final int DAY = 8;
   private static final int TWILIGHT = 9;
   private static final int HOLE_VIS = 10;
   private static final int COMETS = 11;
   private static final int WORLD = 12;
   private static final int PATTERN = 13;
   private static final int EXPOSURE = 14;
   private static final int AMOUNTS = 15;
   private static final float[] vectorTarget = new float[57];
   private static final float[] vector = new float[57];
   private static final float[] amountTarget = new float[15];
   private static final float[] amount = new float[15];
   private static final SkyStyle[] STYLE_DEFINITIONS = SkyStyle.values();
   private static final float[] styles = new float[STYLE_DEFINITIONS.length - 1];
   private static final SkyTint[] TINTS = new SkyTint[STYLE_DEFINITIONS.length];
   private static SkyPalette tinted;
   private static SkyPalette tintedFrom;
   private static int tintedFor;
   private static boolean overworld;
   private static float sunAngle;
   private static float moonAngle;
   private static float starAngle;
   private static int moonPhase;
   private static float flash;
   private static final Matrix4f projection;
   private static final Matrix4f steadyProjection;
   private static long steadyFrame;
   private static long lastNanos;
   private static double flow;
   private static double morph;
   private static float breath;
   private static float drift;
   private static final Vector3f cometHead;
   private static final Vector3f cometTail;
   private static final Vector3f radiant;
   private static float comet;
   private static float cometLength;
   private static float shower;
   private static float surge;
   private static float fadeLinear;
   private static float fade;
   private static boolean settled;
   private static boolean replaced;
   private static GpuTexture noise;
   private static GpuTextureView noiseView;
   private static GpuTexture space;
   private static GpuTextureView spaceView;
   private static GpuBuffer uniforms;
   private static ByteBuffer staging;
   private static String lastError;
   private static final float[] planetRect;
   private static final float[] holeRect;
   private static boolean timing;
   private static GpuQuery pendingQuery;
   private static double timingMillis;
   private static int timingFrames;
   private static int logFrames;
   private static int drawQuality;
   private static int reportedState;
   private static boolean refusalShown;

   private SkyRenderer() {
   }

   public static void extract(ClientWorld world, SkyRenderState skyRenderState) {
      if (!false) {
         long now = System.nanoTime();
         boolean timed = lastNanos != 0L && now - lastNanos < 500000000L;
         float min = timed ? (float)(now - lastNanos) / 1.0E9F : 0.0F;
         lastNanos = now;
         replaced = false;
         overworld = skyRenderState.skybox == Skybox.OVERWORLD;
         SkyModule skyModule = ModuleManager.SKY;
         float target = skyModule.enabled() ? 1.0F : 0.0F;
         fadeLinear = timed && overworld ? approach(fadeLinear, target, Math.min(min, 0.1F) / 1.6F) : target;
         fade = fadeLinear * fadeLinear * (3.0F - 2.0F * fadeLinear);
         if (!(fade <= 0.0F) && overworld) {
            sunAngle = skyRenderState.sunAngle;
            moonAngle = skyRenderState.moonAngle;
            starAngle = skyRenderState.starAngle;
            moonPhase = skyRenderState.moonPhase.getIndex();
            flash = ((ClientWorldSkyFlashInvoker)world).kothv$skyFlashTime() > 0 ? 1.0F : flash * (float)Math.exp(-min * 7.0);
            min = Math.min(min, 0.1F);
            float speed = MinecraftClient.getInstance().isPaused() ? 0.0F : skyModule.speed.floatValue();
            flow += min * speed;
            morph = morph + min * speed * (0.2F + 0.8F * amount[6]);
            breath = (breath + min * speed * skyModule.breathing.floatValue() * (float) (Math.PI * 2) / 7.0F) % (float) (Math.PI * 2);
            drift = (drift + min * speed * 0.0025F) % (float) (Math.PI * 2);
            float sunCos = (float)Math.cos(sunAngle);
            amountTarget[0] = skyModule.nebula.floatValue();
            amountTarget[1] = skyModule.stars.floatValue();
            amountTarget[2] = skyModule.shootingStars.enabled() ? 1.0F : 0.0F;
            amountTarget[3] = skyModule.aurora.floatValue();
            amountTarget[4] = skyModule.planet.is("Off") ? 0.0F : 1.0F;
            amountTarget[12] = skyModule.planet.is("Giant") ? 0.0F : 1.0F;
            amountTarget[5] = skyModule.sunAndMoon.enabled() ? 1.0F : 0.0F;
            amountTarget[6] = skyModule.liveliness.floatValue();
            amountTarget[7] = skyModule.clouds.enabled() ? 1.0F : 0.0F;
            amountTarget[8] = smoothstep(-0.12F, 0.32F, sunCos) * skyModule.daylight.floatValue();
            amountTarget[9] = (float)Math.exp(-(sunCos / 0.24F) * (sunCos / 0.24F));
            amountTarget[10] = skyModule.singularity.enabled() ? 1.0F : 0.0F;
            amountTarget[11] = skyModule.comets.enabled() ? 1.0F : 0.0F;
            amountTarget[13] = skyModule.intensity.floatValue();
            amountTarget[14] = skyModule.brightness.floatValue();
            float blend = settled ? 1.0F - (float)Math.exp(-min * 3.5) : 1.0F;

            for (int i = 0; i < styles.length; i++) {
               float styleTarget = skyModule.style.index() == i + 1 ? 1.0F : 0.0F;
               styles[i] = styles[i] + (styleTarget - styles[i]) * blend;
               if (Math.abs(styles[i] - styleTarget) < 1.0E-4F) {
                  styles[i] = styleTarget;
               }
            }

            for (int j = 0; j < 15; j++) {
               amount[j] = amount[j] + (amountTarget[j] - amount[j]) * blend;
            }

            for (int k = 0; k < TINTS.length; k++) {
               TINTS[k].follow(skyModule, STYLE_DEFINITIONS[k], blend);
            }

            colourTargets(theme(skyModule), skyModule.brightness.floatValue());

            for (int index = 0; index < vector.length; index++) {
               vector[index] = vector[index] + (vectorTarget[index] - vector[index]) * blend;
            }

            updateComet();
            updateShower();
            surge = smoothstep(0.35F, 0.85F, (float)(Math.sin(flow * 0.029) * Math.sin(flow * 0.0173 + 1.3))) * (0.4F + 0.6F * amount[6]);
            settled = true;
         } else {
            settled = false;
         }
      }
   }

   private static SkyPalette theme(SkyModule skyModule) {
      SkyPalette byName = SkyPalette.byName(skyModule.palette.get());
      if (byName != tintedFrom || TINTS[0].generation() != tintedFor) {
         tintedFrom = byName;
         tintedFor = TINTS[0].generation();
         tinted = byName.in(TINTS[0]);
      }

      return tinted;
   }

   private static void colourTargets(SkyPalette skyPalette, float brightness) {
      float daylight = amount[8];
      mix(0, skyPalette.nightZenith, skyPalette.dayZenith, daylight);
      mix(1, skyPalette.nightMid, skyPalette.dayMid, daylight);
      mix(2, skyPalette.nightHorizon, skyPalette.dayHorizon, daylight);
      mix(3, skyPalette.nightGlow, skyPalette.dayGlow, daylight);
      float twilight = amount[9] * 0.2F;

      for (int i = 0; i < 3; i++) {
         vectorTarget[6 + i] = vectorTarget[6 + i] + (vectorTarget[9 + i] - vectorTarget[6 + i]) * twilight;
      }

      set(4, skyPalette.nebulaA);
      set(5, skyPalette.nebulaB);
      set(6, skyPalette.nebulaC);
      set(7, skyPalette.auroraA);
      set(8, skyPalette.auroraB);
      set(9, skyPalette.planetA);
      set(10, skyPalette.planetB);
      set(11, skyPalette.planetRim);
      set(12, skyPalette.ringA);
      set(13, skyPalette.ringB);
      set(14, skyPalette.star);
      set(15, skyPalette.sun);
      set(16, skyPalette.moon);
      set(17, skyPalette.clouds);
      vectorTarget[54] = skyPalette.lightX;
      vectorTarget[55] = skyPalette.lightY;
      vectorTarget[56] = skyPalette.lightZ;
      float galaxy = galaxyWeight();

      for (int j = 0; j < 3; j++) {
         vectorTarget[6 + j] = vectorTarget[6 + j] * galaxy;
      }

      for (int k = 0; k < styles.length; k++) {
         if (!(styles[k] <= 0.0F)) {
            SkyStyle skyStyle = STYLE_DEFINITIONS[k + 1];
            int nightColor = TINTS[k + 1].carry(skyStyle.nightHorizon);
            int dayColor = TINTS[k + 1].carry(skyStyle.dayHorizon);

            for (int vectorTargetIndex = 0; vectorTargetIndex < 3; vectorTargetIndex++) {
               int shift = 16 - vectorTargetIndex * 8;
               float nightChannel = (nightColor >> shift & 0xFF) / 255.0F;
               float dayChannel = (dayColor >> shift & 0xFF) / 255.0F;
               vectorTarget[6 + vectorTargetIndex] = vectorTarget[6 + vectorTargetIndex] + (nightChannel + (dayChannel - nightChannel) * daylight) * styles[k];
            }
         }
      }

      for (int index = 0; index < 51; index++) {
         vectorTarget[index] = vectorTarget[index] * brightness;
      }
   }

   private static void updateComet() {
      double cycle = Math.floor(flow / 210.0);
      double age = flow - cycle * 210.0;
      if (!(amount[11] <= 0.001F) && !(age > 120.0)) {
         Random random = new Random((long)cycle * 2685821657736338717L + 17L);
         Vector3f head = direction(random.nextFloat() * 360.0F, 25.0F + random.nextFloat() * 30.0F);
         Vector3f side = new Vector3f(head).cross(0.0F, 1.0F, 0.0F).normalize().mul(random.nextBoolean() ? 1.0F : -1.0F);
         Vector3f bend = tangent(head, new Vector3f(side).mul(0.9F).add(0.0F, -0.3F, 0.0F));
         float tilt = (float)Math.toRadians(18.0 + random.nextFloat() * 14.0) * (float)(age / 120.0);
         cometHead.set(head).mul((float)Math.cos(tilt)).add(new Vector3f(bend).mul((float)Math.sin(tilt)));
         Vector3f trail = new Vector3f(head).mul(-((float)Math.sin(tilt))).add(new Vector3f(bend).mul((float)Math.cos(tilt)));
         Vector3f sunward = tangent(cometHead, new Vector3f((float)Math.sin(sunAngle), -((float)Math.cos(sunAngle)), 0.0F));
         cometTail.set(tangent(cometHead, sunward.mul(0.7F).sub(trail.mul(0.3F))));
         cometLength = (float)Math.toRadians(14.0 + random.nextFloat() * 12.0);
         comet = amount[11] * smoothstep(0.0F, 12.0F, (float)age) * (1.0F - smoothstep(105.0F, 120.0F, (float)age));
      } else {
         comet = 0.0F;
      }
   }

   private static void updateShower() {
      double cycle = Math.floor(flow / 260.0);
      float age = (float)(flow - cycle * 260.0 - 40.0);
      if (!(age < 0.0F) && !(age > 30.0)) {
         Random random = new Random((long)cycle * -7046029254386353131L + 3L);
         radiant.set(direction(random.nextFloat() * 360.0F, 35.0F + random.nextFloat() * 35.0F));
         shower = smoothstep(0.0F, 5.0F, age) * (1.0F - smoothstep(24.0F, 30.0F, age));
      } else {
         shower = 0.0F;
      }
   }

   public static void captureProjection(Matrix4f matrix4f) {
      projection.set(matrix4f);
   }

   public static void captureSteadyProjection(Matrix4f matrix4f, Matrix4f projectionMatrix) {
      steadyProjection.set(matrix4f).mul(projectionMatrix);
      steadyFrame = Renderer.get().frame();
   }

   private static Matrix4d viewProjection() {
      boolean useSteady = ModuleManager.SKY.steady.enabled() && steadyFrame == Renderer.get().frame() && !warped();
      return new Matrix4d(useSteady ? steadyProjection : projection).mul(new Matrix4d(RenderSystem.getModelViewMatrix()));
   }

   private static boolean warped() {
      ClientPlayerEntity player = MinecraftClient.getInstance().player;
      return player != null && (player.nauseaIntensity > 0.0F || player.lastNauseaIntensity > 0.0F || player.hasStatusEffect(StatusEffects.NAUSEA));
   }

   private static Matrix4f rays(Matrix4d viewProjection) {
      Matrix4d inverse = viewProjection.invert(new Matrix4d());
      Vector3d origin = ray(inverse, 0.0, 0.0);
      Vector3d right = ray(inverse, 1.0, 0.0).sub(origin);
      Vector3d up = ray(inverse, 0.0, 1.0).sub(origin);
      double scale = 1.0 / origin.length();
      origin.mul(scale);
      right.mul(scale);
      up.mul(scale);
      return new Matrix4f(
         (float)right.x,
         (float)right.y,
         (float)right.z,
         0.0F,
         (float)up.x,
         (float)up.y,
         (float)up.z,
         0.0F,
         (float)origin.x,
         (float)origin.y,
         (float)origin.z,
         0.0F,
         0.0F,
         0.0F,
         0.0F,
         1.0F
      );
   }

   private static Vector3d ray(Matrix4d inverse, double x, double y) {
      Vector4d near = inverse.transform(new Vector4d(x, y, -1.0, 1.0));
      Vector4d far = inverse.transform(new Vector4d(x, y, 1.0, 1.0));
      return new Vector3d(far.x / far.w - near.x / near.w, far.y / far.w - near.y / near.w, far.z / far.w - near.z / near.w);
   }

   private static void rect(Matrix4d matrix4d, Vector3f right, Vector3f up, Vector3f forward, float angle, boolean visible, int width, int height, float[] out) {
      out[0] = out[1] = out[2] = out[3] = 0.0F;
      if (visible) {
         double minX = Double.MAX_VALUE;
         double minY = Double.MAX_VALUE;
         double maxX = -Double.MAX_VALUE;
         double maxY = -Double.MAX_VALUE;
         double cos = Math.cos(angle);
         double sin = Math.sin(angle);
         Vector4d vector4d = new Vector4d();

         for (int i = 0; i < 24; i++) {
            double step = i * Math.PI * 2.0 / 24.0;
            double cosStep = Math.cos(step) * sin;
            double sinStep = Math.sin(step) * sin;
            vector4d.set(
               right.x * cos + up.x * cosStep + forward.x * sinStep,
               right.y * cos + up.y * cosStep + forward.y * sinStep,
               right.z * cos + up.z * cosStep + forward.z * sinStep,
               0.0
            );
            matrix4d.transform(vector4d);
            if (vector4d.w <= 1.0E-6) {
               out[0] = -1.0F;
               out[1] = -1.0F;
               out[2] = 1.0F;
               out[3] = 1.0F;
               return;
            }

            minX = Math.min(minX, vector4d.x / vector4d.w);
            maxX = Math.max(maxX, vector4d.x / vector4d.w);
            minY = Math.min(minY, vector4d.y / vector4d.w);
            maxY = Math.max(maxY, vector4d.y / vector4d.w);
         }

         double padX = (maxX - minX) * 0.04 + 4.0 / width;
         double padY = (maxY - minY) * 0.04 + 4.0 / height;
         minX = Math.max(-1.0, minX - padX);
         minY = Math.max(-1.0, minY - padY);
         maxX = Math.min(1.0, maxX + padX);
         maxY = Math.min(1.0, maxY + padY);
         if (minX < maxX && minY < maxY) {
            out[0] = (float)minX;
            out[1] = (float)minY;
            out[2] = (float)maxX;
            out[3] = (float)maxY;
         }
      }
   }

   public static boolean replaceVanilla() {
      if (false) {
         return false;
      } else {
         if (overworld && settled && fade >= 1.0F && ready()) {
            replaced = draw(1.0F);
         }

         return replaced;
      }
   }

   public static void drawOverVanilla() {
      if (!false) {
         if (overworld && settled && !replaced && fade > 0.0F && fade < 1.0F && ready()) {
            draw(fade);
         }
      }
   }

   public static boolean replaced() {
      return replaced;
   }

   public static float shown() {
      return overworld && settled ? fade : 0.0F;
   }

   public static boolean hideVanillaClouds() {
      return false ? false : overworld && settled && replaced && fade >= 0.998F && galaxyWeight() <= 0.002F;
   }

   private static float galaxyWeight() {
      float weight = 1.0F;

      for (float style : styles) {
         weight -= style;
      }

      return Math.clamp(weight, 0.0F, 1.0F);
   }

   public static int fogColor(ClientWorld world, int color) {
      return settled && !(fade <= 0.0F) && world.getDimension().skybox() == Skybox.OVERWORLD ? blend(color, vector[6], vector[7], vector[8], fade) : color;
   }

   public static int cloudColor(int color) {
      float cloudAmount = amount[7] * fade;
      if (settled && overworld && !(cloudAmount <= 0.0F)) {
         int result = color & 0xFF000000;

         for (int i = 0; i < 3; i++) {
            int shift = 16 - i * 8;
            float channelValue = (color >> shift & 0xFF) / 255.0F * vector[51 + i] * 0.8F + vector[6 + i] * 0.35F;
            result |= channel(color >> shift, channelValue, cloudAmount) << shift;
         }

         return result;
      } else {
         return color;
      }
   }

   private static boolean ready() {
      GpuDevice device = RenderSystem.getDevice();
      int quality = ModuleManager.SKY.quality.index();
      int chosen = -1;

      for (int candidate = quality; candidate >= 0; candidate--) {
         if (device.precompilePipeline(RenderPipelines.sky(candidate)).isValid()
            && device.precompilePipeline(RenderPipelines.skySpace(candidate)).isValid()
            && device.precompilePipeline(RenderPipelines.skyBodies(candidate)).isValid()) {
            chosen = candidate;
            break;
         }
      }

      drawQuality = Math.max(chosen, 0);
      int state = quality * 8 + chosen + 1;
      if (state != reportedState) {
         reportedState = state;
         if (chosen < 0) {
            KothBase.LOGGER
               .error("KOTH sky: this graphics driver refused the sky's shaders at every quality (see the shader errors above); showing vanilla's sky");
            if (!refusalShown) {
               refusalShown = true;
               ToastManager.push("Sky", "Your graphics driver can't draw this sky", "orbit", false);
            }
         } else if (chosen != quality) {
            KothBase.LOGGER
               .warn(
                  "KOTH sky: this graphics driver refused the {} quality shaders; drawing at {} instead",
                  ModuleManager.SKY.quality.modes().get(quality),
                  ModuleManager.SKY.quality.modes().get(chosen)
               );
         }
      }

      return chosen >= 0;
   }

   private static boolean draw(float alpha) {
      try {
         Framebuffer framebuffer = MinecraftClient.getInstance().getFramebuffer();
         GpuTextureView colorAttachmentView = framebuffer.getColorAttachmentView();
         if (colorAttachmentView == null) {
            return false;
         } else {
            if (noiseView == null) {
               initGpu();
            }

            ensureSpace((framebuffer.textureWidth + 1) / 2, (framebuffer.textureHeight + 1) / 2);
            float galaxy = galaxyWeight();
            boolean soft = galaxy > 0.002F && amount[0] + amount[3] > 0.002F;
            int quality = drawQuality;
            Matrix4d matrix4d = viewProjection();
            rect(matrix4d, PLANET, PLANET_RIGHT, PLANET_UP, PLANET_EXTENT, galaxy * amount[4] > 0.002F, framebuffer.textureWidth, framebuffer.textureHeight, planetRect);
            rect(matrix4d, HOLE, HOLE_RIGHT, HOLE_UP, 0.53999996F, galaxy * amount[10] > 0.002F, framebuffer.textureWidth, framebuffer.textureHeight, holeRect);
            boolean bodies = planetRect[2] > planetRect[0] || holeRect[2] > holeRect[0];
            CommandEncoder commandEncoder = RenderSystem.getDevice().createCommandEncoder();
            Matrix4f matrix4f = rays(matrix4d);
            if (logFrames > 0) {
               logFrames--;
               KothBase.LOGGER
                  .info(
                     "KOTH sky camera: centre {} {} {}, right {} {} {}, planet {} {}",
                     new Object[]{
                        matrix4f.m20(),
                        matrix4f.m21(),
                        matrix4f.m22(),
                        matrix4f.m00(),
                        matrix4f.m01(),
                        matrix4f.m02(),
                        (planetRect[0] + planetRect[2]) * 0.5F * framebuffer.textureWidth * 0.5F,
                        (planetRect[1] + planetRect[3]) * 0.5F * framebuffer.textureHeight * 0.5F
                     }
                  );
            }

            writeUniforms(commandEncoder, matrix4f, alpha, framebuffer.textureWidth, framebuffer.textureHeight, soft);
            GpuSampler repeated = RenderSystem.getSamplerCache().getRepeated(FilterMode.LINEAR);
            GpuQuery gpuQuery = timing ? beginTiming(commandEncoder) : null;

            try {
               if (soft) {
                  RenderPass softPass = commandEncoder.createRenderPass(() -> "KOTH sky (soft layers)", spaceView, OptionalInt.empty());

                  try {
                     softPass.setPipeline(RenderPipelines.skySpace(quality));
                     softPass.setUniform("KothSky", uniforms);
                     softPass.bindTexture("NoiseSampler", noiseView, repeated);
                     softPass.draw(0, 3);
                  } catch (Throwable error) {
                     if (softPass != null) {
                        try {
                           softPass.close();
                        } catch (Throwable suppressed) {
                           error.addSuppressed(suppressed);
                        }
                     }

                     throw error;
                  }

                  if (softPass != null) {
                     softPass.close();
                  }
               }

               RenderPass pass = commandEncoder.createRenderPass(() -> "KOTH sky", colorAttachmentView, OptionalInt.empty());

               try {
                  pass.setPipeline(RenderPipelines.sky(quality));
                  RenderSystem.bindDefaultUniforms(pass);
                  pass.setUniform("KothSky", uniforms);
                  pass.bindTexture("NoiseSampler", noiseView, repeated);
                  pass.bindTexture("SpaceSampler", spaceView, RenderSystem.getSamplerCache().get(FilterMode.LINEAR));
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

               if (bodies) {
                  pass = commandEncoder.createRenderPass(() -> "KOTH sky (planet, singularity)", colorAttachmentView, OptionalInt.empty());

                  try {
                     pass.setPipeline(RenderPipelines.skyBodies(quality));
                     pass.setUniform("KothSky", uniforms);
                     pass.bindTexture("NoiseSampler", noiseView, repeated);
                     pass.draw(0, 12);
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
               }
            } finally {
               if (gpuQuery != null) {
                  commandEncoder.timerQueryEnd(gpuQuery);
                  pendingQuery = gpuQuery;
               }
            }

            return true;
         }
      } catch (Throwable error) {
         String errorText = error.toString();
         if (!errorText.equals(lastError)) {
            lastError = errorText;
            KothBase.LOGGER.error("KOTH sky failed, showing vanilla's", error);
         }

         return false;
      }
   }

   public static void setTiming(boolean enabled) {
      timing = enabled;
      timingMillis = 0.0;
      timingFrames = 0;
   }

   public static void logCamera(int frames) {
      logFrames = frames;
   }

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
                  "KOTH sky: {} ms GPU per frame ({} quality, {}x{})",
                  new Object[]{
                     String.format(Locale.ROOT, "%.3f", timingMillis / timingFrames),
                     ModuleManager.SKY.quality.get(),
                     MinecraftClient.getInstance().getFramebuffer().textureWidth,
                     MinecraftClient.getInstance().getFramebuffer().textureHeight
                  }
               );
            timingMillis = 0.0;
            timingFrames = 0;
         }
      }

      return commandEncoder.timerQueryBegin();
   }

   private static void writeUniforms(CommandEncoder commandEncoder, Matrix4f matrix4f, float alpha, int width, int height, boolean soft) {
      Matrix4f starRotation = new Matrix4f().rotationY((float) (-Math.PI / 2)).rotateX(starAngle + drift).transpose();
      boolean submerged = MinecraftClient.getInstance().gameRenderer.getCamera().getSubmersionType() != CameraSubmersionType.NONE;
      float lightX = vector[54];
      float lightY = vector[55];
      float lightZ = vector[56];
      float lightLength = (float)Math.sqrt(lightX * lightX + lightY * lightY + lightZ * lightZ);
      if (lightLength > 1.0E-4F) {
         lightX /= lightLength;
         lightY /= lightLength;
         lightZ /= lightLength;
      }

      Std140Builder putVec = Std140Builder.intoBuffer(staging.clear())
         .putMat4f(matrix4f)
         .putMat4f(starRotation)
         .putVec4(-((float)Math.sin(sunAngle)), (float)Math.cos(sunAngle), 0.0F, amount[5])
         .putVec4(-((float)Math.sin(moonAngle)), (float)Math.cos(moonAngle), 0.0F, moonPhase * (float) (Math.PI * 2) / 8.0F)
         .putVec4(PLANET.x, PLANET.y, PLANET.z, PLANET_RADIUS)
         .putVec4(PLANET_RIGHT.x, PLANET_RIGHT.y, PLANET_RIGHT.z, amount[4] * galaxyWeight())
         .putVec4(PLANET_UP.x, PLANET_UP.y, PLANET_UP.z, (float)(flow * 0.03 % 628.3185482025146))
         .putVec4(lightX, lightY, lightZ, amount[12])
         .putVec4(planetRect[0], planetRect[1], planetRect[2], planetRect[3])
         .putVec4(HOLE.x, HOLE.y, HOLE.z, 0.036F)
         .putVec4(HOLE_RIGHT.x, HOLE_RIGHT.y, HOLE_RIGHT.z, amount[10] * galaxyWeight())
         .putVec4(HOLE_UP.x, HOLE_UP.y, HOLE_UP.z, 0.08279999F)
         .putVec4(holeRect[0], holeRect[1], holeRect[2], holeRect[3])
         .putVec4(cometHead.x, cometHead.y, cometHead.z, comet)
         .putVec4(cometTail.x, cometTail.y, cometTail.z, cometLength)
         .putVec4(radiant.x, radiant.y, radiant.z, shower * amount[2])
         .putVec4((float)flow, (float)morph, breath, amount[2])
         .putVec4(amount[0], amount[1], amount[3], amount[6])
         .putVec4(amount[8], amount[9], 0.0F, flash)
         .putVec4(1.0F / width, 1.0F / height, soft ? 1.0F : 0.0F, alpha)
         .putVec4(submerged ? 1.0F : 0.0F, surge, 0.0F, 0.0F)
         .putVec4(styles[0], styles[1], styles[2], styles[3])
         .putVec4(styles[4], styles[5], styles[6], 0.0F)
         .putVec4(amount[13], amount[14], 0.0F, 0.0F);

      for (int i = 0; i < 17; i++) {
         putVec.putVec4(vector[i * 3], vector[i * 3 + 1], vector[i * 3 + 2], 1.0F);
      }

      for (int i = 1; i < TINTS.length; i++) {
         TINTS[i].write(putVec);
      }

      commandEncoder.writeToBuffer(uniforms.slice(), putVec.get());
   }

   private static void initGpu() {
      GpuDevice device = RenderSystem.getDevice();
      noise = device.createTexture(() -> "KOTH sky noise", 5, TextureFormat.RGBA8, 256, 256, 1, 1);
      NativeImage nativeImage = new NativeImage(256, 256, false);

      try {
         for (int i = 0; i < 256; i++) {
            for (int j = 0; j < 256; j++) {
               int red = lattice(j, i, 0);
               int green = lattice(j + 37, i + 17, 0);
               int blue = lattice(j, i, 1);
               int alpha = lattice(j + 37, i + 17, 1);
               nativeImage.setColorArgb(j, i, alpha << 24 | red << 16 | green << 8 | blue);
            }
         }

         device.createCommandEncoder().writeToTexture(noise, nativeImage);
      } catch (Throwable error) {
         try {
            nativeImage.close();
         } catch (Throwable suppressed) {
            error.addSuppressed(suppressed);
         }

         throw error;
      }

      nativeImage.close();
      noiseView = device.createTextureView(noise);
      uniforms = device.createBuffer(() -> "KOTH sky uniforms", 136, UBO_SIZE);
      staging = MemoryUtil.memAlloc(UBO_SIZE);
   }

   private static void ensureSpace(int width, int height) {
      if (space == null || space.getWidth(0) != width || space.getHeight(0) != height) {
         if (spaceView != null) {
            spaceView.close();
            space.close();
         }

         GpuDevice device = RenderSystem.getDevice();
         space = device.createTexture(() -> "KOTH sky soft layers", 12, TextureFormat.RGBA8, width, height, 1, 1);
         spaceView = device.createTextureView(space);
      }
   }

   private static int lattice(int x, int y, int layer) {
      int hash = (y & 0xFF) * 256 + (x & 0xFF) + layer * 65536 + 24301;
      hash ^= hash >>> 16;
      hash *= 2146121005;
      hash ^= hash >>> 15;
      hash *= -2073254261;
      hash ^= hash >>> 16;
      return hash & 0xFF;
   }

   private static Vector3f direction(float azimuth, float elevation) {
      double azimuthRadians = Math.toRadians(azimuth);
      double elevationRadians = Math.toRadians(elevation);
      return new Vector3f((float)(Math.sin(azimuthRadians) * Math.cos(elevationRadians)), (float)Math.sin(elevationRadians), (float)(-Math.cos(azimuthRadians) * Math.cos(elevationRadians)));
   }

   private static Vector3f tangent(Vector3f normal, Vector3f vector3f) {
      Vector3f orthogonal = new Vector3f(vector3f).sub(new Vector3f(normal).mul(normal.dot(vector3f)));
      float length = orthogonal.length();
      if (length < 1.0E-4F) {
         orthogonal.set(normal).cross(0.0F, 1.0F, 0.0F);
         length = orthogonal.length();
      }

      return orthogonal.div(length);
   }

   private static void set(int index, int color) {
      vectorTarget[index * 3] = (color >> 16 & 0xFF) / 255.0F;
      vectorTarget[index * 3 + 1] = (color >> 8 & 0xFF) / 255.0F;
      vectorTarget[index * 3 + 2] = (color & 0xFF) / 255.0F;
   }

   private static void mix(int index, int from, int to, float daylight) {
      for (int i = 0; i < 3; i++) {
         int shift = 16 - i * 8;
         float fromChannel = (from >> shift & 0xFF) / 255.0F;
         float toChannel = (to >> shift & 0xFF) / 255.0F;
         vectorTarget[index * 3 + i] = fromChannel + (toChannel - fromChannel) * daylight;
      }
   }

   private static int blend(int color, float red, float green, float blue, float fade) {
      return color & 0xFF000000 | channel(color >> 16, red, fade) << 16 | channel(color >> 8, green, fade) << 8 | channel(color, blue, fade);
   }

   private static int channel(int color, float target, float fade) {
      float current = (color & 0xFF) / 255.0F;
      return Math.round(Math.clamp(current + (target - current) * fade, 0.0F, 1.0F) * 255.0F);
   }

   private static float approach(float current, float target, float step) {
      return current < target ? Math.min(target, current + step) : Math.max(target, current - step);
   }

   private static float smoothstep(float lowerEdge, float upperEdge, float x) {
      float edge = Math.clamp((x - lowerEdge) / (upperEdge - lowerEdge), 0.0F, 1.0F);
      return edge * edge * (3.0F - 2.0F * edge);
   }

   static {
      for (int i = 0; i < TINTS.length; i++) {
         TINTS[i] = new SkyTint();
      }

      projection = new Matrix4f();
      steadyProjection = new Matrix4f();
      steadyFrame = Long.MIN_VALUE;
      cometHead = new Vector3f();
      cometTail = new Vector3f();
      radiant = new Vector3f();
      planetRect = new float[4];
      holeRect = new float[4];
      reportedState = Integer.MIN_VALUE;
   }
}
