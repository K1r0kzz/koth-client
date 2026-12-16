package dev.koth.engine.categories.visuals;

import dev.koth.engine.config.BooleanSetting;
import dev.koth.engine.config.ColorSetting;
import dev.koth.engine.config.ConfigSetting;
import dev.koth.engine.config.DoubleSetting;
import dev.koth.engine.config.EnumSetting;
import dev.koth.engine.core.Module;
import dev.koth.engine.utils.IconsPngType;

public final class ChinaHatModule extends Module {
   private final EnumSetting theme = new EnumSetting("Design", "Hat artwork.", "Aurora", "Black", "White", "Silver", "Aurora", "Sunset", "Rainbow", "Custom");
   private final DoubleSetting radius = new DoubleSetting("Hat size", "Hat radius.", 0.9, 0.4, 1.2, 0.02);
   private final DoubleSetting height = new DoubleSetting("Cone height", "Height of the cone.", 0.42, 0.15, 0.65, 0.02);
   private final DoubleSetting offset = new DoubleSetting("Head clearance", "Distance above the head.", 0.04, 0.0, 0.3, 0.01);
   private final DoubleSetting opacity = new DoubleSetting("Canopy opacity", "Hat opacity.", 0.88, 0.25, 1.0, 0.05);
   private final DoubleSetting speed = new DoubleSetting("Rotation speed", "Speed of the animated design.", 1.0, 0.1, 3.0, 0.1);
   private final ColorSetting color = new ColorSetting("Primary colour", "Primary custom colour.", -5277185);
   private final ColorSetting secondary = new ColorSetting("Secondary colour", "Secondary custom colour.", -10095407);
   private final BooleanSetting rim = new BooleanSetting("Neon rim", "Render the hat rim.", true);
   private final BooleanSetting animated = new BooleanSetting("Animated artwork", "Rotate the artwork.", true);
   private final BooleanSetting others = new BooleanSetting("Other players", "Apply locally to other players.", false);

   public ChinaHatModule() {
      super("China Hat", IconsPngType.VISUAL);
      this.addSettings(
         new ConfigSetting[]{
            this.theme, this.radius, this.height, this.color, this.secondary, this.offset, this.opacity, this.rim, this.animated, this.speed, this.others
         }
      );
   }

   public String text(String key) {
      return this.theme.getCurrentOption();
   }

   public double number(String key) {
      return switch (key) {
         case "radius" -> this.radius.getValue();
         case "height" -> this.height.getValue();
         case "offset" -> this.offset.getValue();
         case "opacity" -> this.opacity.getValue();
         case "speed" -> this.speed.getValue();
         default -> 0.0;
      };
   }

   public boolean flag(String key) {
      return switch (key) {
         case "rim" -> this.rim.isEnabled();
         case "animated" -> this.animated.isEnabled();
         case "others" -> this.others.isEnabled();
         default -> false;
      };
   }

   public int color(String key) {
      return key.equals("secondary") ? this.secondary.getColor() : this.color.getColor();
   }
}
