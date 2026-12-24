package dev.koth.visuals.module.impl.cosmetics;

import dev.koth.visuals.module.impl.cosmetics.trail.TrailRenderer;

import dev.koth.visuals.render.ambience.Palette;
import dev.koth.visuals.module.setting.BooleanSetting;
import dev.koth.visuals.module.setting.ColorSetting;
import dev.koth.visuals.module.setting.ModeSetting;
import dev.koth.visuals.module.Module;
import dev.koth.visuals.module.ModuleCategory;
import dev.koth.visuals.module.setting.NumberSetting;

import dev.koth.visuals.module.impl.cosmetics.trail.TrailStyle;
public final class TrailModule extends Module {
   public final ModeSetting style = this.mode("style", "Style", "How your trail looks", "Line", TrailStyle.names());
   public final ModeSetting palette = this.mode("palette", "Palette", "The colours of the trail", "Accent", Palette.names()).renamed(Palette.RENAMED);
   public final ColorSetting color = this.color("color", "Colour", "The rest of the palette is derived from it", -4944641, false).followsAccent();
   public final NumberSetting length = this.number("duration", "Length", "How long the light stays behind you", 1.2, 0.4, 3.0, 0.1, NumberSetting.NumberFormat.unit("s"));
   public final NumberSetting size = this.number("size", "Size", "How wide the trail is", 1.0, 0.5, 2.0, 0.05, NumberSetting.NumberFormat.PERCENT);
   public final NumberSetting glow = this.number("glow", "Glow", "A soft halo of light around the trail", 0.6, 0.0, 1.0, 0.05, NumberSetting.NumberFormat.PERCENT);
   public final BooleanSetting others = this.bool("others", "Other players", "Trails behind other players too", false);

   public TrailModule() {
      super("trail", "Trail", "Leave a trail of light behind you", "wand-sparkles", ModuleCategory.COSMETICS);
      this.color.visibleWhen(() -> this.palette.is("Custom"));
   }

   public TrailStyle trailStyle() {
      return TrailStyle.of(this.style.get());
   }

   @Override
   protected void onDisable() {
      TrailRenderer.clear();
   }
}
