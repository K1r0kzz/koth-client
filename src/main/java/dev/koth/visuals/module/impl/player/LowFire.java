package dev.koth.visuals.module.impl.player;

import dev.koth.visuals.render.ambience.Palette;
import dev.koth.visuals.module.setting.BooleanSetting;
import dev.koth.visuals.module.setting.ColorSetting;
import dev.koth.visuals.module.setting.ModeSetting;
import dev.koth.visuals.module.Module;
import dev.koth.visuals.module.ModuleCategory;
import dev.koth.visuals.module.setting.NumberSetting;

public final class LowFire extends Module {
   public static final String FLAMES = "Flames";
   public static final String PIXEL = "Pixel";
   public static final String GLOW = "Glow";
   public static final String RESIST_NORMAL = "Normal";
   public static final String RESIST_CALM = "Calm";
   public static final String RESIST_HIDE = "Hide";
   public final ModeSetting style = this.section("Look").mode("style", "Style", "Soft flames, pixel fire, or only a glow", "Flames", "Flames", "Pixel", "Glow");
   public final ModeSetting palette = this.mode("palette", "Palette", "The colours of the fire", "Accent", Palette.names()).renamed(Palette.RENAMED);
   public final ColorSetting color = this.color("color", "Colour", "The rest of the palette is derived from it", -4944641, false).followsAccent();
   public final NumberSetting height = this.number("height", "Height", "How far up the screen the flames reach", 0.3, 0.0, 1.0, 0.05, NumberSetting.NumberFormat.PERCENT);
   public final NumberSetting opacity = this.number(
      "opacity", "Opacity", "How much of the world shows through them", 0.85, 0.2, 1.0, 0.05, NumberSetting.NumberFormat.PERCENT
   );
   public final NumberSetting speed = this.number(
      "speed", "Animation speed", "How fast the flames flicker and rise (0 = still)", 1.0, 0.0, 3.0, 0.05, NumberSetting.NumberFormat.MULTIPLIER
   );
   public final NumberSetting embers = this.section("Animations")
      .number("embers", "Embers", "Sparks that drift up from the flames", 1.0, 0.0, 2.0, 0.05, NumberSetting.NumberFormat.PERCENT);
   public final BooleanSetting haze = this.bool("haze", "Heat haze", "The air above the flames shimmers", true);
   public final BooleanSetting flare = this.bool("flare", "Flare", "The flames flare up each time the fire hurts you", true);
   public final BooleanSetting sway = this.bool("sway", "Sway", "They lean and trail as you move and turn", true);
   public final ModeSetting resistance = this.section("Situations")
      .mode("resistance", "Fire Resistance", "While the fire cannot hurt you", "Calm", "Normal", "Calm", "Hide");
   public final BooleanSetting ground = this.section("In the world").bool("ground", "Ground fire", "Fire on the ground burns low, in the palette", true);
   public final NumberSetting groundHeight = this.number(
      "ground_height", "Ground height", "How high fire on the ground burns", 0.3, 0.15, 1.0, 0.05, NumberSetting.NumberFormat.PERCENT
   );
   public final BooleanSetting world = this.bool("world", "Burning mobs", "Players and mobs burn in the palette too", true);

   public LowFire() {
      super("low_fire", "Low Fire", "Low, soft flames in the KOTH colours", "flame", ModuleCategory.PLAYER);
      this.color.visibleWhen(() -> this.palette.is("Custom"));
      this.haze.visibleWhen(() -> !this.style.is("Glow"));
      this.groundHeight.visibleWhen(this.ground::enabled);
   }
}
