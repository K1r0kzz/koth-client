package dev.koth.engine.categories.visuals;

import dev.koth.engine.config.BooleanSetting;
import dev.koth.engine.config.ColorSetting;
import dev.koth.engine.config.ConfigSetting;
import dev.koth.engine.config.DoubleSetting;
import dev.koth.engine.config.EnumSetting;
import dev.koth.engine.config.IntegerSetting;
import dev.koth.engine.core.Module;
import dev.koth.engine.utils.IconsPngType;
import dev.koth.engine.utils.visualfx.FootstepDesigns;

public final class FootstepsModule extends Module {
   private final EnumSetting style = new EnumSetting("Footprint theme", "Animated footprint artwork.", "Frostprint", FootstepDesigns.ALL.toArray(String[]::new));
   private final DoubleSetting size = new DoubleSetting("Footprint size", "Size of each footprint.", 0.65, 0.3, 1.2, 0.05);
   private final DoubleSetting duration = new DoubleSetting("Fade time", "Lifetime in seconds.", 3.0, 0.5, 8.0, 0.25);
   private final DoubleSetting spacing = new DoubleSetting("Step spacing", "Distance between steps in blocks.", 0.55, 0.25, 1.2, 0.05);
   private final DoubleSetting speed = new DoubleSetting("Animation speed", "Speed of the footprint animation.", 1.0, 0.25, 3.0, 0.05);
   private final DoubleSetting opacity = new DoubleSetting("Opacity", "Footprint opacity.", 0.9, 0.1, 1.0, 0.05);
   private final IntegerSetting limit = new IntegerSetting("Maximum footprints", "Maximum number of active footprints.", 64, 8, 128);
   private final BooleanSetting designColors = new BooleanSetting("Signature theme colours", "Use the artwork's own colours.", true);
   private final BooleanSetting local = new BooleanSetting("My footsteps", "Show your footsteps.", true);
   private final BooleanSetting others = new BooleanSetting("Other players", "Show other players' footsteps.", false);
   private final ColorSetting color = new ColorSetting("Custom tint", "Footprint color.", -1);

   public FootstepsModule() {
      super("Footsteps", IconsPngType.VISUAL);
      this.addSettings(
         new ConfigSetting[]{
            this.style, this.size, this.duration, this.spacing, this.speed, this.opacity, this.designColors, this.color, this.limit, this.local, this.others
         }
      );
   }

   public boolean flag(String key) {
      return switch (key) {
         case "designColors" -> this.designColors.isEnabled();
         case "local" -> this.local.isEnabled();
         case "others" -> this.others.isEnabled();
         default -> false;
      };
   }

   public double number(String key) {
      return switch (key) {
         case "size" -> this.size.getValue();
         case "duration" -> this.duration.getValue();
         case "spacing" -> this.spacing.getValue();
         case "speed" -> this.speed.getValue();
         case "opacity" -> this.opacity.getValue();
         default -> 0.0;
      };
   }

   public int integer(String key) {
      return this.limit.getValue();
   }

   public String text(String key) {
      return this.style.getCurrentOption();
   }

   public int color(String key) {
      return this.color.getColor();
   }
}
