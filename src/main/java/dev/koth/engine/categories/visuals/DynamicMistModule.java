package dev.koth.engine.categories.visuals;

import dev.koth.engine.config.BooleanSetting;
import dev.koth.engine.config.ColorSetting;
import dev.koth.engine.config.ConfigSetting;
import dev.koth.engine.config.DoubleSetting;
import dev.koth.engine.config.EnumSetting;
import dev.koth.engine.core.Module;
import dev.koth.engine.utils.IconsPngType;

public final class DynamicMistModule extends Module {
   private final DoubleSetting density = new DoubleSetting("Mist Density", "Amount of mist.", 0.65, 0.0, 2.0, 0.05);
   private final DoubleSetting height = new DoubleSetting("Mist Height", "Mist height in blocks.", 3.0, 0.5, 8.0, 0.1);
   private final DoubleSetting distance = new DoubleSetting("Mist Distance", "Render distance in blocks.", 32.0, 8.0, 64.0, 1.0);
   private final DoubleSetting speed = new DoubleSetting("Movement Speed", "Mist movement speed.", 0.7, 0.0, 3.0, 0.05);
   private final ColorSetting color = new ColorSetting("Mist Color", "Mist tint.", -4667186);
   private final BooleanSetting ground = new BooleanSetting("Ground Fog", "Show fog over ground.", true);
   private final BooleanSetting valley = new BooleanSetting("Valley Fog", "Accumulate fog in valleys.", true);
   private final BooleanSetting forest = new BooleanSetting("Forest Mist", "Show mist in forests.", true);
   private final BooleanSetting weather = new BooleanSetting("Weather Integration", "Adjust for weather.", true);
   private final EnumSetting quality = new EnumSetting("Quality", "Maximum mist particles.", "Medium", "Low", "Medium", "High");

   public DynamicMistModule() {
      super("Dynamic Mist", IconsPngType.VISUAL);
      this.addSettings(
         new ConfigSetting[]{
            this.density, this.height, this.distance, this.speed, this.color, this.ground, this.valley, this.forest, this.weather, this.quality
         }
      );
   }

   public double number(String key) {
      return switch (key) {
         case "density" -> this.density.getValue();
         case "height" -> this.height.getValue();
         case "distance" -> this.distance.getValue();
         case "speed" -> this.speed.getValue();
         default -> 0.0;
      };
   }

   public boolean flag(String key) {
      return switch (key) {
         case "ground" -> this.ground.isEnabled();
         case "valley" -> this.valley.isEnabled();
         case "forest" -> this.forest.isEnabled();
         case "weather" -> this.weather.isEnabled();
         default -> false;
      };
   }

   public int color(String key) {
      return this.color.getColor();
   }

   public String text(String key) {
      return this.quality.getCurrentOption();
   }
}
