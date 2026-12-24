package dev.koth.visuals.module.impl.render;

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

public final class Shockwave extends Module {
   public final ModeSetting palette = this.section("Look")
      .mode("palette", "Palette", "The colours of the light", "Accent", Palette.names())
      .renamed(Palette.RENAMED);
   public final ColorSetting color = this.color("color", "Colour", "The rest of the palette is derived from it", -4944641, false).followsAccent();
   public final NumberSetting strength = this.number("strength", "Strength", "How deep the blocks sink", 1.0, 0.4, 2.0, 0.05, NumberSetting.NumberFormat.MULTIPLIER);
   public final NumberSetting size = this.number("size", "Size", "How far the wave runs", 1.0, 0.5, 2.0, 0.05, NumberSetting.NumberFormat.MULTIPLIER);
   public final NumberSetting glow = this.number("glow", "Glow", "The light that wells up between the blocks", 0.7, 0.0, 1.0, 0.05, NumberSetting.NumberFormat.PERCENT);
   public final BooleanSetting steps = this.section("What moves the ground").bool("steps", "Footsteps", "Every step softly presses the ground", true);
   public final BooleanSetting blasts = this.bool("blasts", "Explosions", "Blasts send a wave through the ground", true);
   public final BooleanSetting others = this.bool("others", "Other players", "Their landings and steps move the ground too", false);

   public Shockwave() {
      super("shockwave", "Shockwave", "Land, and a wave runs through the ground", "waves", ModuleCategory.RENDER);
      this.color.visibleWhen(() -> this.palette.is("Custom"));
   }

   @Override
   protected void onDisable() {
      ClientBridge.shockwaveWavesClear();
   }

   @Nullable
   @Override
   public StudioPanel studio() {
      return PreviewStudio.of(this);
   }
}
