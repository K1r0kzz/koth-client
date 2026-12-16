package dev.koth.engine.categories.visuals;

import dev.koth.engine.config.BooleanSetting;
import dev.koth.engine.config.ColorSetting;
import dev.koth.engine.config.ConfigSetting;
import dev.koth.engine.config.DoubleSetting;
import dev.koth.engine.core.Module;
import dev.koth.engine.utils.IconsPngType;

public final class PollenDriftModule extends Module {
   private final DoubleSetting density = new DoubleSetting("Pollen Density", "Particles spawned per second.", 12.0, 0.0, 40.0, 1.0);
   private final DoubleSetting size = new DoubleSetting("Particle Size", "Size of pollen particles.", 0.035, 0.01, 0.12, 0.005);
   private final DoubleSetting speed = new DoubleSetting("Drift Speed", "Speed of the drifting pollen.", 0.7, 0.0, 3.0, 0.05);
   private final DoubleSetting wind = new DoubleSetting("Wind Influence", "How much wind affects pollen.", 1.0, 0.0, 3.0, 0.1);
   private final DoubleSetting distance = new DoubleSetting("Render Distance", "Maximum distance in blocks.", 24.0, 8.0, 40.0, 1.0);
   private final ColorSetting color = new ColorSetting("Particle Color", "Pollen tint.", -1320807);
   private final BooleanSetting glow = new BooleanSetting("Soft Glow", "Soften the pollen glow.", true);
   private final BooleanSetting sun = new BooleanSetting("Sunlight Visibility", "Adjust visibility to sunlight.", true);

   public PollenDriftModule() {
      super("Pollen Drift", IconsPngType.VISUAL);
      this.addSettings(new ConfigSetting[]{this.density, this.size, this.speed, this.wind, this.color, this.glow, this.sun, this.distance});
   }

   public double number(String key) {
      return switch (key) {
         case "density" -> this.density.getValue();
         case "size" -> this.size.getValue();
         case "speed" -> this.speed.getValue();
         case "wind" -> this.wind.getValue();
         case "distance" -> this.distance.getValue();
         default -> 0.0;
      };
   }

   public boolean flag(String key) {
      return switch (key) {
         case "glow" -> this.glow.isEnabled();
         case "sun" -> this.sun.isEnabled();
         default -> false;
      };
   }

   public int color(String key) {
      return this.color.getColor();
   }
}
