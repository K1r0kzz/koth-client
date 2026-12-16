package dev.koth.engine.categories.visuals;

import dev.koth.engine.config.BooleanSetting;
import dev.koth.engine.config.ConfigSetting;
import dev.koth.engine.config.DoubleSetting;
import dev.koth.engine.config.EnumSetting;
import dev.koth.engine.core.Module;
import dev.koth.engine.utils.IconsPngType;

public final class FallingLeavesModule extends Module {
   private final DoubleSetting density = new DoubleSetting("Leaf Density", "Leaves emitted per second.", 8.0, 0.0, 40.0, 1.0);
   private final DoubleSetting fall = new DoubleSetting("Fall Speed", "Speed of falling leaves.", 1.0, 0.2, 3.0, 0.1);
   private final DoubleSetting size = new DoubleSetting("Leaf Size", "Size of leaves.", 0.18, 0.06, 0.5, 0.02);
   private final DoubleSetting wind = new DoubleSetting("Wind Influence", "Wind influence on leaves.", 1.0, 0.0, 3.0, 0.1);
   private final DoubleSetting rotation = new DoubleSetting("Rotation Speed", "Leaf rotation speed.", 1.0, 0.0, 3.0, 0.1);
   private final DoubleSetting opacity = new DoubleSetting("Leaf Opacity", "Opacity of leaves.", 0.8, 0.0, 1.0, 0.05);
   private final DoubleSetting lifetime = new DoubleSetting("Particle Lifetime", "Lifetime in seconds.", 12.0, 2.0, 30.0, 1.0);
   private final DoubleSetting distance = new DoubleSetting("Render Distance", "Maximum distance in blocks.", 24.0, 8.0, 48.0, 4.0);
   private final BooleanSetting colors = new BooleanSetting("Tree-Specific Colors", "Match tree colours.", true);
   private final BooleanSetting ground = new BooleanSetting("Ground Accumulation", "Allow leaves to settle on the ground.", false);
   private final EnumSetting quality = new EnumSetting("Quality", "Maximum leaf count.", "Medium", "Low", "Medium", "High");

   public FallingLeavesModule() {
      super("Falling Leaves", IconsPngType.VISUAL);
      this.addSettings(
         new ConfigSetting[]{
            this.density, this.fall, this.size, this.wind, this.rotation, this.opacity, this.colors, this.ground, this.lifetime, this.distance, this.quality
         }
      );
   }

   public double number(String key) {
      return switch (key) {
         case "density" -> this.density.getValue();
         case "fall" -> this.fall.getValue();
         case "size" -> this.size.getValue();
         case "wind" -> this.wind.getValue();
         case "rotation" -> this.rotation.getValue();
         case "opacity" -> this.opacity.getValue();
         case "lifetime" -> this.lifetime.getValue();
         case "distance" -> this.distance.getValue();
         default -> 0.0;
      };
   }

   public boolean flag(String key) {
      return switch (key) {
         case "colors" -> this.colors.isEnabled();
         case "ground" -> this.ground.isEnabled();
         default -> false;
      };
   }

   public String text(String key) {
      return this.quality.getCurrentOption();
   }
}
