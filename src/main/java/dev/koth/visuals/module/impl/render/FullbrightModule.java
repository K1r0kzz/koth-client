package dev.koth.visuals.module.impl.render;

import dev.koth.visuals.module.setting.BooleanSetting;
import dev.koth.visuals.module.setting.ModeSetting;
import dev.koth.visuals.module.Module;
import dev.koth.visuals.module.ModuleCategory;
import dev.koth.visuals.module.setting.NumberSetting;
import dev.koth.visuals.render.fullbright.FullbrightEngine;

public final class FullbrightModule extends Module {
   public static final String PLAIN = "Plain";
   public static final String LAMPS = "Lamps";
   public static final String CLASSIC = "Classic";
   public static final String MODERN = "Modern";
   public static final String MIXED = "Mixed";
   public static final String FEW = "Few";
   public static final String NORMAL = "Normal";
   public static final String MANY = "Many";
   public static final String WARM = "Warm";
   public static final String ACCENT = "Accent";
   public static final String WHITE = "White";
   public final ModeSetting style = this.mode("style", "Style", "Even light everywhere, or lamps that light the world", "Plain", new String[]{"Plain", "Lamps"});
   public final NumberSetting brightness = this.number("brightness", "Brightness", "How bright the dark becomes", 1.0, 0.3, 1.0, 0.05, NumberSetting.NumberFormat.PERCENT);
   public final NumberSetting between = this.number(
      "between", "Between lamps", "How light it stays away from the lamps", 0.4, 0.2, 0.9, 0.05, NumberSetting.NumberFormat.PERCENT
   );
   public final ModeSetting streets = this.section("Lamps")
      .mode("streets", "Street lamps", "Old lanterns, modern lamps, or both", "Mixed", "Classic", "Modern", "Mixed");
   public final ModeSetting amount = this.mode("amount", "Amount", "How close together the lamps stand", "Normal", new String[]{"Few", "Normal", "Many"});
   public final BooleanSetting underground = this.bool("underground", "Underground", "Lamps on the walls and lanterns under the ceilings of caves", true);
   public final ModeSetting light = this.mode("light", "Light", "The colour of the lamps' light", "Warm", new String[]{"Warm", "Accent", "White"});
   public final NumberSetting glow = this.number("glow", "Glow", "How much the lamps glow round their light", 0.6, 0.0, 1.0, 0.05, NumberSetting.NumberFormat.PERCENT);
   public final BooleanSetting beams = this.bool("beams", "Light beams", "Soft beams of light under the street lamps", true);

   public FullbrightModule() {
      super("fullbright", "Fullbright", "See in the dark: plain light, or lamps all around you", "sun", ModuleCategory.RENDER);
      this.brightness.visibleWhen(this::plain);
      this.between.visibleWhen(this::lamps);
      this.streets.visibleWhen(this::lamps);
      this.amount.visibleWhen(this::lamps);
      this.underground.visibleWhen(this::lamps);
      this.light.visibleWhen(this::lamps);
      this.glow.visibleWhen(this::lamps);
      this.beams.visibleWhen(this::lamps);
   }

   public boolean plain() {
      return !this.style.is("Lamps");
   }

   public boolean lamps() {
      return this.style.is("Lamps");
   }

   public int spacing() {
      String amountMode = this.amount.get();

      return switch (amountMode) {
         case "Few" -> 20;
         case "Many" -> 10;
         default -> 14;
      };
   }

   @Override
   protected void onEnable() {
      FullbrightEngine.enabled();
   }

   @Override
   protected void onDisable() {
      FullbrightEngine.disabled();
   }
}
