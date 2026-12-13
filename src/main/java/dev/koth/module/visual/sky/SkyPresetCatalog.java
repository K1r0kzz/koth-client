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

import java.util.List;

public final class SkyPresetCatalog {
   public static final SkyPresetCatalog SIGNATURE = new SkyPresetCatalog(
      "KOTH",
      459800, 1575486, 3938159, 12733941,
      3808392, 7029707, 13214706, 16762609,
      2755435, 8003542, 14831090, 16734937, 6958079,
      2757222, 13213951, 16743136, 9063423, 16743144,
      15261439, 16774139, 15590399, 14929919,
      -0.78F, 0.45F, 0.33F,
      new SkyAppearanceTransition.SkyColorVariation(11832575, 0.4F, 0.55F, 1.8F, 0.0F, 0.12F, 0.06F)
   );
   public static final SkyPresetCatalog NEBULA = new SkyPresetCatalog(
      "Nebula",
      197658, 922950, 2829948, 8097023,
      2437263, 5004495, 11122165, 14213375,
      1055324, 4864728, 10389247, 9214975, 7027711,
      1450078, 11122943, 10469631, 5991423, 13148415,
      14541823, 15988223, 14936319, 14081279,
      -0.7F, 0.5F, 0.4F,
      new SkyAppearanceTransition.SkyColorVariation(9214975, 0.4F, 0.55F, 1.8F, 0.0F, 0.12F, 0.06F)
   );
   public static final SkyPresetCatalog ECLIPSE = new SkyPresetCatalog(
      "Eclipse",
      131334, 721944, 2755118, 16727435,
      1706288, 3806288, 9058938, 16751816,
      1704992, 6950730, 16727435, 16727406, 8002202,
      1181206, 4857682, 16734888, 9055202, 16731540,
      16770032, 16773366, 16113131, 15255772,
      0.25F, 0.35F, -0.9F,
      new SkyAppearanceTransition.SkyColorVariation(16727435, 0.4F, 0.55F, 1.8F, 0.0F, 0.12F, 0.06F)
   );
   public static final SkyPresetCatalog DREAM = new SkyPresetCatalog(
      "Dream",
      1182771, 3023976, 8018864, 16757734,
      5916856, 10127080, 15779564, 16769266,
      3811962, 10516712, 16757734, 16761576, 10139903,
      7692496, 16179967, 16765424, 12890367, 16763116,
      15919871, 16775164, 16051455, 15785463,
      -0.62F, 0.5F, 0.55F,
      new SkyAppearanceTransition.SkyColorVariation(12890367, 0.4F, 0.55F, 1.8F, 0.0F, 0.12F, 0.06F)
   );
   private static final List<SkyPresetCatalog> PRESETS = List.of(SIGNATURE, NEBULA, ECLIPSE, DREAM);

   public final String name;
   public final int paletteColor0;
   public final int paletteColor1;
   public final int paletteColor2;
   public final int paletteColor3;
   public final int customColor0;
   public final int customColor1;
   public final int customColor2;
   public final int customColor3;
   public final int paletteColor4;
   public final int paletteColor5;
   public final int paletteColor6;
   public final int paletteColor7;
   public final int paletteColor8;
   public final int paletteColor9;
   public final int paletteColor10;
   public final int paletteColor11;
   public final int paletteColor12;
   public final int paletteColor13;
   public final int paletteColor14;
   public final int paletteColor15;
   public final int paletteColor16;
   public final int paletteColor17;
   public final float sunDirectionX;
   public final float sunDirectionY;
   public final float sunDirectionZ;
   public final SkyAppearanceTransition.SkyColorVariation colorVariation;

   private SkyPresetCatalog(
      String name,
      int paletteColor0,
      int paletteColor1,
      int paletteColor2,
      int paletteColor3,
      int customColor0,
      int customColor1,
      int customColor2,
      int customColor3,
      int paletteColor4,
      int paletteColor5,
      int paletteColor6,
      int paletteColor7,
      int paletteColor8,
      int paletteColor9,
      int paletteColor10,
      int paletteColor11,
      int paletteColor12,
      int paletteColor13,
      int paletteColor14,
      int paletteColor15,
      int paletteColor16,
      int paletteColor17,
      float sunDirectionX,
      float sunDirectionY,
      float sunDirectionZ,
      SkyAppearanceTransition.SkyColorVariation colorVariation
   ) {
      this.name = name;
      this.paletteColor0 = paletteColor0;
      this.paletteColor1 = paletteColor1;
      this.paletteColor2 = paletteColor2;
      this.paletteColor3 = paletteColor3;
      this.customColor0 = customColor0;
      this.customColor1 = customColor1;
      this.customColor2 = customColor2;
      this.customColor3 = customColor3;
      this.paletteColor4 = paletteColor4;
      this.paletteColor5 = paletteColor5;
      this.paletteColor6 = paletteColor6;
      this.paletteColor7 = paletteColor7;
      this.paletteColor8 = paletteColor8;
      this.paletteColor9 = paletteColor9;
      this.paletteColor10 = paletteColor10;
      this.paletteColor11 = paletteColor11;
      this.paletteColor12 = paletteColor12;
      this.paletteColor13 = paletteColor13;
      this.paletteColor14 = paletteColor14;
      this.paletteColor15 = paletteColor15;
      this.paletteColor16 = paletteColor16;
      this.paletteColor17 = paletteColor17;
      float directionLength = (float)Math.sqrt(
         sunDirectionX * sunDirectionX + sunDirectionY * sunDirectionY + sunDirectionZ * sunDirectionZ);
      this.sunDirectionX = sunDirectionX / directionLength;
      this.sunDirectionY = sunDirectionY / directionLength;
      this.sunDirectionZ = sunDirectionZ / directionLength;
      this.colorVariation = colorVariation;
   }

   private SkyPresetCatalog(SkyPresetCatalog source, SkyAppearanceTransition transition) {
      this.name = source.name;
      this.paletteColor0 = transition.carry(source.paletteColor0);
      this.paletteColor1 = transition.carry(source.paletteColor1);
      this.paletteColor2 = transition.carry(source.paletteColor2);
      this.paletteColor3 = transition.carry(source.paletteColor3);
      this.customColor0 = transition.carry(source.customColor0);
      this.customColor1 = transition.carry(source.customColor1);
      this.customColor2 = transition.carry(source.customColor2);
      this.customColor3 = transition.carry(source.customColor3);
      this.paletteColor4 = transition.carry(source.paletteColor4);
      this.paletteColor5 = transition.carry(source.paletteColor5);
      this.paletteColor6 = transition.carry(source.paletteColor6);
      this.paletteColor7 = transition.carry(source.paletteColor7);
      this.paletteColor8 = transition.carry(source.paletteColor8);
      this.paletteColor9 = transition.carry(source.paletteColor9);
      this.paletteColor10 = transition.carry(source.paletteColor10);
      this.paletteColor11 = transition.carry(source.paletteColor11);
      this.paletteColor12 = transition.carry(source.paletteColor12);
      this.paletteColor13 = transition.carry(source.paletteColor13);
      this.paletteColor14 = transition.carry(source.paletteColor14);
      this.paletteColor15 = transition.carry(source.paletteColor15);
      this.paletteColor16 = transition.carry(source.paletteColor16);
      this.paletteColor17 = transition.carry(source.paletteColor17);
      this.sunDirectionX = source.sunDirectionX;
      this.sunDirectionY = source.sunDirectionY;
      this.sunDirectionZ = source.sunDirectionZ;
      this.colorVariation = source.colorVariation;
   }

   public SkyPresetCatalog withAppearanceTransition(SkyAppearanceTransition transition) {
      return transition.original() ? this : new SkyPresetCatalog(this, transition);
   }

   public static SkyPresetCatalog byName(String name) {
      for (SkyPresetCatalog preset : PRESETS) {
         if (preset.name.equals(name)) {
            return preset;
         }
      }
      return SIGNATURE;
   }

   public static String[] names() {
      return PRESETS.stream().map(preset -> preset.name).toArray(String[]::new);
   }
}
