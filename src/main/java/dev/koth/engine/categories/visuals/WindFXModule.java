package dev.koth.engine.categories.visuals;

import dev.koth.engine.config.BooleanSetting;
import dev.koth.engine.config.ConfigSetting;
import dev.koth.engine.config.DoubleSetting;
import dev.koth.engine.core.Module;
import dev.koth.engine.utils.IconsPngType;

public final class WindFXModule extends Module {
   private final DoubleSetting strength = new DoubleSetting("Wind Strength", "Strength of the wind.", 0.8, 0.0, 3.0, 0.05);
   private final DoubleSetting speed = new DoubleSetting("Wind Speed", "Speed of the wind.", 1.0, 0.1, 3.0, 0.05);
   private final DoubleSetting direction = new DoubleSetting("Wind Direction", "Direction in degrees.", 35.0, 0.0, 360.0, 1.0);
   private final DoubleSetting frequency = new DoubleSetting("Gust Frequency", "Frequency of gusts.", 1.0, 0.0, 3.0, 0.05);
   private final BooleanSetting sway = new BooleanSetting("Vegetation Sway", "Animate supported terrain vegetation.", true);
   private final BooleanSetting leaves = new BooleanSetting("Leaf Particles", "Emit leaves from trees.", true);
   private final BooleanSetting airborne = new BooleanSetting("Airborne Particles", "Show flowing wind streaks.", true);
   private final BooleanSetting gusts = new BooleanSetting("Wind Gusts", "Animate gusts.", true);
   private final BooleanSetting weather = new BooleanSetting("Weather Integration", "Strengthen wind during bad weather.", true);

   public WindFXModule() {
      super("Wind FX", IconsPngType.VISUAL);
      this.addSettings(
         new ConfigSetting[]{this.strength, this.speed, this.direction, this.sway, this.leaves, this.airborne, this.gusts, this.frequency, this.weather}
      );
   }

   public double number(String key) {
      return switch (key) {
         case "strength" -> this.strength.getValue();
         case "speed" -> this.speed.getValue();
         case "direction" -> this.direction.getValue();
         case "frequency" -> this.frequency.getValue();
         default -> 0.0;
      };
   }

   public boolean flag(String key) {
      return switch (key) {
         case "sway" -> this.sway.isEnabled();
         case "leaves" -> this.leaves.isEnabled();
         case "airborne" -> this.airborne.isEnabled();
         case "gusts" -> this.gusts.isEnabled();
         case "weather" -> this.weather.isEnabled();
         default -> false;
      };
   }
}
