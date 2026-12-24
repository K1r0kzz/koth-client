package dev.koth.visuals.module.impl.christmas;

import dev.koth.visuals.module.setting.BooleanSetting;
import dev.koth.visuals.module.setting.ModeSetting;
import dev.koth.visuals.module.Module;
import dev.koth.visuals.module.ModuleCategory;

public final class SnowyMenus extends Module {
   public final ModeSetting amount = this.mode("amount", "Snowfall", null, "Steady", new String[]{"Gentle", "Steady", "Heavy"});
   public final ModeSetting where = this.mode(
      "where", "Where", "The KOTH menu only, or every menu outside the game too", "All menus", new String[]{"KOTH menu", "All menus"}
   );
   public final BooleanSetting settle = this.bool(
      "settle", "Settling snow", "Snow piles up on panels and buttons, and falls off when they move or you click them", true
   );
   public final BooleanSetting wind = this.bool("wind", "Pointer wind", "Flakes swirl away from the pointer as it moves", true);

   public SnowyMenus() {
      super("snowy_menus", "Snowy Menus", "Snow falls in the menus and settles on them", "snowflake", ModuleCategory.CHRISTMAS);
      this.enabledByDefault();
   }

   public float density() {
      String text = this.amount.get();

      return switch (text) {
         case "Gentle" -> 0.5F;
         case "Heavy" -> 1.9F;
         default -> 1.0F;
      };
   }

   public boolean everywhere() {
      return this.where.is("All menus");
   }
}
