package dev.koth.engine.categories.visuals;

import dev.koth.engine.config.BooleanSetting;
import dev.koth.engine.config.ColorSetting;
import dev.koth.engine.config.ConfigSetting;
import dev.koth.engine.config.DoubleSetting;
import dev.koth.engine.config.IntegerSetting;
import dev.koth.engine.core.Module;
import dev.koth.engine.utils.IconsPngType;

public final class ConstellationsModule extends Module {
   private final IntegerSetting density = new IntegerSetting("Constellation Density", "Number of constellations.", 6, 1, 16);
   private final DoubleSetting brightness = new DoubleSetting("Star Brightness", "Brightness of the stars.", 0.7, 0.1, 1.5, 0.1);
   private final DoubleSetting size = new DoubleSetting("Star Size", "Size of the stars.", 1.0, 0.3, 2.0, 0.1);
   private final DoubleSetting lineOpacity = new DoubleSetting("Line Opacity", "Opacity of connection lines.", 0.18, 0.0, 0.6, 0.02);
   private final DoubleSetting speed = new DoubleSetting("Animation Speed", "Speed of star animations.", 1.0, 0.0, 3.0, 0.1);
   private final BooleanSetting lines = new BooleanSetting("Connection Lines", "Connect stars in each constellation.", true);
   private final BooleanSetting twinkle = new BooleanSetting("Star Twinkle", "Animate star brightness.", true);
   private final BooleanSetting shooting = new BooleanSetting("Shooting Stars", "Show occasional shooting stars.", true);
   private final BooleanSetting custom = new BooleanSetting("Custom Patterns", "Use varied constellation patterns.", false);
   private final BooleanSetting night = new BooleanSetting("Night Only", "Show constellations at night.", true);
   private final ColorSetting color = new ColorSetting("Star Color", "Color of the stars.", -3482369);

   public ConstellationsModule() {
      super("Constellations", IconsPngType.VISUAL);
      this.addSettings(
         new ConfigSetting[]{
            this.density,
            this.brightness,
            this.size,
            this.lines,
            this.lineOpacity,
            this.twinkle,
            this.speed,
            this.shooting,
            this.color,
            this.custom,
            this.night
         }
      );
   }

   public boolean flag(String key) {
      return switch (key) {
         case "lines" -> this.lines.isEnabled();
         case "twinkle" -> this.twinkle.isEnabled();
         case "shooting" -> this.shooting.isEnabled();
         case "custom" -> this.custom.isEnabled();
         case "night" -> this.night.isEnabled();
         default -> false;
      };
   }

   public double number(String key) {
      return switch (key) {
         case "brightness" -> this.brightness.getValue();
         case "size" -> this.size.getValue();
         case "lineOpacity" -> this.lineOpacity.getValue();
         case "speed" -> this.speed.getValue();
         default -> 0.0;
      };
   }

   public int integer(String key) {
      return key.equals("density") ? this.density.getValue() : 0;
   }

   public int color(String key) {
      return this.color.getColor();
   }
}
