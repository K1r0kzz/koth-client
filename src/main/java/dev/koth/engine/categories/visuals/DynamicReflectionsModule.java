package dev.koth.engine.categories.visuals;

import dev.koth.engine.config.BooleanSetting;
import dev.koth.engine.config.ConfigSetting;
import dev.koth.engine.config.DoubleSetting;
import dev.koth.engine.config.EnumSetting;
import dev.koth.engine.core.Module;
import dev.koth.engine.utils.IconsPngType;

public final class DynamicReflectionsModule extends Module {
   private final DoubleSetting intensity = new DoubleSetting("Reflection Intensity", "Strength of reflections.", 0.35, 0.0, 1.0, 0.05);
   private final DoubleSetting distance = new DoubleSetting("Reflection Distance", "Maximum reflection distance.", 20.0, 4.0, 48.0, 2.0);
   private final DoubleSetting roughness = new DoubleSetting("Surface Roughness", "Surface roughness.", 0.25, 0.0, 1.0, 0.05);
   private final EnumSetting quality = new EnumSetting("Reflection Quality", "Sampling quality.", "Medium", "Low", "Medium", "High", "Ultra");
   private final BooleanSetting water = new BooleanSetting("Water Reflections", "Reflect water.", true);
   private final BooleanSetting ice = new BooleanSetting("Ice Reflections", "Reflect ice.", true);
   private final BooleanSetting glass = new BooleanSetting("Glass Reflections", "Reflect glass.", true);
   private final BooleanSetting metal = new BooleanSetting("Metallic Reflections", "Reflect metal.", true);
   private final BooleanSetting entities = new BooleanSetting("Entity Reflections", "Include entities.", true);
   private final BooleanSetting sky = new BooleanSetting("Sky Reflections", "Include sky.", true);
   private final BooleanSetting fresnel = new BooleanSetting("Fresnel Effects", "Vary reflection by angle.", true);
   private final BooleanSetting smooth = new BooleanSetting("Smooth Reflections", "Smooth reflected surfaces.", true);

   public DynamicReflectionsModule() {
      super("Dynamic Reflections", IconsPngType.VISUAL);
      this.addSettings(
         new ConfigSetting[]{
            this.intensity,
            this.quality,
            this.distance,
            this.roughness,
            this.water,
            this.ice,
            this.glass,
            this.metal,
            this.entities,
            this.sky,
            this.fresnel,
            this.smooth
         }
      );
   }

   public double number(String key) {
      return switch (key) {
         case "intensity" -> this.intensity.getValue();
         case "distance" -> this.distance.getValue();
         case "roughness" -> this.roughness.getValue();
         default -> 0.0;
      };
   }

   public boolean flag(String key) {
      return switch (key) {
         case "water" -> this.water.isEnabled();
         case "ice" -> this.ice.isEnabled();
         case "glass" -> this.glass.isEnabled();
         case "metal" -> this.metal.isEnabled();
         case "entities" -> this.entities.isEnabled();
         case "sky" -> this.sky.isEnabled();
         case "fresnel" -> this.fresnel.isEnabled();
         case "smooth" -> this.smooth.isEnabled();
         default -> false;
      };
   }

   public String text(String key) {
      return this.quality.getCurrentOption();
   }
}
