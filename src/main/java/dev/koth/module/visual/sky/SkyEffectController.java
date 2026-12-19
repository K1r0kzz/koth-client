// Adapted from the KOTH Sky implementation for Fabric 1.21.11.
package dev.koth.module.visual.sky;

import dev.koth.client.*;
import dev.koth.config.*;
import dev.koth.hud.*;
import dev.koth.module.*;
import dev.koth.module.combat.*;
import dev.koth.module.visual.wings.*;
import dev.koth.module.visual.halo.*;
import dev.koth.render.*;
import dev.koth.ui.*;
import dev.koth.ui.screen.*;

import dev.koth.client.KothClient;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.pipeline.CompiledRenderPipeline;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.GpuDevice;
import com.mojang.blaze3d.systems.GpuQuery;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.textures.TextureFormat;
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

public final class SkyEffectController {
   private static final int NOISE_TEXTURE_SIZE = 256;
   private static final float TWO_PI = (float)(Math.PI * 2.0);
   private static final float BREATHING_PERIOD_SECONDS = 7.0F;
   private static final float PLANET_RADIUS_TANGENT = (float)Math.tan(0.15);
   private static final int SKY_UNIFORM_BUFFER_BYTES = 128 + (44 + (SkyAppearancePreset.values().length - 1) * 2) * 16;
   private static final Vector3f PLANET_DIRECTION = directionFromAngles(35.0F, 30.0F);
   private static final Vector3f PLANET_RIGHT_AXIS = new Vector3f(PLANET_DIRECTION).cross(0.0F, 1.0F, 0.0F).normalize();
   private static final Vector3f PLANET_UP_AXIS = new Vector3f(PLANET_RIGHT_AXIS).cross(PLANET_DIRECTION);
   private static final float PLANET_BOUNDS_ANGULAR_RADIUS = (float)Math.asin(3.5 * Math.sin(0.15)) + 0.01F;
   private static final Vector3f SINGULARITY_DIRECTION = directionFromAngles(215.0F, 40.0F);
   private static final Vector3f SINGULARITY_RIGHT_AXIS = new Vector3f(SINGULARITY_DIRECTION).cross(0.0F, 1.0F, 0.0F).normalize();
   private static final Vector3f SINGULARITY_UP_AXIS = new Vector3f(SINGULARITY_RIGHT_AXIS).cross(SINGULARITY_DIRECTION);
   private static final float SINGULARITY_SHADOW_RADIUS = 0.08279999F;
   private static final float[] paletteRgb = new float[57];
   private static final float[] blendedPaletteRgb = new float[57];
   private static final float[] rawSettings = new float[28];
   private static final float[] smoothedSettings = new float[28];
   private static final SkyAppearancePreset[] appearancePresets = SkyAppearancePreset.values();
   private static final float[] presetBlendWeights = new float[appearancePresets.length - 1];
   private static final SkyAppearanceTransition[] appearanceTransitions = new SkyAppearanceTransition[appearancePresets.length];
   private static SkyPresetCatalog blendedPaletteCatalog;
   private static SkyPresetCatalog selectedPaletteCatalog;
   private static int cachedPaletteGeneration;
   private static boolean isOverworldSky;
   private static float sunAngle;
   private static float moonAngle;
   private static float starAngle;
   private static int moonPhaseIndex;
   private static float lightningFlashStrength;
   private static final Matrix4f capturedProjection;
   private static final Matrix4f steadyProjection;
   private static long steadyProjectionFrame = -1;
   private static long projectionFrame;
   private static long lastExtractNanos;
   private static double skyTimeSeconds;
   private static double skyMorphSeconds;
   private static float breathingPhase;
   private static float celestialRotation;
   private static final Vector3f cometDirection;
   private static final Vector3f cometTailDirection;
   private static final Vector3f meteorShowerDirection;
   private static float cometBrightness;
   private static float cometTailAngle;
   private static float meteorShowerStrength;
   private static float auroraSurge;
   private static float enabledBlend;
   private static float skyOpacity;
   private static boolean hasCurrentSky;
   private static boolean vanillaSkyReplaced;
   private static GpuTexture noiseTexture;
   private static GpuTextureView noiseTextureView;
   private static GpuTexture spaceTexture;
   private static GpuTextureView spaceTextureView;
   private static GpuBuffer skyUniformBuffer;
   private static ByteBuffer skyUniformData;
   private static String lastRenderError;
   private static final float[] planetScreenBounds;
   private static final float[] singularityScreenBounds;
   private static boolean gpuTimingEnabled;
   private static GpuQuery pendingGpuQuery;
   private static double accumulatedGpuTimeMillis;
   private static int gpuTimingSampleCount;
   private static int cameraLogFramesRemaining;
   private static int drawnMetricCount;
   private static int otherMetricCount;
   private SkyEffectController() {
   }

   public static void extract(ClientWorld world, SkyRenderState renderState) {

      if (!KothRuntimeModules.nativeEnabled(KothSky.NAME) && !hasCurrentSky) return;
      long nowNanos = System.nanoTime();
      boolean hadRecentUpdate = lastExtractNanos != 0L && nowNanos - lastExtractNanos < 500_000_000L;
      float deltaSeconds = hadRecentUpdate ? (float)(nowNanos - lastExtractNanos) / 1.0E9F : 0.0F;
      lastExtractNanos = nowNanos;
      vanillaSkyReplaced = false;
      isOverworldSky = renderState.skybox == Skybox.OVERWORLD;

      float targetEnabledBlend = KothRuntimeModules.nativeEnabled(KothSky.NAME) ? 1.0F : 0.0F;
      enabledBlend = hadRecentUpdate && isOverworldSky
         ? approach(enabledBlend, targetEnabledBlend, Math.min(deltaSeconds, 0.1F) / 1.6F)
         : targetEnabledBlend;
      skyOpacity = enabledBlend * enabledBlend * (3.0F - 2.0F * enabledBlend);
      if (skyOpacity <= 0.0F || !isOverworldSky) {
         hasCurrentSky = false;
         return;
      }

      sunAngle = renderState.sunAngle;
      moonAngle = renderState.moonAngle;
      starAngle = renderState.starAngle;
      moonPhaseIndex = renderState.moonPhase.getIndex();
      lightningFlashStrength = ((dev.koth.mixin.SkyFlashAccessor) world).koth$getSkyFlash() > 0
         ? 1.0F
         : lightningFlashStrength * (float)Math.exp(-deltaSeconds * 7.0);
      deltaSeconds = Math.min(deltaSeconds, 0.1F);
      float timeSpeed = MinecraftClient.getInstance().isPaused() ? 0.0F : (float) KothRuntimeModules.number(KothSky.NAME, "Animation speed", 1.0, 0.0, 3.0);
      skyTimeSeconds += deltaSeconds * timeSpeed;
      skyMorphSeconds += deltaSeconds * timeSpeed * (0.2F + 0.8F * smoothedSettings[6]);
      breathingPhase = (breathingPhase + deltaSeconds * timeSpeed * (float) KothRuntimeModules.number(KothSky.NAME, "Breathing speed", 1.0, 0.0, 3.0) * (float)(Math.PI * 2) / 7.0F)
         % (float)(Math.PI * 2);
      celestialRotation = (celestialRotation + deltaSeconds * timeSpeed * 0.0025F) % (float)(Math.PI * 2);

      float sunHeight = (float)Math.cos(sunAngle);
      rawSettings[0] = (float) KothRuntimeModules.number(KothSky.NAME, "Nebula", 0.8, 0.0, 1.0);
      rawSettings[1] = (float) KothRuntimeModules.number(KothSky.NAME, "Stars", 0.75, 0.0, 1.0);
      rawSettings[2] = KothRuntimeModules.flag(KothSky.NAME, "Shooting stars", true) ? 1.0F : 0.0F;
      rawSettings[3] = (float) KothRuntimeModules.number(KothSky.NAME, "Aurora", 0.55, 0.0, 1.0);
      rawSettings[4] = KothRuntimeModules.choice(KothSky.NAME, "Planet", "World").equals("Off") ? 0.0F : 1.0F;
      rawSettings[12] = KothRuntimeModules.choice(KothSky.NAME, "Planet", "World").equals("Giant") ? 0.0F : 1.0F;
      rawSettings[5] = KothRuntimeModules.flag(KothSky.NAME, "Sun & moon", true) ? 1.0F : 0.0F;
      rawSettings[6] = (float) KothRuntimeModules.number(KothSky.NAME, "Liveliness", 0.6, 0.0, 1.0);
      rawSettings[7] = KothRuntimeModules.flag(KothSky.NAME, "Tint clouds", true) ? 1.0F : 0.0F;
      rawSettings[8] = smoothstep(-0.12F, 0.32F, sunHeight) * (float) KothRuntimeModules.number(KothSky.NAME, "Daylight", 0.6, 0.0, 1.0);
      rawSettings[9] = (float)Math.exp(-(sunHeight / 0.24F) * (sunHeight / 0.24F));
      rawSettings[10] = KothRuntimeModules.flag(KothSky.NAME, "Singularity", true) ? 1.0F : 0.0F;
      rawSettings[11] = KothRuntimeModules.flag(KothSky.NAME, "Comets", true) ? 1.0F : 0.0F;
      rawSettings[13] = (float) KothRuntimeModules.number(KothSky.NAME, "Pattern intensity", 0.8, 0.0, 1.0);
      rawSettings[14] = (float) KothRuntimeModules.number(KothSky.NAME, "Brightness", 1.0, 0.5, 1.5);

      rawSettings[15] = (float) KothRuntimeModules.number(KothSky.NAME, "Black hole count", 6.0, 3.0, 9.0);
      rawSettings[16] = (float) KothRuntimeModules.number(KothSky.NAME, "Pull", 0.5, 0.0, 1.0);
      rawSettings[17] = (float) KothRuntimeModules.number(KothSky.NAME, "Glass", 0.25, 0.0, 1.0);
      rawSettings[18] = (float) KothRuntimeModules.number(KothSky.NAME, "Softness", 0.35, 0.0, 1.0);
      Colorway colorway = KothSky.colorway();
      writeColour(19, colorway.main());
      writeColour(22, colorway.second());
      writeColour(25, colorway.light());

      float settingsBlend = hasCurrentSky ? 1.0F - (float)Math.exp(-deltaSeconds * 3.5F) : 1.0F;
      for (int styleIndex = 0; styleIndex < presetBlendWeights.length; styleIndex++) {
         float targetWeight = KothSky.index("Sky style", KothRuntimeModules.choice(KothSky.NAME, "Sky style", "Galaxy")) == styleIndex + 1 ? 1.0F : 0.0F;
         presetBlendWeights[styleIndex] += (targetWeight - presetBlendWeights[styleIndex]) * settingsBlend;
         if (Math.abs(presetBlendWeights[styleIndex] - targetWeight) < 1.0E-4F) {
            presetBlendWeights[styleIndex] = targetWeight;
         }
      }

      for (int settingIndex = 0; settingIndex < smoothedSettings.length; settingIndex++) {
         smoothedSettings[settingIndex] += (rawSettings[settingIndex] - smoothedSettings[settingIndex]) * settingsBlend;
      }
      for (int presetIndex = 0; presetIndex < appearanceTransitions.length; presetIndex++) {
         appearanceTransitions[presetIndex].follow( appearancePresets[presetIndex], settingsBlend);
      }

      updateSkyPaletteColors(currentSkyPalette(), (float) KothRuntimeModules.number(KothSky.NAME, "Brightness", 1.0, 0.5, 1.5));
      for (int colorIndex = 0; colorIndex < blendedPaletteRgb.length; colorIndex++) {
         blendedPaletteRgb[colorIndex] += (paletteRgb[colorIndex] - blendedPaletteRgb[colorIndex]) * settingsBlend;
      }

      updateComet();
      updateMeteorShower();
      auroraSurge = smoothstep(0.35F, 0.85F,
         (float)(Math.sin(skyTimeSeconds * 0.029) * Math.sin(skyTimeSeconds * 0.0173 + 1.3)))
         * (0.4F + 0.6F * smoothedSettings[6]);
      hasCurrentSky = true;
   }
   private static SkyPresetCatalog currentSkyPalette() {
      SkyPresetCatalog selectedPalette = SkyPresetCatalog.byName(KothRuntimeModules.choice(KothSky.NAME, "Palette", "KOTH"));
      int transitionGeneration = appearanceTransitions[0].generation();
      if (selectedPalette != selectedPaletteCatalog || transitionGeneration != cachedPaletteGeneration) {
         selectedPaletteCatalog = selectedPalette;
         cachedPaletteGeneration = transitionGeneration;
         blendedPaletteCatalog = selectedPalette.withAppearanceTransition(appearanceTransitions[0]);
      }
      return blendedPaletteCatalog;
   }
   private static void updateSkyPaletteColors(SkyPresetCatalog palette, float brightness) {
      float daylight = smoothedSettings[8];
      blendPaletteColor(0, palette.paletteColor0, palette.customColor0, daylight);
      blendPaletteColor(1, palette.paletteColor1, palette.customColor1, daylight);
      blendPaletteColor(2, palette.paletteColor2, palette.customColor2, daylight);
      blendPaletteColor(3, palette.paletteColor3, palette.customColor3, daylight);

      float twilightBlend = smoothedSettings[9] * 0.2F;
      for (int channel = 0; channel < 3; channel++) {
         int horizonOffset = 6 + channel;
         int glowOffset = 9 + channel;
         paletteRgb[horizonOffset] += (paletteRgb[glowOffset] - paletteRgb[horizonOffset]) * twilightBlend;
      }

      writePaletteColor(4, palette.paletteColor4);
      writePaletteColor(5, palette.paletteColor5);
      writePaletteColor(6, palette.paletteColor6);
      writePaletteColor(7, palette.paletteColor7);
      writePaletteColor(8, palette.paletteColor8);
      writePaletteColor(9, palette.paletteColor9);
      writePaletteColor(10, palette.paletteColor10);
      writePaletteColor(11, palette.paletteColor11);
      writePaletteColor(12, palette.paletteColor12);
      writePaletteColor(13, palette.paletteColor13);
      writePaletteColor(14, palette.paletteColor14);
      writePaletteColor(15, palette.paletteColor15);
      writePaletteColor(16, palette.paletteColor16);
      writePaletteColor(17, palette.paletteColor17);
      paletteRgb[54] = palette.sunDirectionX;
      paletteRgb[55] = palette.sunDirectionY;
      paletteRgb[56] = palette.sunDirectionZ;

      float galaxyPaletteWeight = remainingStyleOpacity();
      for (int channel = 0; channel < 3; channel++) {
         paletteRgb[6 + channel] *= galaxyPaletteWeight;
      }

      for (int presetIndex = 0; presetIndex < presetBlendWeights.length; presetIndex++) {
         float presetWeight = presetBlendWeights[presetIndex];
         if (presetWeight <= 0.0F) {
            continue;
         }

         SkyAppearancePreset preset = appearancePresets[presetIndex + 1];
         int firstPresetColor = appearanceTransitions[presetIndex + 1].carry(KothSky.horizon(preset, false));
         int secondPresetColor = appearanceTransitions[presetIndex + 1].carry(KothSky.horizon(preset, true));
         for (int channel = 0; channel < 3; channel++) {
            int shift = 16 - channel * 8;
            float firstChannel = (firstPresetColor >> shift & 0xFF) / 255.0F;
            float secondChannel = (secondPresetColor >> shift & 0xFF) / 255.0F;
            paletteRgb[6 + channel] += (firstChannel + (secondChannel - firstChannel) * daylight) * presetWeight;
         }
      }

      for (int colorChannel = 0; colorChannel < 51; colorChannel++) {
         paletteRgb[colorChannel] *= brightness;
      }
   }
   private static void updateComet() {
      double cycleIndex = Math.floor(skyTimeSeconds / 210.0);
      double cycleProgress = skyTimeSeconds - cycleIndex * 210.0;
      if (smoothedSettings[11] <= 0.001F || cycleProgress > 120.0) {
         cometBrightness = 0.0F;
         return;
      }

      Random random = new Random((long)cycleIndex * 2685821657736338717L + 17L);
      Vector3f startDirection = directionFromAngles(random.nextFloat() * 360.0F, 25.0F + random.nextFloat() * 30.0F);
      Vector3f transverse = new Vector3f(startDirection).cross(0.0F, 1.0F, 0.0F).normalize()
         .mul(random.nextBoolean() ? 1.0F : -1.0F);
      Vector3f endDirection = perpendicularTo(startDirection, new Vector3f(transverse).mul(0.9F).add(0.0F, -0.3F, 0.0F));
      float arcProgress = (float)Math.toRadians(18.0 + random.nextFloat() * 14.0) * (float)(cycleProgress / 120.0);
      cometDirection.set(startDirection).mul((float)Math.cos(arcProgress))
         .add(new Vector3f(endDirection).mul((float)Math.sin(arcProgress)));
      Vector3f tangent = new Vector3f(startDirection).mul(-((float)Math.sin(arcProgress)))
         .add(new Vector3f(endDirection).mul((float)Math.cos(arcProgress)));
      Vector3f sunPlane = perpendicularTo(
         cometDirection, new Vector3f((float)Math.sin(sunAngle), -((float)Math.cos(sunAngle)), 0.0F)
      );
      cometTailDirection.set(perpendicularTo(cometDirection, sunPlane.mul(0.7F).sub(tangent.mul(0.3F))));
      cometTailAngle = (float)Math.toRadians(14.0 + random.nextFloat() * 12.0);
      cometBrightness = smoothedSettings[11] * smoothstep(0.0F, 12.0F, (float)cycleProgress)
         * (1.0F - smoothstep(105.0F, 120.0F, (float)cycleProgress));
   }
   private static void updateMeteorShower() {
      double cycleIndex = Math.floor(skyTimeSeconds / 260.0);
      float activeSeconds = (float)(skyTimeSeconds - cycleIndex * 260.0 - 40.0);
      if (activeSeconds < 0.0F || activeSeconds > 30.0F) {
         meteorShowerStrength = 0.0F;
         return;
      }

      Random random = new Random((long)cycleIndex * -7046029254386353131L + 3L);
      meteorShowerDirection.set(directionFromAngles(random.nextFloat() * 360.0F, 35.0F + random.nextFloat() * 35.0F));
      meteorShowerStrength = smoothstep(0.0F, 5.0F, activeSeconds) * (1.0F - smoothstep(24.0F, 30.0F, activeSeconds));
   }
   public static void captureProjection(Matrix4f projection) {
      capturedProjection.set(projection);
      projectionFrame++;
   }

   public static void captureSteadyProjection(Matrix4f worldProjection, Matrix4f steadyProjectionTransform) {
      steadyProjection.set(worldProjection).mul(steadyProjectionTransform);
      steadyProjectionFrame = projectionFrame + 1;
   }

   private static Matrix4d computeSkyRayTransform() {
      boolean useSteadyProjection = KothRuntimeModules.flag(KothSky.NAME, "Steady sky", true)
         && steadyProjectionFrame == projectionFrame
         && !cameraHasNausea();
      Matrix4d capturedView = new Matrix4d(useSteadyProjection ? steadyProjection : capturedProjection);
      return capturedView.mul(new Matrix4d(RenderSystem.getModelViewMatrix()));
   }
   private static boolean cameraHasNausea() {
      ClientPlayerEntity player = MinecraftClient.getInstance().player;
      return player != null
         && (player.nauseaIntensity > 0.0F || player.lastNauseaIntensity > 0.0F || player.hasStatusEffect(StatusEffects.NAUSEA));
   }
   private static Matrix4f computeSkyRayMatrix(Matrix4d worldToClipTransform) {
      Matrix4d clipToWorld = worldToClipTransform.invert(new Matrix4d());
      Vector3d centerRay = unprojectRayDirection(clipToWorld, 0.0, 0.0);
      Vector3d horizontalRay = unprojectRayDirection(clipToWorld, 1.0, 0.0).sub(centerRay);
      Vector3d verticalRay = unprojectRayDirection(clipToWorld, 0.0, 1.0).sub(centerRay);
      double normalizeScale = 1.0 / centerRay.length();
      centerRay.mul(normalizeScale);
      horizontalRay.mul(normalizeScale);
      verticalRay.mul(normalizeScale);
      return new Matrix4f(
         (float)horizontalRay.x, (float)horizontalRay.y, (float)horizontalRay.z, 0.0F,
         (float)verticalRay.x, (float)verticalRay.y, (float)verticalRay.z, 0.0F,
         (float)centerRay.x, (float)centerRay.y, (float)centerRay.z, 0.0F,
         0.0F, 0.0F, 0.0F, 1.0F
      );
   }
   private static Vector3d unprojectRayDirection(Matrix4d clipToWorld, double screenX, double screenY) {
      Vector4d nearPoint = clipToWorld.transform(new Vector4d(screenX, screenY, -1.0, 1.0));
      Vector4d farPoint = clipToWorld.transform(new Vector4d(screenX, screenY, 1.0, 1.0));
      return new Vector3d(
         farPoint.x / farPoint.w - nearPoint.x / nearPoint.w,
         farPoint.y / farPoint.w - nearPoint.y / nearPoint.w,
         farPoint.z / farPoint.w - nearPoint.z / nearPoint.w
      );
   }
   private static void computeCelestialScreenBounds(
      Matrix4d worldToClip,
      Vector3f celestialDirection,
      Vector3f rightAxis,
      Vector3f upAxis,
      float angularRadius,
      boolean visible,
      int viewportWidth,
      int viewportHeight,
      float[] screenBounds
   ) {
      screenBounds[0] = screenBounds[1] = screenBounds[2] = screenBounds[3] = 0.0F;
      if (!visible) {
         return;
      }

      double minX = Double.MAX_VALUE;
      double minY = Double.MAX_VALUE;
      double maxX = -Double.MAX_VALUE;
      double maxY = -Double.MAX_VALUE;
      double cosRadius = Math.cos(angularRadius);
      double sinRadius = Math.sin(angularRadius);
      Vector4d clipPosition = new Vector4d();
      for (int segment = 0; segment < 24; segment++) {
         double angle = segment * Math.PI * 2.0 / 24.0;
         double rightOffset = Math.cos(angle) * sinRadius;
         double upOffset = Math.sin(angle) * sinRadius;
         clipPosition.set(
            celestialDirection.x * cosRadius + rightAxis.x * rightOffset + upAxis.x * upOffset,
            celestialDirection.y * cosRadius + rightAxis.y * rightOffset + upAxis.y * upOffset,
            celestialDirection.z * cosRadius + rightAxis.z * rightOffset + upAxis.z * upOffset,
            0.0
         );
         worldToClip.transform(clipPosition);
         if (clipPosition.w <= 1.0E-6) {
            screenBounds[0] = -1.0F;
            screenBounds[1] = -1.0F;
            screenBounds[2] = 1.0F;
            screenBounds[3] = 1.0F;
            return;
         }

         minX = Math.min(minX, clipPosition.x / clipPosition.w);
         maxX = Math.max(maxX, clipPosition.x / clipPosition.w);
         minY = Math.min(minY, clipPosition.y / clipPosition.w);
         maxY = Math.max(maxY, clipPosition.y / clipPosition.w);
      }

      double horizontalPadding = (maxX - minX) * 0.04 + 4.0 / viewportWidth;
      double verticalPadding = (maxY - minY) * 0.04 + 4.0 / viewportHeight;
      double left = Math.max(-1.0, minX - horizontalPadding);
      double bottom = Math.max(-1.0, minY - verticalPadding);
      double right = Math.min(1.0, maxX + horizontalPadding);
      double top = Math.min(1.0, maxY + verticalPadding);
      if (left < right && bottom < top) {
         screenBounds[0] = (float)left;
         screenBounds[1] = (float)bottom;
         screenBounds[2] = (float)right;
         screenBounds[3] = (float)top;
      }
   }
   public static boolean replaceVanilla() {
      if (isOverworldSky && hasCurrentSky && skyOpacity >= 1.0F && areSkyPipelinesReady()) {
         vanillaSkyReplaced = renderCustomSky(1.0F);
      }
      return vanillaSkyReplaced;
   }
   public static void drawOverVanilla() {
      if (isOverworldSky && hasCurrentSky && !vanillaSkyReplaced
         && skyOpacity > 0.0F && skyOpacity < 1.0F && areSkyPipelinesReady()) {
         renderCustomSky(skyOpacity);
      }
   }
   public static boolean replaced() {
      return vanillaSkyReplaced;
   }

   public static float shown() {
      return isOverworldSky && hasCurrentSky ? skyOpacity : 0.0F;
   }

   public static boolean hideVanillaClouds() {
      return isOverworldSky && hasCurrentSky && vanillaSkyReplaced
         && skyOpacity >= 0.998F && remainingStyleOpacity() <= 0.002F;
   }

   private static float remainingStyleOpacity() {
      float opacity = 1.0F;
      for (float styleWeight : presetBlendWeights) {
         opacity -= styleWeight;
      }
      return Math.clamp(opacity, 0.0F, 1.0F);
   }
   public static int fogColor(ClientWorld world, int vanillaColor) {
      if (hasCurrentSky && skyOpacity > 0.0F && world.getDimension().skybox() == Skybox.OVERWORLD) {
         return blendRgb(vanillaColor, blendedPaletteRgb[6], blendedPaletteRgb[7], blendedPaletteRgb[8], skyOpacity);
      }
      return vanillaColor;
   }

   public static int cloudColor(int vanillaColor) {
      float cloudBlend = smoothedSettings[7] * skyOpacity;
      if (!hasCurrentSky || !isOverworldSky || cloudBlend <= 0.0F) {
         return vanillaColor;
      }

      int result = vanillaColor & 0xFF000000;
      for (int channel = 0; channel < 3; channel++) {
         int shift = 16 - channel * 8;
         float original = (vanillaColor >> shift & 0xFF) / 255.0F;
         float target = original * blendedPaletteRgb[51 + channel] * 0.8F + blendedPaletteRgb[6 + channel] * 0.35F;
         result |= blendChannel(vanillaColor >> shift, target, cloudBlend) << shift;
      }
      return result;
   }
   private static boolean areSkyPipelinesReady() {
      GpuDevice device = RenderSystem.getDevice();
      int quality = KothSky.index("Quality", KothRuntimeModules.choice(KothSky.NAME, "Quality", "High"));
      return device.precompilePipeline(KothSkyPipelines.sky(quality)).isValid()
         && device.precompilePipeline(KothSkyPipelines.skySpace(quality)).isValid()
         && device.precompilePipeline(KothSkyPipelines.skyBodies(quality)).isValid();
   }
   // $VF: Could not verify finally blocks. A semaphore variable has been added to preserve control flow.
   // Please report this to the Vineflower issue tracker, at https://github.com/Vineflower/vineflower/issues with a copy of the class file (if you have the rights to distribute it!)
   private static boolean renderCustomSky(float opacity) {
      try {
         Framebuffer framebuffer = MinecraftClient.getInstance().getFramebuffer();
         GpuTextureView colorAttachment = framebuffer.getColorAttachmentView();
         if (colorAttachment == null) {
            return false;
         }

         if (noiseTextureView == null) {
            createNoiseResources();
         }
         resizeSpaceTexture((framebuffer.textureWidth + 1) / 2, (framebuffer.textureHeight + 1) / 2);

         float galaxyWeight = remainingStyleOpacity();
         boolean drawSpaceLayers = galaxyWeight > 0.002F && smoothedSettings[0] + smoothedSettings[3] > 0.002F;
         int quality = KothSky.index("Quality", KothRuntimeModules.choice(KothSky.NAME, "Quality", "High"));
         Matrix4d worldToClip = computeSkyRayTransform();
         boolean planetVisible = galaxyWeight * smoothedSettings[4] > 0.002F;
         computeCelestialScreenBounds(
            worldToClip, PLANET_DIRECTION, PLANET_RIGHT_AXIS, PLANET_UP_AXIS,
            PLANET_BOUNDS_ANGULAR_RADIUS, planetVisible, framebuffer.textureWidth, framebuffer.textureHeight, planetScreenBounds
         );
         boolean singularityVisible = galaxyWeight * smoothedSettings[10] > 0.002F;
         computeCelestialScreenBounds(
            worldToClip, SINGULARITY_DIRECTION, SINGULARITY_RIGHT_AXIS, SINGULARITY_UP_AXIS,
            SINGULARITY_SHADOW_RADIUS, singularityVisible, framebuffer.textureWidth, framebuffer.textureHeight, singularityScreenBounds
         );
         boolean drawCelestialBodies = planetScreenBounds[2] > planetScreenBounds[0]
            || singularityScreenBounds[2] > singularityScreenBounds[0];

         CommandEncoder commandEncoder = RenderSystem.getDevice().createCommandEncoder();
         Matrix4f skyRayMatrix = computeSkyRayMatrix(worldToClip);
         if (cameraLogFramesRemaining > 0) {
            cameraLogFramesRemaining--;
            KothSky.LOGGER.info(
               "KOTH sky camera: centre {} {} {}, right {} {} {}, planet {} {}",
               skyRayMatrix.m20(), skyRayMatrix.m21(), skyRayMatrix.m22(),
               skyRayMatrix.m00(), skyRayMatrix.m01(), skyRayMatrix.m02(),
               (planetScreenBounds[0] + planetScreenBounds[2]) * 0.5F * framebuffer.textureWidth * 0.5F,
               (planetScreenBounds[1] + planetScreenBounds[3]) * 0.5F * framebuffer.textureHeight * 0.5F
            );
         }

         writeSkyUniforms(commandEncoder, skyRayMatrix, opacity, framebuffer.textureWidth, framebuffer.textureHeight, drawSpaceLayers);
         GpuSampler sampler = RenderSystem.getSamplerCache().getRepeated(FilterMode.LINEAR);
         GpuQuery query = gpuTimingEnabled ? beginGpuTimingQuery(commandEncoder) : null;
         try {
            if (drawSpaceLayers) {
               try (RenderPass renderPass = commandEncoder.createRenderPass(
                  () -> "KOTH sky (soft layers)", spaceTextureView, OptionalInt.empty()
               )) {
                  renderPass.setPipeline(KothSkyPipelines.skySpace(quality));
                  renderPass.setUniform("SkyParams", skyUniformBuffer);
                  renderPass.bindTexture("NoiseSampler", noiseTextureView, sampler);
                  renderPass.draw(0, 3);

               }
            }

            try (RenderPass renderPass = commandEncoder.createRenderPass(
               () -> "KOTH sky", colorAttachment, OptionalInt.empty()
            )) {
               renderPass.setPipeline(KothSkyPipelines.sky(quality));
               RenderSystem.bindDefaultUniforms(renderPass);
               renderPass.setUniform("SkyParams", skyUniformBuffer);
               renderPass.bindTexture("NoiseSampler", noiseTextureView, sampler);
               renderPass.bindTexture("SpaceSampler", spaceTextureView, RenderSystem.getSamplerCache().get(FilterMode.LINEAR));
               renderPass.draw(0, 3);

            }

            if (drawCelestialBodies) {
               try (RenderPass renderPass = commandEncoder.createRenderPass(
                  () -> "KOTH sky (planet, singularity)", colorAttachment, OptionalInt.empty()
               )) {
                  renderPass.setPipeline(KothSkyPipelines.skyBodies(quality));
                  renderPass.setUniform("SkyParams", skyUniformBuffer);
                  renderPass.bindTexture("NoiseSampler", noiseTextureView, sampler);
                  renderPass.draw(0, 12);

               }
            }
         } finally {
            if (query != null) {
               commandEncoder.timerQueryEnd(query);
               pendingGpuQuery = query;
            }
         }

         return true;
      } catch (Throwable failure) {

         String errorMessage = failure.toString();
         if (!errorMessage.equals(lastRenderError)) {
            lastRenderError = errorMessage;
            KothSky.LOGGER.error("KOTH sky failed, showing vanilla's", failure);
         }
         return false;
      }
   }
   public static void setTiming(boolean enabled) {
      gpuTimingEnabled = enabled;
      accumulatedGpuTimeMillis = 0.0;
      gpuTimingSampleCount = 0;
   }

   public static void logCamera(int frameCount) {
      cameraLogFramesRemaining = frameCount;
   }

   private static GpuQuery beginGpuTimingQuery(CommandEncoder commandEncoder) {
      if (pendingGpuQuery != null) {
         OptionalLong elapsedNanos = pendingGpuQuery.getValue();
         if (elapsedNanos.isEmpty()) {
            return null;
         }

         pendingGpuQuery.close();
         pendingGpuQuery = null;
         accumulatedGpuTimeMillis += elapsedNanos.getAsLong() / 1_000_000.0;
         if (++gpuTimingSampleCount == 240) {
            Framebuffer framebuffer = MinecraftClient.getInstance().getFramebuffer();
            KothSky.LOGGER.info(
               "KOTH sky: {} ms GPU per frame ({} quality, {}x{})",
               String.format(Locale.ROOT, "%.3f", accumulatedGpuTimeMillis / gpuTimingSampleCount),
               KothRuntimeModules.choice(KothSky.NAME, "Quality", "High"), framebuffer.textureWidth, framebuffer.textureHeight
            );
            accumulatedGpuTimeMillis = 0.0;
            gpuTimingSampleCount = 0;
         }
      }
      return commandEncoder.timerQueryBegin();
   }

   private static void writeSkyUniforms(
      CommandEncoder commandEncoder, Matrix4f skyRayMatrix, float opacity, int viewportWidth, int viewportHeight, boolean drawSpaceLayers
   ) {
      Matrix4f celestialMatrix = new Matrix4f()
         .rotationY((float)(-Math.PI / 2.0))
         .rotateX(starAngle + celestialRotation)
         .transpose();
      boolean underwater = MinecraftClient.getInstance().gameRenderer.getCamera().getSubmersionType() != CameraSubmersionType.NONE;
      float planetLightX = blendedPaletteRgb[54];
      float planetLightY = blendedPaletteRgb[55];
      float planetLightZ = blendedPaletteRgb[56];
      float planetLightLength = (float)Math.sqrt(planetLightX * planetLightX + planetLightY * planetLightY + planetLightZ * planetLightZ);
      if (planetLightLength > 1.0E-4F) {
         planetLightX /= planetLightLength;
         planetLightY /= planetLightLength;
         planetLightZ /= planetLightLength;
      }

      Std140Builder uniformData = Std140Builder.intoBuffer(skyUniformData.clear())
         .putMat4f(skyRayMatrix)
         .putMat4f(celestialMatrix)
         .putVec4(-((float)Math.sin(sunAngle)), (float)Math.cos(sunAngle), 0.0F, smoothedSettings[5])
         .putVec4(-((float)Math.sin(moonAngle)), (float)Math.cos(moonAngle), 0.0F, moonPhaseIndex * (float)(Math.PI * 2.0) / 8.0F)
         .putVec4(PLANET_DIRECTION.x, PLANET_DIRECTION.y, PLANET_DIRECTION.z, PLANET_RADIUS_TANGENT)
         .putVec4(PLANET_RIGHT_AXIS.x, PLANET_RIGHT_AXIS.y, PLANET_RIGHT_AXIS.z, smoothedSettings[4] * remainingStyleOpacity())
         .putVec4(PLANET_UP_AXIS.x, PLANET_UP_AXIS.y, PLANET_UP_AXIS.z, (float)(skyTimeSeconds * 0.03 % 628.3185482025146))
         .putVec4(planetLightX, planetLightY, planetLightZ, smoothedSettings[12])
         .putVec4(planetScreenBounds[0], planetScreenBounds[1], planetScreenBounds[2], planetScreenBounds[3])
         .putVec4(SINGULARITY_DIRECTION.x, SINGULARITY_DIRECTION.y, SINGULARITY_DIRECTION.z, 0.036F)
         .putVec4(SINGULARITY_RIGHT_AXIS.x, SINGULARITY_RIGHT_AXIS.y, SINGULARITY_RIGHT_AXIS.z, smoothedSettings[10] * remainingStyleOpacity())
         .putVec4(SINGULARITY_UP_AXIS.x, SINGULARITY_UP_AXIS.y, SINGULARITY_UP_AXIS.z, 0.08279999F)
         .putVec4(singularityScreenBounds[0], singularityScreenBounds[1], singularityScreenBounds[2], singularityScreenBounds[3])
         .putVec4(cometDirection.x, cometDirection.y, cometDirection.z, cometBrightness)
         .putVec4(cometTailDirection.x, cometTailDirection.y, cometTailDirection.z, cometTailAngle)
         .putVec4(meteorShowerDirection.x, meteorShowerDirection.y, meteorShowerDirection.z, meteorShowerStrength * smoothedSettings[2])
         .putVec4((float)skyTimeSeconds, (float)skyMorphSeconds, breathingPhase, smoothedSettings[2])
         .putVec4(smoothedSettings[0], smoothedSettings[1], smoothedSettings[3], smoothedSettings[6])
         .putVec4(smoothedSettings[8], smoothedSettings[9], 0.0F, lightningFlashStrength)
         .putVec4(1.0F / viewportWidth, 1.0F / viewportHeight, drawSpaceLayers ? 1.0F : 0.0F, opacity)
         .putVec4(underwater ? 1.0F : 0.0F, auroraSurge, 0.0F, 0.0F)
         .putVec4(presetBlendWeights[0], presetBlendWeights[1], presetBlendWeights[2], presetBlendWeights[3])
         .putVec4(presetBlendWeights[4], presetBlendWeights[5], presetBlendWeights[6], presetBlendWeights[7])
         .putVec4(smoothedSettings[13], smoothedSettings[14], 0.0F, 0.0F)
         .putVec4(presetBlendWeights[8], presetBlendWeights[9], presetBlendWeights[10], presetBlendWeights[11])
         .putVec4(smoothedSettings[15], smoothedSettings[16], smoothedSettings[17], smoothedSettings[18])
         .putVec4(smoothedSettings[19], smoothedSettings[20], smoothedSettings[21], 1.0F)
         .putVec4(smoothedSettings[22], smoothedSettings[23], smoothedSettings[24], 1.0F)
         .putVec4(smoothedSettings[25], smoothedSettings[26], smoothedSettings[27], 1.0F);

      for (int paletteColorIndex = 0; paletteColorIndex < 17; paletteColorIndex++) {
         int colorOffset = paletteColorIndex * 3;
         uniformData.putVec4(
            blendedPaletteRgb[colorOffset], blendedPaletteRgb[colorOffset + 1], blendedPaletteRgb[colorOffset + 2], 1.0F
         );
      }
      for (int presetIndex = 1; presetIndex < appearanceTransitions.length; presetIndex++) {
         appearanceTransitions[presetIndex].write(uniformData);
      }
      commandEncoder.writeToBuffer(skyUniformBuffer.slice(), uniformData.get());
   }

   private static void createNoiseResources() {
      GpuDevice device = RenderSystem.getDevice();
      noiseTexture = device.createTexture(
         () -> "KOTH sky noise", 5, TextureFormat.RGBA8, NOISE_TEXTURE_SIZE, NOISE_TEXTURE_SIZE, 1, 1
      );

      try (NativeImage image = new NativeImage(NOISE_TEXTURE_SIZE, NOISE_TEXTURE_SIZE, false)) {
         for (int y = 0; y < NOISE_TEXTURE_SIZE; y++) {
            for (int x = 0; x < NOISE_TEXTURE_SIZE; x++) {
               int red = noiseByte(x, y, 0);
               int green = noiseByte(x + 37, y + 17, 0);
               int blue = noiseByte(x, y, 1);
               int alpha = noiseByte(x + 37, y + 17, 1);
               image.setColorArgb(x, y, alpha << 24 | red << 16 | green << 8 | blue);
            }
         }
         device.createCommandEncoder().writeToTexture(noiseTexture, image);
      }

      noiseTextureView = device.createTextureView(noiseTexture);
      skyUniformBuffer = device.createBuffer(
         () -> "KOTH sky uniforms", 136, SKY_UNIFORM_BUFFER_BYTES
      );
      skyUniformData = MemoryUtil.memAlloc(SKY_UNIFORM_BUFFER_BYTES);
   }
   private static void resizeSpaceTexture(int width, int height) {
      if (spaceTexture != null && spaceTexture.getWidth(0) == width && spaceTexture.getHeight(0) == height) {
         return;
      }

      if (spaceTextureView != null) {
         spaceTextureView.close();
         spaceTextureView = null;
      }
      if (spaceTexture != null) {
         spaceTexture.close();
         spaceTexture = null;
      }

      GpuDevice device = RenderSystem.getDevice();
      spaceTexture = device.createTexture(
         () -> "KOTH sky soft layers", 12, TextureFormat.RGBA8, width, height, 1, 1
      );
      spaceTextureView = device.createTextureView(spaceTexture);
   }
   private static int noiseByte(int x, int y, int channel) {
      int hash = (y & 0xFF) * 256 + (x & 0xFF) + channel * 65536 + 24301;
      hash ^= hash >>> 16;
      hash *= 2146121005;
      hash ^= hash >>> 15;
      hash *= -2073254261;
      hash ^= hash >>> 16;
      return hash & 0xFF;
   }
   private static Vector3f directionFromAngles(float yawDegrees, float pitchDegrees) {
      double yaw = Math.toRadians(yawDegrees);
      double pitch = Math.toRadians(pitchDegrees);
      return new Vector3f(
         (float)(Math.sin(yaw) * Math.cos(pitch)),
         (float)Math.sin(pitch),
         (float)(-Math.cos(yaw) * Math.cos(pitch))
      );
   }

   private static Vector3f perpendicularTo(Vector3f direction, Vector3f candidate) {
      Vector3f perpendicular = new Vector3f(candidate).sub(new Vector3f(direction).mul(direction.dot(candidate)));
      float length = perpendicular.length();
      if (length < 1.0E-4F) {
         perpendicular.set(direction).cross(0.0F, 1.0F, 0.0F);
         length = perpendicular.length();
      }
      return perpendicular.div(length);
   }
   private static void writeColour(int offset, int rgb) {
      for (int channel = 0; channel < 3; channel++) rawSettings[offset + channel] = (rgb >> 16 - channel * 8 & 0xFF) / 255.0F;
   }
   private static void writePaletteColor(int paletteIndex, int packedColor) {
      int colorOffset = paletteIndex * 3;
      paletteRgb[colorOffset] = (packedColor >> 16 & 0xFF) / 255.0F;
      paletteRgb[colorOffset + 1] = (packedColor >> 8 & 0xFF) / 255.0F;
      paletteRgb[colorOffset + 2] = (packedColor & 0xFF) / 255.0F;
   }

   private static void blendPaletteColor(int paletteIndex, int firstColor, int secondColor, float blend) {
      int colorOffset = paletteIndex * 3;
      for (int channel = 0; channel < 3; channel++) {
         int shift = 16 - channel * 8;
         float firstValue = (firstColor >> shift & 0xFF) / 255.0F;
         float secondValue = (secondColor >> shift & 0xFF) / 255.0F;
         paletteRgb[colorOffset + channel] = firstValue + (secondValue - firstValue) * blend;
      }
   }

   private static int blendRgb(int originalColor, float targetRed, float targetGreen, float targetBlue, float blend) {
      return originalColor & 0xFF000000
         | blendChannel(originalColor >> 16, targetRed, blend) << 16
         | blendChannel(originalColor >> 8, targetGreen, blend) << 8
         | blendChannel(originalColor, targetBlue, blend);
   }

   private static int blendChannel(int originalChannel, float target, float blend) {
      float original = (originalChannel & 0xFF) / 255.0F;
      return Math.round(Math.clamp(original + (target - original) * blend, 0.0F, 1.0F) * 255.0F);
   }

   private static float approach(float current, float target, float step) {
      return current < target ? Math.min(target, current + step) : Math.max(target, current - step);
   }

   private static float smoothstep(float edge0, float edge1, float value) {
      float normalized = Math.clamp((value - edge0) / (edge1 - edge0), 0.0F, 1.0F);
      return normalized * normalized * (3.0F - 2.0F * normalized);
   }
   public static void close() {
      if (noiseTextureView != null) noiseTextureView.close();
      if (spaceTextureView != null) spaceTextureView.close();
      if (pendingGpuQuery != null) pendingGpuQuery.close();
      if (skyUniformBuffer != null) skyUniformBuffer.close();
      if (noiseTexture != null) noiseTexture.close();
      if (spaceTexture != null) spaceTexture.close();
      if (skyUniformData != null) MemoryUtil.memFree(skyUniformData);
   }

   static {
      for (int index = 0; index < appearanceTransitions.length; index++) {
         appearanceTransitions[index] = new SkyAppearanceTransition();
      }

      capturedProjection = new Matrix4f();
      steadyProjection = new Matrix4f();
      steadyProjectionFrame = Long.MIN_VALUE;
      cometDirection = new Vector3f();
      cometTailDirection = new Vector3f();
      meteorShowerDirection = new Vector3f();
      planetScreenBounds = new float[4];
      singularityScreenBounds = new float[4];
   }
}
