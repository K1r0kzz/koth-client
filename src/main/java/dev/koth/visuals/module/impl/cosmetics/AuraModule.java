package dev.koth.visuals.module.impl.cosmetics;

import dev.koth.visuals.module.impl.cosmetics.auras.AuraRuntime;

import dev.koth.visuals.render.ambience.Palette;
import dev.koth.visuals.module.setting.BooleanSetting;
import dev.koth.visuals.module.setting.ColorSetting;
import dev.koth.visuals.module.setting.ModeSetting;
import dev.koth.visuals.module.Module;
import dev.koth.visuals.module.ModuleCategory;
import dev.koth.visuals.module.setting.NumberSetting;
import dev.koth.visuals.render.preview.PreviewStudio;
import dev.koth.visuals.gui.StudioPanel;
import dev.koth.visuals.annotations.Nullable;

import dev.koth.visuals.module.impl.cosmetics.auras.AuraStyle;
public final class AuraModule extends Module {
   public final ModeSetting style = this.mode("style", "Style", "How your aura looks", AuraStyle.ORBIT.displayName, AuraStyle.names());
   public final ModeSetting palette = this.section("Look")
      .mode("palette", "Palette", "The colours of the aura", "Accent", Palette.names())
      .renamed(Palette.RENAMED);
   public final ColorSetting color = this.color("color", "Colour", "The rest of the palette is derived from it", -4944641, false).followsAccent();
   public final NumberSetting size = this.number("size", "Size", "How far the aura reaches around you", 1.0, 0.6, 1.6, 0.05, NumberSetting.NumberFormat.PERCENT);
   public final NumberSetting speed = this.number("speed", "Speed", "How lively it moves", 1.0, 0.25, 2.5, 0.05, NumberSetting.NumberFormat.MULTIPLIER);
   public final NumberSetting glow = this.number("glow", "Glow", "A soft halo of light around every light", 0.65, 0.0, 1.0, 0.05, NumberSetting.NumberFormat.PERCENT);
   public final BooleanSetting firstPerson = this.section("Visibility").bool("first_person", "In first person", "See your aura from your own eyes too", false);
   public final BooleanSetting others = this.bool("others", "Other players", "Auras around other players too", false);

   public AuraModule() {
      super("aura", "Aura", "Soft light that lives around you", "sparkles", ModuleCategory.COSMETICS);
      this.color.visibleWhen(() -> this.palette.is("Custom"));
   }

   public AuraStyle auraStyle() {
      return AuraStyle.of(this.style.get());
   }

   @Override
   protected void onEnable() {
      AuraRuntime.gather();
   }

   @Nullable
   @Override
   public StudioPanel studio() {
      return PreviewStudio.of(this);
   }
}
