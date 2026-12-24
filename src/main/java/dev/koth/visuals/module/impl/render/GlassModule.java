package dev.koth.visuals.module.impl.render;

import dev.koth.visuals.render.glass.GlassRenderer;

import dev.koth.visuals.module.setting.BooleanSetting;
import dev.koth.visuals.module.setting.ColorSetting;
import dev.koth.visuals.module.Module;
import dev.koth.visuals.module.ModuleCategory;
import dev.koth.visuals.module.setting.NumberSetting;
import dev.koth.visuals.render.preview.PreviewStudio;
import dev.koth.visuals.gui.StudioPanel;
import dev.koth.visuals.annotations.Nullable;

public final class GlassModule extends Module {
   public final ColorSetting color = this.section("Look").color("color", "Colour", "White glass, or tinted any colour you like", -1, false);
   public final NumberSetting frost = this.number("frost", "Frosted", "Clear as a window, or soft and milky", 0.35, 0.0, 1.0, 0.05, NumberSetting.NumberFormat.PERCENT);
   public final NumberSetting glow = this.number("glow", "Glow", "How much light the glass gives off", 0.2, 0.0, 1.0, 0.05, NumberSetting.NumberFormat.PERCENT);
   public final BooleanSetting shimmer = this.bool("shimmer", "Shimmer", "Now and then a soft sheen glides over the glass", true);
   public final BooleanSetting self = this.section("What turns to glass").bool("self", "You", "Your body in third person, your arm in first person", true);
   public final BooleanSetting players = this.bool("players", "Other players", "Everyone else around you", true);
   public final BooleanSetting items = this.bool("items", "Items", "Held, dropped and in item frames", true);
   public final BooleanSetting armour = this.bool("armour", "Armour", "Worn armour too (off: it keeps its own look)", true);

   public GlassModule() {
      super("glass", "Glass", "Players and items made of glass", "gem", ModuleCategory.RENDER);
   }

   @Override
   protected void onDisable() {
      GlassRenderer.clear();
   }

   @Nullable
   @Override
   public StudioPanel studio() {
      return PreviewStudio.of(this);
   }
}
