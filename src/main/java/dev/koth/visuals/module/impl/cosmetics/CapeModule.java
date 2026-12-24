package dev.koth.visuals.module.impl.cosmetics;

import dev.koth.visuals.module.impl.cosmetics.cape.CapeRuntime;

import dev.koth.visuals.module.setting.BooleanSetting;
import dev.koth.visuals.module.setting.ModeSetting;
import dev.koth.visuals.module.Module;
import dev.koth.visuals.module.ModuleCategory;
import dev.koth.visuals.module.setting.NumberSetting;

import dev.koth.visuals.module.impl.cosmetics.cape.CapeDesign;
public final class CapeModule extends Module {
   public static final String FLOWING = "Flowing";
   public static final String VANILLA = "Vanilla";
   public final ModeSetting design = this.mode("design", "Cape", "Which cape you wear", CapeDesign.KOTH.label, CapeDesign.labels());
   public final NumberSetting glow = this.section("Look")
      .number("glow", "Glow", "How brightly it shines in the dark", 0.7, 0.0, 1.0, 0.05, NumberSetting.NumberFormat.PERCENT);
   public final NumberSetting speed = this.number(
      "speed", "Animation", "How fast it moves; at 0 it holds still", 1.0, 0.0, 2.0, 0.05, NumberSetting.NumberFormat.MULTIPLIER
   );
   public final ModeSetting motion = this.section("Wear")
      .mode("motion", "Movement", "Flowing bends like cloth; Vanilla is the game's own", "Flowing", "Flowing", "Vanilla");
   public final BooleanSetting elytra = this.bool("elytra", "On your elytra", "Your elytra wears the design too", true);

   public CapeModule() {
      super("cape", "Cape", "Wear an animated KOTH cape", "flag", ModuleCategory.COSMETICS);
   }

   public CapeDesign selected() {
      return CapeDesign.byLabel(this.design.get());
   }

   public boolean flowing() {
      return this.motion.is("Flowing");
   }

   @Override
   protected void onDisable() {
      CapeRuntime.release();
   }
}
