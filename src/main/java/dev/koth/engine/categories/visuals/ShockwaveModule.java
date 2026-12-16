package dev.koth.engine.categories.visuals;

import dev.koth.engine.config.BooleanSetting;
import dev.koth.engine.config.ColorSetting;
import dev.koth.engine.config.ConfigSetting;
import dev.koth.engine.config.DoubleSetting;
import dev.koth.engine.core.Module;
import dev.koth.engine.utils.IconsPngType;

public final class ShockwaveModule extends Module {
   private final DoubleSetting radius = new DoubleSetting("Radius", "Radius in blocks.", 4.0, 2.0, 6.0, 0.25);
   private final DoubleSetting height = new DoubleSetting("Tile lift", "Height of terrain lift.", 0.22, 0.05, 0.7, 0.01);
   private final DoubleSetting duration = new DoubleSetting("Duration", "Duration in seconds.", 1.2, 0.6, 2.0, 0.05);
   private final DoubleSetting minimum = new DoubleSetting("Minimum fall", "Minimum fall distance.", 0.6, 0.3, 5.0, 0.1);
   private final DoubleSetting shake = new DoubleSetting("Impact shake", "Camera shake intensity.", 0.45, 0.0, 1.0, 0.05);
   private final BooleanSetting outlines = new BooleanSetting("Outlines", "Show luminous tile seams.", false);
   private final BooleanSetting local = new BooleanSetting("My landings", "Show your landings.", true);
   private final BooleanSetting others = new BooleanSetting("Other players", "Show other players' landings.", false);
   private final ColorSetting color = new ColorSetting("Seam colour", "Colour of the tile seams.", -1463553);

   public ShockwaveModule() {
      super("Shockwave", IconsPngType.VISUAL);
      this.addSettings(
         new ConfigSetting[]{this.radius, this.height, this.duration, this.minimum, this.shake, this.outlines, this.color, this.local, this.others}
      );
   }

   public double number(String key) {
      return switch (key) {
         case "radius" -> this.radius.getValue();
         case "height" -> this.height.getValue();
         case "duration" -> this.duration.getValue();
         case "minimum" -> this.minimum.getValue();
         case "shake" -> this.shake.getValue();
         default -> 0.0;
      };
   }

   public boolean flag(String key) {
      return switch (key) {
         case "outlines" -> this.outlines.isEnabled();
         case "local" -> this.local.isEnabled();
         case "others" -> this.others.isEnabled();
         default -> false;
      };
   }

   public int color(String key) {
      return this.color.getColor();
   }
}
