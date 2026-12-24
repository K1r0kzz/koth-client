package dev.koth.visuals.module.impl.render;

import dev.koth.visuals.module.setting.BooleanSetting;
import dev.koth.visuals.module.setting.ModeSetting;
import dev.koth.visuals.module.Module;
import dev.koth.visuals.module.ModuleCategory;
import dev.koth.visuals.module.setting.NumberSetting;
import dev.koth.visuals.render.MistPalette;

public final class Mist extends Module {
   public final ModeSetting palette = this.section("Mist").mode("palette", "Colour", "The colour of the mist", MistPalette.AUTUMN.name, MistPalette.names());
   public final NumberSetting density = this.number(
      "density", "Density", "How thick the mist hangs; less lets you see further", 0.5, 0.1, 1.0, 0.05, NumberSetting.NumberFormat.PERCENT
   );
   public final NumberSetting height = this.number(
      "height", "Height", "How high the mist rises above the ground", 10.0, 3.0, 32.0, 1.0, NumberSetting.NumberFormat.unit(" blocks")
   );
   public final NumberSetting clear = this.number(
      "clear", "Clear around you", "How far around you the air stays clear", 6.0, 0.0, 24.0, 1.0, NumberSetting.NumberFormat.unit(" blocks")
   );
   public final NumberSetting drift = this.number(
      "drift", "Drift", "How fast the banks of mist roll by; at 0 they hang still", 1.0, 0.0, 3.0, 0.05, NumberSetting.NumberFormat.MULTIPLIER
   );
   public final NumberSetting rays = this.section("Light")
      .number("rays", "Sun rays", "Warm light through the mist, in beams between the trees", 0.6, 0.0, 1.0, 0.05, NumberSetting.NumberFormat.PERCENT);
   public final NumberSetting lanterns = this.number(
      "lanterns", "Lantern glow", "Torches, lanterns and fire glow softly in the mist at night", 0.7, 0.0, 1.0, 0.05, NumberSetting.NumberFormat.PERCENT
   );
   public final BooleanSetting creatures = this.bool("creatures", "See players", "Players and mobs show clearly through the mist", true);

   public Mist() {
      super("mist", "Mist", "Soft autumn mist that hangs low in the world", "cloud-fog", ModuleCategory.RENDER);
   }
}
