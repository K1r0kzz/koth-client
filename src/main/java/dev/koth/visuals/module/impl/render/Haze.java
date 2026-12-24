package dev.koth.visuals.module.impl.render;

import dev.koth.visuals.module.setting.BooleanSetting;
import dev.koth.visuals.module.setting.ColorSetting;
import dev.koth.visuals.module.setting.ModeSetting;
import dev.koth.visuals.module.Module;
import dev.koth.visuals.module.ModuleCategory;
import dev.koth.visuals.module.setting.NumberSetting;
import dev.koth.visuals.render.haze.HazePalette;

public final class Haze extends Module {
   public final ModeSetting palette = this.section("Haze").mode("palette", "Colour", "The colour of the haze", HazePalette.ROSE.name, HazePalette.names());
   public final ColorSetting color = this.color("color", "Your colour", "The rest of the haze is drawn from it", -4944641, false).followsAccent();
   public final NumberSetting strength = this.number(
      "strength", "Strength", "How strongly the world takes on the colour", 0.45, 0.1, 1.0, 0.05, NumberSetting.NumberFormat.PERCENT
   );
   public final NumberSetting height = this.number(
      "height", "Height", "How high the haze rises above the ground", 24.0, 6.0, 64.0, 1.0, NumberSetting.NumberFormat.unit(" blocks")
   );
   public final NumberSetting clear = this.number(
      "clear", "Clear around you", "How far around you the air stays clear", 8.0, 0.0, 32.0, 1.0, NumberSetting.NumberFormat.unit(" blocks")
   );
   public final NumberSetting drift = this.number("drift", "Drift", "How fast the colour drifts by", 1.0, 0.0, 3.0, 0.05, NumberSetting.NumberFormat.MULTIPLIER);
   public final NumberSetting glow = this.section("Light")
      .number("glow", "Sun glow", "A soft glow towards the sun and moon", 0.6, 0.0, 1.0, 0.05, NumberSetting.NumberFormat.PERCENT);
   public final BooleanSetting creatures = this.bool("creatures", "See players", "Players and mobs keep their colours", true);

   public Haze() {
      super("haze", "Haze", "A soft haze of colour over the world around you", "haze", ModuleCategory.RENDER);
      this.color.visibleWhen(() -> this.palette.is("Custom"));
   }
}
