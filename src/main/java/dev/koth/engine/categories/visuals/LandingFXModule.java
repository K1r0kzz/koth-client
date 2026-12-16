package dev.koth.engine.categories.visuals;

import dev.koth.engine.config.BooleanSetting;
import dev.koth.engine.config.ColorSetting;
import dev.koth.engine.config.ConfigSetting;
import dev.koth.engine.config.DoubleSetting;
import dev.koth.engine.config.EnumSetting;
import dev.koth.engine.core.Module;
import dev.koth.engine.utils.IconsPngType;

public final class LandingFXModule extends Module {
   private final EnumSetting mode = new EnumSetting("Effect Mode", "Choose the landing effect.", "Both", "Dust", "Shockwave", "Both");
   private final BooleanSetting dust = new BooleanSetting("Dust Particles", "Spawn particles on impact.", true);
   private final BooleanSetting rings = new BooleanSetting("Shockwave Rings", "Display rings on terrain.", true);
   private final BooleanSetting surface = new BooleanSetting("Surface-Based Particles", "Match particles to the surface.", true);
   private final BooleanSetting sounds = new BooleanSetting("Landing Sounds", "Play an additional landing sound.", false);
   private final DoubleSetting amount = new DoubleSetting("Particle Amount", "Amount of landing dust.", 24.0, 0.0, 80.0, 1.0);
   private final DoubleSetting size = new DoubleSetting("Effect Size", "Size of the landing ring.", 1.5, 0.25, 3.0, 0.05);
   private final DoubleSetting impact = new DoubleSetting("Impact Intensity", "Strength of the effect.", 1.0, 0.0, 2.0, 0.05);
   private final DoubleSetting minimum = new DoubleSetting("Minimum Fall Distance", "Minimum fall distance in blocks.", 0.5, 0.0, 12.0, 0.1);
   private final ColorSetting color = new ColorSetting("Effect Color", "Color of the ring and custom dust.", -2307675);

   public LandingFXModule() {
      super("Landing FX", IconsPngType.VISUAL);
      this.addSettings(
         new ConfigSetting[]{this.mode, this.dust, this.rings, this.amount, this.size, this.color, this.impact, this.minimum, this.surface, this.sounds}
      );
   }

   public boolean flag(String key) {
      return switch (key) {
         case "dust" -> this.dust.isEnabled();
         case "rings" -> this.rings.isEnabled();
         case "surface" -> this.surface.isEnabled();
         case "sounds" -> this.sounds.isEnabled();
         default -> false;
      };
   }

   public double number(String key) {
      return switch (key) {
         case "amount" -> this.amount.getValue();
         case "size" -> this.size.getValue();
         case "impact" -> this.impact.getValue();
         case "minimum" -> this.minimum.getValue();
         default -> 0.0;
      };
   }

   public String text(String key) {
      return this.mode.getCurrentOption();
   }

   public int color(String key) {
      return this.color.getColor();
   }
}
