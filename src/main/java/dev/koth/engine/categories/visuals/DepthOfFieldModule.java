package dev.koth.engine.categories.visuals;

import dev.koth.engine.config.BooleanSetting;
import dev.koth.engine.config.ConfigSetting;
import dev.koth.engine.config.DoubleSetting;
import dev.koth.engine.config.EnumSetting;
import dev.koth.engine.core.Module;
import dev.koth.engine.utils.IconsPngType;

public final class DepthOfFieldModule extends Module {
   private final DoubleSetting blur = new DoubleSetting("Blur Strength", "Intensity of blur.", 3.0, 0.0, 10.0, 0.25);
   private final DoubleSetting distance = new DoubleSetting("Focus Distance", "Manual focus distance.", 12.0, 0.5, 256.0, 0.5);
   private final DoubleSetting range = new DoubleSetting("Focus Range", "Distance that remains in focus.", 4.0, 0.5, 32.0, 0.5);
   private final DoubleSetting speed = new DoubleSetting("Focus Speed", "Focus transition speed.", 5.0, 0.5, 15.0, 0.5);
   private final DoubleSetting bokehIntensity = new DoubleSetting("Bokeh Intensity", "Strength of bokeh.", 0.25, 0.0, 1.0, 0.05);
   private final EnumSetting mode = new EnumSetting("Focus Mode", "How focus distance is chosen.", "Automatic", "Automatic", "Crosshair", "Manual");
   private final EnumSetting quality = new EnumSetting("Quality", "Blur sampling quality.", "Medium", "Low", "Medium", "High");
   private final BooleanSetting background = new BooleanSetting("Background Blur", "Blur behind focus.", true);
   private final BooleanSetting foreground = new BooleanSetting("Foreground Blur", "Blur in front of focus.", false);
   private final BooleanSetting smooth = new BooleanSetting("Smooth Focus Transitions", "Animate focus changes.", true);
   private final BooleanSetting bokeh = new BooleanSetting("Bokeh Effects", "Enable bokeh.", true);

   public DepthOfFieldModule() {
      super("Depth of Field", IconsPngType.VISUAL);
      this.addSettings(
         new ConfigSetting[]{
            this.blur,
            this.mode,
            this.distance,
            this.range,
            this.background,
            this.foreground,
            this.smooth,
            this.speed,
            this.bokeh,
            this.bokehIntensity,
            this.quality
         }
      );
   }

   public double number(String key) {
      return switch (key) {
         case "blur" -> this.blur.getValue();
         case "distance" -> this.distance.getValue();
         case "range" -> this.range.getValue();
         case "speed" -> this.speed.getValue();
         case "bokehIntensity" -> this.bokehIntensity.getValue();
         default -> 0.0;
      };
   }

   public boolean flag(String key) {
      return switch (key) {
         case "background" -> this.background.isEnabled();
         case "foreground" -> this.foreground.isEnabled();
         case "smooth" -> this.smooth.isEnabled();
         case "bokeh" -> this.bokeh.isEnabled();
         default -> false;
      };
   }

   public String text(String key) {
      return key.equals("mode") ? this.mode.getCurrentOption() : this.quality.getCurrentOption();
   }
}
