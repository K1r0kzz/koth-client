package dev.koth.visuals.module.impl.client;

import dev.koth.visuals.module.Module;
import dev.koth.visuals.module.ModuleCategory;
import dev.koth.visuals.module.setting.BooleanSetting;

import dev.koth.visuals.module.setting.NumberSetting;
public final class MotionSettings extends Module {
   public final NumberSetting global = this.number(
      "global", "Overall speed", "Scales every animation in KOTH", 1.0, 0.5, 2.0, 0.05, NumberSetting.NumberFormat.MULTIPLIER
   );
   public final NumberSetting menu = this.number(
      "menu", "Menu transitions", "Opening, closing and moving between views", 1.0, 0.5, 2.0, 0.05, NumberSetting.NumberFormat.MULTIPLIER
   );
   public final NumberSetting orbit = this.number("orbit", "Orbit", "How quickly the ring turns to a category", 1.0, 0.5, 2.0, 0.05, NumberSetting.NumberFormat.MULTIPLIER);
   public final NumberSetting hover = this.number("hover", "Hover", "Highlights that follow your cursor", 1.0, 0.5, 2.0, 0.05, NumberSetting.NumberFormat.MULTIPLIER);
   public final NumberSetting toggles = this.number(
      "toggles", "Switches", "Switches, sliders and button presses", 1.0, 0.5, 2.0, 0.05, NumberSetting.NumberFormat.MULTIPLIER
   );
   public final NumberSetting panels = this.number("panels", "Panels", "Settings panels opening and closing", 1.0, 0.5, 2.0, 0.05, NumberSetting.NumberFormat.MULTIPLIER);
   public final NumberSetting cascade = this.number(
      "cascade", "Cascade", "Modules flowing in one after another", 1.0, 0.5, 2.0, 0.05, NumberSetting.NumberFormat.MULTIPLIER
   );
   public final BooleanSetting reduce = this.bool("reduce", "Reduce motion", "Calmer: no parallax, floating or cascades", false);

   public MotionSettings() {
      super("motion", "Motion", "Animation speeds for every kind of animation", "waves", ModuleCategory.CLIENT, false);
   }
}
