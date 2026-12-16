package dev.koth.combatengine.client.render.player;

import dev.koth.combatengine.client.settings.ColorSetting;
import dev.koth.combatengine.client.settings.FloatSetting;

public interface EntityMaterialSettings {
   ColorSetting getColor1Setting();

   ColorSetting getColor2Setting();

   FloatSetting getLineWidthSetting();

   FloatSetting getOutlineOpacitySetting();

   FloatSetting getFillOpacitySetting();

   FloatSetting getGlowRadiusSetting();

   FloatSetting getGlowIntensitySetting();

   FloatSetting getGradientScaleSetting();

   float getAnimationPhase();

   default boolean usesTeamColors() {
      return false;
   }
}
