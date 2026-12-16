package dev.koth.combatengine.client.modules.impl.render;

import dev.koth.combatengine.client.gfx.HandChamsRenderer;
import dev.koth.combatengine.client.init.CatalogSettings;
import dev.koth.combatengine.client.init.CatalogText;
import dev.koth.combatengine.client.modules.Module;
import dev.koth.combatengine.client.modules.ModuleCategory;
import dev.koth.combatengine.client.modules.ModuleInfo;
import dev.koth.combatengine.client.render.player.EntityMaterialSettings;
import dev.koth.combatengine.client.settings.ColorSetting;
import dev.koth.combatengine.client.settings.FloatSetting;

public class HandChams extends Module implements EntityMaterialSettings {
   private static ColorSetting color1;
   private static ColorSetting color2;
   private static FloatSetting lineWidth;
   private static FloatSetting outlineOpacity;
   private static FloatSetting fillOpacity;
   private static FloatSetting glowRadius;
   private static FloatSetting glowIntensity;
   private static FloatSetting speed;
   private static FloatSetting gradientScale;
   private float animationPhase;
   private long previousAnimationNanos;

   public HandChams() {
      super(new ModuleInfo(CatalogText.literal("Hand Chams"), CatalogText.literal("Gradient outline shader on your hand"), ModuleCategory.RENDER));
   }

   @Override
   public void postInitialize() {
      color1.tooltip("Appearance");
      color2.tooltip("Appearance");
      lineWidth.tooltip("Appearance");
      outlineOpacity.tooltip("Appearance");
      fillOpacity.tooltip("Appearance");
      glowRadius.tooltip("Appearance");
      glowIntensity.tooltip("Appearance");
      speed.tooltip("Timing");
      gradientScale.tooltip("Appearance");
   }

   @Override
   public ColorSetting getColor1Setting() {
      return color1;
   }

   @Override
   public ColorSetting getColor2Setting() {
      return color2;
   }

   @Override
   public FloatSetting getLineWidthSetting() {
      return lineWidth;
   }

   @Override
   public FloatSetting getOutlineOpacitySetting() {
      return outlineOpacity;
   }

   @Override
   public FloatSetting getFillOpacitySetting() {
      return fillOpacity;
   }

   @Override
   public FloatSetting getGlowRadiusSetting() {
      return glowRadius;
   }

   @Override
   public FloatSetting getGlowIntensitySetting() {
      return glowIntensity;
   }

   @Override
   public FloatSetting getGradientScaleSetting() {
      return gradientScale;
   }

   @Override
   public float getAnimationPhase() {
      boolean paused = Freecam.isPerspectiveRefreshBypassed();
      long now = System.nanoTime();
      if (paused) {
         return this.animationPhase;
      } else {
         if (this.previousAnimationNanos != 0L) {
            float elapsedSeconds = (float)(now - this.previousAnimationNanos) / 1.0E9F;
            this.animationPhase = (this.animationPhase + elapsedSeconds * speed.getValue()) % 1.0F;
         }

         this.previousAnimationNanos = now;
         return this.animationPhase;
      }
   }

   @Override
   public void onDisable() {
      super.onDisable();
      this.previousAnimationNanos = 0L;
      HandChamsRenderer.reset();
   }

   public static void appendBootstrapSettings(HandChams Module) {
      CatalogSettings.append(Module, color1);
      CatalogSettings.append(Module, color2);
      CatalogSettings.append(Module, lineWidth);
      CatalogSettings.append(Module, outlineOpacity);
      CatalogSettings.append(Module, fillOpacity);
      CatalogSettings.append(Module, glowRadius);
      CatalogSettings.append(Module, glowIntensity);
      CatalogSettings.append(Module, speed);
      CatalogSettings.append(Module, gradientScale);
   }

   public static void assignBootstrapSettings(
      HandChams Module,
      FloatSetting preparedLineWidth,
      FloatSetting preparedGlowRadius,
      FloatSetting preparedOutlineOpacity,
      FloatSetting preparedFillOpacity,
      ColorSetting preparedColor2,
      ColorSetting preparedColor1,
      FloatSetting preparedGradientScale,
      FloatSetting preparedGlowIntensity,
      FloatSetting preparedSpeed
   ) {
      lineWidth = preparedLineWidth;
      glowRadius = preparedGlowRadius;
      outlineOpacity = preparedOutlineOpacity;
      fillOpacity = preparedFillOpacity;
      color2 = preparedColor2;
      color1 = preparedColor1;
      gradientScale = preparedGradientScale;
      glowIntensity = preparedGlowIntensity;
      speed = preparedSpeed;
   }
}
