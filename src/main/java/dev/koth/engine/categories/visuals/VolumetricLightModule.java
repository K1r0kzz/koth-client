package dev.koth.engine.categories.visuals;

import dev.koth.engine.config.BooleanSetting;
import dev.koth.engine.config.ColorSetting;
import dev.koth.engine.config.ConfigSetting;
import dev.koth.engine.config.DoubleSetting;
import dev.koth.engine.config.EnumSetting;
import dev.koth.engine.core.Module;
import dev.koth.engine.utils.IconsPngType;

public final class VolumetricLightModule extends Module {
   private final DoubleSetting intensity = new DoubleSetting("Light Intensity", "Brightness of shafts.", 0.65, 0.0, 2.0, 0.05);
   private final DoubleSetting density = new DoubleSetting("Ray Density", "Density of shafts.", 0.45, 0.0, 1.0, 0.05);
   private final DoubleSetting length = new DoubleSetting("Ray Length", "Length of shafts.", 32.0, 8.0, 64.0, 1.0);
   private final DoubleSetting distance = new DoubleSetting("Fade Distance", "Fade distance in blocks.", 64.0, 16.0, 128.0, 4.0);
   private final ColorSetting color = new ColorSetting("Light Color", "Colour of the light.", -1);
   private final BooleanSetting smooth = new BooleanSetting("Smooth Scattering", "Smooth the light scattering.", true);
   private final BooleanSetting sunOnly = new BooleanSetting("Sunlight Only", "Only show sunlight shafts.", true);
   private final EnumSetting quality = new EnumSetting("Quality", "Sampling quality.", "Medium", "Low", "Medium", "High");

   public VolumetricLightModule() {
      super("Volumetric Light", IconsPngType.VISUAL);
      this.addSettings(new ConfigSetting[]{this.intensity, this.density, this.length, this.color, this.smooth, this.sunOnly, this.quality, this.distance});
   }

   public double number(String key) {
      return switch (key) {
         case "intensity" -> this.intensity.getValue();
         case "density" -> this.density.getValue();
         case "length" -> this.length.getValue();
         case "distance" -> this.distance.getValue();
         default -> 0.0;
      };
   }

   public boolean flag(String key) {
      return switch (key) {
         case "smooth" -> this.smooth.isEnabled();
         case "sunOnly" -> this.sunOnly.isEnabled();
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
