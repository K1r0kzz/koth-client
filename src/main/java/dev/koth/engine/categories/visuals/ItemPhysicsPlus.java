package dev.koth.engine.categories.visuals;

import dev.koth.engine.config.BooleanSetting;
import dev.koth.engine.config.ConfigSetting;
import dev.koth.engine.config.DoubleSetting;
import dev.koth.engine.core.Module;
import dev.koth.engine.utils.IconsPngType;
import dev.koth.engine.utils.visualfx.ItemPhysics;

public final class ItemPhysicsPlus extends Module {
   private final BooleanSetting rotation = new BooleanSetting("Realistic Rotation", "Tumble dropped items while airborne.", true);
   private final DoubleSetting speed = new DoubleSetting("Tumbling Speed", "Speed of item rotation.", 1.0, 0.0, 3.0, 0.1);
   private final BooleanSetting bounce = new BooleanSetting("Bounce Physics", "Animate landing bounces.", true);
   private final DoubleSetting intensity = new DoubleSetting("Bounce Intensity", "Strength of item bounce.", 0.65, 0.0, 2.0, 0.05);
   private final BooleanSetting align = new BooleanSetting("Ground Alignment", "Align item models to the ground.", true);
   private final DoubleSetting scale = new DoubleSetting("Item Scale", "Size of dropped items.", 1.0, 0.25, 2.0, 0.05);
   private final BooleanSetting random = new BooleanSetting("Rotation Randomization", "Vary each item's motion.", true);
   private final BooleanSetting stacks = new BooleanSetting("Stack Rendering", "Show multiple items for stacks.", true);
   private final BooleanSetting water = new BooleanSetting("Water Physics", "Animate items in water.", true);
   private final BooleanSetting smooth = new BooleanSetting("Smooth Transitions", "Interpolate changes in orientation.", true);

   public ItemPhysicsPlus() {
      super("Item Physics+", IconsPngType.VISUAL);
      this.addSettings(
         new ConfigSetting[]{this.rotation, this.speed, this.bounce, this.intensity, this.align, this.scale, this.random, this.stacks, this.water, this.smooth}
      );
   }

   public boolean flag(String key) {
      return switch (key) {
         case "rotation" -> this.rotation.isEnabled();
         case "bounce" -> this.bounce.isEnabled();
         case "align" -> this.align.isEnabled();
         case "random" -> this.random.isEnabled();
         case "stacks" -> this.stacks.isEnabled();
         case "water" -> this.water.isEnabled();
         case "smooth" -> this.smooth.isEnabled();
         default -> false;
      };
   }

   public double number(String key) {
      return switch (key) {
         case "speed" -> this.speed.getValue();
         case "intensity" -> this.intensity.getValue();
         case "scale" -> this.scale.getValue();
         default -> 0.0;
      };
   }

   @Override
   protected void onDisable() {
      ItemPhysics.clear();
   }
}
