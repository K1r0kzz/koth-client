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

import java.util.Arrays;

public enum SkyAppearancePreset {
   GALAXY("Galaxy", 0, 0, null),
   AETHER("Aether", 2106411, 5068643, new SkyAppearanceTransition.SkyColorVariation(12831186, 0.0F, 0.0F, 1.0F, 1.0F, 0.15F, 0.04F)),
   NOCTURNE("Nocturne", 2167601, 4533852, new SkyAppearanceTransition.SkyColorVariation(8412316, 0.6F, 0.6F, 1.6F, 0.15F, 0.08F, 0.05F)),
   AMETHYST("Amethyst", 2167352, 5652599, new SkyAppearanceTransition.SkyColorVariation(12885759, 0.55F, 0.6F, 1.4F, 0.1F, 0.1F, 0.05F)),
   OPALINE("Opaline", 2174525, 5202286, new SkyAppearanceTransition.SkyColorVariation(7686804, 0.3F, 0.6F, 1.5F, 0.1F, 0.08F, 0.05F)),
   RAIN("Rain", 3161677, 8951458, new SkyAppearanceTransition.SkyColorVariation(4016729, 0.0F, 0.0F, 3.6F, 0.25F, 0.06F, 0.04F)),
   SNOW("Snow", 9149355, 14476778, new SkyAppearanceTransition.SkyColorVariation(12899042, 0.0F, 0.0F, 2.0F, 0.2F, 0.06F, 0.03F)),
   FIRE("Fire", 6824731, 12409134, new SkyAppearanceTransition.SkyColorVariation(16730631, 0.6F, 0.85F, 1.2F, 0.0F, 0.1F, 0.06F));

   public final String displayName;
   public final int firstSkyColor;
   public final int secondSkyColor;
   public final SkyAppearanceTransition.SkyColorVariation colorVariation;

   SkyAppearancePreset(
      String displayName, int firstSkyColor, int secondSkyColor, SkyAppearanceTransition.SkyColorVariation colorVariation
   ) {
      this.displayName = displayName;
      this.firstSkyColor = firstSkyColor;
      this.secondSkyColor = secondSkyColor;
      this.colorVariation = colorVariation;
   }

   public static String[] names() {
      return Arrays.stream(values()).map(preset -> preset.displayName).toArray(String[]::new);
   }

}
