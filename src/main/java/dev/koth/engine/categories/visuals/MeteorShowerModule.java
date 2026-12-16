package dev.koth.engine.categories.visuals;

import dev.koth.engine.config.BooleanSetting;
import dev.koth.engine.config.ColorSetting;
import dev.koth.engine.config.ConfigSetting;
import dev.koth.engine.config.DoubleSetting;
import dev.koth.engine.config.EnumSetting;
import dev.koth.engine.config.IntegerSetting;
import dev.koth.engine.core.Module;
import dev.koth.engine.utils.IconsPngType;

public final class MeteorShowerModule extends Module {
   private final DoubleSetting frequency = new DoubleSetting("Meteor Frequency", "Shower opportunities per minute.", 1.0, 0.0, 6.0, 0.1);
   private final DoubleSetting chance = new DoubleSetting("Shower Chance", "Probability of a shower.", 0.3, 0.0, 1.0, 0.05);
   private final DoubleSetting speed = new DoubleSetting("Meteor Speed", "Speed of meteors.", 1.0, 0.2, 3.0, 0.1);
   private final DoubleSetting trail = new DoubleSetting("Trail Length", "Duration of meteor trails.", 0.8, 0.1, 2.5, 0.1);
   private final IntegerSetting count = new IntegerSetting("Meteor Count", "Maximum meteors per shower.", 6, 1, 32);
   private final BooleanSetting glow = new BooleanSetting("Trail Glow", "Render a luminous trail.", true);
   private final BooleanSetting shooting = new BooleanSetting("Shooting Stars", "Include individual shooting stars.", true);
   private final BooleanSetting large = new BooleanSetting("Large Meteors", "Include large fireballs.", true);
   private final BooleanSetting night = new BooleanSetting("Night Only", "Show meteors during the night.", true);
   private final ColorSetting color = new ColorSetting("Meteor Color", "Meteor and trail color.", -2430721);
   private final EnumSetting quality = new EnumSetting("Quality", "Control meteor detail.", "Medium", "Low", "Medium", "High");

   public MeteorShowerModule() {
      super("Meteor Shower", IconsPngType.VISUAL);
      this.addSettings(
         new ConfigSetting[]{
            this.frequency, this.chance, this.count, this.speed, this.trail, this.glow, this.color, this.shooting, this.large, this.night, this.quality
         }
      );
   }

   public boolean flag(String key) {
      return switch (key) {
         case "glow" -> this.glow.isEnabled();
         case "shooting" -> this.shooting.isEnabled();
         case "large" -> this.large.isEnabled();
         case "night" -> this.night.isEnabled();
         default -> false;
      };
   }

   public double number(String key) {
      return switch (key) {
         case "frequency" -> this.frequency.getValue();
         case "chance" -> this.chance.getValue();
         case "speed" -> this.speed.getValue();
         case "trail" -> this.trail.getValue();
         default -> 0.0;
      };
   }

   public int integer(String key) {
      return key.equals("count") ? this.count.getValue() : 0;
   }

   public int color(String key) {
      return this.color.getColor();
   }

   public String text(String key) {
      return this.quality.getCurrentOption();
   }
}
