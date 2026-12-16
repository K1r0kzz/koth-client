package dev.koth.engine.categories.visuals;

import dev.koth.engine.config.BooleanSetting;
import dev.koth.engine.config.ColorSetting;
import dev.koth.engine.config.ConfigSetting;
import dev.koth.engine.config.DoubleSetting;
import dev.koth.engine.core.Module;
import dev.koth.engine.utils.IconsPngType;

public final class AngelWingsModule extends Module {
   private final BooleanSetting custom = new BooleanSetting("Use custom feather colours", "Use the selected feather colours.", false);
   private final BooleanSetting fold = new BooleanSetting("Fold when sneaking", "Fold wings when sneaking.", true);
   private final BooleanSetting others = new BooleanSetting("Other players", "Show on other players locally.", false);
   private final ColorSetting color = new ColorSetting("Feather colour", "Base feather colour.", -2849);
   private final ColorSetting highlight = new ColorSetting("Highlight colour", "Feather highlights.", -1);
   private final ColorSetting shadow = new ColorSetting("Shadow colour", "Feather shadows.", -8356437);
   private final DoubleSetting shade = new DoubleSetting("Shading strength", "Strength of feather shading.", 0.65, 0.0, 1.0, 0.05);
   private final DoubleSetting length = new DoubleSetting("Wing length", "Size of the wings.", 1.0, 0.4, 2.0, 0.05);
   private final DoubleSetting spread = new DoubleSetting("Open spread", "Open wing spread.", 1.0, 0.4, 1.3, 0.05);
   private final DoubleSetting motion = new DoubleSetting("Feather motion", "Strength of wing motion.", 1.0, 0.0, 2.0, 0.05);
   private final DoubleSetting foldSpeed = new DoubleSetting("Fold speed", "How quickly wings fold.", 1.0, 0.3, 3.0, 0.1);

   public AngelWingsModule() {
      super("Angel Wings", IconsPngType.VISUAL);
      this.addSettings(
         new ConfigSetting[]{
            this.custom, this.color, this.highlight, this.shadow, this.shade, this.length, this.spread, this.motion, this.fold, this.foldSpeed, this.others
         }
      );
   }

   public boolean flag(String key) {
      return switch (key) {
         case "customColors" -> this.custom.isEnabled();
         case "fold" -> this.fold.isEnabled();
         case "others" -> this.others.isEnabled();
         default -> false;
      };
   }

   public double number(String key) {
      return switch (key) {
         case "shade" -> this.shade.getValue();
         case "length" -> this.length.getValue();
         case "spread" -> this.spread.getValue();
         case "motion" -> this.motion.getValue();
         case "foldSpeed" -> this.foldSpeed.getValue();
         default -> 0.0;
      };
   }

   public int color(String key) {
      return switch (key) {
         case "highlight" -> this.highlight.getColor();
         case "shadow" -> this.shadow.getColor();
         default -> this.color.getColor();
      };
   }
}
