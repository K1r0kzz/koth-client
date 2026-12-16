package dev.koth.engine.categories.visuals;

import dev.koth.engine.config.BooleanSetting;
import dev.koth.engine.config.ColorSetting;
import dev.koth.engine.config.ConfigSetting;
import dev.koth.engine.config.DoubleSetting;
import dev.koth.engine.config.EnumSetting;
import dev.koth.engine.core.Module;
import dev.koth.engine.utils.IconsPngType;
import dev.koth.engine.utils.visualfx.HaloDesigns;

public final class HaloModule extends Module {
   private final EnumSetting style = new EnumSetting("Halo design", "Shape of the halo.", "Classic", HaloDesigns.STYLES);
   private final DoubleSetting opacity = new DoubleSetting("Opacity", "Halo opacity.", 1.0, 0.1, 1.0, 0.05);
   private final DoubleSetting radius = new DoubleSetting("Radius", "Halo radius.", 0.34, 0.2, 0.8, 0.02);
   private final DoubleSetting thickness = new DoubleSetting("Thickness", "Thickness of the halo.", 0.025, 0.01, 0.08, 0.005);
   private final DoubleSetting offset = new DoubleSetting("Height above head", "Vertical offset.", 0.15, 0.05, 0.6, 0.025);
   private final DoubleSetting speed = new DoubleSetting("Animation speed", "Speed of the halo animation.", 0.3, 0.0, 2.0, 0.1);
   private final BooleanSetting others = new BooleanSetting("Other players", "Show on other players locally.", false);
   private final BooleanSetting rainbow = new BooleanSetting("Rainbow", "Animate rainbow colours.", false);
   private final ColorSetting color = new ColorSetting("Colour", "Primary halo colour.", -10119);
   private final ColorSetting secondary = new ColorSetting("Second colour", "Secondary halo colour.", -2609);

   public HaloModule() {
      super("Halo", IconsPngType.VISUAL);
      this.addSettings(
         new ConfigSetting[]{
            this.style, this.opacity, this.others, this.color, this.secondary, this.rainbow, this.radius, this.thickness, this.offset, this.speed
         }
      );
   }

   public String text(String key) {
      return this.style.getCurrentOption();
   }

   public double number(String key) {
      return switch (key) {
         case "opacity" -> this.opacity.getValue();
         case "radius" -> this.radius.getValue();
         case "thickness" -> this.thickness.getValue();
         case "offset" -> this.offset.getValue();
         case "speed" -> this.speed.getValue();
         default -> 0.0;
      };
   }

   public boolean flag(String key) {
      return switch (key) {
         case "others" -> this.others.isEnabled();
         case "rainbow" -> this.rainbow.isEnabled();
         default -> false;
      };
   }

   public int color(String key) {
      return key.equals("secondary") ? this.secondary.getColor() : this.color.getColor();
   }
}
