package dev.koth.visuals.module.impl.cosmetics;

import dev.koth.visuals.render.ambience.Palette;
import dev.koth.visuals.loader.api.winter.ClientBridge;
import dev.koth.visuals.module.setting.BooleanSetting;
import dev.koth.visuals.module.setting.ColorSetting;
import dev.koth.visuals.module.setting.ModeSetting;
import dev.koth.visuals.module.Module;
import dev.koth.visuals.module.ModuleCategory;
import dev.koth.visuals.module.setting.NumberSetting;
import dev.koth.visuals.render.preview.PreviewStudio;
import dev.koth.visuals.gui.StudioPanel;
import dev.koth.visuals.annotations.Nullable;

public final class JumpCirclesModule extends Module {
   public final ModeSetting palette = this.mode("palette", "Palette", "The colours of the rings", "Accent", Palette.names()).renamed(Palette.RENAMED);
   public final ColorSetting color = this.color("color", "Colour", "The rest of the palette is derived from it", -4944641, false).followsAccent();
   public final NumberSetting size = this.number("size", "Size", "How far a ring spreads", 1.2, 0.5, 3.0, 0.1, NumberSetting.NumberFormat.unit(" blocks"));
   public final NumberSetting duration = this.number("duration", "Duration", "How long a ring lasts", 1.1, 0.4, 3.0, 0.1, NumberSetting.NumberFormat.unit("s"));
   public final NumberSetting glow = this.number("glow", "Glow", "A soft halo of light around the ring", 0.6, 0.0, 1.0, 0.05, NumberSetting.NumberFormat.PERCENT);
   public final BooleanSetting others = this.bool("others", "Other players", "Rings where other players jump too", false);

   public JumpCirclesModule() {
      super("jump_circles", "Jump Circles", "A ring of light where you jump", "circle-dot", ModuleCategory.COSMETICS);
      this.color.visibleWhen(() -> this.palette.is("Custom"));
   }

   @Override
   protected void onDisable() {
      ClientBridge.jumpCirclesClear();
   }

   @Nullable
   @Override
   public StudioPanel studio() {
      return PreviewStudio.of(this);
   }
}
